package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleRecordListOperationsTest {
    private fun note(id: Long, type: RecordType = RecordType.NOTE) = Note(
        id = id,
        title = "",
        blocks = listOf(NoteBlock("record $id")),
        updated = id,
        type = type
    )

    private fun snapshot(
        notes: List<Note> = emptyList(),
        collections: List<NoteCollection> = emptyList()
    ) = PersistenceSnapshot(notes, collections, emptyList(), emptyList())

    @Test
    fun moduleAllListCombinesUnassignedAndEveryVisibleCollectionOnly() {
        val state = snapshot(
            notes = listOf(note(1, RecordType.TASK)),
            collections = listOf(
                NoteCollection(10, "Owned", listOf(note(2, RecordType.TASK)), ownerModule = AppModule.TASKS),
                NoteCollection(20, "Shared", listOf(note(3, RecordType.TASK)), ownerModule = AppModule.NOTES, sharedWith = setOf(AppModule.TASKS)),
                NoteCollection(30, "Other", listOf(note(4, RecordType.TASK)), ownerModule = AppModule.WORKOUTS)
            )
        )

        assertEquals(
            listOf(1L, 2L, 3L),
            ModuleRecordListOperations.recordsForList(state, AppModule.TASKS).map { it.id }
        )
    }

    @Test
    fun moduleSummaryIncludesTodayRecordsFromVisibleCollections() {
        val todayTimestamp = 1_800_000_000_000L
        val day = timelineDayKey(todayTimestamp, isDateOnly = false)
        val state = snapshot(
            notes = listOf(note(1, RecordType.TASK).copy(created = todayTimestamp)),
            collections = listOf(
                NoteCollection(
                    10,
                    "Tasks",
                    listOf(note(2, RecordType.TASK).copy(created = todayTimestamp, status = RecordStatus.COMPLETED)),
                    ownerModule = AppModule.TASKS
                ),
                NoteCollection(
                    20,
                    "Hidden",
                    listOf(note(3, RecordType.TASK).copy(created = todayTimestamp)),
                    ownerModule = AppModule.WORKOUTS
                )
            )
        )
        val visibleTasks = ModuleRecordListOperations.recordsForList(state, AppModule.TASKS)
            .filter { it.type == RecordType.TASK }

        assertEquals(
            "Задач: 2 · Выполнено: 1 · Просрочено: 0",
            ModuleSummaryOperations.summary("Задачи", visibleTasks, day, nowMillis = todayTimestamp)
        )
    }

    @Test
    fun moduleTransferCanMoveRecordsFromSeveralVisibleCollections() {
        val state = snapshot(
            notes = listOf(note(1), note(2)),
            collections = listOf(
                NoteCollection(10, "First", listOf(note(3), note(4)), ownerModule = AppModule.NOTES),
                NoteCollection(20, "Second", listOf(note(5)), ownerModule = AppModule.NOTES),
                NoteCollection(30, "Unrelated", listOf(note(6)), ownerModule = AppModule.TASKS)
            )
        )

        val moved = ModuleRecordListOperations.transfer(
            state, AppModule.NOTES, targetId = 20L, ids = setOf(2L, 3L, 5L)
        )

        assertEquals(listOf(1L), moved.notes.map { it.id })
        assertEquals(listOf(4L), moved.collections.first { it.id == 10L }.notes.map { it.id })
        assertEquals(listOf(2L, 3L, 5L), moved.collections.first { it.id == 20L }.notes.map { it.id })
        assertEquals(listOf(6L), moved.collections.first { it.id == 30L }.notes.map { it.id })
        assertTrue(moved.hasValidIdentifiers())
    }

    @Test
    fun moduleTransferDoesNotReorderRecordsAlreadyInDestination() {
        val state = snapshot(
            notes = listOf(note(1), note(2)),
            collections = listOf(
                NoteCollection(10, "First", listOf(note(3)), ownerModule = AppModule.NOTES)
            )
        )

        assertSame(
            state,
            ModuleRecordListOperations.transfer(state, AppModule.NOTES, targetId = null, ids = setOf(1L, 2L))
        )
        assertSame(
            state,
            ModuleRecordListOperations.transfer(state, AppModule.NOTES, targetId = 10L, ids = setOf(3L))
        )
    }

    @Test
    fun moduleTransferToMainListRemovesRecordsFromTheirOriginalGroups() {
        val state = snapshot(
            collections = listOf(
                NoteCollection(10, "First", listOf(note(1)), ownerModule = AppModule.NOTES),
                NoteCollection(20, "Second", listOf(note(2)), ownerModule = AppModule.NOTES)
            )
        )

        val moved = ModuleRecordListOperations.transfer(
            state, AppModule.NOTES, targetId = null, ids = setOf(1L, 2L)
        )

        assertEquals(listOf(1L, 2L), moved.notes.map { it.id })
        assertTrue(moved.collections.all { it.notes.isEmpty() })
    }

    @Test
    fun moduleReorderWorksWithinOneContainerButDoesNotReorderAcrossGroups() {
        val state = snapshot(
            notes = listOf(note(1), note(2)),
            collections = listOf(
                NoteCollection(10, "First", listOf(note(3), note(4)), ownerModule = AppModule.NOTES)
            )
        )

        val reordered = ModuleRecordListOperations.reorder(state, AppModule.NOTES, setOf(3L), 4L)
        assertEquals(listOf(4L, 3L), reordered.collections.single().notes.map { it.id })

        assertSame(
            state,
            ModuleRecordListOperations.reorder(state, AppModule.NOTES, setOf(2L), 3L)
        )
    }

    @Test
    fun moduleReorderCannotAffectCollectionsHiddenFromThatModule() {
        val state = snapshot(
            collections = listOf(
                NoteCollection(10, "Visible", listOf(note(1), note(2)), ownerModule = AppModule.NOTES),
                NoteCollection(20, "Hidden", listOf(note(3)), ownerModule = AppModule.TASKS)
            )
        )

        val unchanged = ModuleRecordListOperations.reorder(state, AppModule.NOTES, setOf(3L), 1L)
        assertSame(state, unchanged)
    }
}
