package com.stellartimelock.write.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile

/**
 * All file I/O for the Write app.
 *
 * Save-root layout (mirrors desktop convention):
 *   <chosen root>/
 *     OS/
 *       Write/
 *         My Note.txt
 *         …
 *
 * The root tree URI is persisted via [Context.contentResolver] takeable permissions
 * and stored in SharedPreferences so it survives app restarts.
 *
 * No seed or private key is stored at any time.
 */
class DocumentRepository(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "write_prefs"
        private const val KEY_ROOT_URI = "root_tree_uri"
        private const val DIR_OS = "OS"
        private const val DIR_WRITE = "Write"
        val SUPPORTED_EXTENSIONS = setOf("txt", "md")
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ── Root URI ──────────────────────────────────────────────────────────────

    fun getSavedRootUri(): Uri? =
        prefs.getString(KEY_ROOT_URI, null)?.let { Uri.parse(it) }

    /**
     * True when the app still holds read + write access to [uri]. A saved
     * folder can lose its grant (for example after a reinstall restores the
     * preferences but not the folder permission); then every file call fails.
     */
    fun hasWriteAccess(uri: Uri): Boolean =
        context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission && it.isWritePermission
        }

    fun saveRootUri(uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        prefs.edit().putString(KEY_ROOT_URI, uri.toString()).apply()
    }

    fun clearRootUri() {
        getSavedRootUri()?.let { uri ->
            try {
                context.contentResolver.releasePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {}
        }
        prefs.edit().remove(KEY_ROOT_URI).apply()
    }

    // ── Write directory ───────────────────────────────────────────────────────

    /**
     * Given a tree URI for the chosen root, return (creating if needed) the
     * DocumentFile for <root>/OS/Write/.
     */
    fun ensureWriteDir(rootTreeUri: Uri): DocumentFile? {
        val root = DocumentFile.fromTreeUri(context, rootTreeUri) ?: return null
        val osDir = root.findFile(DIR_OS) ?: root.createDirectory(DIR_OS) ?: return null
        return osDir.findFile(DIR_WRITE) ?: osDir.createDirectory(DIR_WRITE)
    }

    // ── List ──────────────────────────────────────────────────────────────────

    fun listDocuments(rootTreeUri: Uri): List<Document> {
        val writeDir = ensureWriteDir(rootTreeUri) ?: return emptyList()
        return writeDir.listFiles()
            .filter { file ->
                file.isFile && file.name?.substringAfterLast('.', "")
                    ?.lowercase() in SUPPORTED_EXTENSIONS
            }
            .sortedBy { it.name?.lowercase() }
            .map { Document(name = it.name ?: "Untitled", uri = it.uri) }
    }

    // ── Read ──────────────────────────────────────────────────────────────────

    fun readDocument(uri: Uri): String =
        context.contentResolver.openInputStream(uri)?.use { it.reader().readText() } ?: ""

    // ── Write (create or overwrite) ───────────────────────────────────────────

    /**
     * Write [content] to an existing document identified by [uri].
     */
    fun writeDocument(uri: Uri, content: String) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.writer().use { it.write(content) }
        }
    }

    /**
     * Create a new file under <root>/OS/Write/ with the given [name],
     * auto-numbering to avoid collisions (Untitled.txt, Untitled 2.txt, …).
     * Returns the newly created [Document] or null on failure.
     */
    fun createDocument(rootTreeUri: Uri, name: String = "Untitled", ext: String = "txt"): Document? {
        val writeDir = ensureWriteDir(rootTreeUri) ?: return null
        val finalName = resolveUniqueName(writeDir, name, ext)
        val mime = if (ext.equals("md", ignoreCase = true)) "text/markdown" else "text/plain"
        val file = writeDir.createFile(mime, finalName) ?: return null
        return Document(name = file.name ?: finalName, uri = file.uri)
    }

    private fun resolveUniqueName(dir: DocumentFile, base: String, ext: String): String {
        val existing = dir.listFiles().mapNotNull { it.name }.toSet()
        var candidate = "$base.$ext"
        var n = 2
        while (candidate in existing) {
            candidate = "$base $n.$ext"
            n++
        }
        return candidate
    }

    // ── Delete ────────────────────────────────────────────────────────────────

    fun deleteDocument(uri: Uri): Boolean =
        DocumentsContract.deleteDocument(context.contentResolver, uri)

    // ── Rename ────────────────────────────────────────────────────────────────

    /**
     * Rename the document at [uri] to [newName] (with extension preserved from
     * the old name if [newName] has no extension).
     * Returns the updated [Document] or null on failure.
     */
    fun renameDocument(uri: Uri, newName: String): Document? {
        val ext = DocumentFile.fromSingleUri(context, uri)?.name
            ?.substringAfterLast('.', "txt") ?: "txt"
        val finalName = if (newName.contains('.')) newName else "$newName.$ext"
        val newUri = DocumentsContract.renameDocument(
            context.contentResolver, uri, finalName
        ) ?: return null
        return Document(name = finalName, uri = newUri)
    }
}
