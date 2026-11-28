package com.notch.app.sync

import android.content.Context
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Maintains automatic rolling local backups of the previous database state
 * before any remote sync merge or manual JSON import overwrites local records.
 */
class LocalBackupManager(private val context: Context) {

    private val backupsDir: File
        get() = File(context.filesDir, "backups").apply { mkdirs() }

    private val fileTimestampFormatter = DateTimeFormatter
        .ofPattern("yyyyMMdd-HHmmss")
        .withZone(ZoneOffset.UTC)

    fun saveBackup(jsonContent: String, reason: String = "sync"): File {
        val stamp = fileTimestampFormatter.format(Instant.now())
        val safeReason = reason.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val file = File(backupsDir, "notch-backup-$safeReason-$stamp.json")
        file.writeText(jsonContent, Charsets.UTF_8)
        pruneOldBackups(maxKeep = 15)
        return file
    }

    fun listBackups(): List<File> {
        return backupsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun backupCount(): Int = listBackups().size

    private fun pruneOldBackups(maxKeep: Int) {
        val files = listBackups()
        if (files.size > maxKeep) {
            files.drop(maxKeep).forEach { runCatching { it.delete() } }
        }
    }
}
