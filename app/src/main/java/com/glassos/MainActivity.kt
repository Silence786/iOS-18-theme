package com.glassos

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.glassos.overlay.LockScreenStudioScreen
import com.glassos.overlay.OverlayService
import com.glassos.settings.SettingsCategory
import com.glassos.settings.SettingsScreen
import com.glassos.settings.SettingsViewModel
import com.glassos.wallpaper.WallpaperHubScreen

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as GlassApp
        val c = app.container

        val explicitRoute = intent?.getStringExtra("route")
        val explicitAction = intent?.action
        val hasExplicitSection = explicitRoute != null ||
            explicitAction == "com.glassos.action.OPEN_WALLPAPERS" ||
            explicitAction == "com.glassos.action.OPEN_SETTINGS"

        // If GlassOS 18 is already onboarded and opened cleanly from app drawer, go straight to the iOS 18 Home Launcher!
        if (c.settingsStore.snapshot.value.onboardingCompleted && !hasExplicitSection) {
            c.permissionManager.refresh()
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
            homeDao = c.database.homeDao()
        )

        val initialTab = when {
            explicitAction == "com.glassos.action.OPEN_WALLPAPERS" ||
                explicitRoute == "wallpapers" -> 0
            explicitRoute == "themes" -> 2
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
            val permState by c.permissionManager.state.collectAsStateWithLifecycle()
            var activeTab by remember { mutableIntStateOf(initialTab) }

            val roleLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {
                c.permissionManager.refresh()
            }

            LifecycleResumeEffect(Unit) {
                c.permissionManager.refresh()
                onPauseOrDispose { }
            }

            LaunchedEffect(Unit) {
                c.glassEngine.backdropCache.refreshFromSystemOrFallback()
                c.permissionManager.refresh()
                if (Settings.canDrawOverlays(this@MainActivity)) {
                    val svc = Intent(this@MainActivity, OverlayService::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        runCatching { startForegroundService(svc) }
                    } else {
                        runCatching { startService(svc) }
                    }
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
                        listOf(Color(0xFF02040A), Color(0xFF070C18), Color(0xFF100A1C))
                    } else {
                        listOf(Color(0xFF10224A), Color(0xFF1A3A76), Color(0xFF2B225E))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(bgGradient))
                            .statusBarsPadding()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Top Bar: Silence branding + Dark Mode Toggle + Apply Default Launcher + Launch Home Pill
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.developed_by_silence),
                                    color = Color.White.copy(alpha = 0.70f),
                                    style = textStyles.caption2
                                )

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

                                    AnimatedVisibility(visible = !permState.isDefaultLauncher) {
                                        Row(
                                            modifier = Modifier
                                                .glassPressScale()
                                                .liquidGlass(
                                                    cornerRadius = GlassRadii.xlarge,
                                                    tintLevel = GlassTintLevel.THICK,
                                                    accentTint = snapshot.effectiveAccentColor()
                                                )
                                                .clickable {
                                                    runCatching {
                                                        roleLauncher.launch(c.permissionManager.buildDefaultLauncherIntent())
                                                    }.onFailure {
                                                        runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Set Default Home", color = Color.White, style = textStyles.caption1)
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .glassPressScale()
                                            .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THIN)
                                            .clickable {
                                                startActivity(Intent(this@MainActivity, LauncherActivity::class.java))
                                            }
                                            .testTag("launch_glass_home_button")
                                            .padding(horizontal = 14.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Home, contentDescription = null, tint = snapshot.effectiveAccentColor(), modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Home", color = Color.White, style = textStyles.caption1)
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                when (activeTab) {
                                    0 -> WallpaperHubScreen(
                                        repository = c.wallpaperRepository,
                                        applier = c.wallpaperApplier,
                                        settingsStore = c.settingsStore
                                    )
                                    1 -> LockScreenStudioScreen(
                                        wallpaperRepository = c.wallpaperRepository,
                                        wallpaperApplier = c.wallpaperApplier,
                                        settingsStore = c.settingsStore
                                    )
                                    2 -> SettingsScreen(
                                        viewModel = settingsViewModel,
                                        initialCategory = SettingsCategory.THEMES
                                    )
                                    else -> SettingsScreen(
                                        viewModel = settingsViewModel,
                                        initialCategory = initialCategory
                                    )
                                }
                            }
                        }

                        // Floating Glass Bottom Navigation Bar
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .liquidGlass(cornerRadius = GlassRadii.dock, tintLevel = GlassTintLevel.REGULAR)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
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
                                icon = Icons.Rounded.LockClock,
                                label = stringResource(R.string.nav_studio),
                                selected = activeTab == 1,
                                accent = snapshot.effectiveAccentColor(),
                                onClick = { activeTab = 1 }
                            )
                            HubNavItem(
                                icon = Icons.Rounded.Palette,
                                label = stringResource(R.string.nav_themes),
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
                }
            }
        }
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
    Column(
        modifier = Modifier
            .glassPressScale()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) accent else Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            color = if (selected) accent else Color.White.copy(alpha = 0.7f),
            style = textStyles.caption2
        )
    }
}
