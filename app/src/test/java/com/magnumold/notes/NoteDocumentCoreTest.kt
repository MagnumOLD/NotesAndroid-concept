package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NoteDocumentCoreTest {
    @Test
    fun codecRoundTripsEveryDocumentBlockAndNestedGroups() {
        val document = NoteDocument(blocks = listOf(
            TextDocumentBlock("text", "Привет 😀", listOf(InlineTextStyle(0, 6, InlineTextStyleType.BOLD))),
            HeadingDocumentBlock("heading", "Заголовок", 2),
            ListItemDocumentBlock("list", "Пункт", DocumentListStyle.NUMBERED, 1),
            LinkDocumentBlock("link", "https://example.com", "Example", "Description", null, "web"),
            ImageDocumentBlock("image", "asset-1", "Подпись"),
            GroupDocumentBlock("group", "Группа", true, listOf(
                TextDocumentBlock("nested", "Внутри")
            ))
        ))

        val restored = NoteDocumentJsonCodec.fromJson(NoteDocumentJsonCodec.toJson(document))

        assertEquals(document, restored)
        assertTrue(NoteDocumentOperations.validate(restored).isEmpty())
    }

    @Test
    fun legacyChecklistBecomesPlainTextAndKeepsItsId() {
        val legacy = listOf(
            NoteBlock("Обычный текст", id = "text-id"),
            NoteBlock("Готово", checked = true, isChecklist = true, id = "check-id")
        )

        val document = NoteDocumentOperations.fromLegacy(legacy)

        assertEquals(TextDocumentBlock("text-id", "Обычный текст"), document.blocks[0])
        assertEquals(TextDocumentBlock("check-id", "Готово"), document.blocks[1])
        assertEquals(
            listOf(NoteBlock("Обычный текст", id = "text-id"), NoteBlock("Готово", id = "check-id")),
            NoteDocumentOperations.toLegacyBlocks(document)
        )
    }

    @Test
    fun oldRichChecklistBecomesTextAndOldDividerIsDroppedIncludingInsideGroups() {
        val json = org.json.JSONObject()
            .put("schemaVersion", 1)
            .put("blocks", org.json.JSONArray()
                .put(org.json.JSONObject().put("id", "check").put("type", "checklist")
                    .put("text", "Сохранённый пункт").put("checked", true))
                .put(org.json.JSONObject().put("id", "divider").put("type", "divider"))
                .put(org.json.JSONObject().put("id", "group").put("type", "group")
                    .put("children", org.json.JSONArray()
                        .put(org.json.JSONObject().put("id", "nested-check").put("type", "checklist")
                            .put("text", "Вложенный пункт").put("checked", false))
                        .put(org.json.JSONObject().put("id", "nested-divider").put("type", "divider"))))
            )

        val migrated = NoteDocumentJsonCodec.fromJson(json)

        assertEquals("check", migrated.blocks[0].id)
        assertEquals(TextDocumentBlock("check", "Сохранённый пункт"), migrated.blocks[0])
        val group = migrated.blocks[1] as GroupDocumentBlock
        assertEquals(listOf(TextDocumentBlock("nested-check", "Вложенный пункт")), group.children)
    }

    @Test
    fun emptyLegacyNoteBecomesEditableEmptyTextBlock() {
        val document = NoteDocumentOperations.fromLegacy(emptyList())

        assertEquals(1, document.blocks.size)
        assertTrue(document.blocks.single() is TextDocumentBlock)
        assertEquals("", (document.blocks.single() as TextDocumentBlock).text)
    }

    @Test
    fun insertReplaceRemoveAndMoveOperateByStableId() {
        val first = TextDocumentBlock("first", "Первый")
        val second = TextDocumentBlock("second", "Второй")
        val third = TextDocumentBlock("third", "Третий")
        var document = NoteDocument(blocks = listOf(first, second))

        document = NoteDocumentOperations.insert(document, 1, third)
        assertEquals(listOf("first", "third", "second"), document.blocks.map { it.id })

        document = NoteDocumentOperations.replace(document, "third", third.copy(text = "Изменён"))
        assertEquals("Изменён", (document.blocks[1] as TextDocumentBlock).text)

        document = NoteDocumentOperations.move(document, "second", 0)
        assertEquals(listOf("second", "first", "third"), document.blocks.map { it.id })

        document = NoteDocumentOperations.remove(document, "first")
        assertEquals(listOf("second", "third"), document.blocks.map { it.id })
    }

    @Test
    fun validationRejectsDuplicateIdsInvalidRangesAndTooDeepGroups() {
        val duplicate = NoteDocument(blocks = listOf(
            TextDocumentBlock("same", "one"),
            TextDocumentBlock("same", "two")
        ))
        assertFalse(NoteDocumentOperations.validate(duplicate).isEmpty())

        val invalidRange = NoteDocument(blocks = listOf(
            TextDocumentBlock("range", "abc", listOf(InlineTextStyle(0, 4, InlineTextStyleType.BOLD)))
        ))
        assertFalse(NoteDocumentOperations.validate(invalidRange).isEmpty())

        var deep: DocumentBlock = TextDocumentBlock("leaf", "x")
        repeat(NoteDocumentOperations.MAX_GROUP_DEPTH + 1) { index ->
            deep = GroupDocumentBlock("g$index", children = listOf(deep))
        }
        assertFalse(NoteDocumentOperations.validate(NoteDocument(blocks = listOf(deep))).isEmpty())
    }


    @Test
    fun embeddedMediaUsesCompactSeparatorsWhileTextParagraphsKeepSpacing() {
        val document = NoteDocument(blocks = listOf(
            TextDocumentBlock("before", "До видео"),
            LinkDocumentBlock("video", "https://youtu.be/abc123", "YouTube", resourceType = "youtube"),
            TextDocumentBlock("after", "После видео"),
            TextDocumentBlock("paragraph", "Следующий абзац")
        ))

        val editable = NoteDocumentTextCodec.toEditable(document)

        assertEquals("До видео\n\uFFFC\nПосле видео\n\nСледующий абзац", editable.toString())
    }

    @Test
    fun mediaDoesNotAddAnotherLineBreakWhenTextAlreadyEndsWithEnter() {
        val document = NoteDocument(blocks = listOf(
            TextDocumentBlock("before", "До видео\n"),
            LinkDocumentBlock("video", "https://youtu.be/abc123", "YouTube", resourceType = "youtube")
        ))

        val editable = NoteDocumentTextCodec.toEditable(document)

        assertEquals("До видео\n\uFFFC", editable.toString())
    }

    @Test
    fun youtubeOEmbedTitleIsParsedAndUsedInCollapsedCardProjection() {
        val title = NoteVideoThumbnailStore.parseOEmbedTitle(
            """{"title":"Название настоящего ролика","author_name":"Автор"}"""
        )
        val document = NoteDocument(blocks = listOf(
            LinkDocumentBlock("video", "https://youtu.be/abc123", title ?: "YouTube", resourceType = "youtube")
        ))

        assertEquals("Название настоящего ролика", title)
        assertEquals("Название настоящего ролика", NoteDocumentOperations.toLegacyBlocks(document).single().text)
        assertNull(NoteVideoThumbnailStore.parseOEmbedTitle("""{"title":""}"""))
        assertNull(NoteVideoThumbnailStore.parseOEmbedTitle("not-json"))
    }

    @Test
    fun unknownBlockTypeIsRejectedInsteadOfSilentlyDropped() {
        val json = org.json.JSONObject()
            .put("schemaVersion", 1)
            .put("blocks", org.json.JSONArray().put(
                org.json.JSONObject().put("id", "unknown").put("type", "future_block")
            ))

        val error = runCatching { NoteDocumentJsonCodec.fromJson(json) }.exceptionOrNull()

        assertNotNull(error)
        assertNull(NoteDocumentOperations.find(NoteDocument(), "unknown"))
    }

    @Test
    fun compatibilityProjectionKeepsTextAndOmitsNonTextualStructure() {
        val document = NoteDocument(blocks = listOf(
            TextDocumentBlock("a", "Текст"),
            LinkDocumentBlock("link", "https://example.com", "Сайт"),
            ImageDocumentBlock("image", "asset", "Фото"),
            GroupDocumentBlock("group", "Группа", children = listOf(
                TextDocumentBlock("check", "Пункт")
            ))
        ))

        val projection = NoteDocumentOperations.toLegacyBlocks(document)

        assertEquals(listOf("Текст", "Сайт", "Фото", "Пункт"), projection.map { it.text })
        assertFalse(projection.last().isChecklist)
        assertFalse(projection.last().checked)
    }
}
