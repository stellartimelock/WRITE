// Copyright (c) 2026 StellarTimeLock. All rights reserved.
package com.stellartimelock.write.docs

import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Copied from stellartimelock/FILES main, commit d3ac731 (PR #48, FILES+ 2.6.2).
 * Not a shared module. Write does not depend on FILES.
 *
 * Replacing a file Write already has: write a temp file, keep a backup, then swap.
 * An empty or much smaller save waits for a yes. Failures leave the original in place.
 * Backups live in StellarTimeLock backups/Write/Backups.
 */
object BackupPaths {
    const val RELATIVE = "StellarTimeLock backups/Write/Backups"
}

object SafeSave {
    /** Under half the old size, and at least 32 bytes smaller, or emptied out. */
    fun needsConfirm(originalSize: Long, newSize: Long): Boolean {
        if (originalSize <= 0L) return false
        if (newSize == 0L) return true
        return newSize * 2 < originalSize && originalSize - newSize >= 32L
    }
}

sealed class ReplaceResult {
    data object Saved : ReplaceResult()
    data object NeedsConfirm : ReplaceResult()
    data class Failed(val message: String) : ReplaceResult()
}

/** Picks a free name so a backup never replaces one already there. */
object MoveNames {
    fun allocate(existing: Collection<String>, desired: String): String {
        if (existing.none { it.equals(desired, ignoreCase = true) }) return desired
        val dot = desired.lastIndexOf('.')
        val base = if (dot > 0) desired.substring(0, dot) else desired
        val ext = if (dot > 0) desired.substring(dot) else ""
        var index = 2
        while (existing.any { it.equals("$base ($index)$ext", ignoreCase = true) }) index += 1
        return "$base ($index)$ext"
    }
}

object FileReplace {
    fun replace(target: File, backupDir: File, bytes: ByteArray, confirmed: Boolean, stamp: String = stampNow()): ReplaceResult {
        if (!target.isFile) return ReplaceResult.Failed("“${target.name}” isn't there anymore.")
        val originalSize = target.length()
        if (!confirmed && SafeSave.needsConfirm(originalSize, bytes.size.toLong())) return ReplaceResult.NeedsConfirm
        val backed = writeBackup(backupDir, target.name, target.readBytes(), stamp)
        if (backed is ReplaceResult.Failed) return backed
        val parent = target.parentFile ?: return ReplaceResult.Failed("Couldn't save “${target.name}”.")
        val tmp = File(parent, ".${target.name}.saving")
        try {
            FileOutputStream(tmp).use { out ->
                out.write(bytes)
                out.fd.sync()
            }
            if (tmp.length() != bytes.size.toLong()) {
                tmp.delete()
                return ReplaceResult.Failed("The save of “${target.name}” came out the wrong size, so the original was left alone.")
            }
            if (target.exists() && !target.delete()) {
                tmp.delete()
                return ReplaceResult.Failed("Couldn't replace “${target.name}”. The original was left alone.")
            }
            if (!tmp.renameTo(target)) {
                tmp.delete()
                return ReplaceResult.Failed("Couldn't save “${target.name}”. A backup is in ${BackupPaths.RELATIVE}.")
            }
            return ReplaceResult.Saved
        } catch (e: Exception) {
            tmp.delete()
            return ReplaceResult.Failed(e.message ?: "Couldn't save “${target.name}”. The original was left alone.")
        }
    }

    /** Copies [original] into [backupDir]. Does not touch the file being edited. */
    fun writeBackup(backupDir: File, name: String, original: ByteArray, stamp: String = stampNow()): ReplaceResult {
        if (!backupDir.isDirectory && !backupDir.mkdirs()) {
            return ReplaceResult.Failed("Couldn't keep a backup under ${BackupPaths.RELATIVE}, so nothing was changed.")
        }
        val wanted = backupName(name, stamp)
        val existing = backupDir.list()?.toList().orEmpty()
        val dest = File(backupDir, MoveNames.allocate(existing, wanted))
        val tmp = File(backupDir, ".${dest.name}.saving")
        return try {
            FileOutputStream(tmp).use { out ->
                out.write(original)
                out.fd.sync()
            }
            if (tmp.length() != original.size.toLong()) {
                tmp.delete()
                ReplaceResult.Failed("Couldn't keep a backup of “$name”, so nothing was changed.")
            } else if (!tmp.renameTo(dest)) {
                tmp.delete()
                ReplaceResult.Failed("Couldn't keep a backup of “$name”, so nothing was changed.")
            } else {
                ReplaceResult.Saved
            }
        } catch (e: Exception) {
            tmp.delete()
            ReplaceResult.Failed(e.message ?: "Couldn't keep a backup of “$name”, so nothing was changed.")
        }
    }

    fun backupName(original: String, stamp: String): String {
        val dot = original.lastIndexOf('.')
        val base = if (dot > 0) original.substring(0, dot) else original
        val ext = if (dot > 0) original.substring(dot) else ""
        return "$base $stamp$ext"
    }

    private fun stampNow(): String = STAMP.format(LocalDateTime.now())

    private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
}
