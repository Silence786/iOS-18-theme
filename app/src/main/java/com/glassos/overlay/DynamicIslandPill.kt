package com.glassos.overlay

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glassos.glass.GlassMotion
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.util.Haptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class FocusTimerSnapshot(
    val totalSeconds: Int = 300,
    val remainingSeconds: Int = 300,
    val running: Boolean = false
) {
    val progressFraction: Float
        get() = if (totalSeconds <= 0) 0f else (remainingSeconds / totalSeconds.toFloat()).coerceIn(0f, 1f)

    val formattedTime: String
        get() {
            val mins = (remainingSeconds / 60).coerceAtLeast(0)
            val secs = (remainingSeconds % 60).coerceAtLeast(0)
            return String.format(Locale.US, "%02d:%02d", mins, secs)
        }
}

object DynamicIslandLiveState {
    private val _timer = MutableStateFlow(FocusTimerSnapshot())
    val timer: StateFlow<FocusTimerSnapshot> = _timer.asStateFlow()

    fun selectPresetSeconds(seconds: Int) {
        val safe = seconds.coerceIn(30, 3600)
        _timer.value = FocusTimerSnapshot(
            totalSeconds = safe,
            remainingSeconds = safe,
            running = true
        )
    }

    fun toggleRunning() {
        _timer.update { cur ->
            val resetIfZero = if (cur.remainingSeconds <= 0) cur.totalSeconds else cur.remainingSeconds
            cur.copy(remainingSeconds = resetIfZero, running = !cur.running)
        }
    }

    fun reset() {
        _timer.update { cur -> cur.copy(remainingSeconds = cur.totalSeconds, running = false) }
    }

    fun tickOneSecond() {
        _timer.update { cur ->
            if (!cur.running) return@update cur
            val next = (cur.remainingSeconds - 1).coerceAtLeast(0)
            cur.copy(remainingSeconds = next, running = next > 0)
        }
    }
}

