package com.glassos.launcher

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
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
import com.glassos.glass.BlurredBackdropLayer
import com.glassos.glass.GlassMotion
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.overlay.DynamicIslandPill
import com.glassos.overlay.LockScreenActivity
import com.glassos.util.Haptics
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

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
    isDefaultLauncher: Boolean,
    openFolderId: Long?,
    isSearchOpen: Boolean,
    isWidgetGalleryOpen: Boolean,
    isPageOverviewOpen: Boolean,
    quickActionItem: HomeItemEntity?,
    recentSearches: List<String>,
    onNotesChange: (String) -> Unit,
    onLaunchApp: (InstalledApp, Rect?) -> Unit,
    onLaunchHomeItem: (HomeItemEntity, Rect?) -> Unit,
    onRequestSetDefaultLauncher: () -> Unit,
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

    var defaultBannerDismissed by rememberSaveable { mutableStateOf(false) }
    var startupPopupDismissed by rememberSaveable { mutableStateOf(false) }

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
                AnimatedContent(
                    targetState = isEditMode,
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInVertically { -it / 3 }) togetherWith
                            (fadeOut(tween(150)) + slideOutVertically { -it / 3 })
                    },
                    label = "home_top_bar"
                ) { editing ->
                    if (editing) {
                        EditModeTopBar(
                            onAddWidget = { onSetWidgetGalleryOpen(true) },
                            onOpenWalls = {
                                context.startActivity(
                                    Intent(context, MainActivity::class.java).apply {
                                        putExtra("route", "wallpapers")
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            },
                            onOpenStudio = {
                                context.startActivity(
                                    Intent(context, MainActivity::class.java).apply {
                                        putExtra("route", "settings")
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            },
                            onDone = { onSetEditMode(false) }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            DynamicIslandPill(
                                isLockedMode = false,
                                onOpenControlCenter = onOpenControlCenter,
                                onOpenLockScreen = {
                                    context.startActivity(Intent(context, LockScreenActivity::class.java))
                                },
                                onOpenSettings = {
                                    context.startActivity(
                                        Intent(context, MainActivity::class.java).apply {
                                            putExtra("route", "settings")
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            )
                        }
                    }
                }

                if (!isEditMode) {

                    // One-tap banner to apply GlassOS 18 as phone's true default HOME launcher
                    AnimatedVisibility(visible = !isDefaultLauncher && !defaultBannerDismissed) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .glassPressScale(0.97f)
                                .liquidGlass(
                                    cornerRadius = GlassRadii.large,
                                    tintLevel = GlassTintLevel.REGULAR,
                                    accentTint = snapshot.effectiveAccentColor()
                                )
                                .clickable { onRequestSetDefaultLauncher() }
                                .testTag("apply_default_launcher_banner")
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Home, contentDescription = null, tint = snapshot.effectiveAccentColor(), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("Tap to Apply as Phone Home Screen", color = Color.White, style = textStyles.caption1)
                                    Text("Silence iOS 18 · Developed by Silence", color = Color.White.copy(alpha = 0.72f), style = textStyles.caption2)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(snapshot.effectiveAccentColor())
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Apply", color = Color.White, style = textStyles.caption2)
                                }
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Dismiss",
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { defaultBannerDismissed = true }
                                )
                            }
                        }
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { pageIdx ->
                    val pageOffset = ((pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction)
                    val absOffset = abs(pageOffset).coerceIn(0f, 1f)
                    val pageScale = if (snapshot.reduceMotion) 1f else 1f - absOffset * 0.06f
                    val pageAlpha = 1f - absOffset * 0.28f

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                                onDoubleClick = { if (snapshot.doubleTapToLock) onDoubleTapLock() },
                                onLongClick = {
                                    Haptics.perform(view, Haptics.Type.LONG_PRESS, snapshot.hapticStrength)
                                    onSetEditMode(!isEditMode)
                                }
                            )
                            .graphicsLayer {
                                scaleX = pageScale
                                scaleY = pageScale
                                alpha = pageAlpha
                            }
                    ) {
                        if (snapshot.showAppLibrary && pageIdx == totalPagerPages - 1) {
                            AppLibraryScreen(
                                installedApps = installedApps,
                                hiddenPackages = hiddenApps,
                                lockedPackages = lockedApps,
                                iconBitmaps = iconBitmaps,
                                onLaunchApp = { app -> onLaunchApp(app, null) }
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
                                    val editItemScale by animateFloatAsState(
                                        targetValue = if (isEditMode) 0.94f else 1f,
                                        animationSpec = GlassMotion.bouncy(snapshot.reduceMotion),
                                        label = "edit_item_scale_${item.id}"
                                    )

                                    when (item.type) {
                                        "WIDGET" -> {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height((item.spanY.coerceIn(2, 4) * 76).dp)
                                                    .glassPressScale(0.97f)
                                                    .combinedClickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                        onClick = {},
                                                        onLongClick = {
                                                            Haptics.perform(view, Haptics.Type.LONG_PRESS, snapshot.hapticStrength)
                                                            onSetEditMode(!isEditMode)
                                                        }
                                                    )
                                                    .graphicsLayer {
                                                        rotationZ = jiggle * 0.4f
                                                        scaleX = editItemScale
                                                        scaleY = editItemScale
                                                    }
                                            ) {
                                                GlassBuiltInWidget(
                                                    kind = item.widgetKind ?: "clock",
                                                    weatherState = weatherState,
                                                    notesText = notesText,
                                                    onNotesChange = onNotesChange,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                androidx.compose.animation.AnimatedVisibility(
                                                    visible = isEditMode,
                                                    enter = scaleIn(initialScale = 0.5f) + fadeIn(tween(150)),
                                                    exit = scaleOut(targetScale = 0.5f) + fadeOut(tween(120)),
                                                    modifier = Modifier.align(Alignment.TopStart)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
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
                                                    modifier = Modifier.graphicsLayer {
                                                        rotationZ = jiggle
                                                        scaleX = editItemScale
                                                        scaleY = editItemScale
                                                    }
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
                                            var iconRect = remember(item.id) { Rect() }

                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .glassPressScale()
                                                    .graphicsLayer {
                                                        rotationZ = jiggle
                                                        scaleX = editItemScale
                                                        scaleY = editItemScale
                                                    }
                                                    .onGloballyPositioned { coords ->
                                                        val b = coords.boundsInWindow()
                                                        iconRect = Rect(
                                                            b.left.roundToInt(),
                                                            b.top.roundToInt(),
                                                            b.right.roundToInt(),
                                                            b.bottom.roundToInt()
                                                        )
                                                    }
                                                    .combinedClickable(
                                                        onClick = {
                                                            Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                                            onLaunchHomeItem(item, iconRect)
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
                }

                // Animated Page Indicator Pill + Spotlight Search Pill
                if (!snapshot.showAppLibrary || pagerState.currentPage < totalPagerPages - 1) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .glassPressScale(0.95f)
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
                                val dotWidth by animateDpAsState(
                                    targetValue = if (i == pagerState.currentPage) 16.dp else 6.dp,
                                    animationSpec = GlassMotion.bouncy(snapshot.reduceMotion),
                                    label = "dot_w_$i"
                                )
                                Box(
                                    modifier = Modifier
                                        .width(dotWidth)
                                        .height(6.dp)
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

        // Open Folder Modal with AnimatedVisibility
        val activeFolder = openFolderId?.let { id -> folders.find { it.id == id } }
        AnimatedVisibility(
            visible = activeFolder != null,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.85f)
        ) {
            if (activeFolder != null) {
                FolderOverlayModal(
                    folder = activeFolder,
                    itemsInside = homeItems.filter { it.parentFolderId == activeFolder.id },
                    installedApps = installedApps,
                    iconBitmaps = iconBitmaps,
                    isEditMode = isEditMode,
                    onRename = { onRenameFolder(activeFolder, it) },
                    onLaunchItem = { item -> onLaunchHomeItem(item, null) },
                    onMoveOutToHome = onMoveOutFolder,
                    onDismiss = { onOpenFolder(null) }
                )
            }
        }

        // Quick Action Menu with Blurred Backdrop & Spring Pop-In
        AnimatedVisibility(
            visible = quickActionItem != null,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.88f),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f)
        ) {
            if (quickActionItem != null) {
                val app = installedApps.find { it.packageName == quickActionItem.packageName }
                val label = app?.label ?: quickActionItem.packageName
                val shortcuts = getAppShortcuts(quickActionItem.packageName)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onSetQuickActionItem(null) },
                    contentAlignment = Alignment.Center
                ) {
                    BlurredBackdropLayer(heavyBlur = true, scrimAlpha = 0.42f, extraBlurDp = 24.dp)

                    Column(
                        modifier = Modifier
                            .width(276.dp)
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
        }

        AnimatedVisibility(
            visible = isSearchOpen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140))
        ) {
            SearchOverlay(
                installedApps = installedApps,
                iconBitmaps = iconBitmaps,
                recentSearches = recentSearches,
                onAddRecentSearch = onAddRecentSearch,
                onClearRecentSearches = onClearRecentSearches,
                onLaunchApp = { app -> onLaunchApp(app, null) },
                onDismiss = { onSetSearchOpen(false) }
            )
        }

        AnimatedVisibility(
            visible = isWidgetGalleryOpen,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.94f)
        ) {
            WidgetGallerySheet(
                onAddBuiltInWidget = { kind, sx, sy ->
                    val pg = visiblePages.getOrNull(pagerState.currentPage)?.pageIndex ?: 0
                    onAddBuiltInWidget(kind, sx, sy, pg)
                },
                onDismiss = { onSetWidgetGalleryOpen(false) }
            )
        }

        AnimatedVisibility(
            visible = isPageOverviewOpen,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.94f)
        ) {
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

        AnimatedVisibility(
            visible = !isDefaultLauncher && !startupPopupDismissed && !isEditMode &&
                openFolderId == null && !isSearchOpen && !isWidgetGalleryOpen && !isPageOverviewOpen,
            enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.90f),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.94f)
        ) {
            StartupDefaultHomePopup(
                accent = snapshot.effectiveAccentColor(),
                onApply = {
                    startupPopupDismissed = true
                    onRequestSetDefaultLauncher()
                },
                onDismiss = { startupPopupDismissed = true }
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
            .glassPressScale(0.96f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = tint, style = textStyles.subhead, modifier = Modifier.weight(1f))
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun StartupDefaultHomePopup(
    accent: Color,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        BlurredBackdropLayer(heavyBlur = true, scrimAlpha = 0.50f, extraBlurDp = 24.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK)
                .clickable(enabled = false) {}
                .padding(22.dp)
                .testTag("startup_default_home_popup"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = "Home Launcher",
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "Apply Silence iOS 18",
                color = Color.White,
                style = textStyles.title2,
                textAlign = TextAlign.Center
            )

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Developed by Silence",
                    color = Color.White,
                    style = textStyles.caption2
                )
            }

            Text(
                text = "Set Silence iOS 18 as your phone's Default Home App to activate the full iOS 18 home screen, floating dock, crisp wallpapers, Control Center, and Lock Screen Dynamic Island.",
                color = Color.White.copy(alpha = 0.90f),
                style = textStyles.subhead,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(2.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPressScale(0.96f)
                    .clip(RoundedCornerShape(GlassRadii.xlarge))
                    .background(accent)
                    .clickable(onClick = onApply)
                    .testTag("startup_apply_home_button")
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Set as Phone Home",
                    color = Color.White,
                    style = textStyles.headline
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPressScale(0.96f)
                    .clip(RoundedCornerShape(GlassRadii.xlarge))
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onDismiss)
                    .testTag("startup_preview_home_button")
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Preview Home Screen",
                    color = Color.White.copy(alpha = 0.92f),
                    style = textStyles.subhead
                )
            }
        }
    }
}
