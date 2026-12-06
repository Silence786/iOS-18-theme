package com.glassos.launcher

import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.BatteryManager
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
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

    Box(
        modifier = modifier
            .liquidGlass(cornerRadius = radius, tintLevel = GlassTintLevel.REGULAR)
            .padding(14.dp)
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
    val textStyles = LocalGlassTextStyles.current
    var now by remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Calendar.getInstance()
            delay(1000L)
        }
    }
    val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now.time)
    val dateStr = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now.time)

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(dateStr, color = Color.White.copy(alpha = 0.72f), style = textStyles.caption1)
            Text(timeStr, color = Color.White, style = textStyles.title1)
            Text("Local", color = Color.White.copy(alpha = 0.6f), style = textStyles.caption2)
        }
        Canvas(modifier = Modifier.size(56.dp)) {
            val r = size.minDimension / 2f
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawCircle(Color.White.copy(alpha = 0.16f), radius = r)
            val hr = (now.get(Calendar.HOUR) + now.get(Calendar.MINUTE) / 60f) * 30f - 90f
            val min = now.get(Calendar.MINUTE) * 6f - 90f
            val hrRad = Math.toRadians(hr.toDouble())
            val minRad = Math.toRadians(min.toDouble())
            drawLine(
                Color.White,
                Offset(cx, cy),
                Offset(cx + (r * 0.5f * cos(hrRad)).toFloat(), cy + (r * 0.5f * sin(hrRad)).toFloat()),
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
            drawLine(
                Color(0xFF0A84FF),
                Offset(cx, cy),
                Offset(cx + (r * 0.75f * cos(minRad)).toFloat(), cy + (r * 0.75f * sin(minRad)).toFloat()),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun WeatherGlassWidget(weather: WeatherState) {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val temp = if (snapshot.weatherUnitCelsius) weather.tempCelsius else (weather.tempCelsius * 9 / 5) + 32
    val unit = if (snapshot.weatherUnitCelsius) "°C" else "°F"

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = Color(0xFFFFD60A), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(weather.city, color = Color.White, style = textStyles.footnote)
        }
        Text("$temp$unit", color = Color.White, style = textStyles.largeTitle)
        Text(
            "${weather.condition} · H:${weather.highCelsius}° L:${weather.lowCelsius}°",
            color = Color.White.copy(alpha = 0.75f),
            style = textStyles.caption2
        )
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
        when (widgets[stackIndex]) {
            "clock" -> ClockGlassWidget()
            "weather" -> WeatherGlassWidget(weatherState)
            "battery" -> BatteryGlassWidget()
            "calendar" -> CalendarGlassWidget()
            else -> NotesGlassWidget(notesText, onNotesChange)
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
            Text("GlassOS Widgets", color = Color.White, style = textStyles.title2)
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
