package com.glassos.launcher

import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.glassos.MainActivity
import com.glassos.data.FolderEntity
import com.glassos.data.HomeItemEntity
import com.glassos.data.PageEntity
import com.glassos.glass.BlurredBackdropLayer
import com.glassos.glass.GlassMotion
import com.glassos.glass.GlassPreset
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.IconStyle
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalIsDarkTheme
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.ThemeMode
import com.glassos.glass.ThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.overlay.DynamicIslandPill
import com.glassos.overlay.LockScreenActivity
import com.glassos.util.Haptics
import com.glassos.vault.SpeedDialAction
import com.glassos.vault.SpeedDialContact
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.runtime.snapshotFlow
import com.glassos.util.launchGlassActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class DragDropAction { CREATE_FOLDER, ADD_TO_FOLDER, MOVE_BEFORE, MOVE_AFTER }

private data class DragDropHit(
    val target: HomeItemEntity,
    val action: DragDropAction
)

internal class HomeTouchGuard {
    var isChildPressed: Boolean = false
}

@Composable
internal fun Modifier.appItemGestureHandler(
    item: HomeItemEntity,
    isEditModeProvider: () -> Boolean,
    hapticStrength: Float,
    view: android.view.View,
    getBoundsInRoot: () -> androidx.compose.ui.geometry.Rect?,
    onTouchStateChanged: (Boolean) -> Unit = {},
    onTap: () -> Unit,
    onLongPressOnly: () -> Unit,
    onDragStart: (HomeItemEntity, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
): Modifier {
    val latestItem by rememberUpdatedState(item)
    val latestIsEditMode by rememberUpdatedState(isEditModeProvider)
    val latestBounds by rememberUpdatedState(getBoundsInRoot)
    val latestOnTouchStateChanged by rememberUpdatedState(onTouchStateChanged)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnLongPressOnly by rememberUpdatedState(onLongPressOnly)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragMove by rememberUpdatedState(onDragMove)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

    return this.pointerInput(item.id) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.isConsumed) return@awaitEachGesture
            latestOnTouchStateChanged(true)
            var draggingStarted = false
            try {
                val downPos = down.position
                val slop = viewConfiguration.touchSlop
                val longPressSlop = slop * 2.0f
                val longPressMs = 230L
                val currentlyEditMode = latestIsEditMode()
                var movedDistance = 0f
                var releasedEarly = false
                var upConsumedByChild = false

                val rectAtDown = latestBounds()
                val fallbackTopLeft = rectAtDown?.topLeft ?: Offset.Zero

                fun toRoot(localPos: Offset): Offset {
                    val latest = latestBounds()?.topLeft ?: fallbackTopLeft
                    return latest + localPos
                }

                if (currentlyEditMode) {
                    // In edit mode: moving past slop drags immediately; pure long press opens menu
                    val timedOut = withTimeoutOrNull(longPressMs) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed || change.isConsumed) {
                                releasedEarly = true
                                break
                            }
                            if ((change.position - downPos).getDistance() > slop) {
                                draggingStarted = true
                                change.consume()
                                Haptics.perform(view, Haptics.Type.TAP, hapticStrength)
                                latestOnDragStart(latestItem, toRoot(change.position))
                                break
                            }
                        }
                        true
                    }
                    if (!draggingStarted && !releasedEarly && timedOut == null) {
                        Haptics.perform(view, Haptics.Type.LONG_PRESS, hapticStrength)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                if (change?.isConsumed != true) {
                                    latestOnLongPressOnly()
                                }
                                return@awaitEachGesture
                            }
                            if (change.isConsumed) {
                                return@awaitEachGesture
                            }
                            if ((change.position - downPos).getDistance() > slop) {
                                draggingStarted = true
                                change.consume()
                                latestOnDragStart(latestItem, toRoot(change.position))
                                break
                            }
                        }
                    } else if (!draggingStarted) {
                        return@awaitEachGesture
                    }
                } else {
                    val preLongPress = withTimeoutOrNull(longPressMs) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                releasedEarly = true
                                upConsumedByChild = change?.isConsumed == true
                                return@withTimeoutOrNull "RELEASED"
                            }
                            if (change.isConsumed) {
                                return@withTimeoutOrNull "SWIPED"
                            }
                            movedDistance = (change.position - downPos).getDistance()
                            if (movedDistance > longPressSlop) {
                                // Deliberate fast swipe before long press: yield cleanly to HorizontalPager / vertical swipe
                                return@withTimeoutOrNull "SWIPED"
                            }
                        }
                        "RELEASED"
                    }

                    if (preLongPress == "SWIPED") return@awaitEachGesture
                    if (releasedEarly || preLongPress == "RELEASED") {
                        if (movedDistance <= longPressSlop && !upConsumedByChild) {
                            Haptics.perform(view, Haptics.Type.TAP, hapticStrength)
                            latestOnTap()
                        }
                        return@awaitEachGesture
                    }

                    // Long press reached! Give crisp haptic pulse
                    Haptics.perform(view, Haptics.Type.LONG_PRESS, hapticStrength)

                    // Wait up to 520ms while held to detect immediate drag before popping Quick Action menu
                    val postLongPress = withTimeoutOrNull(520L) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                return@withTimeoutOrNull if (change?.isConsumed == true) "CONSUMED" else "LIFTED"
                            }
                            if (change.isConsumed) {
                                return@withTimeoutOrNull "CONSUMED"
                            }
                            if ((change.position - downPos).getDistance() > slop) {
                                draggingStarted = true
                                change.consume()
                                latestOnDragStart(latestItem, toRoot(change.position))
                                return@withTimeoutOrNull "DRAG"
                            }
                        }
                    }

                    if (postLongPress == "CONSUMED") {
                        return@awaitEachGesture
                    } else if (postLongPress == "LIFTED") {
                        latestOnLongPressOnly()
                        return@awaitEachGesture
                    } else if (postLongPress == null) {
                        // Held stationary without dragging -> open side menu right there!
                        latestOnLongPressOnly()
                        // If user slides (> 0.9x slop) while still holding, convert immediately to drag & close menu
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed || change.isConsumed) {
                                return@awaitEachGesture
                            }
                            if ((change.position - downPos).getDistance() > slop * 0.9f) {
                                draggingStarted = true
                                change.consume()
                                latestOnDragStart(latestItem, toRoot(change.position))
                                break
                            }
                        }
                    }
                }

                if (draggingStarted) {
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                latestOnDragEnd()
                                break
                            }
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                latestOnDragMove(delta)
                            }
                        }
                    } catch (ce: CancellationException) {
                        // Origin item may be disposed during cross-page scroll; root drag handler owns completion.
                        throw ce
                    } catch (_: Throwable) {
                        latestOnDragCancel()
                    }
                }
            } finally {
                latestOnTouchStateChanged(false)
            }
        }
    }
}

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
    editingAppItem: HomeItemEntity? = null,
    resizingFolderItemId: Long? = null,
    editingFolderId: Long? = null,
    showCustomizeSheet: Boolean = false,
    recentSearches: List<String>,
    onNotesChange: (String) -> Unit,
    onLaunchApp: (InstalledApp, android.graphics.Rect?) -> Unit,
    onLaunchHomeItem: (HomeItemEntity, android.graphics.Rect?) -> Unit,
    onRequestSetDefaultLauncher: () -> Unit,
    onSetEditMode: (Boolean) -> Unit,
    onOpenFolder: (Long?) -> Unit,
    onRenameFolder: (FolderEntity, String) -> Unit,
    onUpdateFolderAppearance: (FolderEntity, String, Long) -> Unit = { f, t, _ -> onRenameFolder(f, t) },
    onResizeFolderItem: (HomeItemEntity, Int, Int) -> Unit = { _, _, _ -> },
    onUngroupFolder: (HomeItemEntity) -> Unit = {},
    onMoveOutFolder: (HomeItemEntity) -> Unit,
    onRemoveHomeItem: (HomeItemEntity) -> Unit,
    onSwapItems: (HomeItemEntity, HomeItemEntity) -> Unit,
    onReorderOrMoveItem: (HomeItemEntity, HomeItemEntity, Boolean) -> Unit = { s, t, _ -> onSwapItems(s, t) },
    onMoveItemToPageEnd: (HomeItemEntity, Int) -> Unit = { _, _ -> },
    onMoveItemToCell: (HomeItemEntity, Int, Int, Int) -> Unit = { item, page, _, _ -> onMoveItemToPageEnd(item, page) },
    onMoveItemToDock: (HomeItemEntity) -> Unit = {},
    onAddAppFromLibraryToHome: ((InstalledApp, Int) -> Unit)? = null,
    onApplyGridPreset: ((Int, Int) -> Unit)? = null,
    onAddToFolder: (HomeItemEntity, Long) -> Unit,
    onCreateFolder: (HomeItemEntity, HomeItemEntity) -> Unit,
    onCreateSingleFolder: ((HomeItemEntity) -> Unit)? = null,
    onUpdateAppearance: ((ThemeSnapshot) -> ThemeSnapshot) -> Unit,
    onSetSearchOpen: (Boolean) -> Unit,
    onSetWidgetGalleryOpen: (Boolean) -> Unit,
    onSetPageOverviewOpen: (Boolean) -> Unit,
    onSetQuickActionItem: (HomeItemEntity?) -> Unit,
    onSetEditingAppItem: (HomeItemEntity?) -> Unit = {},
    onSetResizingFolderItemId: (Long?) -> Unit = {},
    onSetEditingFolderId: (Long?) -> Unit = {},
    onSetShowCustomizeSheet: (Boolean) -> Unit = {},
    onAddBuiltInWidget: (String, Int, Int, Int) -> Unit,
    onTogglePageVisibility: (PageEntity) -> Unit,
    onAddPage: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenNotificationShade: () -> Unit,
    onOpenStandBy: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onDoubleTapLock: () -> Unit,
    onAddRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onRequestUninstall: (String) -> Unit,
    onShareApp: (String, String) -> Unit,
    onPinGlassShortcut: (HomeItemEntity, String) -> Unit,
    onLaunchShortcut: (android.content.pm.ShortcutInfo) -> Unit,
    getAppShortcuts: (String) -> List<android.content.pm.ShortcutInfo>,
    onCustomizeAppItem: (HomeItemEntity, String?, IconStyle?, Uri?, Boolean) -> Unit = { _, _, _, _, _ -> },
    speedDialContacts: List<SpeedDialContact> = emptyList(),
    onSaveSpeedDialContact: (SpeedDialContact) -> Unit = {},
    onRemoveSpeedDialContact: (Int) -> Unit = {},
    onOrganizeSmartFolders: () -> Unit = {},
    guestModeEnabled: Boolean = false,
    guestAllowedApps: Set<String> = emptySet(),
    onRequestExitGuestMode: () -> Unit = {},
    renderQuickActionOverlayInternally: Boolean = false
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val touchGuard = remember { HomeTouchGuard() }
    val latestEditMode = rememberUpdatedState(isEditMode)
    var isCornerResizing by remember { mutableStateOf(false) }

    var editingSpeedDialSlot by remember { mutableStateOf<Pair<Int, SpeedDialContact?>?>(null) }
    var defaultBannerDismissed by rememberSaveable { mutableStateOf(false) }
    var startupPopupDismissed by rememberSaveable { mutableStateOf(false) }

    // Home entrance + swipe up/down bounce animations
    var homeAppeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { homeAppeared = true }
    val entranceScale by animateFloatAsState(
        targetValue = if (homeAppeared) 1f else 0.96f,
        animationSpec = GlassMotion.smooth(snapshot.reduceMotion),
        label = "home_entrance_scale"
    )
    val entranceAlpha by animateFloatAsState(
        targetValue = if (homeAppeared) 1f else 0f,
        animationSpec = tween(220),
        label = "home_entrance_alpha"
    )
    val swipeBounceNudge = remember { Animatable(0f) }

    val visiblePages = remember(pages) {
        pages.filter { !it.hidden }.ifEmpty { listOf(PageEntity(0)) }
    }
    // Page 0 = Google (-1 panel), Pages 1..N = Home pages, Last (optional) = App Library
    val totalPagerPages = 1 + visiblePages.size + if (snapshot.showAppLibrary) 1 else 0
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { totalPagerPages })

    // Memoize lookups so scrolling & dragging run at 60/120fps without allocations; filter hidden Vault & non-Guest apps everywhere
    val appsByPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    val foldersById = remember(folders) { folders.associateBy { it.id } }
    val effectiveHiddenApps = remember(hiddenApps, guestModeEnabled, guestAllowedApps, installedApps) {
        if (!guestModeEnabled) hiddenApps
        else hiddenApps + installedApps
            .filterNot { guestAllowedApps.contains(it.packageName) }
            .map { it.packageName }
    }
    val dockItems = remember(homeItems, effectiveHiddenApps) {
        homeItems.filter { it.isDock && !effectiveHiddenApps.contains(it.packageName) }
    }
    val folderChildrenMap = remember(homeItems, effectiveHiddenApps) {
        homeItems
            .filter { it.type != "FOLDER" && it.parentFolderId != null && !effectiveHiddenApps.contains(it.packageName) }
            .groupBy { it.parentFolderId!! }
    }
    val gridItemsByPage = remember(homeItems, effectiveHiddenApps, guestModeEnabled, folderChildrenMap) {
        homeItems
            .filter { item ->
                !item.isDock && when (item.type) {
                    "FOLDER" -> !guestModeEnabled || folderChildrenMap[item.parentFolderId].orEmpty().isNotEmpty()
                    "WIDGET" -> true
                    else -> item.parentFolderId == null && !effectiveHiddenApps.contains(item.packageName)
                }
            }
            .groupBy { it.pageIndex }
    }

    // Keep jiggle animation inside State<Float> read only during draw/graphicsLayer pass (zero per-frame recomposition!)
    val jiggleState: State<Float> = if (isEditMode && !snapshot.reduceMotion) {
        val jiggleTransition = rememberInfiniteTransition(label = "home_jiggle")
        jiggleTransition.animateFloat(
            initialValue = -1.7f,
            targetValue = 1.7f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 155, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "jiggle_angle_shared"
        )
    } else {
        rememberUpdatedState(0f)
    }

    // Drag & Drop State (position lives inside MutableState read only in graphicsLayer + throttled snapshotFlow -> zero per-frame grid recomposition!)
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootWidthPx by remember { mutableFloatStateOf(1080f) }
    var draggingItem by remember { mutableStateOf<HomeItemEntity?>(null) }
    val dragFingerPosState = remember { mutableStateOf(Offset.Zero) }
    val itemBoundsMap = remember { mutableStateMapOf<Long, Rect>() }
    val pageGridMetricsMap = remember { mutableStateMapOf<Int, Triple<Rect, Float, Float>>() }
    var pagerBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var dockBoundsInRoot by remember { mutableStateOf<Rect?>(null) }

    // Auto-settle safeguard: if a page swipe is ever interrupted mid-way, snap smoothly to the settled page (zero recomposition)
    LaunchedEffect(draggingItem?.id, isCornerResizing) {
        if (draggingItem == null && !isCornerResizing) {
            snapshotFlow { pagerState.isScrollInProgress }.collect { scrolling ->
                if (!scrolling && abs(pagerState.currentPageOffsetFraction) > 0.01f) {
                    pagerState.animateScrollToPage(pagerState.currentPage)
                }
            }
        }
    }

    val gridCols = snapshot.gridColumns.coerceIn(3, 6)
    val gridRows = snapshot.gridRows.coerceIn(4, 8)
    val edgeThresholdPx = with(density) { 42.dp.toPx() }
    val placedItemsByPage = remember(gridItemsByPage, visiblePages, gridCols, gridRows) {
        visiblePages.associate { page ->
            val pageItems = gridItemsByPage[page.pageIndex].orEmpty()
            page.pageIndex to GridLayoutEngine.resolvePageLayout(pageItems, gridCols, gridRows)
        }
    }

    fun findDropTarget(dragged: HomeItemEntity, posInRoot: Offset): DragDropHit? {
        val homeIdx = pagerState.currentPage - 1
        if (homeIdx !in visiblePages.indices) return null
        val pageNum = visiblePages[homeIdx].pageIndex
        val currentPageItems = gridItemsByPage[pageNum].orEmpty()
        val candidates = (currentPageItems + dockItems).distinctBy { it.id }
        val pagerRect = pagerBoundsInRoot
        val appPadPx = with(density) { 6.dp.toPx() }
        val folderPadPx = with(density) { 18.dp.toPx() }
        val dockPadPx = with(density) { 6.dp.toPx() }
        var bestCandidate: HomeItemEntity? = null
        var bestRect: Rect? = null
        var bestScore = Float.MAX_VALUE
        for (candidate in candidates) {
            if (candidate.id == dragged.id || candidate.type == "WIDGET") continue
            val rect = itemBoundsMap[candidate.id] ?: continue
            // Ignore stale bounds from off-screen HorizontalPager pages
            if (!candidate.isDock && pagerRect != null &&
                (rect.center.x < pagerRect.left - 16f || rect.center.x > pagerRect.right + 16f)
            ) {
                continue
            }
            val hitRect = when {
                candidate.isDock -> rect.inflate(dockPadPx)
                candidate.type == "FOLDER" -> rect.inflate(folderPadPx)
                else -> rect.inflate(appPadPx)
            }
            if (hitRect.contains(posInRoot)) {
                val targetY = if (!candidate.isDock && candidate.spanX == 1 && candidate.spanY == 1) {
                    rect.top + minOf(rect.width, rect.height) * 0.44f
                } else {
                    rect.center.y
                }
                val rawDist = hypot(posInRoot.x - rect.center.x, posInRoot.y - targetY)
                // Prefer existing Folder container when finger is directly over or beside it
                val score = if (dragged.type == "APP" && candidate.type == "FOLDER" && !candidate.isDock) {
                    rawDist * 0.72f
                } else {
                    rawDist
                }
                if (score < bestScore) {
                    bestScore = score
                    bestCandidate = candidate
                    bestRect = rect
                }
            }
        }
        val candidate = bestCandidate ?: return null
        val rect = bestRect ?: return null
        val moveAction = if (posInRoot.x >= rect.center.x) DragDropAction.MOVE_AFTER else DragDropAction.MOVE_BEFORE
        return when {
            dragged.type == "APP" && candidate.type == "APP" && !candidate.isDock -> {
                val iconCenterY = rect.top + minOf(rect.width, rect.height) * 0.44f
                val distToCore = hypot(posInRoot.x - rect.center.x, posInRoot.y - iconCenterY)
                val coreRadius = minOf(rect.width, rect.height) * 0.36f
                if (distToCore <= coreRadius) {
                    DragDropHit(candidate, DragDropAction.CREATE_FOLDER)
                } else {
                    DragDropHit(candidate, moveAction)
                }
            }
            dragged.type == "APP" && candidate.type == "FOLDER" && !candidate.isDock -> {
                DragDropHit(candidate, DragDropAction.ADD_TO_FOLDER)
            }
            candidate.type == "APP" || candidate.type == "FOLDER" -> {
                DragDropHit(candidate, moveAction)
            }
            else -> null
        }
    }

    fun computeEmptyCell(posInRoot: Offset): Pair<Int, Int>? {
        val homeIdx = pagerState.currentPage - 1
        if (homeIdx !in visiblePages.indices) return null
        val pageNum = visiblePages[homeIdx].pageIndex
        // Dropping over the Dock belongs to Dock, not the grid
        if (dockBoundsInRoot?.contains(posInRoot) == true) return null

        val hPadPx = with(density) { 14.dp.toPx() }
        val colGapPx = with(density) { (if (gridCols >= 5) 6.dp else 10.dp).toPx() }
        val rowGapPx = with(density) { (if (gridRows >= 7) 4.dp else 8.dp).toPx() }
        val metrics = pageGridMetricsMap[pageNum]
        val pagerRect = pagerBoundsInRoot

        val gridLeft = if (pagerRect != null) {
            pagerRect.left + hPadPx
        } else {
            metrics?.first?.left ?: return null
        }
        val gridTop = metrics?.first?.top ?: pagerRect?.let { it.top + with(density) { 4.dp.toPx() } } ?: return null
        val colPitch = if (pagerRect != null && pagerRect.width > 0f) {
            val availW = (pagerRect.width - hPadPx * 2f).coerceAtLeast(100f)
            val cw = (availW - colGapPx * (gridCols - 1)) / gridCols
            cw + colGapPx
        } else {
            metrics?.second ?: return null
        }
        val rowPitch = metrics?.third ?: pagerRect?.let {
            val availH = (it.height - with(density) { 8.dp.toPx() }).coerceAtLeast(100f)
            val ch = (availH - rowGapPx * (gridRows - 1)) / gridRows
            ch + rowGapPx
        } ?: return null

        if (colPitch <= 0f || rowPitch <= 0f) return null
        val itemsOnPage = gridItemsByPage[pageNum].orEmpty()
        val targetCol = ((posInRoot.x - gridLeft) / colPitch).toInt().coerceIn(0, gridCols - 1)
        val targetRow = ((posInRoot.y - gridTop) / rowPitch).toInt().coerceIn(0, gridRows - 1)
        val widgetBlocked = itemsOnPage.any { w ->
            if (w.type != "WIDGET") return@any false
            val (wx, wy) = GridLayoutEngine.itemSpan(w, gridCols, gridRows)
            targetCol in w.cellX until (w.cellX + wx) &&
                targetRow in w.cellY until (w.cellY + wy)
        }
        return if (!widgetBlocked) {
            targetCol to targetRow
        } else {
            GridLayoutEngine.findNearestFreeSlot(itemsOnPage, gridCols, gridRows, targetCol, targetRow)
        }
    }

    var edgeDirection by remember { mutableIntStateOf(0) }
    var currentDropHit by remember { mutableStateOf<DragDropHit?>(null) }
    var hoveredEmptyCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    LaunchedEffect(currentDropHit?.target?.id, currentDropHit?.action) {
        val act = currentDropHit?.action
        if (act == DragDropAction.CREATE_FOLDER || act == DragDropAction.ADD_TO_FOLDER) {
            Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
        }
    }

    LaunchedEffect(draggingItem?.id, gridCols, gridRows) {
        val dragged = draggingItem
        if (dragged == null) {
            edgeDirection = 0
            currentDropHit = null
            hoveredEmptyCell = null
            return@LaunchedEffect
        }
        snapshotFlow { dragFingerPosState.value to pagerState.currentPage }
            .distinctUntilChanged { a, b ->
                a.second == b.second && abs(a.first.x - b.first.x) < 4f && abs(a.first.y - b.first.y) < 4f
            }
            .collect { (pos, _) ->
                val localX = pos.x - rootOrigin.x
                val nextEdge = if (rootWidthPx <= 0f) 0 else when {
                    localX < edgeThresholdPx -> -1
                    localX > rootWidthPx - edgeThresholdPx -> 1
                    else -> 0
                }
                if (edgeDirection != nextEdge) edgeDirection = nextEdge

                val hit = findDropTarget(dragged, pos)
                if (currentDropHit != hit) currentDropHit = hit

                val empty = if (hit == null) computeEmptyCell(pos) else null
                if (hoveredEmptyCell != empty) hoveredEmptyCell = empty
                delay(16L)
            }
    }

    LaunchedEffect(edgeDirection, draggingItem?.id) {
        var addedExtraPageDuringDrag = false
        while (edgeDirection != 0 && draggingItem != null) {
            delay(400L)
            val current = pagerState.currentPage
            val desired = current + edgeDirection
            if (desired in 1..visiblePages.size) {
                Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                pagerState.animateScrollToPage(desired)
            } else if (edgeDirection == 1 && current == visiblePages.size && !guestModeEnabled && !addedExtraPageDuringDrag) {
                val lastPageNum = visiblePages.lastOrNull()?.pageIndex
                val lastHasItems = lastPageNum != null && gridItemsByPage[lastPageNum].orEmpty().isNotEmpty()
                if (lastHasItems) {
                    addedExtraPageDuringDrag = true
                    onAddPage()
                    delay(160L)
                    val target = (current + 1).coerceAtMost(visiblePages.size + 1)
                    Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                    pagerState.animateScrollToPage(target)
                } else {
                    break
                }
            } else {
                break
            }
        }
    }

    fun commitActiveDrop() {
        val d = draggingItem ?: return
        val lastHovered = currentDropHit
        draggingItem = null
        val dropPos = dragFingerPosState.value
        val curPagerIdx = pagerState.currentPage
        val homeIdx = curPagerIdx - 1
        val homePageActive = homeIdx in visiblePages.indices
        val targetPageNum = visiblePages.getOrNull(homeIdx)?.pageIndex ?: d.pageIndex
        val comesFromFolder = d.parentFolderId != null
        val stickyPadPx = with(density) { 38.dp.toPx() }
        val hit = findDropTarget(d, dropPos) ?: lastHovered?.takeIf { hovered ->
            (hovered.action == DragDropAction.ADD_TO_FOLDER || hovered.action == DragDropAction.CREATE_FOLDER) &&
                itemBoundsMap[hovered.target.id]?.inflate(stickyPadPx)?.contains(dropPos) == true
        }
        when (hit?.action) {
            DragDropAction.CREATE_FOLDER -> {
                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                onCreateFolder(d, hit.target)
                android.widget.Toast.makeText(context, "Folder created", android.widget.Toast.LENGTH_SHORT).show()
            }
            DragDropAction.ADD_TO_FOLDER -> {
                val fid = hit.target.parentFolderId
                if (fid != null) {
                    Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                    onAddToFolder(d, fid)
                    android.widget.Toast.makeText(context, "Added to Folder", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            DragDropAction.MOVE_BEFORE -> {
                Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                onReorderOrMoveItem(d, hit.target, false)
            }
            DragDropAction.MOVE_AFTER -> {
                Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                onReorderOrMoveItem(d, hit.target, true)
            }
            null -> {
                if (d.type == "APP" && !d.isDock && dockBoundsInRoot?.contains(dropPos) == true && dockItems.size < snapshot.dockIconCount.coerceIn(3, 6)) {
                    Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                    onMoveItemToDock(d)
                } else {
                    val targetCell = computeEmptyCell(dropPos)
                    if (homePageActive && targetCell != null) {
                        Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                        onMoveItemToCell(d, targetPageNum, targetCell.first, targetCell.second)
                    } else if (homePageActive && (comesFromFolder || d.pageIndex != targetPageNum || d.isDock)) {
                        Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                        onMoveItemToPageEnd(d, targetPageNum)
                    }
                }
            }
        }
    }

    val latestCommitDrop by rememberUpdatedState(::commitActiveDrop)
    val scaleMultiplier = snapshot.iconSizeScale.coerceIn(0.72f, 1.32f)
    val gridIconDp = (60f * scaleMultiplier).coerceAtMost(74f).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootOrigin = coords.positionInRoot()
                rootWidthPx = coords.size.width.toFloat()
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (draggingItem != null && event.changes.isNotEmpty()) {
                            val active = event.changes.firstOrNull { it.pressed }
                            if (active != null) {
                                dragFingerPosState.value = rootOrigin + active.position
                                active.consume()
                            } else {
                                latestCommitDrop()
                            }
                        }
                    }
                }
            }
    ) {
        GestureDetectorHost(
            onSwipeDownLeft = {
                if (snapshot.swipeDownNotificationShade) onOpenNotificationShade()
            },
            onSwipeDownRight = onOpenControlCenter,
            onSwipeDownCenter = { },
            onSwipeUp = {
                scope.launch {
                    pagerState.animateScrollToPage(1)
                    if (!snapshot.reduceMotion) {
                        swipeBounceNudge.animateTo(-14f, tween(95))
                        swipeBounceNudge.animateTo(0f, GlassMotion.bouncy(false))
                    }
                }
            },
            onDoubleTapEmpty = {
                if (snapshot.doubleTapToLock) onDoubleTapLock()
            },
            onPinchIn = { if (!guestModeEnabled) onSetEditMode(true) },
            onLongPressEmpty = {
                if (guestModeEnabled) return@GestureDetectorHost
                if (resizingFolderItemId != null) {
                    onSetResizingFolderItemId(null)
                } else {
                    onSetEditMode(!isEditMode)
                }
            },
            isTouchBlockedByChild = {
                val onHomeGridPage = pagerState.currentPage in 1..visiblePages.size
                !onHomeGridPage || touchGuard.isChildPressed || draggingItem != null || isCornerResizing || resizingFolderItemId != null
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = swipeBounceNudge.value
                        scaleX = entranceScale
                        scaleY = entranceScale
                        alpha = entranceAlpha
                    }
            ) {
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
                            onOpenCustomize = { onSetShowCustomizeSheet(true) },
                            onOpenWalls = {
                                context.launchGlassActivity(
                                    Intent(context, MainActivity::class.java).apply {
                                        putExtra("route", "wallpapers")
                                    }
                                )
                            },
                            onDone = { onSetEditMode(false) }
                        )
                    } else {
                        // Sleek iOS 18 Liquid Glass Top Status Bar + Dynamic Island Pill + Swipe-Down Control Center Zone
                        var topBarTime by remember {
                            mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
                        }
                        var topBatteryPct by remember {
                            mutableStateOf(
                                run {
                                    val b = runCatching {
                                        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                                    }.getOrNull()
                                    val lvl = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, 88) ?: 88
                                    val scl = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
                                    (lvl * 100) / scl
                                }
                            )
                        }
                        LaunchedEffect(Unit) {
                            while (true) {
                                delay(25_000L)
                                topBarTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                                val b = runCatching {
                                    context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                                }.getOrNull()
                                val lvl = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, topBatteryPct) ?: topBatteryPct
                                val scl = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
                                topBatteryPct = (lvl * 100) / scl
                            }
                        }
                        var topDragAccumY by remember { mutableFloatStateOf(0f) }
                        var topDragStartX by remember { mutableFloatStateOf(0f) }
                        var topSwipeTriggered by remember { mutableStateOf(false) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .let { m ->
                                    if (snapshot.hideStatusBar) m.displayCutoutPadding() else m.statusBarsPadding()
                                }
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragStart = { off ->
                                            topDragAccumY = 0f
                                            topDragStartX = off.x
                                            topSwipeTriggered = false
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            topDragAccumY += dragAmount
                                            if (!topSwipeTriggered && topDragAccumY > 34f) {
                                                topSwipeTriggered = true
                                                change.consume()
                                                val relX = topDragStartX / size.width.toFloat().coerceAtLeast(1f)
                                                if (relX < 0.30f && snapshot.swipeDownNotificationShade) {
                                                    onOpenNotificationShade()
                                                } else {
                                                    onOpenControlCenter()
                                                }
                                            }
                                        }
                                    )
                                }
                                .padding(top = 6.dp, start = 12.dp, end = 12.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (snapshot.hideStatusBar) {
                                // Left: iOS Live Clock pill (tap or swipe down for Notification Shade)
                                Box(
                                    modifier = Modifier
                                        .glassPressScale(0.94f)
                                        .liquidGlass(cornerRadius = 16.dp, tintLevel = GlassTintLevel.ULTRA_THIN, useLiveBlur = false)
                                        .clickable {
                                            Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                            onOpenNotificationShade()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = topBarTime,
                                        color = Color.White,
                                        style = textStyles.caption1,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(4.dp))
                            }

                            DynamicIslandPill(
                                isLockedMode = guestModeEnabled,
                                onOpenControlCenter = onOpenControlCenter,
                                onOpenLockScreen = {
                                    context.launchGlassActivity(Intent(context, LockScreenActivity::class.java))
                                },
                                onOpenStandBy = onOpenStandBy,
                                onOpenVault = onOpenVault,
                                onOpenSettings = {
                                    context.launchGlassActivity(
                                        Intent(context, MainActivity::class.java).apply {
                                            putExtra("route", "settings")
                                        }
                                    )
                                }
                            )

                            if (snapshot.hideStatusBar) {
                                // Right: Liquid Glass Control Center Trigger Bar (tap or swipe down opens Control Center)
                                Row(
                                    modifier = Modifier
                                        .glassPressScale(0.94f)
                                        .liquidGlass(cornerRadius = 16.dp, tintLevel = GlassTintLevel.ULTRA_THIN, useLiveBlur = false)
                                        .clickable {
                                            Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                            onOpenControlCenter()
                                        }
                                        .testTag("home_top_cc_bar")
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.Wifi, contentDescription = "Control Center", tint = Color.White, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = "$topBatteryPct%",
                                        color = Color.White,
                                        style = textStyles.caption2,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(Icons.Rounded.Tune, contentDescription = "Open Control Center", tint = snapshot.effectiveAccentColor(), modifier = Modifier.size(13.dp))
                                }
                            } else {
                                Spacer(Modifier.width(4.dp))
                            }
                        }
                    }
                }

                if (guestModeEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .glassPressScale(0.97f)
                            .liquidGlass(
                                cornerRadius = GlassRadii.large,
                                tintLevel = GlassTintLevel.REGULAR,
                                accentTint = Color(0xFFBF5AF2),
                                useLiveBlur = false
                            )
                            .clickable { onRequestExitGuestMode() }
                            .testTag("guest_mode_exit_pill")
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFFBF5AF2), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Guest Mode Active · Allowed Apps Only", color = Color.White, style = textStyles.caption1)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFFBF5AF2))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text("Exit (PIN)", color = Color.White, style = textStyles.caption2)
                        }
                    }
                } else if (!isEditMode && draggingItem == null) {
                    // One-tap banner to apply Silence iOS 18 as phone's true default HOME launcher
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
                                .padding(horizontal = 14.dp, vertical = 8.dp),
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

                if (isEditMode || draggingItem != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (draggingItem != null) {
                                when (currentDropHit?.action) {
                                    DragDropAction.CREATE_FOLDER -> "Drop inside icon to create Folder"
                                    DragDropAction.ADD_TO_FOLDER -> "Drop to add inside Folder"
                                    DragDropAction.MOVE_BEFORE -> "Release to move before"
                                    DragDropAction.MOVE_AFTER -> "Release to move after"
                                    null -> "Drag onto any slot, edge to switch page, or Dock"
                                }
                            } else {
                                "Drag any icon forward/back or onto folders"
                            },
                            color = Color.White.copy(alpha = 0.82f),
                            style = textStyles.caption2
                        )
                    }
                }

                if (resizingFolderItemId != null && draggingItem == null) {
                    val activeFolderItem = homeItems.find { it.id == resizingFolderItemId }
                    val activeFolderEntity = activeFolderItem?.parentFolderId?.let { foldersById[it] }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Drag folder corner line to resize",
                            color = Color.White,
                            style = textStyles.caption1,
                            modifier = Modifier.weight(1f)
                        )
                        if (activeFolderEntity != null) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .clickable { onSetEditingFolderId(activeFolderEntity.id) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text("Name & Color", color = Color.White, style = textStyles.caption2)
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(snapshot.effectiveAccentColor())
                                .clickable { onSetResizingFolderItemId(null) }
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text("Done", color = Color.White, style = textStyles.caption2)
                        }
                    }
                }

                val pagerFlingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    pagerSnapDistance = PagerSnapDistance.atMost(1),
                    snapPositionalThreshold = 0.20f,
                    snapAnimationSpec = spring(
                        stiffness = 560f,
                        dampingRatio = 0.88f
                    )
                )

                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 2,
                    userScrollEnabled = draggingItem == null && !isCornerResizing,
                    flingBehavior = pagerFlingBehavior,
                    key = { pageIdx ->
                        when {
                            pageIdx == 0 -> "google_feed_page"
                            snapshot.showAppLibrary && pageIdx == totalPagerPages - 1 -> "app_library_page"
                            else -> "home_page_${visiblePages.getOrNull(pageIdx - 1)?.pageIndex ?: (pageIdx - 1)}"
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            pagerBoundsInRoot = coords.boundsInRoot()
                        }
                ) { pageIdx ->
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .let { mod ->
                                if (resizingFolderItemId != null) {
                                    mod.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { onSetResizingFolderItemId(null) }
                                    )
                                } else mod
                            }
                            .graphicsLayer {
                                val pageOffset = (pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction
                                val absOffset = abs(pageOffset).coerceIn(0f, 1f)
                                val pageScale = if (snapshot.reduceMotion) 1f else 1f - absOffset * 0.012f
                                val pageAlpha = 1f - absOffset * 0.05f
                                scaleX = pageScale
                                scaleY = pageScale
                                alpha = pageAlpha
                            }
                    ) {
                        val compactPage = maxHeight < 620.dp
                        val rowSpacing = if (compactPage) 7.dp else 11.dp
                        val widgetUnitDp = if (compactPage) 58 else 70

                        if (pageIdx == 0) {
                            GoogleFeedPage(
                                pagerState = pagerState,
                                onReturnHome = {
                                    scope.launch { pagerState.animateScrollToPage(1) }
                                }
                            )
                        } else if (snapshot.showAppLibrary && pageIdx == totalPagerPages - 1) {
                            AppLibraryScreen(
                                installedApps = installedApps,
                                hiddenPackages = effectiveHiddenApps,
                                lockedPackages = lockedApps,
                                iconBitmaps = iconBitmaps,
                                onLaunchApp = { app -> onLaunchApp(app, null) },
                                onAddToHome = if (guestModeEnabled) null else { app ->
                                    val targetPage = visiblePages.lastOrNull()?.pageIndex ?: 0
                                    onAddAppFromLibraryToHome?.invoke(app, targetPage)
                                }
                            )
                        } else {
                            val homeIdx = (pageIdx - 1).coerceIn(0, visiblePages.lastIndex)
                            val pageNumber = visiblePages.getOrNull(homeIdx)?.pageIndex ?: 0
                            val placedItems = placedItemsByPage[pageNumber].orEmpty()

                            val hPad = 14.dp
                            val colGap = if (gridCols >= 5) 6.dp else 10.dp
                            val rowGap = if (gridRows >= 7) 4.dp else 8.dp
                            val availW = (maxWidth - hPad * 2).coerceAtLeast(220.dp)
                            val availH = (maxHeight - 8.dp).coerceAtLeast(240.dp)
                            val cellW = (availW - colGap * (gridCols - 1)) / gridCols
                            val cellH = (availH - rowGap * (gridRows - 1)) / gridRows
                            val labelReserveDp = if (snapshot.showIconLabels) {
                                if (snapshot.iconLabelLines >= 2) 28.dp else 18.dp
                            } else 0.dp
                            val effectiveIconDp = minOf(
                                gridIconDp,
                                (cellH - labelReserveDp - 2.dp).coerceAtLeast(24.dp),
                                (cellW - 4.dp).coerceAtLeast(24.dp)
                            )
                            val totalGridHeight = cellH * gridRows + rowGap * (gridRows - 1)

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clipToBounds()
                                    .padding(horizontal = hPad, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(availW)
                                        .height(totalGridHeight)
                                        .onGloballyPositioned { coords ->
                                            pageGridMetricsMap[pageNumber] = Triple(
                                                coords.boundsInRoot(),
                                                with(density) { (cellW + colGap).toPx() },
                                                with(density) { (cellH + rowGap).toPx() }
                                            )
                                        }
                                ) {
                                    // Highlight hovered empty cell anywhere on the full-height page
                                    if (draggingItem != null) {
                                        val activeEmptyCell = hoveredEmptyCell
                                        val currentHoveredPageNum = visiblePages.getOrNull(pagerState.currentPage - 1)?.pageIndex ?: -1
                                        if (pageNumber == currentHoveredPageNum && activeEmptyCell != null) {
                                        val (hx, hy) = activeEmptyCell
                                        Box(
                                            modifier = Modifier
                                                .offset(
                                                    x = (cellW + colGap) * hx,
                                                    y = (cellH + rowGap) * hy
                                                )
                                                .size(width = cellW, height = cellH)
                                                .clip(RoundedCornerShape(GlassRadii.medium))
                                                .background(Color.White.copy(alpha = 0.14f))
                                                .border(1.5.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(GlassRadii.medium))
                                        )
                                        }
                                    }

                                    for (placed in placedItems) {
                                        key(placed.item.id) {
                                            val item = placed.item
                                            val jiggleDir = if (item.id % 2L == 0L) 1f else -1f
                                            val isBeingDragged = draggingItem?.id == item.id
                                            val isHovered = currentDropHit?.target?.id == item.id
                                            val targetHoverAction = if (isHovered) currentDropHit?.action else null

                                            val activeEditOrDrag = isEditMode || draggingItem != null
                                            val editItemScale = if (activeEditOrDrag) {
                                                val animatedScale by animateFloatAsState(
                                                    targetValue = when (targetHoverAction) {
                                                        DragDropAction.CREATE_FOLDER, DragDropAction.ADD_TO_FOLDER -> 1.13f
                                                        DragDropAction.MOVE_BEFORE, DragDropAction.MOVE_AFTER -> 0.94f
                                                        null -> if (isEditMode) 0.95f else 1f
                                                    },
                                                    animationSpec = GlassMotion.bouncy(snapshot.reduceMotion),
                                                    label = "edit_item_scale_${item.id}"
                                                )
                                                animatedScale
                                            } else 1f

                                            val nudgeOffsetPx = if (activeEditOrDrag) {
                                                val animatedNudge by animateFloatAsState(
                                                    targetValue = when (targetHoverAction) {
                                                        DragDropAction.MOVE_BEFORE -> with(density) { 10.dp.toPx() }
                                                        DragDropAction.MOVE_AFTER -> with(density) { -10.dp.toPx() }
                                                        else -> 0f
                                                    },
                                                    animationSpec = GlassMotion.snappy(snapshot.reduceMotion),
                                                    label = "nudge_${item.id}"
                                                )
                                                animatedNudge
                                            } else 0f

                                            val itemW = cellW * placed.spanX + colGap * (placed.spanX - 1)
                                            val itemH = cellH * placed.spanY + rowGap * (placed.spanY - 1)
                                            val xOff = (cellW + colGap) * placed.cellX
                                            val yOff = (cellH + rowGap) * placed.cellY

                                            Box(
                                                modifier = Modifier
                                                    .offset(x = xOff, y = yOff)
                                                    .size(width = itemW, height = itemH),
                                                contentAlignment = Alignment.TopCenter
                                            ) {
                                                when (item.type) {
                                                    "WIDGET" -> {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxSize()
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
                                                                    rotationZ = jiggleState.value * jiggleDir * 0.35f
                                                                    scaleX = editItemScale
                                                                    scaleY = editItemScale
                                                                }
                                                        ) {
                                                            GlassBuiltInWidget(
                                                                kind = item.widgetKind ?: "clock",
                                                                weatherState = weatherState,
                                                                notesText = notesText,
                                                                onNotesChange = onNotesChange,
                                                                speedDialContacts = speedDialContacts,
                                                                onSpeedDialSlotClick = { slotIdx, existing ->
                                                                    if (!guestModeEnabled) {
                                                                        editingSpeedDialSlot = slotIdx to existing
                                                                    }
                                                                },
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
                                                        val folder = item.parentFolderId?.let { foldersById[it] }
                                                        if (folder != null) {
                                                            val folderItems = folderChildrenMap[folder.id].orEmpty()
                                                            val isResizingThisFolder = resizingFolderItemId == item.id
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .onGloballyPositioned { coords ->
                                                                        itemBoundsMap[item.id] = coords.boundsInRoot()
                                                                    }
                                                                    .appItemGestureHandler(
                                                                        item = item,
                                                                        isEditModeProvider = { latestEditMode.value },
                                                                        hapticStrength = snapshot.hapticStrength,
                                                                        view = view,
                                                                        getBoundsInRoot = { itemBoundsMap[item.id] },
                                                                        onTouchStateChanged = { touchGuard.isChildPressed = it },
                                                                        onTap = {
                                                                            if (isResizingThisFolder) {
                                                                                onSetResizingFolderItemId(null)
                                                                            } else {
                                                                                onOpenFolder(folder.id)
                                                                            }
                                                                        },
                                                                        onLongPressOnly = {
                                                                            onSetResizingFolderItemId(null)
                                                                            onSetQuickActionItem(item)
                                                                        },
                                                                        onDragStart = { dragged, startPos ->
                                                                            onSetResizingFolderItemId(null)
                                                                            onSetQuickActionItem(null)
                                                                            dragFingerPosState.value = startPos
                                                                            draggingItem = dragged
                                                                        },
                                                                        onDragMove = { _ -> },
                                                                        onDragEnd = { commitActiveDrop() },
                                                                        onDragCancel = { draggingItem = null }
                                                                    )
                                                                    .graphicsLayer {
                                                                        alpha = if (isBeingDragged) 0.16f else 1f
                                                                        translationX = nudgeOffsetPx
                                                                        rotationZ = if (isResizingThisFolder) 0f else jiggleState.value * jiggleDir
                                                                        scaleX = editItemScale
                                                                        scaleY = editItemScale
                                                                    },
                                                                contentAlignment = Alignment.TopCenter
                                                            ) {
                                                                FolderMiniIcon(
                                                                    folder = folder,
                                                                    itemsInside = folderItems,
                                                                    iconBitmaps = iconBitmaps,
                                                                    onClick = { onOpenFolder(folder.id) },
                                                                    spanX = placed.spanX,
                                                                    spanY = placed.spanY,
                                                                    maxCols = gridCols,
                                                                    maxRows = minOf(4, gridRows),
                                                                    maxIconDp = effectiveIconDp.value,
                                                                    cellHeightDp = cellH.value,
                                                                    rowGapDp = rowGap.value,
                                                                    dragStepPxX = with(density) { (cellW + colGap).toPx() },
                                                                    dragStepPxY = with(density) { (cellH + rowGap).toPx() },
                                                                    isResizing = isResizingThisFolder,
                                                                    isEditMode = isEditMode,
                                                                    showResizeHandle = isResizingThisFolder || isEditMode,
                                                                    isDropTarget = targetHoverAction == DragDropAction.ADD_TO_FOLDER,
                                                                    enableClick = false,
                                                                    onLaunchChildItem = { child -> onLaunchHomeItem(child, null) },
                                                                    onTakeOutChildItem = { child ->
                                                                        onMoveOutFolder(child)
                                                                        Toast.makeText(context, "Moved to Home", Toast.LENGTH_SHORT).show()
                                                                    },
                                                                    onUngroupFolder = {
                                                                        onUngroupFolder(item)
                                                                        Toast.makeText(context, "Folder removed — apps kept on Home", Toast.LENGTH_SHORT).show()
                                                                    },
                                                                    onChildTouchStateChanged = { touchGuard.isChildPressed = it },
                                                                    onDragOutChildItemStart = { child, startPos ->
                                                                        onSetQuickActionItem(null)
                                                                        dragFingerPosState.value = startPos
                                                                        draggingItem = child
                                                                    },
                                                                    onDragOutChildItemEnd = { commitActiveDrop() },
                                                                    onDragOutChildItemCancel = { draggingItem = null },
                                                                    onResizeStart = { isCornerResizing = true },
                                                                    onCommitResize = { sx, sy -> onResizeFolderItem(item, sx, sy) },
                                                                    onResizeEnd = { isCornerResizing = false }
                                                                )
                                                            }
                                                        }
                                                    }

                                                    else -> {
                                                        val app = appsByPkg[item.packageName]
                                                        val label = item.labelOverride ?: app?.label ?: item.packageName
                                                        val bmp = iconBitmaps["${item.packageName}/${item.className}"]
                                                        val imageBitmap = remember(bmp) { bmp?.asImageBitmap() }
                                                        val badgeCount = notificationCounts[item.packageName] ?: 0
                                                        val labelColor = when (snapshot.iconLabelColorMode) {
                                                            "white" -> Color.White
                                                            "black" -> Color(0xFF111113)
                                                            else -> if (snapshot.dynamicWallpaperLuminance > 0.65f) Color(0xFF111113) else Color.White
                                                        }
                                                        var iconRect = remember(item.id) { android.graphics.Rect() }

                                                        Box(modifier = Modifier.fillMaxSize()) {
                                                            if (targetHoverAction == DragDropAction.MOVE_BEFORE) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .align(Alignment.CenterStart)
                                                                        .width(3.dp)
                                                                        .height(effectiveIconDp)
                                                                        .clip(CircleShape)
                                                                        .background(Color.White)
                                                                )
                                                            } else if (targetHoverAction == DragDropAction.MOVE_AFTER) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .align(Alignment.CenterEnd)
                                                                        .width(3.dp)
                                                                        .height(effectiveIconDp)
                                                                        .clip(CircleShape)
                                                                        .background(Color.White)
                                                                )
                                                            }

                                                            Column(
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .onGloballyPositioned { coords ->
                                                                        itemBoundsMap[item.id] = coords.boundsInRoot()
                                                                        val b = coords.boundsInWindow()
                                                                        iconRect = android.graphics.Rect(
                                                                            b.left.roundToInt(),
                                                                            b.top.roundToInt(),
                                                                            b.right.roundToInt(),
                                                                            b.bottom.roundToInt()
                                                                        )
                                                                    }
                                                                    .glassPressScale()
                                                                    .appItemGestureHandler(
                                                                        item = item,
                                                                        isEditModeProvider = { latestEditMode.value },
                                                                        hapticStrength = snapshot.hapticStrength,
                                                                        view = view,
                                                                        getBoundsInRoot = { itemBoundsMap[item.id] },
                                                                        onTouchStateChanged = { touchGuard.isChildPressed = it },
                                                                        onTap = { onLaunchHomeItem(item, iconRect) },
                                                                        onLongPressOnly = { onSetQuickActionItem(item) },
                                                                        onDragStart = { dragged, startPos ->
                                                                            onSetQuickActionItem(null)
                                                                            dragFingerPosState.value = startPos
                                                                            draggingItem = dragged
                                                                        },
                                                                        onDragMove = { _ -> },
                                                                        onDragEnd = { commitActiveDrop() },
                                                                        onDragCancel = { draggingItem = null }
                                                                    )
                                                                    .graphicsLayer {
                                                                        alpha = if (isBeingDragged) 0.16f else 1f
                                                                        translationX = nudgeOffsetPx
                                                                        rotationZ = jiggleState.value * jiggleDir
                                                                        scaleX = editItemScale
                                                                        scaleY = editItemScale
                                                                    },
                                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                                verticalArrangement = Arrangement.Top
                                                            ) {
                                                                Box(
                                                                    contentAlignment = Alignment.Center,
                                                                    modifier = if (targetHoverAction == DragDropAction.CREATE_FOLDER) {
                                                                        Modifier
                                                                            .clip(RoundedCornerShape(20.dp))
                                                                            .background(snapshot.effectiveAccentColor().copy(alpha = 0.28f))
                                                                            .border(2.2.dp, Color.White, RoundedCornerShape(20.dp))
                                                                            .padding(5.dp)
                                                                    } else Modifier
                                                                ) {
                                                                    if (imageBitmap != null) {
                                                                        Image(
                                                                            bitmap = imageBitmap,
                                                                            contentDescription = label,
                                                                            modifier = Modifier.size(effectiveIconDp)
                                                                        )
                                                                    } else {
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .size(effectiveIconDp - 2.dp)
                                                                                .clip(RoundedCornerShape(16.dp))
                                                                                .background(Color(0xFF181920)),
                                                                            contentAlignment = Alignment.Center
                                                                        ) {
                                                                            Text(
                                                                                text = label.take(1).uppercase(),
                                                                                color = Color.White,
                                                                                style = textStyles.title2
                                                                            )
                                                                        }
                                                                    }

                                                                    if (isEditMode && !isBeingDragged) {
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
                                                                    } else if (!isEditMode && snapshot.showNotificationDots && badgeCount > 0) {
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
                                                                    Spacer(Modifier.height(if (cellH < 64.dp) 1.dp else 2.dp))
                                                                    Text(
                                                                        text = label,
                                                                        color = labelColor,
                                                                        style = if (cellH < 64.dp) textStyles.caption2 else textStyles.caption1,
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
                            }
                        }
                    }
                }

                // Isolated Page Indicator Pill (only this small pill recomposes on page change)
                HomePageIndicatorPill(
                    pagerState = pagerState,
                    pageCount = visiblePages.size,
                    reduceMotion = snapshot.reduceMotion,
                    onGoogleTap = { scope.launch { pagerState.animateScrollToPage(0) } },
                    onSearch = { onSetSearchOpen(true) },
                    onOverview = { onSetPageOverviewOpen(true) }
                )

                // Floating Glass Dock (isolated visibility so page swipes never recompose the home grid)
                HomeDockContainer(
                    pagerState = pagerState,
                    homePageCount = visiblePages.size
                ) {
                    Box(
                        modifier = Modifier.onGloballyPositioned { coords ->
                            dockBoundsInRoot = coords.boundsInRoot()
                        }
                    ) {
                        Dock(
                            dockItems = dockItems,
                            installedApps = installedApps,
                            iconBitmaps = iconBitmaps,
                            isEditMode = isEditMode,
                            notificationCounts = notificationCounts,
                            onAppClick = onLaunchHomeItem,
                            onAppLongClick = { onSetQuickActionItem(it) },
                            onRemoveClick = onRemoveHomeItem,
                            draggedItemId = draggingItem?.id,
                            hoveredTargetId = currentDropHit?.target?.takeIf { it.isDock }?.id,
                            onItemBoundsChanged = { id, rect -> itemBoundsMap[id] = rect },
                            onChildTouchStateChanged = { touchGuard.isChildPressed = it },
                            onItemDragStart = { dragged, startPos ->
                                onSetQuickActionItem(null)
                                dragFingerPosState.value = startPos
                                draggingItem = dragged
                            },
                            onItemDragMove = { _ -> },
                            onItemDragEnd = { commitActiveDrop() },
                            onItemDragCancel = { draggingItem = null }
                        )
                    }
                }
            }
        }

        // Edge page switch indicators when dragging an app
        if (draggingItem != null) {
            if (pagerState.currentPage > 1) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 4.dp)
                        .size(width = 24.dp, height = 96.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (edgeDirection == -1) Color.White.copy(alpha = 0.28f)
                            else Color.Black.copy(alpha = 0.25f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous page",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (pagerState.currentPage in 1..visiblePages.size) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp)
                        .size(width = 24.dp, height = 96.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (edgeDirection == 1) Color.White.copy(alpha = 0.28f)
                            else Color.Black.copy(alpha = 0.25f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next page",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Floating Dragged Icon Ghost Layer (graphicsLayer avoids layout measure per frame -> 120fps)
        val liftedItem = draggingItem
        if (liftedItem != null) {
            val iconHalfPx = with(density) { ((gridIconDp + 10.dp) / 2).toPx() }
            val liftedBmp = iconBitmaps["${liftedItem.packageName}/${liftedItem.className}"]
            val liftedImg = remember(liftedBmp) { liftedBmp?.asImageBitmap() }
            val liftedApp = appsByPkg[liftedItem.packageName]
            val liftedLabel = liftedItem.labelOverride ?: liftedApp?.label ?: liftedItem.packageName
            Column(
                modifier = Modifier
                    .graphicsLayer {
                        val fingerPos = dragFingerPosState.value
                        translationX = fingerPos.x - rootOrigin.x - iconHalfPx
                        translationY = fingerPos.y - rootOrigin.y - iconHalfPx
                        scaleX = 1.18f
                        scaleY = 1.18f
                        alpha = 0.96f
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(gridIconDp + 10.dp)
                        .shadow(18.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black, spotColor = Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (liftedImg != null) {
                        Image(
                            bitmap = liftedImg,
                            contentDescription = liftedLabel,
                            modifier = Modifier.size(gridIconDp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(gridIconDp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF1A1B22)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = liftedLabel.take(1).uppercase(),
                                color = Color.White,
                                style = textStyles.title2
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                val activeDropAction = currentDropHit?.action
                val ghostChipBg = when (activeDropAction) {
                    DragDropAction.CREATE_FOLDER, DragDropAction.ADD_TO_FOLDER -> snapshot.effectiveAccentColor().copy(alpha = 0.92f)
                    else -> Color.Black.copy(alpha = 0.55f)
                }
                val ghostChipText = when (activeDropAction) {
                    DragDropAction.CREATE_FOLDER -> "Drop for Folder"
                    DragDropAction.ADD_TO_FOLDER -> "Add to Folder"
                    else -> liftedLabel
                }
                Text(
                    text = ghostChipText,
                    color = Color.White,
                    style = textStyles.caption2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ghostChipBg)
                        .padding(horizontal = 9.dp, vertical = 2.dp)
                )
            }
        }

        // Open Folder Modal with smooth unified enter & exit transition
        var lastOpenFolder by remember { mutableStateOf<FolderEntity?>(null) }
        val activeFolder = openFolderId?.let { id -> foldersById[id] }
        if (activeFolder != null) {
            lastOpenFolder = activeFolder
        }
        val displayFolder = activeFolder ?: lastOpenFolder
        AnimatedVisibility(
            visible = activeFolder != null && displayFolder != null,
            enter = fadeIn(tween(170)),
            exit = fadeOut(tween(145))
        ) {
            if (displayFolder != null) {
                val availableAppsToAdd = remember(homeItems, effectiveHiddenApps, appsByPkg) {
                    homeItems
                        .filter {
                            it.type == "APP" &&
                                it.parentFolderId == null &&
                                !effectiveHiddenApps.contains(it.packageName)
                        }
                        .sortedBy {
                            (it.labelOverride ?: appsByPkg[it.packageName]?.label ?: it.packageName)
                                .lowercase(Locale.getDefault())
                        }
                }
                FolderOverlayModal(
                    folder = displayFolder,
                    itemsInside = folderChildrenMap[displayFolder.id].orEmpty(),
                    installedApps = installedApps,
                    iconBitmaps = iconBitmaps,
                    isEditMode = isEditMode,
                    availableAppsToAdd = availableAppsToAdd,
                    onAddToFolder = { candidate -> onAddToFolder(candidate, displayFolder.id) },
                    onRename = { onRenameFolder(displayFolder, it) },
                    onLaunchItem = { item -> onLaunchHomeItem(item, null) },
                    onMoveOutToHome = onMoveOutFolder,
                    onDragOutToHome = { item, fingerPos ->
                        onOpenFolder(null)
                        dragFingerPosState.value = fingerPos
                        draggingItem = item
                    },
                    onDismiss = { onOpenFolder(null) },
                    cardModifier = Modifier.animateEnterExit(
                        enter = scaleIn(
                            initialScale = 0.78f,
                            animationSpec = GlassMotion.snappy(snapshot.reduceMotion)
                        ) + fadeIn(tween(170)),
                        exit = scaleOut(
                            targetScale = 0.80f,
                            animationSpec = tween(145)
                        ) + fadeOut(tween(130))
                    )
                )
            }
        }

        // Optional fallback internal Quick Action overlay if caller doesn't hoist above blur layer
        if (renderQuickActionOverlayInternally) {
            AnimatedVisibility(
                visible = quickActionItem != null,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(130))
            ) {
                if (quickActionItem != null) {
                    val isFolder = quickActionItem.type == "FOLDER"
                    val folderEntity = if (isFolder) quickActionItem.parentFolderId?.let { foldersById[it] } else null
                    val folderItems = if (folderEntity != null) folderChildrenMap[folderEntity.id].orEmpty() else emptyList()
                    val app = appsByPkg[quickActionItem.packageName]
                    val label = folderEntity?.title ?: quickActionItem.labelOverride ?: app?.label ?: quickActionItem.packageName
                    QuickActionSpotlightOverlay(
                        item = quickActionItem,
                        displayLabel = label,
                        iconBitmap = iconBitmaps["${quickActionItem.packageName}/${quickActionItem.className}"],
                        shortcuts = if (isFolder) emptyList() else getAppShortcuts(quickActionItem.packageName),
                        useInternalBlurBackdrop = true,
                        folder = folderEntity,
                        folderItems = folderItems,
                        iconBitmaps = iconBitmaps,
                        onLaunchApp = {
                            if (folderEntity != null) {
                                onOpenFolder(folderEntity.id)
                            } else {
                                onLaunchHomeItem(quickActionItem, null)
                            }
                            onSetQuickActionItem(null)
                        },
                        onLaunchShortcut = { sc ->
                            onLaunchShortcut(sc)
                            onSetQuickActionItem(null)
                        },
                        onRenameAndEditIcon = {
                            onSetEditingAppItem(quickActionItem)
                            onSetQuickActionItem(null)
                        },
                        onCustomizeFolderResize = {
                            onSetResizingFolderItemId(quickActionItem.id)
                            onSetQuickActionItem(null)
                        },
                        onEditFolderAppearance = {
                            if (folderEntity != null) onSetEditingFolderId(folderEntity.id)
                            onSetQuickActionItem(null)
                        },
                        onUngroupFolder = {
                            onUngroupFolder(quickActionItem)
                            onSetQuickActionItem(null)
                        },
                        onEnterEditMode = {
                            onSetEditMode(true)
                            onSetQuickActionItem(null)
                        },
                        onCreateSingleFolder = onCreateSingleFolder?.let { cb ->
                            {
                                cb(quickActionItem)
                                onSetQuickActionItem(null)
                            }
                        },
                        onOpenCustomize = {
                            onSetQuickActionItem(null)
                            onSetShowCustomizeSheet(true)
                        },
                        onPinGlassShortcut = {
                            onPinGlassShortcut(quickActionItem, label)
                            onSetQuickActionItem(null)
                        },
                        onShareApp = {
                            onShareApp(quickActionItem.packageName, label)
                            onSetQuickActionItem(null)
                        },
                        onOpenAppInfo = {
                            onOpenAppInfo(quickActionItem.packageName)
                            onSetQuickActionItem(null)
                        },
                        onRemoveFromHome = {
                            onRemoveHomeItem(quickActionItem)
                            onSetQuickActionItem(null)
                        },
                        onUninstall = {
                            onRequestUninstall(quickActionItem.packageName)
                            onSetQuickActionItem(null)
                        },
                        onDismiss = { onSetQuickActionItem(null) }
                    )
                }
            }
        }

        // Customize Folder Name, Glass Tint Color & Quick Sizes Dialog
        val activeEditFolder = editingFolderId?.let { foldersById[it] }
        val activeEditFolderItem = activeEditFolder?.let { fe -> homeItems.find { it.type == "FOLDER" && it.parentFolderId == fe.id } }
        if (activeEditFolder != null) {
            CustomizeFolderDialog(
                folder = activeEditFolder,
                folderItem = activeEditFolderItem,
                onSave = { newTitle, newColorHex ->
                    onUpdateFolderAppearance(activeEditFolder, newTitle, newColorHex)
                    onSetEditingFolderId(null)
                },
                onQuickResize = { sx, sy ->
                    if (activeEditFolderItem != null) {
                        onResizeFolderItem(activeEditFolderItem, sx, sy)
                    }
                },
                onStartCornerDragResize = {
                    if (activeEditFolderItem != null) {
                        onSetResizingFolderItemId(activeEditFolderItem.id)
                    }
                    onSetEditingFolderId(null)
                },
                onDismiss = { onSetEditingFolderId(null) }
            )
        }

        // Per-App Rename & Custom Icon Dialog
        val activeEditApp = editingAppItem
        if (activeEditApp != null) {
            val defaultAppLabel = appsByPkg[activeEditApp.packageName]?.label ?: activeEditApp.packageName
            val curBmp = iconBitmaps["${activeEditApp.packageName}/${activeEditApp.className}"]
            EditAppAppearanceDialog(
                item = activeEditApp,
                defaultLabel = defaultAppLabel,
                currentBitmap = curBmp,
                onSave = { newLabel, styleOverride, customUri, reset ->
                    onCustomizeAppItem(activeEditApp, newLabel, styleOverride, customUri, reset)
                    onSetEditingAppItem(null)
                },
                onDismiss = { onSetEditingAppItem(null) }
            )
        }

        // iPhone iOS 18 Customize Icons Bottom Sheet (Small / Large + Icon Style + Dark Mode)
        AnimatedVisibility(
            visible = showCustomizeSheet,
            enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(150)) + slideOutVertically { it / 2 }
        ) {
            HomeCustomizeBottomSheet(
                snapshot = snapshot,
                onUpdateAppearance = onUpdateAppearance,
                onApplyGridPreset = { cols, rows ->
                    if (onApplyGridPreset != null) {
                        onApplyGridPreset(cols, rows)
                    } else {
                        onUpdateAppearance { it.copy(gridColumns = cols, gridRows = rows) }
                    }
                },
                onOrganizeSmartFolders = {
                    onOrganizeSmartFolders()
                    onSetShowCustomizeSheet(false)
                    Toast.makeText(context, "Apps organized into Smart Folders", Toast.LENGTH_SHORT).show()
                },
                onOpenFullStudio = {
                    onSetShowCustomizeSheet(false)
                    context.launchGlassActivity(
                        Intent(context, MainActivity::class.java).apply {
                            putExtra("route", "icons")
                        }
                    )
                },
                onDismiss = { onSetShowCustomizeSheet(false) }
            )
        }

        AnimatedVisibility(
            visible = isSearchOpen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140))
        ) {
            SearchOverlay(
                installedApps = installedApps,
                hiddenPackages = effectiveHiddenApps,
                hideSettingsTargets = guestModeEnabled,
                iconBitmaps = iconBitmaps,
                recentSearches = recentSearches,
                onAddRecentSearch = onAddRecentSearch,
                onClearRecentSearches = onClearRecentSearches,
                onOpenStandBy = onOpenStandBy,
                onLaunchApp = { app -> onLaunchApp(app, null) },
                onDismiss = { onSetSearchOpen(false) }
            )
        }

        AnimatedVisibility(
            visible = isWidgetGalleryOpen && !guestModeEnabled,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.94f)
        ) {
            WidgetGallerySheet(
                onAddBuiltInWidget = { kind, sx, sy ->
                    val homeIdx = (pagerState.currentPage - 1).coerceIn(0, visiblePages.lastIndex)
                    val pg = visiblePages.getOrNull(homeIdx)?.pageIndex ?: 0
                    onAddBuiltInWidget(kind, sx, sy, pg)
                },
                onDismiss = { onSetWidgetGalleryOpen(false) }
            )
        }

        AnimatedVisibility(
            visible = isPageOverviewOpen && !guestModeEnabled,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.94f)
        ) {
            PageOverviewDialog(
                pages = pages.ifEmpty { listOf(PageEntity(0)) },
                onToggleVisibility = onTogglePageVisibility,
                onAddPage = onAddPage,
                onSelectPage = { idx ->
                    scope.launch { pagerState.animateScrollToPage((idx + 1).coerceIn(1, visiblePages.size)) }
                },
                onDismiss = { onSetPageOverviewOpen(false) }
            )
        }

        val activeSpeedDialEdit = editingSpeedDialSlot
        if (activeSpeedDialEdit != null && !guestModeEnabled) {
            SpeedDialEditorDialog(
                slotIndex = activeSpeedDialEdit.first,
                existing = activeSpeedDialEdit.second,
                onSave = { updated ->
                    onSaveSpeedDialContact(updated)
                    editingSpeedDialSlot = null
                },
                onDelete = { slot ->
                    onRemoveSpeedDialContact(slot)
                    editingSpeedDialSlot = null
                },
                onDismiss = { editingSpeedDialSlot = null }
            )
        }

        AnimatedVisibility(
            visible = !guestModeEnabled && !isDefaultLauncher && !startupPopupDismissed && !isEditMode &&
                openFolderId == null && !isSearchOpen && !isWidgetGalleryOpen && !isPageOverviewOpen && !showCustomizeSheet,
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
private fun HomeCustomizeBottomSheet(
    snapshot: ThemeSnapshot,
    onUpdateAppearance: ((ThemeSnapshot) -> ThemeSnapshot) -> Unit,
    onApplyGridPreset: (Int, Int) -> Unit,
    onOrganizeSmartFolders: () -> Unit,
    onOpenFullStudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    val isDark = LocalIsDarkTheme.current
    val accent = snapshot.effectiveAccentColor()
    val isLargeMode = snapshot.iconSizeScale >= 1.15f && !snapshot.showIconLabels

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(14.dp)
                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK)
                .clickable(enabled = false) {}
                .testTag("home_customize_sheet")
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Customize", color = Color.White, style = textStyles.title3)
                    Text("iOS 18 Icon Size & Look", color = Color.White.copy(alpha = 0.68f), style = textStyles.caption1)
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Done", color = Color.White, style = textStyles.caption1)
                }
            }

            // Small vs Large iPhone-style Size Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SizeChoicePill(
                    title = "Small",
                    subtitle = "With app labels",
                    selected = !isLargeMode,
                    accent = accent,
                    modifier = Modifier.weight(1f).testTag("customize_size_small"),
                    onClick = {
                        onUpdateAppearance {
                            it.copy(iconSizeScale = 0.98f, showIconLabels = true)
                        }
                    }
                )
                SizeChoicePill(
                    title = "Large",
                    subtitle = "Bold iOS 18 icons",
                    selected = isLargeMode,
                    accent = accent,
                    modifier = Modifier.weight(1f).testTag("customize_size_large"),
                    onClick = {
                        onUpdateAppearance {
                            it.copy(iconSizeScale = 1.24f, showIconLabels = false)
                        }
                    }
                )
            }

            // Icon Pack Look Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple("Default", IconStyle.ORIGINAL, false),
                    Triple("Dark", IconStyle.IOS_DARK, true),
                    Triple("Glass", IconStyle.LIQUID_GLASS, false),
                    Triple("Tinted", IconStyle.TINTED_MONO, false),
                    Triple("Frost", IconStyle.FROSTED_TILE, false)
                ).forEach { (label, style, usePack) ->
                    val selected = snapshot.iconStyle == style && snapshot.useBuiltInIosDarkPack == usePack
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .glassPressScale(0.95f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) accent else Color.White.copy(alpha = 0.14f))
                            .clickable {
                                onUpdateAppearance {
                                    it.copy(iconStyle = style, useBuiltInIosDarkPack = usePack)
                                }
                            }
                            .testTag("customize_icon_${style.name.lowercase()}")
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = Color.White, style = textStyles.caption2, maxLines = 1)
                    }
                }
            }

            // Grid Size Presets (4x6, 4x8, 5x6, 4x5)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GridLayoutEngine.presets.forEach { preset ->
                    val selected = snapshot.gridColumns == preset.cols && snapshot.gridRows == preset.rows
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .glassPressScale(0.95f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) accent else Color.White.copy(alpha = 0.14f))
                            .clickable { onApplyGridPreset(preset.cols, preset.rows) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(preset.title, color = Color.White, style = textStyles.caption1, maxLines = 1)
                    }
                }
            }

            // One-Tap Liquid Glass Mood Vibes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple("Frost", 0xFF64D2FFL, GlassPreset.FROSTED),
                    Triple("Neon", 0xFFBF5AF2L, GlassPreset.LIQUID),
                    Triple("Amber", 0xFFFF9F0AL, GlassPreset.TINTED),
                    Triple("Mint", 0xFF30D158L, GlassPreset.CLEAR_GLASS)
                ).forEach { (moodLabel, hex, presetKind) ->
                    val activeMood = !snapshot.autoAccentFromWallpaper &&
                        snapshot.accentColorHex == hex &&
                        snapshot.glassPreset == presetKind
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .glassPressScale(0.95f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (activeMood) Color(hex).copy(alpha = 0.34f)
                                else Color.White.copy(alpha = 0.12f)
                            )
                            .border(
                                width = if (activeMood) 1.2.dp else 0.5.dp,
                                color = if (activeMood) Color(hex) else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                onUpdateAppearance {
                                    it.copy(
                                        autoAccentFromWallpaper = false,
                                        accentColorHex = hex,
                                        glassPreset = presetKind
                                    )
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(moodLabel, color = Color.White, style = textStyles.caption2, maxLines = 1)
                    }
                }
            }

            // Dark/Light + Smart Auto-Folders + Full Studio Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .glassPressScale(0.96f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable {
                            val nextMode = if (isDark) ThemeMode.LIGHT else ThemeMode.DARK
                            onUpdateAppearance { it.copy(themeMode = nextMode) }
                        }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        if (isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                        contentDescription = null,
                        tint = if (isDark) accent else Color(0xFFFFD60A),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isDark) "Dark" else "Light", color = Color.White, style = textStyles.caption2, maxLines = 1)
                }

                Row(
                    modifier = Modifier
                        .weight(1.25f)
                        .glassPressScale(0.96f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.28f))
                        .clickable(onClick = onOrganizeSmartFolders)
                        .testTag("customize_smart_folders_btn")
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Auto-Folders", color = Color.White, style = textStyles.caption2, maxLines = 1)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .glassPressScale(0.96f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(onClick = onOpenFullStudio)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Studio", color = Color.White, style = textStyles.caption2, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SpeedDialEditorDialog(
    slotIndex: Int,
    existing: SpeedDialContact?,
    onSave: (SpeedDialContact) -> Unit,
    onDelete: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val textStyles = LocalGlassTextStyles.current
    val snapshot = LocalThemeSnapshot.current
    val accent = snapshot.effectiveAccentColor()

    var selectedSlot by remember(slotIndex) { mutableIntStateOf(slotIndex.coerceIn(0, 3)) }
    var nameInput by remember(slotIndex, existing) { mutableStateOf(existing?.name ?: "") }
    var phoneInput by remember(slotIndex, existing) { mutableStateOf(existing?.phone ?: "") }
    var actionInput by remember(slotIndex, existing) { mutableStateOf(existing?.action ?: SpeedDialAction.CALL) }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val dataUri = result.data?.data ?: return@rememberLauncherForActivityResult
        runCatching {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(dataUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    if (nameIdx >= 0) {
                        val pickedName = cursor.getString(nameIdx)?.trim()
                        if (!pickedName.isNullOrBlank()) nameInput = pickedName
                    }
                    if (numIdx >= 0) {
                        val pickedNum = cursor.getString(numIdx)?.trim()
                        if (!pickedNum.isNullOrBlank()) phoneInput = pickedNum
                    }
                }
            }
        }.onFailure {
            Toast.makeText(context, "Could not read selected contact", Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK)
                .clickable(enabled = false) {}
                .padding(18.dp)
                .testTag("speed_dial_editor_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Speed Dial Contact · Slot ${selectedSlot + 1}", color = Color.White, style = textStyles.title3)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (0..3).forEach { s ->
                    val active = selectedSlot == s
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) accent else Color.White.copy(alpha = 0.14f))
                            .clickable { selectedSlot = s }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Slot ${s + 1}", color = Color.White, style = textStyles.caption2)
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val pickIntent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                    runCatching { contactPickerLauncher.launch(pickIntent) }
                        .onFailure {
                            Toast.makeText(context, "Contacts picker unavailable — enter details manually", Toast.LENGTH_SHORT).show()
                        }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pick from Phone Contacts (No Permission Needed)")
            }

            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text("Contact Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = phoneInput,
                onValueChange = { phoneInput = it },
                label = { Text("Phone Number (e.g. +923001234567)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Tap Action", color = Color.White.copy(alpha = 0.82f), style = textStyles.caption1)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(SpeedDialAction.CALL, "Call", Icons.Rounded.Call),
                    Triple(SpeedDialAction.WHATSAPP, "WhatsApp", Icons.Rounded.Sms),
                    Triple(SpeedDialAction.SMS, "SMS", Icons.Rounded.Sms)
                ).forEach { (act, lbl, ico) ->
                    val active = actionInput == act
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) accent else Color.White.copy(alpha = 0.14f))
                            .clickable { actionInput = act }
                            .padding(vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(ico, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(lbl, color = Color.White, style = textStyles.caption2)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (existing != null) {
                    TextButton(onClick = { onDelete(selectedSlot) }, modifier = Modifier.weight(1f)) {
                        Text("Clear", color = Color(0xFFFF453A))
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel", color = Color.White)
                }
                Button(
                    onClick = {
                        val cleanPhone = phoneInput.trim()
                        val cleanName = nameInput.trim().ifBlank { cleanPhone }
                        if (cleanPhone.isBlank()) {
                            Toast.makeText(context, "Enter a phone number", Toast.LENGTH_SHORT).show()
                        } else {
                            onSave(
                                SpeedDialContact(
                                    slotIndex = selectedSlot,
                                    name = cleanName,
                                    phone = cleanPhone,
                                    action = actionInput
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1.2f)
                ) {
                    Text("Save")
                }
            }
        }
    }
}

@Composable
private fun SizeChoicePill(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    Column(
        modifier = modifier
            .glassPressScale(0.96f)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = Color.White, style = textStyles.headline)
        Text(subtitle, color = Color.White.copy(alpha = 0.72f), style = textStyles.caption2)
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

@Composable
private fun EditAppAppearanceDialog(
    item: HomeItemEntity,
    defaultLabel: String,
    currentBitmap: Bitmap?,
    onSave: (customLabel: String?, styleOverride: IconStyle?, customImageUri: Uri?, resetToDefault: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    val snapshot = LocalThemeSnapshot.current
    val accent = snapshot.effectiveAccentColor()
    var labelInput by remember(item.id) { mutableStateOf(item.labelOverride ?: defaultLabel) }
    var selectedStyle by remember(item.id) { mutableStateOf<IconStyle?>(null) }
    var pickedPhotoUri by remember(item.id) { mutableStateOf<Uri?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pickedPhotoUri = uri
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedPhotoUri = uri
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK)
                .clickable(enabled = false) {}
                .padding(18.dp)
                .testTag("edit_app_appearance_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Edit App Name & Icon", color = Color.White, style = textStyles.title3)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val previewImg = remember(currentBitmap) { currentBitmap?.asImageBitmap() }
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF181920)),
                    contentAlignment = Alignment.Center
                ) {
                    if (pickedPhotoUri != null) {
                        AsyncImage(
                            model = pickedPhotoUri,
                            contentDescription = "Custom icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (previewImg != null) {
                        Image(
                            bitmap = previewImg,
                            contentDescription = labelInput,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(defaultLabel.take(1).uppercase(), color = Color.White, style = textStyles.title2)
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("image/*", "*/*")) },
                        modifier = Modifier.fillMaxWidth().testTag("import_icon_file_button")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (pickedPhotoUri != null) "Icon File Selected" else "Import Icon File")
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Choose Photo")
                    }
                }
            }

            OutlinedTextField(
                value = labelInput,
                onValueChange = { labelInput = it },
                label = { Text("Home Screen App Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_app_name_input")
            )

            Text("Icon Style Override", color = Color.White.copy(alpha = 0.85f), style = textStyles.caption1)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val styleChoices: List<Pair<IconStyle?, String>> = listOf(
                    null to "Theme Default",
                    IconStyle.ORIGINAL to "Original",
                    IconStyle.IOS_DARK to "iOS Dark",
                    IconStyle.LIQUID_GLASS to "Liquid Glass",
                    IconStyle.FROSTED_TILE to "Frosted",
                    IconStyle.TINTED_MONO to "Mono"
                )
                styleChoices.forEach { (st, title) ->
                    val active = selectedStyle == st
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) accent else Color.White.copy(alpha = 0.14f))
                            .clickable { selectedStyle = st }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(title, color = Color.White, style = textStyles.caption2)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = { onSave(null, null, null, true) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Reset", color = Color(0xFFFF453A))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel", color = Color.White)
                }
                Button(
                    onClick = {
                        val finalLabel = if (labelInput.trim() == defaultLabel.trim()) null else labelInput.trim()
                        onSave(finalLabel, selectedStyle, pickedPhotoUri, false)
                    },
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("edit_app_save_button")
                ) {
                    Text("Save")
                }
            }
        }
    }
}

