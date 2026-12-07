package com.glassos.overlay

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glassos.glass.GlassMotion
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.liquidGlass
import com.glassos.util.Haptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class VolumeHudUiState(
    val visible: Boolean = false,
    val volume: Int = 8,
    val maxVolume: Int = 15,
    val expanded: Boolean = true,
    val edgeBump: Int = 0, // +1 at 100% up press, -1 at 0% down press
    val lastUpdatedMs: Long = 0L
) {
    val fraction: Float
        get() = (volume.toFloat() / maxVolume.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
}

/**
 * Shared coordinator for the 100% iPhone-style Liquid Glass side Volume Bar HUD.
 * Works both inside in-app activities (LauncherActivity / MainActivity / LockScreenActivity)
 * and system-wide over video apps via AccessibilityService + OverlayService.
 */
object LiquidGlassVolumeHudState {

    private val _state = MutableStateFlow(VolumeHudUiState())
    val state: StateFlow<VolumeHudUiState> = _state.asStateFlow()

    @Volatile
    var isInAppHostActive: Boolean = false

    @Volatile
    var lastHardwareTriggerMs: Long = 0L

    /**
     * Pure state transition helper for unit testing and consistent edge-bump calculation.
     */
    internal fun computeStep(
        currentVol: Int,
        maxVol: Int,
        direction: Int,
        nowMs: Long
    ): VolumeHudUiState {
        val safeMax = maxVol.coerceAtLeast(1)
        val clamped = currentVol.coerceIn(0, safeMax)
        val edgeBump = when {
            direction > 0 && clamped >= safeMax -> 1
            direction < 0 && clamped <= 0 -> -1
            else -> 0
        }
        return VolumeHudUiState(
            visible = true,
            volume = clamped,
            maxVolume = safeMax,
            expanded = true,
            edgeBump = edgeBump,
            lastUpdatedMs = nowMs
        )
    }

    fun adjustVolumeFromHardwareKey(context: Context, direction: Int) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val stream = resolveTargetStream(am)
        val before = am.getStreamVolume(stream)
        val max = am.getStreamMaxVolume(stream).coerceAtLeast(1)

        // Flag = 0 suppresses stock Android system volume UI cleanly
        if (direction != 0) {
            am.adjustStreamVolume(stream, direction, 0)
        }
        val after = am.getStreamVolume(stream)
        val effectiveDir = when {
            direction > 0 -> 1
            direction < 0 -> -1
            else -> 0
        }
        val now = System.currentTimeMillis()
        lastHardwareTriggerMs = now
        val next = computeStep(after, max, effectiveDir, now)
        _state.value = if (effectiveDir > 0 && before == max && after == max) {
            next.copy(edgeBump = 1)
        } else if (effectiveDir < 0 && before == 0 && after == 0) {
            next.copy(edgeBump = -1)
        } else {
            next.copy(edgeBump = 0)
        }
    }

    fun setVolumeFromTouch(context: Context, fraction: Float) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val stream = resolveTargetStream(am)
        val max = am.getStreamMaxVolume(stream).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
        am.setStreamVolume(stream, target, 0)
        val now = System.currentTimeMillis()
        _state.value = VolumeHudUiState(
            visible = true,
            volume = target,
            maxVolume = max,
            expanded = true,
            edgeBump = 0,
            lastUpdatedMs = now
        )
    }

    fun setExpanded(expanded: Boolean) {
        _state.value = _state.value.copy(expanded = expanded, edgeBump = 0)
    }

    fun dismiss() {
        _state.value = _state.value.copy(visible = false, edgeBump = 0)
    }

    private fun resolveTargetStream(am: AudioManager): Int {
        return when (am.mode) {
            AudioManager.MODE_IN_CALL,
            AudioManager.MODE_IN_COMMUNICATION -> AudioManager.STREAM_VOICE_CALL
            else -> AudioManager.STREAM_MUSIC
        }
    }
}

/**
 * 100% iPhone-style iOS 18 Liquid Glass Side Volume Bar overlay.
 * Appears smoothly along the side bezel next to the physical volume keys, fills with liquid
 * frosted glass glow as you press or drag, morphs to a slim pill when idle, and auto-hides.
 */
