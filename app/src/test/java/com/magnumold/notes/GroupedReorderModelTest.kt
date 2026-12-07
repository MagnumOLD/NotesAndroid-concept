package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GroupedReorderModelTest {
    private data class Product(val id: String, val mealId: String)

    @Test
    fun selectedProductsBecomeOneRowAtGrabbedPositionInOriginalOrder() {
        val products = listOf(
            Product("a", "breakfast"),
            Product("b", "breakfast"),
            Product("c", "breakfast"),
            Product("d", "breakfast"),
            Product("e", "breakfast")
        )

        val rows = GroupedReorderModel.createRows(
            orderedItems = products,
            movingKeys = setOf("b", "d"),
            grabbedKey = "d",
            keyOf = { it.id },
            rowKey = { "nutrition_${it.id}" },
            groupKey = { items, grabbed ->
                "group_${grabbed}_${items.joinToString("_") { it.id }}"
            }
        )

        assertNotNull(rows)
        assertEquals(
            listOf("nutrition_a", "nutrition_c", "group_d_b_d", "nutrition_e"),
            rows!!.map { it.key }
        )
        assertEquals(listOf("b", "d"), rows[2].items.map { it.id })
        assertEquals(true, rows[2].isGroup)
    }

    @Test
    fun groupedRowMovesAsOneBlockAndKeepsProductOrder() {
        val products = listOf(
            Product("a", "breakfast"),
            Product("b", "breakfast"),
            Product("c", "breakfast"),
            Product("d", "breakfast")
        )
        val rows = GroupedReorderModel.createRows(
            orderedItems = products,
            movingKeys = setOf("a", "c"),
            grabbedKey = "c",
            keyOf = { it.id },
            rowKey = { "nutrition_${it.id}" },
            groupKey = { items, grabbed ->
                "group_${grabbed}_${items.joinToString("_") { it.id }}"
            }
        )!!
        val groupKey = rows.first { it.isGroup }.key
        val session = AdjacentReorderEngine.begin(rows.map { it.key }, groupKey)
        val moved = AdjacentReorderEngine.requestSwap(session, ReorderDirection.TowardEnd)

        assertNotNull(moved)
        assertEquals(
            listOf("nutrition_b", "nutrition_d", "group_c_a_c"),
            moved!!.keys
        )
        assertEquals(listOf("a", "c"), rows.first { it.key == groupKey }.items.map { it.id })
    }

    @Test
    fun singleSelectedProductDoesNotCreateGroupRow() {
        val products = listOf(Product("a", "lunch"), Product("b", "lunch"))
        val rows = GroupedReorderModel.createRows(
            orderedItems = products,
            movingKeys = setOf("b"),
            grabbedKey = "b",
            keyOf = { it.id },
            rowKey = { "nutrition_${it.id}" },
            groupKey = { items, grabbed -> "group_${grabbed}_${items.size}" }
        )

        assertEquals(listOf("nutrition_a", "nutrition_b"), rows?.map { it.key })
        assertEquals(false, rows?.any { it.isGroup })
    }
}
