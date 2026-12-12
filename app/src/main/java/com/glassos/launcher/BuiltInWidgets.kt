package com.glassos.launcher

import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.glassos.vault.SpeedDialAction
import com.glassos.vault.SpeedDialContact
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glassos.glass.FontChoice
import com.glassos.glass.GlassFonts
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalIsDarkTheme
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.overlay.DynamicIslandLiveState
import com.glassos.util.Haptics
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GlassBuiltInWidget(
    kind: String,
    weatherState: WeatherState,
    notesText: String,
    onNotesChange: (String) -> Unit,
    speedDialContacts: List<SpeedDialContact> = emptyList(),
    onSpeedDialSlotClick: (slotIndex: Int, existing: SpeedDialContact?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val snapshot = LocalThemeSnapshot.current
    val radius = snapshot.widgetCornerRadiusDp.dp
    val isWeather = kind == "weather"

    Box(
        modifier = modifier
            .liquidGlass(
                cornerRadius = radius,
                tintLevel = if (isWeather) GlassTintLevel.ULTRA_THIN else GlassTintLevel.THIN,
                useLiveBlur = false
            )
            .let { if (isWeather) it else it.padding(14.dp) }
    ) {
        when (kind) {
            "clock" -> ClockGlassWidget()
            "weather" -> WeatherGlassWidget(weatherState)
            "calendar" -> CalendarGlassWidget()
            "battery" -> BatteryGlassWidget()
            "notes" -> NotesGlassWidget(notesText, onNotesChange)
            "focus" -> FocusGlassWidget()
            "system_pulse" -> SystemPulseGlassWidget()
            "quick_toggles" -> QuickToggleGlassWidget()
            "quick_contacts" -> QuickContactsGlassWidget(
                contacts = speedDialContacts,
                onSlotEdit = onSpeedDialSlotClick
            )
            "smart_stack" -> SmartStackGlassWidget(weatherState, notesText, onNotesChange)
            else -> ClockGlassWidget()
        }
    }
}

@Composable
fun ClockGlassWidget() {
    val context = LocalContext.current
    val textStyles = LocalGlassTextStyles.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val is24Hour = remember(context) { android.text.format.DateFormat.is24HourFormat(context) }
    val cal = remember(nowMillis) {
        Calendar.getInstance().apply { timeInMillis = nowMillis }
    }
    val timeStr = remember(cal.get(Calendar.MINUTE), cal.get(Calendar.HOUR_OF_DAY), is24Hour) {
        SimpleDateFormat(if (is24Hour) "HH:mm" else "hh:mm", Locale.getDefault()).format(cal.time)
    }
    val amPm = remember(cal.get(Calendar.AM_PM), is24Hour) {
        if (is24Hour) "" else SimpleDateFormat("a", Locale.getDefault()).format(cal.time).uppercase()
    }
    val dateStr = remember(cal.get(Calendar.DAY_OF_YEAR)) {
        SimpleDateFormat("EEEE, d/M", Locale.getDefault()).format(cal.time)
    }
    val crispShadow = remember {
        androidx.compose.ui.graphics.Shadow(
            color = Color.Black.copy(alpha = 0.34f),
            offset = Offset(0f, 2f),
            blurRadius = 6f
        )
    }

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val showAnalogDial = maxWidth >= 190.dp
        if (showAnalogDial) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = timeStr,
                            color = Color.White,
                            fontFamily = GlassFonts.resolve(FontChoice.IOS_ROUNDED),
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp,
                            letterSpacing = (-0.8).sp,
                            style = androidx.compose.ui.text.TextStyle(shadow = crispShadow),
                            maxLines = 1
                        )
                        if (amPm.isNotEmpty()) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = amPm,
                                color = Color.White.copy(alpha = 0.85f),
                                style = textStyles.caption2.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    shadow = crispShadow
                                ),
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = dateStr,
                        color = Color.White.copy(alpha = 0.92f),
                        style = textStyles.subhead.copy(
                            fontWeight = FontWeight.Medium,
                            shadow = crispShadow
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Pure translucent Crystal Glass Analog Dial (lets swirling wallpaper show cleanly behind hands)
                Canvas(modifier = Modifier.size(66.dp)) {
                    val r = size.minDimension / 2f
                    val cx = size.width / 2f
                    val cy = size.height / 2f

                    drawCircle(
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        radius = r
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.56f),
                        radius = r,
                        style = Stroke(width = 1.6f)
                    )

                    for (i in 0 until 12) {
                        val deg = i * 30.0 - 90.0
                        val rad = Math.toRadians(deg)
                        val isCardinal = i % 3 == 0
                        val innerR = r * if (isCardinal) 0.72f else 0.80f
                        val outerR = r * 0.90f
                        drawLine(
                            color = Color.White.copy(alpha = if (isCardinal) 0.96f else 0.55f),
                            start = Offset(cx + (innerR * cos(rad)).toFloat(), cy + (innerR * sin(rad)).toFloat()),
                            end = Offset(cx + (outerR * cos(rad)).toFloat(), cy + (outerR * sin(rad)).toFloat()),
                            strokeWidth = if (isCardinal) 2.5f else 1.4f,
                            cap = StrokeCap.Round
                        )
                    }

                    val secFloat = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
                    val minFloat = cal.get(Calendar.MINUTE) + secFloat / 60f
                    val hrFloat = (cal.get(Calendar.HOUR) + minFloat / 60f)

                    val hrRad = Math.toRadians((hrFloat * 30f - 90f).toDouble())
                    val minRad = Math.toRadians((minFloat * 6f - 90f).toDouble())
                    val secRad = Math.toRadians((secFloat * 6f - 90f).toDouble())

                    drawLine(
                        color = Color.White,
                        start = Offset(cx, cy),
                        end = Offset(cx + (r * 0.48f * cos(hrRad)).toFloat(), cy + (r * 0.48f * sin(hrRad)).toFloat()),
                        strokeWidth = 4.2f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(cx, cy),
                        end = Offset(cx + (r * 0.74f * cos(minRad)).toFloat(), cy + (r * 0.74f * sin(minRad)).toFloat()),
                        strokeWidth = 3.0f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFFFF9F0A),
                        start = Offset(cx - (r * 0.16f * cos(secRad)).toFloat(), cy - (r * 0.16f * sin(secRad)).toFloat()),
                        end = Offset(cx + (r * 0.82f * cos(secRad)).toFloat(), cy + (r * 0.82f * sin(secRad)).toFloat()),
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = Color(0xFFFF9F0A), radius = 3.2f, center = Offset(cx, cy))
                    drawCircle(color = Color.White, radius = 1.4f, center = Offset(cx, cy))
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeStr,
                        color = Color.White,
                        fontFamily = GlassFonts.resolve(FontChoice.IOS_ROUNDED),
                        fontWeight = FontWeight.Bold,
                        fontSize = 38.sp,
                        letterSpacing = (-1.0).sp,
                        style = androidx.compose.ui.text.TextStyle(shadow = crispShadow),
                        maxLines = 1
                    )
                    if (amPm.isNotEmpty()) {
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = amPm,
                            color = Color.White.copy(alpha = 0.86f),
                            style = textStyles.caption2.copy(fontWeight = FontWeight.SemiBold, shadow = crispShadow),
                            modifier = Modifier.padding(bottom = 7.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = dateStr,
                    color = Color.White.copy(alpha = 0.94f),
                    style = textStyles.subhead.copy(fontWeight = FontWeight.Medium, shadow = crispShadow),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun WeatherGlassWidget(weather: WeatherState) {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val isDark = LocalIsDarkTheme.current
    val radius = snapshot.widgetCornerRadiusDp.dp

    val temp = if (snapshot.weatherUnitCelsius) weather.tempCelsius else (weather.tempCelsius * 9 / 5) + 32
    val hi = if (snapshot.weatherUnitCelsius) weather.highCelsius else (weather.highCelsius * 9 / 5) + 32
    val lo = if (snapshot.weatherUnitCelsius) weather.lowCelsius else (weather.lowCelsius * 9 / 5) + 32

    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val isNight = hour < 6 || hour >= 19 || isDark
    val isRainy = weather.condition.contains("Rain", ignoreCase = true) || weather.condition.contains("Thunder", ignoreCase = true)

    val skyColors = when {
        isRainy -> listOf(Color(0xFF1D2C44), Color(0xFF2D4363), Color(0xFF192438))
        isNight -> listOf(Color(0xFF0A1633), Color(0xFF152C5B), Color(0xFF1F427D))
        else -> listOf(Color(0xFF1652A8), Color(0xFF2A78D9), Color(0xFF53A1EE))
    }

    val sunGlow = 1.0f

    val hourLabels = remember(hour) {
        listOf(
            "Now",
            "${(hour + 1) % 24}h",
            "${(hour + 2) % 24}h",
            "${(hour + 3) % 24}h"
        )
    }
    val hourlyTemps = remember(temp) {
        listOf(temp, temp + 1, temp, temp - 1)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(radius))
            .background(Brush.verticalGradient(skyColors))
            .padding(13.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: City + Animated iOS Weather Sun/Cloud Graphic
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = weather.city,
                            color = Color.White,
                            style = textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Rounded.NearMe,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    Text(
                        text = "$temp°",
                        color = Color.White,
                        fontFamily = GlassFonts.resolve(FontChoice.IOS_PRO),
                        fontWeight = FontWeight.Light,
                        fontSize = 36.sp,
                        lineHeight = 38.sp
                    )
                }

                // Radiant iOS Sun + Cloud Vector Canvas
                Canvas(modifier = Modifier.size(34.dp)) {
                    val glowR = size.minDimension * 0.42f * sunGlow
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFFFFE042).copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(size.width * 0.62f, size.height * 0.36f),
                            radius = glowR * 1.4f
                        ),
                        center = Offset(size.width * 0.62f, size.height * 0.36f),
                        radius = glowR * 1.4f
                    )
                    drawCircle(
                        brush = Brush.linearGradient(listOf(Color(0xFFFFE042), Color(0xFFFF9F0A))),
                        radius = size.minDimension * 0.28f,
                        center = Offset(size.width * 0.62f, size.height * 0.36f)
                    )
                    // Soft cloud puff overlay
                    drawCircle(
                        color = Color.White.copy(alpha = 0.92f),
                        radius = size.minDimension * 0.22f,
                        center = Offset(size.width * 0.34f, size.height * 0.66f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.95f),
                        radius = size.minDimension * 0.26f,
                        center = Offset(size.width * 0.54f, size.height * 0.64f)
                    )
                }
            }

            // Condition + High / Low
            Column {
                Text(
                    text = weather.condition,
                    color = Color.White.copy(alpha = 0.95f),
                    style = textStyles.caption1.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1
                )
                Text(
                    text = "H:$hi°  L:$lo°",
                    color = Color.White.copy(alpha = 0.78f),
                    style = textStyles.caption2
                )
            }

            // 4-Column Apple Weather Hourly Forecast Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                hourLabels.forEachIndexed { idx, lbl ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(lbl, color = Color.White.copy(alpha = 0.75f), fontSize = 9.sp)
                        Icon(
                            imageVector = if (idx == 2 || isRainy) Icons.Rounded.Cloud else Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = if (idx == 2 || isRainy) Color.White.copy(alpha = 0.9f) else Color(0xFFFFD60A),
                            modifier = Modifier.size(12.dp)
                        )
                        Text("${hourlyTemps[idx]}°", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun CalendarGlassWidget() {
    val textStyles = LocalGlassTextStyles.current
    val dayName = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date())
    val dayNum = SimpleDateFormat("d", Locale.getDefault()).format(Date())

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Color(0xFFFF453A), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(dayName.uppercase(), color = Color(0xFFFF453A), style = textStyles.caption2)
        }
        Text(dayNum, color = Color.White, style = textStyles.largeTitle)
        Text("No upcoming events", color = Color.White.copy(alpha = 0.7f), style = textStyles.caption1)
    }
}

