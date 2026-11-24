// Copyright (c) 2026 StellarTimeLock. All rights reserved.
package com.stellartimelock.write.docs

/**
 * Word-text preview copied from stellartimelock/FILES WriteDocs at commit d3ac731
 * (PR #48, FILES+ 2.6.2). Not a shared module. Write does not depend on FILES.
 * Only docx, odt, and rtf are used here.
 */
object WriteDocs {
    const val TEXT_LIMIT = 128 * 1024

    fun extractOffice(bytes: ByteArray, name: String, limit: Int = TEXT_LIMIT): String? =
        WordFiles.preview(name, bytes, limit)?.let { WordView.render(it.lines).ifBlank { null } }
}
