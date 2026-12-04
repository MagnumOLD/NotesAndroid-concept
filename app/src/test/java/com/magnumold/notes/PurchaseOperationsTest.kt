package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

class PurchaseOperationsTest {
    @Test
    fun allPurchasesListCombinesUnassignedAndEveryVisiblePurchaseCollection() {
        fun purchase(id: Long, title: String) = Note(
            id, "", emptyList(), 1L, type = RecordType.PURCHASE, titleText = title
        )
        val unassigned = purchase(1L, "Без группы")
        val firstGroup = purchase(2L, "Первая группа")
        val secondGroup = purchase(3L, "Вторая группа")
        val unrelatedModuleGroup = NoteCollection(
            30L, "Заметки", listOf(purchase(4L, "Не покупка")), ownerModule = AppModule.NOTES
        )
        val snapshot = PersistenceSnapshot(
            notes = listOf(unassigned),
            collections = listOf(
                NoteCollection(10L, "Продукты", listOf(firstGroup), ownerModule = AppModule.PURCHASES),
                NoteCollection(20L, "Техника", listOf(secondGroup), ownerModule = AppModule.PURCHASES),
                unrelatedModuleGroup
            ),
            archived = emptyList(),
            trash = emptyList()
        )

        assertEquals(
            listOf(1L, 2L, 3L),
            PurchaseOperations.recordsForList(snapshot, null).map { it.id }
        )
    }

    @Test
    fun unifiedPurchaseListUsesPersistedOrderAcrossRootAndCollections() {
        fun purchase(id: Long, order: Long) = Note(
            id, "", emptyList(), 1L, type = RecordType.PURCHASE, homeOrder = order
        )
        val snapshot = PersistenceSnapshot(
            notes = listOf(purchase(1L, 30L)),
            collections = listOf(
                NoteCollection(10L, "Продукты", listOf(purchase(2L, 20L)), ownerModule = AppModule.PURCHASES),
                NoteCollection(20L, "Техника", listOf(purchase(3L, 10L)), ownerModule = AppModule.PURCHASES)
            ),
            archived = emptyList(),
            trash = emptyList()
        )

        assertEquals(
            listOf(1L, 2L, 3L),
            PurchaseOperations.recordsForList(snapshot, null).map { it.id }
        )
    }

    @Test
    fun unifiedPurchaseReorderPersistsAnItemMovedAcrossSources() {
        fun purchase(id: Long, order: Long) = Note(
            id, "", emptyList(), 1L, type = RecordType.PURCHASE, homeOrder = order
        )
        val snapshot = PersistenceSnapshot(
            notes = listOf(purchase(1L, 30L)),
            collections = listOf(
                NoteCollection(10L, "Продукты", listOf(purchase(2L, 20L)), ownerModule = AppModule.PURCHASES),
                NoteCollection(20L, "Техника", listOf(purchase(3L, 10L)), ownerModule = AppModule.PURCHASES)
            ),
            archived = emptyList(),
            trash = emptyList()
        )

        val reordered = PurchaseOperations.reorder(snapshot, ids = setOf(3L), afterId = 1L)

        assertEquals(
            listOf(1L, 3L, 2L),
            PurchaseOperations.recordsForList(reordered, null).map { it.id }
        )
        assertEquals(listOf(1L), reordered.notes.map { it.id })
        assertEquals(listOf(3L), reordered.collections[1].notes.map { it.id })
    }

    @Test
    fun unifiedPurchaseReorderKeepsSelectedGroupTogetherAndInItsOriginalRelativeOrder() {
        fun purchase(id: Long, order: Long) = Note(
            id, "", emptyList(), 1L, type = RecordType.PURCHASE, homeOrder = order
        )
        val snapshot = PersistenceSnapshot(
            notes = listOf(purchase(1L, 30L)),
            collections = listOf(
                NoteCollection(10L, "Продукты", listOf(purchase(2L, 20L)), ownerModule = AppModule.PURCHASES),
                NoteCollection(20L, "Техника", listOf(purchase(3L, 10L)), ownerModule = AppModule.PURCHASES)
            ),
            archived = emptyList(),
            trash = emptyList()
        )

        val reordered = PurchaseOperations.reorder(snapshot, ids = setOf(2L, 3L), afterId = null)

        assertEquals(
            listOf(2L, 3L, 1L),
            PurchaseOperations.recordsForList(reordered, null).map { it.id }
        )
    }

