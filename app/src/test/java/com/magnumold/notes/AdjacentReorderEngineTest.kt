package com.magnumold.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdjacentReorderEngineTest {

    @Test
    fun swapsOnlyOneNeighbourPerRequest() {
        val started = AdjacentReorderEngine.begin(listOf("a", "b", "c", "d"), "b")

        val first = AdjacentReorderEngine.requestSwap(started, ReorderDirection.TowardEnd)

        assertEquals(listOf("a", "c", "b", "d"), first?.keys)
        assertEquals(ReorderPhase.Animating, first?.phase)
        assertNull(AdjacentReorderEngine.requestSwap(first!!, ReorderDirection.TowardEnd))
    }

    @Test
    fun waitsForTheExpectedIndexBeforeUnlocking() {
        val started = AdjacentReorderEngine.begin(listOf("a", "b", "c"), "b")
        val swapping = AdjacentReorderEngine.requestSwap(started, ReorderDirection.TowardEnd)!!

        assertNull(AdjacentReorderEngine.completeSwap(swapping, actualMovingIndex = 1, actualNeighborIndex = 2))

        val ready = AdjacentReorderEngine.completeSwap(swapping, actualMovingIndex = 2, actualNeighborIndex = 1)
        assertEquals(ReorderPhase.Tracking, ready?.phase)
        assertNull(ready?.expectedNeighborKey)
        assertNull(ready?.expectedNeighborIndex)
        assertNull(ready?.expectedIndex)
    }


    @Test
    fun doesNotCompleteUntilTheDisplacedNeighbourAlsoReachesItsTarget() {
        val started = AdjacentReorderEngine.begin(listOf("a", "b", "c"), "b")
        val swapping = AdjacentReorderEngine.requestSwap(started, ReorderDirection.TowardStart)!!

        assertNull(AdjacentReorderEngine.completeSwap(swapping, actualMovingIndex = 0, actualNeighborIndex = 2))

        val completed = AdjacentReorderEngine.completeSwap(
            swapping,
            actualMovingIndex = 0,
            actualNeighborIndex = 1
        )
        assertEquals(ReorderPhase.Tracking, completed?.phase)
        assertEquals(listOf("b", "a", "c"), completed?.keys)
    }

    @Test
    fun supportsDirectionReversalAfterCompletedSwap() {
        val started = AdjacentReorderEngine.begin(listOf("a", "b", "c", "d"), "b")
        val down = AdjacentReorderEngine.requestSwap(started, ReorderDirection.TowardEnd)!!
        val readyAfterDown = AdjacentReorderEngine.completeSwap(down, 2, 1)!!

        val up = AdjacentReorderEngine.requestSwap(readyAfterDown, ReorderDirection.TowardStart)!!

        assertEquals(listOf("a", "b", "c", "d"), up.keys)
        assertEquals(1, up.expectedIndex)
    }

    @Test
    fun doesNotMovePastEitherBoundary() {
        val atStart = AdjacentReorderEngine.begin(listOf("a", "b", "c"), "a")
        val atEnd = AdjacentReorderEngine.begin(listOf("a", "b", "c"), "c")

        assertNull(AdjacentReorderEngine.requestSwap(atStart, ReorderDirection.TowardStart))
        assertNull(AdjacentReorderEngine.requestSwap(atEnd, ReorderDirection.TowardEnd))
    }

    @Test
    fun supportsGroupAsOneStableKey() {
        val started = AdjacentReorderEngine.begin(listOf("a", "group-1-2-3", "d"), "group-1-2-3")
        val moved = AdjacentReorderEngine.requestSwap(started, ReorderDirection.TowardEnd)

        assertEquals(listOf("a", "d", "group-1-2-3"), moved?.keys)
    }
    @Test
    fun movesSeveralSelectedRowsAsOneBlockAndPreservesTheirOrder() {
        val started = AdjacentReorderEngine.begin(
            listOf("a", "b", "c", "d", "e"),
            movingKey = "b",
            selectedKeys = listOf("b", "d")
        )

        val moved = AdjacentReorderEngine.requestSwap(started, ReorderDirection.TowardEnd)

        assertEquals(listOf("a", "c", "e", "b", "d"), moved?.keys)
        assertEquals(3, moved?.expectedIndex)
        assertEquals("e", moved?.expectedNeighborKey)
        assertEquals(2, moved?.expectedNeighborIndex)
    }

    @Test
    fun movesSelectedRowsTowardStartWithoutChangingTheirInternalOrder() {
        val started = AdjacentReorderEngine.begin(
            listOf("a", "b", "c", "d", "e"),
            movingKey = "d",
            selectedKeys = listOf("b", "d")
        )

        val moved = AdjacentReorderEngine.requestSwap(started, ReorderDirection.TowardStart)

        assertEquals(listOf("b", "d", "a", "c", "e"), moved?.keys)
        assertEquals(1, moved?.expectedIndex)
        assertEquals("a", moved?.expectedNeighborKey)
        assertEquals(2, moved?.expectedNeighborIndex)
    }

    @Test
    fun doesNotMoveSelectedGroupBeyondListBoundaries() {
        val atStart = AdjacentReorderEngine.begin(
            listOf("a", "b", "c"),
            movingKey = "b",
            selectedKeys = listOf("a", "b")
        )
        val atEnd = AdjacentReorderEngine.begin(
            listOf("a", "b", "c"),
            movingKey = "b",
            selectedKeys = listOf("b", "c")
        )

        assertNull(AdjacentReorderEngine.requestSwap(atStart, ReorderDirection.TowardStart))
        assertNull(AdjacentReorderEngine.requestSwap(atEnd, ReorderDirection.TowardEnd))
    }

    @Test
    fun selectedRowsAreNormalizedToTheirOriginalListOrder() {
        val started = AdjacentReorderEngine.begin(
            listOf("a", "b", "c", "d"),
            movingKey = "d",
            selectedKeys = listOf("d", "b")
        )

        assertEquals(listOf("b", "d"), started.movingKeys)
    }

}
