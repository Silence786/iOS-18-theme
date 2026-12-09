package com.glassos.overlay

import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glassos.glass.FontChoice
import com.glassos.glass.GlassFonts
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.launcher.WeatherState
import com.glassos.util.Haptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen iOS 18 Liquid Glass StandBy / Nightstand Ambient Clock with 3 swipeable faces
 * and an authentic Red Night-Vision OLED toggle.
 */
@Composable
fun StandByClockOverlay(
    weatherState: WeatherState,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onClose)

    // Keep screen awake cleanly while StandBy mode is active
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var nightVisionRed by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(snapshot.reduceMotion) {
        val tick = if (snapshot.reduceMotion) 1000L else 80L
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(tick)
        }
    }

    val cal = remember(nowMillis) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
    val timeStr = remember(cal.get(Calendar.MINUTE), cal.get(Calendar.HOUR_OF_DAY)) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(cal.time)
    }
    val secStr = remember(cal.get(Calendar.SECOND)) {
        SimpleDateFormat("ss", Locale.getDefault()).format(cal.time)
    }
    val dateStr = remember(cal.get(Calendar.DAY_OF_YEAR)) {
        SimpleDateFormat("EEEE · MMM d", Locale.getDefault()).format(cal.time).uppercase()
    }

    val batteryIntent = remember(cal.get(Calendar.MINUTE)) {
        runCatching { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
    }
    val batteryPct = remember(batteryIntent) {
        val lvl = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 88) ?: 88
        val scl = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        (lvl * 100) / scl
    }
    val isCharging = remember(batteryIntent) {
        val st = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
    }

    val accent = if (nightVisionRed) Color(0xFFFF3B30) else snapshot.effectiveAccentColor()
    val primaryInk = if (nightVisionRed) Color(0xFFFF453A) else Color.White
    val secondaryInk = if (nightVisionRed) Color(0xFFFF453A).copy(alpha = 0.70f) else Color.White.copy(alpha = 0.72f)
    val amberOrRed = if (nightVisionRed) Color(0xFFFF3B30) else Color(0xFFFF9F0A)
    val greenOrRed = if (nightVisionRed) Color(0xFFFF3B30) else Color(0xFF30D158)

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val faceTitles = listOf("Digital StandBy", "Analog + Weather", "Focus Breathing")

    val breathAnim = rememberInfiniteTransition(label = "standby_breath")
    val breathScale by breathAnim.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath_scale"
    )

    val timerState by DynamicIslandLiveState.timer.collectAsStateWithLifecycle()
    LaunchedEffect(timerState.running) {
        while (timerState.running) {
            delay(1000L)
            DynamicIslandLiveState.tickOneSecond()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        if (nightVisionRed) Color(0xFF190404) else accent.copy(alpha = 0.20f),
                        Color(0xFF040406),
                        Color(0xFF000000)
                    )
                )
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, drag ->
                    if (drag < -72f) onClose()
                }
            }
            .testTag("standby_clock_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Controls Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .glassPressScale(0.94f)
                        .liquidGlass(
                            cornerRadius = GlassRadii.xlarge,
                            tintLevel = GlassTintLevel.THIN,
                            accentTint = if (nightVisionRed) Color(0xFFFF3B30) else null,
                            useLiveBlur = false
                        )
                        .clickable {
                            Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                            nightVisionRed = !nightVisionRed
                        }
                        .testTag("standby_night_mode_toggle")
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.NightlightRound,
                        contentDescription = "Red Night Mode",
                        tint = amberOrRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (nightVisionRed) "Night Red On" else "Night Vision",
                        color = primaryInk,
                        style = textStyles.caption1
                    )
                }

                Text(
                    text = faceTitles[pagerState.currentPage],
                    color = secondaryInk,
                    style = textStyles.caption1
                )

                Row(
                    modifier = Modifier
                        .glassPressScale(0.94f)
                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THIN, useLiveBlur = false)
                        .clickable {
                            Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                            onClose()
                        }
                        .testTag("standby_close_button")
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Exit StandBy", tint = primaryInk, modifier = Modifier.size(15.dp))
                    Text("Exit", color = primaryInk, style = textStyles.caption1)
                }
            }

            // Swipeable StandBy Clock Faces
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> {
                        // Face 1: Bold Obsidian Neon Digital StandBy
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = dateStr,
                                color = amberOrRed,
                                style = textStyles.headline.copy(letterSpacing = 1.4.sp),
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = timeStr,
                                    color = primaryInk,
                                    fontFamily = GlassFonts.resolve(FontChoice.IOS_ROUNDED),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 86.sp,
                                    lineHeight = 88.sp
                                )
                                Text(
                                    text = ":$secStr",
                                    color = secondaryInk,
                                    fontFamily = GlassFonts.resolve(FontChoice.IOS_ROUNDED),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 26.sp,
                                    modifier = Modifier.padding(bottom = 14.dp, start = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(22.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.THIN, useLiveBlur = false)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = greenOrRed, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "$batteryPct%${if (isCharging) " · Charging" else ""}",
                                        color = primaryInk,
                                        style = textStyles.subhead
                                    )
                                }

                                val temp = if (snapshot.weatherUnitCelsius) weatherState.tempCelsius else (weatherState.tempCelsius * 9 / 5) + 32
                                Row(
                                    modifier = Modifier
                                        .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.THIN, useLiveBlur = false)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = amberOrRed, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "$temp° · ${weatherState.condition}",
                                        color = primaryInk,
                                        style = textStyles.subhead
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        // Face 2: Dual Classic Analog Dial + Weather Glass Card
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Canvas(modifier = Modifier.size(210.dp)) {
                                val r = size.minDimension / 2f
                                val cx = size.width / 2f
                                val cy = size.height / 2f

                                drawCircle(
                                    color = primaryInk.copy(alpha = 0.08f),
                                    radius = r
                                )
                                drawCircle(
                                    color = primaryInk.copy(alpha = 0.24f),
                                    radius = r,
                                    style = Stroke(width = 3f)
                                )

                                for (i in 0 until 12) {
                                    val rad = Math.toRadians(i * 30.0 - 90.0)
                                    val innerR = r * if (i % 3 == 0) 0.74f else 0.83f
                                    val outerR = r * 0.92f
                                    drawLine(
                                        color = primaryInk.copy(alpha = if (i % 3 == 0) 0.95f else 0.45f),
                                        start = Offset(cx + (innerR * cos(rad)).toFloat(), cy + (innerR * sin(rad)).toFloat()),
                                        end = Offset(cx + (outerR * cos(rad)).toFloat(), cy + (outerR * sin(rad)).toFloat()),
                                        strokeWidth = if (i % 3 == 0) 5f else 2.5f,
                                        cap = StrokeCap.Round
                                    )
                                }

                                val secFloat = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
                                val minFloat = cal.get(Calendar.MINUTE) + secFloat / 60f
                                val hrFloat = cal.get(Calendar.HOUR) + minFloat / 60f

                                val hrRad = Math.toRadians((hrFloat * 30f - 90f).toDouble())
                                val minRad = Math.toRadians((minFloat * 6f - 90f).toDouble())
                                val secRad = Math.toRadians((secFloat * 6f - 90f).toDouble())

                                drawLine(
                                    color = primaryInk,
                                    start = Offset(cx, cy),
                                    end = Offset(cx + (r * 0.50f * cos(hrRad)).toFloat(), cy + (r * 0.50f * sin(hrRad)).toFloat()),
                                    strokeWidth = 9f,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = primaryInk,
                                    start = Offset(cx, cy),
                                    end = Offset(cx + (r * 0.76f * cos(minRad)).toFloat(), cy + (r * 0.76f * sin(minRad)).toFloat()),
                                    strokeWidth = 6f,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = amberOrRed,
                                    start = Offset(cx - (r * 0.16f * cos(secRad)).toFloat(), cy - (r * 0.16f * sin(secRad)).toFloat()),
                                    end = Offset(cx + (r * 0.85f * cos(secRad)).toFloat(), cy + (r * 0.85f * sin(secRad)).toFloat()),
                                    strokeWidth = 3f,
                                    cap = StrokeCap.Round
                                )
                                drawCircle(color = amberOrRed, radius = 6.5f, center = Offset(cx, cy))
                            }

                            Spacer(Modifier.height(22.dp))
                            Text(dateStr, color = amberOrRed, style = textStyles.headline)
                            Text(
                                text = "${weatherState.city} · ${weatherState.tempCelsius}° ${weatherState.condition}",
                                color = secondaryInk,
                                style = textStyles.subhead
                            )
                        }
                    }

                    else -> {
                        // Face 3: Zen Breathing Halo + Focus Countdown
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier.size(220.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val maxR = size.minDimension * 0.46f
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            listOf(accent.copy(alpha = 0.42f), Color.Transparent)
                                        ),
                                        radius = maxR * breathScale
                                    )
                                    drawCircle(
                                        color = accent.copy(alpha = 0.25f),
                                        radius = maxR * 0.90f,
                                        style = Stroke(width = 6.dp.toPx())
                                    )
                                    drawArc(
                                        color = accent,
                                        startAngle = -90f,
                                        sweepAngle = 360f * timerState.progressFraction,
                                        useCenter = false,
                                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = timerState.formattedTime,
                                        color = primaryInk,
                                        fontSize = 46.sp,
                                        fontWeight = FontWeight.Bold,
                                        style = textStyles.largeTitle.copy(fontFeatureSettings = "tnum")
                                    )
                                    Text(
                                        text = if (timerState.running) "Focus Active" else "Breathe & Focus",
                                        color = secondaryInk,
                                        style = textStyles.caption1
                                    )
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(
                                    modifier = Modifier
                                        .glassPressScale(0.95f)
                                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR, accentTint = accent, useLiveBlur = false)
                                        .clickable {
                                            Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                            DynamicIslandLiveState.toggleRunning()
                                        }
                                        .padding(horizontal = 20.dp, vertical = 10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            if (timerState.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = primaryInk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            if (timerState.running) "Pause" else "Start Focus",
                                            color = primaryInk,
                                            style = textStyles.subhead
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Page Dot Switcher + Swipe Hint
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until 3) {
                        val active = pagerState.currentPage == i
                        Box(
                            modifier = Modifier
                                .size(if (active) 20.dp else 8.dp, 8.dp)
                                .clip(CircleShape)
                                .background(if (active) accent else primaryInk.copy(alpha = 0.28f))
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(i) }
                                }
                        )
                    }
                }
                Text(
                    text = "Swipe left/right for clock faces · Swipe up to close",
                    color = secondaryInk,
                    style = textStyles.caption2
                )
            }
        }
    }
}