    @Test
    fun selectedPurchaseCollectionShowsOnlyItsOwnPurchases() {
        fun purchase(id: Long) = Note(id, "", emptyList(), 1L, type = RecordType.PURCHASE)
        val snapshot = PersistenceSnapshot(
            notes = listOf(purchase(1L).copy(purchaseUnitPrice = 10.0)),
            collections = listOf(
                NoteCollection(10L, "Продукты", listOf(purchase(2L).copy(purchaseUnitPrice = 20.0)), ownerModule = AppModule.PURCHASES),
                NoteCollection(20L, "Техника", listOf(purchase(3L).copy(purchaseUnitPrice = 30.0)), ownerModule = AppModule.PURCHASES)
            ),
            archived = emptyList(),
            trash = emptyList()
        )

        val selected = PurchaseOperations.recordsForList(snapshot, 20L)
        assertEquals(listOf(3L), selected.map { it.id })
        assertEquals(
            "В списке: 1 · Куплено: 0 · Остаток: 30",
            ModuleSummaryOperations.summary("Покупки", selected, 300L)
        )
    }

    @Test
    fun largeIntegralPurchaseTotalsDoNotClampToLongMaxValue() {
        assertEquals(
            "1000000000000000000000000",
            PurchaseOperations.formatAmount(1.0e24, Locale.US)
        )
    }

    @Test
    fun fractionalPurchaseAmountsKeepOneDecimalPlace() {
        assertEquals("12.6", PurchaseOperations.formatAmount(12.56, Locale.US))
        assertEquals("12", PurchaseOperations.formatAmount(12.0, Locale.US))
    }

    @Test
    fun nonFinitePurchaseAmountsUsePlaceholder() {
        assertEquals("—", PurchaseOperations.formatAmount(Double.NaN, Locale.US))
        assertEquals("—", PurchaseOperations.formatAmount(Double.POSITIVE_INFINITY, Locale.US))
    }

    @Test
    fun invalidAndNegativePurchaseAmountsAreNormalizedToZero() {
        assertEquals(0.0, PurchaseOperations.normalizeAmount(Double.NaN), 0.0)
        assertEquals(0.0, PurchaseOperations.normalizeAmount(Double.NEGATIVE_INFINITY), 0.0)
        assertEquals(0.0, PurchaseOperations.normalizeAmount(-4.5), 0.0)
        assertEquals(2.75, PurchaseOperations.normalizeAmount(2.75), 0.0)
    }

    @Test
    fun purchaseTotalUsesExactDecimalMultiplicationAndTwoFractionDigits() {
        assertEquals("31.25", PurchaseOperations.formatTotalCost(2.5, 12.5, Locale.US))
        assertEquals("31,25", PurchaseOperations.formatTotalCost(2.5, 12.5, Locale.GERMANY))
    }

    @Test
    fun purchaseTotalDoesNotRenderInfinityWhenImportedValuesOverflowDoubleRange() {
        assertEquals("—", PurchaseOperations.formatTotalCost(Double.MAX_VALUE, 2.0, Locale.US))
    }

    @Test
    fun invalidPurchaseTotalInputsAreSafelyNormalized() {
        assertEquals("0.00", PurchaseOperations.formatTotalCost(Double.NaN, -4.0, Locale.US))
    }

    @Test
    fun purchaseTotalsAreSummedAsExactDecimalsRatherThanBinaryFloatingPoint() {
        val records = listOf(
            Note(1, "", emptyList(), 1L, type = RecordType.PURCHASE, purchaseQuantity = 3.0, purchaseUnitPrice = 0.1),
            Note(2, "", emptyList(), 1L, type = RecordType.PURCHASE, purchaseQuantity = 3.0, purchaseUnitPrice = 0.2)
        )
        assertEquals(0, PurchaseOperations.sumTotalCost(records).compareTo(BigDecimal("0.9")))
        assertEquals("0.9", PurchaseOperations.formatAmount(PurchaseOperations.sumTotalCost(records), Locale.US))
    }

