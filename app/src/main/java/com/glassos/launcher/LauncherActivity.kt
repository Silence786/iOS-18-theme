package com.glassos.launcher

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glassos.GlassApp
import com.glassos.access.GlassAccessibilityService
import com.glassos.glass.GlassThemeProvider
import com.glassos.overlay.GlassNotificationListenerService
import com.glassos.overlay.NotificationShadeOverlay
import com.glassos.overlay.OverlayService

class LauncherActivity : AppCompatActivity() {

    private lateinit var viewModel: LauncherViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val app = application as GlassApp
        val c = app.container
        val safeMode = c.settingsStore.recordLauncherStartAndCheckSafeMode()

        viewModel = LauncherViewModel(
            context = applicationContext,
            homeDao = c.database.homeDao(),
            settingsStore = c.settingsStore,
            iconEngine = c.iconEngine,
            shortcutPinner = c.shortcutPinner
        )

        setContent {
            val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
            val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
            val iconBitmaps by viewModel.iconBitmaps.collectAsStateWithLifecycle()
            val homeItems by viewModel.homeItems.collectAsStateWithLifecycle()
            val folders by viewModel.folders.collectAsStateWithLifecycle()
            val pages by viewModel.pages.collectAsStateWithLifecycle()
            val hiddenApps by viewModel.hiddenApps.collectAsStateWithLifecycle()
            val lockedApps by viewModel.lockedApps.collectAsStateWithLifecycle()
            val weather by viewModel.weatherState.collectAsStateWithLifecycle()
            val notes by viewModel.notesText.collectAsStateWithLifecycle()
            val isEditMode by viewModel.isEditMode.collectAsStateWithLifecycle()
            val openFolderId by viewModel.openFolderId.collectAsStateWithLifecycle()
            val isSearchOpen by viewModel.isSearchOpen.collectAsStateWithLifecycle()
            val isShadeOpen by viewModel.isNotificationShadeOpen.collectAsStateWithLifecycle()
            val isWidgetGalleryOpen by viewModel.isWidgetGalleryOpen.collectAsStateWithLifecycle()
            val isPageOverviewOpen by viewModel.isPageOverviewOpen.collectAsStateWithLifecycle()
            val quickActionItem by viewModel.quickActionItem.collectAsStateWithLifecycle()
            val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
            val notificationCounts by GlassNotificationListenerService.badgeCounts.collectAsStateWithLifecycle()
            val notifications by GlassNotificationListenerService.notifications.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                c.settingsStore.markLauncherHealthy()
                c.glassEngine.backdropCache.refreshFromSystemOrFallback()
            }

            BackHandler(
                enabled = isEditMode || openFolderId != null || isSearchOpen || isShadeOpen || isWidgetGalleryOpen || isPageOverviewOpen || quickActionItem != null
            ) {
                when {
                    quickActionItem != null -> viewModel.setQuickActionItem(null)
                    isSearchOpen -> viewModel.setSearchOpen(false)
                    isShadeOpen -> viewModel.setNotificationShadeOpen(false)
                    isWidgetGalleryOpen -> viewModel.setWidgetGalleryOpen(false)
                    isPageOverviewOpen -> viewModel.setPageOverviewOpen(false)
                    openFolderId != null -> viewModel.openFolder(null)
                    isEditMode -> viewModel.setEditMode(false)
                }
            }

            GlassThemeProvider(snapshot = snapshot, engine = c.glassEngine) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HomeScreen(
                        pages = pages,
                        homeItems = homeItems,
                        folders = folders,
                        installedApps = installedApps,
                        iconBitmaps = iconBitmaps,
                        hiddenApps = hiddenApps,
                        lockedApps = lockedApps,
                        notificationCounts = notificationCounts,
                        weatherState = weather,
                        notesText = notes,
                        isEditMode = isEditMode,
                        openFolderId = openFolderId,
                        isSearchOpen = isSearchOpen,
                        isWidgetGalleryOpen = isWidgetGalleryOpen,
                        isPageOverviewOpen = isPageOverviewOpen,
                        quickActionItem = quickActionItem,
                        recentSearches = recentSearches,
                        onNotesChange = { c.settingsStore.updateNotesWidget(it) },
                        onLaunchApp = { appInfo ->
                            viewModel.launchApp(appInfo.packageName, appInfo.className, appInfo.userHandle)
                        },
                        onLaunchHomeItem = { item ->
                            viewModel.launchApp(item.packageName, item.className)
                        },
                        onSetEditMode = viewModel::setEditMode,
                        onOpenFolder = viewModel::openFolder,
                        onRenameFolder = viewModel::renameFolder,
                        onMoveOutFolder = viewModel::moveOutOfFolder,
                        onRemoveHomeItem = viewModel::removeItemFromHome,
                        onSetSearchOpen = viewModel::setSearchOpen,
                        onSetWidgetGalleryOpen = viewModel::setWidgetGalleryOpen,
                        onSetPageOverviewOpen = viewModel::setPageOverviewOpen,
                        onSetQuickActionItem = viewModel::setQuickActionItem,
                        onAddBuiltInWidget = viewModel::addBuiltInWidget,
                        onTogglePageVisibility = viewModel::togglePageVisibility,
                        onAddPage = viewModel::addPage,
                        onOpenControlCenter = {
                            if (android.provider.Settings.canDrawOverlays(this@LauncherActivity)) {
                                startService(
                                    Intent(this@LauncherActivity, OverlayService::class.java).apply {
                                        action = OverlayService.ACTION_SHOW_CONTROL_CENTER
                                    }
                                )
                            } else {
                                Toast.makeText(
                                    this@LauncherActivity,
                                    "Grant Overlay permission in GlassOS Settings to open Control Center",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onOpenNotificationShade = { viewModel.setNotificationShadeOpen(true) },
                        onDoubleTapLock = {
                            if (!GlassAccessibilityService.triggerLockScreen()) {
                                Toast.makeText(
                                    this@LauncherActivity,
                                    "Enable GlassOS Accessibility Service to lock screen on double-tap",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onAddRecentSearch = c.settingsStore::addRecentSearch,
                        onClearRecentSearches = c.settingsStore::clearRecentSearches,
                        onOpenAppInfo = viewModel::openAppInfo,
                        onRequestUninstall = viewModel::requestUninstall,
                        onShareApp = viewModel::shareApp,
                        onPinGlassShortcut = viewModel::pinGlassShortcutToOtherLauncher,
                        onLaunchShortcut = viewModel::launchShortcut,
                        getAppShortcuts = viewModel::getAppShortcuts
                    )

                    if (isShadeOpen) {
                        NotificationShadeOverlay(
                            notifications = notifications,
                            onDismiss = { viewModel.setNotificationShadeOpen(false) },
                            onDismissNotification = { key ->
                                GlassNotificationListenerService.dismissNotification(key)
                            }
                        )
                    }

                    if (safeMode) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .background(Color(0xCCFF453A))
                                .clickable { c.settingsStore.markLauncherHealthy() }
                                .padding(12.dp)
                        ) {
                            Text(
                                "Safe Mode active after repeated restarts. Glass effects lowered. Tap to dismiss.",
                                color = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { viewModel.appWidgetHost.startListening() }
    }

    override fun onStop() {
        super.onStop()
        runCatching { viewModel.appWidgetHost.stopListening() }
    }
}
