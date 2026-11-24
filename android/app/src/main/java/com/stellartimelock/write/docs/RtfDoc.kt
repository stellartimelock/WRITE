// Copyright (c) 2026 StellarTimeLock. All rights reserved.
package com.stellartimelock.write.docs

import com.rtfparserkit.parser.RtfListenerAdaptor
import com.rtfparserkit.parser.RtfStreamSource
import com.rtfparserkit.parser.standard.StandardRtfParser
import com.rtfparserkit.rtf.Command
import java.io.ByteArrayInputStream

/**
 * Copied from stellartimelock/FILES main, commit d3ac731 (PR #48, FILES+ 2.6.2).
 * Not a shared module. Write does not depend on FILES.
 *
 * RTF via rtfparserkit. Simple text (with bold, italic, underline, headings, lists)
 * is written back with the original font table and the run's other controls.
 * Pictures, tables, fields, headers, and embedded objects stay read-only.
 */
internal object RtfDoc {
    private val SKIP = setOf(
        Command.fonttbl, Command.colortbl, Command.stylesheet, Command.info,
        Command.listtable, Command.listoverridetable, Command.listtext,
        Command.pntext, Command.pntxtb, Command.generator, Command.latentstyles,
        Command.colorschememapping, Command.datastore, Command.themedata, Command.xmlnstbl,
    )
    private val UNSAFE = setOf(
        Command.pict, Command.shppict, Command.`object`, Command.objdata, Command.field,
        Command.formfield, Command.footnote, Command.annotation, Command.shp,
        Command.header, Command.footer, Command.headerf, Command.footerf,
        Command.headerl, Command.headerr, Command.footerl, Command.footerr,
    )

    fun open(bytes: ByteArray): WordOpen {
        val listener = Collect(rtfListKinds(String(bytes, Charsets.ISO_8859_1)))
        try {
            StandardRtfParser().parse(RtfStreamSource(ByteArrayInputStream(bytes)), listener)
        } catch (_: Exception) {
            return WordOpen.ReadOnly("", DocEdit.UNSAFE)
        }
        if (listener.unsafe) return WordOpen.ReadOnly(listener.captured.trim().toString(), DocEdit.UNSAFE)
        val paragraphs = listener.finish()
        return WordOpen.Editable(WordDoc(paragraphs.ifEmpty { listOf(WordParagraph()) }, WordDoc.Kind.RTF))
    }

    fun write(original: ByteArray, doc: WordDoc): ByteArray {
        val raw = String(original, Charsets.ISO_8859_1)
        val header = buildString {
            append("{\\rtf1\\ansi\\deff0")
            slice(raw, "fonttbl")?.let { append(it) }
            slice(raw, "colortbl")?.let { append(it) }
            slice(raw, "stylesheet")?.let { append(it) }
            slice(raw, "listtable")?.let { append(it) }
            slice(raw, "listoverridetable")?.let { append(it) }
        }
        val body = buildString {
            for (paragraph in doc.paragraphs) {
                append("\\pard\\plain")
                append(paragraph.rtfPara)
                if (paragraph.heading in 1..9 && !paragraph.rtfPara.contains("\\outlinelevel")) {
                    append("\\outlinelevel").append(paragraph.heading - 1)
                }
                if (paragraph.list != ListKind.NONE) {
                    when {
                        paragraph.rtfList.isNotEmpty() -> append(paragraph.rtfList)
                        paragraph.list == ListKind.NUMBER -> append("{\\*\\pn\\pnlvlbody}")
                        else -> append("{\\*\\pn\\pnlvlblt}")
                    }
                }
                val runs = paragraph.runs.ifEmpty { listOf(WordRun("")) }
                for (run in runs) {
                    append("\\plain")
                    append(run.rtfPrefix)
                    if (run.bold) append("\\b")
                    if (run.italic) append("\\i")
                    if (run.underline) append("\\ul")
                    append(' ')
                    append(escape(run.text))
                }
                append("\\par")
            }
            append('}')
        }
        return (header + body).toByteArray(Charsets.ISO_8859_1)
    }

