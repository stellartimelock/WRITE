// Copyright (c) 2026 StellarTimeLock. All rights reserved.
package com.stellartimelock.write.docs

/**
 * Copied from stellartimelock/FILES main, commit d3ac731 (PR #48, FILES+ 2.6.2).
 * Not a shared module. Write does not depend on FILES.
 */

/** Opens a word-processing file, or says it has to stay read-only. */
object WordFiles {
    fun open(name: String, bytes: ByteArray): WordOpen {
        if (bytes.isEmpty()) return WordOpen.ReadOnly("", "This file is empty.")
        return when (DocEdit.extension(name)) {
            "docx" -> WordPackage.openDocx(bytes)
            "odt" -> WordPackage.openOdt(bytes)
            "rtf" -> RtfDoc.open(bytes)
            else -> WordOpen.ReadOnly("", DocEdit.DOC_NOTE)
        }
    }

    fun write(original: ByteArray, doc: WordDoc): ByteArray = when (doc.kind) {
        WordDoc.Kind.DOCX -> WordPackage.writeDocx(original, doc)
        WordDoc.Kind.ODT -> WordPackage.writeOdt(original, doc)
        WordDoc.Kind.RTF -> RtfDoc.write(original, doc)
    }

    /** Viewer text for docx, odt, and rtf, with paragraphs, headings, and lists kept. */
    fun preview(name: String, bytes: ByteArray, limit: Int = WriteDocs.TEXT_LIMIT): OfficeView? {
        if (bytes.isEmpty()) return OfficeView(emptyList(), false)
        return when (DocEdit.extension(name)) {
            "docx", "docm", "dotx", "dotm" -> WordPackage.previewDocx(bytes, limit)
            "odt", "ott" -> WordPackage.previewOdt(bytes, limit)
            "rtf" -> RtfDoc.preview(bytes, limit)
            else -> null
        }
    }
}
