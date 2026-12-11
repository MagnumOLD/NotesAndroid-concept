package com.magnumold.notes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.StaticLayout
import android.text.TextUtils
import android.text.Layout
import android.text.style.LineBackgroundSpan
import android.text.style.LineHeightSpan
import android.text.style.ReplacementSpan
import kotlin.math.max

internal enum class DocumentBlockVisualKind { LINK, VIDEO, IMAGE, DIVIDER, GROUP, OTHER }

internal data class DocumentBlockPresentationSpec(
    val kind: DocumentBlockVisualKind,
    val title: String,
    val subtitle: String,
    val heightEm: Float,
    val widthEm: Float
)

internal object DocumentBlockPresentation {
    fun describe(block: DocumentBlock): DocumentBlockPresentationSpec = when (block) {
        is LinkDocumentBlock -> {
            val video = block.resourceType.equals("video", true) ||
                block.resourceType.equals("youtube", true) ||
                block.url.contains("youtube.com", true) ||
                block.url.contains("youtu.be", true)
            DocumentBlockPresentationSpec(
                kind = if (video) DocumentBlockVisualKind.VIDEO else DocumentBlockVisualKind.LINK,
                title = block.title.takeUnless { it.isBlank() || it.equals("YouTube", true) }
                    ?: if (video) "Видео" else "Ссылка",
                subtitle = if (
                    video && (block.resourceType.equals("youtube", true) ||
                        block.url.contains("youtube.com", true) || block.url.contains("youtu.be", true))
                ) {
                    "YouTube · Видео"
                } else if (video) {
                    "Видео"
                } else {
                    block.description.ifBlank { block.url }
                },
                heightEm = if (video) 13.2f else 4.8f,
                widthEm = 18f
            )
        }
        is ImageDocumentBlock -> DocumentBlockPresentationSpec(
            DocumentBlockVisualKind.IMAGE,
            block.caption.ifBlank { "Изображение" },
            "Вложение",
            7.4f,
            18f
        )
        is DividerDocumentBlock -> DocumentBlockPresentationSpec(
            DocumentBlockVisualKind.DIVIDER, "", "", 1.8f, 18f
        )
        is GroupDocumentBlock -> DocumentBlockPresentationSpec(
            DocumentBlockVisualKind.GROUP,
            block.title.ifBlank { "Группа" },
            when {
                block.collapsed -> "Содержимое свёрнуто"
                block.children.isEmpty() -> "Пустая группа"
                else -> "${block.children.size} элементов"
            },
            3.5f,
            18f
        )
        else -> DocumentBlockPresentationSpec(
            DocumentBlockVisualKind.OTHER, "Элемент", "", 3.5f, 18f
        )
    }
}

/**
 * A divider has its own paragraph metrics and background drawing. It does not
 * borrow the attachment preview renderer or enlarge neighboring text lines.
 */
internal class DividerDocumentSpan(
    val block: DividerDocumentBlock,
    private val extraVerticalSpacePx: Int,
    private val horizontalInsetPx: Int,
    private val strokeWidthPx: Float
) : ReplacementSpan(), LineBackgroundSpan, LineHeightSpan {
    override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int = 1

    override fun draw(
        canvas: Canvas, text: CharSequence, start: Int, end: Int,
        x: Float, top: Int, y: Int, bottom: Int, paint: Paint
    ) = Unit

    override fun chooseHeight(
        text: CharSequence, start: Int, end: Int, spanstartv: Int, v: Int,
        fm: Paint.FontMetricsInt
    ) {
        val extra = extraVerticalSpacePx.coerceAtLeast(0)
        val before = extra / 2
        val after = extra - before
        fm.top -= before
        fm.ascent -= before
        fm.descent += after
        fm.bottom += after
    }

    override fun drawBackground(
        canvas: Canvas, paint: Paint, left: Int, right: Int, top: Int,
        baseline: Int, bottom: Int, text: CharSequence, start: Int, end: Int, lineNumber: Int
    ) {
        val oldColor = paint.color
        val oldStyle = paint.style
        val oldWidth = paint.strokeWidth
        val oldCap = paint.strokeCap
        val oldAntiAlias = paint.isAntiAlias
        val darkText = luminance(oldColor) < 0.45
        paint.color = if (darkText) Color.argb(76, 0, 0, 0) else Color.argb(92, 255, 255, 255)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = strokeWidthPx.coerceAtLeast(1f)
        paint.strokeCap = Paint.Cap.ROUND
        paint.isAntiAlias = true
        val lineLeft = (left + horizontalInsetPx).toFloat()
        val lineRight = (right - horizontalInsetPx).toFloat()
        if (lineRight > lineLeft) {
            canvas.drawLine(lineLeft, (top + bottom) * 0.5f, lineRight, (top + bottom) * 0.5f, paint)
        }
        paint.color = oldColor
        paint.style = oldStyle
        paint.strokeWidth = oldWidth
        paint.strokeCap = oldCap
        paint.isAntiAlias = oldAntiAlias
    }

    private fun luminance(color: Int): Double {
        val r = Color.red(color) / 255.0
        val g = Color.green(color) / 255.0
        val b = Color.blue(color) / 255.0
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }
}

