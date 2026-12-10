package com.magnumold.notes

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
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
        composeRule.setContent {
            MaterialTheme { SingleFieldInputSpike() }
        }

        val field = composeRule.onNodeWithTag("spike-single-field")
        val completeText = "Первый абзац\\n\\nВторой абзац"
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
        composeRule.setContent {
            MaterialTheme { MultipleFieldInputSpike() }
        }

        composeRule.onNodeWithTag("spike-embedded-content").assertExists()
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
        composeRule.setContent {
            MaterialTheme { MultipleFieldInputSpike() }
        }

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
    fun backspaceAtStartOfBlockMergesItIntoPreviousBlock() {
        composeRule.setContent {
            MaterialTheme { MultipleFieldInputSpike() }
        }

        val second = composeRule.onNodeWithTag("spike-block-1")
        second.performTextInputSelection(TextRange(0))
        second.performKeyInput { pressKey(Key.Backspace) }

        composeRule.onNodeWithTag("spike-block-0")
            .assertTextEquals("Первый текстовый блокВторой текстовый блок")
        composeRule.onAllNodesWithTag("spike-block-1").assertCountEquals(0)
    }

    @Test
    fun deleteAtEndOfBlockMergesNextBlockIntoCurrentBlock() {
        composeRule.setContent {
            MaterialTheme { MultipleFieldInputSpike() }
        }

        val first = composeRule.onNodeWithTag("spike-block-0")
        first.performTextInputSelection(TextRange("Первый текстовый блок".length))
        first.performKeyInput { pressKey(Key.Delete) }

        first.assertTextEquals("Первый текстовый блокВторой текстовый блок")
        composeRule.onAllNodesWithTag("spike-block-1").assertCountEquals(0)
    }

    @Test
    fun multilineInputRemainsInTheSameTextBlock() {
        composeRule.setContent {
            MaterialTheme { MultipleFieldInputSpike() }
        }

        val first = composeRule.onNodeWithTag("spike-block-0")
        first.performTextInputSelection(TextRange(0))
        first.performTextInput("Строка 1\\nСтрока 2")

        first.assertTextEquals("Строка 1\\nСтрока 2Первый текстовый блок")
    }
}
