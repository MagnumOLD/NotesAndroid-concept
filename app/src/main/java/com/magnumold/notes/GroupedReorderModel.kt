package com.magnumold.notes

/**
 * Builds the temporary rows used by adjacent drag reordering.
 * Selected items remain in source order and form one row at the grabbed item's original position.
 */
internal data class GroupedDragRow<T>(
    val key: String,
    val items: List<T>
) {
    val isGroup: Boolean get() = items.size > 1
}

internal object GroupedReorderModel {
    fun <T, K> createRows(
        orderedItems: List<T>,
        movingKeys: Set<K>,
        grabbedKey: K,
        keyOf: (T) -> K,
        rowKey: (T) -> String = { keyOf(it).toString() },
        groupKey: (List<T>, K) -> String
    ): List<GroupedDragRow<T>>? {
        val grabbedIndex = orderedItems.indexOfFirst { keyOf(it) == grabbedKey }
        if (grabbedIndex < 0) return null

        val movingItems = orderedItems.filter { keyOf(it) in movingKeys }
        if (movingItems.isEmpty() || movingItems.none { keyOf(it) == grabbedKey }) return null
        if (movingItems.size == 1) {
            return orderedItems.map { GroupedDragRow(rowKey(it), listOf(it)) }
        }

        return buildList {
            orderedItems.forEachIndexed { index, item ->
                if (index == grabbedIndex) {
                    add(GroupedDragRow(groupKey(movingItems, grabbedKey), movingItems))
                }
                if (keyOf(item) !in movingKeys) {
                    add(GroupedDragRow(rowKey(item), listOf(item)))
                }
            }
        }
    }
}