    fun preview(bytes: ByteArray, limit: Int): OfficeView = when (val opened = open(bytes)) {
        is WordOpen.Editable -> WordView.layout(opened.doc.paragraphs, limit)
        is WordOpen.ReadOnly -> {
            val text = opened.text
            val lines = if (text.isEmpty()) emptyList() else text.split('\n').map { OfficeLine(it) }
            OfficeView(lines, text.length >= limit)
        }
    }

    /** `\lsN` in the body points at a list override, which points at a list whose first level is a bullet or a number. */
    private fun rtfListKinds(raw: String): Map<Int, ListKind> {
        val idKind = HashMap<Int, ListKind>()
        val defs = Regex("""(?<![A-Za-z])\\list(?![A-Za-z])([\s\S]{0,4000}?)\\listid(-?\d+)""")
        val nfc = Regex("""\\levelnfc(-?\d+)""")
        for (match in defs.findAll(raw)) {
            val id = match.groupValues[2].toIntOrNull() ?: continue
            val format = nfc.find(match.groupValues[1])?.groupValues?.get(1)?.toIntOrNull() ?: continue
            idKind.putIfAbsent(id, if (format == 23) ListKind.BULLET else ListKind.NUMBER)
        }
        val out = HashMap<Int, ListKind>()
        val overrides = Regex("""\\listoverride\s*\\listid(-?\d+)\s*(?:\\listoverridecount-?\d+\s*)?\\ls(-?\d+)""")
        for (match in overrides.findAll(raw)) {
            val id = match.groupValues[1].toIntOrNull() ?: continue
            val ls = match.groupValues[2].toIntOrNull() ?: continue
            idKind[id]?.let { out[ls] = it }
        }
        return out
    }

    private fun slice(raw: String, name: String): String? {
        val start = raw.indexOf("{\\$name")
        if (start < 0) return null
        var depth = 0
        for (i in start until raw.length) {
            when (raw[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return raw.substring(start, i + 1)
                }
            }
        }
        return null
    }

    private fun escape(text: String): String = buildString {
        for (c in text) {
            when (c) {
                '\\', '{', '}' -> append('\\').append(c)
                '\t' -> append("\\tab ")
                else -> if (c.code in 32..126) append(c) else append("\\u").append(c.code).append('?')
            }
        }
    }

    private class Collect(private val lsKinds: Map<Int, ListKind>) : RtfListenerAdaptor() {
        var unsafe = false
        val captured = StringBuilder()
        private val paragraphs = mutableListOf<ParagraphBuild>()
        private var skipDepth = -1
        private var depth = 0
        private var bold = false
        private var italic = false
        private var underline = false
        private var heading = 0
        private var list = ListKind.NONE
        private val para = StringBuilder()
        private val listCtl = StringBuilder()
        private val prefix = StringBuilder()
        private val text = StringBuilder()
        private var runPrefix = ""

        fun finish(): List<WordParagraph> {
            flushRun()
            if (open != null) flushParagraph()
            return paragraphs.map { it.toParagraph() }
        }

        override fun processGroupStart() {
            depth++
        }

        override fun processGroupEnd() {
            if (skipDepth == depth) skipDepth = -1
            depth--
        }

        override fun processString(string: String) {
            if (unsafe) return
            if (skipDepth >= 0) return
            if (text.isEmpty()) runPrefix = prefix.toString()
            text.append(string)
            captured.append(string)
        }

