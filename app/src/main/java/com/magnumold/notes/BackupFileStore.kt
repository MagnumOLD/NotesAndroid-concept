package com.magnumold.notes

import android.content.ContentResolver
import android.net.Uri

/**
 * Handles the Android document-provider boundary for backup files.
 *
 * JSON encoding/decoding remains in BackupJsonCodec; this class owns only
 * stream access and UTF-8 conversion.
 */
internal class BackupFileStore(
    private val contentResolver: ContentResolver,
    private val timeTrackingStateProvider: () -> TimeTrackingState = { TimeTrackingState() },
    private val recoveryDataProvider: () -> List<RecoveryEntry> = { emptyList() },
    private val moduleConfigurationProvider: () -> ModuleConfiguration = { ModuleConfiguration() },
    private val moduleTextBaseConfigurationProvider: () -> ModuleTextBaseConfiguration = { ModuleTextBaseConfiguration() },
    private val moduleTextSizeConfigurationProvider: () -> ModuleTextSizeConfiguration = { ModuleTextSizeConfiguration() }
) {
    fun writeBackup(uri: Uri, snapshot: PersistenceSnapshot, timeTracking: TimeTrackingState = timeTrackingStateProvider()) {
        // Serialize before opening the destination so an encoding failure
        // cannot truncate an existing document.
        val bytes = createBackupJson(
            snapshot.notes,
            snapshot.collections,
            snapshot.archived,
            snapshot.trash,
            timeTracking,
            recoveryDataProvider(),
            snapshot.nutritionProducts,
            snapshot.timerSettings,
            moduleConfigurationProvider(),
            moduleTextSizeConfigurationProvider(),
            moduleTextBaseConfigurationProvider()
        ).toByteArray(Charsets.UTF_8)
        val output = contentResolver.openOutputStream(uri)
            ?: error("Не удалось открыть файл")
        output.use { it.write(bytes) }
    }

    fun readBackup(uri: Uri): String {
        val input = contentResolver.openInputStream(uri)
            ?: error("Не удалось прочитать файл")
        return input.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
}