    @Test
    fun exactPurchaseSummaryFormattingSupportsHugeAggregates() {
        val total = BigDecimal("123456789012345678901234567890.45")
        assertEquals(
            "123456789012345678901234567890.5",
            PurchaseOperations.formatAmount(total, Locale.US)
        )
    }
    @Test
    fun allPurchasesListCanUpdatePurchaseStoredInsideACollection() {
        fun purchase(id: Long) = Note(id, "", emptyList(), 1L, type = RecordType.PURCHASE)
        val unassigned = purchase(1L)
        val inFirstCollection = purchase(2L)
        val inSecondCollection = purchase(3L)
        val snapshot = PersistenceSnapshot(
            notes = listOf(unassigned),
            collections = listOf(
                NoteCollection(10L, "Продукты", listOf(inFirstCollection), ownerModule = AppModule.PURCHASES),
                NoteCollection(20L, "Техника", listOf(inSecondCollection), ownerModule = AppModule.PURCHASES)
            ),
            archived = emptyList(),
            trash = emptyList()
        )

        val updated = PurchaseOperations.updateRecord(
            snapshot,
            collectionId = null,
            note = inFirstCollection.copy(status = RecordStatus.COMPLETED)
        )

        assertEquals(RecordStatus.WAITING, updated.notes.single().status)
        assertEquals(RecordStatus.COMPLETED, updated.collections[0].notes.single().status)
        assertEquals(RecordStatus.WAITING, updated.collections[1].notes.single().status)
    }

    @Test
    fun allPurchasesListCanUpdateUnassignedPurchase() {
        val purchase = Note(1L, "", emptyList(), 1L, type = RecordType.PURCHASE)
        val snapshot = PersistenceSnapshot(
            notes = listOf(purchase),
            collections = listOf(
                NoteCollection(
                    10L, "Продукты",
                    listOf(Note(2L, "", emptyList(), 1L, type = RecordType.PURCHASE)),
                    ownerModule = AppModule.PURCHASES
                )
            ),
            archived = emptyList(),
            trash = emptyList()
        )

        val updated = PurchaseOperations.updateRecord(
            snapshot,
            collectionId = null,
            note = purchase.copy(status = RecordStatus.COMPLETED)
        )

        assertEquals(RecordStatus.COMPLETED, updated.notes.single().status)
        assertEquals(RecordStatus.WAITING, updated.collections.single().notes.single().status)
    }

    @Test
    fun selectedPurchaseCollectionUpdatesOnlyItsOwnRecords() {
        val first = Note(1L, "", emptyList(), 1L, type = RecordType.PURCHASE)
        val second = Note(2L, "", emptyList(), 1L, type = RecordType.PURCHASE)
        val snapshot = PersistenceSnapshot(
            notes = emptyList(),
            collections = listOf(
                NoteCollection(10L, "Продукты", listOf(first), ownerModule = AppModule.PURCHASES),
                NoteCollection(20L, "Техника", listOf(second), ownerModule = AppModule.PURCHASES)
            ),
            archived = emptyList(),
            trash = emptyList()
        )

        val updated = PurchaseOperations.updateRecord(
            snapshot,
            collectionId = 10L,
            note = first.copy(status = RecordStatus.COMPLETED)
        )
        val missingFromSelectedCollection = PurchaseOperations.updateRecord(
            snapshot,
            collectionId = 10L,
            note = second.copy(status = RecordStatus.COMPLETED)
        )

        assertEquals(RecordStatus.COMPLETED, updated.collections[0].notes.single().status)
        assertEquals(RecordStatus.WAITING, updated.collections[1].notes.single().status)
        assertSame(snapshot, missingFromSelectedCollection)
    }

}
