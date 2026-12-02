package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class ModuleSummaryOperationsTest {
    private fun purchaseProduct(
        id: Long,
        title: String,
        status: RecordStatus = RecordStatus.WAITING,
        quantity: Double = 1.0,
        unitPrice: Double = 0.0,
        children: List<Note> = emptyList()
    ) = Note(
        id, "", emptyList(), 1L,
        type = RecordType.PURCHASE,
        titleText = title,
        status = status,
        purchaseQuantity = quantity,
        purchaseUnitPrice = unitPrice,
        children = children
    )

    @Test
    fun nutritionSummaryTotalsOnlyTodayEntries() {
        val today = 200L
        fun entry(id: Long, day: Long, kcal: Double, protein: Double) =
            Note(id, "", listOf(NoteBlock()), day * 86_400_000L,
                type = RecordType.NUTRITION, titleText = "Еда",
                nutritionCalories = kcal, nutritionProtein = protein,
                scheduledAt = day * 86_400_000L)
        val records = listOf(entry(1, today, 300.0, 20.0), entry(2, today, 150.0, 10.0), entry(3, today - 1, 900.0, 50.0))

        assertEquals(
            "Сегодня: 450 ккал · Б 30 г · Ж 0 г · У 0 г",
            ModuleSummaryOperations.summary("КБЖУ", records, today)
        )
    }

    @Test
    fun purchaseSummaryCountsFlatPurchaseRecordsRegardlessOfDate() {
        val today = 300L
        val purchases = listOf(
            purchaseProduct(1, "Хлеб", quantity = 2.0, unitPrice = 1.5).copy(
                scheduledAt = (today - 10L) * 86_400_000L
            ),
            purchaseProduct(2, "Молоко", status = RecordStatus.COMPLETED, unitPrice = 99.0).copy(
                scheduledAt = (today + 10L) * 86_400_000L
            ),
            purchaseProduct(3, "Картофель", quantity = 1.0, unitPrice = 2.0).copy(
                scheduledAt = (today - 30L) * 86_400_000L
            )
        )

        assertEquals(
            "В списке: 3 · Куплено: 1 · Остаток: 5",
            ModuleSummaryOperations.summary("Покупки", purchases, today)
        )
    }
    @Test
    fun purchaseSummaryKeepsEmptyMessageWhenThereAreNoLists() {
        assertEquals(null, ModuleSummaryOperations.summary("Покупки", emptyList(), 300L))
    }

    @Test
    fun purchaseSummaryMatchesFlatRecordsRestoredFromBackup() {
        val pendingPrices = listOf(
            12_000.0, 20_000.0, 3_500.0, 2_500.0, 1_850.0, 3_000.0, 4_000.0,
            5_000.0, 3_000.0, 2_500.0, 2_000.0, 1_500.0, 1_000.0, 1_000.0
        )
        val pending = pendingPrices.mapIndexed { index, price ->
            purchaseProduct(index + 1L, "Покупка ${index + 1}", unitPrice = price)
        }
        val completed = listOf(
            purchaseProduct(20L, "Обувница", status = RecordStatus.COMPLETED, unitPrice = 3_000.0),
            purchaseProduct(21L, "Блендер", status = RecordStatus.COMPLETED, unitPrice = 17_500.0)
        )

        assertEquals(
            "В списке: 16 · Куплено: 2 · Остаток: 62850",
            ModuleSummaryOperations.summary("Покупки", pending + completed, 900L)
        )
    }


    @Test
    fun purchaseSummaryCountsPurchaseRecordEvenWhenItsAmountsAreZero() {
        val purchase = purchaseProduct(1, "Пустая по стоимости", quantity = 0.0, unitPrice = 0.0)
        assertEquals(
            "В списке: 1 · Куплено: 0 · Остаток: 0",
            ModuleSummaryOperations.summary("Покупки", listOf(purchase), 300L)
        )
    }
    @Test
    fun emptyModuleSummaryIsUseful() {
        assertEquals(null, ModuleSummaryOperations.summary("КБЖУ", emptyList(), 1L))
    }

    @Test
    fun taskSummaryShowsCompletionAndMissedCounts() {
        val today = 400L
        val records = listOf(
            Note(1, "", listOf(NoteBlock()), 1L, type = RecordType.TASK,
                status = RecordStatus.COMPLETED, scheduledAt = today * 86_400_000L),
            Note(2, "", listOf(NoteBlock()), 1L, type = RecordType.TASK,
                status = RecordStatus.WAITING, scheduledAt = today * 86_400_000L),
            Note(3, "", listOf(NoteBlock()), 1L, type = RecordType.TASK,
                status = RecordStatus.MISSED, scheduledAt = today * 86_400_000L)
        )

        assertEquals("Задач: 3 · Выполнено: 1 · Просрочено: 1", ModuleSummaryOperations.summary("Задачи", records, today))
    }

    @Test
    fun taskSummaryUsesTheSuppliedInstantForDeadlineStatus() {
        val previousZone = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
            val day = 600L
            val dayStart = day * 86_400_000L
            val task = Note(
                1, "", listOf(NoteBlock()), dayStart,
                type = RecordType.TASK,
                status = RecordStatus.WAITING,
                dateMode = RecordDateMode.DEADLINE,
                dateAt = dayStart,
                scheduledAt = dayStart
            )

            val beforeDeadlineDayEnds = ModuleSummaryOperations.summary(
                "Задачи", listOf(task), day, dayStart + 23L * 60L * 60L * 1_000L
            )
            val afterDeadlineDayEnds = ModuleSummaryOperations.summary(
                "Задачи", listOf(task), day, dayStart + 86_400_000L
            )

            assertEquals("Задач: 1 · Выполнено: 0 · Просрочено: 0", beforeDeadlineDayEnds)
            assertEquals("Задач: 1 · Выполнено: 0 · Просрочено: 1", afterDeadlineDayEnds)
        } finally {
            java.util.TimeZone.setDefault(previousZone)
        }
    }

    @Test
    fun timerSummaryCountsOnlyTimersThatAreActuallyRunning() {
        val today = 500L
        val now = today * 86_400_000L + 12_000L
        val records = listOf(
            Note(1, "", listOf(NoteBlock()), 1L, type = RecordType.TIMER,
                status = RecordStatus.IN_PROGRESS, timerEndsAtMillis = now + 30_000L,
                scheduledAt = today * 86_400_000L),
            Note(2, "", listOf(NoteBlock()), 1L, type = RecordType.TIMER,
                status = RecordStatus.IN_PROGRESS, timerEndsAtMillis = now - 1_000L,
                scheduledAt = today * 86_400_000L),
            Note(3, "", listOf(NoteBlock()), 1L, type = RecordType.TIMER,
                status = RecordStatus.PAUSED, timerEndsAtMillis = now + 60_000L,
                scheduledAt = today * 86_400_000L)
        )

        assertEquals("Таймеров: 3 · Активно: 1",
            ModuleSummaryOperations.summary("Таймеры", records, today, now))
    }

    @Test
    fun purchaseSummaryFormatsTotalsBeyondLongRangeWithoutSaturation() {
        val record = purchaseProduct(
            1, "Крупная покупка", quantity = 1_000_000_000_000.0, unitPrice = 10_000_000.0
        )

        assertEquals(
            "В списке: 1 · Куплено: 0 · Остаток: 10000000000000000000",
            ModuleSummaryOperations.summary("Покупки", listOf(record), 700L)
        )
    }
    @Test
    fun nutritionSummaryIgnoresNegativeAndNonFiniteImportedValues() {
        val day = 800L
        val entry = Note(
            1, "", listOf(NoteBlock()), 1L,
            type = RecordType.NUTRITION,
            scheduledAt = day * 86_400_000L,
            nutritionCalories = 250.0,
            nutritionProtein = -10.0,
            nutritionFat = Double.NaN,
            nutritionCarbs = Double.POSITIVE_INFINITY
        )
        assertEquals(
            "Сегодня: 250 ккал · Б 0 г · Ж 0 г · У 0 г",
            ModuleSummaryOperations.summary("КБЖУ", listOf(entry), day)
        )
    }

    @Test
    fun nutritionSummaryDisplaysCaloriesAsWholeKcalAndMacrosAsFractions() {
        val day = 803L
        val records = listOf(
            Note(1, "", emptyList(), 1L, type = RecordType.NUTRITION,
                scheduledAt = day * 86_400_000L, nutritionCalories = 125.9,
                nutritionProtein = 12.5, nutritionFat = 4.25, nutritionCarbs = 0.75),
            Note(2, "", emptyList(), 1L, type = RecordType.NUTRITION,
                scheduledAt = day * 86_400_000L, nutritionCalories = 0.9,
                nutritionProtein = 0.25, nutritionFat = 0.25, nutritionCarbs = 0.25)
        )
        assertEquals(
            "Сегодня: 126 ккал · Б 12.8 г · Ж 4.5 г · У 1 г",
            ModuleSummaryOperations.summary("КБЖУ", records, day)
        )
    }

    @Test
    fun purchaseSummaryIgnoresNegativeAndNonFiniteImportedAmounts() {
        val entry = purchaseProduct(
            1, "Некорректная сумма", quantity = Double.NaN, unitPrice = -50.0
        )
        assertEquals(
            "В списке: 1 · Куплено: 0 · Остаток: 0",
            ModuleSummaryOperations.summary("Покупки", listOf(entry), 801L)
        )
    }
    @Test
    fun purchaseSummaryAvoidsBinaryFloatingPointArtifactsAcrossEntries() {
        val records = listOf(
            purchaseProduct(1, "Первый", quantity = 3.0, unitPrice = 0.1),
            purchaseProduct(2, "Второй", quantity = 3.0, unitPrice = 0.2)
        )
        assertEquals(
            "В списке: 2 · Куплено: 0 · Остаток: 0.9",
            ModuleSummaryOperations.summary("Покупки", records, 802L)
        )
    }
    @Test
    fun emptyTaskWorkoutAndTimerSummariesAreHidden() {
        assertEquals(null, ModuleSummaryOperations.summary("Задачи", emptyList(), 500L))
        assertEquals(null, ModuleSummaryOperations.summary("Тренировки", emptyList(), 500L))
        assertEquals(null, ModuleSummaryOperations.summary("Таймеры", emptyList(), 500L))
    }

}
