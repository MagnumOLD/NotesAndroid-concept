package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

class NutritionOperationsTest {
    @Test
    fun nutritionDailyCardTitleOmitsCurrentYearAndIncludesDifferentYear() {
        val previousZone = java.util.TimeZone.getDefault()
        val previousLocale = java.util.Locale.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
            java.util.Locale.setDefault(java.util.Locale("ru", "RU"))
            val current = java.util.GregorianCalendar(2026, java.util.Calendar.DECEMBER, 4)
                .timeInMillis
            val sameYear = java.util.GregorianCalendar(2026, java.util.Calendar.JANUARY, 2)
                .timeInMillis
            val otherYear = java.util.GregorianCalendar(2025, java.util.Calendar.DECEMBER, 4)
                .timeInMillis

            assertEquals("Рацион 2 января", nutritionDailyCardTitle(sameYear, current))
            assertEquals("Рацион 4 декабря 2025", nutritionDailyCardTitle(otherYear, current))
        } finally {
            java.util.TimeZone.setDefault(previousZone)
            java.util.Locale.setDefault(previousLocale)
        }
    }

    @Test
    fun calorieSummaryDoesNotOverflowAtLargeValidValues() {
        assertEquals("9999999999", NutritionOperations.formatCalories(9_999_999_999.0))
        assertEquals("2147483648", NutritionOperations.formatCalories(Int.MAX_VALUE.toDouble() + 1.0))
        assertEquals("9223372036854775808", NutritionOperations.formatCalories(BigDecimal("9223372036854775808.9")))
    }

    @Test
    fun calorieSummaryKeepsWholeKcalDisplay() {
        assertEquals("125", NutritionOperations.formatCalories(125.9))
        assertEquals("125", NutritionOperations.formatCalories(BigDecimal("125.99")))
    }

    @Test
    fun calorieSummaryMarksNonFiniteValues() {
        assertEquals("—", NutritionOperations.formatCalories(Double.NaN))
        assertEquals("—", NutritionOperations.formatCalories(Double.POSITIVE_INFINITY))
    }

    @Test
    fun invalidAndNegativeAmountsAreNormalizedToZero() {
        assertEquals(0.0, NutritionOperations.normalizeAmount(Double.NaN), 0.0)
        assertEquals(0.0, NutritionOperations.normalizeAmount(Double.POSITIVE_INFINITY), 0.0)
        assertEquals(0.0, NutritionOperations.normalizeAmount(-12.5), 0.0)
    }

    @Test
    fun validFractionalAmountsArePreserved() {
        assertEquals(12.75, NutritionOperations.normalizeAmount(12.75), 0.0)
    }

    @Test
    fun dailyNutritionTotalsUseExactDecimalAddition() {
        assertEquals(
            BigDecimal("0.9"),
            NutritionOperations.sumAmounts(listOf(0.1, 0.2, 0.3, 0.3))
        )
        assertEquals("0.9", NutritionOperations.formatAmount(
            NutritionOperations.sumAmounts(listOf(0.1, 0.2, 0.3, 0.3)), Locale.US
        ))
        assertEquals("0,9", NutritionOperations.formatAmount(
            NutritionOperations.sumAmounts(listOf(0.1, 0.2, 0.3, 0.3)), Locale.GERMANY
        ))
    }

    @Test
    fun individualNutritionAmountsUseTheSameLocaleFormattingAsTheSummary() {
        assertEquals("12.5", NutritionOperations.formatAmount(12.5, Locale.US))
        assertEquals("12,5", NutritionOperations.formatAmount(12.5, Locale.GERMANY))
        assertEquals("12", NutritionOperations.formatAmount(12.0, Locale.US))
    }

    @Test
    fun dailyNutritionTotalsIgnoreInvalidAndNegativeImportedValues() {
        assertEquals(
            BigDecimal("2.5"),
            NutritionOperations.sumAmounts(listOf(2.5, -100.0, Double.NaN, Double.POSITIVE_INFINITY))
        )
    }

    @Test
    fun nutritionTotalsRetainPrecisionForLargeDecimalSums() {
        val total = NutritionOperations.sumAmounts(listOf(9_999_999_999.0, 9_999_999_999.0, 0.5))
        assertEquals(BigDecimal("19999999998.5"), total)
    }
}
