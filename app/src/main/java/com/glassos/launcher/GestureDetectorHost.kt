package com.glassos.launcher

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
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
    val latestSwipeDownLeft by rememberUpdatedState(onSwipeDownLeft)
    val latestSwipeDownRight by rememberUpdatedState(onSwipeDownRight)
    val latestSwipeDownCenter by rememberUpdatedState(onSwipeDownCenter)
    val latestSwipeUp by rememberUpdatedState(onSwipeUp)
    val latestDoubleTap by rememberUpdatedState(onDoubleTapEmpty)
    val latestPinchIn by rememberUpdatedState(onPinchIn)
    val latestLongPress by rememberUpdatedState(onLongPressEmpty)
    val latestVertDelta by rememberUpdatedState(onVerticalDragDelta)
    val latestVertEnd by rememberUpdatedState(onVerticalDragEnd)
    val latestBlocked by rememberUpdatedState(isTouchBlockedByChild)

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (!latestBlocked()) latestDoubleTap()
                    },
                    onLongPress = { offset ->
                        val edgeMargin = 48.dp.toPx()
                        val inSafeCenter = offset.x > edgeMargin &&
                            offset.x < (size.width - edgeMargin) &&
                            offset.y > edgeMargin &&
                            offset.y < (size.height - edgeMargin)
                        if (inSafeCenter && !latestBlocked()) {
                            latestLongPress()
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
                        if (pressedCount >= 2 && !triggered && !latestBlocked()) {
                            val zoomChange = event.calculateZoom()
                            cumulativeZoom *= zoomChange
                            if (cumulativeZoom < 0.85f) {
                                triggered = true
                                latestPinchIn()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    if (latestBlocked()) return@awaitEachGesture

                    val startX = down.position.x
                    val slop = viewConfiguration.touchSlop
                    var accumDx = 0f
                    var accumDy = 0f
                    var verticalLocked = false

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.count { it.pressed }
                            if (pressed > 1) {
                                // Multi-touch pinch belongs to pinch detector
                                if (verticalLocked) {
                                    latestVertEnd()
                                }
                                return@awaitEachGesture
                            }
                            val ch = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (ch == null || !ch.pressed) {
                                break
                            }
                            if (!verticalLocked && (ch.isConsumed || latestBlocked())) {
                                // Yield immediately if HorizontalPager or a child already claimed this gesture
                                return@awaitEachGesture
                            }

                            val delta = ch.positionChange()
                            accumDx += delta.x
                            accumDy += delta.y

                            if (!verticalLocked) {
                                if (abs(accumDx) > slop && abs(accumDx) >= abs(accumDy) * 1.05f) {
                                    // Horizontal swipe: yield 100% cleanly to HorizontalPager
                                    return@awaitEachGesture
                                }
                                if (abs(accumDy) > slop && abs(accumDy) > abs(accumDx) * 1.35f) {
                                    verticalLocked = true
                                }
                            }

                            if (verticalLocked) {
                                ch.consume()
                                latestVertDelta(accumDy)
                            }
                        }
                    } finally {
                        if (verticalLocked) {
                            latestVertEnd()
                        }
                    }

                    if (verticalLocked && !latestBlocked()) {
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        if (accumDy > 80f && abs(accumDy) > abs(accumDx)) {
                            val relX = startX / w
                            when {
                                relX > 0.56f -> latestSwipeDownRight()
                                relX < 0.28f -> latestSwipeDownLeft()
                                else -> latestSwipeDownCenter()
                            }
                        } else if (accumDy < -115f && abs(accumDy) > abs(accumDx)) {
                            latestSwipeUp()
                        }
                    }
                }
            },
        content = content
    )
}

