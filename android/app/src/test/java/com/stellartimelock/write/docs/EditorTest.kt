// Copyright (c) 2026 StellarTimeLock. All rights reserved.
package com.stellartimelock.write.docs

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ported from stellartimelock/FILES EditorTest at commit d3ac731 (PR #48, FILES+ 2.6.2).
 * The binary .doc fixture stays in FILES; Write's older-Word fallback is read-only.
 */
class EditorTest {
    @Test
    fun shrinkAndEmptySavesAskFirst() {
        assertFalse(SafeSave.needsConfirm(0, 0))
        assertFalse(SafeSave.needsConfirm(100, 80))
        assertTrue(SafeSave.needsConfirm(100, 0))
        assertTrue(SafeSave.needsConfirm(100, 40))
        assertFalse(SafeSave.needsConfirm(40, 10))
    }

    @Test
    fun replaceKeepsABackupAndLeavesTheOriginalWhenUnconfirmed() {
        val dir = tempDir()
        val backup = File(dir, "StellarTimeLock backups/Write/Backups")
        val target = File(dir, "note.txt")
        target.writeText("hello world, this is the original note")
        val smaller = "hi".toByteArray()
        val asked = FileReplace.replace(target, backup, smaller, confirmed = false, stamp = "t")
        assertTrue(asked is ReplaceResult.NeedsConfirm)
        assertEquals("hello world, this is the original note", target.readText())
        assertTrue(backup.list().isNullOrEmpty())

        val saved = FileReplace.replace(target, backup, "rewritten note text here".toByteArray(), confirmed = true, stamp = "t")
        assertTrue(saved is ReplaceResult.Saved)
        assertEquals("rewritten note text here", target.readText())
        val copies = backup.listFiles()!!.toList()
        assertEquals(1, copies.size)
        assertEquals("hello world, this is the original note", copies[0].readText())
        assertFalse(File(target.parentFile, ".note.txt.saving").exists())
    }

    @Test
    fun failedBackupDoesNotTouchTheFile() {
        val dir = tempDir()
        val target = File(dir, "note.txt")
        target.writeText("stay")
        val blocked = File(dir, "not-a-folder")
        blocked.writeText("x")
        val result = FileReplace.replace(target, blocked, "new".toByteArray(), confirmed = true, stamp = "t")
        assertTrue(result is ReplaceResult.Failed)
        assertEquals("stay", target.readText())
    }

    @Test
    fun docxRoundTripKeepsUntouchedPartsAndFormatting() {
        val png = "PNG-BYTES".toByteArray()
        val footer = "<w:ftr>Footer stays</w:ftr>".toByteArray()
        val document = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p>
                  <w:pPr><w:pStyle w:val="Heading1"/></w:pPr>
                  <w:r><w:t>Title</w:t></w:r>
                </w:p>
                <w:p>
                  <w:r>
                    <w:rPr><w:b/><w:color w:val="FF0000"/></w:rPr>
                    <w:t>Bold red</w:t>
                  </w:r>
                  <w:r><w:t> tail</w:t></w:r>
                </w:p>
                <w:sectPr><w:pgSz w:w="12240" w:h="15840"/></w:sectPr>
              </w:body>
            </w:document>
        """.trimIndent()
        val original = zip(
            "word/document.xml" to document.toByteArray(),
            "word/footer1.xml" to footer,
            "word/media/pic.png" to png,
            "[Content_Types].xml" to "<Types></Types>".toByteArray(),
        )
        val opened = WordFiles.open("a.docx", original)
        assertTrue(opened is WordOpen.Editable)
        val doc = (opened as WordOpen.Editable).doc
        assertEquals("Title", doc.paragraphs[0].plain())
        assertEquals(1, doc.paragraphs[0].heading)
        assertTrue(doc.paragraphs[1].runs[0].bold)
        assertTrue(doc.paragraphs[1].runs[0].extraRpr.contains("FF0000"))
        val edited = doc.copy(
            paragraphs = listOf(
                doc.paragraphs[0].withText("Renamed"),
                doc.paragraphs[1],
            ),
        )
        val saved = WordFiles.write(original, edited)
        val again = WordFiles.open("a.docx", saved) as WordOpen.Editable
        assertEquals("Renamed", again.doc.paragraphs[0].plain())
        assertEquals(1, again.doc.paragraphs[0].heading)
        assertEquals("Bold red tail", again.doc.paragraphs[1].plain())
        assertTrue(again.doc.paragraphs[1].runs[0].bold)
        assertTrue(again.doc.paragraphs[1].runs[0].extraRpr.contains("FF0000"))
        assertEquals("<w:ftr>Footer stays</w:ftr>", entryText(saved, "word/footer1.xml"))
        assertTrue(entryBytes(saved, "word/media/pic.png").contentEquals(png))
        assertTrue(entryText(saved, "word/document.xml").contains("pgSz"))
    }

    @Test
    fun docxWithATableStaysReadOnly() {
        val document = """
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>Before</w:t></w:r></w:p>
                <w:tbl><w:tr><w:tc><w:p><w:r><w:t>Cell</w:t></w:r></w:p></w:tc></w:tr></w:tbl>
              </w:body>
            </w:document>
        """.trimIndent()
        val opened = WordFiles.open("a.docx", zip("word/document.xml" to document.toByteArray()))
        assertTrue(opened is WordOpen.ReadOnly)
        val read = opened as WordOpen.ReadOnly
        assertEquals(DocEdit.UNSAFE, read.note)
        assertTrue(read.text.contains("Before"))
    }

    @Test
    fun odtRoundTripKeepsAnUntouchedEntry() {
        val content = """
            <?xml version="1.0" encoding="UTF-8"?>
            <office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0" xmlns:style="urn:oasis:names:tc:opendocument:xmlns:style:1.0" xmlns:fo="urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0">
              <office:automatic-styles>
                <style:style style:name="Bold" style:family="text">
                  <style:text-properties fo:font-weight="bold"/>
                </style:style>
              </office:automatic-styles>
              <office:body>
                <office:text>
                  <text:h text:outline-level="1">Heading</text:h>
                  <text:p>Hello <text:span text:style-name="Bold">there</text:span></text:p>
                  <text:list text:style-name="List_1">
                    <text:list-item><text:p>One</text:p></text:list-item>
                  </text:list>
                </office:text>
              </office:body>
            </office:document-content>
        """.trimIndent()
        val extra = "PICTURE".toByteArray()
        val original = zip(
            "mimetype" to "application/vnd.oasis.opendocument.text".toByteArray(),
            "content.xml" to content.toByteArray(),
            "Pictures/a.png" to extra,
        )
        val opened = WordFiles.open("a.odt", original) as WordOpen.Editable
        assertEquals(1, opened.doc.paragraphs[0].heading)
        assertTrue(opened.doc.paragraphs[1].runs.any { it.bold && it.text == "there" })
        assertEquals(ListKind.BULLET, opened.doc.paragraphs[2].list)
        val edited = opened.doc.copy(
            paragraphs = opened.doc.paragraphs.toMutableList().also { list ->
                list[1] = list[1].withText("Hello friend")
            },
        )
        val saved = WordFiles.write(original, edited)
        val again = WordFiles.open("a.odt", saved) as WordOpen.Editable
        assertTrue(again.doc.plain().contains("Hello friend"))
        assertEquals(1, again.doc.paragraphs[0].heading)
        assertTrue(entryBytes(saved, "Pictures/a.png").contentEquals(extra))
    }

    @Test
    fun odtWithAFrameStaysReadOnly() {
        val content = """
            <office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0" xmlns:draw="urn:oasis:names:tc:opendocument:xmlns:drawing:1.0">
              <office:body><office:text>
                <text:p>Words</text:p>
                <draw:frame><draw:image/></draw:frame>
              </office:text></office:body>
            </office:document-content>
        """.trimIndent()
        val opened = WordFiles.open("a.odt", zip("content.xml" to content.toByteArray()))
        assertTrue(opened is WordOpen.ReadOnly)
        assertEquals(DocEdit.UNSAFE, (opened as WordOpen.ReadOnly).note)
    }

    @Test
    fun rtfRoundTripKeepsBoldAndFontTable() {
        val rtf = "{\\rtf1\\ansi\\deff0{\\fonttbl{\\f0 Calibri;}}\\pard\\plain\\f0\\fs24 Hello \\b bold\\b0  world\\par}"
        val opened = WordFiles.open("a.rtf", rtf.toByteArray())
        assertTrue(opened.toString(), opened is WordOpen.Editable)
        val doc = (opened as WordOpen.Editable).doc
        assertTrue(doc.plain(), doc.plain().contains("Hello") && doc.plain().contains("bold"))
        assertTrue(doc.paragraphs[0].runs.any { it.bold && it.text.contains("bold") })
        val edited = doc.copy(paragraphs = listOf(doc.paragraphs[0].withText(doc.plain().replace("Hello", "Hi"))))
        val saved = String(WordFiles.write(rtf.toByteArray(), edited))
        assertTrue(saved, saved.contains("\\fonttbl"))
        assertTrue(saved, saved.contains("Hi"))
        assertTrue(saved, saved.contains("\\b"))
        assertTrue(saved, saved.contains("\\fs24"))
        val again = WordFiles.open("a.rtf", saved.toByteArray()) as WordOpen.Editable
        assertTrue(again.doc.plain().contains("Hi"))
        assertTrue(again.doc.paragraphs[0].runs.any { it.bold })
    }

    @Test
    fun rtfWithAPictureStaysReadOnly() {
        val rtf = "{\\rtf1\\ansi Hello {\\pict\\pngblip abc} there\\par}"
        val opened = WordFiles.open("a.rtf", rtf.toByteArray())
        assertTrue(opened is WordOpen.ReadOnly)
        assertEquals(DocEdit.UNSAFE, (opened as WordOpen.ReadOnly).note)
        assertTrue((opened as WordOpen.ReadOnly).text.contains("Hello"))
    }

    @Test
    fun oldDocOpensReadOnly() {
        val session = DocEdit.open("word.doc", byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte()), truncated = false)
        assertTrue(session.readOnly)
        assertEquals(DocEdit.DOC_NOTE, session.note)
        assertTrue(session.proportional)
    }

    @Test
    fun plainTextKeepsCrlfOnSave() {
        val session = DocEdit.open("a.txt", "a\r\nb".toByteArray(), truncated = false, mimeType = "text/plain")
        assertFalse(session.readOnly)
        assertTrue(session.crlf)
        assertEquals("a\nb", session.text)
        assertTrue(DocEdit.plainBytes(session, "a\nc").contentEquals("a\r\nc".toByteArray()))
    }

    @Test
    fun editingARunLeavesTheOtherRunAlone() {
        val paragraph = WordParagraph(
            listOf(
                WordRun("Hello ", extraRpr = "<w:color w:val=\"00FF00\"/>"),
                WordRun("bold", bold = true),
            ),
        )
        val edited = paragraph.withText("Hello! bold")
        assertEquals("Hello! ", edited.runs[0].text)
        assertTrue(edited.runs[0].extraRpr.contains("00FF00"))
        assertEquals("bold", edited.runs[1].text)
        assertTrue(edited.runs[1].bold)
    }

    @Test
    fun codeFileOpensAsPlainText() {
        val session = DocEdit.open("Main.kt", "fun main() {}\n".toByteArray(), truncated = false)
        assertFalse(session.readOnly)
        assertEquals("fun main() {}\n", session.text)
        assertFalse(session.proportional)
    }

    private fun tempDir(): File = File.createTempFile("write-edit", "").apply {
        delete()
        mkdirs()
    }

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, data) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun entryText(zip: ByteArray, name: String): String = String(entryBytes(zip, name))

    private fun entryBytes(zip: ByteArray, name: String): ByteArray {
        java.util.zip.ZipInputStream(zip.inputStream()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: error("missing $name")
                if (entry.name == name) return input.readBytes()
            }
        }
    }
}
