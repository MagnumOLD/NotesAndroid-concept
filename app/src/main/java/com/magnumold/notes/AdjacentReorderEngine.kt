package com.magnumold.notes

/**
 * Pure ordering state machine for reorderable card lists.
 *
 * It deliberately knows nothing about Compose, pointer coordinates, or animation.
 * The UI supplies a stable ordered key list and acknowledges a committed swap
 * only after the corresponding layout transition has completed.
 */
internal enum class ReorderDirection {
    TowardStart,
    TowardEnd
}

internal enum class ReorderPhase {
    Tracking,
    Animating
}

internal data class ReorderSession(
    val keys: List<String>,
    val movingKey: String,
    val movingKeys: List<String> = listOf(movingKey),
    val phase: ReorderPhase = ReorderPhase.Tracking,
    val expectedIndex: Int? = null,
    val expectedNeighborKey: String? = null,
    val expectedNeighborIndex: Int? = null
) {
    val movingIndex: Int
        get() = keys.indexOf(movingKey)

    val firstMovingIndex: Int
        get() = movingKeys.map(keys::indexOf).filter { it >= 0 }.minOrNull() ?: -1

    val lastMovingIndex: Int
        get() = movingKeys.map(keys::indexOf).filter { it >= 0 }.maxOrNull() ?: -1
}

internal object AdjacentReorderEngine {

    fun begin(
        keys: List<String>,
        movingKey: String,
        selectedKeys: List<String> = listOf(movingKey)
    ): ReorderSession {
        require(keys.isNotEmpty()) { "A reorder session needs at least one item" }
        require(keys.size == keys.toSet().size) { "Reorder keys must be unique" }
        require(movingKey in keys) { "The moving item must exist in the ordered list" }
        val movingGroup = selectedKeys.distinct().filter { it in keys }
        require(movingGroup.isNotEmpty() && movingKey in movingGroup) {
            "The moving item must belong to the moving group"
        }
        return ReorderSession(
            keys = keys.toList(),
            movingKey = movingKey,
            movingKeys = keys.filter { it in movingGroup }
        )
    }

    /**
     * Moves the selected rows as one stable block across the nearest unselected
     * neighbour. The order inside the selected block is always preserved.
     */
    fun requestSwap(
        session: ReorderSession,
        direction: ReorderDirection
    ): ReorderSession? {
        if (session.phase != ReorderPhase.Tracking) return null

        val first = session.firstMovingIndex
        val last = session.lastMovingIndex
        if (first < 0 || last < first) return null

        val neighbourIndex = when (direction) {
            ReorderDirection.TowardStart -> first - 1
            ReorderDirection.TowardEnd -> last + 1
        }
        if (neighbourIndex !in session.keys.indices) return null
        val neighbourKey = session.keys[neighbourIndex]
        if (neighbourKey in session.movingKeys) return null

        val reordered = session.keys.filterNot { it in session.movingKeys }.toMutableList()
        val remainingNeighbourIndex = reordered.indexOf(neighbourKey)
        if (remainingNeighbourIndex < 0) return null
        val insertionIndex = when (direction) {
            ReorderDirection.TowardStart -> remainingNeighbourIndex
            ReorderDirection.TowardEnd -> remainingNeighbourIndex + 1
        }
        reordered.addAll(insertionIndex, session.movingKeys)

        return session.copy(
            keys = reordered,
            phase = ReorderPhase.Animating,
            expectedIndex = reordered.indexOf(session.movingKey),
            expectedNeighborKey = neighbourKey,
            expectedNeighborIndex = reordered.indexOf(neighbourKey)
        )
    }

    /**
     * Unlocks the next exchange only when the UI confirms the anchor row and
     * displaced neighbour reached their exact target indices.
     */
    fun completeSwap(
        session: ReorderSession,
        actualMovingIndex: Int,
        actualNeighborIndex: Int
    ): ReorderSession? {
        if (session.phase != ReorderPhase.Animating) return null
        val neighborKey = session.expectedNeighborKey ?: return null
        val expectedNeighborIndex = session.expectedNeighborIndex ?: return null
        if (session.expectedIndex != actualMovingIndex) return null
        if (session.movingIndex != actualMovingIndex) return null
        if (expectedNeighborIndex != actualNeighborIndex) return null
        if (session.keys.indexOf(neighborKey) != actualNeighborIndex) return null

        return session.copy(
            phase = ReorderPhase.Tracking,
            expectedIndex = null,
            expectedNeighborKey = null,
            expectedNeighborIndex = null
        )
    }
}
