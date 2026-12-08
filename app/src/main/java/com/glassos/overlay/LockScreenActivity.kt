package com.glassos.overlay

import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glassos.GlassApp
import com.glassos.glass.BlurredBackdropLayer
import com.glassos.glass.FontChoice
import com.glassos.glass.GlassFonts
import com.glassos.glass.GlassMotion
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassThemeProvider
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.util.Haptics
import com.glassos.util.Perf
import com.glassos.util.applyGlassCloseTransition
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Real-time iOS 18 Liquid Glass Lock Screen companion Activity shown on wake/lock
 * when enabled, displaying animated Dynamic Island, customizable glass clock,
 * notifications, and quick controls.
 */
class LockScreenActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        Perf.requestPeakRefreshRate(window)

        val app = application as GlassApp
        val c = app.container

        setContent {
            val snapshot by c.settingsStore.snapshot.collectAsStateWithLifecycle()
            val notifications by GlassNotificationListenerService.notifications.collectAsStateWithLifecycle()
            val tiles by c.settingsStore.ccTiles.collectAsStateWithLifecycle()
            val view = LocalView.current
            val scope = rememberCoroutineScope()

            var dragOffsetY by remember { mutableFloatStateOf(0f) }
            val animatedOffsetY by animateFloatAsState(
                targetValue = dragOffsetY,
                animationSpec = GlassMotion.snappy(snapshot.reduceMotion),
                label = "lock_drag_y"
            )
            var now by remember { mutableStateOf(Date()) }
            var torchOn by remember { mutableStateOf(false) }
            var showInLockCc by remember { mutableStateOf(false) }
            var showClockCustomizer by remember { mutableStateOf(false) }
            var appeared by remember { mutableStateOf(false) }

            val entranceScale by animateFloatAsState(
                targetValue = if (appeared) 1f else 0.92f,
                animationSpec = GlassMotion.smooth(snapshot.reduceMotion),
                label = "lock_entrance_scale"
            )
            val entranceAlpha by animateFloatAsState(
                targetValue = if (appeared) 1f else 0f,
                animationSpec = tween(320),
                label = "lock_entrance_alpha"
            )
            val clockSelectedScale by animateFloatAsState(
                targetValue = if (showClockCustomizer) 0.92f else 1f,
                animationSpec = GlassMotion.bouncy(snapshot.reduceMotion),
                label = "clock_custom_scale"
            )

            val pulseTransition = rememberInfiniteTransition(label = "lock_clock_pulse")
            val colonAlpha by pulseTransition.animateFloat(
                initialValue = 1f,
                targetValue = 0.55f,
                animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
                label = "colon_alpha"
            )

            LifecycleResumeEffect(Unit) {
                LiquidGlassVolumeHudState.isInAppHostActive = true
                onPauseOrDispose {
                    LiquidGlassVolumeHudState.isInAppHostActive = false
                }
            }

            LaunchedEffect(snapshot.hideStatusBar) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (snapshot.hideStatusBar) {
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
            }

            LaunchedEffect(Unit) {
                appeared = true
                c.glassEngine.backdropCache.refreshFromSystemOrFallback()
                while (true) {
                    now = Date()
                    delay(1000L)
                }
            }

            GlassThemeProvider(snapshot = snapshot, engine = c.glassEngine) {
                val textStyles = LocalGlassTextStyles.current
                val dateText = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now)
                val hoursText = SimpleDateFormat("HH", Locale.getDefault()).format(now)
                val minsText = SimpleDateFormat("mm", Locale.getDefault()).format(now)
                val dismissProgress = ((-animatedOffsetY) / 420f).coerceIn(0f, 1f)
                val clockColor = Color(snapshot.lockClockColorHex)
                val clockFont = GlassFonts.resolve(snapshot.lockClockFontChoice)
                val clockWeight = if (snapshot.lockClockBold) FontWeight.Bold else FontWeight.Light

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha((1f - dismissProgress * 0.7f) * entranceAlpha)
                        .offset { IntOffset(0, animatedOffsetY.roundToInt()) }
                        .pointerInput(showClockCustomizer) {
                            if (!showClockCustomizer) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (dragOffsetY < -220f) {
                                            Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                            finish()
                                            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                                        } else {
                                            dragOffsetY = 0f
                                        }
                                    },
                                    onDragCancel = { dragOffsetY = 0f }
                                ) { _, dragAmount ->
                                    val next = dragOffsetY + dragAmount
                                    dragOffsetY = next.coerceAtMost(0f)
                                }
                            }
                        }
                ) {
                    // Crisp Full-Res Wallpaper Backdrop (zero blur unless editing clock)
                    BlurredBackdropLayer(
                        heavyBlur = showClockCustomizer,
                        scrimAlpha = if (showClockCustomizer) 0.35f else 0.10f,
                        extraBlurDp = if (showClockCustomizer) 16.dp else 0.dp
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 10.dp)
                            .graphicsLayer {
                                scaleX = entranceScale
                                scaleY = entranceScale
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top: Live Animated Dynamic Island Pill beside Camera + Customizable iOS 18 Clock
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            DynamicIslandPill(
                                isLockedMode = true,
                                onOpenControlCenter = { showInLockCc = true }
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .graphicsLayer {
                                        scaleX = clockSelectedScale
                                        scaleY = clockSelectedScale
                                    }
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable {
                                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                        showClockCustomizer = !showClockCustomizer
                                    }
                                    .testTag("lock_clock_tappable")
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.LockOpen,
                                    contentDescription = "Locked",
                                    tint = clockColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = dateText,
                                    color = clockColor.copy(alpha = 0.92f),
                                    style = textStyles.title3.copy(fontFamily = clockFont)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val clockStyle = TextStyle(
                                        color = clockColor,
                                        fontFamily = clockFont,
                                        fontWeight = clockWeight,
                                        fontSize = 84.sp,
                                        shadow = Shadow(
                                            color = Color.Black.copy(alpha = 0.28f),
                                            blurRadius = 14f
                                        )
                                    )
                                    Text(hoursText, style = clockStyle)
                                    Text(
                                        ":",
                                        style = clockStyle,
                                        modifier = Modifier.alpha(if (snapshot.reduceMotion) 1f else colonAlpha)
                                    )
                                    Text(minsText, style = clockStyle)
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier
                                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.ULTRA_THIN)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Palette,
                                        contentDescription = "Customize clock",
                                        tint = clockColor.copy(alpha = 0.9f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (showClockCustomizer) "Editing Time" else "Customize Time",
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = textStyles.caption2
                                    )
                                }
                            }
                        }

                        // Middle: Live Glass Notification Stack on Lock Screen
                        AnimatedVisibility(
                            visible = !showClockCustomizer,
                            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.95f),
                            exit = fadeOut(tween(150))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (notifications.isNotEmpty()) {
                                    notifications.take(3).forEach { notif ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR)
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(notif.title, color = Color.White, style = textStyles.headline, maxLines = 1)
                                                if (notif.text.isNotBlank()) {
                                                    Text(notif.text, color = Color.White.copy(alpha = 0.8f), style = textStyles.caption1, maxLines = 2)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THIN)
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            "Silence iOS 18 · Developed by Silence",
                                            color = Color.White.copy(alpha = 0.88f),
                                            style = textStyles.caption1
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom: Torch + Swipe up hint + Camera
                        AnimatedVisibility(
                            visible = !showClockCustomizer,
                            enter = fadeIn(tween(220)),
                            exit = fadeOut(tween(150))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .glassPressScale()
                                            .liquidGlass(
                                                cornerRadius = 27.dp,
                                                tintLevel = if (torchOn) GlassTintLevel.THICK else GlassTintLevel.THIN,
                                                accentTint = if (torchOn) snapshot.effectiveAccentColor() else null
                                            )
                                            .clickable {
                                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                                val cm = getSystemService(CameraManager::class.java)
                                                val camId = cm?.cameraIdList?.firstOrNull()
                                                if (camId != null) {
                                                    runCatching {
                                                        torchOn = !torchOn
                                                        cm.setTorchMode(camId, torchOn)
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.FlashlightOn, contentDescription = "Flashlight", tint = Color.White)
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable {
                                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                                finish()
                                            }
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Swipe up to unlock", tint = Color.White)
                                        Text("Swipe up to unlock", color = Color.White.copy(alpha = 0.85f), style = textStyles.caption1)
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .glassPressScale()
                                            .liquidGlass(cornerRadius = 27.dp, tintLevel = GlassTintLevel.THIN)
                                            .clickable {
                                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                                runCatching {
                                                    startActivity(
                                                        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                    finish()
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Camera", tint = Color.White)
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .width(134.dp)
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.72f))
                                )
                            }
                        }
                    }

                    // iOS 18 In-Lock Clock Font & Color Customizer Sheet
                    AnimatedVisibility(
                        visible = showClockCustomizer,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        enter = fadeIn(tween(220)) + slideInVertically(
                            animationSpec = GlassMotion.smooth(snapshot.reduceMotion),
                            initialOffsetY = { it }
                        ),
                        exit = fadeOut(tween(160)) + slideOutVertically(
                            targetOffsetY = { it }
                        )
                    ) {
                        val clockPalette = listOf(
                            0xFFFFFFFFL,
                            0xFF64D2FFL,
                            0xFF0A84FFL,
                            0xFFBF5AF2L,
                            0xFFFF375FL,
                            0xFFFFD60AL,
                            0xFF30D158L,
                            0xFFFF9F0AL,
                            0xFFD1D5DBL
                        )
                        val fontOptions = listOf(
                            FontChoice.IOS_ROUNDED,
                            FontChoice.IOS_PRO,
                            FontChoice.OUTFIT,
                            FontChoice.INTER,
                            FontChoice.SYSTEM
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK)
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Font & Colour", color = Color.White, style = textStyles.title3)
                                Row(
                                    modifier = Modifier
                                        .glassPressScale()
                                        .clip(CircleShape)
                                        .background(snapshot.effectiveAccentColor())
                                        .clickable { showClockCustomizer = false }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Done", tint = Color.White, modifier = Modifier.size(15.dp))
                                    Text("Done", color = Color.White, style = textStyles.caption1)
                                }
                            }

                            // Font Selector Grid/Scroll
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                fontOptions.forEach { fc ->
                                    val selected = snapshot.lockClockFontChoice == fc
                                    Column(
                                        modifier = Modifier
                                            .glassPressScale()
                                            .liquidGlass(
                                                cornerRadius = GlassRadii.medium,
                                                tintLevel = if (selected) GlassTintLevel.THICK else GlassTintLevel.ULTRA_THIN,
                                                accentTint = if (selected) snapshot.effectiveAccentColor() else null
                                            )
                                            .clickable {
                                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                                scope.launch {
                                                    c.settingsStore.update { it.copy(lockClockFontChoice = fc) }
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "12",
                                            color = Color.White,
                                            fontFamily = GlassFonts.resolve(fc),
                                            fontWeight = if (snapshot.lockClockBold) FontWeight.Bold else FontWeight.Light,
                                            fontSize = 22.sp
                                        )
                                        Text(fc.label, color = Color.White.copy(alpha = 0.82f), style = textStyles.caption2)
                                    }
                                }
                            }

                            // Color Swatches
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                clockPalette.forEach { hex ->
                                    val selected = snapshot.lockClockColorHex == hex
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .glassPressScale()
                                            .clip(CircleShape)
                                            .background(Color(hex))
                                            .then(
                                                if (selected) Modifier.border(3.dp, Color.White, CircleShape)
                                                else Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                            )
                                            .clickable {
                                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                                scope.launch {
                                                    c.settingsStore.update { it.copy(lockClockColorHex = hex) }
                                                }
                                            }
                                    )
                                }
                            }

                            // Weight Switcher (Bold vs Light)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                listOf(true to "Bold Style", false to "Slim Light").forEach { (isBold, title) ->
                                    val active = snapshot.lockClockBold == isBold
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .glassPressScale()
                                            .liquidGlass(
                                                cornerRadius = GlassRadii.medium,
                                                tintLevel = if (active) GlassTintLevel.THICK else GlassTintLevel.ULTRA_THIN,
                                                accentTint = if (active) snapshot.effectiveAccentColor() else null
                                            )
                                            .clickable {
                                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                                scope.launch {
                                                    c.settingsStore.update { it.copy(lockClockBold = isBold) }
                                                }
                                            }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(title, color = Color.White, style = textStyles.caption1)
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showInLockCc,
                        enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.94f),
                        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.96f)
                    ) {
                        ControlCenterOverlay(
                            activeTiles = tiles,
                            settingsStore = c.settingsStore,
                            useInternalBlurBackdrop = true,
                            onClose = { showInLockCc = false }
                        )
                    }

                    LiquidGlassVolumeBarOverlay(alignRightSide = true)
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val snap = (application as? GlassApp)?.container?.settingsStore?.snapshot?.value
        if (snap?.liquidVolumeHudEnabled != false &&
            (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                val dir = if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                    AudioManager.ADJUST_RAISE
                } else {
                    AudioManager.ADJUST_LOWER
                }
                LiquidGlassVolumeHudState.adjustVolumeFromHardwareKey(this, dir)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun finish() {
        super.finish()
        applyGlassCloseTransition()
    }
}
