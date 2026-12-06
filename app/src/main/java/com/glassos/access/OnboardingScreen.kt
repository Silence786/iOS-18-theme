package com.glassos.access

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.glassos.data.SettingsStore
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.IconStyle
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.liquidGlass
import com.glassos.theme.PresetThemes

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
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
        label = "orb_phase"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF070B19), Color(0xFF13224A), Color(0xFF281242))
                )
            )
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
                    Box(
                        modifier = Modifier
                            .size(width = if (i == step) 22.dp else 8.dp, height = 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (i <= step) snapshot.effectiveAccentColor()
                                else Color.White.copy(alpha = 0.25f)
                            )
                    )
                }
            }
            TextButton(onClick = {
                if (step < 6) step++ else {
                    settingsStore.update { it.copy(onboardingCompleted = true) }
                    onCompleted()
                }
            }) {
                Text(stringResource(R.string.onboarding_skip), color = Color.White.copy(alpha = 0.8f))
            }
        }

        // Main Animated Glass Card
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (step) {
                    0 -> {
                        // Step 1: Welcome + Orb + Language Picker
                        Canvas(modifier = Modifier.size(110.dp)) {
                            val cx = size.width / 2f + kotlin.math.cos(orbPhase) * 14f
                            val cy = size.height / 2f + kotlin.math.sin(orbPhase) * 14f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF64D2FF), Color(0xFF0A84FF), Color(0xFFBF5AF2)),
                                    center = Offset(cx, cy),
                                    radius = size.minDimension * 0.65f
                                )
                            )
                        }
                        Text("Welcome to GlassOS 18", color = Color.White, style = textStyles.title1)
                        Text(
                            "Real-time Liquid Glass launcher, Control Center overlays, custom squircle icons, and live shader wallpapers.",
                            color = Color.White.copy(alpha = 0.78f),
                            style = textStyles.body
                        )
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
                        // Step 2: Default Launcher
                        Text("Default Home Launcher", color = Color.White, style = textStyles.title1)
                        Text(
                            "Set GlassOS 18 as your Home app so you get the Liquid Glass home grid, dock, folders, and App Library.",
                            color = Color.White.copy(alpha = 0.78f),
                            style = textStyles.body
                        )
                        StatusGrantRow(
                            granted = permState.isDefaultLauncher,
                            buttonText = stringResource(R.string.permission_grant),
                            onGrant = {
                                runCatching { roleLauncher.launch(permissionManager.buildDefaultLauncherIntent()) }
                                    .onFailure { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                            }
                        )
                    }

                    2 -> {
                        // Step 3: Overlay permission
                        Text("Control Center Overlay", color = Color.White, style = textStyles.title1)
                        Text(
                            "Allows GlassOS 18 to display the Liquid Glass Control Center and Dynamic Island pill over other apps.",
                            color = Color.White.copy(alpha = 0.78f),
                            style = textStyles.body
                        )
                        StatusGrantRow(
                            granted = permState.hasOverlayPermission,
                            buttonText = stringResource(R.string.permission_grant),
                            onGrant = { context.startActivity(permissionManager.buildOverlayPermissionIntent()) }
                        )
                    }

                    3 -> {
                        // Step 4: Accessibility
                        Text("Global Gestures Service", color = Color.White, style = textStyles.title1)
                        Text(
                            "Path: Settings > Accessibility > Installed apps > GlassOS 18 Gestures > Use service.\n\nPrivacy Promise: GlassOS NEVER reads passwords, screen text, or window contents, and sends zero data anywhere.",
                            color = Color.White.copy(alpha = 0.8f),
                            style = textStyles.subhead
                        )
                        StatusGrantRow(
                            granted = permState.isAccessibilityEnabled,
                            buttonText = "Open Accessibility",
                            onGrant = { context.startActivity(permissionManager.buildAccessibilityIntent()) }
                        )
                    }

                    4 -> {
                        // Step 5: Notifications
                        Text("Notifications & Badges", color = Color.White, style = textStyles.title1)
                        Text(
                            "Required for quiet foreground overlay status and optional notification mirror + unread dots.",
                            color = Color.White.copy(alpha = 0.78f),
                            style = textStyles.body
                        )
                        val manualOnly = permissionManager.shouldShowManualGuideOnly("notifications")
                        StatusGrantRow(
                            granted = permState.hasNotificationsPermission,
                            buttonText = if (manualOnly) "Open App Settings" else stringResource(R.string.permission_grant),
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
                        // Step 6: Media & Wallpaper Access
                        Text("Wallpapers & Photo Picker", color = Color.White, style = textStyles.title1)
                        Text(
                            "GlassOS 18 uses Android's zero-permission Photo Picker and MediaStore so you can import photos and save wallpapers to Pictures/GlassOS without broad storage access.",
                            color = Color.White.copy(alpha = 0.78f),
                            style = textStyles.body
                        )
                        Text("Ready — zero broad storage permissions required.", color = Color(0xFF30D158), style = textStyles.headline)
                    }

                    else -> {
                        // Step 7: Starting Theme & Icon Style
                        Text("Pick Your Starting Look", color = Color.White, style = textStyles.title1)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PresetThemes.all.take(3).forEach { preset ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .liquidGlass(
                                            cornerRadius = GlassRadii.medium,
                                            tintLevel = GlassTintLevel.THIN,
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
                            listOf(IconStyle.LIQUID_GLASS, IconStyle.FROSTED_TILE, IconStyle.TINTED_MONO).forEach { st ->
                                val active = snapshot.iconStyle == st
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .liquidGlass(
                                            cornerRadius = GlassRadii.medium,
                                            tintLevel = if (active) GlassTintLevel.THICK else GlassTintLevel.ULTRA_THIN,
                                            accentTint = if (active) snapshot.effectiveAccentColor() else null
                                        )
                                        .clickable { settingsStore.update { it.copy(iconStyle = st) } }
                                        .padding(10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(st.label, color = Color.White, style = textStyles.caption2)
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
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Back", color = Color.White)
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
                modifier = Modifier
                    .weight(1f)
                    .testTag("onboarding_next_button")
            ) {
                Text(
                    if (step < 6) stringResource(R.string.onboarding_next)
                    else stringResource(R.string.onboarding_finish)
                )
            }
        }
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
    onGrant: () -> Unit
) {
    if (granted) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF30D158))
            Text(stringResource(R.string.permission_granted), color = Color(0xFF30D158))
        }
    } else {
        Button(onClick = onGrant) {
            Text(buttonText)
        }
    }
}
