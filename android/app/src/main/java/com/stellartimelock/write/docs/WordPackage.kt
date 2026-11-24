// Copyright (c) 2026 StellarTimeLock. All rights reserved.
package com.stellartimelock.write.docs

/**
 * Copied from stellartimelock/FILES main, commit d3ac731 (PR #48, FILES+ 2.6.2).
 * Not a shared module. Write does not depend on FILES.
 */

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node

/**
 * Opens and writes docx and odt by copying every zip entry we don't edit.
 * A file with tables, pictures, fields, or other structure we can't put back
 * is read-only instead of being rewritten.
 */
internal object WordPackage {
    private const val W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private val UNSAFE_DOCX = setOf(
        "tbl", "tr", "tc", "drawing", "pict", "object", "sdt", "hyperlink", "del", "ins",
        "moveFrom", "moveTo", "fldChar", "fldSimple", "instrText", "smartTag", "customXml",
        "oMath", "oMathPara", "altChunk", "subDoc", "commentRangeStart", "commentRangeEnd",
        "commentReference", "footnoteReference", "endnoteReference", "ruby", "sym",
        "AlternateContent", "txbxContent",
    )

    fun openDocx(bytes: ByteArray): WordOpen {
        if (hasEntry(bytes, "EncryptionInfo") || hasEntry(bytes, "EncryptedPackage")) {
            return WordOpen.ReadOnly("", DocEdit.PASSWORD)
        }
        val xml = entry(bytes, "word/document.xml") ?: return WordOpen.ReadOnly("", DocEdit.DOC_NOTE)
        val lists = docxLists(entry(bytes, "word/numbering.xml"))
        val styleLists = docxStyleLists(entry(bytes, "word/styles.xml"))
        val doc = parseXml(xml) ?: return WordOpen.ReadOnly(xmlText(xml), DocEdit.UNSAFE)
        val body = elements(doc.documentElement).firstOrNull { local(it) == "body" }
            ?: return WordOpen.ReadOnly(textOf(doc), DocEdit.UNSAFE)
        val paragraphs = mutableListOf<WordParagraph>()
        var sect = ""
        var pending = ""
        for (child in elements(body)) {
            when (val name = local(child)) {
                "p" -> {
                    val paragraph = docxParagraph(child, lists, styleLists) ?: return WordOpen.ReadOnly(textOf(body), DocEdit.UNSAFE)
                    paragraphs += if (pending.isEmpty()) paragraph
                    else paragraph.copy(runs = paragraph.runs.toMutableList().also { runs ->
                        if (runs.isEmpty()) runs += WordRun("", beforeXml = pending)
                        else runs[0] = runs[0].copy(beforeXml = pending + runs[0].beforeXml)
                    })
                    pending = ""
                }
                "sectPr" -> sect = outer(child)
                "bookmarkStart", "bookmarkEnd" -> pending += outer(child)
                else -> if (name in UNSAFE_DOCX || name.isNotEmpty()) return WordOpen.ReadOnly(textOf(body), DocEdit.UNSAFE)
            }
        }
        val start = Regex("<[^>]*:?document\\b[^>]*>").find(xml.decodeToString())?.value
            ?: "<w:document xmlns:w=\"$W\">"
        return WordOpen.Editable(
            WordDoc(
                paragraphs.ifEmpty { listOf(WordParagraph()) },
                WordDoc.Kind.DOCX,
                sectPrXml = sect,
                declsXml = start,
            ),
        )
    }

