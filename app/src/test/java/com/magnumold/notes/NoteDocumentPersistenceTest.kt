package com.magnumold.notes

import android.content.Context
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NoteDocumentPersistenceTest {
    @Test
    fun richDocumentSurvivesLocalRepositoryRoundTripInEveryRecordLocation() {
        val preferences = RuntimeEnvironment.getApplication().getSharedPreferences(
            "rich_note_document_repository_round_trip", Context.MODE_PRIVATE
        )
        preferences.edit().clear().commit()
        val repository = NotesRepository(preferences)
        val document = NoteDocument(blocks = listOf(
            TextDocumentBlock("text", "Текст", listOf(InlineTextStyle(0, 5, InlineTextStyleType.BOLD))),
            LinkDocumentBlock("link", "https://example.com", "Example", "Описание"),
            GroupDocumentBlock("group", "Список", true, listOf(
                ChecklistDocumentBlock("check", "Пункт", true)
            )),
            ImageDocumentBlock("image", "asset-42", "Фото"),
            DividerDocumentBlock("divider")
        ))
        fun note(id: Long) = Note(
            id = id, title = "", blocks = NoteDocumentOperations.toLegacyBlocks(document),
            updated = id, document = document
        )
        val snapshot = PersistenceSnapshot(
            notes = listOf(note(1L)),
            collections = listOf(NoteCollection(10L, "Избранное", listOf(note(2L)))),
            archived = listOf(VaultNote(note(3L), null, 0, 30L)),
            trash = listOf(VaultNote(note(4L), null, 0, 40L))
        )

        repository.flushSnapshot(snapshot)
        val restored = NotesRepository(preferences).loadSnapshot()

        assertEquals(document, restored.notes.single().document)
        assertEquals(document, restored.collections.single().notes.single().document)
        assertEquals(document, restored.archived.single().note.document)
        assertEquals(document, restored.trash.single().note.document)
    }

    @Test
    fun backupRoundTripKeepsRichNoteDocumentButDoesNotAttachItToOtherRecordTypes() {
        val document = NoteDocument(blocks = listOf(
            HeadingDocumentBlock("heading", "Заголовок", 2),
            LinkDocumentBlock("link", "https://example.com", "Example"),
            GroupDocumentBlock("group", "Группа", children = listOf(
                ChecklistDocumentBlock("check", "Сделать", true)
            ))
        ))
        val note = Note(
            id = 11L, title = "", blocks = NoteDocumentOperations.toLegacyBlocks(document),
            updated = 11L, document = document
        )
        val task = Note(
            id = 12L, title = "", blocks = listOf(NoteBlock("Задача")), updated = 12L,
            type = RecordType.TASK, document = document
        )

        val raw = createBackupJson(listOf(note, task), emptyList(), emptyList(), emptyList())
        val restored = parseBackupJson(raw)

        assertEquals(20, org.json.JSONObject(raw).getInt("version"))
        assertEquals(document, restored.notes.first { it.id == note.id }.document)
        assertNull(restored.notes.first { it.id == task.id }.document)
        assertFalse(org.json.JSONObject(raw).getJSONArray("notes").getJSONObject(1).has("document"))
    }

    @Test
    fun backupRoundTripIncludesImageAttachmentBytesAlongsideRichDocument() {
        val bytes = byteArrayOf(1, 2, 3, 4, 5, 6)
        val note = Note(
            id = 41L, title = "", blocks = listOf(NoteBlock("Фото")), updated = 41L,
            document = NoteDocument(blocks = listOf(ImageDocumentBlock("image-block", "asset-41", "Подпись")))
        )

        val raw = createBackupJson(
            items = listOf(note),
            collections = emptyList(),
            archived = emptyList(),
            trash = emptyList(),
            attachments = listOf(NoteAttachmentPayload("asset-41", "image/png", bytes))
        )
        val restored = parseBackupJson(raw)

        assertEquals(20, org.json.JSONObject(raw).getInt("version"))
        assertEquals("asset-41", (restored.notes.single().document!!.blocks.single() as ImageDocumentBlock).assetId)
        assertEquals("image/png", restored.attachments.single().mimeType)
        assertArrayEquals(bytes, restored.attachments.single().bytes)
    }

    @Test
    fun legacyNotesRemainReadableAndCanBeLazilyPromotedToDocumentModel() {
        val legacy = """{"format":"notes_backup","version":18,"notes":[{"id":21,"updated":21,"blocks":[{"id":"old-text","text":"Старая заметка","checked":false,"checklist":false}]}],"collections":[],"archive":[],"trash":[]}"""

        val note = parseBackupJson(legacy).notes.single()

        assertNull(note.document)
        assertEquals(
            NoteDocument(blocks = listOf(TextDocumentBlock("old-text", "Старая заметка"))),
            note.noteDocumentOrLegacy()
        )
    }

    @Test
    fun richDocumentIsCanonicalOverLegacyProjectionAndIgnoredForOtherRecordTypes() {
        val emptyRichNote = Note(
            id = 30L, title = "", blocks = listOf(NoteBlock("stale legacy text")),
            updated = 30L, document = NoteDocument()
        )
        val taskWithForeignDocument = Note(
            id = 32L, title = "", blocks = emptyList(), updated = 32L,
            type = RecordType.TASK,
            document = NoteDocument(blocks = listOf(LinkDocumentBlock("task-link", "https://example.com", "Task link")))
        )

        assertFalse(emptyRichNote.hasContent())
        assertFalse(emptyRichNote.matchesSearch("stale legacy text"))
        assertFalse(taskWithForeignDocument.hasContent())
        assertFalse(taskWithForeignDocument.matchesSearch("Task link"))
    }

    @Test
    fun richOnlyContentIsRetainedAndIncludedInSearch() {
        val note = Note(
            id = 31L, title = "", blocks = listOf(NoteBlock()), updated = 31L,
            document = NoteDocument(blocks = listOf(
                GroupDocumentBlock("group", "Путешествие", children = listOf(
                    LinkDocumentBlock("link", "https://example.com", "Билеты")
                ))
            ))
        )

        assertTrue(note.hasContent())
        assertTrue(note.matchesSearch("билеты"))
        assertTrue(note.matchesSearch("путешествие"))
        assertFalse(note.matchesSearch("несуществующее"))
        assertFalse(NoteDocumentOperations.hasContent(NoteDocument()))
    }
}

