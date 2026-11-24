// Copyright (c) 2026 StellarTimeLock. All rights reserved.
package com.stellartimelock.write.docs

/**
 * Copied from stellartimelock/FILES DocEdit at commit d3ac731 (PR #48, FILES+ 2.6.2).
 * Not a shared module. Write does not depend on FILES. FILES+'s unlock does not apply.
 *
 * Read-only fallback: a file Write can't put back safely (tables, pictures, fields,
 * a password, or an older .doc) opens with a note and is not rewritten.
 * Binary .doc text extraction stays in FILES; here the file is read-only.
 */
object DocEdit {
    const val PLAIN_CAP = 1024 * 1024
    const val WORD_CAP = 20 * 1024 * 1024

    const val TOO_BIG = "This file is too big to edit here, so it's read-only."
    const val NOT_TEXT = "This file isn't plain text, so Write won't change it."
    const val DOC_NOTE = "This older Word file can't be saved without losing its formatting, so it's read-only."
    const val UNSAFE = "This file has formatting Write can't save safely (such as tables, pictures, or fields), so it's read-only."
    const val PASSWORD = "This file is password-protected, so it's read-only."
    const val CANT = "Write can't edit this file."

    private val WORD = setOf("docx", "odt", "rtf")
    private val PLAIN_EXT = setOf(
        "txt", "text", "md", "markdown", "mdown", "mkd",
        "log", "json", "xml", "yaml", "yml", "ini", "conf", "cfg", "toml", "properties",
    )
    private val CODE_EXT = setOf(
        "kt", "kts", "java", "py", "js", "mjs", "ts", "tsx", "jsx", "c", "h", "cpp", "hpp",
        "cs", "go", "rs", "rb", "php", "swift", "sh", "bat", "ps1", "html", "htm", "css",
        "scss", "sql", "gradle", "lua", "dart",
    )
    private val NOT_PLAIN = setOf("csv", "tsv", "tab", "srt", "vtt")

    /** MIME types the open picker offers. Intent filters accept the same kinds. */
    val PICKER_MIME = arrayOf(
        "text/*",
        "application/json",
        "application/xml",
        "application/javascript",
        "application/x-yaml",
        "application/yaml",
        "application/rtf",
        "text/rtf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.oasis.opendocument.text",
        "application/octet-stream",
    )

    enum class Kind { PLAIN, WORD, DOC }

    fun extension(name: String): String {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.lastIndex) return ""
        return name.substring(dot + 1).lowercase()
    }

    fun kind(name: String, mimeType: String = ""): Kind? {
        val ext = extension(name)
        if (ext == "doc" || ext == "dot") return Kind.DOC
        if (ext in WORD) return Kind.WORD
        if (ext in NOT_PLAIN) return null
        if (ext in PLAIN_EXT || ext in CODE_EXT) return Kind.PLAIN
        val mime = mimeType.lowercase()
        if (mime.startsWith("text/") || mime == "application/json" || mime == "application/xml" ||
            mime == "application/javascript" || mime == "application/x-yaml" || mime == "application/yaml"
        ) {
            return Kind.PLAIN
        }
        return null
    }

    /** Files Write lists in its folder. Older .doc stays out of the list; opening one is read-only. */
    fun listable(name: String): Boolean {
        val ext = extension(name)
        if (ext == "doc" || ext == "dot") return false
        if (name.endsWith(".saving")) return false
        return kind(name) != null
    }

    fun cap(name: String): Int = if (kind(name) == Kind.PLAIN || kind(name) == null) PLAIN_CAP else WORD_CAP

    fun mimeFor(name: String): String = when (extension(name)) {
        "md", "markdown", "mdown", "mkd" -> "text/markdown"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "odt" -> "application/vnd.oasis.opendocument.text"
        "rtf" -> "application/rtf"
        "json" -> "application/json"
        "xml" -> "text/xml"
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "js", "mjs" -> "text/javascript"
        "yaml", "yml" -> "application/x-yaml"
        else -> "text/plain"
    }

    data class Session(
        val readOnly: Boolean,
        val note: String? = null,
        val text: String? = null,
        val word: WordDoc? = null,
        val crlf: Boolean = false,
        val bom: Boolean = false,
        /** docx, odt, rtf, and read-only .doc use a normal font. Text and code stay monospace. */
        val proportional: Boolean = false,
    )

    fun open(name: String, bytes: ByteArray, truncated: Boolean, mimeType: String = ""): Session {
        return when (kind(name, mimeType)) {
            null -> Session(readOnly = true, note = CANT)
            Kind.PLAIN -> openPlain(bytes, truncated)
            Kind.DOC -> openDoc(truncated)
            Kind.WORD -> openWord(name, bytes, truncated)
        }
    }

    fun plainBytes(session: Session, text: String): ByteArray {
        val body = if (session.crlf) text.replace("\n", "\r\n") else text
        val bytes = body.toByteArray(Charsets.UTF_8)
        if (!session.bom) return bytes
        return byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + bytes
    }

    private fun openPlain(bytes: ByteArray, truncated: Boolean): Session {
        if (truncated) return Session(readOnly = true, note = TOO_BIG)
        if (bytes.any { it == 0.toByte() }) return Session(readOnly = true, note = NOT_TEXT)
        val decoded = TextDecode.decode(bytes, strict = false) ?: return Session(readOnly = true, note = NOT_TEXT)
        val bom = bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        val crlf = decoded.contains("\r\n") || decoded.contains('\r')
        val text = decoded.replace("\r\n", "\n").replace("\r", "\n")
        return Session(readOnly = false, text = text, crlf = crlf, bom = bom)
    }

    private fun openDoc(truncated: Boolean): Session {
        if (truncated) return Session(readOnly = true, note = TOO_BIG, proportional = true)
        return Session(readOnly = true, note = DOC_NOTE, text = "", proportional = true)
    }

    private fun openWord(name: String, bytes: ByteArray, truncated: Boolean): Session {
        if (truncated) return Session(readOnly = true, note = TOO_BIG, proportional = true)
        return when (val opened = WordFiles.open(name, bytes)) {
            is WordOpen.Editable -> Session(readOnly = false, word = opened.doc, proportional = true)
            is WordOpen.ReadOnly -> Session(readOnly = true, note = opened.note, text = opened.text, proportional = true)
        }
    }
}
