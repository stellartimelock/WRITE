package com.stellartimelock.write.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.stellartimelock.write.docs.BackupPaths
import com.stellartimelock.write.docs.DocEdit
import com.stellartimelock.write.docs.FileReplace
import com.stellartimelock.write.docs.MoveNames
import com.stellartimelock.write.docs.SafeSave
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * All file I/O for the Write app.
 *
 * Save-root layout (StellarTimeLock suite rule, Oct 2026):
 *   <chosen root>/
 *     StellarTimeLock backups/
 *       Write/
 *         My Note.txt
 *         Backups/         (a copy kept before a save replaces a file)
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
        const val DIR_BACKUPS = "Backups"
        private const val DIR_LEGACY_OS = "OS"
        private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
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

    /** Copies kept before a save replaces a file: StellarTimeLock backups/Write/Backups. */
    fun ensureBackupDir(rootTreeUri: Uri): DocumentFile? {
        val dir = ensureWriteDir(rootTreeUri) ?: return null
        return dir.findFile(DIR_BACKUPS)?.takeIf { it.isDirectory } ?: dir.createDirectory(DIR_BACKUPS)
    }

    /** Write's recycler folder, inside the Write folder (not created until needed). */
    fun recyclerDir(rootTreeUri: Uri, create: Boolean = false): DocumentFile? {
        val dir = ensureWriteDir(rootTreeUri) ?: return null
        return dir.findFile(DIR_RECYCLER) ?: if (create) dir.createDirectory(DIR_RECYCLER) else null
    }

    // ── Legacy OS/Write copy (copy only, never move or delete) ───────────────

    fun legacyCopyDone(): Boolean = prefs.getBoolean(KEY_LEGACY_COPIED, false)

    /**
     * Copy every text, code, docx, odt, and rtf file from <root>/OS/Write/ into the new Write folder.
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
            if (!src.isFile || !DocEdit.listable(name)) continue
            val bytes = readBytes(src.uri) ?: return null
            val existing = dest.findFile(name)
            val targetName = if (existing == null) {
                name
            } else {
                val same = readBytes(existing.uri)?.contentEquals(bytes) == true
                if (same) continue
                val ext = DocEdit.extension(name)
                val base = name.substringBeforeLast('.')
                val renamed = if (ext.isEmpty()) "$base (from OS)" else "$base (from OS).$ext"
                if (dest.findFile(renamed) != null) continue
                renamed
            }
            if (writeNewFile(dest, targetName, bytes) == null) return null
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
                file.isFile && file.name?.let { DocEdit.listable(it) } == true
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
        writeBytes(uri, content.toByteArray(Charsets.UTF_8))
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

    // ── Open from the picker or another app ───────────────────────────────────

    fun displayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    val name = cursor.getString(index)
                    if (!name.isNullOrBlank()) return name.substringAfterLast('/')
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "Opened.txt"
    }

    fun mimeType(uri: Uri): String = context.contentResolver.getType(uri).orEmpty()

    /** Reads at most [cap] bytes. [CappedRead.truncated] is true when the file is longer. */
    fun readCapped(uri: Uri, cap: Int): CappedRead? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                var total = 0
                var truncated = false
                while (total <= cap) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    val room = cap + 1 - total
                    if (n >= room) {
                        out.write(buffer, 0, room)
                        truncated = true
                        break
                    }
                    out.write(buffer, 0, n)
                    total += n
                }
                val bytes = out.toByteArray()
                if (truncated && bytes.size > cap) CappedRead(bytes.copyOf(cap), true)
                else CappedRead(bytes, truncated)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun findInWriteDir(rootTreeUri: Uri, uri: Uri): Document? =
        listDocuments(rootTreeUri).firstOrNull { it.uri == uri }

    /**
     * Copy [bytes] into StellarTimeLock backups/Write. Same name and same bytes
     * reuses the file already there. Never asks where to put it.
     */
    fun importIntoWrite(rootTreeUri: Uri, name: String, bytes: ByteArray): Document? {
        val dir = ensureWriteDir(rootTreeUri) ?: return null
        val safe = name.substringAfterLast('/').ifBlank { "Opened.txt" }
        dir.findFile(safe)?.takeIf { it.isFile }?.let { existing ->
            if (readBytes(existing.uri)?.contentEquals(bytes) == true) {
                return Document(name = existing.name ?: safe, uri = existing.uri)
            }
        }
        val finalName = MoveNames.allocate(dir.listFiles().mapNotNull { it.name }, safe)
        val created = writeNewFile(dir, finalName, bytes) ?: return null
        return Document(name = created.name ?: finalName, uri = created.uri)
    }

    /**
     * Same order as [FileReplace.replace] (FILES commit d3ac731): backup under
     * [BackupPaths.RELATIVE], write a temp file, check the size, then swap.
     * A much smaller save returns [StoredSave.NeedsConfirm] until [confirmed].
     */
    fun replaceContents(rootTreeUri: Uri, target: Uri, bytes: ByteArray, confirmed: Boolean): StoredSave {
        val name = DocumentFile.fromSingleUri(context, target)?.name
            ?: return StoredSave.Failed("That file isn't there anymore.")
        val original = readBytes(target) ?: return StoredSave.Failed("Couldn't read “$name”.")
        if (!confirmed && SafeSave.needsConfirm(original.size.toLong(), bytes.size.toLong())) {
            return StoredSave.NeedsConfirm
        }
        val dir = ensureWriteDir(rootTreeUri) ?: return StoredSave.Failed("Couldn't open Write's folder.")
        val backups = ensureBackupDir(rootTreeUri)
            ?: return StoredSave.Failed("Couldn't keep a backup under ${BackupPaths.RELATIVE}, so nothing was changed.")
        val stamp = STAMP.format(LocalDateTime.now())
        val backupName = MoveNames.allocate(
            backups.listFiles().mapNotNull { it.name },
            FileReplace.backupName(name, stamp),
        )
        if (writeNewFile(backups, backupName, original) == null) {
            return StoredSave.Failed("Couldn't keep a backup of “$name”, so nothing was changed.")
        }
        val temp = writeNewFile(dir, ".$name.saving", bytes)
            ?: writeNewFile(dir, "$name.saving", bytes)
            ?: return StoredSave.Failed("Couldn't save “$name”. The original was left alone.")
        val written = readBytes(temp.uri)
        if (written == null || !written.contentEquals(bytes)) {
            temp.delete()
            return StoredSave.Failed("The save of “$name” came out the wrong size, so the original was left alone.")
        }
        if (!deleteQuietly(target)) {
            temp.delete()
            return StoredSave.Failed("Couldn't replace “$name”. The original was left alone.")
        }
        val renamed = try {
            DocumentsContract.renameDocument(context.contentResolver, temp.uri, name)
        } catch (_: Exception) {
            null
        }
        if (renamed == null) {
            temp.delete()
            return StoredSave.Failed("Couldn't save “$name”. A backup is in ${BackupPaths.RELATIVE}.")
        }
        return StoredSave.Saved(renamed)
    }

    private fun readBytes(uri: Uri): ByteArray? =
        try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (_: Exception) {
            null
        }

    private fun writeBytes(uri: Uri, bytes: ByteArray): Boolean =
        try {
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } != null
        } catch (_: Exception) {
            false
        }

    private fun writeNewFile(dir: DocumentFile, displayName: String, bytes: ByteArray): DocumentFile? {
        val file = dir.createFile(DocEdit.mimeFor(displayName), displayName) ?: return null
        if (!writeBytes(file.uri, bytes)) {
            file.delete()
            return null
        }
        return file
    }

    private fun deleteQuietly(uri: Uri): Boolean =
        try {
            DocumentsContract.deleteDocument(context.contentResolver, uri)
        } catch (_: Exception) {
            false
        }
}

/** Bytes from a file that may be longer than Write will edit. */
data class CappedRead(val bytes: ByteArray, val truncated: Boolean)

/** Result of saving into StellarTimeLock backups/Write with a backup alongside. */
sealed class StoredSave {
    data class Saved(val uri: Uri) : StoredSave()
    data object NeedsConfirm : StoredSave()
    data class Failed(val message: String) : StoredSave()
}
