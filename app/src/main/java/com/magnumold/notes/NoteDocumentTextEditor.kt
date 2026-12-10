package com.magnumold.notes

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Editable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.TextPaint
import android.text.TextWatcher
import android.text.style.CharacterStyle
import android.text.style.ReplacementSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.view.inputmethod.EditorInfo
import android.widget.EditText

internal class DocumentTextBlockSpan(val original: DocumentBlock) : CharacterStyle() {
    override fun updateDrawState(textPaint: TextPaint) = Unit
}

/** One native Editable stream; non-text blocks occupy one atomic U+FFFC character. */
internal object NoteDocumentTextCodec {
    private const val OBJECT_REPLACEMENT = '\uFFFC'
    private const val BLOCK_SEPARATOR = "\n\n"

    fun toEditable(document: NoteDocument): SpannableStringBuilder {
        NoteDocumentOperations.requireValid(document)
        return SpannableStringBuilder().apply {
            var previousTextSpan: DocumentTextBlockSpan? = null
            var previousTextEnd = 0
            document.blocks.forEachIndexed { index, block ->
                if (index > 0) {
                    append(BLOCK_SEPARATOR)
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
                    is ChecklistDocumentBlock -> append(block.text)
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
                        else -> Unit
                    }
                } else {
                    setSpan(DocumentObjectSpan(block), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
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
                    is ChecklistDocumentBlock -> original.copy(text = value)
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
        val ordered = located.sortedWith(compareBy<LocatedBlock> { it.start }.thenBy { it.end })
            .map { it.block }
        return when {
            ordered.isNotEmpty() -> NoteDocumentOperations.requireValid(NoteDocument(blocks = ordered))
            editable.isEmpty() -> fallback.takeIf { it.blocks.isNotEmpty() }
                ?: NoteDocument(blocks = listOf(TextDocumentBlock()))
            else -> NoteDocument(blocks = listOf(TextDocumentBlock(text = editable.toString())))
        }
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
        return result.sortedWith(compareBy<InlineTextStyle> { it.start }.thenBy { it.end }.thenBy { it.type })
    }
}

/** Isolated production input surface; the legacy NoteEditorScreen is not changed in this stage. */
internal class NoteDocumentEditText(context: Context) : EditText(context) {
    private var currentDocument = NoteDocument(blocks = listOf(TextDocumentBlock()))
    private var suppressWatcher = false
    private val documentHistory = mutableListOf(currentDocument)
    private var documentHistoryIndex = 0
    var onDocumentChanged: ((NoteDocument) -> Unit)? = null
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

    private fun renderDocument(document: NoteDocument) {
        val oldStart = selectionStart.coerceIn(0, text.length)
        val oldEnd = selectionEnd.coerceIn(0, text.length)
        suppressWatcher = true
        try {
            setText(NoteDocumentTextCodec.toEditable(document), BufferType.EDITABLE)
            currentDocument = document
            setSelection(
                oldStart.coerceIn(0, text.length).coerceAtMost(oldEnd.coerceIn(0, text.length)),
                oldStart.coerceIn(0, text.length).coerceAtLeast(oldEnd.coerceIn(0, text.length))
            )
        } finally {
            suppressWatcher = false
        }
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        selectionListener?.invoke(selStart, selEnd)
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
        setText(NoteDocumentTextCodec.toEditable(currentDocument), BufferType.EDITABLE)
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(editable: Editable?) {
                if (suppressWatcher || editable == null) return
                val updated = NoteDocumentTextCodec.fromEditable(editable, currentDocument)
                if (updated != currentDocument) {
                    currentDocument = updated
                    if (documentHistory.getOrNull(documentHistoryIndex) != updated) {
                        while (documentHistory.lastIndex > documentHistoryIndex) {
                            documentHistory.removeAt(documentHistory.lastIndex)
                        }
                        documentHistory += updated
                        if (documentHistory.size > 100) documentHistory.removeAt(0)
                        documentHistoryIndex = documentHistory.lastIndex
                    }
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
        val editable = NoteDocumentTextCodec.toEditable(document)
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
    }

    fun documentSnapshot(): NoteDocument = NoteDocumentTextCodec.fromEditable(text, currentDocument)

    fun toggleInlineStyle(type: InlineTextStyleType): Boolean {
        val start = minOf(selectionStart, selectionEnd)
        val end = maxOf(selectionStart, selectionEnd)
        if (!NoteDocumentTextCodec.toggleInlineStyle(text, start, end, type)) return false
        currentDocument = documentSnapshot()
        if (documentHistory.getOrNull(documentHistoryIndex) != currentDocument) {
            while (documentHistory.lastIndex > documentHistoryIndex) documentHistory.removeAt(documentHistory.lastIndex)
            documentHistory += currentDocument
            if (documentHistory.size > 100) documentHistory.removeAt(0)
            documentHistoryIndex = documentHistory.lastIndex
        }
        onDocumentChanged?.invoke(currentDocument)
        return true
    }
}
