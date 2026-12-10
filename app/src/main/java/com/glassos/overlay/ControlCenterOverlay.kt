package com.glassos.overlay

import android.app.Activity
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ControlCenterOverlay(
    activeTiles: List<String>,
    settingsStore: SettingsStore,
    useInternalBlurBackdrop: Boolean = true,
    guestModeEnabled: Boolean = false,
    onRequestExitGuestMode: (() -> Unit)? = null,
    onOpenStandBy: (() -> Unit)? = null,
    onOpenVault: (() -> Unit)? = null,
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
        targetValue = if (visible) 0f else -52f,
        animationSpec = GlassMotion.smooth(snapshot.reduceMotion),
        label = "cc_slide"
    )

    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    val maxVol = remember { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15 }
    var volumeFraction by remember {
        mutableFloatStateOf((audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8) / maxVol.toFloat())
    }
    // Keep Control Center volume bar live-synced with hardware volume button presses
    val hudState by LiquidGlassVolumeHudState.state.collectAsStateWithLifecycle()
    LaunchedEffect(hudState.lastUpdatedMs) {
        if (hudState.lastUpdatedMs > 0L) {
            volumeFraction = hudState.fraction
        }
    }

    var canWriteSystemSettings by remember { mutableStateOf(Settings.System.canWrite(context)) }
    var brightnessFraction by remember {
        mutableFloatStateOf(
            runCatching {
                (Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) - 1) / 254f
            }.getOrDefault(0.65f).coerceIn(0.02f, 1f)
        )
    }
    LifecycleResumeEffect(Unit) {
        canWriteSystemSettings = Settings.System.canWrite(context)
        val cur = runCatching {
            (Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) - 1) / 254f
        }.getOrNull()
        if (cur != null) {
            brightnessFraction = cur.coerceIn(0.02f, 1f)
        }
        onPauseOrDispose {}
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
    val timeText = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onClose)
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -42f) onClose()
                }
            }
            .testTag("control_center_overlay")
    ) {
        if (useInternalBlurBackdrop) {
            BlurredBackdropLayer(
                heavyBlur = true,
                scrimAlpha = 0.56f,
                extraBlurDp = 36.dp,
                modifier = Modifier.alpha(enterAlpha)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(enterAlpha)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xBB060812),
                                Color(0xA6090C18),
                                Color(0xC205070E)
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp)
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
            // Clean Liquid Glass Pull Handle & Minimal Header Pill
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.52f))
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THIN, useLiveBlur = false)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = timeText,
                            color = Color.White,
                            style = textStyles.headline,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("Control Center", color = Color.White.copy(alpha = 0.88f), style = textStyles.subhead)
                    }

                    Box(
                        modifier = Modifier
                            .glassPressScale()
                            .liquidGlass(
                                cornerRadius = GlassRadii.xlarge,
                                tintLevel = GlassTintLevel.THIN,
                                accentTint = snapshot.effectiveAccentColor(),
                                useLiveBlur = false
                            )
                            .clickable(onClick = onClose)
                            .testTag("control_center_close_btn")
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Control Center", tint = Color.White, modifier = Modifier.size(15.dp))
                            Text("Done", color = Color.White, style = textStyles.caption1)
                        }
                    }
                }
            }

            // Top Cluster: Connectivity 2x2 Glass Card + Now Playing Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(152.dp)
                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR, useLiveBlur = false)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceEvenly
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

                // Interactive Media Player Glass Card with Universal Transport Controls
                var musicActive by remember {
                    mutableStateOf(runCatching { audioManager?.isMusicActive == true }.getOrDefault(false))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(152.dp)
                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR, useLiveBlur = false)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = snapshot.effectiveAccentColor(), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Now Playing", color = Color.White.copy(alpha = 0.78f), style = textStyles.caption1)
                        }
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (musicActive) Color(0xFF30D158) else Color.White.copy(alpha = 0.25f))
                        )
                    }

                    Text(
                        text = if (musicActive) "Audio Playing" else "Tap to Play Media",
                        color = Color.White,
                        style = textStyles.subhead,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .glassPressScale(0.90f)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable {
                                    Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                    dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(20.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .glassPressScale(0.90f)
                                .clip(CircleShape)
                                .background(snapshot.effectiveAccentColor())
                                .clickable {
                                    Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                    dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                                    musicActive = !musicActive
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (musicActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play or Pause",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .glassPressScale(0.90f)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable {
                                    Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                    dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_NEXT)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // Middle Cluster: 100% iPhone Vertical Liquid Glass Brightness & Volume Capsule Bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiquidGlassControlBar(
                    label = "Brightness",
                    fraction = brightnessFraction,
                    icon = if (brightnessFraction > 0.45f) Icons.Rounded.BrightnessHigh else Icons.Rounded.BrightnessLow,
                    modifier = Modifier.weight(1f).testTag("cc_brightness_bar"),
                    onFractionChange = { v ->
                        brightnessFraction = v
                        val writable = Settings.System.canWrite(context)
                        canWriteSystemSettings = writable
                        applyScreenBrightness(context, v, writable)
                    }
                )

                val volIcon = when {
                    volumeFraction <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
                    volumeFraction < 0.34f -> Icons.AutoMirrored.Rounded.VolumeMute
                    volumeFraction < 0.68f -> Icons.AutoMirrored.Rounded.VolumeDown
                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                }
                LiquidGlassControlBar(
                    label = "Volume",
                    fraction = volumeFraction,
                    icon = volIcon,
                    modifier = Modifier.weight(1f).testTag("cc_volume_bar"),
                    onFractionChange = { v ->
                        volumeFraction = v
                        LiquidGlassVolumeHudState.setVolumeFromTouch(context, v)
                    }
                )
            }

            if (!canWriteSystemSettings) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassPressScale(0.97f)
                        .liquidGlass(
                            cornerRadius = GlassRadii.large,
                            tintLevel = GlassTintLevel.THIN,
                            accentTint = Color(0xFFFFD60A),
                            useLiveBlur = false
                        )
                        .clickable {
                            openIntent(
                                context,
                                Intent(
                                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                        .testTag("cc_grant_write_settings")
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.BrightnessHigh, contentDescription = null, tint = Color(0xFFFFD60A), modifier = Modifier.size(18.dp))
                        Text(
                            text = "Tap to allow System Brightness control",
                            color = Color.White,
                            style = textStyles.caption1
                        )
                    }
                    Text("Allow", color = Color(0xFFFFD60A), style = textStyles.caption1, fontWeight = FontWeight.SemiBold)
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
                                    accentTint = if (tile.active) snapshot.effectiveAccentColor() else null,
                                    useLiveBlur = false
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
                                        if (!guestModeEnabled) {
                                            Haptics.perform(view, Haptics.Type.LONG_PRESS, snapshot.hapticStrength)
                                            openPanelOrSettings(context, Settings.ACTION_SETTINGS)
                                        }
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

            if (guestModeEnabled && onRequestExitGuestMode != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .glassPressScale(0.95f)
                        .liquidGlass(
                            cornerRadius = GlassRadii.large,
                            tintLevel = GlassTintLevel.REGULAR,
                            accentTint = Color(0xFFBF5AF2),
                            useLiveBlur = false
                        )
                        .clickable {
                            Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                            onClose()
                            onRequestExitGuestMode()
                        }
                        .testTag("cc_exit_guest_mode_btn")
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Exit Guest Mode", tint = Color(0xFFBF5AF2), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Exit Guest Mode (PIN)", color = Color.White, style = textStyles.headline, maxLines = 1)
                }
            } else if (onOpenStandBy != null || onOpenVault != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onOpenStandBy != null) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .glassPressScale(0.95f)
                                .liquidGlass(
                                    cornerRadius = GlassRadii.large,
                                    tintLevel = GlassTintLevel.REGULAR,
                                    accentTint = Color(0xFFFF9F0A),
                                    useLiveBlur = false
                                )
                                .clickable {
                                    Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                    onClose()
                                    onOpenStandBy()
                                }
                                .testTag("cc_open_standby_btn")
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Bedtime, contentDescription = "StandBy Clock", tint = Color(0xFFFF9F0A), modifier = Modifier.size(20.dp))
                            Text("StandBy Clock", color = Color.White, style = textStyles.caption1, maxLines = 1)
                        }
                    }
                    if (onOpenVault != null) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .glassPressScale(0.95f)
                                .liquidGlass(
                                    cornerRadius = GlassRadii.large,
                                    tintLevel = GlassTintLevel.REGULAR,
                                    accentTint = Color(0xFF30D158),
                                    useLiveBlur = false
                                )
                                .clickable {
                                    Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                    onClose()
                                    onOpenVault()
                                }
                                .testTag("cc_open_vault_btn")
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Privacy Vault", tint = Color(0xFF30D158), modifier = Modifier.size(20.dp))
                            Text("Privacy Vault", color = Color.White, style = textStyles.caption1, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Vertical iOS 18 Liquid Glass Capsule Slider for Brightness and Media Volume.
 */
@Composable
private fun LiquidGlassControlBar(
    label: String,
    fraction: Float,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onFractionChange: (Float) -> Unit
) {
    val view = LocalView.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    var heightPx by remember { mutableFloatStateOf(360f) }

    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
        label = "cc_glass_bar_fill"
    )
    val pct = (animatedFraction * 100f).roundToInt().coerceIn(0, 100)
    val barHeight = 148.dp

    Box(
        modifier = modifier
            .height(barHeight)
            .onSizeChanged { if (it.height > 0) heightPx = it.height.toFloat() }
            .liquidGlass(cornerRadius = 28.dp, tintLevel = GlassTintLevel.CHROME)
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0x70070910))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        val next = (1f - offset.y / heightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        onFractionChange(next)
                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val next = (1f - change.position.y / heightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        onFractionChange(next)
                    }
                )
            }
            .drawWithContent {
                drawContent()
                val r = 28.dp.toPx()
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.56f),
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.28f)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    ),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        // Liquid white fill rising from bottom
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight * animatedFraction)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.94f),
                            Color(0xFFE5EDF9).copy(alpha = 0.84f)
                        )
                    )
                )
        )

        val fgTint = if (animatedFraction > 0.28f) Color(0xFF101218) else Color.White
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = label, tint = fgTint, modifier = Modifier.size(24.dp))
            Text(
                text = "$label · $pct%",
                color = fgTint.copy(alpha = 0.85f),
                style = textStyles.caption2,
                fontWeight = FontWeight.Medium
            )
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

private fun dispatchMediaKey(audioManager: AudioManager?, keyCode: Int) {
    if (audioManager == null) return
    runCatching {
        val now = android.os.SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }
}

private fun Context.findActivity(): Activity? {
    var cur: Context? = this
    while (cur is ContextWrapper) {
        if (cur is Activity) return cur
        cur = cur.baseContext
    }
    return null
}

private fun applyScreenBrightness(context: Context, fraction: Float, canWriteSystem: Boolean) {
    val clamped = fraction.coerceIn(0.02f, 1.0f)
    if (canWriteSystem) {
        runCatching {
            val resolver = context.contentResolver
            val mode = Settings.System.getInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            if (mode != Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) {
                Settings.System.putInt(
                    resolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
            }
            val systemVal = (clamped * 254f + 1f).roundToInt().coerceIn(1, 255)
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, systemVal)
        }
    }
    // Also update the host window brightness immediately so visual response is instant
    context.findActivity()?.window?.let { win ->
        win.attributes = win.attributes.apply {
            screenBrightness = if (canWriteSystem) -1f else clamped
        }
    }
}
