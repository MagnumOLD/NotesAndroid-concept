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
        assertEquals("YouTube · Видео", video.subtitle)
        assertTrue(video.heightEm > video.widthEm * 9f / 16f + 2f)
        assertEquals(DocumentBlockVisualKind.IMAGE, image.kind)
        assertEquals("Фото", image.title)
        assertEquals(DocumentBlockVisualKind.DIVIDER, divider.kind)
        assertEquals(DocumentBlockVisualKind.GROUP, group.kind)
        assertEquals("Содержимое свёрнуто", group.subtitle)
        assertTrue(image.heightEm > link.heightEm)
    }


    @Test
    fun videoClickTargetCoversThumbnailButNotMetadataRow() {
        val video = LinkDocumentBlock(
            id = "video",
            url = "https://youtu.be/abc123",
            title = "Пример видео",
            resourceType = "youtube"
        )
        val editable = NoteDocumentTextCodec.toEditable(NoteDocument(blocks = listOf(video)))
        val span = editable.getSpans(0, editable.length, DocumentObjectSpan::class.java).single()
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 16f }
        val metrics = Paint.FontMetricsInt()
        span.getSize(paint, editable, 0, editable.length, metrics)
        val baseline = 220f
        val spanLeft = 0f
        val previewWidth = paint.textSize * 18f - paint.textSize * 0.24f
        val previewHeight = previewWidth * 9f / 16f
        val previewTop = baseline + metrics.ascent + paint.textSize * 0.12f

        assertTrue(
            span.containsVideoPreviewPoint(
                previewWidth / 2f, previewTop + previewHeight / 2f,
                spanLeft, baseline, paint.textSize,
                paint.fontMetricsInt.bottom - paint.fontMetricsInt.top.toFloat()
            )
        )
        assertTrue(
            !span.containsVideoPreviewPoint(
                previewWidth / 2f, previewTop + previewHeight + paint.textSize,
                spanLeft, baseline, paint.textSize,
                paint.fontMetricsInt.bottom - paint.fontMetricsInt.top.toFloat()
            )
        )
    }

    @Test
    fun linkFactoryNormalizesWebUrlsAndClassifiesVideoProviders() {
        val website = NoteLinkFactory.create("example.com/articles?id=1")
        val youtube = NoteLinkFactory.create("https://youtu.be/abc123")
        val youtubeShort = NoteLinkFactory.create("www.youtube.com/watch?v=abc123")
        val youtubeEmbed = NoteLinkFactory.create("https://www.youtube.com/embed/abc123")
        val youtubeShorts = NoteLinkFactory.create("https://youtube.com/shorts/abc123")
        val vimeo = NoteLinkFactory.create("https://vimeo.com/12345")

        assertEquals("https://example.com/articles?id=1", website?.url)
        assertEquals("example.com", website?.title)
        assertEquals("web", website?.resourceType)
        assertEquals("youtube", youtube?.resourceType)
        assertEquals("youtube", youtubeShort?.resourceType)
        assertEquals("youtube", youtubeEmbed?.resourceType)
        assertEquals("youtube", youtubeShorts?.resourceType)
        assertEquals("https://img.youtube.com/vi/abc123/hqdefault.jpg", youtube?.thumbnailUrl)
        assertEquals("https://img.youtube.com/vi/abc123/hqdefault.jpg", youtubeShort?.thumbnailUrl)
        assertEquals("video", vimeo?.resourceType)
        assertEquals(null, NoteLinkFactory.create("https://youtube.com/watch?v=not-valid!")?.thumbnailUrl)
        assertEquals(DocumentBlockVisualKind.VIDEO, DocumentBlockPresentation.describe(youtube!!).kind)
        assertEquals(DocumentBlockVisualKind.VIDEO, DocumentBlockPresentation.describe(vimeo!!).kind)
    }

    @Test
    fun linkFactoryRejectsNonWebAndMalformedUrls() {
        assertEquals(null, NoteLinkFactory.create(""))
        assertEquals(null, NoteLinkFactory.create("javascript:alert(1)"))
        assertEquals(null, NoteLinkFactory.create("file:///etc/passwd"))
        assertEquals(null, NoteLinkFactory.create("https://"))
    }

    @Test
    fun replacementSpansReserveBlockHeightAndRenderWithoutCrashingOnApi29() {
        val blocks = listOf<DocumentBlock>(
            LinkDocumentBlock("link", "https://example.com", "Сайт", "Описание"),
            ImageDocumentBlock("image", "asset-1", "Фото"),
            GroupDocumentBlock("group", "Группа", true)
        )
        val editable = NoteDocumentTextCodec.toEditable(NoteDocument(blocks = blocks))
        val spans = editable.getSpans(0, editable.length, DocumentObjectSpan::class.java)
        assertEquals(3, spans.size)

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

        val dividerEditable = NoteDocumentTextCodec.toEditable(
            NoteDocument(blocks = listOf(DividerDocumentBlock("divider")))
        )
        val divider = dividerEditable.getSpans(0, dividerEditable.length, DividerDocumentSpan::class.java).single()
        val dividerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 16f; color = 0xff202020.toInt() }
        val dividerMetrics = Paint.FontMetricsInt().apply { top = -18; ascent = -16; descent = 4; bottom = 6 }
        val originalHeight = dividerMetrics.descent - dividerMetrics.ascent
        divider.chooseHeight(dividerEditable, 0, 1, 0, 0, dividerMetrics)
        assertTrue(dividerMetrics.descent - dividerMetrics.ascent > originalHeight)
        assertEquals(1, divider.getSize(dividerPaint, dividerEditable, 0, 1, null))
    }
}