    fun writeDocx(original: ByteArray, doc: WordDoc): ByteArray {
        var source = original
        val (withIds, packaged) = ensureDocxNumbering(source, doc)
        source = packaged
        val body = buildString {
            for (paragraph in withIds.paragraphs) append(docxParagraphXml(paragraph))
            append(withIds.sectPrXml)
        }
        val xml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
${withIds.declsXml}<w:body>$body</w:body></w:document>
"""
        return rewriteZip(source, mapOf("word/document.xml" to xml.toByteArray(Charsets.UTF_8)))
    }

    fun openOdt(bytes: ByteArray): WordOpen {
        val manifest = entry(bytes, "META-INF/manifest.xml")?.decodeToString().orEmpty()
        if (manifest.contains("encryption-data")) return WordOpen.ReadOnly("", DocEdit.PASSWORD)
        val xml = entry(bytes, "content.xml") ?: return WordOpen.ReadOnly("", DocEdit.DOC_NOTE)
        val styles = LinkedHashMap<String, StyleProps>()
        entry(bytes, "styles.xml")?.let { parseXml(it)?.let { d -> styles.putAll(odtStyles(d)) } }
        val content = parseXml(xml) ?: return WordOpen.ReadOnly(xmlText(xml), DocEdit.UNSAFE)
        styles.putAll(odtStyles(content))
        val listKinds = LinkedHashMap<String, ListKind>()
        entry(bytes, "styles.xml")?.let { parseXml(it)?.let { listKinds.putAll(odtListKinds(it)) } }
        listKinds.putAll(odtListKinds(content))
        val text = elementsDeep(content).firstOrNull { local(it) == "text" && parentLocal(it) == "body" }
            ?: elements(content).firstOrNull { local(it) == "text" }
            ?: return WordOpen.ReadOnly(textOf(content), DocEdit.UNSAFE)
        val paragraphs = mutableListOf<WordParagraph>()
        val decls = StringBuilder()
        for (child in elements(text)) {
            when (val name = local(child)) {
                "p" -> paragraphs += odtParagraph(child, styles, heading = 0) ?: return WordOpen.ReadOnly(textOf(text), DocEdit.UNSAFE)
                "h" -> {
                    val level = attr(child, "outline-level")?.toIntOrNull()?.coerceIn(1, 6) ?: 1
                    paragraphs += odtParagraph(child, styles, heading = level) ?: return WordOpen.ReadOnly(textOf(text), DocEdit.UNSAFE)
                }
                "list" -> {
                    val parsed = odtList(child, styles, listKinds) ?: return WordOpen.ReadOnly(textOf(text), DocEdit.UNSAFE)
                    paragraphs += parsed
                }
                "sequence-decls", "user-field-decls", "variable-decls" -> decls.append(outer(child))
                else -> return WordOpen.ReadOnly(textOf(text), DocEdit.UNSAFE)
            }
        }
        return WordOpen.Editable(
            WordDoc(paragraphs.ifEmpty { listOf(WordParagraph()) }, WordDoc.Kind.ODT, declsXml = decls.toString()),
        )
    }

    fun writeOdt(original: ByteArray, doc: WordDoc): ByteArray {
        val contentBytes = entry(original, "content.xml") ?: return original
        val content = contentBytes.decodeToString()
        val styles = LinkedHashMap<String, String>()
        val body = buildString {
            var index = 0
            val paragraphs = doc.paragraphs
            while (index < paragraphs.size) {
                val paragraph = paragraphs[index]
                if (paragraph.list == ListKind.NONE) {
                    append(odtParagraphXml(paragraph, styles))
                    index++
                } else {
                    val kind = paragraph.list
                    val group = mutableListOf(paragraph)
                    index++
                    while (index < paragraphs.size && paragraphs[index].list == kind) {
                        group += paragraphs[index]
                        index++
                    }
                    val style = group.firstNotNullOfOrNull { it.listStyleName } ?: "List_1"
                    append("<text:list text:style-name=\"").append(escape(style)).append("\">")
                    for (item in group) {
                        append("<text:list-item>")
                        append(odtParagraphXml(item.copy(list = ListKind.NONE), styles))
                        append("</text:list-item>")
                    }
                    append("</text:list>")
                }
            }
        }
        val styleXml = styles.values.joinToString("") { it.substringBefore("<!--") }
        val rewritten = insertOdt(content, styleXml, doc.declsXml + body)
        return rewriteZip(original, mapOf("content.xml" to rewritten.toByteArray(Charsets.UTF_8)))
    }

    fun previewDocx(bytes: ByteArray, limit: Int): OfficeView? {
        val xml = entry(bytes, "word/document.xml") ?: return null
        val doc = parseXml(xml) ?: return null
        val lists = docxLists(entry(bytes, "word/numbering.xml"))
        val styleLists = docxStyleLists(entry(bytes, "word/styles.xml"))
        val body = elements(doc.documentElement).firstOrNull { local(it) == "body" } ?: return null
        val paragraphs = mutableListOf<WordParagraph>()
        fun walk(node: Element) {
            for (child in elements(node)) {
                when (local(child)) {
                    "p" -> docxParagraph(child, lists, styleLists, strict = false)?.let { paragraphs += it }
                    "tbl", "tr", "tc", "sdt", "sdtContent", "customXml", "ins", "smartTag" -> walk(child)
                    "sectPr", "bookmarkStart", "bookmarkEnd", "drawing", "pict", "object" -> Unit
                    else -> if (elementsDeep(child).any { local(it) == "p" || local(it) == "tbl" }) walk(child)
                }
            }
        }
        walk(body)
        return WordView.layout(paragraphs, limit)
    }

    fun previewOdt(bytes: ByteArray, limit: Int): OfficeView? {
        val xml = entry(bytes, "content.xml") ?: return null
        val content = parseXml(xml) ?: return null
        val styles = LinkedHashMap<String, StyleProps>()
        val listKinds = LinkedHashMap<String, ListKind>()
        entry(bytes, "styles.xml")?.let { parsed ->
            parseXml(parsed)?.let {
                styles.putAll(odtStyles(it))
                listKinds.putAll(odtListKinds(it))
            }
        }
        styles.putAll(odtStyles(content))
        listKinds.putAll(odtListKinds(content))
        val text = elementsDeep(content).firstOrNull { local(it) == "text" && parentLocal(it) == "body" }
            ?: elements(content).firstOrNull { local(it) == "text" }
            ?: return null
        val paragraphs = mutableListOf<WordParagraph>()
        fun walk(node: Element) {
            for (child in elements(node)) {
                when (local(child)) {
                    "p" -> odtParagraph(child, styles, heading = 0, strict = false)?.let { paragraphs += it }
                    "h" -> {
                        val level = attr(child, "outline-level")?.toIntOrNull()?.coerceIn(1, 6) ?: 1
                        odtParagraph(child, styles, heading = level, strict = false)?.let { paragraphs += it }
                    }
                    "list" -> odtList(child, styles, listKinds, strict = false)?.let { paragraphs += it }
                    "table", "table-row", "table-cell" -> walk(child)
                    else -> if (elementsDeep(child).any { local(it) == "p" || local(it) == "h" || local(it) == "list" }) walk(child)
                }
            }
        }
        walk(text)
        return WordView.layout(paragraphs, limit)
    }

    private fun docxParagraph(
        node: Element,
        lists: DocxLists,
        styles: Map<String, StyleList>,
        strict: Boolean = true,
    ): WordParagraph? {
        var heading = 0
        var numId: String? = null
        var ilvl = "0"
        var styleId: String? = null
        val extra = StringBuilder()
        val runs = mutableListOf<WordRun>()
        var pending = ""
        fun takeNum(prop: Element) {
            for (part in elements(prop)) {
                when (local(part)) {
                    "numId" -> numId = attr(part, "val")
                    "ilvl" -> ilvl = attr(part, "val") ?: "0"
                }
            }
        }
        fun addRun(run: WordRun) {
            runs += run.copy(beforeXml = pending + run.beforeXml)
            pending = ""
        }
        for (child in childNodes(node)) {
            if (child.nodeType == Node.TEXT_NODE) {
                val value = child.nodeValue ?: ""
                if (value.isNotBlank()) addRun(WordRun(value))
                continue
            }
            if (child !is Element) continue
            when (val name = local(child)) {
                "pPr" -> {
                    for (prop in elements(child)) {
                        when (local(prop)) {
                            "pStyle" -> {
                                styleId = attr(prop, "val")
                                val level = headingLevel(styleId.orEmpty())
                                if (level > 0) heading = level else extra.append(outer(prop))
                            }
                            "numPr" -> takeNum(prop)
                            else -> {
                                val nested = if (numId == null) elementsDeep(prop).firstOrNull { local(it) == "numPr" } else null
                                if (nested != null) takeNum(nested) else extra.append(outer(prop))
                            }
                        }
                    }
                }
                "r" -> {
                    val run = docxRun(child, strict)
                    if (run == null) {
                        if (strict) return null
                    } else addRun(run)
                }
                "br", "cr" -> addRun(WordRun("\n"))
                "hyperlink", "ins", "smartTag", "sdt", "sdtContent" -> {
                    if (strict) return null
                    val pulled = mutableListOf<WordRun>()
                    collectLoose(child, pulled)
                    pulled.forEach(::addRun)
                }
                "bookmarkStart", "bookmarkEnd", "proofErr", "permStart", "permEnd" -> pending += outer(child)
                else -> if (strict) return null else {
                    val pulled = mutableListOf<WordRun>()
                    collectLoose(child, pulled)
                    pulled.forEach(::addRun)
                }
            }
        }
        if (pending.isNotEmpty()) {
            if (runs.isEmpty()) runs += WordRun("", beforeXml = pending) else {
                val last = runs.last()
                runs[runs.lastIndex] = last.copy(afterXml = last.afterXml + pending)
            }
        }
        if (numId == null && styleId != null) {
            styles[styleId]?.let { inherited ->
                if (inherited.numId != "0") {
                    numId = inherited.numId
                    ilvl = inherited.ilvl
                }
            }
        }
        if (runs.isEmpty()) runs += WordRun("")
        val resolvedId = numId
        val resolvedStyle = styleId
        val list = when {
            resolvedId == "0" -> ListKind.NONE
            !resolvedId.isNullOrBlank() -> lists.kind(resolvedId, ilvl)
            resolvedStyle != null -> listFromStyleName(resolvedStyle)
            else -> ListKind.NONE
        }
        return WordParagraph(runs, heading, list, if (resolvedId == "0") null else resolvedId, ilvl, extra.toString())
    }

    private fun collectLoose(node: Element, runs: MutableList<WordRun>) {
        for (child in childNodes(node)) {
            when {
                child.nodeType == Node.TEXT_NODE -> {
                    val value = child.nodeValue ?: ""
                    if (value.isNotBlank()) runs += WordRun(value)
                }
                child !is Element -> Unit
                local(child) == "r" -> docxRun(child, strict = false)?.let { runs += it }
                local(child) == "t" -> runs += WordRun(child.textContent ?: "")
                local(child) == "tab" -> runs += WordRun("\t")
                local(child) == "br" || local(child) == "cr" -> runs += WordRun("\n")
                local(child) == "drawing" || local(child) == "pict" || local(child) == "object" -> Unit
                else -> collectLoose(child, runs)
            }
        }
    }

    private fun docxRun(node: Element, strict: Boolean = true): WordRun? {
        var bold = false
        var italic = false
        var underline = false
        val extra = StringBuilder()
        val text = StringBuilder()
        for (child in childNodes(node)) {
            if (child.nodeType == Node.TEXT_NODE) continue
            if (child !is Element) continue
            when (val name = local(child)) {
                "rPr" -> {
                    for (prop in elements(child)) {
                        when (local(prop)) {
                            "b", "bCs" -> if (flagOn(prop)) bold = true
                            "i", "iCs" -> if (flagOn(prop)) italic = true
                            "u" -> if (underlineOn(prop)) underline = true
                            else -> extra.append(outer(prop))
                        }
                    }
                }
                "t" -> text.append(child.textContent)
                "tab" -> text.append('\t')
                "br", "cr" -> text.append('\n')
                "noBreakHyphen" -> text.append('-')
                "softHyphen", "lastRenderedPageBreak", "proofErr" -> Unit
                else -> if (strict) return null
            }
        }
        return WordRun(text.toString(), bold, italic, underline, extra.toString())
    }

    private fun docxParagraphXml(paragraph: WordParagraph): String {
        val extras = if (paragraph.heading > 0) paragraph.extraPpr.replace(Regex("<[^>]*:?pStyle\\b[^>]*/>"), "") else paragraph.extraPpr
        val style = if (paragraph.heading in 1..6) "<w:pStyle w:val=\"Heading${paragraph.heading}\"/>" else ""
        val num = if (paragraph.list != ListKind.NONE && !paragraph.numId.isNullOrBlank()) {
            "<w:numPr><w:ilvl w:val=\"${escape(paragraph.ilvl)}\"/><w:numId w:val=\"${escape(paragraph.numId)}\"/></w:numPr>"
        } else ""
        val pPr = style + num + extras
        return buildString {
            append("<w:p>")
            if (pPr.isNotEmpty()) append("<w:pPr>").append(pPr).append("</w:pPr>")
            for (run in paragraph.runs) {
                append(run.beforeXml)
                append("<w:r>")
                val rPr = (if (run.bold) "<w:b/>" else "") +
                    (if (run.italic) "<w:i/>" else "") +
                    (if (run.underline) "<w:u w:val=\"single\"/>" else "") +
                    run.extraRpr
                if (rPr.isNotEmpty()) append("<w:rPr>").append(rPr).append("</w:rPr>")
                appendRunText(run.text)
                append("</w:r>")
                append(run.afterXml)
            }
            append("</w:p>")
        }
    }

    private fun StringBuilder.appendRunText(text: String) {
        val chunk = StringBuilder()
        fun flush() {
            if (chunk.isEmpty()) return
            append("<w:t xml:space=\"preserve\">").append(escape(chunk.toString())).append("</w:t>")
            chunk.clear()
        }
        for (c in text) {
            when (c) {
                '\n' -> { flush(); append("<w:br/>") }
                '\t' -> { flush(); append("<w:tab/>") }
                else -> chunk.append(c)
            }
        }
        flush()
        if (text.isEmpty()) append("<w:t xml:space=\"preserve\"></w:t>")
    }

    private fun ensureDocxNumbering(original: ByteArray, doc: WordDoc): Pair<WordDoc, ByteArray> {
        val needsBullet = doc.paragraphs.any { it.list == ListKind.BULLET && it.numId.isNullOrBlank() }
        val needsNumber = doc.paragraphs.any { it.list == ListKind.NUMBER && it.numId.isNullOrBlank() }
        if (!needsBullet && !needsNumber) return doc to original
        val existing = entry(original, "word/numbering.xml")
        val lists = docxLists(existing)
        var bullet = lists.idFor(ListKind.BULLET)
        var number = lists.idFor(ListKind.NUMBER)
        var packaged = original
        if ((needsBullet && bullet == null) || (needsNumber && number == null)) {
            val added = addDocxNumbering(original, existing, wantBullet = needsBullet && bullet == null, wantNumber = needsNumber && number == null)
            packaged = added.first
            bullet = bullet ?: added.second
            number = number ?: added.third
        }
        val paragraphs = doc.paragraphs.map { paragraph ->
            when {
                paragraph.list == ListKind.BULLET && paragraph.numId.isNullOrBlank() -> paragraph.copy(numId = bullet ?: "10")
                paragraph.list == ListKind.NUMBER && paragraph.numId.isNullOrBlank() -> paragraph.copy(numId = number ?: "11")
                else -> paragraph
            }
        }
        return doc.copy(paragraphs = paragraphs) to packaged
    }

    private fun addDocxNumbering(
        original: ByteArray,
        existing: ByteArray?,
        wantBullet: Boolean,
        wantNumber: Boolean,
    ): Triple<ByteArray, String?, String?> {
        val bulletId = "100"
        val numberId = "101"
        val piece = buildString {
            if (wantBullet) append(abstractNum(bulletId, "bullet", "•")).append(num(bulletId, bulletId))
            if (wantNumber) append(abstractNum(numberId, "decimal", "%1.")).append(num(numberId, numberId))
        }
        val xml = if (existing == null) {
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:numbering xmlns:w="$W">$piece</w:numbering>
"""
        } else {
            existing.decodeToString().replace("</w:numbering>", "$piece</w:numbering>")
        }
        val replace = mutableMapOf("word/numbering.xml" to xml.toByteArray(Charsets.UTF_8))
        val add = mutableMapOf<String, ByteArray>()
        if (existing == null) {
            val types = entry(original, "[Content_Types].xml")?.decodeToString()
            if (types != null && !types.contains("numbering.xml")) {
                val override = "<Override PartName=\"/word/numbering.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml\"/>"
                replace["[Content_Types].xml"] = types.replace("</Types>", "$override</Types>").toByteArray()
            }
            val rels = entry(original, "word/_rels/document.xml.rels")?.decodeToString()
            if (rels != null && !rels.contains("numbering.xml")) {
                val rel = "<Relationship Id=\"rIdFilesNum\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering\" Target=\"numbering.xml\"/>"
                replace["word/_rels/document.xml.rels"] = rels.replace("</Relationships>", "$rel</Relationships>").toByteArray()
            }
        }
        return Triple(
            rewriteZip(original, replace, add),
            if (wantBullet) bulletId else null,
            if (wantNumber) numberId else null,
        )
    }

    private fun abstractNum(id: String, format: String, text: String) =
        "<w:abstractNum w:abstractNumId=\"$id\"><w:multiLevelType w:val=\"hybridMultilevel\"/>" +
            "<w:lvl w:ilvl=\"0\"><w:start w:val=\"1\"/><w:numFmt w:val=\"$format\"/>" +
            "<w:lvlText w:val=\"${escape(text)}\"/><w:lvlJc w:val=\"left\"/></w:lvl></w:abstractNum>"

    private fun num(id: String, abstractId: String) =
        "<w:num w:numId=\"$id\"><w:abstractNumId w:val=\"$abstractId\"/></w:num>"

    private class DocxLists(val levels: Map<String, Map<String, String>>) {
        fun kind(numId: String?, ilvl: String): ListKind {
            if (numId.isNullOrBlank() || numId == "0") return ListKind.NONE
            val formats = levels[numId] ?: return ListKind.BULLET
            val fmt = formats[ilvl] ?: formats["0"] ?: return ListKind.BULLET
            return listKind(fmt)
        }

        fun idFor(kind: ListKind): String? =
            levels.entries.firstOrNull { (_, formats) -> listKind(formats["0"] ?: formats.values.firstOrNull().orEmpty()) == kind }?.key

        private fun listKind(fmt: String): ListKind = when (fmt.trim().lowercase()) {
            "bullet" -> ListKind.BULLET
            "", "none" -> ListKind.NONE
            else -> ListKind.NUMBER
        }
    }

    private fun docxLists(numbering: ByteArray?): DocxLists {
        if (numbering == null) return DocxLists(emptyMap())
        val doc = parseXml(numbering) ?: return DocxLists(emptyMap())
        val abstracts = HashMap<String, Map<String, String>>()
        for (abs in elementsDeep(doc).filter { local(it) == "abstractNum" }) {
            val id = attr(abs, "abstractNumId") ?: continue
            abstracts[id] = levelFormats(abs)
        }
        val out = HashMap<String, Map<String, String>>()
        for (num in elementsDeep(doc).filter { local(it) == "num" }) {
            val id = attr(num, "numId") ?: continue
            val abs = elements(num).firstOrNull { local(it) == "abstractNumId" }?.let { attr(it, "val") } ?: continue
            val formats = HashMap<String, String>()
            abstracts[abs]?.let { formats.putAll(it) }
            for (override in elements(num).filter { local(it) == "lvlOverride" }) {
                val ilvl = attr(override, "ilvl") ?: "0"
                val lvl = elements(override).firstOrNull { local(it) == "lvl" } ?: continue
                levelFormats(lvl)[ilvl]?.let { formats[ilvl] = it }
                    ?: elements(lvl).firstOrNull { local(it) == "numFmt" }?.let { attr(it, "val") }?.let { formats[ilvl] = it }
            }
            out[id] = formats
        }
        return DocxLists(out)
    }

    private fun levelFormats(node: Element): Map<String, String> {
        val out = HashMap<String, String>()
        val levels = if (local(node) == "lvl") listOf(node) else elements(node).filter { local(it) == "lvl" }
        for (lvl in levels) {
            val ilvl = attr(lvl, "ilvl") ?: "0"
            val fmt = elements(lvl).firstOrNull { local(it) == "numFmt" }?.let { attr(it, "val") } ?: continue
            out[ilvl] = fmt
        }
        return out
    }

    private data class StyleList(val numId: String, val ilvl: String)

    /** Paragraph styles that carry a list, including styles that inherit it. */
    private fun docxStyleLists(stylesXml: ByteArray?): Map<String, StyleList> {
        if (stylesXml == null) return emptyMap()
        val doc = parseXml(stylesXml) ?: return emptyMap()
        data class Raw(val numId: String?, val ilvl: String, val basedOn: String?)
        val raw = HashMap<String, Raw>()
        for (style in elementsDeep(doc).filter { local(it) == "style" }) {
            val id = attr(style, "styleId") ?: continue
            val based = elements(style).firstOrNull { local(it) == "basedOn" }?.let { attr(it, "val") }
            val pPr = elements(style).firstOrNull { local(it) == "pPr" }
            val numPr = pPr?.let { pr ->
                elements(pr).firstOrNull { local(it) == "numPr" }
                    ?: elementsDeep(pr).firstOrNull { local(it) == "numPr" }
            }
            var numId: String? = null
            var ilvl = "0"
            if (numPr != null) {
                for (part in elements(numPr)) {
                    when (local(part)) {
                        "numId" -> numId = attr(part, "val")
                        "ilvl" -> ilvl = attr(part, "val") ?: "0"
                    }
                }
            }
            raw[id] = Raw(numId, ilvl, based)
        }
        val out = HashMap<String, StyleList>()
        val visiting = HashSet<String>()
        fun resolve(id: String): StyleList? {
            out[id]?.let { return it }
            if (!visiting.add(id)) return null
            val item = raw[id] ?: return null
            val resolved = when {
                item.numId == "0" -> null
                !item.numId.isNullOrBlank() -> StyleList(item.numId, item.ilvl)
                item.basedOn != null -> resolve(item.basedOn)
                else -> null
            }
            visiting.remove(id)
            if (resolved != null) out[id] = resolved
            return resolved
        }
        for (id in raw.keys) resolve(id)
        return out
    }

    private fun listFromStyleName(value: String): ListKind {
        val name = value.lowercase().replace(" ", "").replace("_", "")
        return when {
            name.startsWith("listbullet") -> ListKind.BULLET
            name.startsWith("listnumber") -> ListKind.NUMBER
            else -> ListKind.NONE
        }
    }

    private fun odtParagraph(
        node: Element,
        styles: Map<String, StyleProps>,
        heading: Int,
        listStyle: String? = null,
        list: ListKind = ListKind.NONE,
        strict: Boolean = true,
    ): WordParagraph? {
        val styleName = attr(node, "style-name")
        val runs = odtInlines(node, styles, WordRun(""), strict) ?: return null
        return WordParagraph(
            runs = runs.ifEmpty { listOf(WordRun("")) },
            heading = heading,
            list = list,
            styleName = styleName,
            listStyleName = listStyle,
        )
    }

    private fun odtList(
        node: Element,
        styles: Map<String, StyleProps>,
        kinds: Map<String, ListKind>,
        strict: Boolean = true,
    ): List<WordParagraph>? {
        val styleName = attr(node, "style-name")
        val kind = kinds[styleName]
            ?: if (styleName?.contains("number", ignoreCase = true) == true) ListKind.NUMBER else ListKind.BULLET
        val out = mutableListOf<WordParagraph>()
        for (item in elements(node)) {
            if (local(item) != "list-item") {
                if (strict) return null else continue
            }
            for (child in elements(item)) {
                when (local(child)) {
                    "p" -> {
                        val paragraph = odtParagraph(child, styles, 0, styleName, kind, strict)
                        if (paragraph == null) {
                            if (strict) return null
                        } else out += paragraph
                    }
                    "h" -> {
                        val level = attr(child, "outline-level")?.toIntOrNull() ?: 1
                        val paragraph = odtParagraph(child, styles, level, styleName, kind, strict)
                        if (paragraph == null) {
                            if (strict) return null
                        } else out += paragraph
                    }
                    "list" -> {
                        val nested = odtList(child, styles, kinds, strict)
                        if (nested == null) {
                            if (strict) return null
                        } else out += nested
                    }
                    else -> if (strict) return null
                }
            }
        }
        return out
    }

    private fun odtListKinds(doc: Node): Map<String, ListKind> {
        val out = HashMap<String, ListKind>()
        for (style in elementsDeep(doc).filter { local(it) == "list-style" }) {
            val name = attr(style, "name") ?: continue
            val level = elements(style).firstOrNull { (attr(it, "level") ?: "1") == "1" } ?: continue
            out[name] = if (local(level) == "list-level-style-number") ListKind.NUMBER else ListKind.BULLET
        }
        return out
    }

    private fun odtInlines(node: Element, styles: Map<String, StyleProps>, seed: WordRun, strict: Boolean = true): List<WordRun>? {
        val out = mutableListOf<WordRun>()
        var pending = ""
        fun add(run: WordRun) {
            val withMarks = if (pending.isEmpty()) run else run.copy(beforeXml = pending + run.beforeXml)
            pending = ""
            val last = out.lastOrNull()
            if (last != null && sameRun(last, withMarks) && withMarks.beforeXml.isEmpty()) {
                out[out.lastIndex] = last.copy(text = last.text + withMarks.text, afterXml = last.afterXml + withMarks.afterXml)
            } else out += withMarks
        }
        for (child in childNodes(node)) {
            when {
                child.nodeType == Node.TEXT_NODE -> add(seed.copy(text = child.nodeValue ?: ""))
                child !is Element -> Unit
                local(child) == "span" -> {
                    val name = attr(child, "style-name")
                    val props = name?.let { effective(styles, it) }
                    val next = seed.copy(
                        styleName = name ?: seed.styleName,
                        bold = props?.first ?: seed.bold,
                        italic = props?.second ?: seed.italic,
                        underline = props?.third ?: seed.underline,
                        styleBold = props?.first ?: false,
                        styleItalic = props?.second ?: false,
                        styleUnderline = props?.third ?: false,
                        text = "",
                    )
                    val inner = odtInlines(child, styles, next, strict) ?: return null
                    inner.forEach(::add)
                }
                local(child) == "line-break" -> add(seed.copy(text = "\n"))
                local(child) == "tab" -> add(seed.copy(text = "\t"))
                local(child) == "s" -> add(seed.copy(text = " ".repeat(attr(child, "c")?.toIntOrNull() ?: 1)))
                local(child) == "bookmark" || local(child) == "bookmark-start" || local(child) == "bookmark-end" || local(child) == "soft-page-break" -> pending += outer(child)
                else -> {
                    if (strict) return null
                    val inner = odtInlines(child, styles, seed, strict = false) ?: emptyList()
                    inner.forEach(::add)
                }
            }
        }
        if (pending.isNotEmpty()) {
            if (out.isEmpty()) out += seed.copy(text = "", beforeXml = pending)
            else {
                val last = out.last()
                out[out.lastIndex] = last.copy(afterXml = last.afterXml + pending)
            }
        }
        return out
    }

    private fun sameRun(a: WordRun, b: WordRun): Boolean =
        a.bold == b.bold && a.italic == b.italic && a.underline == b.underline &&
            a.styleName == b.styleName && a.extraRpr == b.extraRpr && a.styleBold == b.styleBold &&
            a.styleItalic == b.styleItalic && a.styleUnderline == b.styleUnderline

    private fun odtParagraphXml(paragraph: WordParagraph, styles: MutableMap<String, String>): String {
        val tag = if (paragraph.heading > 0) "text:h" else "text:p"
        val level = if (paragraph.heading > 0) " text:outline-level=\"${paragraph.heading}\"" else ""
        val style = paragraph.styleName?.let { " text:style-name=\"${escape(it)}\"" }.orEmpty()
        return buildString {
            append("<").append(tag).append(level).append(style).append(">")
            for (run in paragraph.runs) {
                append(run.beforeXml)
                append(odtRunXml(run, styles))
                append(run.afterXml)
            }
            append("</").append(tag).append(">")
        }
    }

    private fun odtRunXml(run: WordRun, styles: MutableMap<String, String>): String {
        val override = run.bold != run.styleBold || run.italic != run.styleItalic || run.underline != run.styleUnderline
        val style = when {
            !override && run.styleName != null -> run.styleName
            override || run.bold || run.italic || run.underline -> autoStyle(styles, run)
            else -> null
        }
        val text = odtText(run.text)
        return if (style == null) text else "<text:span text:style-name=\"${escape(style)}\">$text</text:span>"
    }

    private fun autoStyle(styles: MutableMap<String, String>, run: WordRun): String {
        val key = listOf(run.bold, run.italic, run.underline, run.styleName.orEmpty()).joinToString("|")
        val name = "FP" + (styles.size + 1)
        val existing = styles.entries.firstOrNull { it.value.endsWith("<!--$key-->") }?.key
        if (existing != null) return existing
        val parent = run.styleName?.let { " style:parent-style-name=\"${escape(it)}\"" }.orEmpty()
        val weight = if (run.bold) "bold" else "normal"
        val font = if (run.italic) "italic" else "normal"
        val underline = if (run.underline) "solid" else "none"
        styles[name] = "<style:style style:name=\"$name\" style:family=\"text\"$parent>" +
            "<style:text-properties fo:font-weight=\"$weight\" fo:font-style=\"$font\" style:text-underline-style=\"$underline\"/>" +
            "</style:style><!--$key-->"
        return name
    }

    private fun odtText(text: String): String = buildString {
        for (c in text) {
            when (c) {
                '\n' -> append("<text:line-break/>")
                '\t' -> append("<text:tab/>")
                else -> append(escape(c.toString()))
            }
        }
    }

    private fun insertOdt(content: String, styles: String, body: String): String {
        var xml = content
        if (styles.isNotEmpty()) {
            xml = if (xml.contains("</office:automatic-styles>")) {
                xml.replace("</office:automatic-styles>", "$styles</office:automatic-styles>")
            } else {
                xml.replaceFirst(Regex("(<office:body\\b)"), "<office:automatic-styles>$styles</office:automatic-styles>$1")
            }
        }
        return xml.replace(Regex("(?s)<office:text\\b[^>]*>.*</office:text>"), "<office:text>${body}</office:text>")
    }

    private data class StyleProps(val bold: Boolean?, val italic: Boolean?, val underline: Boolean?, val parent: String?)

    private fun odtStyles(doc: Node): Map<String, StyleProps> {
        val out = LinkedHashMap<String, StyleProps>()
        for (style in elementsDeep(doc).filter { local(it) == "style" }) {
            val name = attr(style, "name") ?: continue
            val props = elementsDeep(style).firstOrNull { local(it) == "text-properties" }
            val parent = attr(style, "parent-style-name")
            if (props == null) {
                out.putIfAbsent(name, StyleProps(null, null, null, parent))
                continue
            }
            val weight = attr(props, "font-weight")
            val font = attr(props, "font-style")
            val underline = attr(props, "text-underline-style")
            out[name] = StyleProps(
                bold = weight?.let { it.equals("bold", true) || it == "700" },
                italic = font?.let { it.equals("italic", true) || it.equals("oblique", true) },
                underline = underline?.let { !it.equals("none", true) },
                parent = parent,
            )
        }
        return out
    }

    private fun effective(styles: Map<String, StyleProps>, name: String): Triple<Boolean, Boolean, Boolean> {
        var bold: Boolean? = null
        var italic: Boolean? = null
        var underline: Boolean? = null
        var current: String? = name
        var guard = 0
        while (current != null && guard++ < 8) {
            val props = styles[current] ?: break
            if (bold == null) bold = props.bold
            if (italic == null) italic = props.italic
            if (underline == null) underline = props.underline
            current = props.parent
        }
        return Triple(bold == true, italic == true, underline == true)
    }

    private fun headingLevel(value: String): Int {
        val match = Regex("(?i)heading\\s*([1-6])").find(value) ?: return 0
        return match.groupValues[1].toInt()
    }

    private fun flagOn(node: Element): Boolean {
        val value = attr(node, "val") ?: return true
        return value != "0" && !value.equals("false", true) && !value.equals("off", true) && !value.equals("none", true)
    }

    private fun underlineOn(node: Element): Boolean {
        val value = attr(node, "val") ?: return true
        return value != "0" && !value.equals("none", true) && !value.equals("false", true)
    }

    private fun textOf(node: Node): String {
        val out = StringBuilder()
        fun walk(n: Node) {
            when {
                n.nodeType == Node.TEXT_NODE && local(n.parentNode) == "t" -> out.append(n.nodeValue)
                n is Element && (local(n) == "p" || local(n) == "h" || local(n) == "br") && out.isNotEmpty() && !out.endsWith('\n') -> {
                    if (local(n) == "br") out.append('\n')
                }
            }
            if (n is Element && (local(n) == "p" || local(n) == "h") && out.isNotEmpty() && !out.endsWith('\n')) out.append('\n')
            val kids = n.childNodes
            for (i in 0 until kids.length) walk(kids.item(i))
        }
        walk(node)
        return out.toString().trim()
    }

    private fun xmlText(xml: ByteArray): String =
        xml.decodeToString().replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()

    private fun parseXml(bytes: ByteArray): org.w3c.dom.Document? = try {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        runCatching { factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        factory.isExpandEntityReferences = false
        factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    } catch (_: Exception) {
        null
    }

    private fun elements(node: Node): List<Element> = childNodes(node).filterIsInstance<Element>()

    private fun elementsDeep(node: Node): List<Element> = buildList {
        fun walk(n: Node) {
            if (n is Element) add(n)
            val kids = n.childNodes
            for (i in 0 until kids.length) walk(kids.item(i))
        }
        walk(node)
    }

    private fun childNodes(node: Node): List<Node> {
        val kids = node.childNodes
        return List(kids.length) { kids.item(it) }
    }

    private fun local(node: Node?): String {
        if (node == null) return ""
        val name = node.localName ?: node.nodeName
        return name.substringAfter(':')
    }

    private fun parentLocal(node: Node): String = local(node.parentNode)

    private fun attr(node: Element, localName: String): String? {
        val attrs = node.attributes ?: return null
        for (i in 0 until attrs.length) {
            val item = attrs.item(i)
            val name = item.localName ?: item.nodeName.substringAfter(':')
            if (name == localName) return item.nodeValue
        }
        return null
    }

    private fun outer(node: Node): String = buildString { writeNode(node) }

    private fun StringBuilder.writeNode(node: Node) {
        when (node.nodeType) {
            Node.TEXT_NODE -> append(escape(node.nodeValue ?: ""))
            Node.ELEMENT_NODE -> {
                append('<').append(node.nodeName)
                val attrs = node.attributes
                if (attrs != null) {
                    for (i in 0 until attrs.length) {
                        val item = attrs.item(i)
                        append(' ').append(item.nodeName).append("=\"").append(escape(item.nodeValue ?: "")).append('"')
                    }
                }
                val kids = node.childNodes
                if (kids.length == 0) append("/>")
                else {
                    append('>')
                    for (i in 0 until kids.length) writeNode(kids.item(i))
                    append("</").append(node.nodeName).append('>')
                }
            }
        }
    }

    private fun escape(text: String): String = buildString(text.length) {
        for (c in text) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                else -> append(c)
            }
        }
    }

    private fun hasEntry(bytes: ByteArray, name: String): Boolean = entry(bytes, name) != null

    private fun entry(bytes: ByteArray, name: String): ByteArray? {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val next = zip.nextEntry ?: return null
                if (next.name.equals(name, ignoreCase = true)) return zip.readBytes()
            }
        }
    }

    fun rewriteZip(original: ByteArray, replace: Map<String, ByteArray>, add: Map<String, ByteArray> = emptyMap()): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zipOut ->
            val seen = HashSet<String>()
            ZipInputStream(ByteArrayInputStream(original)).use { zipIn ->
                while (true) {
                    val next = zipIn.nextEntry ?: break
                    if (next.isDirectory) continue
                    val name = next.name
                    seen += name
                    val data = replace.entries.firstOrNull { it.key.equals(name, true) }?.value ?: zipIn.readBytes()
                    put(zipOut, name, data, stored = name == "mimetype")
                }
            }
            for ((name, data) in add) if (seen.none { it.equals(name, true) }) put(zipOut, name, data, stored = name == "mimetype")
            for ((name, data) in replace) if (seen.none { it.equals(name, true) }) put(zipOut, name, data, stored = false)
        }
        return out.toByteArray()
    }

    private fun put(zip: ZipOutputStream, name: String, data: ByteArray, stored: Boolean) {
        val entry = ZipEntry(name)
        if (stored) {
            val crc = CRC32()
            crc.update(data)
            entry.method = ZipEntry.STORED
            entry.size = data.size.toLong()
            entry.crc = crc.value
        }
        zip.putNextEntry(entry)
        zip.write(data)
        zip.closeEntry()
    }
}
