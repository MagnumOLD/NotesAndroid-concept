package com.magnumold.notes

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.EditText
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class EditorInputStrategySpikeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun singleFieldKeepsTextAsOneSelectableDocumentAcrossParagraphs() {
        composeRule.setContent { MaterialTheme { SingleFieldInputSpike() } }

        val field = composeRule.onNodeWithTag("spike-single-field")
        val completeText = "Первый абзац\n\nВторой абзац"
        field.performTextInputSelection(TextRange(0, completeText.length))
        field.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.TextSelectionRange,
                TextRange(0, completeText.length)
            )
        )
        field.performTextInputSelection(TextRange(0))
        field.performTextInput("Начало ")
        field.assertTextEquals("Начало $completeText")
    }

    @Test
    fun multipleFieldsCanHostComposeContentAndMoveFocusWithImeNext() {
        composeRule.setContent { MaterialTheme { MultipleFieldInputSpike() } }

        composeRule.onAllNodesWithTag("spike-embedded-content").assertCountEquals(1)
        val first = composeRule.onNodeWithTag("spike-block-0")
        val second = composeRule.onNodeWithTag("spike-block-1")
        first.performTextInputSelection(TextRange("Первый текстовый блок".length))
        first.performTextInput(" + изменение")
        first.performImeAction()
        second.performTextInputSelection(TextRange("Второй текстовый блок".length))
        second.performTextInput(" + продолжение")
        first.assertTextEquals("Первый текстовый блок + изменение")
        second.assertTextEquals("Второй текстовый блок + продолжение")
    }

    @Test
    fun eachEditableBlockSupportsNativeSelectionWithinItsOwnText() {
        composeRule.setContent { MaterialTheme { MultipleFieldInputSpike() } }

        val first = composeRule.onNodeWithTag("spike-block-0")
        first.performTextInputSelection(TextRange(0, 5))
        first.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.TextSelectionRange,
                TextRange(0, 5)
            )
        )
        val second = composeRule.onNodeWithTag("spike-block-1")
        second.performTextInputSelection(TextRange(0, 6))
        second.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.TextSelectionRange,
                TextRange(0, 6)
            )
        )
    }

    @Test
    fun multilineInputRemainsInTheSameTextBlock() {
        composeRule.setContent { MaterialTheme { MultipleFieldInputSpike() } }

        val first = composeRule.onNodeWithTag("spike-block-0")
        first.performTextInputSelection(TextRange(0))
        first.performTextInput("Строка 1\nСтрока 2")
        first.assertTextEquals("Строка 1\nСтрока 2Первый текстовый блок")
    }

    @Test
    fun spannableKeepsTextAndInlineObjectInOneSelectableEditable() {
        lateinit var editor: EditText
        composeRule.setContent {
            MaterialTheme { SpannableEditTextSpike { editor = it } }
        }
        composeRule.runOnIdle {
            val editable = editor.text
            val objectSpans = editable.getSpans(0, editable.length, InlineObjectSpan::class.java)
            assertEquals("Текст до \uFFFC и после", editable.toString())
            assertEquals(1, objectSpans.size)
            editor.setSelection(0, editable.length)
            assertEquals(0, editor.selectionStart)
            assertEquals(editable.length, editor.selectionEnd)
            editable.insert(editable.length, "!")
            assertTrue(editable.toString().endsWith("после!"))
            assertEquals(1, editable.getSpans(0, editable.length, InlineObjectSpan::class.java).size)
        }
    }

    @Test
    fun inlineObjectCanBeRemovedAsOneAtomicCharacter() {
        lateinit var editor: EditText
        composeRule.setContent {
            MaterialTheme { SpannableEditTextSpike { editor = it } }
        }
        composeRule.runOnIdle {
            val editable = editor.text
            val span = editable.getSpans(0, editable.length, InlineObjectSpan::class.java).single()
            val start = editable.getSpanStart(span)
            val end = editable.getSpanEnd(span)
            assertEquals(1, end - start)
            editable.delete(start, end)
            assertEquals("Текст до  и после", editable.toString())
            assertTrue(editable.getSpans(0, editable.length, InlineObjectSpan::class.java).isEmpty())
        }
    }

    @Test
    fun formattingSpanCoexistsWithInlineObject() {
        lateinit var editor: EditText
        composeRule.setContent {
            MaterialTheme { SpannableEditTextSpike { editor = it } }
        }
        composeRule.runOnIdle {
            val editable = editor.text
            val boldSpans = editable.getSpans(0, editable.length, android.text.style.StyleSpan::class.java)
            val objectSpans = editable.getSpans(0, editable.length, InlineObjectSpan::class.java)
            assertEquals(1, boldSpans.size)
            assertEquals(0, editable.getSpanStart(boldSpans.single()))
            assertEquals(5, editable.getSpanEnd(boldSpans.single()))
            assertTrue(objectSpans.isNotEmpty())
        }
    }
}
