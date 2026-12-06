package com.glassos.overlay

import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.glassos.data.SettingsStore
import com.glassos.glass.BlurredBackdropLayer
import com.glassos.glass.ControlCenterLayout
import com.glassos.glass.GlassMotion
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalIsDarkTheme
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.ThemeMode
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.util.Haptics

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ControlCenterOverlay(
    activeTiles: List<String>,
    settingsStore: SettingsStore,
    useInternalBlurBackdrop: Boolean = true,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val isDark = LocalIsDarkTheme.current
    val textStyles = LocalGlassTextStyles.current
    val view = LocalView.current

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val enterScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.92f,
        animationSpec = GlassMotion.bouncy(snapshot.reduceMotion),
        label = "cc_scale"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = GlassMotion.snappy(snapshot.reduceMotion),
        label = "cc_alpha"
    )
    val slideY by animateFloatAsState(
        targetValue = if (visible) 0f else -44f,
        animationSpec = GlassMotion.smooth(snapshot.reduceMotion),
        label = "cc_slide"
    )

    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    val maxVol = remember { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15 }
    var volumeFraction by remember {
        mutableFloatStateOf((audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8) / maxVol.toFloat())
    }
    var brightnessFraction by remember {
        mutableFloatStateOf(
            runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
            }.getOrDefault(0.6f)
        )
    }
    var torchOn by remember { mutableStateOf(false) }

    val wifiEnabled = remember {
        runCatching {
            @Suppress("DEPRECATION")
            context.applicationContext.getSystemService(WifiManager::class.java)?.isWifiEnabled == true
        }.getOrDefault(false)
    }
    val btEnabled = remember {
        runCatching {
            context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
        }.getOrDefault(false)
    }
    val airplaneOn = remember {
        Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
    }
    val batterySaverOn = remember {
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onClose)
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -45f) onClose()
                }
            }
    ) {
        if (useInternalBlurBackdrop) {
            BlurredBackdropLayer(
                heavyBlur = true,
                scrimAlpha = 0.42f,
                extraBlurDp = 32.dp,
                modifier = Modifier.alpha(enterAlpha)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(enterAlpha)
                    .background(Color(0x66060912))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(18.dp)
                .graphicsLayer {
                    scaleX = enterScale
                    scaleY = enterScale
                    alpha = enterAlpha
                    translationY = slideY
                }
                .verticalScroll(rememberScrollState())
                .clickable(enabled = false) {},
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Control Center", color = Color.White, style = textStyles.title2)
                    Text(
                        stringResource(R.string.developed_by_silence),
                        color = Color.White.copy(alpha = 0.6f),
                        style = textStyles.caption2
                    )
                }
                Box(
                    modifier = Modifier
                        .glassPressScale()
                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THIN)
                        .clickable(onClick = onClose)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text("Close", color = snapshot.effectiveAccentColor(), style = textStyles.headline)
                }
            }

            // Top row: Connectivity block + Media glass card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Connectivity 2x2 glass capsule
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ConnectivityCircle(
                            icon = Icons.Rounded.AirplanemodeActive,
                            label = "Airplane",
                            active = airplaneOn,
                            onClick = { openPanelOrSettings(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS) }
                        )
                        ConnectivityCircle(
                            icon = Icons.Rounded.SignalCellularAlt,
                            label = "Cellular",
                            active = !airplaneOn,
                            onClick = {
                                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                                } else Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)
                                openIntent(context, intent)
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ConnectivityCircle(
                            icon = Icons.Rounded.Wifi,
                            label = "Wi-Fi",
                            active = wifiEnabled,
                            onClick = {
                                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    Intent(Settings.Panel.ACTION_WIFI)
                                } else Intent(Settings.ACTION_WIFI_SETTINGS)
                                openIntent(context, intent)
                            }
                        )
                        ConnectivityCircle(
                            icon = Icons.Rounded.Bluetooth,
                            label = "Bluetooth",
                            active = btEnabled,
                            onClick = { openPanelOrSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS) }
                        )
                    }
                }

                // Media Player Glass Card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(148.dp)
                        .glassPressScale(0.95f)
                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Now Playing", color = Color.White.copy(alpha = 0.7f), style = textStyles.caption1)
                    }
                    Text(
                        if (GlassNotificationListenerService.isConnected.value) "Audio Ready" else "Grant Notification Access for live track",
                        color = Color.White,
                        style = textStyles.footnote,
                        maxLines = 2
                    )
                    Text("Tap media app to resume", color = Color.White.copy(alpha = 0.6f), style = textStyles.caption2)
                }
            }

            // Brightness & Volume Sliders
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR)
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Brightness6, contentDescription = "Brightness", tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Brightness", color = Color.White, style = textStyles.caption1)
                    }
                    Slider(
                        value = brightnessFraction,
                        onValueChange = { v ->
                            brightnessFraction = v
                            if (Settings.System.canWrite(context)) {
                                Settings.System.putInt(
                                    context.contentResolver,
                                    Settings.System.SCREEN_BRIGHTNESS,
                                    (v * 255).toInt().coerceIn(5, 255)
                                )
                            }
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR)
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = "Volume", tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Volume", color = Color.White, style = textStyles.caption1)
                    }
                    Slider(
                        value = volumeFraction,
                        onValueChange = { v ->
                            volumeFraction = v
                            audioManager?.setStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                (v * maxVol).toInt().coerceIn(0, maxVol),
                                0
                            )
                        }
                    )
                }
            }

            // Quick Action Tiles Grid (iOS / Compact / Wide)
            val columns = when (snapshot.controlCenterLayout) {
                ControlCenterLayout.COMPACT -> 4
                ControlCenterLayout.WIDE -> 2
                ControlCenterLayout.IOS -> 3
            }

            val rows = activeTiles.chunked(columns)
            rows.forEach { rowTiles ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowTiles.forEach { tileKey ->
                        val tile = resolveTileInfo(tileKey, torchOn, batterySaverOn, isDark)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(62.dp)
                                .glassPressScale()
                                .liquidGlass(
                                    cornerRadius = GlassRadii.large,
                                    tintLevel = if (tile.active) GlassTintLevel.THICK else GlassTintLevel.REGULAR,
                                    accentTint = if (tile.active) snapshot.effectiveAccentColor() else null
                                )
                                .combinedClickable(
                                    onClick = {
                                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                        when (tileKey) {
                                            "flashlight" -> {
                                                val cm = context.getSystemService(CameraManager::class.java)
                                                val camId = cm?.cameraIdList?.firstOrNull()
                                                if (camId != null) {
                                                    runCatching {
                                                        torchOn = !torchOn
                                                        cm.setTorchMode(camId, torchOn)
                                                    }
                                                }
                                            }
                                            "dark_mode" -> {
                                                val next = if (isDark) ThemeMode.LIGHT else ThemeMode.DARK
                                                settingsStore.update { it.copy(themeMode = next) }
                                            }
                                            "rotation" -> openPanelOrSettings(context, Settings.ACTION_DISPLAY_SETTINGS)
                                            "dnd" -> {
                                                val nm = context.getSystemService(NotificationManager::class.java)
                                                if (nm?.isNotificationPolicyAccessGranted == true) {
                                                    val cur = nm.currentInterruptionFilter
                                                    nm.setInterruptionFilter(
                                                        if (cur == NotificationManager.INTERRUPTION_FILTER_ALL)
                                                            NotificationManager.INTERRUPTION_FILTER_PRIORITY
                                                        else NotificationManager.INTERRUPTION_FILTER_ALL
                                                    )
                                                } else {
                                                    openPanelOrSettings(context, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                                }
                                            }
                                            "battery_saver" -> openPanelOrSettings(context, Settings.ACTION_BATTERY_SAVER_SETTINGS)
                                            "hotspot" -> openPanelOrSettings(context, Settings.ACTION_WIRELESS_SETTINGS)
                                            "nfc" -> openPanelOrSettings(context, Settings.ACTION_NFC_SETTINGS)
                                            "location" -> openPanelOrSettings(context, Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                            "camera" -> openIntent(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                                            "timer" -> openIntent(context, Intent(AlarmClock.ACTION_SET_TIMER))
                                            "calculator" -> {
                                                val calc = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
                                                openIntent(context, calc)
                                            }
                                            else -> openPanelOrSettings(context, Settings.ACTION_CAST_SETTINGS)
                                        }
                                    },
                                    onLongClick = {
                                        Haptics.perform(view, Haptics.Type.LONG_PRESS, snapshot.hapticStrength)
                                        openPanelOrSettings(context, Settings.ACTION_SETTINGS)
                                    }
                                )
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(tile.icon, contentDescription = tile.label, tint = Color.White, modifier = Modifier.size(20.dp))
                            Text(tile.label, color = Color.White, style = textStyles.caption1, maxLines = 1)
                        }
                    }
                    repeat(columns - rowTiles.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private data class TileSpec(val icon: ImageVector, val label: String, val active: Boolean)

private fun resolveTileInfo(
    key: String,
    torchOn: Boolean,
    batterySaverOn: Boolean,
    darkModeOn: Boolean
): TileSpec = when (key) {
    "flashlight" -> TileSpec(Icons.Rounded.FlashlightOn, "Torch", torchOn)
    "rotation" -> TileSpec(Icons.Rounded.ScreenRotation, "Rotation", false)
    "dnd" -> TileSpec(Icons.Rounded.DoNotDisturbOn, "Focus", false)
    "dark_mode" -> TileSpec(Icons.Rounded.DarkMode, "Dark Mode", darkModeOn)
    "battery_saver" -> TileSpec(Icons.Rounded.BatterySaver, "Low Power", batterySaverOn)
    "hotspot" -> TileSpec(Icons.Rounded.WifiTethering, "Hotspot", false)
    "nfc" -> TileSpec(Icons.Rounded.Nfc, "NFC", false)
    "location" -> TileSpec(Icons.Rounded.LocationOn, "Location", false)
    "camera" -> TileSpec(Icons.Rounded.CameraAlt, "Camera", false)
    "calculator" -> TileSpec(Icons.Rounded.Calculate, "Calculator", false)
    "timer" -> TileSpec(Icons.Rounded.Timer, "Timer", false)
    "screen_record" -> TileSpec(Icons.Rounded.Videocam, "Record", false)
    else -> TileSpec(Icons.Rounded.Cast, "Mirror", false)
}

@Composable
private fun ConnectivityCircle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val snapshot = LocalThemeSnapshot.current
    Box(
        modifier = Modifier
            .size(50.dp)
            .glassPressScale()
            .clip(CircleShape)
            .background(
                if (active) snapshot.effectiveAccentColor()
                else Color.White.copy(alpha = 0.18f)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

private fun openPanelOrSettings(context: Context, action: String) {
    openIntent(context, Intent(action))
}

private fun openIntent(context: Context, intent: Intent) {
    runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
