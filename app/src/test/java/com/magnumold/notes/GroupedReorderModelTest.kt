package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GroupedReorderModelTest {

    private data class Item(val id: Long)

    @Test
    fun selectedItemsBecomeOneGroupAtGrabbedItemsOriginalPosition() {
        val items = listOf(Item(1), Item(2), Item(3), Item(4))

        val rows = GroupedReorderModel.createRows(
            orderedItems = items,
            movingKeys = setOf(2L, 4L),
            grabbedKey = 4L,
            keyOf = { it.id },
            rowKey = { it.id.toString() },
            groupKey = { _, grabbedId -> "group_$grabbedId" }
        )

        assertEquals(listOf("1", "3", "group_4"), rows?.map { it.key })
        assertEquals(listOf(2L, 4L), rows?.last()?.items?.map { it.id })
    }

    @Test
    fun singletonSelectionKeepsOrdinaryRowsAndStableKeys() {
        val items = listOf(Item(1), Item(2), Item(3))

        val rows = GroupedReorderModel.createRows(
            orderedItems = items,
            movingKeys = setOf(2L),
            grabbedKey = 2L,
            keyOf = { it.id },
            rowKey = { "item_${it.id}" },
            groupKey = { _, _ -> "group" }
        )

        assertEquals(listOf("item_1", "item_2", "item_3"), rows?.map { it.key })
        assertEquals(listOf(2L), rows?.get(1)?.items?.map { it.id })
    }

    @Test
    fun rejectsMissingGrabbedItemOrEmptySelection() {
        val items = listOf(Item(1), Item(2))

        assertNull(
            GroupedReorderModel.createRows(
                orderedItems = items,
                movingKeys = setOf(1L),
                grabbedKey = 9L,
                keyOf = { it.id },
                groupKey = { _, _ -> "group" }
            )
        )
        assertNull(
            GroupedReorderModel.createRows(
                orderedItems = items,
                movingKeys = emptySet(),
                grabbedKey = 1L,
                keyOf = { it.id },
                groupKey = { _, _ -> "group" }
            )
        )
    }
}
