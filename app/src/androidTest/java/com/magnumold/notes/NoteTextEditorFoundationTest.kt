package com.magnumold.notes

import android.graphics.Typeface
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.viewinterop.AndroidView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class NoteTextEditorFoundationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun mountEditor(onReady: (NoteDocumentEditText) -> Unit) {
        composeRule.setContent {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context -> NoteDocumentEditText(context).also(onReady) },
                update = { onReady(it) }
            )
        }
    }

    @Test
    fun oneEditableRoundTripsTextBlocksAndFormatting() {
        lateinit var editor: NoteDocumentEditText
        val document = NoteDocument(blocks = listOf(
            TextDocumentBlock("first", "Привет мир", listOf(
                InlineTextStyle(0, 6, InlineTextStyleType.BOLD),
                InlineTextStyle(7, 10, InlineTextStyleType.ITALIC)
            )),
            HeadingDocumentBlock("heading", "Заголовок", 2),
            ListItemDocumentBlock("list", "Пункт", DocumentListStyle.BULLET, 0),
            LinkDocumentBlock("link", "https://example.com", "Сайт"),
            ImageDocumentBlock("image", "image-asset", "Фото"),
        ))
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(document)
            assertEquals(document, editor.documentSnapshot())
            assertEquals(2, editor.text.getSpans(0, editor.text.length, DocumentObjectSpan::class.java).size)
            assertEquals(1, editor.text.getSpans(0, editor.text.length, android.text.style.StyleSpan::class.java)
                .count { it.style == Typeface.BOLD })
        }
    }

    @Test
    fun russianImeCompositionKeepsInlineObjectsAndStableBlockIds() {
        lateinit var editor: NoteDocumentEditText
        val document = NoteDocument(blocks = listOf(
            TextDocumentBlock("body", "Текст"),
            LinkDocumentBlock("link", "https://example.com", "Сайт")
        ))
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(document)
            editor.setSelection(0)
            val inputConnection = editor.onCreateInputConnection(EditorInfo())!!
            inputConnection.setComposingText("Привет ", 1)
            inputConnection.finishComposingText()
            val snapshot = editor.documentSnapshot()
            assertEquals("body", snapshot.blocks.first().id)
            assertTrue((snapshot.blocks.first() as TextDocumentBlock).text.startsWith("Привет "))
            assertTrue(snapshot.blocks.any { it.id == "link" })
            assertEquals(1, editor.text.getSpans(0, editor.text.length, DocumentObjectSpan::class.java).size)
        }
    }

    @Test
    fun backspaceDeletesAnInlineObjectAsOneCharacterAndPreservesAdjacentBlocks() {
        lateinit var editor: NoteDocumentEditText
        val document = NoteDocument(blocks = listOf(
            TextDocumentBlock("before", "До"),
            LinkDocumentBlock("link", "https://example.com", "Сайт"),
            TextDocumentBlock("after", "После")
        ))
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(document)
            val objectSpan = editor.text.getSpans(0, editor.text.length, DocumentObjectSpan::class.java).single()
            editor.setSelection(editor.text.getSpanEnd(objectSpan))
            editor.onCreateInputConnection(EditorInfo())!!.deleteSurroundingText(1, 0)
            val snapshot = editor.documentSnapshot()
            assertEquals(listOf("before", "after"), snapshot.blocks.map { it.id })
            assertEquals("До", (snapshot.blocks[0] as TextDocumentBlock).text)
            assertEquals("После", (snapshot.blocks[1] as TextDocumentBlock).text)
        }
    }

    @Test
    fun ordinaryLinkOpensOnlyWhenItsVisibleTitleOrUrlTextIsTouched() {
        val link = LinkDocumentBlock(
            id = "link",
            url = "https://example.com",
            title = "Открыть сайт",
            description = "example.com"
        )
        val span = DocumentObjectSpan(link)
        val textSize = 48f
        val spanLeft = 20f
        val baseline = 500f
        val titlePaint = android.graphics.Paint().apply {
            this.textSize = textSize * 0.88f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleX = spanLeft + 1f + textSize * 0.8f + titlePaint.measureText("Открыть сайт") / 2f
        val blockTop = baseline - textSize * 4.8f
        val titleBaseline = blockTop + textSize * 2.35f
        val titleY = titleBaseline + (titlePaint.fontMetrics.top + titlePaint.fontMetrics.bottom) / 2f

        assertTrue(
            span.containsLinkTextPoint(
                titleX, titleY, spanLeft, baseline, textSize,
                (titlePaint.fontMetrics.bottom - titlePaint.fontMetrics.top)
            )
        )
        // This point is still inside the large link card, but not on its title or URL.
        assertFalse(
            span.containsLinkTextPoint(
                spanLeft + textSize * 10f,
                blockTop + textSize * 2f,
                spanLeft,
                baseline,
                textSize,
                (titlePaint.fontMetrics.bottom - titlePaint.fontMetrics.top)
            )
        )
    }

    @Test
    fun secondVideoCanBeInsertedWhenCaretIsOnTheFirstVideo() {
        lateinit var editor: NoteDocumentEditText
        val firstVideo = LinkDocumentBlock(
            id = "first-video",
            url = "https://www.youtube.com/watch?v=first",
            title = "Первое видео",
            resourceType = "youtube",
            thumbnailUrl = "https://img.youtube.com/vi/first/hqdefault.jpg"
        )
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument(blocks = listOf(
                TextDocumentBlock("body", "Текст"),
                firstVideo
            )))
            val firstVideoSpan = editor.text.getSpans(
                0, editor.text.length, DocumentObjectSpan::class.java
            ).single()
            editor.setSelection(editor.text.getSpanEnd(firstVideoSpan))

            assertTrue(editor.insertLinkAfterCurrentBlock(LinkDocumentBlock(
                id = "second-video",
                url = "https://www.youtube.com/watch?v=second",
                title = "Второе видео",
                resourceType = "youtube",
                thumbnailUrl = "https://img.youtube.com/vi/second/hqdefault.jpg"
            )))
            val videos = editor.documentSnapshot().blocks.filterIsInstance<LinkDocumentBlock>()
            assertEquals(listOf("first-video", "second-video"), videos.map { it.id })
        }
    }

    @Test
    fun typingInsideTextKeepsTheOriginalBlockIdAndExistingFormatting() {
        lateinit var editor: NoteDocumentEditText
        val document = NoteDocument(blocks = listOf(
            TextDocumentBlock("body", "abcd", listOf(InlineTextStyle(0, 2, InlineTextStyleType.BOLD)))
        ))
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(document)
            editor.setSelection(2)
            editor.onCreateInputConnection(EditorInfo())!!.commitText("Я", 1)
            val snapshot = editor.documentSnapshot()
            assertEquals("body", snapshot.blocks.single().id)
            assertEquals("abЯcd", (snapshot.blocks.single() as TextDocumentBlock).text)
            assertEquals(listOf(InlineTextStyle(0, 2, InlineTextStyleType.BOLD)),
                (snapshot.blocks.single() as TextDocumentBlock).styles)
        }
    }

    @Test
    fun inlineFormattingCanBeAppliedAndRemovedWithoutChangingText() {
        lateinit var editor: NoteDocumentEditText
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument(blocks = listOf(TextDocumentBlock("body", "abcdef"))))
            editor.setSelection(1, 5)
            assertTrue(editor.toggleInlineStyle(InlineTextStyleType.BOLD))
            assertEquals(listOf(InlineTextStyle(1, 5, InlineTextStyleType.BOLD)),
                (editor.documentSnapshot().blocks.single() as TextDocumentBlock).styles)
            editor.setSelection(2, 4)
            assertTrue(editor.toggleInlineStyle(InlineTextStyleType.BOLD))
            assertEquals(
                listOf(
                    InlineTextStyle(1, 2, InlineTextStyleType.BOLD),
                    InlineTextStyle(4, 5, InlineTextStyleType.BOLD)
                ),
                (editor.documentSnapshot().blocks.single() as TextDocumentBlock).styles
            )
            assertEquals("abcdef", editor.text.toString())
        }
    }

    @Test
    fun replacingDocumentPreservesRequestedSelectionAndNoOpDoesNotResetSelection() {
        lateinit var editor: NoteDocumentEditText
        val document = NoteDocument(blocks = listOf(TextDocumentBlock("body", "abc")))
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(document, selectionStart = 1, selectionEnd = 2)
            assertEquals(1, editor.selectionStart)
            assertEquals(2, editor.selectionEnd)
            editor.setDocument(document)
            assertEquals(1, editor.selectionStart)
            assertEquals(2, editor.selectionEnd)
        }
    }

    @Test
    fun typingAtEndOfTextBlockDoesNotAbsorbTheParagraphSeparator() {
        lateinit var editor: NoteDocumentEditText
        val document = NoteDocument(blocks = listOf(
            TextDocumentBlock("first", "A"),
            TextDocumentBlock("second", "B")
        ))
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(document)
            editor.setSelection(1)
            editor.onCreateInputConnection(EditorInfo())!!.commitText("X", 1)

            val snapshot = editor.documentSnapshot()
            assertEquals(listOf("first", "second"), snapshot.blocks.map { it.id })
            assertEquals(listOf("AX", "B"), snapshot.blocks.map { (it as TextDocumentBlock).text })
        }
    }

    @Test
    fun firstTypingInAnEmptyTextBlockKeepsItsStableId() {
        lateinit var editor: NoteDocumentEditText
        val document = NoteDocument(blocks = listOf(TextDocumentBlock("empty", "")))
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(document)
            editor.setSelection(0)
            editor.onCreateInputConnection(EditorInfo())!!.commitText("Первый текст", 1)

            val block = editor.documentSnapshot().blocks.single() as TextDocumentBlock
            assertEquals("empty", block.id)
            assertEquals("Первый текст", block.text)
        }
    }

    @Test
    fun italicAndStrikethroughUseIndependentInlineSpans() {
        lateinit var editor: NoteDocumentEditText
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument(blocks = listOf(TextDocumentBlock("body", "слово"))))
            editor.setSelection(0, 5)
            assertTrue(editor.toggleInlineStyle(InlineTextStyleType.ITALIC))
            assertTrue(editor.toggleInlineStyle(InlineTextStyleType.STRIKETHROUGH))
            assertEquals(
                listOf(
                    InlineTextStyle(0, 5, InlineTextStyleType.ITALIC),
                    InlineTextStyle(0, 5, InlineTextStyleType.STRIKETHROUGH)
                ),
                (editor.documentSnapshot().blocks.single() as TextDocumentBlock).styles
            )
        }
    }

    @Test
    fun typingBeforeAnyExternalDocumentBindingKeepsTheInitialBlockId() {
        lateinit var editor: NoteDocumentEditText
        mountEditor { editor = it }
        composeRule.runOnIdle {
            val initialId = editor.documentSnapshot().blocks.single().id
            editor.setSelection(0)
            editor.onCreateInputConnection(EditorInfo())!!.commitText("Начало", 1)
            val block = editor.documentSnapshot().blocks.single() as TextDocumentBlock
            assertEquals(initialId, block.id)
            assertEquals("Начало", block.text)
        }
    }
}
