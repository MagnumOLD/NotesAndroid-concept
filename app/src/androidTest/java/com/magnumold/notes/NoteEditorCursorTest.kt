package com.magnumold.notes

import android.view.KeyEvent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
        InstrumentationRegistry.getInstrumentation().sendStringSync(" continued")
        composeRule.waitForIdle()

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
        editor.performTouchInput { click(center) }
        InstrumentationRegistry.getInstrumentation().sendStringSync("X")
        composeRule.waitForIdle()
        editor.assertTextEquals("abcdefX")

        // A native key event moves the EditText caret without relying on
        // Compose BasicTextField semantics, which AndroidView does not expose.
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_LEFT)
        InstrumentationRegistry.getInstrumentation().sendStringSync("Y")
        composeRule.waitForIdle()
        editor.assertTextEquals("abcdefYX")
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