@Composable
fun BatteryGlassWidget() {
    val context = LocalContext.current
    val textStyles = LocalGlassTextStyles.current
    val bm = remember { context.getSystemService(BatteryManager::class.java) }
    val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 85
    val btManager = remember { context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager }
    val btEnabled = btManager?.adapter?.isEnabled == true

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = Color(0xFF30D158), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("Device Battery", color = Color.White, style = textStyles.footnote)
        }
        Text("$level%", color = Color.White, style = textStyles.title1)
        LinearProgressIndicator(
            progress = { level / 100f },
            color = if (level < 20) Color(0xFFFF453A) else Color(0xFF30D158),
            trackColor = Color.White.copy(alpha = 0.18f),
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
        )
        Text(
            if (btEnabled) "Bluetooth active" else "Bluetooth off",
            color = Color.White.copy(alpha = 0.65f),
            style = textStyles.caption2
        )
    }
}

@Composable
fun NotesGlassWidget(
    text: String,
    onTextChange: (String) -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.EditNote, contentDescription = null, tint = Color(0xFFFFD60A), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Quick Note", color = Color(0xFFFFD60A), style = textStyles.caption1)
        }
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = text,
            onValueChange = onTextChange,
            textStyle = textStyles.footnote.copy(color = Color.White),
            cursorBrush = SolidColor(Color(0xFFFFD60A)),
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun SmartStackGlassWidget(
    weatherState: WeatherState,
    notesText: String,
    onNotesChange: (String) -> Unit
) {
    val snapshot = LocalThemeSnapshot.current
    var stackIndex by remember { mutableIntStateOf(0) }
    val widgets = listOf("clock", "weather", "focus", "system_pulse", "battery", "calendar")

    LaunchedEffect(snapshot.smartStackAutoRotate) {
        if (snapshot.smartStackAutoRotate) {
            while (true) {
                delay(18_000L)
                stackIndex = (stackIndex + 1) % widgets.size
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -35f) stackIndex = (stackIndex + 1) % widgets.size
                    else if (dragAmount > 35f) stackIndex = (stackIndex - 1 + widgets.size) % widgets.size
                }
            }
            .clickable { stackIndex = (stackIndex + 1) % widgets.size }
    ) {
        AnimatedContent(
            targetState = widgets[stackIndex],
            transitionSpec = {
                fadeIn(tween(220)) togetherWith fadeOut(tween(180))
            },
            label = "smart_stack_flip"
        ) { activeKind ->
            when (activeKind) {
                "clock" -> ClockGlassWidget()
                "weather" -> WeatherGlassWidget(weatherState)
                "focus" -> FocusGlassWidget()
                "system_pulse" -> SystemPulseGlassWidget()
                "battery" -> BatteryGlassWidget()
                "calendar" -> CalendarGlassWidget()
                else -> NotesGlassWidget(notesText, onNotesChange)
            }
        }
        Column(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            widgets.indices.forEach { i ->
                Box(
                    modifier = Modifier
                        .size(if (i == stackIndex) 6.dp else 4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (i == stackIndex) 0.95f else 0.35f))
                )
            }
        }
    }
}

