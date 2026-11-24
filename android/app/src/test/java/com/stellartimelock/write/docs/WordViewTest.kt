// Copyright (c) 2026 StellarTimeLock. All rights reserved.
package com.stellartimelock.write.docs

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ported from stellartimelock/FILES WordViewTest at commit d3ac731 (PR #48, FILES+ 2.6.2).
 */
class WordViewTest {
    @Test
    fun docxParsesParagraphsHeadingsAndLists() {
        val opened = WordFiles.open("a.docx", sample())
        assertTrue(opened is WordOpen.Editable)
        val doc = (opened as WordOpen.Editable).doc
        assertEquals(6, doc.paragraphs.size)
        assertEquals(1, doc.paragraphs[0].heading)
        assertEquals("Title", doc.paragraphs[0].plain())
        assertEquals(ListKind.NONE, doc.paragraphs[0].list)
        assertEquals("Hello\nthere", doc.paragraphs[1].plain())
        assertEquals(ListKind.BULLET, doc.paragraphs[2].list)
        assertEquals("One", doc.paragraphs[2].plain())
        assertEquals("1", doc.paragraphs[2].numId)
        assertEquals(ListKind.BULLET, doc.paragraphs[3].list)
        assertEquals("Two", doc.paragraphs[3].plain())
        assertEquals(ListKind.NUMBER, doc.paragraphs[4].list)
        assertEquals("2", doc.paragraphs[4].numId)
        assertEquals("First", doc.paragraphs[4].plain())
        assertEquals(ListKind.NUMBER, doc.paragraphs[5].list)
        assertEquals("Second", doc.paragraphs[5].plain())
    }

    @Test
    fun docxViewerKeepsParagraphsHeadingsListsAndBreaks() {
        val text = WriteDocs.extractOffice(sample(), "a.docx")
        assertEquals(
            """
            Title

            Hello
            there

            • One
            • Two

            1. First
            2. Second
            """.trimIndent(),
            text,
        )
    }

    @Test
    fun savingKeepsBulletsAndNumbers() {
        val original = sample()
        val opened = WordFiles.open("a.docx", original) as WordOpen.Editable
        val edited = opened.doc.copy(
            paragraphs = opened.doc.paragraphs.toMutableList().also { paragraphs ->
                paragraphs[2] = paragraphs[2].withText("Apples")
            },
        )
        val saved = WordFiles.write(original, edited)
        val again = WordFiles.open("a.docx", saved) as WordOpen.Editable
        assertEquals("Apples", again.doc.paragraphs[2].plain())
        assertEquals(ListKind.BULLET, again.doc.paragraphs[2].list)
        assertEquals(ListKind.BULLET, again.doc.paragraphs[3].list)
        assertEquals(ListKind.NUMBER, again.doc.paragraphs[4].list)
        assertEquals(ListKind.NUMBER, again.doc.paragraphs[5].list)
        assertEquals(1, again.doc.paragraphs[0].heading)
        val shown = WriteDocs.extractOffice(saved, "a.docx")
        assertTrue(shown!!.contains("• Apples"))
        assertTrue(shown.contains("1. First"))
        assertTrue(shown.contains("2. Second"))
    }

    @Test
    fun styleNameAloneStillShowsABulletAndSurvivesSave() {
        val document = """
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p>
                  <w:pPr><w:pStyle w:val="ListBullet"/></w:pPr>
                  <w:r><w:t>Apples</w:t></w:r>
                </w:p>
              </w:body>
            </w:document>
        """.trimIndent()
        val original = zip("word/document.xml" to document.toByteArray())
        val opened = WordFiles.open("a.docx", original) as WordOpen.Editable
        assertEquals(ListKind.BULLET, opened.doc.paragraphs[0].list)
        val saved = WordFiles.write(original, opened.doc)
        val again = WordFiles.open("a.docx", saved) as WordOpen.Editable
        assertEquals(ListKind.BULLET, again.doc.paragraphs[0].list)
        assertEquals("• Apples", WriteDocs.extractOffice(saved, "a.docx"))
    }

    @Test
    fun viewerReloadsTheFileThatWasSaved() {
        assertTrue(PreviewReload.shouldReload("content://docs/1", "content://docs/1"))
        assertFalse(PreviewReload.shouldReload(null, "content://docs/1"))
        assertFalse(PreviewReload.shouldReload("", "content://docs/1"))
        assertFalse(PreviewReload.shouldReload("content://docs/2", "content://docs/1"))

        val original = sample()
        val before = WriteDocs.extractOffice(original, "a.docx")
        val opened = WordFiles.open("a.docx", original) as WordOpen.Editable
        val edited = opened.doc.copy(
            paragraphs = opened.doc.paragraphs.toMutableList().also { paragraphs ->
                paragraphs[0] = paragraphs[0].withText("Renamed")
            },
        )
        val saved = WordFiles.write(original, edited)
        val after = WriteDocs.extractOffice(saved, "a.docx")
        assertNotEquals(before, after)
        assertTrue(after!!.startsWith("Renamed"))
        assertFalse(after.contains("Title"))
        assertTrue(before!!.contains("Title"))
    }

    @Test
    fun odtAndRtfViewerKeepParagraphsAndLists() {
        val content = """
            <office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0" xmlns:style="urn:oasis:names:tc:opendocument:xmlns:style:1.0">
              <office:automatic-styles>
                <text:list-style style:name="Numbered">
                  <text:list-level-style-number text:level="1"/>
                </text:list-style>
              </office:automatic-styles>
              <office:body><office:text>
                <text:h text:outline-level="1">Title</text:h>
                <text:p>Hello<text:line-break/>there</text:p>
                <text:list text:style-name="Numbered">
                  <text:list-item><text:p>First</text:p></text:list-item>
                  <text:list-item><text:p>Second</text:p></text:list-item>
                </text:list>
              </office:text></office:body>
            </office:document-content>
        """.trimIndent()
        val odt = zip("content.xml" to content.toByteArray())
        val shown = WriteDocs.extractOffice(odt, "a.odt")
        assertEquals(
            """
            Title

            Hello
            there

            1. First
            2. Second
            """.trimIndent(),
            shown,
        )
        val opened = WordFiles.open("a.odt", odt) as WordOpen.Editable
        assertEquals(ListKind.NUMBER, opened.doc.paragraphs[2].list)
        val saved = WordFiles.write(odt, opened.doc)
        val again = WordFiles.open("a.odt", saved) as WordOpen.Editable
        assertEquals(ListKind.NUMBER, again.doc.paragraphs[2].list)
        assertEquals(ListKind.NUMBER, again.doc.paragraphs[3].list)

        val rtf = "{\\rtf1\\ansi Hello\\par World\\par}"
        assertEquals("Hello\n\nWorld", WriteDocs.extractOffice(rtf.toByteArray(), "a.rtf"))
    }

    private fun sample(): ByteArray {
        val document = """
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p>
                  <w:pPr><w:pStyle w:val="Heading1"/></w:pPr>
                  <w:r><w:t>Title</w:t></w:r>
                </w:p>
                <w:p>
                  <w:r><w:t>Hello</w:t></w:r>
                  <w:r><w:br/></w:r>
                  <w:r><w:t>there</w:t></w:r>
                </w:p>
                <w:p>
                  <w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr></w:pPr>
                  <w:r><w:t>One</w:t></w:r>
                </w:p>
                <w:p>
                  <w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr></w:pPr>
                  <w:r><w:t>Two</w:t></w:r>
                </w:p>
                <w:p>
                  <w:pPr><w:pStyle w:val="ListNumber"/></w:pPr>
                  <w:r><w:t>First</w:t></w:r>
                </w:p>
                <w:p>
                  <w:pPr><w:pStyle w:val="ListNumber"/></w:pPr>
                  <w:r><w:t>Second</w:t></w:r>
                </w:p>
              </w:body>
            </w:document>
        """.trimIndent()
        val numbering = """
            <w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:abstractNum w:abstractNumId="10">
                <w:lvl w:ilvl="0"><w:numFmt w:val="bullet"/></w:lvl>
              </w:abstractNum>
              <w:abstractNum w:abstractNumId="11">
                <w:lvl w:ilvl="0"><w:numFmt w:val="decimal"/></w:lvl>
              </w:abstractNum>
              <w:num w:numId="1"><w:abstractNumId w:val="10"/></w:num>
              <w:num w:numId="2"><w:abstractNumId w:val="11"/></w:num>
            </w:numbering>
        """.trimIndent()
        val styles = """
            <w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:style w:type="paragraph" w:styleId="ListParagraph">
                <w:name w:val="List Paragraph"/>
                <w:pPr><w:numPr><w:numId w:val="2"/><w:ilvl w:val="0"/></w:numPr></w:pPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="ListNumber">
                <w:name w:val="List Number"/>
                <w:basedOn w:val="ListParagraph"/>
              </w:style>
            </w:styles>
        """.trimIndent()
        return zip(
            "word/document.xml" to document.toByteArray(),
            "word/numbering.xml" to numbering.toByteArray(),
            "word/styles.xml" to styles.toByteArray(),
        )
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
}
