package com.magnumold.notes

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ReplacementSpan
import android.text.style.StyleSpan
import android.widget.EditText
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Test-only prototype: one native EditText owns the complete document.
 * Inline objects occupy one U+FFFC character and are rendered by a ReplacementSpan.
 */
internal class InlineObjectSpan : ReplacementSpan() {
    override fun getSize(
        paint: Paint,
        text: CharSequence,
        start: Int,
        end: Int,
        fm: Paint.FontMetricsInt?
    ): Int = (paint.textSize * 5f).toInt()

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
        canvas.drawRoundRect(x, y + paint.textSize * 0.15f, x + paint.textSize * 4.5f,
            y + paint.textSize * 1.05f, 8f, 8f, paint)
        paint.color = oldColor
        paint.style = oldStyle
    }
}

@Composable
internal fun SpannableEditTextSpike(
    onCreated: (EditText) -> Unit = {}
) {
    AndroidView(
        modifier = Modifier.fillMaxSize().testTag("spike-spannable-edittext"),
        factory = { context: Context ->
            EditText(context).apply {
                setText(
                    SpannableStringBuilder("Текст до \uFFFC и после").apply {
                        setSpan(InlineObjectSpan(), 9, 10, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        setSpan(StyleSpan(Typeface.BOLD), 0, 5, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                )
                setSingleLine(false)
                isVerticalScrollBarEnabled = true
                onCreated(this)
            }
        },
        update = { onCreated(it) }
    )
}
