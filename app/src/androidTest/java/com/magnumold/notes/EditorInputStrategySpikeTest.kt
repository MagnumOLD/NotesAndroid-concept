package com.magnumold.notes

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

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
        val completeText = "Первый абзац\n\nВторой абзац"
        field.performTextInputSelection(TextRange(0, completeText.length))
        field.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.TextSelectionRange,
                TextRange(0, completeText.length)
            )
        )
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

        first.performTextInput(" + изменение")
        first.performImeAction()
        second.performTextInput(" + продолжение")

        first.assertTextEquals("Первый текстовый блок + изменение")
        second.assertTextEquals("Второй текстовый блок + продолжение")
    }

    @Test
    fun separateFieldsExposeIndependentSelectionsRatherThanOneNativeSelectionRange() {
        composeRule.setContent {
            MaterialTheme { MultipleFieldInputSpike() }
        }

        val first = composeRule.onNodeWithTag("spike-block-0")
        val second = composeRule.onNodeWithTag("spike-block-1")
        first.performTextInputSelection(TextRange(0, 5))
        second.performTextInputSelection(TextRange(0, 6))

        composeRule.runOnIdle {
            val firstSelection = first.fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]
            val secondSelection = second.fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]
            assertEquals(TextRange(0, 5), firstSelection)
            assertEquals(TextRange(0, 6), secondSelection)
        }
    }
}
