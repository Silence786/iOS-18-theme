package com.glassos.launcher

import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glassos.GlassApp
import com.glassos.access.GlassAccessibilityService
import com.glassos.glass.BlurredBackdropLayer
import com.glassos.glass.GlassMotion
import com.glassos.glass.GlassThemeProvider
import com.glassos.overlay.ControlCenterOverlay
import com.glassos.overlay.GlassNotificationListenerService
import com.glassos.overlay.LiquidGlassVolumeBarOverlay
import com.glassos.overlay.LiquidGlassVolumeHudState
import com.glassos.overlay.NotificationShadeOverlay
import com.glassos.overlay.OverlayService
import com.glassos.util.Perf
import com.glassos.util.launchGlassActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class LauncherActivity : AppCompatActivity() {

    private lateinit var viewModel: LauncherViewModel
    private val isLaunchingApp = mutableStateOf(false)
    private val isReturningFromApp = mutableStateOf(false)
    private var leftToExternalScreen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        Perf.requestPeakRefreshRate(window)

        val app = application as GlassApp
        val c = app.container
        val safeMode = c.settingsStore.recordLauncherStartAndCheckSafeMode()

        viewModel = LauncherViewModel(
            context = applicationContext,
            homeDao = c.database.homeDao(),
            iconOverrideDao = c.database.iconOverrideDao(),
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
            val editingAppItem by viewModel.editingAppItem.collectAsStateWithLifecycle()
            val resizingFolderItemId by viewModel.resizingFolderItemId.collectAsStateWithLifecycle()
            val editingFolderId by viewModel.editingFolderId.collectAsStateWithLifecycle()
            val showCustomizeSheet by viewModel.showCustomizeSheet.collectAsStateWithLifecycle()
            val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
            val notificationCounts by GlassNotificationListenerService.badgeCounts.collectAsStateWithLifecycle()
            val notifications by GlassNotificationListenerService.notifications.collectAsStateWithLifecycle()
            val permState by c.permissionManager.state.collectAsStateWithLifecycle()
            val ccTiles by c.settingsStore.ccTiles.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()

            var isControlCenterOpen by remember { mutableStateOf(false) }

            val roleLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {
                c.permissionManager.refresh()
            }

            LifecycleResumeEffect(Unit) {
                isLaunchingApp.value = false
                LiquidGlassVolumeHudState.isInAppHostActive = true
                Perf.startWindowFrameTracking()
                c.permissionManager.refresh()
                onPauseOrDispose {
                    LiquidGlassVolumeHudState.isInAppHostActive = false
                    Perf.stopWindowFrameTracking()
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
                c.settingsStore.markLauncherHealthy()
                c.glassEngine.backdropCache.refreshFromSystemOrFallback()
                c.permissionManager.refresh()
                if (Settings.canDrawOverlays(this@LauncherActivity)) {
                    val svc = Intent(this@LauncherActivity, OverlayService::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        runCatching { startForegroundService(svc) }
                    } else {
                        runCatching { startService(svc) }
                    }
                }
            }

            BackHandler(
                enabled = isEditMode || openFolderId != null || isSearchOpen || isShadeOpen ||
                    isControlCenterOpen || isWidgetGalleryOpen || isPageOverviewOpen ||
                    quickActionItem != null || editingAppItem != null ||
                    resizingFolderItemId != null || editingFolderId != null || showCustomizeSheet
            ) {
                when {
                    isControlCenterOpen -> isControlCenterOpen = false
                    editingFolderId != null -> viewModel.setEditingFolderId(null)
                    resizingFolderItemId != null -> viewModel.setResizingFolderItemId(null)
                    editingAppItem != null -> viewModel.setEditingAppItem(null)
                    showCustomizeSheet -> viewModel.setShowCustomizeSheet(false)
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
                val overlayActive = isControlCenterOpen || isShadeOpen || quickActionItem != null
                val launchAnim by isLaunchingApp
                val returnAnim by isReturningFromApp
                val homeScale by animateFloatAsState(
                    targetValue = when {
                        launchAnim -> 0.93f
                        returnAnim -> 1.035f
                        isControlCenterOpen || isShadeOpen -> 0.94f
                        quickActionItem != null -> 0.96f
                        else -> 1f
                    },
                    animationSpec = GlassMotion.smooth(snapshot.reduceMotion),
                    label = "home_scale"
                )
                val overlayScrimAlpha by animateFloatAsState(
                    targetValue = when {
                        isControlCenterOpen || isShadeOpen -> 0.95f
                        quickActionItem != null -> 0.86f
                        else -> 0f
                    },
                    animationSpec = tween(if (snapshot.reduceMotion) 80 else 190),
                    label = "overlay_blur_alpha"
                )
                val homeContentAlpha by animateFloatAsState(
                    targetValue = if (launchAnim) 0.78f else 1f,
                    animationSpec = tween(140),
                    label = "home_content_alpha"
                )

                LaunchedEffect(returnAnim) {
                    if (returnAnim) {
                        delay(110L)
                        isReturningFromApp.value = false
                    }
                }

                // Opaque Obsidian base + full-bleed 1.0x scale wallpaper outside homeModifier so
                // scaling Home / opening Control Center / launching apps NEVER reveals the stock launcher underneath!
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF050507))
                ) {
                    BlurredBackdropLayer(
                        heavyBlur = false,
                        scrimAlpha = 0.08f,
                        extraBlurDp = 0.dp
                    )

                    if (overlayScrimAlpha > 0.01f && !snapshot.reduceTransparency) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = overlayScrimAlpha }
                        ) {
                            BlurredBackdropLayer(
                                heavyBlur = true,
                                scrimAlpha = 0.34f,
                                extraBlurDp = 24.dp
                            )
                        }
                    }

                    val homeModifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = homeScale
                            scaleY = homeScale
                            alpha = homeContentAlpha
                        }

                    Box(modifier = homeModifier) {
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
                            isDefaultLauncher = permState.isDefaultLauncher,
                            openFolderId = openFolderId,
                            isSearchOpen = isSearchOpen,
                            isWidgetGalleryOpen = isWidgetGalleryOpen,
                            isPageOverviewOpen = isPageOverviewOpen,
                            quickActionItem = quickActionItem,
                            editingAppItem = editingAppItem,
                            resizingFolderItemId = resizingFolderItemId,
                            editingFolderId = editingFolderId,
                            showCustomizeSheet = showCustomizeSheet,
                            recentSearches = recentSearches,
                            onNotesChange = { c.settingsStore.updateNotesWidget(it) },
                            onLaunchApp = { appInfo, rect ->
                                if (appInfo.packageName == packageName) {
                                    launchGlassActivity(
                                        Intent(this@LauncherActivity, com.glassos.MainActivity::class.java).apply {
                                            putExtra("from_home", true)
                                            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                        }
                                    )
                                } else {
                                    scope.launch {
                                        isLaunchingApp.value = true
                                        delay(75L)
                                        viewModel.launchApp(
                                            appInfo.packageName,
                                            appInfo.className,
                                            appInfo.userHandle,
                                            rect,
                                            window.decorView
                                        )
                                        delay(380L)
                                        isLaunchingApp.value = false
                                    }
                                }
                            },
                            onLaunchHomeItem = { item, rect ->
                                if (item.packageName == packageName) {
                                    launchGlassActivity(
                                        Intent(this@LauncherActivity, com.glassos.MainActivity::class.java).apply {
                                            putExtra("from_home", true)
                                            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                        }
                                    )
                                } else {
                                    scope.launch {
                                        isLaunchingApp.value = true
                                        delay(75L)
                                        viewModel.launchApp(
                                            item.packageName,
                                            item.className,
                                            sourceBounds = rect,
                                            hostView = window.decorView
                                        )
                                        delay(380L)
                                        isLaunchingApp.value = false
                                    }
                                }
                            },
                            onRequestSetDefaultLauncher = {
                                runCatching { roleLauncher.launch(c.permissionManager.buildDefaultLauncherIntent()) }
                                    .onFailure {
                                        runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                                    }
                            },
                            onSetEditMode = viewModel::setEditMode,
                            onOpenFolder = viewModel::openFolder,
                            onRenameFolder = viewModel::renameFolder,
                            onUpdateFolderAppearance = viewModel::updateFolderAppearance,
                            onResizeFolderItem = viewModel::resizeFolderItem,
                            onUngroupFolder = viewModel::ungroupFolder,
                            onMoveOutFolder = viewModel::moveOutOfFolder,
                            onRemoveHomeItem = viewModel::removeItemFromHome,
                            onSwapItems = viewModel::swapOrMoveItems,
                            onReorderOrMoveItem = viewModel::reorderOrMoveItem,
                            onMoveItemToPageEnd = viewModel::moveItemToPageEnd,
                            onMoveItemToCell = viewModel::moveItemToCell,
                            onAddAppFromLibraryToHome = viewModel::addAppFromLibraryToHome,
                            onApplyGridPreset = { cols, rows ->
                                val safeCols = cols.coerceIn(3, 6)
                                val safeRows = rows.coerceIn(4, 8)
                                c.settingsStore.update { it.copy(gridColumns = safeCols, gridRows = safeRows) }
                                viewModel.reflowHomeGrid(safeCols, safeRows)
                            },
                            onAddToFolder = viewModel::addItemToFolder,
                            onCreateFolder = viewModel::createFolderFromDrop,
                            onUpdateAppearance = c.settingsStore::update,
                            onSetSearchOpen = viewModel::setSearchOpen,
                            onSetWidgetGalleryOpen = viewModel::setWidgetGalleryOpen,
                            onSetPageOverviewOpen = viewModel::setPageOverviewOpen,
                            onSetQuickActionItem = viewModel::setQuickActionItem,
                            onSetEditingAppItem = viewModel::setEditingAppItem,
                            onSetResizingFolderItemId = viewModel::setResizingFolderItemId,
                            onSetEditingFolderId = viewModel::setEditingFolderId,
                            onSetShowCustomizeSheet = viewModel::setShowCustomizeSheet,
                            onAddBuiltInWidget = viewModel::addBuiltInWidget,
                            onTogglePageVisibility = viewModel::togglePageVisibility,
                            onAddPage = viewModel::addPage,
                            onOpenControlCenter = {
                                // Always open smooth in-launcher Control Center with live background blur!
                                isControlCenterOpen = true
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
                            getAppShortcuts = viewModel::getAppShortcuts,
                            onCustomizeAppItem = viewModel::updateAppCustomAppearance,
                            renderQuickActionOverlayInternally = false
                        )
                    }

                    AnimatedVisibility(
                        visible = quickActionItem != null,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(130))
                    ) {
                        val qaItem = quickActionItem
                        if (qaItem != null) {
                            val isFolder = qaItem.type == "FOLDER"
                            val folderEntity = if (isFolder) {
                                qaItem.parentFolderId?.let { id -> folders.find { it.id == id } }
                            } else null
                            val folderItems = if (folderEntity != null) {
                                homeItems.filter { it.type != "FOLDER" && it.parentFolderId == folderEntity.id }
                            } else emptyList()
                            val app = if (!isFolder) installedApps.find { it.packageName == qaItem.packageName } else null
                            val label = folderEntity?.title ?: qaItem.labelOverride ?: app?.label ?: qaItem.packageName
                            QuickActionSpotlightOverlay(
                                item = qaItem,
                                displayLabel = label,
                                iconBitmap = if (isFolder) null else iconBitmaps["${qaItem.packageName}/${qaItem.className}"],
                                shortcuts = if (isFolder) emptyList() else viewModel.getAppShortcuts(qaItem.packageName),
                                useInternalBlurBackdrop = Build.VERSION.SDK_INT < Build.VERSION_CODES.S,
                                folder = folderEntity,
                                folderItems = folderItems,
                                iconBitmaps = iconBitmaps,
                                onLaunchApp = {
                                    viewModel.setQuickActionItem(null)
                                    if (folderEntity != null) {
                                        viewModel.openFolder(folderEntity.id)
                                    } else if (qaItem.packageName == packageName) {
                                        launchGlassActivity(
                                            Intent(this@LauncherActivity, com.glassos.MainActivity::class.java).apply {
                                                putExtra("from_home", true)
                                                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                            }
                                        )
                                    } else {
                                        viewModel.launchApp(qaItem.packageName, qaItem.className, hostView = window.decorView)
                                    }
                                },
                                onLaunchShortcut = { sc ->
                                    viewModel.launchShortcut(sc)
                                    viewModel.setQuickActionItem(null)
                                },
                                onRenameAndEditIcon = {
                                    viewModel.setEditingAppItem(qaItem)
                                    viewModel.setQuickActionItem(null)
                                },
                                onCustomizeFolderResize = {
                                    viewModel.setResizingFolderItemId(qaItem.id)
                                    viewModel.setQuickActionItem(null)
                                },
                                onEditFolderAppearance = {
                                    if (folderEntity != null) {
                                        viewModel.setEditingFolderId(folderEntity.id)
                                    }
                                    viewModel.setQuickActionItem(null)
                                },
                                onUngroupFolder = {
                                    viewModel.ungroupFolder(qaItem)
                                    viewModel.setQuickActionItem(null)
                                },
                                onEnterEditMode = {
                                    viewModel.setEditMode(true)
                                    viewModel.setQuickActionItem(null)
                                },
                                onOpenCustomize = {
                                    viewModel.setQuickActionItem(null)
                                    viewModel.setShowCustomizeSheet(true)
                                },
                                onPinGlassShortcut = {
                                    viewModel.pinGlassShortcutToOtherLauncher(qaItem, label)
                                    viewModel.setQuickActionItem(null)
                                },
                                onShareApp = {
                                    viewModel.shareApp(qaItem.packageName, label)
                                    viewModel.setQuickActionItem(null)
                                },
                                onOpenAppInfo = {
                                    viewModel.openAppInfo(qaItem.packageName)
                                    viewModel.setQuickActionItem(null)
                                },
                                onRemoveFromHome = {
                                    viewModel.removeItemFromHome(qaItem)
                                    viewModel.setQuickActionItem(null)
                                },
                                onUninstall = {
                                    viewModel.requestUninstall(qaItem.packageName)
                                    viewModel.setQuickActionItem(null)
                                },
                                onDismiss = { viewModel.setQuickActionItem(null) }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isControlCenterOpen,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(150))
                    ) {
                        ControlCenterOverlay(
                            activeTiles = ccTiles,
                            settingsStore = c.settingsStore,
                            useInternalBlurBackdrop = Build.VERSION.SDK_INT < Build.VERSION_CODES.S,
                            onClose = { isControlCenterOpen = false }
                        )
                    }

                    AnimatedVisibility(
                        visible = isShadeOpen,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(150))
                    ) {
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

    override fun onResume() {
        super.onResume()
        isLaunchingApp.value = false
        if (leftToExternalScreen) {
            leftToExternalScreen = false
            isReturningFromApp.value = true
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { viewModel.appWidgetHost.startListening() }
    }

    override fun onStop() {
        super.onStop()
        leftToExternalScreen = true
        runCatching { viewModel.appWidgetHost.stopListening() }
    }
}
