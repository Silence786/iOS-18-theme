package com.glassos.launcher

import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glassos.MainActivity
import com.glassos.data.FolderEntity
import com.glassos.data.HomeItemEntity
import com.glassos.data.PageEntity
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.liquidGlass
import com.glassos.util.Haptics
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    pages: List<PageEntity>,
    homeItems: List<HomeItemEntity>,
    folders: List<FolderEntity>,
    installedApps: List<InstalledApp>,
    iconBitmaps: Map<String, Bitmap>,
    hiddenApps: Set<String>,
    lockedApps: Set<String>,
    notificationCounts: Map<String, Int>,
    weatherState: WeatherState,
    notesText: String,
    isEditMode: Boolean,
    openFolderId: Long?,
    isSearchOpen: Boolean,
    isWidgetGalleryOpen: Boolean,
    isPageOverviewOpen: Boolean,
    quickActionItem: HomeItemEntity?,
    recentSearches: List<String>,
    onNotesChange: (String) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onLaunchHomeItem: (HomeItemEntity) -> Unit,
    onSetEditMode: (Boolean) -> Unit,
    onOpenFolder: (Long?) -> Unit,
    onRenameFolder: (FolderEntity, String) -> Unit,
    onMoveOutFolder: (HomeItemEntity) -> Unit,
    onRemoveHomeItem: (HomeItemEntity) -> Unit,
    onSetSearchOpen: (Boolean) -> Unit,
    onSetWidgetGalleryOpen: (Boolean) -> Unit,
    onSetPageOverviewOpen: (Boolean) -> Unit,
    onSetQuickActionItem: (HomeItemEntity?) -> Unit,
    onAddBuiltInWidget: (String, Int, Int, Int) -> Unit,
    onTogglePageVisibility: (PageEntity) -> Unit,
    onAddPage: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenNotificationShade: () -> Unit,
    onDoubleTapLock: () -> Unit,
    onAddRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onRequestUninstall: (String) -> Unit,
    onShareApp: (String, String) -> Unit,
    onPinGlassShortcut: (HomeItemEntity, String) -> Unit,
    onLaunchShortcut: (android.content.pm.ShortcutInfo) -> Unit,
    getAppShortcuts: (String) -> List<android.content.pm.ShortcutInfo>
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val visiblePages = pages.filter { !it.hidden }.ifEmpty { listOf(PageEntity(0)) }
    val totalPagerPages = visiblePages.size + if (snapshot.showAppLibrary) 1 else 0
    val pagerState = rememberPagerState(pageCount = { totalPagerPages })

    val dockItems = homeItems.filter { it.isDock }
    val gridItems = homeItems.filter { !it.isDock && it.parentFolderId == null }

    Box(modifier = Modifier.fillMaxSize()) {
        GestureDetectorHost(
            onSwipeDownLeft = {
                if (snapshot.swipeDownNotificationShade) onOpenNotificationShade()
            },
            onSwipeDownRight = onOpenControlCenter,
            onSwipeDownCenter = { onSetSearchOpen(true) },
            onSwipeUp = {
                scope.launch { pagerState.animateScrollToPage(0) }
            },
            onDoubleTapEmpty = {
                if (snapshot.doubleTapToLock) onDoubleTapLock()
            },
            onPinchIn = { onSetEditMode(true) },
            onLongPressEmpty = { onSetEditMode(!isEditMode) }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (isEditMode) {
                    EditModeTopBar(
                        onAddWidget = { onSetWidgetGalleryOpen(true) },
                        onDone = { onSetEditMode(false) }
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.ULTRA_THIN)
                                .clickable {
                                    context.startActivity(
                                        Intent(context, MainActivity::class.java).apply {
                                            putExtra("route", "wallpapers")
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Wallpaper, contentDescription = "Wallpaper Hub", tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("GlassOS", color = Color.White, style = textStyles.caption1)
                        }

                        Row(
                            modifier = Modifier
                                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.ULTRA_THIN)
                                .clickable {
                                    context.startActivity(
                                        Intent(context, MainActivity::class.java).apply {
                                            putExtra("route", "settings")
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                                .testTag("launcher_open_settings_pill")
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "GlassOS Settings", tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Customize", color = Color.White, style = textStyles.caption1)
                        }
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { pageIdx ->
                    if (snapshot.showAppLibrary && pageIdx == totalPagerPages - 1) {
                        AppLibraryScreen(
                            installedApps = installedApps,
                            hiddenPackages = hiddenApps,
                            lockedPackages = lockedApps,
                            iconBitmaps = iconBitmaps,
                            onLaunchApp = onLaunchApp
                        )
                    } else {
                        val pageNumber = visiblePages.getOrNull(pageIdx)?.pageIndex ?: 0
                        val itemsOnPage = gridItems.filter { it.pageIndex == pageNumber }
                        val foldersOnPage = folders.filter { it.pageIndex == pageNumber }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(snapshot.gridColumns.coerceIn(3, 6)),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(
                                items = itemsOnPage,
                                key = { it.id },
                                span = { item ->
                                    if (item.type == "WIDGET") {
                                        GridItemSpan(item.spanX.coerceIn(1, snapshot.gridColumns))
                                    } else {
                                        GridItemSpan(1)
                                    }
                                }
                            ) { item ->
                                val jiggle = rememberJiggleAngle(isEditMode, item.id.toInt())

                                when (item.type) {
                                    "WIDGET" -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height((item.spanY.coerceIn(2, 4) * 76).dp)
                                                .graphicsLayer { rotationZ = jiggle * 0.4f }
                                        ) {
                                            GlassBuiltInWidget(
                                                kind = item.widgetKind ?: "clock",
                                                weatherState = weatherState,
                                                notesText = notesText,
                                                onNotesChange = onNotesChange,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            if (isEditMode) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .padding(6.dp)
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFFE5E5EA))
                                                        .clickable { onRemoveHomeItem(item) },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Rounded.Close, contentDescription = "Remove widget", tint = Color.Black, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                    }

                                    "FOLDER" -> {
                                        val folder = foldersOnPage.find { it.id == item.parentFolderId }
                                        if (folder != null) {
                                            val folderItems = homeItems.filter { it.parentFolderId == folder.id }
                                            FolderMiniIcon(
                                                folder = folder,
                                                itemsInside = folderItems,
                                                iconBitmaps = iconBitmaps,
                                                onClick = { onOpenFolder(folder.id) },
                                                modifier = Modifier.graphicsLayer { rotationZ = jiggle }
                                            )
                                        }
                                    }

                                    else -> {
                                        val app = installedApps.find { it.packageName == item.packageName }
                                        val label = item.labelOverride ?: app?.label ?: item.packageName
                                        val bmp = iconBitmaps["${item.packageName}/${item.className}"]
                                        val badgeCount = notificationCounts[item.packageName] ?: 0
                                        val labelColor = when (snapshot.iconLabelColorMode) {
                                            "white" -> Color.White
                                            "black" -> Color(0xFF111113)
                                            else -> if (snapshot.dynamicWallpaperLuminance > 0.65f) Color(0xFF111113) else Color.White
                                        }

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer { rotationZ = jiggle }
                                                .combinedClickable(
                                                    onClick = {
                                                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                                        onLaunchHomeItem(item)
                                                    },
                                                    onLongClick = {
                                                        Haptics.perform(view, Haptics.Type.LONG_PRESS, snapshot.hapticStrength)
                                                        onSetQuickActionItem(item)
                                                    }
                                                ),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (bmp != null) {
                                                    Image(
                                                        bitmap = bmp.asImageBitmap(),
                                                        contentDescription = label,
                                                        modifier = Modifier.size((58f * snapshot.iconSizeScale).dp)
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .size((56f * snapshot.iconSizeScale).dp)
                                                            .clip(CircleShape)
                                                            .background(Color.White.copy(alpha = 0.22f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Rounded.Apps, contentDescription = label, tint = Color.White)
                                                    }
                                                }

                                                if (isEditMode) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopStart)
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xFFE5E5EA))
                                                            .clickable { onRemoveHomeItem(item) },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Rounded.Close, contentDescription = "Remove app", tint = Color.Black, modifier = Modifier.size(13.dp))
                                                    }
                                                } else if (snapshot.showNotificationDots && badgeCount > 0) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .size(18.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xFFFF453A)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (snapshot.showNotificationCount) {
                                                            Text(badgeCount.coerceAtMost(99).toString(), color = Color.White, style = textStyles.caption2)
                                                        }
                                                    }
                                                }
                                            }
                                            if (snapshot.showIconLabels) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = label,
                                                    color = labelColor,
                                                    style = textStyles.caption1,
                                                    maxLines = snapshot.iconLabelLines.coerceIn(1, 2),
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Page Indicator Pill + Spotlight Search Pill
                if (!snapshot.showAppLibrary || pagerState.currentPage < totalPagerPages - 1) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THIN)
                                .combinedClickable(
                                    onClick = { onSetSearchOpen(true) },
                                    onLongClick = { onSetPageOverviewOpen(true) }
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "Spotlight Search", tint = Color.White, modifier = Modifier.size(12.dp))
                            for (i in 0 until visiblePages.size) {
                                Box(
                                    modifier = Modifier
                                        .size(if (i == pagerState.currentPage) 7.dp else 5.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = if (i == pagerState.currentPage) 0.95f else 0.4f))
                                )
                            }
                        }
                    }
                }

                // Floating Glass Dock
                Dock(
                    dockItems = dockItems,
                    installedApps = installedApps,
                    iconBitmaps = iconBitmaps,
                    isEditMode = isEditMode,
                    notificationCounts = notificationCounts,
                    onAppClick = onLaunchHomeItem,
                    onAppLongClick = { onSetQuickActionItem(it) },
                    onRemoveClick = onRemoveHomeItem
                )
            }
        }

        // Open Folder Modal
        val activeFolder = openFolderId?.let { id -> folders.find { it.id == id } }
        if (activeFolder != null) {
            FolderOverlayModal(
                folder = activeFolder,
                itemsInside = homeItems.filter { it.parentFolderId == activeFolder.id },
                installedApps = installedApps,
                iconBitmaps = iconBitmaps,
                isEditMode = isEditMode,
                onRename = { onRenameFolder(activeFolder, it) },
                onLaunchItem = onLaunchHomeItem,
                onMoveOutToHome = onMoveOutFolder,
                onDismiss = { onOpenFolder(null) }
            )
        }

        // Quick Action Menu (iOS 3D-touch / Haptic Touch glass menu)
        if (quickActionItem != null) {
            val app = installedApps.find { it.packageName == quickActionItem.packageName }
            val label = app?.label ?: quickActionItem.packageName
            val shortcuts = getAppShortcuts(quickActionItem.packageName)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { onSetQuickActionItem(null) },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(270.dp)
                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK)
                        .clickable(enabled = false) {}
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = label,
                        color = Color.White,
                        style = textStyles.headline,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                        shortcuts.take(3).forEach { sc ->
                            QuickActionRow(
                                icon = Icons.Rounded.Apps,
                                label = sc.shortLabel?.toString() ?: "Shortcut",
                                onClick = {
                                    onLaunchShortcut(sc)
                                    onSetQuickActionItem(null)
                                }
                            )
                        }
                    }
                    QuickActionRow(Icons.Rounded.Edit, "Edit Home Screen") {
                        onSetEditMode(true)
                        onSetQuickActionItem(null)
                    }
                    QuickActionRow(Icons.Rounded.PushPin, "Add Glass Shortcut to Other Launcher") {
                        onPinGlassShortcut(quickActionItem, label)
                        onSetQuickActionItem(null)
                    }
                    QuickActionRow(Icons.Rounded.Share, "Share App") {
                        onShareApp(quickActionItem.packageName, label)
                        onSetQuickActionItem(null)
                    }
                    QuickActionRow(Icons.Rounded.Info, "App Info") {
                        onOpenAppInfo(quickActionItem.packageName)
                        onSetQuickActionItem(null)
                    }
                    QuickActionRow(Icons.Rounded.Close, "Remove from Home") {
                        onRemoveHomeItem(quickActionItem)
                        onSetQuickActionItem(null)
                    }
                    QuickActionRow(Icons.Rounded.Delete, "Uninstall", tint = Color(0xFFFF453A)) {
                        onRequestUninstall(quickActionItem.packageName)
                        onSetQuickActionItem(null)
                    }
                }
            }
        }

        if (isSearchOpen) {
            SearchOverlay(
                installedApps = installedApps,
                iconBitmaps = iconBitmaps,
                recentSearches = recentSearches,
                onAddRecentSearch = onAddRecentSearch,
                onClearRecentSearches = onClearRecentSearches,
                onLaunchApp = onLaunchApp,
                onDismiss = { onSetSearchOpen(false) }
            )
        }

        if (isWidgetGalleryOpen) {
            WidgetGallerySheet(
                onAddBuiltInWidget = { kind, sx, sy ->
                    val pg = visiblePages.getOrNull(pagerState.currentPage)?.pageIndex ?: 0
                    onAddBuiltInWidget(kind, sx, sy, pg)
                },
                onDismiss = { onSetWidgetGalleryOpen(false) }
            )
        }

        if (isPageOverviewOpen) {
            PageOverviewDialog(
                pages = pages.ifEmpty { listOf(PageEntity(0)) },
                onToggleVisibility = onTogglePageVisibility,
                onAddPage = onAddPage,
                onSelectPage = { idx ->
                    scope.launch { pagerState.animateScrollToPage(idx.coerceIn(0, totalPagerPages - 1)) }
                },
                onDismiss = { onSetPageOverviewOpen(false) }
            )
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = tint, style = textStyles.subhead, modifier = Modifier.weight(1f))
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}
