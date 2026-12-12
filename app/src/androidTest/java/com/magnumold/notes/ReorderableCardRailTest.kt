package com.magnumold.notes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class ReorderableCardHandleSlotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun iconSlotAppearsOnTheRightAndCentersHandleAcrossFullCardHeight() {
        val showRail = mutableStateOf(false)

        composeRule.setContent {
            MaterialTheme {
                Row(
                    modifier = Modifier
                        .width(320.dp)
                        .height(120.dp)
                        .testTag("card")
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("card-content")
                    )
                    ReorderableCardHandleSlot(
                        visible = showRail.value,
                        showHandle = showRail.value,
                        handleColor = Color.Black,
                        handleTestTag = "reorder-handle",
                        slotTestTag = "reorder-slot"
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card-content").assertWidthIsEqualTo(320.dp)

        composeRule.runOnIdle { showRail.value = true }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card-content").assertWidthIsEqualTo(276.dp)
        composeRule.onNodeWithTag("reorder-slot").assertWidthIsEqualTo(44.dp)

        val cardBounds = composeRule.onNodeWithTag("card").fetchSemanticsNode().boundsInRoot
        val handleBounds = composeRule.onNodeWithTag("reorder-handle").fetchSemanticsNode().boundsInRoot
        assertEquals(cardBounds.center.y, handleBounds.center.y, 1f)
    }
    @Test
    fun iconSlotCollapsesImmediatelyWhenSelectionEnds() {
        val showRail = mutableStateOf(true)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            MaterialTheme {
                Row(
                    modifier = Modifier
                        .width(320.dp)
                        .height(120.dp)
                        .testTag("card")
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("card-content")
                    )
                    ReorderableCardHandleSlot(
                        visible = showRail.value,
                        showHandle = showRail.value,
                        handleColor = Color.Black,
                        slotTestTag = "reorder-slot"
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("card-content").assertWidthIsEqualTo(276.dp)
        composeRule.onNodeWithTag("reorder-slot").assertWidthIsEqualTo(44.dp)

        composeRule.runOnUiThread { showRail.value = false }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("card-content").assertWidthIsEqualTo(320.dp)
        composeRule.onNodeWithTag("reorder-slot").assertWidthIsEqualTo(0.dp)

        composeRule.mainClock.advanceTimeBy(250)
        composeRule.onNodeWithTag("card-content").assertWidthIsEqualTo(320.dp)
        composeRule.onNodeWithTag("reorder-slot").assertWidthIsEqualTo(0.dp)
        composeRule.mainClock.autoAdvance = true
    }
    @Test
    fun pinSlotAndDragIconUseMatching24DpSlots() {
        composeRule.setContent {
            MaterialTheme {
                Row(
                    modifier = Modifier
                        .width(320.dp)
                        .height(120.dp)
                        .testTag("card")
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("card-content")
                    )
                    RecordCardPinSlot(
                        visible = true,
                        textColor = Color.Black,
                        testTag = "pin-slot"
                    )
                    ReorderableCardHandleSlot(
                        visible = true,
                        showHandle = true,
                        handleColor = Color.Black,
                        handleTestTag = "reorder-handle",
                        slotTestTag = "reorder-slot"
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card-content").assertWidthIsEqualTo(252.dp)
        composeRule.onNodeWithTag("pin-slot").assertWidthIsEqualTo(24.dp)
        composeRule.onNodeWithTag("reorder-slot").assertWidthIsEqualTo(44.dp)

        val cardBounds = composeRule.onNodeWithTag("card").fetchSemanticsNode().boundsInRoot
        val pinBounds = composeRule.onNodeWithTag("pin-slot").fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("reorder-slot").fetchSemanticsNode().boundsInRoot
        val handleBounds = composeRule.onNodeWithTag("reorder-handle").fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("reorder-handle").assertWidthIsEqualTo(24.dp)
        assertEquals(railBounds.left, pinBounds.right, 1f)
        assertEquals(cardBounds.right, railBounds.right, 1f)
        assertEquals(true, handleBounds.left >= railBounds.left && handleBounds.right <= railBounds.right)
        assertEquals(railBounds.center.y, handleBounds.center.y, 1f)
        assertEquals(cardBounds.center.y, pinBounds.center.y, 1f)
    }

    @Test
    fun cardDoesNotOpenDuringSelectionOrDragging() {
        var openCount = 0
        var selectionToggleCount = 0

        handleRecordCardClick(
            selectionMode = true,
            isDragging = false,
            onToggleSelection = { selectionToggleCount++ },
            onOpen = { openCount++ }
        )
        assertEquals(0, openCount)
        assertEquals(1, selectionToggleCount)

        handleRecordCardClick(
            selectionMode = true,
            isDragging = true,
            onToggleSelection = { selectionToggleCount++ },
            onOpen = { openCount++ }
        )
        assertEquals(0, openCount)
        assertEquals(1, selectionToggleCount)

        handleRecordCardClick(
            selectionMode = false,
            isDragging = false,
            onToggleSelection = { selectionToggleCount++ },
            onOpen = { openCount++ }
        )
        assertEquals(1, openCount)
        assertEquals(1, selectionToggleCount)
    }


}
