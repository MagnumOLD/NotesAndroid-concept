package com.magnumold.notes

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

class LeadingVisualInsetTransformationTest {
    @Test
    fun addsOnlyAVisualLeadingLineAndKeepsOriginalTextUnchanged() {
        val original = AnnotatedString("Первая строка\nВторая строка")
        val transformed = LeadingVisualInsetTransformation(16.sp).filter(original)

        assertEquals("\nПервая строка\nВторая строка", transformed.text.text)
        assertEquals("Первая строка\nВторая строка", original.text)
        assertEquals(16.sp, transformed.text.paragraphStyles.single().item.lineHeight)
    }

    @Test
    fun mapsCursorAndSelectionAroundTheVisualLine() {
        val mapping = LeadingVisualInsetTransformation(16.sp)
            .filter(AnnotatedString("abc"))
            .offsetMapping

        assertEquals(1, mapping.originalToTransformed(0))
        assertEquals(2, mapping.originalToTransformed(1))
        assertEquals(4, mapping.originalToTransformed(3))

        assertEquals(0, mapping.transformedToOriginal(0))
        assertEquals(0, mapping.transformedToOriginal(1))
        assertEquals(1, mapping.transformedToOriginal(2))
        assertEquals(3, mapping.transformedToOriginal(4))
        assertEquals(3, mapping.transformedToOriginal(100))
    }

    @Test
    fun supportsAnEmptyNote() {
        val transformed = LeadingVisualInsetTransformation(16.sp).filter(AnnotatedString(""))

        assertEquals("\n", transformed.text.text)
        assertEquals(0, transformed.offsetMapping.transformedToOriginal(1))
        assertEquals(1, transformed.offsetMapping.originalToTransformed(0))
    }
}
