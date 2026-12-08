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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.RingVolume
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.liquidGlass
import com.glassos.util.Haptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

enum class VolumeStreamChannel(
    val streamType: Int,
    val shortLabel: String,
    val contentLabel: String
) {
    MEDIA(AudioManager.STREAM_MUSIC, "Media", "Media Volume"),
    RING(AudioManager.STREAM_RING, "Ring", "Ringtone Volume"),
    ALARM(AudioManager.STREAM_ALARM, "Alarm", "Alarm Volume"),
    NOTIFICATION(AudioManager.STREAM_NOTIFICATION, "Notif", "Notification Volume")
}

data class StreamLevelState(
    val volume: Int = 8,
    val maxVolume: Int = 15
) {
    val fraction: Float
        get() = (volume.toFloat() / maxVolume.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    val percent: Int
        get() = (fraction * 100f).roundToInt().coerceIn(0, 100)
}

data class VolumeHudUiState(
    val visible: Boolean = false,
    val activeChannel: VolumeStreamChannel = VolumeStreamChannel.MEDIA,
    val channels: Map<VolumeStreamChannel, StreamLevelState> =
        VolumeStreamChannel.entries.associateWith { StreamLevelState() },
    val expanded: Boolean = true,
    val edgeBump: Int = 0, // +1 at 100% up press, -1 at 0% down press
    val lastUpdatedMs: Long = 0L
) {
    val volume: Int
        get() = channels[activeChannel]?.volume ?: 0

    val maxVolume: Int
        get() = channels[activeChannel]?.maxVolume ?: 15

    val fraction: Float
        get() = channels[activeChannel]?.fraction ?: 0f

    fun levelOf(channel: VolumeStreamChannel): StreamLevelState =
        channels[channel] ?: StreamLevelState()
}

/**
 * Shared coordinator for the 100% iPhone-style Liquid Glass Volume HUD.
 * Displays simultaneous interactive Liquid Glass bars for Media, Ringtone, Alarm,
 * and Notification streams—both inside launcher activities and system-wide overlay.
 */
object LiquidGlassVolumeHudState {

    private val _state = MutableStateFlow(VolumeHudUiState())
    val state: StateFlow<VolumeHudUiState> = _state.asStateFlow()

    @Volatile
    var isInAppHostActive: Boolean = false

    @Volatile
    var lastHardwareTriggerMs: Long = 0L

    /**
     * Pure state transition helper for unit testing and consistent multi-channel edge-bump calculation.
     */
    internal fun computeStep(
        currentVol: Int,
        maxVol: Int,
        direction: Int,
        nowMs: Long,
        channel: VolumeStreamChannel = VolumeStreamChannel.MEDIA,
        previous: VolumeHudUiState = _state.value
    ): VolumeHudUiState {
        val safeMax = maxVol.coerceAtLeast(1)
        val clamped = currentVol.coerceIn(0, safeMax)
        val edgeBump = when {
            direction > 0 && clamped >= safeMax -> 1
            direction < 0 && clamped <= 0 -> -1
            else -> 0
        }
        val nextChannels = previous.channels.toMutableMap().apply {
            put(channel, StreamLevelState(volume = clamped, maxVolume = safeMax))
        }
        return VolumeHudUiState(
            visible = true,
            activeChannel = channel,
            channels = nextChannels,
            expanded = true,
            edgeBump = edgeBump,
            lastUpdatedMs = nowMs
        )
    }

    private fun readAllStreams(am: AudioManager): Map<VolumeStreamChannel, StreamLevelState> {
        return VolumeStreamChannel.entries.associateWith { ch ->
            val max = runCatching { am.getStreamMaxVolume(ch.streamType) }.getOrDefault(15).coerceAtLeast(1)
            val vol = runCatching { am.getStreamVolume(ch.streamType) }.getOrDefault(8).coerceIn(0, max)
            StreamLevelState(volume = vol, maxVolume = max)
        }
    }

    fun adjustVolumeFromHardwareKey(context: Context, direction: Int) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val activeChannel = resolveTargetChannel(am)
        val hardwareStream = if (
            am.mode == AudioManager.MODE_IN_CALL || am.mode == AudioManager.MODE_IN_COMMUNICATION
        ) {
            AudioManager.STREAM_VOICE_CALL
        } else {
            activeChannel.streamType
        }

        val before = am.getStreamVolume(hardwareStream)
        val max = am.getStreamMaxVolume(hardwareStream).coerceAtLeast(1)

        // Flag = 0 suppresses stock Android system volume UI cleanly
        if (direction != 0) {
            am.adjustStreamVolume(hardwareStream, direction, 0)
        }
        val after = am.getStreamVolume(hardwareStream)
        val effectiveDir = when {
            direction > 0 -> 1
            direction < 0 -> -1
            else -> 0
        }
        val now = System.currentTimeMillis()
        lastHardwareTriggerMs = now

        val allStreams = readAllStreams(am).toMutableMap()
        allStreams[activeChannel] = StreamLevelState(volume = after.coerceIn(0, max), maxVolume = max)

        val bump = when {
            effectiveDir > 0 && before >= max && after >= max -> 1
            effectiveDir < 0 && before <= 0 && after <= 0 -> -1
            else -> 0
        }
        _state.value = VolumeHudUiState(
            visible = true,
            activeChannel = activeChannel,
            channels = allStreams,
            expanded = true,
            edgeBump = bump,
            lastUpdatedMs = now
        )
    }

    fun setChannelVolumeFromTouch(context: Context, channel: VolumeStreamChannel, fraction: Float) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val max = am.getStreamMaxVolume(channel.streamType).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
        runCatching { am.setStreamVolume(channel.streamType, target, 0) }
        val now = System.currentTimeMillis()
        val refreshed = readAllStreams(am).toMutableMap()
        refreshed[channel] = StreamLevelState(volume = target, maxVolume = max)
        _state.value = VolumeHudUiState(
            visible = true,
            activeChannel = channel,
            channels = refreshed,
            expanded = true,
            edgeBump = 0,
            lastUpdatedMs = now
        )
    }

    fun setVolumeFromTouch(context: Context, fraction: Float) {
        setChannelVolumeFromTouch(context, _state.value.activeChannel, fraction)
    }

    fun setExpanded(expanded: Boolean) {
        _state.value = _state.value.copy(expanded = expanded, edgeBump = 0)
    }

    fun dismiss() {
        _state.value = _state.value.copy(visible = false, edgeBump = 0)
    }

    private fun resolveTargetChannel(am: AudioManager): VolumeStreamChannel {
        return when (am.mode) {
            AudioManager.MODE_RINGTONE -> VolumeStreamChannel.RING
            else -> VolumeStreamChannel.MEDIA
        }
    }
}