        override fun processCommand(command: Command, parameter: Int, hasParameter: Boolean, optional: Boolean) {
            if (unsafe) return
            if (skipDepth >= 0) return
            if (command in UNSAFE || command == Command.bin || command == Command.intbl || command == Command.trowd) {
                unsafe = true
                return
            }
            if (command.commandName == "pn") return
            if (command in SKIP || (optional && command !in setOf(Command.b, Command.i, Command.ul))) {
                skipDepth = depth
                return
            }
            when (command) {
                Command.par -> {
                    flushRun()
                    if (open == null) open = ParagraphBuild()
                    flushParagraph()
                    captured.append('\n')
                }
                Command.pard -> {
                    flushRun()
                    para.clear()
                    listCtl.clear()
                    heading = 0
                    list = ListKind.NONE
                }
                Command.plain -> {
                    flushRun()
                    bold = false
                    italic = false
                    underline = false
                    prefix.clear()
                }
                Command.b -> setBold(if (hasParameter) parameter != 0 else !bold)
                Command.i -> setItalic(if (hasParameter) parameter != 0 else !italic)
                Command.ul -> setUnderline(if (hasParameter) parameter != 0 else !underline)
                Command.ulnone -> setUnderline(false)
                Command.tab -> processString("\t")
                Command.line -> processString("\n")
                Command.outlinelevelN -> if (hasParameter) heading = parameter + 1
                Command.ls -> {
                    val known = if (hasParameter) lsKinds[parameter] else null
                    list = known ?: if (list == ListKind.NONE) ListKind.BULLET else list
                    listCtl.append('\\').append(command.commandName)
                    if (hasParameter) listCtl.append(parameter)
                }
                Command.ilvl -> {
                    if (list == ListKind.NONE) list = ListKind.BULLET
                    listCtl.append('\\').append(command.commandName)
                    if (hasParameter) listCtl.append(parameter)
                }
                Command.pnlvlblt -> list = ListKind.BULLET
                Command.pnlvlbody -> list = ListKind.NUMBER
                else -> {
                    if (text.isNotEmpty()) flushRun()
                    if (isParagraph(command)) {
                        para.append('\\').append(command.commandName)
                        if (hasParameter) para.append(parameter)
                    } else {
                        prefix.append('\\').append(command.commandName)
                        if (hasParameter) prefix.append(parameter)
                    }
                }
            }
        }

        private fun setBold(on: Boolean) {
            if (on == bold) return
            flushRun()
            bold = on
        }

        private fun setItalic(on: Boolean) {
            if (on == italic) return
            flushRun()
            italic = on
        }

        private fun setUnderline(on: Boolean) {
            if (on == underline) return
            flushRun()
            underline = on
        }

        private fun flushRun() {
            if (text.isEmpty() && runPrefix.isEmpty()) {
                prefix.clear()
                return
            }
            current().runs += WordRun(
                text = text.toString(),
                bold = bold,
                italic = italic,
                underline = underline,
                rtfPrefix = runPrefix.ifEmpty { prefix.toString() },
            )
            text.clear()
            prefix.clear()
            runPrefix = ""
        }

        private fun flushParagraph() {
            val built = open ?: return
            built.heading = heading
            built.list = list
            built.para = para.toString()
            built.listCtl = listCtl.toString()
            if (built.runs.isEmpty()) built.runs += WordRun("")
            paragraphs += built
            open = null
        }

        private var open: ParagraphBuild? = null

        private fun current(): ParagraphBuild = open ?: ParagraphBuild().also { open = it }

        private fun isParagraph(command: Command): Boolean {
            val name = command.commandName
            return name in PARA || name.startsWith("sa") || name.startsWith("sb") || name.startsWith("sl") ||
                name.startsWith("fi") || name.startsWith("li") || name.startsWith("ri") || name.startsWith("qc") ||
                name.startsWith("ql") || name.startsWith("qr") || name.startsWith("qj")
        }

        private class ParagraphBuild {
            val runs = mutableListOf<WordRun>()
            var heading = 0
            var list = ListKind.NONE
            var para = ""
            var listCtl = ""
            fun toParagraph() = WordParagraph(runs.toList(), heading, list, rtfPara = para, rtfList = listCtl)
        }

        private companion object {
            val PARA = setOf("pard", "qc", "ql", "qr", "qj", "fi", "li", "ri", "sb", "sa", "sl", "slmult", "contextualspace")
        }
    }
}
