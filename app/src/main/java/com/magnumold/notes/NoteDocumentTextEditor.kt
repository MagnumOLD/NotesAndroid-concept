package com.magnumold.notes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Editable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.TextPaint
import android.text.TextWatcher
import android.text.style.CharacterStyle
import android.text.style.LeadingMarginSpan
import android.text.Layout
import android.text.style.ReplacementSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import android.widget.EditText

internal class DocumentTextBlockSpan(val original: DocumentBlock) : CharacterStyle() {
    override fun updateDrawState(textPaint: TextPaint) = Unit
}

internal class DocumentListMarkerSpan(
    private val style: DocumentListStyle,
    private val number: Int,
    private val gap: Int
) : LeadingMarginSpan {
    override fun getLeadingMargin(first: Boolean): Int = gap * 2

    override fun drawLeadingMargin(
        canvas: Canvas,
        paint: Paint,
        x: Int,
        dir: Int,
        top: Int,
        baseline: Int,
        bottom: Int,
        text: CharSequence,
        start: Int,
        end: Int,
        first: Boolean,
        layout: Layout?
    ) {
        if (!first) return
        val oldAlign = paint.textAlign
        val oldStyle = paint.style
        if (style == DocumentListStyle.BULLET) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(x.toFloat() + dir * gap, baseline - paint.textSize * 0.35f, paint.textSize * 0.13f, paint)
        } else {
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText("$number.", x.toFloat() + dir * gap, baseline.toFloat(), paint)
        }
        paint.textAlign = oldAlign
        paint.style = oldStyle
    }
}

internal class HeadingPresentationSpan(private val level: Int) : CharacterStyle() {
    override fun updateDrawState(textPaint: TextPaint) {
        textPaint.isFakeBoldText = true
        textPaint.textSize *= when (level) {
            1 -> 1.25f
            2 -> 1.15f
            else -> 1.08f
        }
    }
}

internal class ChecklistMarkerSpan(
    private val checked: Boolean,
    private val gap: Int
) : LeadingMarginSpan {
    override fun getLeadingMargin(first: Boolean): Int = gap * 2

    override fun drawLeadingMargin(
        canvas: Canvas,
        paint: Paint,
        x: Int,
        dir: Int,
        top: Int,
        baseline: Int,
        bottom: Int,
        text: CharSequence,
        start: Int,
        end: Int,
        first: Boolean,
        layout: Layout?
    ) {
        if (!first) return
        val oldColor = paint.color
        val oldStyle = paint.style
        val oldStroke = paint.strokeWidth
        val size = paint.textSize * 0.72f
        val left = x.toFloat() + dir * (gap * 0.35f)
        val topY = baseline - size * 0.78f
        paint.color = oldColor
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = maxOf(1.5f, paint.textSize / 14f)
        canvas.drawRoundRect(left, topY, left + size, topY + size, size * 0.12f, size * 0.12f, paint)
        if (checked) {
            paint.style = Paint.Style.STROKE
            canvas.drawLine(left + size * 0.2f, topY + size * 0.52f, left + size * 0.43f, topY + size * 0.75f, paint)
            canvas.drawLine(left + size * 0.43f, topY + size * 0.75f, left + size * 0.82f, topY + size * 0.25f, paint)
        }
        paint.color = oldColor
        paint.style = oldStyle
        paint.strokeWidth = oldStroke
    }
}

internal enum class NoteParagraphStyle { HEADING_1, HEADING_2, HEADING_3, BULLET, NUMBERED }

/** One native Editable stream; non-text blocks occupy one atomic U+FFFC character. */
internal object NoteDocumentTextCodec {
    private const val OBJECT_REPLACEMENT = '\uFFFC'
    private const val CHECKLIST_ANCHOR = '\u200B'
    private const val TEXT_BLOCK_SEPARATOR = "\n\n"
    private const val OBJECT_BLOCK_SEPARATOR = "\n"

    private fun isTextBlock(block: DocumentBlock): Boolean =
        block is TextDocumentBlock || block is HeadingDocumentBlock ||
            block is ChecklistDocumentBlock || block is ListItemDocumentBlock

