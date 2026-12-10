package com.magnumold.notes

import android.graphics.Canvas
import android.graphics.Paint
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ReplacementSpan
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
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

    @Test
    fun nativeInputConnectionCommitsRussianTextWithoutLosingInlineObject() {
        lateinit var editor: EditText
        composeRule.setContent {
            MaterialTheme { SpannableEditTextSpike { editor = it } }
        }
        composeRule.runOnIdle {
            val connection = editor.onCreateInputConnection(EditorInfo())!!
            editor.setSelection(0)
            connection.setComposingText("Привет ", 1)
            connection.finishComposingText()

            assertTrue(editor.text.toString().startsWith("Привет Текст до "))
            assertEquals(1, editor.text.getSpans(0, editor.text.length, InlineObjectSpan::class.java).size)
        }
    }

    @Test
    fun inputConnectionBackspaceRemovesInlineObjectAndPreservesNeighboringText() {
        lateinit var editor: EditText
        composeRule.setContent {
            MaterialTheme { SpannableEditTextSpike { editor = it } }
        }
        composeRule.runOnIdle {
            val editable = editor.text
            val span = editable.getSpans(0, editable.length, InlineObjectSpan::class.java).single()
            val end = editable.getSpanEnd(span)
            editor.setSelection(end)
            val connection = editor.onCreateInputConnection(EditorInfo())!!
            connection.deleteSurroundingText(1, 0)

            assertEquals("Текст до  и после", editable.toString())
            assertTrue(editable.getSpans(0, editable.length, InlineObjectSpan::class.java).isEmpty())
        }
    }

    @Test
    fun nativeSelectAllIncludesTextAndInlineObjectInOneSelection() {
        lateinit var editor: EditText
        composeRule.setContent {
            MaterialTheme { SpannableEditTextSpike { editor = it } }
        }
        composeRule.runOnIdle {
            editor.selectAll()
            assertEquals(0, editor.selectionStart)
            assertEquals(editor.text.length, editor.selectionEnd)
            assertEquals(1, editor.text.getSpans(0, editor.text.length, InlineObjectSpan::class.java).size)
        }
    }
    @Test
    fun blockReplacementSpanOccupiesItsOwnTallDocumentLine() {
        lateinit var editor: EditText
        composeRule.setContent {
            MaterialTheme { SpannableEditTextSpike { editor = it } }
        }
        composeRule.runOnIdle {
            val width = (editor.width - editor.totalPaddingLeft - editor.totalPaddingRight).coerceAtLeast(1)
            val blockHeight = (96f * editor.resources.displayMetrics.density).toInt()
            val blockText = SpannableStringBuilder("Текст до блока\n\uFFFC\nТекст после блока")
            val objectStart = blockText.indexOf("\uFFFC")
            blockText.setSpan(
                TestBlockPreviewSpan(width, blockHeight),
                objectStart,
                objectStart + 1,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            editor.setText(blockText)
            editor.requestLayout()
            editor.measure(
                View.MeasureSpec.makeMeasureSpec(editor.width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            editor.layout(0, 0, editor.measuredWidth, editor.measuredHeight)

            val textLayout = editor.layout
            val blockLine = textLayout.getLineForOffset(objectStart)
            val blockLineHeight = textLayout.getLineBottom(blockLine) - textLayout.getLineTop(blockLine)
            val beforeLine = textLayout.getLineForOffset(0)
            val afterTextStart = blockText.indexOf("Текст после блока")
            val afterLine = textLayout.getLineForOffset(afterTextStart)

            assertTrue("Block line should reserve the requested vertical space", blockLineHeight >= blockHeight)
            assertTrue("Block should occupy a separate line after preceding text", blockLine > beforeLine)
            assertTrue("Following text should start after the block line", afterLine > blockLine)
            assertEquals(1, editor.text.getSpans(objectStart, objectStart + 1, TestBlockPreviewSpan::class.java).size)
        }
    }

}


private class TestBlockPreviewSpan(
    private val widthPx: Int,
    private val heightPx: Int
) : ReplacementSpan() {
    override fun getSize(
        paint: Paint,
        text: CharSequence,
        start: Int,
        end: Int,
        fm: Paint.FontMetricsInt?
    ): Int {
        fm?.let {
            it.top = -heightPx
            it.ascent = -heightPx
            it.descent = 0
            it.bottom = 0
            it.leading = 0
        }
        return widthPx
    }

    override fun draw(
        canvas: Canvas,
        text: CharSequence,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint
    ) {
        val oldColor = paint.color
        val oldStyle = paint.style
        paint.color = 0xff777777.toInt()
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(
            x,
            y - heightPx.toFloat(),
            x + widthPx,
            y.toFloat(),
            12f,
            12f,
            paint
        )
        paint.color = oldColor
        paint.style = oldStyle
    }
}
