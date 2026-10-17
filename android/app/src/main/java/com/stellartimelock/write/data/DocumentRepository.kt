package com.stellartimelock.write.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile

/**
 * All file I/O for the Write app.
 *
 * Save-root layout (StellarTimeLock suite rule, Oct 2026):
 *   <chosen root>/
 *     StellarTimeLock backups/
 *       Write/
 *         My Note.txt
 *         recycler/        (reserved; Write has no trash today)
 *
 * If the user picks the "StellarTimeLock backups" folder itself, Write uses
 * its Write/ child. If they pick a folder named "Write", Write uses it as is.
 *
 * Older versions saved to <chosen root>/OS/Write/. Those files are never
 * moved or deleted; [copyLegacyDocuments] copies them into the new folder.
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
        private const val KEY_LEGACY_COPIED = "legacy_os_write_copied"
        private const val KEY_REPOINT_PROMPTED = "repoint_prompted"
        const val DIR_SUITE = "StellarTimeLock backups"
        const val DIR_WRITE = "Write"
        const val DIR_RECYCLER = "recycler"
        private const val DIR_LEGACY_OS = "OS"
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
     * Return (creating if needed) Write's folder for the chosen root:
     * <root>/StellarTimeLock backups/Write/.
     */
    fun ensureWriteDir(rootTreeUri: Uri): DocumentFile? {
        val root = DocumentFile.fromTreeUri(context, rootTreeUri) ?: return null
        if (!root.isDirectory) return null
        return when (root.name) {
            DIR_WRITE -> root
            DIR_SUITE -> root.findFile(DIR_WRITE) ?: root.createDirectory(DIR_WRITE)
            else -> {
                val suite = root.findFile(DIR_SUITE) ?: root.createDirectory(DIR_SUITE) ?: return null
                suite.findFile(DIR_WRITE) ?: suite.createDirectory(DIR_WRITE)
            }
        }
    }

    /** Write's recycler folder, inside the Write folder (not created until needed). */
    fun recyclerDir(rootTreeUri: Uri, create: Boolean = false): DocumentFile? {
        val dir = ensureWriteDir(rootTreeUri) ?: return null
        return dir.findFile(DIR_RECYCLER) ?: if (create) dir.createDirectory(DIR_RECYCLER) else null
    }

    // ── Legacy OS/Write copy (copy only, never move or delete) ───────────────

    fun legacyCopyDone(): Boolean = prefs.getBoolean(KEY_LEGACY_COPIED, false)

    /**
     * Copy every .txt/.md file from <root>/OS/Write/ into the new Write folder.
     * Originals are left exactly where they are. A file whose name already
     * exists in the new folder is skipped when the bytes match, otherwise it
     * is copied as "<name> (from OS).<ext>". Returns the number copied, or
     * null if the copy could not finish (it is retried next launch).
     */
    fun copyLegacyDocuments(rootTreeUri: Uri): Int? {
        val root = DocumentFile.fromTreeUri(context, rootTreeUri) ?: return null
        val legacy = root.findFile(DIR_LEGACY_OS)?.findFile(DIR_WRITE)
        if (legacy == null || !legacy.isDirectory) {
            prefs.edit().putBoolean(KEY_LEGACY_COPIED, true).apply()
            return 0
        }
        val dest = ensureWriteDir(rootTreeUri) ?: return null
        if (dest.uri == legacy.uri) return 0
        var copied = 0
        for (src in legacy.listFiles()) {
            val name = src.name ?: continue
            val ext = name.substringAfterLast('.', "").lowercase()
            if (!src.isFile || ext !in SUPPORTED_EXTENSIONS) continue
            val bytes = context.contentResolver.openInputStream(src.uri)?.use { it.readBytes() } ?: return null
            val existing = dest.findFile(name)
            val targetName = if (existing == null) {
                name
            } else {
                val same = context.contentResolver.openInputStream(existing.uri)
                    ?.use { it.readBytes() }?.contentEquals(bytes) == true
                if (same) continue
                val base = name.substringBeforeLast('.')
                if (dest.findFile("$base (from OS).$ext") != null) continue
                "$base (from OS).$ext"
            }
            val mime = if (ext == "md") "text/markdown" else "text/plain"
            val out = dest.createFile(mime, targetName) ?: return null
            context.contentResolver.openOutputStream(out.uri, "wt")?.use { it.write(bytes) } ?: return null
            copied++
        }
        prefs.edit().putBoolean(KEY_LEGACY_COPIED, true).apply()
        return copied
    }

    // ── One-time "find your folder" prompt ───────────────────────────────────

    fun repointPrompted(): Boolean = prefs.getBoolean(KEY_REPOINT_PROMPTED, false)

    fun markRepointPrompted() {
        prefs.edit().putBoolean(KEY_REPOINT_PROMPTED, true).apply()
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
     * Create a new file in Write's folder with the given [name],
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