/**
 * 100% iPhone-style iOS 18 Liquid Glass Multi-Channel Volume HUD overlay.
 * Appears smoothly along the side bezel when hardware volume keys are pressed,
 * presenting simultaneous frosted Liquid Glass vertical sliders for
 * Media, Ringtone, Alarm, and Notification channels.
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

    var activeScrubChannel by remember { mutableStateOf<VolumeStreamChannel?>(null) }

    // Authentic iOS multi-stage Liquid Glass timeline: open 4-channel HUD -> hold while scrubbing -> slim edge -> dismiss
    LaunchedEffect(hudState.visible, hudState.lastUpdatedMs, activeScrubChannel) {
        if (!hudState.visible) {
            delay(210L)
            onFullyHidden()
            return@LaunchedEffect
        }
        if (activeScrubChannel != null) return@LaunchedEffect

        if (hudState.edgeBump != 0) {
            delay(170L)
            LiquidGlassVolumeHudState.setExpanded(true)
        }
        delay(2200L)
        if (activeScrubChannel == null) {
            LiquidGlassVolumeHudState.setExpanded(false)
        }
        delay(950L)
        if (activeScrubChannel == null) {
            LiquidGlassVolumeHudState.dismiss()
        }
    }

    val accent = snapshot.effectiveAccentColor()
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
        targetValue = if (hudState.expanded || activeScrubChannel != null) 1f else 0f,
        animationSpec = tween(150),
        label = "ios_vol_details"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        contentAlignment = if (alignRightSide) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        AnimatedVisibility(
            visible = hudState.visible,
            enter = slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                initialOffsetX = { fullWidth -> if (alignRightSide) fullWidth + 48 else -fullWidth - 48 }
            ) + fadeIn(tween(150)),
            exit = slideOutHorizontally(
                animationSpec = tween(190),
                targetOffsetX = { fullWidth -> if (alignRightSide) fullWidth + 48 else -fullWidth - 48 }
            ) + fadeOut(tween(170))
        ) {
            if (!hudState.expanded && activeScrubChannel == null) {
                // Collapsed slim bezel capsule showing active stream briefly before fade-out
                val activeLevel = hudState.levelOf(hudState.activeChannel)
                val slimFraction by animateFloatAsState(
                    targetValue = activeLevel.fraction,
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
                    label = "slim_vol_fill"
                )
                Box(
                    modifier = Modifier
                        .offset(y = (-42).dp + edgeShiftY)
                        .width(16.dp)
                        .height(152.dp)
                        .liquidGlass(cornerRadius = 16.dp, tintLevel = GlassTintLevel.CHROME, useLiveBlur = false)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xC8090B11))
                        .clickable { LiquidGlassVolumeHudState.setExpanded(true) }
                        .testTag("iphone_liquid_volume_bar"),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp * slimFraction.coerceIn(0f, 1f))
                            .background(Color.White.copy(alpha = 0.94f))
                    )
                }
            } else {
                // Full Solid Liquid Glass 4-Channel Volume Capsule Dock (Media, Ring, Alarm, Notif)
                Row(
                    modifier = Modifier
                        .offset(y = (-36).dp + edgeShiftY)
                        .liquidGlass(
                            cornerRadius = GlassRadii.xlarge,
                            tintLevel = GlassTintLevel.CHROME,
                            useLiveBlur = false
                        )
                        .clip(RoundedCornerShape(GlassRadii.xlarge))
                        .background(Color(0xD90A0B10))
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(GlassRadii.xlarge)
                        )
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("iphone_liquid_volume_bar"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VolumeStreamChannel.entries.forEach { channel ->
                        val level = hudState.levelOf(channel)
                        val isActive = hudState.activeChannel == channel || activeScrubChannel == channel
                        LiquidGlassChannelBar(
                            channel = channel,
                            level = level,
                            isActive = isActive,
                            accent = accent,
                            detailAlpha = detailAlpha,
                            onScrubStateChanged = { scrubbing ->
                                activeScrubChannel = if (scrubbing) channel else {
                                    if (activeScrubChannel == channel) null else activeScrubChannel
                                }
                            },
                            onChangeFraction = { frac, isStart, prevPct ->
                                LiquidGlassVolumeHudState.setChannelVolumeFromTouch(context, channel, frac)
                                val newPct = (frac * 100f).roundToInt()
                                if (isStart) {
                                    Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                } else if ((newPct == 0 || newPct == 100) && prevPct != newPct) {
                                    Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                                }
                                newPct
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassChannelBar(
    channel: VolumeStreamChannel,
    level: StreamLevelState,
    isActive: Boolean,
    accent: Color,
    detailAlpha: Float,
    onScrubStateChanged: (Boolean) -> Unit,
    onChangeFraction: (fraction: Float, isStart: Boolean, prevPct: Int) -> Int
) {
    var barHeightPx by remember { mutableFloatStateOf(380f) }
    var prevPctInt by remember { mutableIntStateOf(-1) }
    val barHeight = 148.dp
    val barWidth = if (isActive) 44.dp else 40.dp

    val animatedFraction by animateFloatAsState(
        targetValue = level.fraction,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium),
        label = "vol_fill_${channel.name}"
    )
    val animatedWidth by animateDpAsState(
        targetValue = barWidth,
        animationSpec = GlassMotion.snappy(false),
        label = "vol_w_${channel.name}"
    )
    val pct = (animatedFraction * 100f).roundToInt().coerceIn(0, 100)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.testTag("volume_channel_${channel.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .width(animatedWidth)
                .height(barHeight)
                .onSizeChanged { if (it.height > 0) barHeightPx = it.height.toFloat() }
                .clip(RoundedCornerShape(22.dp))
                .background(
                    if (isActive) Color(0xFF1A1D28) else Color(0xFF14161F)
                )
                .pointerInput(channel) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            onScrubStateChanged(true)
                            val frac = (1f - (offset.y / barHeightPx.coerceAtLeast(1f))).coerceIn(0f, 1f)
                            prevPctInt = onChangeFraction(frac, true, prevPctInt)
                        },
                        onDragEnd = { onScrubStateChanged(false) },
                        onDragCancel = { onScrubStateChanged(false) },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val frac = (1f - (change.position.y / barHeightPx.coerceAtLeast(1f))).coerceIn(0f, 1f)
                            prevPctInt = onChangeFraction(frac, false, prevPctInt)
                        }
                    )
                }
                .drawWithContent {
                    drawContent()
                    val r = 22.dp.toPx()
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = if (isActive) {
                                listOf(
                                    Color.White.copy(alpha = 0.78f),
                                    accent.copy(alpha = 0.52f),
                                    Color.White.copy(alpha = 0.42f)
                                )
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.34f),
                                    Color.White.copy(alpha = 0.12f),
                                    Color.White.copy(alpha = 0.24f)
                                )
                            },
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        ),
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = if (isActive) 1.5.dp.toPx() else 1.dp.toPx())
                    )
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            // Frosted solid Liquid Glass white fill bar rising from bottom
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight * animatedFraction.coerceIn(0f, 1f))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.97f),
                                Color(0xFFE6EDF9).copy(alpha = 0.90f)
                            )
                        )
                    )
            )

            // Top specular highlight
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Channel glyph icon overlapping bottom of bar
            val iconTint = if (animatedFraction > 0.24f) Color(0xFF0E1016) else Color.White.copy(alpha = 0.92f)
            val iconVec: ImageVector = when (channel) {
                VolumeStreamChannel.MEDIA -> when {
                    pct == 0 -> Icons.AutoMirrored.Rounded.VolumeOff
                    pct < 32 -> Icons.AutoMirrored.Rounded.VolumeMute
                    pct < 68 -> Icons.AutoMirrored.Rounded.VolumeDown
                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                }
                VolumeStreamChannel.RING -> Icons.Rounded.RingVolume
                VolumeStreamChannel.ALARM -> Icons.Rounded.Alarm
                VolumeStreamChannel.NOTIFICATION ->
                    if (pct == 0) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications
            }
            Icon(
                imageVector = iconVec,
                contentDescription = "${channel.contentLabel} $pct%",
                tint = iconTint,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 11.dp)
                    .size(18.dp)
                    .graphicsLayer { alpha = detailAlpha }
            )
        }

        Spacer(Modifier.height(5.dp))

        Text(
            text = channel.shortLabel,
            color = if (isActive) Color.White else Color.White.copy(alpha = 0.72f),
            fontSize = 10.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
        Text(
            text = "$pct%",
            color = if (isActive) accent.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.62f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
