package com.magnumold.notes
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
internal data class NoteAttachmentPayload(val id: String, val mimeType: String, val bytes: ByteArray)
/** Stores note images privately; documents and backups refer to stable asset IDs. */
internal class NoteAttachmentStore(context: Context) {
    private val resolver: ContentResolver = context.contentResolver
    private val directory = File(context.filesDir, "note_attachments").apply { mkdirs() }
    fun importImage(uri: Uri): NoteAttachmentPayload {
        val mimeType = resolver.getType(uri)?.lowercase() ?: throw IllegalArgumentException("Не удалось определить тип изображения")
        require(mimeType.startsWith("image/")) { "Можно добавлять только изображения" }
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_ATTACHMENT_BYTES) { "Изображение слишком большое" }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: throw IllegalStateException("Не удалось прочитать изображение")
        require(bytes.isNotEmpty()) { "Файл изображения пуст" }
        val payload = NoteAttachmentPayload(UUID.randomUUID().toString(), mimeType, bytes)
        write(payload)
        return payload
    }
    fun read(id: String): NoteAttachmentPayload? {
        if (!isValidId(id)) return null
        val file = dataFile(id)
        if (!file.isFile) return null
        val mime = File(directory, "$id.mime").takeIf { it.isFile }?.readText(Charsets.UTF_8)
            ?.takeIf { it.startsWith("image/") } ?: "image/*"
        val bytes = file.readBytes()
        if (bytes.isEmpty() || bytes.size > MAX_ATTACHMENT_BYTES) return null
        return NoteAttachmentPayload(id, mime, bytes)
    }
    fun loadPreviewBitmap(id: String): Bitmap? {
        if (!isValidId(id)) return null
        val file = dataFile(id)
        if (!file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1200) sample *= 2
        return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        })
    }

    fun write(payload: NoteAttachmentPayload) {
        require(isValidId(payload.id)) { "Некорректный идентификатор вложения" }
        require(payload.mimeType.startsWith("image/")) { "Недопустимый тип вложения" }
        require(payload.bytes.isNotEmpty() && payload.bytes.size <= MAX_ATTACHMENT_BYTES) { "Некорректный размер вложения" }
        directory.mkdirs()
        writeAtomically(dataFile(payload.id), payload.bytes)
        writeAtomically(File(directory, "${payload.id}.mime"), payload.mimeType.toByteArray(Charsets.UTF_8))
    }
    fun readAll(ids: Collection<String>): List<NoteAttachmentPayload> =
        ids.distinct().map { id -> read(id) ?: throw IllegalStateException("Не найден файл вложения: $id") }
    private fun dataFile(id: String) = File(directory, "$id.bin")
    private fun writeAtomically(target: File, bytes: ByteArray) {
        val temp = File(directory, "${target.name}.tmp")
        FileOutputStream(temp).use { it.write(bytes); it.fd.sync() }
        if (target.exists() && !target.delete()) throw IllegalStateException("Не удалось обновить вложение")
        if (!temp.renameTo(target)) {
            temp.delete()
            throw IllegalStateException("Не удалось сохранить вложение")
        }
    }
    companion object {
        const val MAX_ATTACHMENT_BYTES = 12 * 1024 * 1024
        const val MAX_BACKUP_ATTACHMENT_BYTES = 48L * 1024 * 1024
        fun isValidId(id: String): Boolean = id.length in 1..80 && id.all { it.isLetterOrDigit() || it == '-' || it == '_' }
    }
}
internal fun referencedNoteAttachmentIds(snapshot: PersistenceSnapshot): List<String> {
    val result = linkedSetOf<String>()
    fun visitBlocks(blocks: List<DocumentBlock>) {
        blocks.forEach { block -> when (block) {
            is ImageDocumentBlock -> result += block.assetId
            is GroupDocumentBlock -> visitBlocks(block.children)
            else -> Unit
        } }
    }
    fun visitNotes(notes: List<Note>) {
        notes.forEach { note -> note.document?.let { visitBlocks(it.blocks) }; visitNotes(note.children) }
    }
    visitNotes(snapshot.notes)
    snapshot.collections.forEach { visitNotes(it.notes) }
    visitNotes(snapshot.archived.map { it.note })
    visitNotes(snapshot.trash.map { it.note })
    return result.toList()
}
