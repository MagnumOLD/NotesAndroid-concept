package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class RecordCardComponentsTest {
    @Test
    fun primaryCardTextUsesModuleSpecificTitles() {
        fun record(type: RecordType, title: String = "") = Note(
            id = type.ordinal.toLong() + 1L,
            title = "",
            blocks = listOf(NoteBlock("")),
            updated = 1L,
            type = type,
            titleText = title
        )

        assertEquals("Таймер", recordCardPrimaryText(record(RecordType.TIMER)))
        assertEquals("Запись КБЖУ", recordCardPrimaryText(record(RecordType.NUTRITION)))
        assertEquals("Тренировка", recordCardPrimaryText(record(RecordType.WORKOUT)))
        assertEquals("Молоко", recordCardPrimaryText(record(RecordType.PURCHASE, "Молоко")))
        assertEquals("Позвонить", recordCardPrimaryText(record(RecordType.TASK, "Позвонить")))
    }

    @Test
    fun purchaseCardPreviewPreservesLargeTotalPrice() {
        val previousLocale = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.US)
            val purchase = Note(
                id = 2L,
                title = "",
                blocks = emptyList(),
                updated = 1L,
                type = RecordType.PURCHASE,
                purchaseQuantity = 1.0,
                purchaseUnitPrice = 1.0e12
            )

            val preview = purchaseCardPreview(purchase)

            assertEquals("1000000000000 ₽", preview?.price)
            assertEquals("1 ед.", preview?.quantity)
            assertEquals(null, preview?.unitPrice)
        } finally {
            java.util.Locale.setDefault(previousLocale)
        }
    }

    @Test
    fun purchaseCardPreviewShowsTotalAndSingleUnitWithPurchasedStatus() {
        val previousLocale = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.US)
            val purchase = Note(
                id = 25L,
                title = "",
                blocks = emptyList(),
                updated = 1L,
                type = RecordType.PURCHASE,
                status = RecordStatus.COMPLETED,
                purchaseQuantity = 1.0,
                purchaseUnitPrice = 150.0
            )
            val preview = purchaseCardPreview(purchase)
            assertEquals("150 ₽", preview?.price)
            assertEquals("1 ед.", preview?.quantity)
            assertEquals(null, preview?.unitPrice)
            assertEquals("Куплено", preview?.status)
            assertEquals("150 ₽ · 1 ед. · Куплено", recordCardSecondaryText(purchase))
        } finally {
            java.util.Locale.setDefault(previousLocale)
        }
    }

    @Test
    fun dateOnlyTaskPreviewDoesNotShiftInTimeZonesWestOfUtc() {
        val previousZone = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/Los_Angeles"))
            val date = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(2026, java.util.Calendar.JANUARY, 2, 0, 0, 0)
            }.timeInMillis
            val task = Note(
                id = 1L,
                title = "",
                blocks = emptyList(),
                updated = date,
                type = RecordType.TASK,
                dateMode = RecordDateMode.DEADLINE,
                dateAt = date
            )

            assertEquals(true, recordCardSecondaryText(task).orEmpty().endsWith("до 02.01"))
        } finally {
            java.util.TimeZone.setDefault(previousZone)
        }
    }

    @Test
    fun purchaseCardPreviewShowsTotalQuantityAndUnitPriceForMultipleUnits() {
        val previousLocale = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.US)
            val purchase = Note(
                id = 22L,
                title = "",
                blocks = emptyList(),
                updated = 1L,
                type = RecordType.PURCHASE,
                purchaseQuantity = 3.0,
                purchaseUnitPrice = 0.1
            )
            val preview = purchaseCardPreview(purchase)
            assertEquals("0.3 ₽", preview?.price)
            assertEquals("3 ед.", preview?.quantity)
            assertEquals("0.1 ₽/ед.", preview?.unitPrice)
            assertEquals("Ожидает", preview?.status)
            assertEquals("0.3 ₽ · 3 ед. · 0.1 ₽/ед. · Ожидает", recordCardSecondaryText(purchase))
        } finally {
            java.util.Locale.setDefault(previousLocale)
        }
    }

    @Test
    fun nutritionCardPreviewUsesWholeKcalLikeTheEditorAndDailySummary() {
        val previousLocale = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.US)
            val nutrition = Note(
                id = 23L,
                title = "",
                blocks = emptyList(),
                updated = 1L,
                type = RecordType.NUTRITION,
                nutritionCalories = 125.9,
                nutritionProtein = 12.5
            )
            assertEquals("125 ккал · Б 12.5 · Ж 0 · У 0", recordCardSecondaryText(nutrition))
        } finally {
            java.util.Locale.setDefault(previousLocale)
        }
    }

    @Test
    fun nutritionCardPrimaryTextListsEveryProductOnItsOwnLine() {
        val base = Note(
            id = 24L,
            title = "",
            blocks = emptyList(),
            updated = 1L,
            type = RecordType.NUTRITION
        )
        val buckwheat = NutritionCatalogOperations.createMealItem(
            NutritionProduct(1L, "Гречка", 260.0, 6.0, 6.0, 6.0), 100.0
        )
        val chicken = NutritionCatalogOperations.createMealItem(
            NutritionProduct(2L, "Курица", 165.0, 31.0, 3.6, 0.0), 150.0
        )

        assertEquals("Гречка", recordCardPrimaryText(base.copy(nutritionItems = listOf(buckwheat))))
        assertEquals("Гречка\nКурица", recordCardPrimaryText(base.copy(nutritionItems = listOf(buckwheat, chicken))))
    }

}