@Composable
fun QuickActionSpotlightOverlay(
    item: HomeItemEntity,
    displayLabel: String,
    iconBitmap: Bitmap?,
    shortcuts: List<android.content.pm.ShortcutInfo>,
    useInternalBlurBackdrop: Boolean,
    folder: FolderEntity? = null,
    folderItems: List<HomeItemEntity> = emptyList(),
    iconBitmaps: Map<String, Bitmap> = emptyMap(),
    isAppLocked: Boolean = false,
    isAppHidden: Boolean = false,
    onLaunchApp: () -> Unit,
    onLaunchShortcut: (android.content.pm.ShortcutInfo) -> Unit,
    onRenameAndEditIcon: () -> Unit,
    onToggleAppLock: () -> Unit = {},
    onToggleHideApp: () -> Unit = {},
    onCustomizeFolderResize: () -> Unit = {},
    onEditFolderAppearance: () -> Unit = {},
    onUngroupFolder: () -> Unit = {},
    onEnterEditMode: () -> Unit,
    onCreateSingleFolder: (() -> Unit)? = null,
    onOpenCustomize: () -> Unit,
    onPinGlassShortcut: () -> Unit,
    onShareApp: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onRemoveFromHome: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val spotlightImage = remember(iconBitmap) { iconBitmap?.asImageBitmap() }
    val isFolder = item.type == "FOLDER" && folder != null

    var animateOpen by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(item.id) { animateOpen = true }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("quick_action_spotlight_overlay"),
        contentAlignment = Alignment.Center
    ) {
        if (useInternalBlurBackdrop) {
            BlurredBackdropLayer(heavyBlur = true, scrimAlpha = 0.58f, extraBlurDp = 28.dp)
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.44f))
            )
        }

        val appTileWidth = 96.dp
        val menuWidth = (maxWidth - appTileWidth - 48.dp).coerceIn(190.dp, 242.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Centered App or Folder Spotlight Tile
            AnimatedVisibility(
                visible = animateOpen,
                enter = fadeIn(tween(160)) + scaleIn(
                    initialScale = 0.72f,
                    animationSpec = GlassMotion.bouncy(snapshot.reduceMotion)
                ),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f)
            ) {
                Column(
                    modifier = Modifier
                        .width(appTileWidth)
                        .glassPressScale(0.94f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onLaunchApp
                        )
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isFolder) {
                        val folderTint = if (folder.colorHex == 0x44FFFFFFL) null else Color(folder.colorHex.toInt())
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .shadow(22.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black, spotColor = Color.Black)
                                .liquidGlass(cornerRadius = 22.dp, tintLevel = GlassTintLevel.REGULAR, accentTint = folderTint)
                                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(22.dp))
                                .padding(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceEvenly
                            ) {
                                for (row in 0 until 3) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        for (col in 0 until 3) {
                                            val child = folderItems.getOrNull(row * 3 + col)
                                            val bmp = child?.let { iconBitmaps["${it.packageName}/${it.className}"] }
                                            val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
                                            if (imgBmp != null) {
                                                Image(
                                                    bitmap = imgBmp,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            } else if (child != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(17.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White.copy(alpha = 0.28f))
                                                )
                                            } else {
                                                Spacer(Modifier.size(17.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .shadow(22.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black, spotColor = Color.Black)
                                .clip(RoundedCornerShape(22.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (spotlightImage != null) {
                                Image(
                                    bitmap = spotlightImage,
                                    contentDescription = displayLabel,
                                    modifier = Modifier.size(76.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFF1A1B22)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = displayLabel.take(1).uppercase(),
                                        color = Color.White,
                                        style = textStyles.largeTitle
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = displayLabel,
                        color = Color.White,
                        style = textStyles.headline,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "Open",
                            color = Color.White.copy(alpha = 0.92f),
                            style = textStyles.caption2
                        )
                    }
                }
            }

            Spacer(Modifier.width(14.dp))

            // Animated Side Menu emerging cleanly from the side of the app/folder
            AnimatedVisibility(
                visible = animateOpen,
                enter = fadeIn(tween(180)) +
                    slideInHorizontally(
                        initialOffsetX = { -it / 3 },
                        animationSpec = GlassMotion.bouncy(snapshot.reduceMotion)
                    ) +
                    scaleIn(
                        initialScale = 0.78f,
                        transformOrigin = TransformOrigin(0f, 0.5f),
                        animationSpec = GlassMotion.bouncy(snapshot.reduceMotion)
                    ),
                exit = fadeOut(tween(120)) + slideOutHorizontally(targetOffsetX = { -it / 4 })
            ) {
                Column(
                    modifier = Modifier
                        .width(menuWidth)
                        .heightIn(max = 460.dp)
                        .shadow(24.dp, RoundedCornerShape(GlassRadii.xlarge), ambientColor = Color.Black, spotColor = Color.Black)
                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK)
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(GlassRadii.xlarge))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp, horizontal = 8.dp)
                        .testTag("quick_action_side_menu"),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (isFolder) {
                        QuickActionRow(Icons.Rounded.Tune, "Customize Folder (Resize)", onClick = onCustomizeFolderResize)
                        QuickActionRow(Icons.Rounded.Edit, "Rename & Color", onClick = onEditFolderAppearance)
                        QuickActionRow(Icons.Rounded.Apps, "Open Folder", onClick = onLaunchApp)
                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        QuickActionRow(Icons.Rounded.Edit, "Edit Home Screen", onClick = onEnterEditMode)
                        QuickActionRow(Icons.Rounded.Delete, "Ungroup Folder", tint = Color(0xFFFF453A), onClick = onUngroupFolder)
                    } else {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1 && shortcuts.isNotEmpty()) {
                            shortcuts.take(2).forEach { sc ->
                                QuickActionRow(
                                    icon = Icons.Rounded.Apps,
                                    label = sc.shortLabel?.toString() ?: "Shortcut",
                                    onClick = { onLaunchShortcut(sc) }
                                )
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.12f), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }

                        QuickActionRow(Icons.Rounded.Edit, "Customize Icon & Name", onClick = onRenameAndEditIcon)
                        QuickActionRow(
                            icon = if (isAppLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            label = if (isAppLocked) "Unlock App (PIN)" else "Lock App (PIN)",
                            onClick = onToggleAppLock
                        )
                        QuickActionRow(
                            icon = Icons.Rounded.VisibilityOff,
                            label = if (isAppHidden) "Unhide App" else "Hide App in Vault",
                            onClick = onToggleHideApp
                        )
                        if (onCreateSingleFolder != null) {
                            QuickActionRow(Icons.Rounded.FolderOpen, "Create Folder", onClick = onCreateSingleFolder)
                        }
                        QuickActionRow(Icons.Rounded.Edit, "Edit Home Screen", onClick = onEnterEditMode)
                        QuickActionRow(Icons.Rounded.Tune, "Customize Size", onClick = onOpenCustomize)
                        QuickActionRow(Icons.Rounded.PushPin, "Pin Shortcut", onClick = onPinGlassShortcut)

                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))

                        QuickActionRow(Icons.Rounded.Share, "Share App", onClick = onShareApp)
                        QuickActionRow(Icons.Rounded.Info, "App Info", onClick = onOpenAppInfo)
                        QuickActionRow(Icons.Rounded.Close, "Remove App", onClick = onRemoveFromHome)
                        QuickActionRow(Icons.Rounded.Delete, "Uninstall", tint = Color(0xFFFF453A), onClick = onUninstall)
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomizeFolderDialog(
    folder: FolderEntity,
    folderItem: HomeItemEntity?,
    onSave: (newTitle: String, newColorHex: Long) -> Unit,
    onQuickResize: (spanX: Int, spanY: Int) -> Unit,
    onStartCornerDragResize: () -> Unit,
    onDismiss: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    val snapshot = LocalThemeSnapshot.current
    val accent = snapshot.effectiveAccentColor()
    var titleInput by remember(folder.id) { mutableStateOf(folder.title) }
    var selectedColorHex by remember(folder.id) { mutableStateOf(folder.colorHex) }

    val colorChoices = remember {
        listOf(
            0x44FFFFFFL to "Clear",
            0x66121318L to "Obsidian",
            0x663A3F52L to "Titanium",
            0x6630D158L to "Emerald",
            0x66FF9F0AL to "Amber",
            0x66BF5AF2L to "Orchid",
            0x66FF375FL to "Crimson",
            0x660A84FFL to "Cobalt"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK)
                .clickable(enabled = false) {}
                .padding(18.dp)
                .testTag("customize_folder_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Customize Folder", color = Color.White, style = textStyles.title3)

            OutlinedTextField(
                value = titleInput,
                onValueChange = { titleInput = it },
                label = { Text("Folder Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Folder Size (Horizontal & Vertical)", color = Color.White.copy(alpha = 0.85f), style = textStyles.caption1)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple(1, 1, "1×1"),
                        Triple(2, 1, "2×1 Wide"),
                        Triple(3, 1, "3×1 Wide"),
                        Triple(4, 1, "4×1 Wide")
                    ).forEach { (sx, sy, title) ->
                        val active = folderItem?.spanX == sx && folderItem.spanY == sy
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accent else Color.White.copy(alpha = 0.14f))
                                .clickable { onQuickResize(sx, sy) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(title, color = Color.White, style = textStyles.caption2, maxLines = 1)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple(1, 2, "1×2 Tall"),
                        Triple(1, 3, "1×3 Tall"),
                        Triple(1, 4, "1×4 Tall"),
                        Triple(2, 2, "2×2 Box")
                    ).forEach { (sx, sy, title) ->
                        val active = folderItem?.spanX == sx && folderItem.spanY == sy
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accent else Color.White.copy(alpha = 0.14f))
                                .clickable { onQuickResize(sx, sy) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(title, color = Color.White, style = textStyles.caption2, maxLines = 1)
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onStartCornerDragResize,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Drag Corner Border Line to Resize")
            }

            Text("Folder Glass Tint", color = Color.White.copy(alpha = 0.85f), style = textStyles.caption1)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                colorChoices.forEach { (hex, name) ->
                    val selected = selectedColorHex == hex
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex.toInt()))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.3f),
                                    shape = CircleShape
                                )
                                .clickable { selectedColorHex = hex }
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(name, color = Color.White.copy(alpha = 0.78f), style = textStyles.caption2)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel", color = Color.White)
                }
                Button(
                    onClick = { onSave(titleInput, selectedColorHex) },
                    modifier = Modifier.weight(1.2f)
                ) {
                    Text("Save")
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeDockContainer(
    pagerState: PagerState,
    homePageCount: Int,
    content: @Composable () -> Unit
) {
    val showDock = pagerState.currentPage in 1..homePageCount
    AnimatedVisibility(
        visible = showDock,
        enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
        exit = fadeOut(tween(140)) + slideOutVertically { it / 2 }
    ) {
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomePageIndicatorPill(
    pagerState: PagerState,
    pageCount: Int,
    reduceMotion: Boolean,
    onGoogleTap: () -> Unit,
    onSearch: () -> Unit,
    onOverview: () -> Unit
) {
    val currentPage = pagerState.currentPage
    val activeHomeIndex = currentPage - 1
    val textStyles = LocalGlassTextStyles.current
    if (currentPage in 1..pageCount) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .glassPressScale(0.95f)
                    .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.ULTRA_THIN, useLiveBlur = false)
                    .combinedClickable(
                        onClick = onSearch,
                        onLongClick = onOverview
                    )
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.20f))
                        .clickable(onClick = onGoogleTap),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "G",
                        color = Color.White,
                        style = textStyles.caption2,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(Icons.Rounded.Search, contentDescription = "Spotlight Search", tint = Color.White, modifier = Modifier.size(12.dp))
                for (i in 0 until pageCount) {
                    val isActive = i == activeHomeIndex
                    val dotWidth by animateDpAsState(
                        targetValue = if (isActive) 16.dp else 6.dp,
                        animationSpec = GlassMotion.bouncy(reduceMotion),
                        label = "dot_w_$i"
                    )
                    Box(
                        modifier = Modifier
                            .width(dotWidth)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (isActive) 0.95f else 0.4f))
                    )
                }
            }
        }
    }
}
