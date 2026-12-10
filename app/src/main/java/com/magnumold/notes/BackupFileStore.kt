package com.magnumold.notes
import android.content.ContentResolver
import android.net.Uri
/** Handles backup streams and bundles referenced image bytes with note documents. */
internal class BackupFileStore(
    private val contentResolver: ContentResolver,
    private val attachmentStore: NoteAttachmentStore,
    private val timeTrackingStateProvider: () -> TimeTrackingState = { TimeTrackingState() },
    private val recoveryDataProvider: () -> List<RecoveryEntry> = { emptyList() },
    private val moduleConfigurationProvider: () -> ModuleConfiguration = { ModuleConfiguration() },
    private val moduleTextBaseConfigurationProvider: () -> ModuleTextBaseConfiguration = { ModuleTextBaseConfiguration() },
    private val moduleTextSizeConfigurationProvider: () -> ModuleTextSizeConfiguration = { ModuleTextSizeConfiguration() }
) {
    fun writeBackup(uri: Uri, snapshot: PersistenceSnapshot, timeTracking: TimeTrackingState = timeTrackingStateProvider()) {
        val attachments = attachmentStore.readAll(referencedNoteAttachmentIds(snapshot))
        val bytes = createBackupJson(
            snapshot.notes, snapshot.collections, snapshot.archived, snapshot.trash, timeTracking,
            recoveryDataProvider(), snapshot.nutritionProducts, snapshot.timerSettings,
            moduleConfigurationProvider(), moduleTextSizeConfigurationProvider(),
            moduleTextBaseConfigurationProvider(), attachments
        ).toByteArray(Charsets.UTF_8)
        val output = contentResolver.openOutputStream(uri) ?: error("Не удалось открыть файл")
        output.use { it.write(bytes) }
    }
    fun readBackup(uri: Uri): String {
        val input = contentResolver.openInputStream(uri) ?: error("Не удалось прочитать файл")
        return input.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
    fun restoreAttachments(json: String) {
        val backup = parseBackupJson(json)
        val referencedIds = linkedSetOf<String>()
        fun visitBlocks(blocks: List<DocumentBlock>) {
            blocks.forEach { block -> when (block) {
                is ImageDocumentBlock -> referencedIds += block.assetId
                is GroupDocumentBlock -> visitBlocks(block.children)
                else -> Unit
            } }
        }
        fun visitNotes(notes: List<Note>) {
            notes.forEach { note -> note.document?.let { visitBlocks(it.blocks) }; visitNotes(note.children) }
        }
        visitNotes(backup.notes)
        backup.collections.forEach { visitNotes(it.notes) }
        visitNotes(backup.archived.map { it.note })
        visitNotes(backup.trash.map { it.note })
        val supplied = backup.attachments.associateBy { it.id }
        require(referencedIds.all { it in supplied }) { "В резервной копии отсутствуют файлы изображений" }
        backup.attachments.forEach(attachmentStore::write)
    }
}
