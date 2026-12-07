package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppModulesTest {
    @Test
    fun defaultConfigurationEnablesEveryFirstPartyModule() {
        val configuration = ModuleConfiguration().normalized()
        assertEquals(6, configuration.enabled.size)
        assertEquals(6, configuration.order.size)
        assertTrue(configuration.enabled.contains(AppModule.NOTES))
        assertTrue(configuration.enabled.contains(AppModule.PURCHASES))
    }

    @Test
    fun disablingModuleDoesNotRemoveItFromOrderOrOtherModules() {
        val current = ModuleConfiguration()
        val updated = current.copy(enabled = current.enabled - AppModule.WORKOUTS).normalized()
        assertTrue(AppModule.WORKOUTS !in updated.enabled)
        assertTrue(AppModule.WORKOUTS in updated.order)
        assertEquals(current.enabled.size - 1, updated.enabled.size)
    }

    @Test
    fun normalizationRestoresMissingModulesAndRemovesDuplicates() {
        val broken = ModuleConfiguration(
            enabled = setOf(AppModule.NOTES, AppModule.ALL),
            order = listOf(AppModule.TASKS, AppModule.TASKS, AppModule.ALL)
        ).normalized()
        assertEquals(6, broken.order.size)
        assertEquals(1, broken.order.count { it == AppModule.TASKS })
        assertTrue(AppModule.ALL !in broken.order)
        assertTrue(AppModule.ALL !in broken.enabled)
    }

    @Test
    fun reorderingVisibleModulesKeepsDisabledModulesInTheirOriginalSlots() {
        val configuration = ModuleConfiguration(
            enabled = setOf(AppModule.NOTES, AppModule.TIMERS, AppModule.WORKOUTS, AppModule.PURCHASES),
            order = listOf(
                AppModule.NOTES,
                AppModule.TASKS,
                AppModule.TIMERS,
                AppModule.NUTRITION,
                AppModule.WORKOUTS,
                AppModule.PURCHASES
            )
        )

        val updated = configuration.withEnabledOrder(
            listOf(AppModule.PURCHASES, AppModule.TIMERS, AppModule.NOTES, AppModule.WORKOUTS)
        )

        assertEquals(
            listOf(
                AppModule.PURCHASES,
                AppModule.TASKS,
                AppModule.TIMERS,
                AppModule.NUTRITION,
                AppModule.NOTES,
                AppModule.WORKOUTS
            ),
            updated.order
        )
        assertEquals(configuration.enabled, updated.enabled)
    }

    @Test
    fun visibleOrderIgnoresDisabledModulesAfterReordering() {
        val configuration = ModuleConfiguration(
            enabled = setOf(AppModule.NOTES, AppModule.PURCHASES),
            order = listOf(AppModule.PURCHASES, AppModule.TASKS, AppModule.NOTES, AppModule.TIMERS)
        )

        assertEquals(
            listOf(AppModule.PURCHASES, AppModule.NOTES),
            configuration.enabledInOrder()
        )
    }

    @Test
    fun eachFunctionalModuleMapsToItsOwnRecordType() {
        assertEquals(RecordType.NOTE, AppModule.NOTES.recordType)
        assertEquals(RecordType.TASK, AppModule.TASKS.recordType)
        assertEquals(RecordType.TIMER, AppModule.TIMERS.recordType)
        assertEquals(RecordType.NUTRITION, AppModule.NUTRITION.recordType)
        assertEquals(RecordType.WORKOUT, AppModule.WORKOUTS.recordType)
        assertEquals(RecordType.PURCHASE, AppModule.PURCHASES.recordType)
    }
    @Test
    fun enabledModulesFollowConfiguredOrderAndExcludeDisabledModules() {
        val configuration = ModuleConfiguration(
            enabled = setOf(AppModule.PURCHASES, AppModule.TASKS),
            order = listOf(AppModule.PURCHASES, AppModule.NOTES, AppModule.TASKS)
        )
        assertEquals(listOf(AppModule.PURCHASES, AppModule.TASKS), configuration.enabledInOrder())
    }

    @Test
    fun disablingEveryModuleLeavesNoQuickCreateTarget() {
        assertTrue(ModuleConfiguration(enabled = emptySet()).enabledInOrder().isEmpty())
    }
    @Test
    fun disabledModuleRecordsAreHiddenWithoutDeletingTheirSourceData() {
        val records = listOf(
            Note(1L, "", listOf(NoteBlock("note")), 1L, type = RecordType.NOTE),
            Note(2L, "", listOf(NoteBlock("task")), 2L, type = RecordType.TASK),
            Note(3L, "", listOf(NoteBlock("purchase")), 3L, type = RecordType.PURCHASE)
        )
        val enabled = setOf(AppModule.NOTES, AppModule.TASKS)

        val visible = ModuleVisibilityOperations.visibleRecords(records, enabled)

        assertEquals(listOf(1L, 2L), visible.map { it.id })
        assertEquals(3, records.size)
    }

    @Test
    fun reenablingModuleMakesItsExistingRecordsVisibleAgain() {
        val records = listOf(
            Note(4L, "", listOf(NoteBlock("timer")), 4L, type = RecordType.TIMER),
            Note(5L, "", listOf(NoteBlock("nutrition")), 5L, type = RecordType.NUTRITION)
        )

        assertTrue(ModuleVisibilityOperations.visibleRecords(records, setOf(AppModule.TIMERS)).none { it.id == 5L })
        assertEquals(
            listOf(4L, 5L),
            ModuleVisibilityOperations.visibleRecords(records, setOf(AppModule.TIMERS, AppModule.NUTRITION)).map { it.id }
        )
    }

    @Test
    fun sharedReorderModelCreatesOneTemporaryGroupAtTheGrabbedPosition() {
        val order = listOf(
            AppModule.NOTES, AppModule.TASKS, AppModule.TIMERS,
            AppModule.NUTRITION, AppModule.WORKOUTS, AppModule.PURCHASES
        )
        val rows = GroupedReorderModel.createRows(
            orderedItems = order,
            movingKeys = setOf(AppModule.TASKS, AppModule.NUTRITION),
            grabbedKey = AppModule.NUTRITION,
            keyOf = { it },
            rowKey = { it.name },
            groupKey = { moving, _ -> "module-group-" + moving.joinToString("-") { it.name } }
        )!!

        assertEquals(
            listOf("NOTES", "TIMERS", "module-group-TASKS-NUTRITION", "WORKOUTS", "PURCHASES"),
            rows.map { it.key }
        )
        assertEquals(listOf(AppModule.TASKS, AppModule.NUTRITION), rows[2].items)
        assertEquals(
            listOf(AppModule.NOTES, AppModule.TIMERS, AppModule.TASKS, AppModule.NUTRITION, AppModule.WORKOUTS, AppModule.PURCHASES),
            rows.flatMap { it.items }
        )
    }

    @Test
    fun sharedReorderModelPreservesSelectedItemsOriginalRelativeOrder() {
        val order = listOf(AppModule.NOTES, AppModule.TASKS, AppModule.TIMERS, AppModule.PURCHASES)
        val rows = GroupedReorderModel.createRows(
            orderedItems = order,
            movingKeys = setOf(AppModule.NOTES, AppModule.TIMERS),
            grabbedKey = AppModule.TIMERS,
            keyOf = { it },
            rowKey = { it.name },
            groupKey = { moving, _ -> "module-group-" + moving.joinToString("-") { it.name } }
        )!!

        assertEquals(
            listOf(AppModule.TASKS, AppModule.NOTES, AppModule.TIMERS, AppModule.PURCHASES),
            rows.flatMap { it.items }
        )
        assertEquals(1, rows.count { it.isGroup })
    }

    @Test
    fun sharedReorderModelKeepsSingleSelectionAsAnOrdinaryRow() {
        val order = listOf(AppModule.NOTES, AppModule.TASKS, AppModule.TIMERS)
        val rows = GroupedReorderModel.createRows(
            orderedItems = order,
            movingKeys = setOf(AppModule.TASKS),
            grabbedKey = AppModule.TASKS,
            keyOf = { it },
            rowKey = { it.name },
            groupKey = { moving, _ -> "module-group-" + moving.joinToString("-") { it.name } }
        )!!

        assertEquals(order, rows.flatMap { it.items })
        assertTrue(rows.none { it.isGroup })
    }
}
