package com.glassos.access

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.glassos.data.SettingsStore
import com.glassos.glass.GlassMotion
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.IconStyle
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalIsDarkTheme
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.ThemeMode
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.theme.PresetThemes
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun OnboardingScreen(
    permissionManager: PermissionManager,
    settingsStore: SettingsStore,
    onCompleted: () -> Unit
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val permState by permissionManager.state.collectAsStateWithLifecycle()
    val accent = snapshot.effectiveAccentColor()

    var step by remember { mutableIntStateOf(0) } // 0..6 (7 steps)

    LifecycleResumeEffect(Unit) {
        permissionManager.refresh()
        onPauseOrDispose { }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        permissionManager.refresh()
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) permissionManager.recordDenial("notifications")
        permissionManager.refresh()
    }

    val transition = rememberInfiniteTransition(label = "orb")
    val orbPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
        label = "orb_phase"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Softly blurred ambient Liquid Glass aurora behind the setup popup card
        val bgModifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF050507), Color(0xFF111218), Color(0xFF1A1B24))
                )
            )
            .let { mod ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) mod.blur(38.dp) else mod
            }

        Box(modifier = bgModifier) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.55f), Color.Transparent)
                    ),
                    radius = w * 0.65f,
                    center = Offset(
                        x = w * (0.28f + cos(orbPhase) * 0.12f),
                        y = h * (0.25f + sin(orbPhase) * 0.08f)
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFBF5AF2).copy(alpha = 0.45f), Color.Transparent)
                    ),
                    radius = w * 0.6f,
                    center = Offset(
                        x = w * (0.76f - sin(orbPhase) * 0.10f),
                        y = h * (0.72f + cos(orbPhase) * 0.08f)
                    )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Step Progress Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0..6) {
                        val dotW by animateDpAsState(
                            targetValue = if (i == step) 24.dp else 8.dp,
                            animationSpec = GlassMotion.bouncy(snapshot.reduceMotion),
                            label = "onboard_dot_$i"
                        )
                        Box(
                            modifier = Modifier
                                .size(width = dotW, height = 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (i <= step) accent
                                    else Color.White.copy(alpha = 0.28f)
                                )
                        )
                    }
                }
                TextButton(
                    onClick = {
                        if (step < 6) step++ else {
                            settingsStore.update { it.copy(onboardingCompleted = true) }
                            onCompleted()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
                ) {
                    Text(stringResource(R.string.onboarding_skip), style = textStyles.subhead)
                }
            }

            // Main Crystal-Clear Glass Setup Card
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK)
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header Pill inside card
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                "Step ${step + 1} of 7",
                                color = Color.White.copy(alpha = 0.9f),
                                style = textStyles.caption2
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.22f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                stringResource(R.string.developed_by_silence),
                                color = Color.White,
                                style = textStyles.caption2
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = step,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.95f)) togetherWith fadeOut(tween(120))
                        },
                        label = "onboarding_step_anim"
                    ) { currentStep ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            when (currentStep) {
                                0 -> {
                                    // Step 1: Welcome + Orb + Highlights + Language Picker
                                    Canvas(modifier = Modifier.size(96.dp)) {
                                        val cx = size.width / 2f + cos(orbPhase) * 10f
                                        val cy = size.height / 2f + sin(orbPhase) * 10f
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(Color(0xFF8E94A8), Color(0xFF3A3F52), Color(0xFF12131A)),
                                                center = Offset(cx, cy),
                                                radius = size.minDimension * 0.62f
                                            )
                                        )
                                    }
                                    Text(
                                        "Welcome to Silence iOS 18",
                                        color = Color.White,
                                        style = textStyles.title1,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Transform your Android phone into a fluid iPhone iOS 18 Liquid Glass experience with a full Home Launcher, crisp wallpapers, Control Center, Lock Screen, and animated Dynamic Island.",
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = textStyles.subhead,
                                        textAlign = TextAlign.Center
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FeatureMiniPill(Icons.Rounded.Home, "Home Launcher", accent, Modifier.weight(1f))
                                        FeatureMiniPill(Icons.Rounded.Tune, "Control Blur", accent, Modifier.weight(1f))
                                        FeatureMiniPill(Icons.Rounded.AutoAwesome, "Live Island", accent, Modifier.weight(1f))
                                    }

                                    val langs = listOf(
                                        "en" to "English",
                                        "ur" to "اردو",
                                        "hi" to "हिन्दी",
                                        "ar" to "العربية",
                                        "es" to "Español"
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        langs.take(3).forEach { (tag, name) ->
                                            LanguageChip(
                                                label = name,
                                                selected = snapshot.appLanguageTag == tag,
                                                onClick = {
                                                    settingsStore.update { it.copy(appLanguageTag = tag) }
                                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        langs.drop(3).forEach { (tag, name) ->
                                            LanguageChip(
                                                label = name,
                                                selected = snapshot.appLanguageTag == tag,
                                                onClick = {
                                                    settingsStore.update { it.copy(appLanguageTag = tag) }
                                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                1 -> {
                                    Text(
                                        "Apply as Home Launcher",
                                        color = Color.White,
                                        style = textStyles.title1,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Select Silence iOS 18 as your phone's Default Home App so pressing the Home button opens your iOS 18 home screen, dock, folders, and App Library.",
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = textStyles.body,
                                        textAlign = TextAlign.Center
                                    )
                                    StatusGrantRow(
                                        granted = permState.isDefaultLauncher,
                                        buttonText = "Set as Default Home",
                                        accent = accent,
                                        onGrant = {
                                            runCatching { roleLauncher.launch(permissionManager.buildDefaultLauncherIntent()) }
                                                .onFailure { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                                        }
                                    )
                                }

                                2 -> {
                                    Text(
                                        "Control Center & Dynamic Island",
                                        color = Color.White,
                                        style = textStyles.title1,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Allows Silence iOS 18 to show the blurred Liquid Glass Control Center, animated Dynamic Island pill, and companion Lock Screen overlay.",
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = textStyles.body,
                                        textAlign = TextAlign.Center
                                    )
                                    StatusGrantRow(
                                        granted = permState.hasOverlayPermission,
                                        buttonText = stringResource(R.string.permission_grant),
                                        accent = accent,
                                        onGrant = { context.startActivity(permissionManager.buildOverlayPermissionIntent()) }
                                    )
                                }

                                3 -> {
                                    Text(
                                        "Global Gestures Service",
                                        color = Color.White,
                                        style = textStyles.title1,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Path: Settings > Accessibility > Installed apps > Silence iOS 18 Gestures > Use service.\n\nPrivacy Promise: Silence iOS 18 NEVER reads passwords, screen text, or window contents, and sends zero data anywhere.",
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = textStyles.subhead,
                                        textAlign = TextAlign.Center
                                    )
                                    StatusGrantRow(
                                        granted = permState.isAccessibilityEnabled,
                                        buttonText = "Open Accessibility",
                                        accent = accent,
                                        onGrant = { context.startActivity(permissionManager.buildAccessibilityIntent()) }
                                    )
                                }

                                4 -> {
                                    Text(
                                        "Notifications & Badges",
                                        color = Color.White,
                                        style = textStyles.title1,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Required for the Dynamic Island live notification ticker, app unread dots, and Lock Screen notification cards.",
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = textStyles.body,
                                        textAlign = TextAlign.Center
                                    )
                                    val manualOnly = permissionManager.shouldShowManualGuideOnly("notifications")
                                    StatusGrantRow(
                                        granted = permState.hasNotificationsPermission,
                                        buttonText = if (manualOnly) "Open App Settings" else stringResource(R.string.permission_grant),
                                        accent = accent,
                                        onGrant = {
                                            if (!manualOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                        data = android.net.Uri.parse("package:${context.packageName}")
                                                    }
                                                )
                                            }
                                        }
                                    )
                                }

                                5 -> {
                                    Text(
                                        "Wallpapers & Photo Picker",
                                        color = Color.White,
                                        style = textStyles.title1,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Silence iOS 18 uses Android's zero-permission Photo Picker and MediaStore so you can import photos and apply HD wallpapers without broad storage access.",
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = textStyles.body,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Ready — zero broad storage permissions required.",
                                        color = Color(0xFF30D158),
                                        style = textStyles.headline,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                else -> {
                                    Text(
                                        "Pick Your Starting Look",
                                        color = Color.White,
                                        style = textStyles.title1,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PresetThemes.all.take(3).forEach { preset ->
                                            val isSelected = snapshot.glassPreset == preset.snapshot.glassPreset &&
                                                snapshot.accentColorHex == preset.snapshot.accentColorHex
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .glassPressScale()
                                                    .liquidGlass(
                                                        cornerRadius = GlassRadii.medium,
                                                        tintLevel = if (isSelected) GlassTintLevel.THICK else GlassTintLevel.THIN,
                                                        accentTint = Color(preset.snapshot.accentColorHex)
                                                    )
                                                    .clickable {
                                                        settingsStore.replaceSnapshot(
                                                            preset.snapshot.copy(
                                                                onboardingCompleted = snapshot.onboardingCompleted,
                                                                appLanguageTag = snapshot.appLanguageTag
                                                            )
                                                        )
                                                    }
                                                    .padding(10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(preset.name, color = Color.White, style = textStyles.caption1)
                                            }
                                        }
                                    }
                                    Text("Icon Style", color = Color.White, style = textStyles.headline)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(IconStyle.ORIGINAL, IconStyle.IOS_DARK, IconStyle.LIQUID_GLASS, IconStyle.FROSTED_TILE).forEach { st ->
                                            val active = snapshot.iconStyle == st
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .glassPressScale()
                                                    .liquidGlass(
                                                        cornerRadius = GlassRadii.medium,
                                                        tintLevel = if (active) GlassTintLevel.THICK else GlassTintLevel.ULTRA_THIN,
                                                        accentTint = if (active) accent else null
                                                    )
                                                    .clickable {
                                                        settingsStore.update {
                                                            it.copy(
                                                                iconStyle = st,
                                                                useBuiltInIosDarkPack = (st == IconStyle.IOS_DARK)
                                                            )
                                                        }
                                                    }
                                                    .padding(10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(st.label, color = Color.White, style = textStyles.caption2, textAlign = TextAlign.Center)
                                            }
                                        }
                                    }
                                    val isDark = LocalIsDarkTheme.current
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("Dark Mode" to ThemeMode.DARK, "Light Glass" to ThemeMode.LIGHT).forEach { (title, mode) ->
                                            val sel = (mode == ThemeMode.DARK && isDark) || (mode == ThemeMode.LIGHT && !isDark)
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .glassPressScale()
                                                    .liquidGlass(
                                                        cornerRadius = GlassRadii.medium,
                                                        tintLevel = if (sel) GlassTintLevel.THICK else GlassTintLevel.ULTRA_THIN,
                                                        accentTint = if (sel) accent else null
                                                    )
                                                    .clickable { settingsStore.update { it.copy(themeMode = mode) } }
                                                    .padding(10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(title, color = Color.White, style = textStyles.caption1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Navigation Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(GlassRadii.xlarge),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .glassPressScale(0.96f)
                    ) {
                        Text("Back", color = Color.White, style = textStyles.headline)
                    }
                }
                Button(
                    onClick = {
                        if (step < 6) step++
                        else {
                            settingsStore.update { it.copy(onboardingCompleted = true) }
                            onCompleted()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(GlassRadii.xlarge),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .glassPressScale(0.96f)
                        .testTag("onboarding_next_button")
                ) {
                    Text(
                        text = if (step < 6) stringResource(R.string.onboarding_next)
                        else stringResource(R.string.onboarding_finish),
                        color = Color.White,
                        style = textStyles.headline
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureMiniPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            color = Color.White,
            style = LocalGlassTextStyles.current.caption2,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun LanguageChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = LocalThemeSnapshot.current
    Box(
        modifier = modifier
            .glassPressScale()
            .liquidGlass(
                cornerRadius = GlassRadii.medium,
                tintLevel = if (selected) GlassTintLevel.THICK else GlassTintLevel.ULTRA_THIN,
                accentTint = if (selected) snapshot.effectiveAccentColor() else null
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, style = LocalGlassTextStyles.current.caption1)
    }
}

@Composable
private fun StatusGrantRow(
    granted: Boolean,
    buttonText: String,
    accent: Color,
    onGrant: () -> Unit
) {
    if (granted) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color(0xFF30D158).copy(alpha = 0.18f))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF30D158))
            Text(stringResource(R.string.permission_granted), color = Color(0xFF30D158), style = LocalGlassTextStyles.current.headline)
        }
    } else {
        Button(
            onClick = onGrant,
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
            shape = RoundedCornerShape(GlassRadii.xlarge),
            modifier = Modifier
                .height(46.dp)
                .glassPressScale(0.96f)
        ) {
            Text(buttonText, color = Color.White, style = LocalGlassTextStyles.current.headline)
        }
    }
}