@Composable
fun DynamicIslandPill(
    modifier: Modifier = Modifier,
    isLockedMode: Boolean = false,
    onOpenControlCenter: () -> Unit = {},
    onOpenLockScreen: () -> Unit = {},
    onOpenStandBy: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val view = LocalView.current

    if (!snapshot.dynamicIslandEnabled) return

    val notifications by GlassNotificationListenerService.notifications.collectAsStateWithLifecycle()
    val timerState by DynamicIslandLiveState.timer.collectAsStateWithLifecycle()
    val latestNotif = notifications.firstOrNull()
    val batteryInfo = remember { readBatteryStatus(context) }
    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    val musicPlaying = remember(notifications, timerState.running) {
        runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)
    }

    LaunchedEffect(timerState.running) {
        while (timerState.running) {
            delay(1000L)
            DynamicIslandLiveState.tickOneSecond()
        }
    }

    var expanded by remember { mutableStateOf(false) }

    val scaleFactor = snapshot.dynamicIslandScale.coerceIn(0.75f, 1.35f)
    val pillWidth by animateDpAsState(
        targetValue = if (expanded) 348.dp else (188f * scaleFactor).dp,
        animationSpec = if (snapshot.reduceMotion) tween(GlassMotion.REDUCE_MOTION_MS)
        else spring(dampingRatio = 0.68f, stiffness = 380f),
        label = "island_width"
    )
    val pillHeight by animateDpAsState(
        targetValue = if (expanded) 186.dp else (30f * scaleFactor).dp,
        animationSpec = if (snapshot.reduceMotion) tween(GlassMotion.REDUCE_MOTION_MS)
        else spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "island_height"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (expanded) 32.dp else 18.dp,
        animationSpec = GlassMotion.snappy(snapshot.reduceMotion),
        label = "island_corner"
    )

    val animateWave = !snapshot.reduceMotion && (expanded || timerState.running || musicPlaying)
    val bar1: Float
    val bar2: Float
    val bar3: Float
    val glowPulse: Float
    if (animateWave) {
        val transition = rememberInfiniteTransition(label = "island_wave")
        bar1 = transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(460, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "bar1"
        ).value
        bar2 = transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(tween(580, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "bar2"
        ).value
        bar3 = transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(390, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "bar3"
        ).value
        glowPulse = transition.animateFloat(
            initialValue = 0.60f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "glow_pulse"
        ).value
    } else {
        bar1 = 0.55f
        bar2 = 0.90f
        bar3 = 0.45f
        glowPulse = 0.90f
    }

    val accent = snapshot.effectiveAccentColor()

    Box(
        modifier = modifier
            .width(pillWidth)
            .height(pillHeight)
            .glassPressScale(0.95f)
            .liquidGlass(
                cornerRadius = cornerRadius,
                tintLevel = GlassTintLevel.CHROME,
                accentTint = if (expanded) accent.copy(alpha = 0.25f) else null,
                useLiveBlur = false
            )
            .background(Color(0xEE040509), RoundedCornerShape(cornerRadius))
            .clickable {
                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                expanded = !expanded
            }
            .testTag("dynamic_island_pill")
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = expanded,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f)) togetherWith fadeOut(tween(120))
            },
            label = "island_content"
        ) { isExpanded ->
            if (!isExpanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (timerState.running || timerState.remainingSeconds < timerState.totalSeconds) {
                            Box(
                                modifier = Modifier.size(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.size(16.dp)) {
                                    drawArc(
                                        color = Color.White.copy(alpha = 0.18f),
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                    drawArc(
                                        color = Color(0xFFFF9F0A),
                                        startAngle = -90f,
                                        sweepAngle = 360f * timerState.progressFraction,
                                        useCenter = false,
                                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                            }
                            Text(
                                text = timerState.formattedTime,
                                color = Color(0xFFFF9F0A),
                                style = textStyles.caption2.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1
                            )
                        } else {
                            // Sleek optical front-camera cutout ring integrated with status glow
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0E1626)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            (if (batteryInfo.charging) Color(0xFF30D158) else Color(0xFF1F4D8F))
                                                .copy(alpha = if (snapshot.reduceMotion) 0.9f else glowPulse)
                                        )
                                )
                            }
                            Text(
                                text = latestNotif?.title?.take(12)
                                    ?: if (musicPlaying) "Now Playing"
                                    else if (isLockedMode) "Locked"
                                    else "Silence iOS",
                                color = Color.White,
                                style = textStyles.caption2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Live Equalizer / Activity Waveform beside battery pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val b1 = if (snapshot.reduceMotion) 0.6f else bar1
                        val b2 = if (snapshot.reduceMotion) 0.9f else bar2
                        val b3 = if (snapshot.reduceMotion) 0.5f else bar3
                        WaveBar(b1, accent)
                        WaveBar(b2, accent)
                        WaveBar(b3, Color(0xFF30D158))
                        Spacer(Modifier.width(4.dp))
                        Text("${batteryInfo.percent}%", color = Color.White.copy(alpha = 0.88f), style = textStyles.caption2)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (batteryInfo.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (batteryInfo.charging) Color(0xFF30D158) else accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = latestNotif?.title ?: "Silence Live Island",
                                    color = Color.White,
                                    style = textStyles.subhead,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = latestNotif?.text?.takeIf { it.isNotBlank() }
                                        ?: "${batteryInfo.percent}% Battery · ${if (musicPlaying) "Audio Active" else "Ready"}",
                                    color = Color.White.copy(alpha = 0.72f),
                                    style = textStyles.caption2,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { expanded = false },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Collapse", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                        }
                    }

                    // Live Focus Timer Strip inside Dynamic Island
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = "Focus Timer", tint = Color(0xFFFF9F0A), modifier = Modifier.size(15.dp))
                            Text(
                                text = timerState.formattedTime,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                style = textStyles.subhead.copy(fontFeatureSettings = "tnum")
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(60 to "1m", 300 to "5m", 900 to "15m").forEach { (sec, lbl) ->
                                val activePreset = timerState.totalSeconds == sec
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (activePreset) Color(0xFFFF9F0A).copy(alpha = 0.30f) else Color.White.copy(alpha = 0.10f))
                                        .clickable {
                                            Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                            DynamicIslandLiveState.selectPresetSeconds(sec)
                                        }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(lbl, color = Color.White, style = textStyles.caption2)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (timerState.running) Color(0xFFFF9F0A) else accent)
                                    .clickable {
                                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                        DynamicIslandLiveState.toggleRunning()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (timerState.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (timerState.running) "Pause timer" else "Start timer",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable {
                                        Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                                        DynamicIslandLiveState.reset()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset timer", tint = Color.White, modifier = Modifier.size(13.dp))
                            }
                        }
                    }

                    // Quick Action Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IslandActionChip(
                            icon = Icons.Rounded.Tune,
                            label = "Controls",
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                expanded = false
                                onOpenControlCenter()
                            }
                        )
                        if (!isLockedMode) {
                            IslandActionChip(
                                icon = Icons.Rounded.Bedtime,
                                label = "StandBy",
                                accent = Color(0xFFFF9F0A),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    expanded = false
                                    onOpenStandBy()
                                }
                            )
                            IslandActionChip(
                                icon = Icons.Rounded.Lock,
                                label = "Vault",
                                accent = Color(0xFF30D158),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    expanded = false
                                    onOpenVault()
                                }
                            )
                            IslandActionChip(
                                icon = Icons.Rounded.AutoAwesome,
                                label = "Lock",
                                accent = accent,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    expanded = false
                                    onOpenLockScreen()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WaveBar(fraction: Float, color: Color) {
    Box(
        modifier = Modifier
            .width(3.dp)
            .height((4f + fraction * 11f).dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun IslandActionChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(3.dp))
        Text(label, color = Color.White, style = LocalGlassTextStyles.current.caption2, maxLines = 1)
    }
}

private data class BatterySnapshot(val percent: Int, val charging: Boolean)

private fun readBatteryStatus(context: Context): BatterySnapshot {
    val intent = runCatching { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 88) ?: 88
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    return BatterySnapshot((level * 100) / scale, charging)
}
