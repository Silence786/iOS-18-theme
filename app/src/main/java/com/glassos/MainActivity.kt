package com.glassos

import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.glassos.access.OnboardingScreen
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassThemeProvider
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalIsDarkTheme
import com.glassos.glass.ThemeMode
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.launcher.LauncherActivity
import com.glassos.overlay.LiquidGlassVolumeBarOverlay
import com.glassos.overlay.LiquidGlassVolumeHudState
import com.glassos.overlay.LockScreenStudioScreen
import com.glassos.overlay.OverlayService
import com.glassos.settings.SettingsCategory
import com.glassos.settings.SettingsScreen
import com.glassos.settings.SettingsViewModel
import com.glassos.util.Perf
import com.glassos.util.applyGlassCloseTransition
import com.glassos.util.launchGlassActivity
import com.glassos.vault.VaultScreen
import com.glassos.wallpaper.WallpaperHubScreen

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Perf.requestPeakRefreshRate(window)

        val app = application as GlassApp
        val c = app.container

        val explicitRoute = intent?.getStringExtra("route")
        val explicitAction = intent?.action
        val fromHomeLauncher = intent?.getBooleanExtra("from_home", false) == true
        val hasExplicitSection = explicitRoute != null ||
            fromHomeLauncher ||
            explicitAction == "com.glassos.action.OPEN_WALLPAPERS" ||
            explicitAction == "com.glassos.action.OPEN_SETTINGS"

        c.permissionManager.refresh()
        val isAlreadyDefaultHome = c.permissionManager.state.value.isDefaultLauncher

        // Only auto-open the iOS Home Screen when not yet Default Home and opened cleanly for preview;
        // once Silence iOS 18 IS Default Home, tapping the app icon opens the Customization Hub instead of looping.
        if (c.settingsStore.snapshot.value.onboardingCompleted && !hasExplicitSection && !isAlreadyDefaultHome) {
            startActivity(Intent(this, LauncherActivity::class.java))
            finish()
            return
        }

        val settingsViewModel = SettingsViewModel(
            context = applicationContext,
            settingsStore = c.settingsStore,
            glassEngine = c.glassEngine,
            iconEngine = c.iconEngine,
            shortcutPinner = c.shortcutPinner,
            permissionManager = c.permissionManager,
            themeRepository = c.themeRepository,
            themeExporter = c.themeExporter,
            homeDao = c.database.homeDao(),
            iconOverrideDao = c.database.iconOverrideDao()
        )

        val initialTab = when {
            explicitAction == "com.glassos.action.OPEN_WALLPAPERS" ||
                explicitRoute == "wallpapers" -> 0
            explicitRoute == "themes" -> 1
            explicitRoute == "vault" -> 2
            explicitAction == "com.glassos.action.OPEN_SETTINGS" ||
                explicitRoute != null -> 3
            else -> 0
        }

        val initialCategory = when (explicitRoute) {
            "appearance" -> SettingsCategory.APPEARANCE
            "home" -> SettingsCategory.HOME
            "icons" -> SettingsCategory.ICONS
            "control_center" -> SettingsCategory.CONTROL_CENTER
            "accessibility" -> SettingsCategory.ACCESSIBILITY
            "permissions" -> SettingsCategory.PERMISSIONS
            "themes" -> SettingsCategory.THEMES
            else -> null
        }

        setContent {
            val snapshot by c.settingsStore.snapshot.collectAsStateWithLifecycle()
            val hubApps by settingsViewModel.installedApps.collectAsStateWithLifecycle()
            val hubIcons by settingsViewModel.appIconPreviews.collectAsStateWithLifecycle()
            var activeTab by remember { mutableIntStateOf(initialTab) }
            var showLockStudio by remember { mutableStateOf(explicitRoute == "studio") }

            BackHandler(enabled = showLockStudio) {
                showLockStudio = false
            }

            LifecycleResumeEffect(Unit) {
                LiquidGlassVolumeHudState.isInAppHostActive = true
                Perf.startWindowFrameTracking()
                c.permissionManager.refresh()
                onPauseOrDispose {
                    LiquidGlassVolumeHudState.isInAppHostActive = false
                    c.glassEngine.stopSensors()
                    Perf.stopWindowFrameTracking()
                }
            }

            LaunchedEffect(Unit) {
                c.glassEngine.backdropCache.refreshFromSystemOrFallback()
                c.permissionManager.refresh()
            }

            LaunchedEffect(snapshot.backgroundOverlayEnabled) {
                val svc = Intent(this@MainActivity, OverlayService::class.java)
                if (snapshot.backgroundOverlayEnabled && Settings.canDrawOverlays(this@MainActivity)) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        runCatching { startForegroundService(svc) }
                    } else {
                        runCatching { startService(svc) }
                    }
                } else {
                    runCatching { stopService(svc) }
                }
            }

            GlassThemeProvider(snapshot = snapshot, engine = c.glassEngine) {
                if (!snapshot.onboardingCompleted) {
                    OnboardingScreen(
                        permissionManager = c.permissionManager,
                        settingsStore = c.settingsStore,
                        onCompleted = {
                            startActivity(Intent(this@MainActivity, LauncherActivity::class.java))
                            finish()
                        }
                    )
                } else {
                    val textStyles = LocalGlassTextStyles.current
                    val isDark = LocalIsDarkTheme.current
                    val bgGradient = if (isDark) {
                        listOf(Color(0xFF040406), Color(0xFF0B0C10), Color(0xFF14151C))
                    } else {
                        listOf(Color(0xFF1B1C22), Color(0xFF282A34), Color(0xFF1D1E26))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(bgGradient))
                            .statusBarsPadding()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Clean, minimal top header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (showLockStudio) {
                                        Box(
                                            modifier = Modifier
                                                .glassPressScale()
                                                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THIN)
                                                .clickable { showLockStudio = false }
                                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Back",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (showLockStudio) stringResource(R.string.nav_studio) else stringResource(R.string.app_name),
                                        color = Color.White,
                                        style = textStyles.headline
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .glassPressScale()
                                            .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THIN)
                                            .clickable {
                                                val next = if (isDark) ThemeMode.LIGHT else ThemeMode.DARK
                                                c.settingsStore.update { it.copy(themeMode = next) }
                                            }
                                            .testTag("hub_dark_mode_toggle")
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                            contentDescription = "Toggle Dark Mode",
                                            tint = if (isDark) snapshot.effectiveAccentColor() else Color(0xFFFFD60A),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    Row(
                                        modifier = Modifier
                                            .glassPressScale()
                                            .liquidGlass(
                                                cornerRadius = GlassRadii.xlarge,
                                                tintLevel = GlassTintLevel.REGULAR,
                                                accentTint = snapshot.effectiveAccentColor()
                                            )
                                            .clickable {
                                                launchGlassActivity(Intent(this@MainActivity, LauncherActivity::class.java))
                                            }
                                            .testTag("launch_glass_home_button")
                                            .padding(horizontal = 14.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Home, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Home", color = Color.White, style = textStyles.caption1)
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                if (showLockStudio) {
                                    LockScreenStudioScreen(
                                        wallpaperRepository = c.wallpaperRepository,
                                        wallpaperApplier = c.wallpaperApplier,
                                        settingsStore = c.settingsStore
                                    )
                                } else {
                                    AnimatedContent(
                                        targetState = activeTab,
                                        transitionSpec = {
                                            val forward = targetState >= initialState
                                            (slideInHorizontally(tween(220)) { w -> if (forward) w / 6 else -w / 6 } +
                                                fadeIn(tween(200)) +
                                                scaleIn(initialScale = 0.98f, animationSpec = tween(200))) togetherWith
                                                (slideOutHorizontally(tween(160)) { w -> if (forward) -w / 6 else w / 6 } +
                                                    fadeOut(tween(140)))
                                        },
                                        label = "hub_tab_transition"
                                    ) { tab ->
                                        when (tab) {
                                            0 -> WallpaperHubScreen(
                                                repository = c.wallpaperRepository,
                                                applier = c.wallpaperApplier,
                                                settingsStore = c.settingsStore
                                            )
                                            1 -> SettingsScreen(
                                                viewModel = settingsViewModel,
                                                initialCategory = SettingsCategory.THEMES,
                                                onOpenVault = { activeTab = 2 },
                                                onOpenLockStudio = { showLockStudio = true }
                                            )
                                            2 -> VaultScreen(
                                                settingsStore = c.settingsStore,
                                                vaultRepository = c.vaultRepository,
                                                installedApps = hubApps,
                                                iconPreviews = hubIcons,
                                                onLaunchHiddenApp = { appInfo ->
                                                    val launchIntent = packageManager.getLaunchIntentForPackage(appInfo.packageName)
                                                    if (launchIntent != null) {
                                                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        launchGlassActivity(launchIntent)
                                                    }
                                                }
                                            )
                                            else -> SettingsScreen(
                                                viewModel = settingsViewModel,
                                                initialCategory = initialCategory,
                                                onOpenVault = { activeTab = 2 },
                                                onOpenLockStudio = { showLockStudio = true }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Clean 4-Tab Floating Glass Bottom Bar
                        if (!showLockStudio) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .liquidGlass(cornerRadius = GlassRadii.dock, tintLevel = GlassTintLevel.REGULAR, useLiveBlur = false)
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HubNavItem(
                                    icon = Icons.Rounded.Wallpaper,
                                    label = stringResource(R.string.nav_wallpapers),
                                    selected = activeTab == 0,
                                    accent = snapshot.effectiveAccentColor(),
                                    onClick = { activeTab = 0 }
                                )
                                HubNavItem(
                                    icon = Icons.Rounded.Palette,
                                    label = stringResource(R.string.nav_themes),
                                    selected = activeTab == 1,
                                    accent = snapshot.effectiveAccentColor(),
                                    onClick = { activeTab = 1 }
                                )
                                HubNavItem(
                                    icon = Icons.Rounded.Lock,
                                    label = stringResource(R.string.nav_vault),
                                    selected = activeTab == 2,
                                    accent = snapshot.effectiveAccentColor(),
                                    onClick = { activeTab = 2 }
                                )
                                HubNavItem(
                                    icon = Icons.Rounded.Settings,
                                    label = stringResource(R.string.nav_settings),
                                    selected = activeTab == 3,
                                    accent = snapshot.effectiveAccentColor(),
                                    onClick = { activeTab = 3 }
                                )
                            }
                        }

                        LiquidGlassVolumeBarOverlay(alignRightSide = true)
                    }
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

@Composable
private fun HubNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "nav_icon_scale"
    )
    val itemTint by animateColorAsState(
        targetValue = if (selected) accent else Color.White.copy(alpha = 0.72f),
        animationSpec = tween(200),
        label = "nav_item_tint"
    )
    val pillBg by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(200),
        label = "nav_pill_bg"
    )

    Column(
        modifier = Modifier
            .glassPressScale()
            .clip(RoundedCornerShape(18.dp))
            .background(pillBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = itemTint,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
        Text(
            text = label,
            color = itemTint,
            style = textStyles.caption2
        )
    }
}
