package com.stellartimelock.write.data

/**
 * Lightweight metadata about a document on disk.
 * [uri] is the SAF document URI (or a file:// URI for legacy storage).
 */
data class Document(
    val name: String,
    val uri: android.net.Uri,
)
