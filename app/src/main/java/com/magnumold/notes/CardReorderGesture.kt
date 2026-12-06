package com.magnumold.notes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs

/**
 * The single pointer/gesture implementation for every reorderable card list.
 *
 * Callers provide only domain lookup and state transitions. Handle hit testing,
 * touch-slop arbitration, pointer tracking, release and cancellation stay shared.
 * Attach this modifier to the list viewport and pass that list's LazyListState.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.cardReorderGesture(
    enabled: Boolean,
    isDragging: Boolean,
    listState: LazyListState,
    onDragStart: (key: String, pointerY: Float, grabOffsetPx: Float) -> Boolean,
    onDragMove: (pointerY: Float) -> Unit,
    onDragRelease: () -> Unit,
    onDragCancel: () -> Unit,
    handleTopOffset: Dp? = null,
    handleRightInset: Dp = CardDimensions.handleHitTargetRightInset
): Modifier = composed {
    val latestIsDragging = rememberUpdatedState(isDragging)
    val latestOnDragStart = rememberUpdatedState(onDragStart)
    val latestOnDragMove = rememberUpdatedState(onDragMove)
    val latestOnDragRelease = rememberUpdatedState(onDragRelease)
    val latestOnDragCancel = rememberUpdatedState(onDragCancel)

    pointerInput(enabled, listState) {
        if (!enabled) return@pointerInput

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (latestIsDragging.value) return@awaitEachGesture

            // One canonical 40dp hit target, aligned to the visible handle.
            val handleRight = size.width - handleRightInset.toPx()
            val handleLeft = handleRight - CardDimensions.handleTouchTargetSize.toPx()
            if (down.position.x < handleLeft || down.position.x > handleRight) return@awaitEachGesture

            val item = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                down.position.y >= it.offset && down.position.y < it.offset + it.size
            } ?: return@awaitEachGesture
            // Main cards center the target on their full height; Modules can pass an explicit title-aligned offset.
            val handleTop = item.offset + (handleTopOffset?.toPx()
                ?: ((item.size - CardDimensions.handleTouchTargetSize.toPx()) / 2f).coerceAtLeast(0f))
            val handleBottom = handleTop + CardDimensions.handleTouchTargetSize.toPx()
            if (down.position.y < handleTop || down.position.y > handleBottom) return@awaitEachGesture
            val key = item.key as? String ?: return@awaitEachGesture

            // Observe Initial pass so LazyColumn cannot steal a vertical drag
            // that begins on the handle. The down event remains unconsumed until slop.
            var totalX = 0f
            var totalY = 0f
            var dragStartY = Float.NaN
            while (dragStartY.isNaN()) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val delta = change.position - change.previousPosition
                totalX += delta.x
                totalY += delta.y
                val absX = abs(totalX)
                val absY = abs(totalY)
                val touchSlop = viewConfiguration.touchSlop
                if (absY > touchSlop && absY > absX) {
                    change.consume()
                    dragStartY = change.position.y
                } else if (absX > touchSlop && absX >= absY) {
                    return@awaitEachGesture
                }
            }
            if (dragStartY.isNaN() || latestIsDragging.value) return@awaitEachGesture
            if (!latestOnDragStart.value.invoke(key, dragStartY, dragStartY - item.offset)) {
                return@awaitEachGesture
            }

            var released = false
            try {
                var tracking = true
                while (tracking) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        released = true
                        tracking = false
                    } else {
                        latestOnDragMove.value.invoke(change.position.y)
                        change.consume()
                    }
                }
            } finally {
                // Cancellation is not finger-up: discard the temporary reorder session.
                if (!released) latestOnDragCancel.value.invoke()
            }
            if (released) latestOnDragRelease.value.invoke()
        }
    }
}
