package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class ModuleVisibilityOperationsTest {
    private fun record(id: Long, type: RecordType) = Note(
        id = id,
        title = "",
        blocks = emptyList(),
        updated = id,
        type = type
    )

    @Test
    fun selectedSharedCollectionPreservesEveryRecordTypeAndOrder() {
        val records = listOf(
            record(1L, RecordType.NOTE),
            record(2L, RecordType.NUTRITION),
            record(3L, RecordType.TASK),
            record(4L, RecordType.PURCHASE)
        )

        val displayed = ModuleVisibilityOperations.displayedRecords(
            records = records,
            enabledModules = setOf(AppModule.NUTRITION),
            activeModule = AppModule.NUTRITION,
            collectionSelected = true
        )

        assertEquals(records, displayed)
    }

    @Test
    fun selectedCollectionInPurchasesAlsoPreservesNonPurchaseRecords() {
        val records = listOf(
            record(1L, RecordType.NOTE),
            record(2L, RecordType.PURCHASE),
            record(3L, RecordType.TIMER)
        )

        val displayed = ModuleVisibilityOperations.displayedRecords(
            records = records,
            enabledModules = setOf(AppModule.PURCHASES),
            activeModule = AppModule.PURCHASES,
            collectionSelected = true
        )

        assertEquals(records, displayed)
    }

    @Test
    fun ordinaryModuleListStillFiltersByEnabledModulesAndRecordType() {
        val records = listOf(
            record(1L, RecordType.NOTE),
            record(2L, RecordType.NUTRITION),
            record(3L, RecordType.PURCHASE)
        )

        val displayed = ModuleVisibilityOperations.displayedRecords(
            records = records,
            enabledModules = setOf(AppModule.NOTES, AppModule.NUTRITION, AppModule.PURCHASES),
            activeModule = AppModule.NUTRITION,
            collectionSelected = false
        )

        assertEquals(listOf(2L), displayed.map { it.id })
    }

    @Test
    fun disabledRecordTypesRemainHiddenOutsideCollections() {
        val records = listOf(
            record(1L, RecordType.NOTE),
            record(2L, RecordType.NUTRITION)
        )

        val displayed = ModuleVisibilityOperations.displayedRecords(
            records = records,
            enabledModules = setOf(AppModule.NOTES),
            activeModule = AppModule.NOTES,
            collectionSelected = false
        )

        assertEquals(listOf(1L), displayed.map { it.id })
    }
}
