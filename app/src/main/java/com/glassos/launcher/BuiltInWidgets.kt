package com.glassos.launcher

import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.BatteryManager
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassos.glass.FontChoice
import com.glassos.glass.GlassFonts
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalIsDarkTheme
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.liquidGlass
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GlassBuiltInWidget(
    kind: String,
    weatherState: WeatherState,
    notesText: String,
    onNotesChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = LocalThemeSnapshot.current
    val radius = snapshot.widgetCornerRadiusDp.dp
    val isWeather = kind == "weather"

    Box(
        modifier = modifier
            .liquidGlass(
                cornerRadius = radius,
                tintLevel = if (isWeather) GlassTintLevel.ULTRA_THIN else GlassTintLevel.REGULAR
            )
            .let { if (isWeather) it else it.padding(14.dp) }
    ) {
        when (kind) {
            "clock" -> ClockGlassWidget()
            "weather" -> WeatherGlassWidget(weatherState)
            "calendar" -> CalendarGlassWidget()
            "battery" -> BatteryGlassWidget()
            "notes" -> NotesGlassWidget(notesText, onNotesChange)
            "smart_stack" -> SmartStackGlassWidget(weatherState, notesText, onNotesChange)
            else -> ClockGlassWidget()
        }
    }
}

@Composable
fun ClockGlassWidget() {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val isDark = LocalIsDarkTheme.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(snapshot.reduceMotion) {
        val tickMs = if (snapshot.reduceMotion) 1000L else 50L
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(tickMs)
        }
    }

    val cal = remember(nowMillis) {
        Calendar.getInstance().apply { timeInMillis = nowMillis }
    }
    val timeStr = remember(cal.get(Calendar.MINUTE), cal.get(Calendar.HOUR_OF_DAY)) {
        SimpleDateFormat("hh:mm", Locale.getDefault()).format(cal.time)
    }
    val amPm = remember(cal.get(Calendar.AM_PM)) {
        SimpleDateFormat("a", Locale.getDefault()).format(cal.time).uppercase()
    }
    val dateStr = remember(cal.get(Calendar.DAY_OF_YEAR)) {
        SimpleDateFormat("EEE · MMM d", Locale.getDefault()).format(cal.time).uppercase()
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dateStr,
                    color = Color(0xFFFF9F0A),
                    style = textStyles.caption2.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeStr,
                        color = Color.White,
                        fontFamily = GlassFonts.resolve(FontChoice.IOS_ROUNDED),
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = amPm,
                        color = Color.White.copy(alpha = 0.7f),
                        style = textStyles.caption2.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }

            // Authentic iPhone iOS 18 Analog Dial with sweeping amber second hand
            Canvas(modifier = Modifier.size(62.dp)) {
                val r = size.minDimension / 2f
                val cx = size.width / 2f
                val cy = size.height / 2f

                // Dial circle
                drawCircle(
                    brush = Brush.verticalGradient(
                        listOf(
                            if (isDark) Color(0xFF1E2028) else Color(0x33FFFFFF),
                            if (isDark) Color(0xFF0E0F14) else Color(0x18FFFFFF)
                        )
                    ),
                    radius = r
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.16f),
                    radius = r,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6f)
                )

                // 12 iOS hour tick marks
                for (i in 0 until 12) {
                    val deg = i * 30.0 - 90.0
                    val rad = Math.toRadians(deg)
                    val isCardinal = i % 3 == 0
                    val innerR = r * if (isCardinal) 0.72f else 0.80f
                    val outerR = r * 0.90f
                    drawLine(
                        color = Color.White.copy(alpha = if (isCardinal) 0.92f else 0.45f),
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

                // Hour hand
                drawLine(
                    color = Color.White,
                    start = Offset(cx, cy),
                    end = Offset(cx + (r * 0.48f * cos(hrRad)).toFloat(), cy + (r * 0.48f * sin(hrRad)).toFloat()),
                    strokeWidth = 4.2f,
                    cap = StrokeCap.Round
                )
                // Minute hand
                drawLine(
                    color = Color.White,
                    start = Offset(cx, cy),
                    end = Offset(cx + (r * 0.74f * cos(minRad)).toFloat(), cy + (r * 0.74f * sin(minRad)).toFloat()),
                    strokeWidth = 3.0f,
                    cap = StrokeCap.Round
                )
                // Signature iOS sweeping orange second hand + tail
                drawLine(
                    color = Color(0xFFFF9F0A),
                    start = Offset(cx - (r * 0.16f * cos(secRad)).toFloat(), cy - (r * 0.16f * sin(secRad)).toFloat()),
                    end = Offset(cx + (r * 0.82f * cos(secRad)).toFloat(), cy + (r * 0.82f * sin(secRad)).toFloat()),
                    strokeWidth = 1.6f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = Color(0xFFFF9F0A), radius = 3.2f, center = Offset(cx, cy))
                drawCircle(color = Color(0xFF101116), radius = 1.4f, center = Offset(cx, cy))
            }
        }

        // Bottom iOS status bar strip inside Clock widget
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Local Time", color = Color.White.copy(alpha = 0.82f), style = textStyles.caption2)
            Text("Today · +0h", color = Color(0xFFFF9F0A), style = textStyles.caption2.copy(fontWeight = FontWeight.SemiBold))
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

    val anim = rememberInfiniteTransition(label = "ios_weather")
    val sunGlow by anim.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Reverse),
        label = "sun_glow"
    )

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
    val widgets = listOf("clock", "weather", "battery", "calendar")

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
fun WidgetGallerySheet(
    onAddBuiltInWidget: (kind: String, spanX: Int, spanY: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    val presets = listOf(
        Triple("clock", "Clock", 2 to 2),
        Triple("weather", "Weather (Open-Meteo)", 2 to 2),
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
                    Text(title, color = Color.White, style = textStyles.headline)
                    Text("${span.first}×${span.second}", color = Color.White.copy(alpha = 0.6f), style = textStyles.caption1)
                }
            }
        }
    }
}