/**
 * A semantic block renderer for the single native Editable stream.
 *
 * The span deliberately draws a compact preview instead of a generic grey
 * placeholder. It does not fetch remote content or pretend an image asset has
 * been loaded; attachment loading and block actions are handled by later host
 * integration work.
 */
internal class DocumentObjectSpan(
    var block: DocumentBlock,
    private val imageBitmap: Bitmap? = null,
    private val videoBitmap: Bitmap? = null,
    private val videoPreviewWidthPx: Int = 0
) : ReplacementSpan() {
    private val spec get() = DocumentBlockPresentation.describe(block)

    override fun getSize(
        paint: Paint,
        text: CharSequence,
        start: Int,
        end: Int,
        fm: Paint.FontMetricsInt?
    ): Int {
        val width = blockWidth(paint.textSize)
        val height = max(blockHeight(paint.textSize).toInt(), paint.fontMetricsInt.bottom - paint.fontMetricsInt.top)
        fm?.let {
            it.top = -height
            it.ascent = -height
            it.descent = 0
            it.bottom = 0
            it.leading = 0
        }
        return width
    }

    private fun blockWidth(textSize: Float): Int =
        if (spec.kind == DocumentBlockVisualKind.VIDEO && videoPreviewWidthPx > 0) videoPreviewWidthPx
        else (textSize * spec.widthEm).toInt()

    private fun blockHeight(textSize: Float): Float = if (spec.kind == DocumentBlockVisualKind.VIDEO) {
        // Reserve only the thumbnail, metadata row (including its subtitle baseline),
        // and a small gap before the next paragraph. The old 3em tail left a large void.
        textSize * 0.24f + blockWidth(textSize) * 9f / 16f + textSize * 2.35f
    } else textSize * spec.heightEm

    /** Hit area follows the visible video preview, not the larger replacement span. */
    fun containsVideoPreviewPoint(
        x: Float,
        y: Float,
        spanLeft: Float,
        baseline: Float,
        textSize: Float,
        fontHeight: Float
    ): Boolean {
        if (spec.kind != DocumentBlockVisualKind.VIDEO || textSize <= 0f) return false
        val spanWidth = blockWidth(textSize)
        val spanHeight = max(blockHeight(textSize).toInt(), fontHeight.toInt())
        // Match the exact thumbnail bounds used by drawVideoPreview().
        // The image occupies the complete rounded block width without an inner side gutter.
        val previewLeft = spanLeft + 1f
        val previewTop = baseline - spanHeight + textSize * 0.12f
        val previewRight = spanLeft + spanWidth - 1f
        val previewHeight = (previewRight - previewLeft) * 9f / 16f
        val preview = RectF(
            previewLeft,
            previewTop,
            previewRight,
            previewTop + previewHeight
        )
        return preview.contains(x, y)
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
        val oldTextSize = paint.textSize
        val oldTypeface = paint.typeface
        val oldStrokeWidth = paint.strokeWidth
        val oldTextAlign = paint.textAlign
        val oldAntiAlias = paint.isAntiAlias
        val oldStrokeCap = paint.strokeCap
        val width = blockWidth(oldTextSize).toFloat()
        val height = max(blockHeight(oldTextSize).toInt(), paint.fontMetricsInt.bottom - paint.fontMetricsInt.top).toFloat()
        val left = x + 1f
        val right = x + width - 1f
        val blockTop = y - height.toFloat()
        // oldColor is the text foreground, not the editor background.
        // Derive subdued colors from the foreground so subtitles remain visible
        // in both light and dark themes.
        val darkForeground = luminance(oldColor) < 0.45
        val fill = if (darkForeground) Color.argb(10, 0, 0, 0) else Color.argb(13, 255, 255, 255)
        val border = if (darkForeground) Color.argb(34, 0, 0, 0) else Color.argb(54, 255, 255, 255)
        val secondary = if (darkForeground) Color.argb(175, 0, 0, 0) else Color.argb(190, 255, 255, 255)

        paint.isAntiAlias = true
        if (spec.kind != DocumentBlockVisualKind.VIDEO) {
            paint.style = Paint.Style.FILL
            paint.color = fill
            canvas.drawRoundRect(RectF(left, blockTop, right, y.toFloat()), oldTextSize * 0.42f, oldTextSize * 0.42f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(1f, oldTextSize / 16f)
            paint.color = border
            canvas.drawRoundRect(RectF(left, blockTop, right, y.toFloat()), oldTextSize * 0.42f, oldTextSize * 0.42f, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = oldColor
        paint.textSize = oldTextSize * 0.88f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.LEFT

        when (spec.kind) {
            DocumentBlockVisualKind.DIVIDER -> Unit
            DocumentBlockVisualKind.IMAGE -> if (imageBitmap != null) drawImageBitmap(canvas, paint, left, blockTop, right, y.toFloat(), oldTextSize) else drawImagePlaceholder(canvas, paint, left, blockTop, right, y.toFloat(), oldTextSize, secondary)
            DocumentBlockVisualKind.GROUP -> {
                drawText(canvas, paint, spec.title, left + oldTextSize * 0.8f, blockTop + oldTextSize * 1.45f, width - oldTextSize * 2.5f)
                paint.color = secondary
                paint.textSize = oldTextSize * 0.7f
                paint.typeface = Typeface.DEFAULT
                drawText(canvas, paint, spec.subtitle, left + oldTextSize * 0.8f, blockTop + oldTextSize * 2.55f, width - oldTextSize * 2.5f)
                paint.color = secondary
                paint.strokeWidth = max(1.5f, oldTextSize / 10f)
                val cx = right - oldTextSize * 1.05f
                val cy = blockTop + oldTextSize * 1.55f
                canvas.drawLine(cx - oldTextSize * 0.22f, cy - oldTextSize * 0.12f, cx, cy + oldTextSize * 0.1f, paint)
                canvas.drawLine(cx, cy + oldTextSize * 0.1f, cx + oldTextSize * 0.22f, cy - oldTextSize * 0.12f, paint)
            }
            DocumentBlockVisualKind.VIDEO -> {
                drawVideoPreview(
                    canvas, paint, left, blockTop, right, oldTextSize,
                    videoBitmap, spec.title, spec.subtitle, fill, secondary, oldColor
                )
            }
            DocumentBlockVisualKind.LINK, DocumentBlockVisualKind.OTHER -> {
                val isVideo = false
                paint.textSize = oldTextSize * 0.62f
                paint.typeface = Typeface.DEFAULT
                paint.color = secondary
                drawText(canvas, paint, if (isVideo) "ВИДЕО" else if (spec.kind == DocumentBlockVisualKind.LINK) "ССЫЛКА" else "БЛОК",
                    left + oldTextSize * 0.8f, blockTop + oldTextSize * 1.15f, width - oldTextSize * 1.6f)
                paint.textSize = oldTextSize * 0.88f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.color = oldColor
                drawText(canvas, paint, spec.title, left + oldTextSize * 0.8f, blockTop + oldTextSize * 2.35f, width - oldTextSize * 1.6f)
                paint.textSize = oldTextSize * 0.68f
                paint.typeface = Typeface.DEFAULT
                paint.color = secondary
                drawText(canvas, paint, spec.subtitle, left + oldTextSize * 0.8f, blockTop + oldTextSize * (if (isVideo) 4.8f else 3.65f), width - oldTextSize * 1.6f)
                if (isVideo) {
                    val centerX = (left + right) / 2f
                    val centerY = blockTop + height * 0.69f
                    val radius = oldTextSize * 0.92f
                    paint.color = fill
                    canvas.drawCircle(centerX, centerY, radius, paint)
                    paint.color = oldColor
                    val play = android.graphics.Path().apply {
                        moveTo(centerX - oldTextSize * 0.22f, centerY - oldTextSize * 0.38f)
                        lineTo(centerX + oldTextSize * 0.42f, centerY)
                        lineTo(centerX - oldTextSize * 0.22f, centerY + oldTextSize * 0.38f)
                        close()
                    }
                    canvas.drawPath(play, paint)
                }
            }
        }

        paint.color = oldColor
        paint.style = oldStyle
        paint.textSize = oldTextSize
        paint.typeface = oldTypeface
        paint.strokeWidth = oldStrokeWidth
        paint.strokeCap = oldStrokeCap
        paint.textAlign = oldTextAlign
        paint.isAntiAlias = oldAntiAlias
    }

    /**
     * Notion-like inline video treatment: clean 16:9 thumbnail, then a compact
     * metadata row. The thumbnail fills the complete 16:9 viewport using center-crop,
     * so source aspect-ratio differences cannot leave side gutters or letterbox bars.
     */
    private fun drawVideoPreview(
        canvas: Canvas,
        paint: Paint,
        left: Float,
        top: Float,
        right: Float,
        textSize: Float,
        bitmap: Bitmap?,
        title: String,
        subtitle: String,
        fill: Int,
        secondary: Int,
        foreground: Int
    ) {
        val preview = RectF(
            left,
            top + textSize * 0.12f,
            right,
            top + textSize * 0.12f + (right - left) * 9f / 16f
        )
        val radius = textSize * 0.32f
        paint.style = Paint.Style.FILL
        paint.color = fill
        canvas.drawRoundRect(preview, radius, radius, paint)

        if (bitmap != null && bitmap.width > 0 && bitmap.height > 0) {
            // Center-crop instead of fit-center: cover the whole rounded 16:9
            // viewport, clipping only the excess source edges when aspect ratios differ.
            val scale = maxOf(
                preview.width() / bitmap.width.toFloat(),
                preview.height() / bitmap.height.toFloat()
            )
            val scaledWidth = bitmap.width * scale
            val scaledHeight = bitmap.height * scale
            val fitted = RectF(
                preview.centerX() - scaledWidth / 2f,
                preview.centerY() - scaledHeight / 2f,
                preview.centerX() + scaledWidth / 2f,
                preview.centerY() + scaledHeight / 2f
            )
            val clip = Path().apply { addRoundRect(preview, radius, radius, Path.Direction.CW) }
            val save = canvas.save()
            canvas.clipPath(clip)
            // The bitmap must be drawn with full opacity. The paint still holds
            // the translucent placeholder fill color at this point.
            paint.color = Color.WHITE
            paint.alpha = 255
            canvas.drawBitmap(bitmap, Rect(0, 0, bitmap.width, bitmap.height), fitted, paint)
            canvas.restoreToCount(save)
        } else {
            paint.color = secondary
            paint.textSize = textSize * 0.72f
            paint.typeface = Typeface.DEFAULT
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("Превью недоступно", preview.centerX(), preview.centerY() + textSize * 0.25f, paint)
            paint.textAlign = Paint.Align.LEFT
        }

        // Separate, restrained play affordance below the thumbnail.
        val rowTop = preview.bottom + textSize * 0.22f
        val buttonSize = textSize * 1.25f
        val cx = left + buttonSize * 0.5f
        val cy = rowTop + buttonSize * 0.55f
        paint.color = foreground
        val play = Path().apply {
            moveTo(cx - textSize * 0.16f, cy - textSize * 0.25f)
            lineTo(cx + textSize * 0.25f, cy)
            lineTo(cx - textSize * 0.16f, cy + textSize * 0.25f)
            close()
        }
        canvas.drawPath(play, paint)

        val textLeft = left + buttonSize + textSize * 0.28f
        val maxTextWidth = (right - textLeft).coerceAtLeast(textSize)
        paint.color = foreground
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = textSize * 0.72f
        paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val titleLayout = StaticLayout.Builder
            .obtain(title, 0, title.length, android.text.TextPaint(paint), maxTextWidth.toInt().coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setMaxLines(2)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        val titleSave = canvas.save()
        canvas.translate(textLeft, rowTop + textSize * 0.02f)
        titleLayout.draw(canvas)
        canvas.restoreToCount(titleSave)

        paint.color = secondary
        paint.textSize = textSize * 0.56f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText(
            subtitle,
            textLeft,
            rowTop + textSize * 2.05f,
            paint
        )
    }

    private fun drawImageBitmap(
        canvas: Canvas, paint: Paint, left: Float, top: Float, right: Float, bottom: Float, textSize: Float
    ) {
        val bitmap = imageBitmap ?: return
        val imageTop = top + textSize * 0.42f
        val imageBottom = bottom - textSize * 1.65f
        val imageRight = right - textSize * 0.55f
        val destination = RectF(left + textSize * 0.55f, imageTop, imageRight, imageBottom)
        // Fit the complete source image inside the available area. Never crop
        // the user's photo just to fill the preview rectangle.
        val scale = minOf(
            destination.width() / bitmap.width.toFloat(),
            destination.height() / bitmap.height.toFloat()
        )
        val fittedWidth = bitmap.width * scale
        val fittedHeight = bitmap.height * scale
        val fitted = RectF(
            destination.centerX() - fittedWidth / 2f,
            destination.centerY() - fittedHeight / 2f,
            destination.centerX() + fittedWidth / 2f,
            destination.centerY() + fittedHeight / 2f
        )
        val source = Rect(0, 0, bitmap.width, bitmap.height)
        val clip = Path().apply { addRoundRect(destination, textSize * 0.28f, textSize * 0.28f, Path.Direction.CW) }
        val save = canvas.save()
        canvas.clipPath(clip)
        canvas.drawBitmap(bitmap, source, fitted, paint)
        canvas.restoreToCount(save)
        paint.style = Paint.Style.FILL
        paint.textSize = textSize * 0.66f
        paint.typeface = Typeface.DEFAULT
        drawText(canvas, paint, spec.title, left + textSize * 0.65f, bottom - textSize * 0.55f, right - left - textSize * 1.3f)
    }

    private fun drawImagePlaceholder(
        canvas: Canvas,
        paint: Paint,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        textSize: Float,
        secondary: Int
    ) {
        val imageTop = top + textSize * 0.42f
        val imageBottom = bottom - textSize * 1.65f
        val imageRight = right - textSize * 0.55f
        paint.color = secondary
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1f, textSize / 14f)
        canvas.drawRoundRect(RectF(left + textSize * 0.55f, imageTop, imageRight, imageBottom), textSize * 0.28f, textSize * 0.28f, paint)
        paint.style = Paint.Style.FILL
        val baseY = imageBottom - textSize * 0.45f
        canvas.drawCircle(left + textSize * 2.1f, imageTop + textSize * 1.25f, textSize * 0.32f, paint)
        canvas.drawLine(left + textSize * 0.9f, baseY, left + textSize * 3.1f, imageTop + textSize * 1.8f, paint)
        canvas.drawLine(left + textSize * 3.1f, imageTop + textSize * 1.8f, left + textSize * 4.4f, baseY, paint)
        paint.color = secondary
        paint.textSize = textSize * 0.66f
        paint.typeface = Typeface.DEFAULT
        drawText(canvas, paint, spec.title, left + textSize * 0.65f, bottom - textSize * 0.55f, right - left - textSize * 1.3f)
    }

    private fun drawText(canvas: Canvas, paint: Paint, value: String, x: Float, baseline: Float, maxWidth: Float) {
        if (value.isBlank() || maxWidth <= 0f) return
        val count = paint.breakText(value, true, maxWidth, null)
        if (count <= 0) return
        val shown = if (count < value.length) value.substring(0, max(1, count - 1)).trimEnd() + "…" else value
        canvas.drawText(shown, x, baseline, paint)
    }

    private fun luminance(color: Int): Double {
        val r = Color.red(color) / 255.0
        val g = Color.green(color) / 255.0
        val b = Color.blue(color) / 255.0
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }
}
