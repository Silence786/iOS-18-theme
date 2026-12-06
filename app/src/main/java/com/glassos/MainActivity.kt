package com.glassos

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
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
import androidx.compose.material.icons.rounded.Home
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.glassos.access.OnboardingScreen
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassThemeProvider
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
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
            intent?.action == "com.glassos.action.OPEN_WALLPAPERS" ||
                intent?.getStringExtra("route") == "wallpapers" -> 0
            intent?.getStringExtra("route") == "themes" -> 2
            intent?.action == "com.glassos.action.OPEN_SETTINGS" ||
                intent?.getStringExtra("route") != null -> 3
            else -> 0
        }

        val initialCategory = when (intent?.getStringExtra("route")) {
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
            var activeTab by remember { mutableIntStateOf(initialTab) } // 0 Wallpapers, 1 Lock Studio, 2 Themes, 3 Settings

            LaunchedEffect(Unit) {
                c.glassEngine.backdropCache.refreshFromSystemOrFallback()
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
                        }
                    )
                } else {
                    val textStyles = LocalGlassTextStyles.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF060A18),
                                        Color(0xFF0F1F44),
                                        Color(0xFF1F1238)
                                    )
                                )
                            )
                            .statusBarsPadding()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Top Launch Home Pill
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Row(
                                    modifier = Modifier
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
                                    Text("Open Launcher", color = Color.White, style = textStyles.caption1)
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
                                        wallpaperApplier = c.wallpaperApplier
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