@Composable
fun FocusGlassWidget() {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val view = LocalView.current
    val timerState by DynamicIslandLiveState.timer.collectAsStateWithLifecycle()
    val accent = snapshot.effectiveAccentColor()

    val pulseTransition = rememberInfiniteTransition(label = "focus_widget_pulse")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "focus_halo"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = Color(0xFFFF9F0A), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Focus", color = Color(0xFFFF9F0A), style = textStyles.caption1, fontWeight = FontWeight.SemiBold)
            }
            Text(
                text = if (timerState.running) "LIVE" else "READY",
                color = if (timerState.running) Color(0xFF30D158) else Color.White.copy(alpha = 0.55f),
                style = textStyles.caption2,
                fontWeight = FontWeight.Bold
            )
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(72.dp)) {
                val r = size.minDimension / 2f - 4.dp.toPx()
                if (timerState.running && !snapshot.reduceMotion) {
                    drawCircle(
                        color = accent.copy(alpha = 0.16f),
                        radius = r * haloScale
                    )
                }
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = r,
                    style = Stroke(width = 5.dp.toPx())
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(accent, Color(0xFFFF9F0A), accent)),
                    startAngle = -90f,
                    sweepAngle = 360f * timerState.progressFraction,
                    useCenter = false,
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text(
                text = timerState.formattedTime,
                color = Color.White,
                style = textStyles.subhead.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                )
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .glassPressScale(0.95f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (timerState.running) Color(0xFFFF9F0A) else accent)
                    .clickable {
                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                        DynamicIslandLiveState.toggleRunning()
                    }
                    .padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (timerState.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (timerState.running) "Pause" else "Start",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(if (timerState.running) "Pause" else "Start", color = Color.White, style = textStyles.caption2)
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .glassPressScale(0.94f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable {
                        Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                        DynamicIslandLiveState.reset()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
fun SystemPulseGlassWidget() {
    val context = LocalContext.current
    val textStyles = LocalGlassTextStyles.current
    var refreshTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            refreshTick++
        }
    }

    val pulseStats = remember(refreshTick) { readDevicePulseMetrics(context) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Memory, contentDescription = null, tint = Color(0xFF64D2FF), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Device Pulse", color = Color.White, style = textStyles.caption1, fontWeight = FontWeight.SemiBold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PulseRingGauge(
                label = "RAM",
                pct = pulseStats.ramUsedPct,
                ringColor = Color(0xFF64D2FF)
            )
            PulseRingGauge(
                label = "Disk",
                pct = pulseStats.storageUsedPct,
                ringColor = Color(0xFFBF5AF2)
            )
            PulseRingGauge(
                label = "Bat",
                pct = pulseStats.batteryPct,
                ringColor = if (pulseStats.batteryPct < 20) Color(0xFFFF453A) else Color(0xFF30D158)
            )
        }

        Text(
            text = "${pulseStats.freeRamGb} GB free RAM · ${pulseStats.freeDiskGb} GB free",
            color = Color.White.copy(alpha = 0.68f),
            style = textStyles.caption2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PulseRingGauge(
    label: String,
    pct: Int,
    ringColor: Color
) {
    val textStyles = LocalGlassTextStyles.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            modifier = Modifier.size(44.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(44.dp)) {
                val r = size.minDimension / 2f - 3.dp.toPx()
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = r,
                    style = Stroke(width = 4.dp.toPx())
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * (pct.coerceIn(0, 100) / 100f),
                    useCenter = false,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text(
                text = "$pct%",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(label, color = Color.White.copy(alpha = 0.72f), style = textStyles.caption2)
    }
}

private data class DevicePulseMetrics(
    val ramUsedPct: Int,
    val storageUsedPct: Int,
    val batteryPct: Int,
    val freeRamGb: String,
    val freeDiskGb: String
)

private fun readDevicePulseMetrics(context: Context): DevicePulseMetrics {
    val am = context.getSystemService(ActivityManager::class.java)
    val mi = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(mi)
    val totalMem = mi.totalMem.coerceAtLeast(1L)
    val availMem = mi.availMem.coerceAtLeast(0L)
    val ramUsedPct = (((totalMem - availMem) * 100.0) / totalMem).roundToInt().coerceIn(5, 99)
    val freeRamGb = String.format(Locale.US, "%.1f", availMem / 1_073_741_824.0)

    val stat = StatFs(Environment.getDataDirectory().path)
    val totalDisk = stat.totalBytes.coerceAtLeast(1L)
    val availDisk = stat.availableBytes.coerceAtLeast(0L)
    val storageUsedPct = (((totalDisk - availDisk) * 100.0) / totalDisk).roundToInt().coerceIn(5, 99)
    val freeDiskGb = String.format(Locale.US, "%.0f", availDisk / 1_073_741_824.0)

    val bm = context.getSystemService(BatteryManager::class.java)
    val batteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 85

    return DevicePulseMetrics(ramUsedPct, storageUsedPct, batteryPct, freeRamGb, freeDiskGb)
}

@Composable
fun QuickToggleGlassWidget() {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val view = LocalView.current
    val accent = snapshot.effectiveAccentColor()

    val cm = remember { context.getSystemService(CameraManager::class.java) }
    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    val btAdapter = remember {
        runCatching { context.getSystemService(BluetoothManager::class.java)?.adapter }.getOrNull()
    }
    val wifiManager = remember {
        runCatching { context.applicationContext.getSystemService(WifiManager::class.java) }.getOrNull()
    }

    var torchOn by remember { mutableStateOf(false) }
    DisposableEffect(cm) {
        if (cm == null) return@DisposableEffect onDispose {}
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                torchOn = enabled
            }
        }
        runCatching { cm.registerTorchCallback(cb, Handler(Looper.getMainLooper())) }
        onDispose { runCatching { cm.unregisterTorchCallback(cb) } }
    }

    var ringerMode by remember {
        mutableIntStateOf(runCatching { audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL }.getOrDefault(AudioManager.RINGER_MODE_NORMAL))
    }
    val wifiEnabled = runCatching { wifiManager?.isWifiEnabled == true }.getOrDefault(false)
    val btEnabled = runCatching { btAdapter?.isEnabled == true }.getOrDefault(false)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Quick Toggles",
            color = Color.White.copy(alpha = 0.85f),
            style = textStyles.caption1,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickWidgetTileButton(
                    icon = Icons.Rounded.FlashlightOn,
                    label = if (torchOn) "On" else "Torch",
                    active = torchOn,
                    activeColor = Color(0xFFFF9F0A),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                        val camId = runCatching { cm?.cameraIdList?.firstOrNull() }.getOrNull()
                        if (cm != null && camId != null) {
                            runCatching {
                                val next = !torchOn
                                cm.setTorchMode(camId, next)
                                torchOn = next
                            }.onFailure {
                                Toast.makeText(context, "Flashlight unavailable", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
                QuickWidgetTileButton(
                    icon = Icons.Rounded.Wifi,
                    label = "Wi-Fi",
                    active = wifiEnabled,
                    activeColor = accent,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            Intent(Settings.Panel.ACTION_WIFI)
                        } else Intent(Settings.ACTION_WIFI_SETTINGS)
                        runCatching {
                            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickWidgetTileButton(
                    icon = Icons.Rounded.Bluetooth,
                    label = "BT",
                    active = btEnabled,
                    activeColor = Color(0xFF0A84FF),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )
                val isSilentOrVibrate = ringerMode != AudioManager.RINGER_MODE_NORMAL
                QuickWidgetTileButton(
                    icon = if (isSilentOrVibrate) Icons.Rounded.Vibration else Icons.Rounded.NotificationsActive,
                    label = if (isSilentOrVibrate) "Vibrate" else "Ring",
                    active = !isSilentOrVibrate,
                    activeColor = Color(0xFF30D158),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                        val next = if (ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                            AudioManager.RINGER_MODE_VIBRATE
                        } else {
                            AudioManager.RINGER_MODE_NORMAL
                        }
                        val ok = runCatching {
                            audioManager?.ringerMode = next
                            ringerMode = audioManager?.ringerMode ?: next
                            true
                        }.getOrDefault(false)
                        if (!ok) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun QuickWidgetTileButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(50.dp)
            .glassPressScale(0.93f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) activeColor.copy(alpha = 0.86f) else Color.White.copy(alpha = 0.16f))
            .border(
                width = 0.8.dp,
                color = if (active) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.34f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun QuickContactsGlassWidget(
    contacts: List<SpeedDialContact>,
    onSlotEdit: (slotIndex: Int, existing: SpeedDialContact?) -> Unit
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val view = LocalView.current
    val accent = snapshot.effectiveAccentColor()
    val bySlot = remember(contacts) { contacts.associateBy { it.slotIndex } }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Speed Dial",
                color = Color.White.copy(alpha = 0.88f),
                style = textStyles.caption1,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable {
                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                        val firstFilled = bySlot[0] ?: contacts.firstOrNull()
                        onSlotEdit(firstFilled?.slotIndex ?: 0, firstFilled)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit Speed Dial", tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
        ) {
            for (rowIdx in 0..1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (colIdx in 0..1) {
                        val slotIndex = rowIdx * 2 + colIdx
                        val contact = bySlot[slotIndex]
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .glassPressScale(0.93f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = if (contact != null) 0.14f else 0.08f))
                                .clickable {
                                    Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                    if (contact == null) {
                                        onSlotEdit(slotIndex, null)
                                    } else {
                                        launchSpeedDialAction(context, contact)
                                    }
                                }
                                .padding(vertical = 5.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (contact != null) {
                                val badgeColor = when (contact.action) {
                                    SpeedDialAction.CALL -> Color(0xFF30D158)
                                    SpeedDialAction.WHATSAPP -> Color(0xFF25D366)
                                    SpeedDialAction.SMS -> Color(0xFF0A84FF)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.35f))
                                        .border(1.dp, badgeColor.copy(alpha = 0.85f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = contact.initials,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = when (contact.action) {
                                            SpeedDialAction.CALL -> Icons.Rounded.Call
                                            SpeedDialAction.WHATSAPP -> Icons.Rounded.Sms
                                            SpeedDialAction.SMS -> Icons.Rounded.Sms
                                        },
                                        contentDescription = null,
                                        tint = badgeColor,
                                        modifier = Modifier.size(9.dp)
                                    )
                                    Text(
                                        text = contact.name,
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.10f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.PersonAdd,
                                        contentDescription = "Add Contact",
                                        tint = Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Add",
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun launchSpeedDialAction(context: Context, contact: SpeedDialContact) {
    val digits = contact.sanitizedDigits
    if (digits.isBlank()) {
        Toast.makeText(context, "No phone number saved for ${contact.name}", Toast.LENGTH_SHORT).show()
        return
    }
    val intent = when (contact.action) {
        SpeedDialAction.CALL -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))
        SpeedDialAction.SMS -> Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits"))
        SpeedDialAction.WHATSAPP -> {
            val waDigits = digits.filter { it.isDigit() }
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waDigits"))
        }
    }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    runCatching { context.startActivity(intent) }.onFailure {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            Toast.makeText(context, "Unable to open contact action", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun WidgetGallerySheet(
    onAddBuiltInWidget: (kind: String, spanX: Int, spanY: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    val presets = listOf(
        Triple("quick_toggles", "Quick Toggles (Torch, Wi-Fi, BT)", 2 to 2),
        Triple("quick_contacts", "Speed Dial Contacts (4 Slots)", 2 to 2),
        Triple("clock", "Clock", 2 to 2),
        Triple("weather", "Weather (Open-Meteo)", 2 to 2),
        Triple("focus", "Focus & Breathing Timer", 2 to 2),
        Triple("system_pulse", "Device Pulse (RAM & Storage)", 2 to 2),
        Triple("calendar", "Calendar", 2 to 2),
        Triple("battery", "Battery & Devices", 2 to 2),
        Triple("notes", "Sticky Notes", 4 to 2),
        Triple("smart_stack", "Smart Stack", 2 to 2)
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK)
                .clickable(enabled = false) {}
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Silence iOS 18 Widgets", color = Color.White, style = textStyles.title2)
            Text("Tap any widget to place it on your current home page.", color = Color.White.copy(alpha = 0.7f), style = textStyles.footnote)
            presets.forEach { (kind, title, span) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN)
                        .clickable {
                            onAddBuiltInWidget(kind, span.first, span.second)
                            onDismiss()
                        }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, color = Color.White, style = textStyles.headline, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text("${span.first}×${span.second}", color = Color.White.copy(alpha = 0.6f), style = textStyles.caption1)
                }
            }
        }
    }
}