@Composable
fun LiquidGlassVolumeBarOverlay(
    modifier: Modifier = Modifier,
    alignRightSide: Boolean = true,
    onFullyHidden: () -> Unit = {}
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val view = LocalView.current
    val hudState by LiquidGlassVolumeHudState.state.collectAsStateWithLifecycle()

    if (!snapshot.liquidVolumeHudEnabled) return

    var isScrubbing by remember { mutableStateOf(false) }
    var barHeightPx by remember { mutableFloatStateOf(420f) }
    var prevPctInt by remember { mutableIntStateOf(-1) }

    // Two-stage authentic iPhone volume pill timeline: wide -> slim iOS bar -> dismiss
    LaunchedEffect(hudState.visible, hudState.lastUpdatedMs, isScrubbing) {
        if (!hudState.visible) {
            delay(220L)
            onFullyHidden()
            return@LaunchedEffect
        }
        if (isScrubbing) return@LaunchedEffect

        // Clear any initial edge-bump after brief spring kick
        if (hudState.edgeBump != 0) {
            delay(180L)
            LiquidGlassVolumeHudState.setExpanded(true)
        }
        delay(820L)
        if (!isScrubbing) {
            LiquidGlassVolumeHudState.setExpanded(false)
        }
        delay(1450L)
        if (!isScrubbing) {
            LiquidGlassVolumeHudState.dismiss()
        }
    }

    val animatedFraction by animateFloatAsState(
        targetValue = hudState.fraction,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "ios_vol_fill"
    )
    val pillWidth by animateDpAsState(
        targetValue = when {
            isScrubbing -> 54.dp
            hudState.expanded -> 48.dp
            else -> 16.dp
        },
        animationSpec = if (snapshot.reduceMotion) tween(100)
        else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "ios_vol_width"
    )
    val pillHeight by animateDpAsState(
        targetValue = if (hudState.edgeBump != 0) 174.dp else 166.dp,
        animationSpec = GlassMotion.bouncy(snapshot.reduceMotion),
        label = "ios_vol_height"
    )
    val edgeShiftY by animateDpAsState(
        targetValue = when (hudState.edgeBump) {
            1 -> (-5).dp
            -1 -> 5.dp
            else -> 0.dp
        },
        animationSpec = GlassMotion.bouncy(snapshot.reduceMotion),
        label = "ios_vol_bump"
    )
    val detailAlpha by animateFloatAsState(
        targetValue = if (hudState.expanded || isScrubbing) 1f else 0f,
        animationSpec = tween(160),
        label = "ios_vol_details"
    )

    val pct = (animatedFraction * 100f).roundToInt().coerceIn(0, 100)
    val accent = snapshot.effectiveAccentColor()

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        contentAlignment = if (alignRightSide) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        AnimatedVisibility(
            visible = hudState.visible,
            enter = slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium),
                initialOffsetX = { fullWidth -> if (alignRightSide) fullWidth + 48 else -fullWidth - 48 }
            ) + fadeIn(tween(150)),
            exit = slideOutHorizontally(
                animationSpec = tween(200),
                targetOffsetX = { fullWidth -> if (alignRightSide) fullWidth + 48 else -fullWidth - 48 }
            ) + fadeOut(tween(180))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .offset(y = (-54).dp + edgeShiftY)
                    .testTag("iphone_liquid_volume_bar")
            ) {
                // Sleek iPhone Liquid Glass Vertical Capsule
                Box(
                    modifier = Modifier
                        .width(pillWidth)
                        .height(pillHeight)
                        .onSizeChanged { if (it.height > 0) barHeightPx = it.height.toFloat() }
                        .liquidGlass(
                            cornerRadius = 26.dp,
                            tintLevel = GlassTintLevel.CHROME,
                            accentTint = if (isScrubbing) accent.copy(alpha = 0.20f) else null,
                            useLiveBlur = true
                        )
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0x9A080A10))
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { offset ->
                                    isScrubbing = true
                                    val frac = (1f - (offset.y / barHeightPx.coerceAtLeast(1f))).coerceIn(0f, 1f)
                                    LiquidGlassVolumeHudState.setVolumeFromTouch(context, frac)
                                    Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                },
                                onDragEnd = { isScrubbing = false },
                                onDragCancel = { isScrubbing = false },
                                onVerticalDrag = { change, _ ->
                                    change.consume()
                                    val frac = (1f - (change.position.y / barHeightPx.coerceAtLeast(1f))).coerceIn(0f, 1f)
                                    LiquidGlassVolumeHudState.setVolumeFromTouch(context, frac)
                                    val newPct = (frac * 100f).roundToInt()
                                    if ((newPct == 0 || newPct == 100) && prevPctInt != newPct) {
                                        Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                                    }
                                    prevPctInt = newPct
                                }
                            )
                        }
                        .drawWithContent {
                            drawContent()
                            // Specular Liquid Glass inner highlight border
                            val r = 26.dp.toPx()
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.65f),
                                        Color.White.copy(alpha = 0.14f),
                                        Color.White.copy(alpha = 0.32f)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(size.width, size.height)
                                ),
                                cornerRadius = CornerRadius(r, r),
                                style = Stroke(width = 1.25.dp.toPx())
                            )
                        },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    // Liquid Glass Frosted White Fill Bar rising smoothly from bottom
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(pillHeight * animatedFraction.coerceIn(0f, 1f))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.96f),
                                        Color(0xFFE7EEF9).copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )

                    // Top subtle glass sheen
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(34.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.16f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    // Speaker glyph overlapping bottom of capsule (shifts contrast cleanly with fill height)
                    val iconTint = if (animatedFraction > 0.24f) Color(0xFF101218) else Color.White.copy(alpha = 0.92f)
                    val volIcon = when {
                        pct == 0 -> Icons.AutoMirrored.Rounded.VolumeOff
                        pct < 32 -> Icons.AutoMirrored.Rounded.VolumeMute
                        pct < 68 -> Icons.AutoMirrored.Rounded.VolumeDown
                        else -> Icons.AutoMirrored.Rounded.VolumeUp
                    }
                    Icon(
                        imageVector = volIcon,
                        contentDescription = "Media Volume $pct%",
                        tint = iconTint,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                            .size(21.dp)
                            .graphicsLayer { alpha = detailAlpha }
                    )
                }

                Spacer(Modifier.height(6.dp))

                // Compact Liquid Glass percentage badge below pill while expanded
                Box(
                    modifier = Modifier
                        .graphicsLayer { alpha = detailAlpha }
                        .liquidGlass(cornerRadius = 12.dp, tintLevel = GlassTintLevel.THIN, useLiveBlur = false)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "$pct%",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
