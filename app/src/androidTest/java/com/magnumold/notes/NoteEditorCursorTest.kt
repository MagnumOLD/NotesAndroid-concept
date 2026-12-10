package com.magnumold.notes

import android.os.SystemClock
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class NoteEditorCursorTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tappingBlankAreaBelowNoteTextKeepsTypingAvailable() {
        var note by mutableStateOf(
            Note(
                id = 7002L,
                title = "",
                blocks = listOf(NoteBlock("Existing note text", id = "body")),
                updated = 1L
            )
        )

        composeRule.setContent {
            MaterialTheme {
                NoteEditor(
                    note = note,
                    dark = false,
                    topBarColor = Color(0xFF202020),
                    addButtonColor = Color(0xFF607D8B),
                    selectionColor = Color(0xFF607D8B),
                    autoFocus = false,
                    onBack = {},
                    onChange = { note = it },
                    onDelete = {},
                    onShare = {}
                )
            }
        }

        val editor = composeRule.onNodeWithTag("note-editor-body")
        // Tap near the bottom edge, well below the one-line text.
        // The entire expanded viewport must belong to the native EditText.
        val editorSize = editor.fetchSemanticsNode().size
        editor.performTouchInput {
            click(
                androidx.compose.ui.geometry.Offset(
                    editorSize.width / 2f,
                    editorSize.height - 8f
                )
            )
        }
        editor.performTextInput(" continued")

        editor.assertTextEquals("Existing note text continued")
    }

    @Test
    fun caretStaysAtRequestedPositionAfterLocalTextEchoFromParent() {
        var note by mutableStateOf(
            Note(
                id = 7001L,
                title = "",
                blocks = listOf(NoteBlock("abcdef", id = "body")),
                updated = 1L
            )
        )

        composeRule.setContent {
            MaterialTheme {
                NoteEditor(
                    note = note,
                    dark = false,
                    topBarColor = Color(0xFF202020),
                    addButtonColor = Color(0xFF607D8B),
                    selectionColor = Color(0xFF607D8B),
                    autoFocus = false,
                    onBack = {},
                    onChange = { note = it },
                    onDelete = {},
                    onShare = {}
                )
            }
        }

        val editor = composeRule.onNodeWithTag("note-editor-body")
        editor.performClick()
        editor.performTextInput("X")
        editor.assertTextEquals("abcdefX")

        // Moving the caret after the parent has received the local text update
        // must not be undone by a delayed Compose state echo.
        editor.performTextInputSelection(TextRange(3))
        composeRule.waitForIdle()
        SystemClock.sleep(700)
        composeRule.waitForIdle()

        editor.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.TextSelectionRange,
                TextRange(3)
            )
        )
        editor.assertTextEquals("abcdefX")
    }

    @Test
    fun leadingInsetMovesWithScrollableNoteContent() {
        val note = Note(
            id = 7003L,
            title = "",
            blocks = listOf(
                NoteBlock((1..80).joinToString("\n") { "Line $it" }, id = "body")
            ),
            updated = 1L
        )

        composeRule.setContent {
            MaterialTheme {
                NoteEditor(
                    note = note,
                    dark = false,
                    topBarColor = Color(0xFF202020),
                    addButtonColor = Color(0xFF607D8B),
                    selectionColor = Color(0xFF607D8B),
                    autoFocus = false,
                    onBack = {},
                    onChange = {},
                    onDelete = {},
                    onShare = {}
                )
            }
        }

        val scrollContainer = composeRule.onNodeWithTag("note-editor-scroll")
        val editor = composeRule.onNodeWithTag("note-editor-body")
        val initialScrollTop = scrollContainer.fetchSemanticsNode().boundsInRoot.top
        val initialEditorTop = editor.fetchSemanticsNode().boundsInRoot.top
        val expectedInset = with(composeRule.density) { 16.dp.toPx() }

        assertEquals(expectedInset, initialEditorTop - initialScrollTop, 1f)

        scrollContainer.performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        val scrolledEditorTop = editor.fetchSemanticsNode().boundsInRoot.top
        assertTrue("The leading inset should scroll away with the note text", scrolledEditorTop < initialEditorTop)
    }

    @Test
    fun trailingInsetRemainsAtEndOfScrollableNoteContent() {
        val note = Note(
            id = 7004L,
            title = "",
            blocks = listOf(
                NoteBlock((1..80).joinToString("\\n") { "Line $it" }, id = "body")
            ),
            updated = 1L
        )

        composeRule.setContent {
            MaterialTheme {
                NoteEditor(
                    note = note,
                    dark = false,
                    topBarColor = Color(0xFF202020),
                    addButtonColor = Color(0xFF607D8B),
                    selectionColor = Color(0xFF607D8B),
                    autoFocus = false,
                    onBack = {},
                    onChange = {},
                    onDelete = {},
                    onShare = {}
                )
            }
        }

        val scrollContainer = composeRule.onNodeWithTag("note-editor-scroll")
        val bottomInset = composeRule.onNodeWithTag("note-editor-bottom-inset")
        val expectedInset = with(composeRule.density) { 16.dp.toPx() }
        assertEquals(
            expectedInset,
            bottomInset.fetchSemanticsNode().boundsInRoot.height,
            1f
        )

        repeat(5) {
            scrollContainer.performTouchInput { swipeUp() }
            composeRule.waitForIdle()
        }

        val viewportBottom = scrollContainer.fetchSemanticsNode().boundsInRoot.bottom
        val insetBottom = bottomInset.fetchSemanticsNode().boundsInRoot.bottom
        assertEquals(
            "The bottom inset should finish at the end of the scroll viewport",
            viewportBottom,
            insetBottom,
            2f
        )
    }

}