    fun toEditable(
        document: NoteDocument,
        imageProvider: ((String) -> Bitmap?)? = null,
        videoProvider: ((String) -> Bitmap?)? = null,
        dividerExtraSpacePx: Int = 18,
        dividerInsetPx: Int = 16,
        dividerStrokeWidthPx: Float = 1f,
        videoPreviewWidthPx: Int = 0
    ): SpannableStringBuilder {
        NoteDocumentOperations.requireValid(document)
        return SpannableStringBuilder().apply {
            var previousTextSpan: DocumentTextBlockSpan? = null
            var previousTextEnd = 0
            var previousBlock: DocumentBlock? = null
            document.blocks.forEachIndexed { index, block ->
                if (index > 0) {
                    val previousText = when (val previous = previousBlock) {
                        is TextDocumentBlock -> previous.text
                        is HeadingDocumentBlock -> previous.text
                        is ChecklistDocumentBlock -> previous.text
                        is ListItemDocumentBlock -> previous.text
                        else -> null
                    }
                    val alreadyEndsWithLineBreak = previousText?.endsWith("\n") == true
                    val separator = when {
                        previousBlock != null && isTextBlock(previousBlock!!) && isTextBlock(block) ->
                            TEXT_BLOCK_SEPARATOR
                        previousBlock != null && isTextBlock(previousBlock!!) &&
                            !isTextBlock(block) && alreadyEndsWithLineBreak -> ""
                        else -> OBJECT_BLOCK_SEPARATOR
                    }
                    append(separator)
                    // Inclusive end affinity is needed when the user types at the
                    // end of a text block. Clamp it after adding the separator so
                    // the separator itself never becomes part of that block.
                    previousTextSpan?.let { span ->
                        setSpan(span, getSpanStart(span), previousTextEnd, Spannable.SPAN_INCLUSIVE_INCLUSIVE)
                    }
                    previousTextSpan = null
                }
                val start = length
                when (block) {
                    is TextDocumentBlock -> append(block.text)
                    is HeadingDocumentBlock -> append(block.text)
                    is ChecklistDocumentBlock -> append(block.text.ifEmpty { CHECKLIST_ANCHOR.toString() })
                    is ListItemDocumentBlock -> append(block.text)
                    else -> append(OBJECT_REPLACEMENT)
                }
                val end = length
                if (block is TextDocumentBlock || block is HeadingDocumentBlock ||
                    block is ChecklistDocumentBlock || block is ListItemDocumentBlock) {
                    val marker = DocumentTextBlockSpan(block)
                    setSpan(marker, start, end, Spannable.SPAN_INCLUSIVE_INCLUSIVE)
                    previousTextSpan = marker
                    previousTextEnd = end
                    when (block) {
                        is TextDocumentBlock -> applyStyles(this, start, block.styles)
                        is HeadingDocumentBlock -> applyStyles(this, start, block.styles)
                        is ListItemDocumentBlock -> Unit
                        else -> Unit
                    }
                } else if (block is DividerDocumentBlock) {
                    setSpan(
                        DividerDocumentSpan(block, dividerExtraSpacePx, dividerInsetPx, dividerStrokeWidthPx),
                        start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                } else {
                    val imageBitmap = (block as? ImageDocumentBlock)?.let { imageProvider?.invoke(it.assetId) }
                    val videoBitmap = (block as? LinkDocumentBlock)
                        ?.takeIf { it.resourceType.equals("youtube", true) }
                        ?.thumbnailUrl?.let { videoProvider?.invoke(it) }
                    setSpan(DocumentObjectSpan(block, imageBitmap, videoBitmap, videoPreviewWidthPx), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                previousBlock = block
            }
            refreshParagraphPresentation(this)
        }
    }

    fun refreshParagraphPresentation(editable: Editable) {
        editable.getSpans(0, editable.length, HeadingPresentationSpan::class.java).forEach(editable::removeSpan)
        editable.getSpans(0, editable.length, DocumentListMarkerSpan::class.java).forEach(editable::removeSpan)
        val markers = editable.getSpans(0, editable.length, DocumentTextBlockSpan::class.java)
            .sortedBy { editable.getSpanStart(it) }
        var numberedIndex = 0
        markers.forEach { marker ->
            val start = editable.getSpanStart(marker)
            val end = editable.getSpanEnd(marker)
            if (start < 0 || end <= start) {
                if (marker.original !is ListItemDocumentBlock || (marker.original as ListItemDocumentBlock).style != DocumentListStyle.NUMBERED) numberedIndex = 0
                return@forEach
            }
            when (val block = marker.original) {
                is HeadingDocumentBlock -> editable.setSpan(
                    HeadingPresentationSpan(block.level), start, end, Spannable.SPAN_EXCLUSIVE_INCLUSIVE
                )
                is ListItemDocumentBlock -> {
                    numberedIndex = if (block.style == DocumentListStyle.NUMBERED) numberedIndex + 1 else 0
                    editable.setSpan(
                        DocumentListMarkerSpan(block.style, numberedIndex.coerceAtLeast(1), 18),
                        start, end, Spannable.SPAN_EXCLUSIVE_INCLUSIVE
                    )
                }
                is ChecklistDocumentBlock -> {
                    numberedIndex = 0
                    editable.setSpan(
                        ChecklistMarkerSpan(block.checked, 24),
                        start, end, Spannable.SPAN_EXCLUSIVE_INCLUSIVE
                    )
                }
                else -> numberedIndex = 0
            }
        }
    }

    fun fromEditable(editable: Editable, fallback: NoteDocument): NoteDocument {
        data class LocatedBlock(val start: Int, val end: Int, val block: DocumentBlock)
        val located = mutableListOf<LocatedBlock>()
        editable.getSpans(0, editable.length, DocumentTextBlockSpan::class.java).forEach { span ->
            val start = editable.getSpanStart(span)
            val end = editable.getSpanEnd(span)
            if (start >= 0 && end >= start) {
                val value = editable.subSequence(start, end).toString()
                val styles = readStyles(editable, start, end)
                val updated = when (val original = span.original) {
                    is TextDocumentBlock -> original.copy(text = value, styles = styles)
                    is HeadingDocumentBlock -> original.copy(text = value, styles = styles)
                    is ChecklistDocumentBlock -> original.copy(text = value.removePrefix(CHECKLIST_ANCHOR.toString()))
                    is ListItemDocumentBlock -> original.copy(text = value)
                    else -> null
                }
                if (updated != null) located += LocatedBlock(start, end, updated)
            }
        }
        editable.getSpans(0, editable.length, DocumentObjectSpan::class.java).forEach { span ->
            val start = editable.getSpanStart(span)
            val end = editable.getSpanEnd(span)
            if (start >= 0 && end >= start) located += LocatedBlock(start, end, span.block)
        }
        editable.getSpans(0, editable.length, DividerDocumentSpan::class.java).forEach { span ->
            val start = editable.getSpanStart(span)
            val end = editable.getSpanEnd(span)
            if (start >= 0 && end >= start) located += LocatedBlock(start, end, span.block)
        }
        val ordered = located.sortedWith(compareBy<LocatedBlock> { it.start }.thenBy { it.end })
            .map { it.block }
        return when {
            ordered.isNotEmpty() -> NoteDocumentOperations.requireValid(NoteDocument(blocks = ordered))
            editable.isEmpty() -> fallback.takeIf { it.blocks.isNotEmpty() }
                ?: NoteDocument(blocks = listOf(TextDocumentBlock()))
            else -> NoteDocument(blocks = listOf(TextDocumentBlock(text = editable.toString())))
        }
    }

    fun applyInlineStyle(editable: Editable, start: Int, end: Int, type: InlineTextStyleType) {
        addStyleSpan(editable, start, end, type)
    }

    fun toggleInlineStyle(editable: Editable, start: Int, end: Int, type: InlineTextStyleType): Boolean {
        if (start < 0 || end > editable.length || start >= end) return false
        val spans = styleSpans(editable, start, end, type)
        val covered = isRangeCovered(spans.map { editable.getSpanStart(it) to editable.getSpanEnd(it) }, start, end)
        if (covered) {
            spans.forEach { span ->
                val spanStart = editable.getSpanStart(span)
                val spanEnd = editable.getSpanEnd(span)
                editable.removeSpan(span)
                if (spanStart < start) addStyleSpan(editable, spanStart, start, type)
                if (spanEnd > end) addStyleSpan(editable, end, spanEnd, type)
            }
        } else {
            addStyleSpan(editable, start, end, type)
        }
        return true
    }

    fun isInlineStyleCovered(editable: Editable, start: Int, end: Int, type: InlineTextStyleType): Boolean {
        if (start < 0 || end > editable.length || start >= end) return false
        return isRangeCovered(
            styleSpans(editable, start, end, type).map { editable.getSpanStart(it) to editable.getSpanEnd(it) },
            start,
            end
        )
    }

    private fun isRangeCovered(ranges: List<Pair<Int, Int>>, start: Int, end: Int): Boolean {
        var cursor = start
        ranges.sortedBy { it.first }.forEach { (rangeStart, rangeEnd) ->
            if (rangeStart <= cursor && rangeEnd > cursor) cursor = rangeEnd
        }
        return cursor >= end
    }

    private fun styleSpans(editable: Editable, start: Int, end: Int, type: InlineTextStyleType): List<Any> =
        when (type) {
            InlineTextStyleType.BOLD -> editable.getSpans(start, end, StyleSpan::class.java)
                .filter { it.style == Typeface.BOLD }
            InlineTextStyleType.ITALIC -> editable.getSpans(start, end, StyleSpan::class.java)
                .filter { it.style == Typeface.ITALIC }
            InlineTextStyleType.STRIKETHROUGH ->
                editable.getSpans(start, end, StrikethroughSpan::class.java).toList()
        }

    private fun addStyleSpan(editable: Editable, start: Int, end: Int, type: InlineTextStyleType) {
        if (start >= end) return
        val span: Any = when (type) {
            InlineTextStyleType.BOLD -> StyleSpan(Typeface.BOLD)
            InlineTextStyleType.ITALIC -> StyleSpan(Typeface.ITALIC)
            InlineTextStyleType.STRIKETHROUGH -> StrikethroughSpan()
        }
        editable.setSpan(span, start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun applyStyles(editable: SpannableStringBuilder, blockStart: Int, styles: List<InlineTextStyle>) {
        styles.forEach { style ->
            val start = blockStart + style.start
            val end = blockStart + style.end
            if (start >= blockStart && end <= editable.length && start < end) addStyleSpan(editable, start, end, style.type)
        }
    }

    private fun readStyles(editable: Editable, start: Int, end: Int): List<InlineTextStyle> {
        if (start >= end) return emptyList()
        val result = mutableListOf<InlineTextStyle>()
        editable.getSpans(start, end, StyleSpan::class.java).forEach { span ->
            val type = when (span.style) {
                Typeface.BOLD -> InlineTextStyleType.BOLD
                Typeface.ITALIC -> InlineTextStyleType.ITALIC
                else -> null
            }
            if (type != null) {
                val localStart = (editable.getSpanStart(span) - start).coerceAtLeast(0)
                val localEnd = (editable.getSpanEnd(span) - start).coerceAtMost(end - start)
                if (localStart < localEnd) result += InlineTextStyle(localStart, localEnd, type)
            }
        }
        editable.getSpans(start, end, StrikethroughSpan::class.java).forEach { span ->
            val localStart = (editable.getSpanStart(span) - start).coerceAtLeast(0)
            val localEnd = (editable.getSpanEnd(span) - start).coerceAtMost(end - start)
            if (localStart < localEnd) result += InlineTextStyle(localStart, localEnd, InlineTextStyleType.STRIKETHROUGH)
        }
        val sorted = result.sortedWith(compareBy<InlineTextStyle> { it.start }.thenBy { it.end }.thenBy { it.type })
        val merged = mutableListOf<InlineTextStyle>()
        sorted.forEach { style ->
            val previous = merged.lastOrNull()
            if (previous != null && previous.type == style.type && style.start <= previous.end) {
                merged[merged.lastIndex] = previous.copy(end = maxOf(previous.end, style.end))
            } else {
                merged += style
            }
        }
        return merged
    }
}

/** Isolated production input surface; the legacy NoteEditorScreen is not changed in this stage. */
internal class NoteDocumentEditText(context: Context) : EditText(context) {
    private var currentDocument = NoteDocument(blocks = listOf(TextDocumentBlock()))
    private var suppressWatcher = false
    private val documentHistory = mutableListOf(currentDocument)
    private var documentHistoryIndex = 0
    private var pendingTypingStyles = mutableSetOf<InlineTextStyleType>()
    private var pendingTypingStyleOffset = -1
    private var lastChangeStart = -1
    private var lastChangeBefore = 0
    private var lastChangeAfter = 0
    // Keep the preview width tied to the editor's last completed layout pass.
    // Re-rendering a document while Compose/IME is measuring must not capture a
    // transient width and silently resize an already inserted YouTube preview.
    private var measuredVideoPreviewWidthPx = 0
    var onDocumentChanged: ((NoteDocument) -> Unit)? = null
    var onLinkClicked: ((LinkDocumentBlock) -> Unit)? = null
    var imagePreviewProvider: ((String) -> Bitmap?)? = null
    var videoPreviewProvider: ((String) -> Bitmap?)? = null

    private fun renderEditable(document: NoteDocument) =
        NoteDocumentTextCodec.toEditable(
            document, imagePreviewProvider, videoPreviewProvider,
            dividerExtraSpacePx = (resources.displayMetrics.density * 18f).toInt(),
            dividerInsetPx = (resources.displayMetrics.density * 16f).toInt(),
            dividerStrokeWidthPx = resources.displayMetrics.density,
            // Prefer the width captured after a completed editor layout. A
            // transient width during a document/IME update must not resize media.
            videoPreviewWidthPx = measuredVideoPreviewWidthPx.takeIf { it > 0 } ?: (
                (width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels) -
                    paddingLeft - paddingRight
                ).coerceAtLeast(1)
        )

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val nextPreviewWidth = (
            w - paddingLeft - paddingRight
            ).coerceAtLeast(1)
        if (nextPreviewWidth == measuredVideoPreviewWidthPx) return
        measuredVideoPreviewWidthPx = nextPreviewWidth
        if (currentDocument.blocks.any { it.containsVideoBlock() }) {
            post { renderDocument(currentDocument) }
        }
    }

    private fun DocumentBlock.containsVideoBlock(): Boolean = when (this) {
        is LinkDocumentBlock -> resourceType.equals("video", true) ||
            resourceType.equals("youtube", true) || url.contains("youtube.com", true) ||
            url.contains("youtu.be", true)
        is GroupDocumentBlock -> children.any { it.containsVideoBlock() }
        else -> false
    }

    var selectionListener: ((Int, Int) -> Unit)? = null

    fun canUndo(): Boolean = documentHistoryIndex > 0
    fun canRedo(): Boolean = documentHistoryIndex < documentHistory.lastIndex

    fun undo(): Boolean {
        if (!canUndo()) return false
        documentHistoryIndex--
        restoreHistoryEntry()
        return true
    }

    fun redo(): Boolean {
        if (!canRedo()) return false
        documentHistoryIndex++
        restoreHistoryEntry()
        return true
    }

    private fun restoreHistoryEntry() {
        val restored = documentHistory[documentHistoryIndex]
        renderDocument(restored)
        onDocumentChanged?.invoke(restored)
    }

    private fun splitChecklistRowsOnNewline(editable: Editable): Boolean {
        // Only split when this exact edit inserted a newline. A checklist span can
        // temporarily overlap structural paragraph separators due to Android span
        // affinity; treating those separators as typed Enter duplicated checklist rows.
        val insertedEnd = lastChangeStart + lastChangeAfter
        if (lastChangeAfter <= 0 ||
            lastChangeStart < 0 || insertedEnd > editable.length ||
            !editable.subSequence(lastChangeStart, insertedEnd).contains('\n')
        ) return false
        val marker = editable.getSpans(0, editable.length, DocumentTextBlockSpan::class.java)
            .firstOrNull { span ->
                val spanStart = editable.getSpanStart(span)
                val spanEnd = editable.getSpanEnd(span)
                span.original is ChecklistDocumentBlock &&
                    spanStart >= 0 && spanEnd >= spanStart &&
                    lastChangeStart >= spanStart && insertedEnd <= spanEnd &&
                    editable.subSequence(lastChangeStart, insertedEnd).contains("\n")
            } ?: return false
        val start = editable.getSpanStart(marker)
        val end = editable.getSpanEnd(marker)
        if (start < 0 || end < start) return false
        val raw = editable.subSequence(start, end).toString()
            .removePrefix("\u200B")
        if ('\n' !in raw) return false
        val segments = raw.split('\n')
        val snapshot = NoteDocumentTextCodec.fromEditable(editable, currentDocument)
        val original = snapshot.blocks.firstOrNull { it.id == marker.original.id } as? ChecklistDocumentBlock
            ?: return false
        val index = snapshot.blocks.indexOfFirst { it.id == original.id }
        if (index < 0) return false
        val updatedBlocks = snapshot.blocks.toMutableList().apply {
            this[index] = original.copy(text = segments.first())
            addAll(index + 1, segments.drop(1).map { ChecklistDocumentBlock(text = it) })
        }
        val updated = NoteDocumentOperations.requireValid(snapshot.copy(blocks = updatedBlocks))
        val lastInserted = updated.blocks[index + segments.size - 1] as ChecklistDocumentBlock
        val rendered = renderEditable(updated)
        val lastMarker = rendered.getSpans(0, rendered.length, DocumentTextBlockSpan::class.java)
            .firstOrNull { it.original.id == lastInserted.id } ?: return false
        val caret = rendered.getSpanEnd(lastMarker)
        applyDocumentEdit(updated, caret, caret)
        return true
    }

    private fun requestVideoPreviews(document: NoteDocument) {
        fun visit(blocks: List<DocumentBlock>) {
            blocks.forEach { block ->
                when (block) {
                    is LinkDocumentBlock -> {
                        val thumbnail = block.thumbnailUrl
                        if (block.resourceType.equals("youtube", true) && !thumbnail.isNullOrBlank()) {
                            NoteVideoThumbnailStore.request(thumbnail) {
                                post { renderDocument(currentDocument) }
                            }
                        }
                    }
                    is GroupDocumentBlock -> visit(block.children)
                    else -> Unit
                }
            }
        }
        visit(document.blocks)
    }

    private fun renderDocument(document: NoteDocument) {
        val oldStart = selectionStart.coerceIn(0, text.length)
        val oldEnd = selectionEnd.coerceIn(0, text.length)
        suppressWatcher = true
        try {
            setText(renderEditable(document), BufferType.EDITABLE)
            currentDocument = document
            setSelection(
                oldStart.coerceIn(0, text.length).coerceAtMost(oldEnd.coerceIn(0, text.length)),
                oldStart.coerceIn(0, text.length).coerceAtLeast(oldEnd.coerceIn(0, text.length))
            )
        } finally {
            suppressWatcher = false
        }
        requestVideoPreviews(document)
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        selectionListener?.invoke(selStart, selEnd)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // AndroidView is hosted inside a scrolling Compose container. Explicitly
        // acquire native focus on touch so blank-area taps can start text input too.
        if (event.actionMasked == MotionEvent.ACTION_DOWN && isEnabled && !hasFocus()) {
            requestFocus()
        }
        if (event.action == MotionEvent.ACTION_UP) {
            val textLayout = layout
            if (textLayout != null && text.isNotEmpty()) {
                val touchY = (event.y.toInt() - totalPaddingTop + scrollY)
                    .coerceIn(0, (textLayout.height - 1).coerceAtLeast(0))
                val line = textLayout.getLineForVertical(touchY)
                val offset = textLayout.getOffsetForHorizontal(line, event.x - totalPaddingLeft)
                    .coerceIn(0, text.length - 1)
                val linkSpan = text.getSpans(offset, offset + 1, DocumentObjectSpan::class.java)
                    .firstOrNull { span ->
                        val spanBlock = span.block as? LinkDocumentBlock
                            ?: return@firstOrNull false
                        val spanStart = text.getSpanStart(span)
                        val spanEnd = text.getSpanEnd(span)
                        if (spanStart < 0 || spanEnd <= spanStart) return@firstOrNull false
                        val spanLine = textLayout.getLineForOffset(spanStart)
                        val baseline = textLayout.getLineBaseline(spanLine).toFloat()
                        val left = textLayout.getPrimaryHorizontal(spanStart)
                        val touchX = event.x - totalPaddingLeft
                        // The ReplacementSpan is larger than the visible YouTube preview.
                        // For videos, only the exact preview rectangle is an active target.
                        if (spanBlock.resourceType.equals("youtube", true) ||
                            spanBlock.resourceType.equals("video", true) ||
                            spanBlock.url.contains("youtube.com", true) ||
                            spanBlock.url.contains("youtu.be", true)) {
                            span.containsVideoPreviewPoint(
                                touchX,
                                touchY.toFloat(),
                                left,
                                baseline,
                                paint.textSize,
                                paint.fontMetricsInt.bottom - paint.fontMetricsInt.top.toFloat()
                            )
                        } else {
                            val top = textLayout.getLineTop(spanLine)
                            val bottom = textLayout.getLineBottom(spanLine)
                            val right = textLayout.getPrimaryHorizontal(spanEnd)
                            touchX >= minOf(left, right) && touchX <= maxOf(left, right) &&
                                touchY >= top && touchY <= bottom
                        }
                    }
                val link = linkSpan?.block as? LinkDocumentBlock
                if (link != null) {
                    onLinkClicked?.invoke(link)
                    performClick()
                    return true
                }
            }
            if (toggleChecklistAtTouch(event.x, event.y)) {
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun toggleChecklistAtTouch(x: Float, y: Float): Boolean {
        val textLayout = layout ?: return false
        // The checkbox is drawn inside the fixed 48 px leading gutter; keep text taps editable.
        if (x > paddingLeft + 48f) return false
        val vertical = (y.toInt() - totalPaddingTop + scrollY).coerceIn(0, (textLayout.height - 1).coerceAtLeast(0))
        val line = textLayout.getLineForVertical(vertical)
        val lineStart = textLayout.getLineStart(line)
        val lineEnd = textLayout.getLineEnd(line)
        val marker = text.getSpans(0, text.length, DocumentTextBlockSpan::class.java)
            .firstOrNull { span ->
                if (span.original !is ChecklistDocumentBlock) return@firstOrNull false
                val blockStart = text.getSpanStart(span)
                val blockEnd = text.getSpanEnd(span)
                blockStart >= 0 && blockEnd >= blockStart &&
                    (lineStart in blockStart..blockEnd ||
                        (blockStart in lineStart until lineEnd.coerceAtLeast(lineStart + 1)))
            } ?: return false
        val snapshot = documentSnapshot()
        val checklist = NoteDocumentOperations.find(snapshot, marker.original.id) as? ChecklistDocumentBlock
            ?: return false
        val updated = NoteDocumentOperations.replace(snapshot, checklist.id, checklist.copy(checked = !checklist.checked))
        val blockStart = text.getSpanStart(marker)
        val blockEnd = text.getSpanEnd(marker)
        val currentStart = selectionStart.coerceIn(0, text.length)
        val currentEnd = selectionEnd.coerceIn(0, text.length)
        val caretStart = if (currentStart <= blockStart) blockEnd else currentStart
        val caretEnd = if (currentEnd <= blockStart) blockEnd else currentEnd
        applyDocumentEdit(updated, caretStart, caretEnd)
        return true
    }

    init {
        setSingleLine(false)
        isVerticalScrollBarEnabled = true
        setHorizontallyScrolling(false)
        inputType = android.text.InputType.TYPE_CLASS_TEXT or
            android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        imeOptions = EditorInfo.IME_ACTION_NONE
        setPadding(0, 0, 0, 0)
        background = null
        // Install the initial empty block anchor before the first keystroke.
        setText(renderEditable(currentDocument), BufferType.EDITABLE)
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                lastChangeStart = start
                lastChangeBefore = count
                lastChangeAfter = after
                if (pendingTypingStyles.isNotEmpty() &&
                    (start != pendingTypingStyleOffset || count > 0)
                ) {
                    pendingTypingStyles.clear()
                    pendingTypingStyleOffset = -1
                }
            }
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(editable: Editable?) {
                if (suppressWatcher || editable == null) return
                if (splitChecklistRowsOnNewline(editable)) return
                if (pendingTypingStyles.isNotEmpty() && lastChangeStart == pendingTypingStyleOffset &&
                    lastChangeBefore == 0 && lastChangeAfter > 0
                ) {
                    pendingTypingStyles.forEach { type ->
                        NoteDocumentTextCodec.applyInlineStyle(editable, lastChangeStart, lastChangeStart + lastChangeAfter, type)
                    }
                    pendingTypingStyleOffset = lastChangeStart + lastChangeAfter
                }
                val updated = NoteDocumentTextCodec.fromEditable(editable, currentDocument)
                NoteDocumentTextCodec.refreshParagraphPresentation(editable)
                if (updated != currentDocument) {
                    currentDocument = updated
                    recordHistory(updated)
                    onDocumentChanged?.invoke(updated)
                }
            }
        })
    }

    fun setDocument(document: NoteDocument, selectionStart: Int? = null, selectionEnd: Int? = null) {
        NoteDocumentOperations.requireValid(document)
        if (document == currentDocument) return
        val oldStart = selectionStart ?: this.selectionStart.coerceIn(0, text.length)
        val oldEnd = selectionEnd ?: this.selectionEnd.coerceIn(0, text.length)
        pendingTypingStyles.clear()
        pendingTypingStyleOffset = -1
        val editable = renderEditable(document)
        suppressWatcher = true
        try {
            setText(editable, BufferType.EDITABLE)
            currentDocument = document
            setSelection(
                oldStart.coerceIn(0, text.length).coerceAtMost(oldEnd.coerceIn(0, text.length)),
                oldStart.coerceIn(0, text.length).coerceAtLeast(oldEnd.coerceIn(0, text.length))
            )
        } finally {
            suppressWatcher = false
        }
        documentHistory.clear()
        documentHistory += document
        documentHistoryIndex = 0
        requestVideoPreviews(document)
    }

    fun documentSnapshot(): NoteDocument = NoteDocumentTextCodec.fromEditable(text, currentDocument)


    fun setCurrentParagraphStyle(style: NoteParagraphStyle): Boolean {
        val editable = text
        val caret = minOf(selectionStart, selectionEnd).coerceIn(0, editable.length)
        val marker = editable.getSpans(0, editable.length, DocumentTextBlockSpan::class.java)
            .firstOrNull { span ->
                val start = editable.getSpanStart(span)
                val end = editable.getSpanEnd(span)
                caret in start..end || (start == end && caret == start)
            } ?: return false
        val snapshot = documentSnapshot()
        val blockId = marker.original.id
        val existing = NoteDocumentOperations.find(snapshot, blockId) ?: return false
        val replacement: DocumentBlock = when (style) {
            NoteParagraphStyle.HEADING_1 -> when (existing) {
                is TextDocumentBlock -> HeadingDocumentBlock(existing.id, existing.text, 1, existing.styles)
                is HeadingDocumentBlock -> existing.copy(level = 1)
                else -> return false
            }
            NoteParagraphStyle.HEADING_2 -> when (existing) {
                is TextDocumentBlock -> HeadingDocumentBlock(existing.id, existing.text, 2, existing.styles)
                is HeadingDocumentBlock -> existing.copy(level = 2)
                else -> return false
            }
            NoteParagraphStyle.HEADING_3 -> when (existing) {
                is TextDocumentBlock -> HeadingDocumentBlock(existing.id, existing.text, 3, existing.styles)
                is HeadingDocumentBlock -> existing.copy(level = 3)
                else -> return false
            }
            NoteParagraphStyle.BULLET -> when (existing) {
                is TextDocumentBlock -> ListItemDocumentBlock(existing.id, existing.text, DocumentListStyle.BULLET)
                is HeadingDocumentBlock -> ListItemDocumentBlock(existing.id, existing.text, DocumentListStyle.BULLET)
                is ListItemDocumentBlock -> existing.copy(style = DocumentListStyle.BULLET)
                else -> return false
            }
            NoteParagraphStyle.NUMBERED -> when (existing) {
                is TextDocumentBlock -> ListItemDocumentBlock(existing.id, existing.text, DocumentListStyle.NUMBERED)
                is HeadingDocumentBlock -> ListItemDocumentBlock(existing.id, existing.text, DocumentListStyle.NUMBERED)
                is ListItemDocumentBlock -> existing.copy(style = DocumentListStyle.NUMBERED)
                else -> return false
            }
        }
        val updated = replaceBlockInDocument(snapshot, blockId, replacement)
        applyDocumentEdit(updated, selectionStart.coerceIn(0, editable.length), selectionEnd.coerceIn(0, editable.length))
        return true
    }

    fun insertChecklistAfterCurrentBlock(): Boolean {
        val editable = text
        val caret = minOf(selectionStart, selectionEnd).coerceIn(0, editable.length)
        val snapshot = documentSnapshot()
        val marker = editable.getSpans(0, editable.length, DocumentTextBlockSpan::class.java)
            .firstOrNull { span -> caret in editable.getSpanStart(span)..editable.getSpanEnd(span) }
        val currentBlock = marker?.let { NoteDocumentOperations.find(snapshot, it.original.id) }
        val emptyTextBlock = (currentBlock as? TextDocumentBlock)
            ?.takeIf { it.text.isEmpty() }
            ?: (snapshot.blocks.singleOrNull() as? TextDocumentBlock)?.takeIf { it.text.isEmpty() }
        val checklistId = emptyTextBlock?.id ?: newDocumentBlockId()
        val checklist = ChecklistDocumentBlock(id = checklistId)
        val updated = when {
            emptyTextBlock != null -> NoteDocumentOperations.replace(snapshot, emptyTextBlock.id, checklist)
            marker != null -> {
                val index = snapshot.blocks.indexOfFirst { it.id == marker.original.id }
                if (index < 0) return false
                NoteDocumentOperations.insert(snapshot, index + 1, checklist)
            }
            snapshot.blocks.isEmpty() -> NoteDocumentOperations.insert(snapshot, 0, checklist)
            else -> return false
        }
        val rendered = renderEditable(updated)
        val insertedMarker = rendered.getSpans(0, rendered.length, DocumentTextBlockSpan::class.java)
            .firstOrNull { it.original.id == checklist.id } ?: return false
        val start = rendered.getSpanStart(insertedMarker)
        val end = rendered.getSpanEnd(insertedMarker)
        applyDocumentEdit(updated, end.coerceAtLeast(start), end.coerceAtLeast(start))
        return true
    }

    fun insertDividerAfterCurrentBlock(): Boolean {
        val editable = text
        val caret = minOf(selectionStart, selectionEnd).coerceIn(0, editable.length)
        val marker = editable.getSpans(0, editable.length, DocumentTextBlockSpan::class.java)
            .firstOrNull { span -> caret in editable.getSpanStart(span)..editable.getSpanEnd(span) }
            ?: return false
        val snapshot = documentSnapshot()
        val index = snapshot.blocks.indexOfFirst { it.id == marker.original.id }
        if (index < 0) return false
        val updated = NoteDocumentOperations.insert(snapshot, index + 1, DividerDocumentBlock())
        applyDocumentEdit(updated, caret, caret)
        return true
    }

    fun insertLinkAfterCurrentBlock(link: LinkDocumentBlock): Boolean {
        val editable = text
        val caret = minOf(selectionStart, selectionEnd).coerceIn(0, editable.length)
        val textMarker = editable.getSpans(0, editable.length, DocumentTextBlockSpan::class.java)
            .firstOrNull { span ->
                val start = editable.getSpanStart(span)
                val end = editable.getSpanEnd(span)
                start >= 0 && end >= start && caret in start..end
            }
        val snapshot = documentSnapshot()
        // The caret can remain on an atomic video/image span after the user taps
        // its preview. In that case there is no text marker at the caret, but
        // inserting after the selected object is still a valid operation.
        val targetBlockId = textMarker?.original?.id ?: editable
            .getSpans(0, editable.length, DocumentObjectSpan::class.java)
            .mapNotNull { span ->
                val start = editable.getSpanStart(span)
                val end = editable.getSpanEnd(span)
                if (start < 0 || end < start) return@mapNotNull null
                val distance = when {
                    caret in start..end -> 0
                    caret == end + 1 || caret == start - 1 -> 1
                    else -> Int.MAX_VALUE
                }
                span.block.id.takeIf { distance <= 1 }?.let { it to distance }
            }
            .minByOrNull { it.second }
            ?.first
            ?: return false
        val index = snapshot.blocks.indexOfFirst { it.id == targetBlockId }
        if (index < 0) return false
        val updated = NoteDocumentOperations.insert(snapshot, index + 1, link)
        val rendered = renderEditable(updated)
        val insertedLinkSpan = rendered.getSpans(0, rendered.length, DocumentObjectSpan::class.java)
            .firstOrNull { it.block.id == link.id } ?: return false
        val cursorAfterLink = rendered.getSpanEnd(insertedLinkSpan).coerceIn(0, rendered.length)
        applyDocumentEdit(updated, cursorAfterLink, cursorAfterLink)
        if (link.resourceType.equals("youtube", true) && link.title == "YouTube") {
            NoteVideoThumbnailStore.requestTitle(link.url) { title ->
                if (!title.isNullOrBlank()) {
                    post { updateLinkTitle(link.id, title) }
                }
            }
        }
        return true
    }

    private fun updateLinkTitle(blockId: String, title: String) {
        if (title.isBlank()) return
        val snapshot = documentSnapshot()
        val existing = NoteDocumentOperations.find(snapshot, blockId) as? LinkDocumentBlock ?: return
        if (!existing.resourceType.equals("youtube", true) || existing.title == title) return
        val updatedBlock = existing.copy(title = title)
        val updatedDocument = NoteDocumentOperations.replace(snapshot, blockId, updatedBlock)
        text.getSpans(0, text.length, DocumentObjectSpan::class.java)
            .firstOrNull { it.block.id == blockId }
            ?.block = updatedBlock
        currentDocument = updatedDocument
        recordHistory(updatedDocument)
        onDocumentChanged?.invoke(updatedDocument)
        invalidate()
    }

    fun insertImageAfterCurrentBlock(image: ImageDocumentBlock): Boolean {
        val editable = text
        val caret = minOf(selectionStart, selectionEnd).coerceIn(0, editable.length)
        val marker = editable.getSpans(0, editable.length, DocumentTextBlockSpan::class.java)
            .firstOrNull { span -> caret in editable.getSpanStart(span)..editable.getSpanEnd(span) }
            ?: return false
        val snapshot = documentSnapshot()
        val index = snapshot.blocks.indexOfFirst { it.id == marker.original.id }
        if (index < 0) return false
        val updated = NoteDocumentOperations.insert(snapshot, index + 1, image)
        applyDocumentEdit(updated, caret, caret)
        return true
    }

    private fun replaceBlockInDocument(
        document: NoteDocument,
        blockId: String,
        replacement: DocumentBlock
    ): NoteDocument {
        var found = false
        fun replace(blocks: List<DocumentBlock>): List<DocumentBlock> = blocks.map { block ->
            when {
                block.id == blockId -> { found = true; replacement }
                block is GroupDocumentBlock -> block.copy(children = replace(block.children))
                else -> block
            }
        }
        val updated = document.copy(blocks = replace(document.blocks))
        check(found)
        return NoteDocumentOperations.requireValid(updated)
    }

    private fun applyDocumentEdit(document: NoteDocument, start: Int, end: Int) {
        pendingTypingStyles.clear()
        pendingTypingStyleOffset = -1
        val rendered = renderEditable(document)
        suppressWatcher = true
        try {
            setText(rendered, BufferType.EDITABLE)
            currentDocument = document
            setSelection(start.coerceIn(0, text.length), end.coerceIn(0, text.length))
        } finally {
            suppressWatcher = false
        }
        requestVideoPreviews(document)
        recordHistory(document)
        onDocumentChanged?.invoke(document)
    }

    private fun recordHistory(document: NoteDocument) {
        if (documentHistory.getOrNull(documentHistoryIndex) == document) return
        while (documentHistory.lastIndex > documentHistoryIndex) documentHistory.removeAt(documentHistory.lastIndex)
        documentHistory += document
        if (documentHistory.size > 100) documentHistory.removeAt(0)
        documentHistoryIndex = documentHistory.lastIndex
    }

    fun isInlineStyleActive(type: InlineTextStyleType): Boolean {
        val start = minOf(selectionStart, selectionEnd)
        val end = maxOf(selectionStart, selectionEnd)
        if (start != end) {
            return NoteDocumentTextCodec.isInlineStyleCovered(text, start, end, type)
        }
        if (pendingTypingStyleOffset == start && type in pendingTypingStyles) return true
        val probe = if (start < text.length) start else start - 1
        return probe >= 0 && NoteDocumentTextCodec.isInlineStyleCovered(text, probe, probe + 1, type)
    }

    fun toggleInlineStyle(type: InlineTextStyleType): Boolean {
        val start = minOf(selectionStart, selectionEnd)
        val end = maxOf(selectionStart, selectionEnd)
        if (start == end) {
            if (pendingTypingStyleOffset != start) {
                pendingTypingStyles.clear()
                pendingTypingStyleOffset = start
            }
            if (!pendingTypingStyles.add(type)) pendingTypingStyles.remove(type)
            if (pendingTypingStyles.isEmpty()) pendingTypingStyleOffset = -1
            return true
        }
        if (!NoteDocumentTextCodec.toggleInlineStyle(text, start, end, type)) return false
        val nowCovered = NoteDocumentTextCodec.isInlineStyleCovered(text, start, end, type)
        if (nowCovered) {
            pendingTypingStyles += type
            pendingTypingStyleOffset = end
        } else {
            pendingTypingStyles -= type
            if (pendingTypingStyles.isEmpty()) pendingTypingStyleOffset = -1
        }
        currentDocument = documentSnapshot()
        recordHistory(currentDocument)
        onDocumentChanged?.invoke(currentDocument)
        return true
    }
}
