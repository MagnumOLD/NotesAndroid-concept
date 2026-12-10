package com.magnumold.notes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.TextPaint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class NoteDocumentBlockPresentationTest {
    @Test
    fun everyLargeBlockHasItsOwnSemanticPresentation() {
        val link = DocumentBlockPresentation.describe(LinkDocumentBlock("link", "https://example.com", "Сайт"))
        val video = DocumentBlockPresentation.describe(LinkDocumentBlock("video", "https://youtu.be/abc", ""))
        val image = DocumentBlockPresentation.describe(ImageDocumentBlock("image", "asset-1", "Фото"))
        val divider = DocumentBlockPresentation.describe(DividerDocumentBlock("divider"))
        val group = DocumentBlockPresentation.describe(GroupDocumentBlock("group", "Планы", true, listOf(TextDocumentBlock("child", "x"))))

        assertEquals(DocumentBlockVisualKind.LINK, link.kind)
        assertEquals("Сайт", link.title)
        assertEquals(DocumentBlockVisualKind.VIDEO, video.kind)
        assertEquals("Видео", video.title)
        assertEquals(DocumentBlockVisualKind.IMAGE, image.kind)
        assertEquals("Фото", image.title)
        assertEquals(DocumentBlockVisualKind.DIVIDER, divider.kind)
        assertEquals(DocumentBlockVisualKind.GROUP, group.kind)
        assertEquals("Содержимое свёрнуто", group.subtitle)
        assertTrue(image.heightEm > link.heightEm)
    }

    @Test
    fun replacementSpansReserveBlockHeightAndRenderWithoutCrashingOnApi29() {
        val blocks = listOf<DocumentBlock>(
            LinkDocumentBlock("link", "https://example.com", "Сайт", "Описание"),
            ImageDocumentBlock("image", "asset-1", "Фото"),
            DividerDocumentBlock("divider"),
            GroupDocumentBlock("group", "Группа", true)
        )
        val editable = NoteDocumentTextCodec.toEditable(NoteDocument(blocks = blocks))
        val spans = editable.getSpans(0, editable.length, DocumentObjectSpan::class.java)
        assertEquals(4, spans.size)

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 16f; color = 0xff202020.toInt() }
        spans.forEach { span ->
            val metrics = Paint.FontMetricsInt()
            val width = span.getSize(paint, editable, editable.getSpanStart(span), editable.getSpanEnd(span), metrics)
            assertTrue(width > 0)
            assertTrue(metrics.ascent < 0)
            val bitmap = Bitmap.createBitmap(width, -metrics.ascent + metrics.descent + 4, Bitmap.Config.ARGB_8888)
            span.draw(Canvas(bitmap), editable, editable.getSpanStart(span), editable.getSpanEnd(span),
                0f, 0, -metrics.ascent, metrics.descent, paint)
            bitmap.recycle()
        }
    }
}
