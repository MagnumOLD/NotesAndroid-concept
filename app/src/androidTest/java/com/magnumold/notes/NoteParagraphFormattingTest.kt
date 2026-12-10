package com.magnumold.notes

import android.text.style.LeadingMarginSpan
import android.view.MotionEvent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoteParagraphFormattingTest {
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
    fun selectedParagraphCanBecomeHeadingAndKeepsItsIdAndText() {
        lateinit var editor: NoteDocumentEditText
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument(blocks = listOf(TextDocumentBlock("p1", "Заголовок"))))
            editor.setSelection(0, 9)
            assertTrue(editor.setCurrentParagraphStyle(NoteParagraphStyle.HEADING_2))
            val block = editor.documentSnapshot().blocks.single() as HeadingDocumentBlock
            assertEquals("p1", block.id)
            assertEquals("Заголовок", block.text)
            assertEquals(2, block.level)
            assertTrue(editor.text.getSpans(0, editor.text.length, HeadingPresentationSpan::class.java).isNotEmpty())
            assertTrue(editor.canUndo())
            assertTrue(editor.undo())
            assertTrue(editor.documentSnapshot().blocks.single() is TextDocumentBlock)
        }
    }

    @Test
    fun bulletAndNumberedListsAreStoredAsSemanticBlocksAndRendered() {
        lateinit var editor: NoteDocumentEditText
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument(blocks = listOf(
                TextDocumentBlock("one", "Первый"),
                TextDocumentBlock("two", "Второй")
            )))
            editor.setSelection(0)
            assertTrue(editor.setCurrentParagraphStyle(NoteParagraphStyle.BULLET))
            editor.setSelection(editor.text.length)
            assertTrue(editor.setCurrentParagraphStyle(NoteParagraphStyle.NUMBERED))
            val snapshot = editor.documentSnapshot()
            assertEquals(DocumentListStyle.BULLET, (snapshot.blocks[0] as ListItemDocumentBlock).style)
            assertEquals(DocumentListStyle.NUMBERED, (snapshot.blocks[1] as ListItemDocumentBlock).style)
            assertEquals(2, editor.text.getSpans(0, editor.text.length, DocumentListMarkerSpan::class.java).size)
            assertTrue(editor.text.getSpans(0, editor.text.length, LeadingMarginSpan::class.java).isNotEmpty())
        }
    }

    @Test
    fun dividerIsInsertedAfterCurrentParagraphAndCanBeUndone() {
        lateinit var editor: NoteDocumentEditText
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument(blocks = listOf(
                TextDocumentBlock("first", "До"),
                TextDocumentBlock("second", "После")
            )))
            editor.setSelection(1)
            assertTrue(editor.insertDividerAfterCurrentBlock())
            val blocks = editor.documentSnapshot().blocks
            assertEquals("first", blocks[0].id)
            assertTrue(blocks[1] is DividerDocumentBlock)
            assertEquals("second", blocks[2].id)
            assertTrue(editor.undo())
            assertEquals(listOf("first", "second"), editor.documentSnapshot().blocks.map { it.id })
        }
    }

    @Test
    fun linkBlockCanBeInsertedAndTappedToOpenItsUrl() {
        lateinit var editor: NoteDocumentEditText
        var openedLink: LinkDocumentBlock? = null
        mountEditor { editor = it }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument(blocks = listOf(
                TextDocumentBlock("before", "Текст"),
                TextDocumentBlock("after", "Продолжение")
            )))
            editor.onLinkClicked = { openedLink = it }
            editor.setSelection(2)
            val link = NoteLinkFactory.create("youtu.be/example123")!!
            assertTrue(editor.insertLinkAfterCurrentBlock(link))
            val blocks = editor.documentSnapshot().blocks
            assertEquals("before", blocks[0].id)
            assertEquals(link, blocks[1])
            assertEquals("after", blocks[2].id)
            assertTrue(editor.text.getSpans(0, editor.text.length, DocumentObjectSpan::class.java)
                .any { it.block == link })
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            editor.layout != null && editor.layout.height > 0
        }
        composeRule.runOnIdle {
            val span = editor.text.getSpans(0, editor.text.length, DocumentObjectSpan::class.java)
                .first { it.block is LinkDocumentBlock }

            // Tapping the preceding text must not activate the video object.
            val textLine = editor.layout.getLineForOffset(0)
            val textX = editor.totalPaddingLeft + editor.layout.getPrimaryHorizontal(0) +
                editor.paint.textSize
            val textY = editor.layout.getLineBaseline(textLine) +
                editor.totalPaddingTop - editor.scrollY
            val textDown = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, textX, textY, 0)
            val textUp = MotionEvent.obtain(0L, 10L, MotionEvent.ACTION_UP, textX, textY, 0)
            editor.dispatchTouchEvent(textDown)
            editor.dispatchTouchEvent(textUp)
            textDown.recycle()
            textUp.recycle()
            assertEquals(null, openedLink)

            val start = editor.text.getSpanStart(span)
            val line = editor.layout.getLineForOffset(start)
            val spanLeft = editor.layout.getPrimaryHorizontal(start)
            val baseline = editor.layout.getLineBaseline(line)
            val textSize = editor.paint.textSize

            // The outer padding belongs to the ReplacementSpan, not to the visible preview.
            val paddingX = editor.totalPaddingLeft + spanLeft + textSize * 0.05f
            val previewCenterY = baseline - textSize * 5.2f +
                editor.totalPaddingTop - editor.scrollY
            val paddingDown = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, paddingX, previewCenterY, 0)
            val paddingUp = MotionEvent.obtain(0L, 10L, MotionEvent.ACTION_UP, paddingX, previewCenterY, 0)
            editor.dispatchTouchEvent(paddingDown)
            editor.dispatchTouchEvent(paddingUp)
            paddingDown.recycle()
            paddingUp.recycle()
            assertEquals("Tapping the invisible outer padding must not open the video", null, openedLink)

            val tapX = editor.totalPaddingLeft + spanLeft + textSize
            val tapY = baseline - textSize * 3f + editor.totalPaddingTop - editor.scrollY
            val down = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, tapX, tapY, 0)
            val up = MotionEvent.obtain(0L, 10L, MotionEvent.ACTION_UP, tapX, tapY, 0)
            editor.dispatchTouchEvent(down)
            editor.dispatchTouchEvent(up)
            down.recycle()
            up.recycle()
            assertEquals("https://youtu.be/example123", openedLink?.url)
        }
    }

    @Test
    fun typingAtEndOfBoldSelectionKeepsFormattingOnNewText() {
        lateinit var editor: NoteDocumentEditText
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument(blocks = listOf(TextDocumentBlock("body", "abc"))))
            editor.setSelection(0, 3)
            assertTrue(editor.toggleInlineStyle(InlineTextStyleType.BOLD))
            editor.setSelection(3)
            editor.onCreateInputConnection(android.view.inputmethod.EditorInfo())!!.commitText("d", 1)
            val block = editor.documentSnapshot().blocks.single() as TextDocumentBlock
            assertEquals("abcd", block.text)
            assertEquals(listOf(InlineTextStyle(0, 4, InlineTextStyleType.BOLD)), block.styles)
        }
    }

    @Test
    fun pressingEnterInChecklistCreatesAnotherIndependentRow() {
        lateinit var editor: NoteDocumentEditText
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument())
            assertTrue(editor.insertChecklistAfterCurrentBlock())
            editor.onCreateInputConnection(android.view.inputmethod.EditorInfo())!!
                .commitText("Первый пункт\nВторой пункт", 1)

            val rows = editor.documentSnapshot().blocks.filterIsInstance<ChecklistDocumentBlock>()
            assertEquals(2, rows.size)
            assertEquals("Первый пункт", rows[0].text)
            assertEquals("Второй пункт", rows[1].text)
            assertTrue(!rows[0].checked)
            assertTrue(!rows[1].checked)
        }
    }

    @Test
    fun ordinaryTypingInChecklistDoesNotCreateExtraRows() {
        lateinit var editor: NoteDocumentEditText
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument())
            assertTrue(editor.insertChecklistAfterCurrentBlock())
            editor.onCreateInputConnection(android.view.inputmethod.EditorInfo())!!
                .commitText("Проверка обычного ввода", 1)

            val rows = editor.documentSnapshot().blocks.filterIsInstance<ChecklistDocumentBlock>()
            assertEquals(1, rows.size)
            assertEquals("Проверка обычного ввода", rows.single().text)
        }
    }

    @Test
    fun checklistSurvivesImeCompositionIncrementalTypingDeletionAndEnter() {
        lateinit var editor: NoteDocumentEditText
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument())
            assertTrue(editor.insertChecklistAfterCurrentBlock())
            val connection = editor.onCreateInputConnection(android.view.inputmethod.EditorInfo())!!

            // Model a composing IME that replaces its composing range as the user types.
            connection.setComposingText("П", 1)
            connection.setComposingText("При", 1)
            connection.setComposingText("Привет", 1)
            connection.finishComposingText()

            var rows = editor.documentSnapshot().blocks.filterIsInstance<ChecklistDocumentBlock>()
            assertEquals("Composing updates must remain inside one checklist row", 1, rows.size)
            assertEquals("Привет", rows.single().text)

            connection.commitText(" мир", 1)
            connection.deleteSurroundingText(1, 0)
            connection.commitText("!", 1)
            rows = editor.documentSnapshot().blocks.filterIsInstance<ChecklistDocumentBlock>()
            assertEquals("Ordinary edits must not create checklist rows", 1, rows.size)
            assertEquals("Привет ми!", rows.single().text)

            // Some IMEs replace the active composing word with a newline on Enter.
            // That edit has both removed and inserted characters and must still split the row.
            connection.setComposingText("пункт", 1)
            connection.commitText("\n", 1)
            connection.commitText("Следующий", 1)
            rows = editor.documentSnapshot().blocks.filterIsInstance<ChecklistDocumentBlock>()
            assertEquals("Enter replacing composing text must create exactly one new row", 2, rows.size)
            assertEquals("Привет ми!пункт", rows[0].text)
            assertEquals("Следующий", rows[1].text)
        }
    }

    @Test
    fun emptyNoteCanStartDirectlyWithAChecklist() {
        lateinit var editor: NoteDocumentEditText
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument())
            assertTrue(editor.insertChecklistAfterCurrentBlock())
            val checklist = editor.documentSnapshot().blocks.single() as ChecklistDocumentBlock
            assertEquals("", checklist.text)
            assertTrue(!checklist.checked)
        }
    }

    @Test
    fun checklistCanBeInsertedAndToggledByTappingItsCheckbox() {
        lateinit var editor: NoteDocumentEditText
        var publishedDocument: NoteDocument? = null
        var checklistId = ""
        mountEditor { editor = it }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument(blocks = listOf(TextDocumentBlock("body", "Заметка"))))
            editor.onDocumentChanged = { publishedDocument = it }
            editor.setSelection(editor.text.length)
            assertTrue(editor.insertChecklistAfterCurrentBlock())
            checklistId = (editor.documentSnapshot().blocks.last() as ChecklistDocumentBlock).id
            assertEquals(
                "",
                (publishedDocument?.blocks?.lastOrNull() as? ChecklistDocumentBlock)?.text
            )
            val before = editor.documentSnapshot().blocks.last() as ChecklistDocumentBlock
            assertEquals("", before.text)
            assertTrue(!before.checked)
            val marker = editor.text.getSpans(0, editor.text.length, DocumentTextBlockSpan::class.java)
                .first { it.original.id == checklistId }
            assertTrue(editor.text.getSpans(
                editor.text.getSpanStart(marker),
                editor.text.getSpanEnd(marker),
                ChecklistMarkerSpan::class.java
            ).isNotEmpty())
        }

        // setText() invalidates the native Layout; wait for Android's next layout
        // pass before calculating the checkbox's rendered touch coordinates.
        composeRule.waitUntil(timeoutMillis = 5_000) {
            editor.layout != null && editor.layout.height > 0
        }
        composeRule.runOnIdle {
            val marker = editor.text.getSpans(0, editor.text.length, DocumentTextBlockSpan::class.java)
                .first { it.original.id == checklistId }
            val line = editor.layout.getLineForOffset(editor.text.getSpanStart(marker))
            val markerSize = editor.paint.textSize * 0.72f
            val tapX = 24f * 0.35f + markerSize / 2f
            val tapY = editor.layout.getLineBaseline(line) - markerSize * 0.28f +
                editor.totalPaddingTop - editor.scrollY
            val down = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, tapX, tapY, 0)
            val up = MotionEvent.obtain(0L, 10L, MotionEvent.ACTION_UP, tapX, tapY, 0)
            editor.dispatchTouchEvent(down)
            editor.dispatchTouchEvent(up)
            down.recycle()
            up.recycle()

            val after = editor.documentSnapshot().blocks.last() as ChecklistDocumentBlock
            assertTrue("Tapping the checkbox must toggle its independent checked state", after.checked)
            assertEquals("", after.text)
            assertEquals(
                true,
                (publishedDocument?.blocks?.lastOrNull() as? ChecklistDocumentBlock)?.checked
            )
            editor.onCreateInputConnection(android.view.inputmethod.EditorInfo())!!.commitText("Новый пункт", 1)
            val typed = editor.documentSnapshot().blocks.last() as ChecklistDocumentBlock
            assertEquals("Новый пункт", typed.text)
            assertTrue(typed.checked)
        }
    }

    @Test
    fun formattingCanBeEnabledAtCaretForNextTypedText() {
        lateinit var editor: NoteDocumentEditText
        mountEditor { editor = it }
        composeRule.runOnIdle {
            editor.setDocument(NoteDocument(blocks = listOf(TextDocumentBlock("body", "abc"))))
            editor.setSelection(3)
            assertTrue(editor.toggleInlineStyle(InlineTextStyleType.BOLD))
            assertTrue(editor.isInlineStyleActive(InlineTextStyleType.BOLD))
            editor.onCreateInputConnection(android.view.inputmethod.EditorInfo())!!.commitText("d", 1)
            val block = editor.documentSnapshot().blocks.single() as TextDocumentBlock
            assertEquals("abcd", block.text)
            assertEquals(listOf(InlineTextStyle(3, 4, InlineTextStyleType.BOLD)), block.styles)
        }
    }

}
