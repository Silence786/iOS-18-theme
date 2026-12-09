package com.glassos.launcher

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun GestureDetectorHost(
    modifier: Modifier = Modifier,
    onSwipeDownLeft: () -> Unit,
    onSwipeDownRight: () -> Unit,
    onSwipeDownCenter: () -> Unit,
    onSwipeUp: () -> Unit,
    onDoubleTapEmpty: () -> Unit,
    onPinchIn: () -> Unit,
    onLongPressEmpty: () -> Unit,
    onVerticalDragDelta: (Float) -> Unit = {},
    onVerticalDragEnd: () -> Unit = {},
    isTouchBlockedByChild: () -> Boolean = { false },
    content: @Composable BoxScope.() -> Unit
) {
    var accumDy by remember { mutableFloatStateOf(0f) }
    var accumDx by remember { mutableFloatStateOf(0f) }
    var startX by remember { mutableFloatStateOf(0f) }
    var dragStartedOnChild by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (!isTouchBlockedByChild()) onDoubleTapEmpty()
                    },
                    onLongPress = { offset ->
                        val edgeMargin = 48.dp.toPx()
                        val inSafeCenter = offset.x > edgeMargin &&
                            offset.x < (size.width - edgeMargin) &&
                            offset.y > edgeMargin &&
                            offset.y < (size.height - edgeMargin)
                        if (inSafeCenter && !isTouchBlockedByChild()) {
                            onLongPressEmpty()
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    var cumulativeZoom = 1f
                    var triggered = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount == 0) break
                        if (pressedCount >= 2 && !triggered && !isTouchBlockedByChild()) {
                            val zoomChange = event.calculateZoom()
                            cumulativeZoom *= zoomChange
                            if (cumulativeZoom < 0.85f) {
                                triggered = true
                                onPinchIn()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        accumDy = 0f
                        accumDx = 0f
                        startX = offset.x
                        dragStartedOnChild = if (isTouchBlockedByChild()) 1f else 0f
                    },
                    onDrag = { change, dragAmount ->
                        if (isTouchBlockedByChild() || dragStartedOnChild > 0.5f) {
                            dragStartedOnChild = 1f
                            return@detectDragGestures
                        }
                        accumDx += dragAmount.x
                        accumDy += dragAmount.y
                        if (abs(accumDy) > 28f && abs(accumDy) > abs(accumDx) * 1.15f) {
                            onVerticalDragDelta(accumDy)
                        }
                        if (abs(accumDy) > 85f && abs(accumDy) > abs(accumDx) * 1.3f) {
                            change.consume()
                        }
                    },
                    onDragCancel = {
                        onVerticalDragEnd()
                    },
                    onDragEnd = {
                        onVerticalDragEnd()
                        if (dragStartedOnChild > 0.5f || isTouchBlockedByChild()) return@detectDragGestures
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        if (accumDy > 84f && abs(accumDy) > abs(accumDx)) {
                            val relX = startX / w
                            when {
                                relX > 0.56f -> onSwipeDownRight()
                                relX < 0.28f -> onSwipeDownLeft()
                                else -> onSwipeDownCenter()
                            }
                        } else if (accumDy < -120f && abs(accumDy) > abs(accumDx)) {
                            onSwipeUp()
                        }
                    }
                )
            },
        content = content
    )
}
