package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
            ChecklistDocumentBlock("check", "Купить молоко", true),
            ListItemDocumentBlock("list", "Пункт", DocumentListStyle.NUMBERED, 1),
            LinkDocumentBlock("link", "https://example.com", "Example", "Description", null, "web"),
            ImageDocumentBlock("image", "asset-1", "Подпись"),
            DividerDocumentBlock("divider"),
            GroupDocumentBlock("group", "Группа", true, listOf(
                TextDocumentBlock("nested", "Внутри")
            ))
        ))

        val restored = NoteDocumentJsonCodec.fromJson(NoteDocumentJsonCodec.toJson(document))

        assertEquals(document, restored)
        assertTrue(NoteDocumentOperations.validate(restored).isEmpty())
    }

    @Test
    fun legacyChecklistAndTextKeepTheirIdsAndMeaning() {
        val legacy = listOf(
            NoteBlock("Обычный текст", id = "text-id"),
            NoteBlock("Готово", checked = true, isChecklist = true, id = "check-id")
        )

        val document = NoteDocumentOperations.fromLegacy(legacy)

        assertEquals("text-id", document.blocks[0].id)
        assertEquals(TextDocumentBlock("text-id", "Обычный текст"), document.blocks[0])
        assertEquals(ChecklistDocumentBlock("check-id", "Готово", true), document.blocks[1])
        assertEquals(legacy, NoteDocumentOperations.toLegacyBlocks(document))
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
    fun nestedBlockCanBeFoundAndChecklistStateChangedIndependently() {
        val checklist = ChecklistDocumentBlock("task", "Проверить", false)
        val document = NoteDocument(blocks = listOf(
            GroupDocumentBlock("group", "Список", children = listOf(checklist))
        ))

        assertNotNull(NoteDocumentOperations.find(document, "task"))
        val changed = NoteDocumentOperations.setChecklistChecked(document, "task", true)
        assertEquals(true, (NoteDocumentOperations.find(changed, "task") as ChecklistDocumentBlock).checked)
        assertEquals(false, checklist.checked)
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
    fun dividerRendersAsVisibleLineOnLightAndDarkBackgrounds() {
        val span = DocumentObjectSpan(DividerDocumentBlock("divider"))
        val bitmap = Bitmap.createBitmap(400, 100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 20f
            color = Color.BLACK
        }

        span.draw(canvas, "\uFFFC", 0, 1, 0f, 0, 70, 70, paint)
        val lightThemePixel = bitmap.getPixel(180, 46)
        assertTrue(Color.alpha(lightThemePixel) >= 140)
        assertEquals(Color.BLACK, Color.rgb(
            Color.red(lightThemePixel),
            Color.green(lightThemePixel),
            Color.blue(lightThemePixel)
        ))

        bitmap.eraseColor(Color.BLACK)
        paint.color = Color.WHITE
        span.draw(canvas, "\uFFFC", 0, 1, 0f, 0, 70, 70, paint)
        val darkThemePixel = bitmap.getPixel(180, 46)
        assertTrue(Color.alpha(darkThemePixel) >= 160)
        assertEquals(Color.WHITE, Color.rgb(
            Color.red(darkThemePixel),
            Color.green(darkThemePixel),
            Color.blue(darkThemePixel)
        ))
    }

    @Test
    fun dividerRemainsAnAtomicDocumentBlockAfterEditableRoundTrip() {
        val document = NoteDocument(blocks = listOf(
            TextDocumentBlock("before", "До разделителя"),
            DividerDocumentBlock("divider"),
            TextDocumentBlock("after", "После разделителя")
        ))

        val editable = NoteDocumentTextCodec.toEditable(document)
        val restored = NoteDocumentTextCodec.fromEditable(editable, document)

        assertEquals(document, restored)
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
            DividerDocumentBlock("divider"),
            LinkDocumentBlock("link", "https://example.com", "Сайт"),
            ImageDocumentBlock("image", "asset", "Фото"),
            GroupDocumentBlock("group", "Группа", children = listOf(
                ChecklistDocumentBlock("check", "Пункт", true)
            ))
        ))

        val projection = NoteDocumentOperations.toLegacyBlocks(document)

        assertEquals(listOf("Текст", "Сайт", "Фото", "Пункт"), projection.map { it.text })
        assertTrue(projection.last().isChecklist)
        assertTrue(projection.last().checked)
    }
}
