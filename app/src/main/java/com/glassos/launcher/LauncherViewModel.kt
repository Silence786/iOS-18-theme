package com.glassos.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.glassos.data.FolderEntity
import com.glassos.data.HomeDao
import com.glassos.data.HomeItemEntity
import com.glassos.data.IconOverrideDao
import com.glassos.data.IconOverrideEntity
import com.glassos.data.PageEntity
import com.glassos.data.SettingsStore
import com.glassos.glass.IconStyle
import com.glassos.glass.ThemeSnapshot
import com.glassos.icons.IconEngine
import com.glassos.icons.ShortcutPinner
import com.glassos.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class InstalledApp(
    val packageName: String,
    val className: String,
    val label: String,
    val category: AppCategory,
    val userHandle: UserHandle,
    val isWorkProfile: Boolean
)

enum class AppCategory(val title: String) {
    SUGGESTIONS("Suggestions"),
    RECENTS("Recently Added"),
    SOCIAL("Social"),
    PRODUCTIVITY("Productivity"),
    GAMES("Games"),
    UTILITIES("Utilities"),
    ENTERTAINMENT("Entertainment"),
    FINANCE("Finance"),
    PHOTO_VIDEO("Photo & Video"),
    TRAVEL("Travel"),
    OTHER("Other")
}

data class WeatherState(
    val tempCelsius: Int = 22,
    val condition: String = "Clear Sky",
    val highCelsius: Int = 25,
    val lowCelsius: Int = 16,
    val city: String = "Local"
)

@OptIn(FlowPreview::class)
class LauncherViewModel(
    private val context: Context,
    private val homeDao: HomeDao,
    private val iconOverrideDao: IconOverrideDao,
    val settingsStore: SettingsStore,
    val iconEngine: IconEngine,
    val shortcutPinner: ShortcutPinner
) : ViewModel() {

    companion object {
        const val APPWIDGET_HOST_ID = 1024
    }

    val snapshot: StateFlow<ThemeSnapshot> = settingsStore.snapshot
    val hiddenApps: StateFlow<Set<String>> = settingsStore.hiddenApps
    val lockedApps: StateFlow<Set<String>> = settingsStore.lockedApps
    val notesText: StateFlow<String> = settingsStore.notesWidgetText
    val recentSearches: StateFlow<List<String>> = settingsStore.recentSearches

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val _iconBitmaps = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val iconBitmaps: StateFlow<Map<String, Bitmap>> = _iconBitmaps.asStateFlow()

    private val _isEditMode = MutableStateFlow(false)
    val isEditMode: StateFlow<Boolean> = _isEditMode.asStateFlow()

    private val _openFolderId = MutableStateFlow<Long?>(null)
    val openFolderId: StateFlow<Long?> = _openFolderId.asStateFlow()

    private val _isSearchOpen = MutableStateFlow(false)
    val isSearchOpen: StateFlow<Boolean> = _isSearchOpen.asStateFlow()

    private val _isNotificationShadeOpen = MutableStateFlow(false)
    val isNotificationShadeOpen: StateFlow<Boolean> = _isNotificationShadeOpen.asStateFlow()

    private val _isWidgetGalleryOpen = MutableStateFlow(false)
    val isWidgetGalleryOpen: StateFlow<Boolean> = _isWidgetGalleryOpen.asStateFlow()

    private val _isPageOverviewOpen = MutableStateFlow(false)
    val isPageOverviewOpen: StateFlow<Boolean> = _isPageOverviewOpen.asStateFlow()

    private val _quickActionItem = MutableStateFlow<HomeItemEntity?>(null)
    val quickActionItem: StateFlow<HomeItemEntity?> = _quickActionItem.asStateFlow()

    private val _editingAppItem = MutableStateFlow<HomeItemEntity?>(null)
    val editingAppItem: StateFlow<HomeItemEntity?> = _editingAppItem.asStateFlow()

    private val _resizingFolderItemId = MutableStateFlow<Long?>(null)
    val resizingFolderItemId: StateFlow<Long?> = _resizingFolderItemId.asStateFlow()

    private val _editingFolderId = MutableStateFlow<Long?>(null)
    val editingFolderId: StateFlow<Long?> = _editingFolderId.asStateFlow()

    private val _showCustomizeSheet = MutableStateFlow(false)
    val showCustomizeSheet: StateFlow<Boolean> = _showCustomizeSheet.asStateFlow()

    private val _weatherState = MutableStateFlow(WeatherState())
    val weatherState: StateFlow<WeatherState> = _weatherState.asStateFlow()

    val homeItems: StateFlow<List<HomeItemEntity>> = homeDao.observeAllItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderEntity>> = homeDao.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pages: StateFlow<List<PageEntity>> = homeDao.observePages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appWidgetManager: AppWidgetManager? by lazy {
        runCatching { AppWidgetManager.getInstance(context) }.getOrNull()
    }
    val appWidgetHost: AppWidgetHost by lazy {
        AppWidgetHost(context, APPWIDGET_HOST_ID)
    }

    private val launcherApps: LauncherApps? = context.getSystemService(LauncherApps::class.java)
    private val layoutMutex = Mutex()
    private var didCleanupDuplicates = false

    private val appsCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            viewModelScope.launch {
                homeDao.deleteByPackage(packageName)
                refreshInstalledApps()
            }
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            refreshInstalledApps()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            iconEngine.invalidatePackage(packageName)
            refreshInstalledApps()
        }

        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            refreshInstalledApps()
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            refreshInstalledApps()
        }
    }

    init {
        try {
            launcherApps?.registerCallback(appsCallback)
        } catch (t: Throwable) {
            Logger.w("LauncherVM", "Failed registering LauncherApps callback", t)
        }
        refreshInstalledApps()
        fetchOpenMeteoWeather()

        viewModelScope.launch {
            snapshot
                .map { it.gridColumns.coerceIn(3, 6) to it.gridRows.coerceIn(4, 8) }
                .distinctUntilChanged()
                .collect { (cols, rows) ->
                    layoutMutex.withLock {
                        if (homeDao.getAllItemsOnce().isNotEmpty()) {
                            GridLayoutEngine.normalizeOverflowToSidePages(homeDao, cols, rows)
                        }
                    }
                }
        }

        viewModelScope.launch {
            val iconSnapshotFlow = snapshot
                .map { s ->
                    listOf(
                        s.iconStyle,
                        s.iconShape,
                        s.themeMode,
                        s.useBuiltInIosDarkPack,
                        s.squircleExponent,
                        s.iconGloss,
                        s.iconRimLight,
                        s.iconInnerShadow,
                        s.iconGlyphScale,
                        s.iconPaddingDp,
                        s.iconSaturation,
                        s.effectiveAccentColor().value,
                        s.selectedIconPack,
                        s.legacyBgHandling
                    ) to s
                }
                .distinctUntilChanged { a, b -> a.first == b.first }
                .map { it.second }
                .debounce(120)

            combine(
                _installedApps,
                iconSnapshotFlow,
                iconEngine.cacheVersion
            ) { apps, snap, cacheVer ->
                Triple(apps, snap, cacheVer)
            }.collect { (apps, snap, _) ->
                regenerateIconsProgressively(apps, snap)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            launcherApps?.unregisterCallback(appsCallback)
        } catch (_: Throwable) {
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val um = context.getSystemService(UserManager::class.java)
            val profiles = um?.userProfiles ?: listOf(Process.myUserHandle())
            val myHandle = Process.myUserHandle()
            val list = mutableListOf<InstalledApp>()

            for (profile in profiles) {
                val activities = try {
                    launcherApps?.getActivityList(null, profile) ?: emptyList()
                } catch (_: Throwable) {
                    emptyList()
                }
                for (info in activities) {
                    val pkg = info.applicationInfo.packageName
                    if (pkg == context.packageName && info.componentName.className == LauncherActivity::class.java.name) {
                        continue
                    }
                    val label = info.label?.toString() ?: pkg
                    list.add(
                        InstalledApp(
                            packageName = pkg,
                            className = info.componentName.className,
                            label = label,
                            category = classifyApp(info.applicationInfo, label),
                            userHandle = profile,
                            isWorkProfile = profile != myHandle
                        )
                    )
                }
            }
            val seenPkg = HashSet<String>()
            val deduped = list.filter { app ->
                val dedupeKey = "${app.packageName}:${app.isWorkProfile}"
                seenPkg.add(dedupeKey)
            }.sortedBy { it.label.lowercase(Locale.getDefault()) }

            _installedApps.value = deduped
            deduplicateExistingHomeItemsIfNeeded()
            seedInitialLayoutIfEmpty(deduped)
            layoutMutex.withLock {
                GridLayoutEngine.normalizeOverflowToSidePages(
                    homeDao,
                    snapshot.value.gridColumns,
                    snapshot.value.gridRows
                )
            }
        }
    }

    private suspend fun deduplicateExistingHomeItemsIfNeeded() {
        if (didCleanupDuplicates) return
        layoutMutex.withLock {
            if (didCleanupDuplicates) return
            didCleanupDuplicates = true
            val existing = homeDao.getAllItemsOnce()
            if (existing.isEmpty()) return
            val seenApps = HashSet<String>()
            val duplicateIds = mutableListOf<Long>()
            for (item in existing) {
                if (item.type == "APP" && item.packageName.isNotBlank()) {
                    val key = "${item.packageName}:${item.userSerial}"
                    if (!seenApps.add(key)) {
                        duplicateIds.add(item.id)
                    }
                }
            }
            duplicateIds.forEach { homeDao.deleteItemById(it) }
        }
    }

    private suspend fun seedInitialLayoutIfEmpty(apps: List<InstalledApp>) = layoutMutex.withLock {
        if (homeDao.getAllItemsOnce().isNotEmpty() || apps.isEmpty()) return@withLock

        homeDao.insertPage(PageEntity(pageIndex = 0, hidden = false, sortOrder = 0))
        homeDao.insertPage(PageEntity(pageIndex = 1, hidden = false, sortOrder = 1))

        val initialItems = mutableListOf<HomeItemEntity>()

        // Dock (first 4 apps)
        apps.take(4).forEachIndexed { idx, app ->
            initialItems.add(
                HomeItemEntity(
                    type = "APP",
                    packageName = app.packageName,
                    className = app.className,
                    pageIndex = 0,
                    cellX = idx,
                    cellY = 0,
                    isDock = true
                )
            )
        }

        // Smart Stack + Weather built-in widgets on page 0 top
        initialItems.add(
            HomeItemEntity(
                type = "WIDGET",
                pageIndex = 0,
                cellX = 0,
                cellY = 0,
                spanX = 2,
                spanY = 2,
                widgetKind = "weather"
            )
        )
        initialItems.add(
            HomeItemEntity(
                type = "WIDGET",
                pageIndex = 0,
                cellX = 2,
                cellY = 0,
                spanX = 2,
                spanY = 2,
                widgetKind = "smart_stack"
            )
        )

        // Remaining apps paginated cleanly across cols x rows
        var page = 0
        var x = 0
        var y = 2
        val cols = snapshot.value.gridColumns.coerceIn(3, 6)
        val rows = snapshot.value.gridRows.coerceIn(4, 8)
        for (app in apps.drop(4)) {
            if (y >= rows) {
                page++
                x = 0
                y = 0
                if (page > 20) break
                homeDao.insertPage(PageEntity(pageIndex = page, hidden = false, sortOrder = page))
            }
            initialItems.add(
                HomeItemEntity(
                    type = "APP",
                    packageName = app.packageName,
                    className = app.className,
                    pageIndex = page,
                    cellX = x,
                    cellY = y
                )
            )
            x++
            if (x >= cols) {
                x = 0
                y++
            }
        }
        homeDao.insertItems(initialItems)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val iconDispatcher = Dispatchers.IO.limitedParallelism(4)

    private suspend fun regenerateIconsProgressively(apps: List<InstalledApp>, snap: ThemeSnapshot) {
        withContext(iconDispatcher) {
            if (apps.isEmpty()) return@withContext
            val overridesMap = iconEngine.getOverridesMap()
            val priorityPkgs = homeItems.value
                .filter { it.isDock || it.pageIndex == 0 }
                .map { it.packageName }
                .toHashSet()
            val ordered = apps.sortedByDescending { priorityPkgs.contains(it.packageName) }

            val working = _iconBitmaps.value.toMutableMap()
            ordered.chunked(24).forEach { chunk ->
                val rendered = coroutineScope {
                    chunk.map { app ->
                        async {
                            val bmp = iconEngine.getRenderedIcon(
                                packageName = app.packageName,
                                className = app.className,
                                userHandle = app.userHandle,
                                snapshot = snap,
                                label = app.label,
                                preloadedOverrides = overridesMap
                            )
                            if (bmp != null) "${app.packageName}/${app.className}" to bmp else null
                        }
                    }.awaitAll()
                }
                var changed = false
                rendered.forEach { pair ->
                    if (pair != null && working[pair.first] !== pair.second) {
                        working[pair.first] = pair.second
                        changed = true
                    }
                }
                if (changed) {
                    _iconBitmaps.value = working.toMap()
                }
            }
        }
    }

    fun updateAppCustomAppearance(
        item: HomeItemEntity,
        customLabel: String?,
        styleOverride: IconStyle?,
        customImageUri: Uri?,
        resetToDefault: Boolean
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanLabel = if (resetToDefault) null else customLabel?.trim()?.ifBlank { null }
            homeDao.updateItem(item.copy(labelOverride = cleanLabel))

            iconEngine.saveCustomAppIcon(
                packageName = item.packageName,
                styleOverride = styleOverride,
                customImageUri = customImageUri,
                resetToDefault = resetToDefault
            )
            val appInfo = _installedApps.value.find { it.packageName == item.packageName }
            val freshBmp = iconEngine.getRenderedIcon(
                packageName = item.packageName,
                className = item.className,
                userHandle = appInfo?.userHandle ?: Process.myUserHandle(),
                snapshot = snapshot.value,
                label = cleanLabel ?: appInfo?.label ?: item.packageName
            )
            if (freshBmp != null) {
                val updated = _iconBitmaps.value.toMutableMap()
                updated["${item.packageName}/${item.className}"] = freshBmp
                _iconBitmaps.value = updated
            }
        }
    }

    private fun classifyApp(appInfo: ApplicationInfo, label: String): AppCategory =
        classifyAppCategory(appInfo, label)

    fun launchApp(
        packageName: String,
        className: String,
        userHandle: UserHandle = Process.myUserHandle(),
        sourceBounds: android.graphics.Rect? = null,
        hostView: android.view.View? = null
    ) {
        val optsBundle = runCatching {
            val animStyle = snapshot.value.appAnimStyle
            val attachedHost = hostView?.takeIf { it.isAttachedToWindow }
            val opts = when {
                animStyle == com.glassos.glass.AppAnimStyle.FADE ->
                    android.app.ActivityOptions.makeCustomAnimation(
                        context,
                        com.example.R.anim.ios_app_open_enter,
                        com.example.R.anim.ios_app_open_exit
                    )
                animStyle == com.glassos.glass.AppAnimStyle.SLIDE ->
                    android.app.ActivityOptions.makeCustomAnimation(
                        context,
                        android.R.anim.slide_in_left,
                        android.R.anim.slide_out_right
                    )
                attachedHost != null && sourceBounds != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ->
                    android.app.ActivityOptions.makeClipRevealAnimation(
                        attachedHost,
                        sourceBounds.left,
                        sourceBounds.top,
                        sourceBounds.width().coerceAtLeast(48),
                        sourceBounds.height().coerceAtLeast(48)
                    )
                else ->
                    android.app.ActivityOptions.makeCustomAnimation(
                        context,
                        com.example.R.anim.ios_app_open_enter,
                        com.example.R.anim.ios_app_open_exit
                    )
            }
            opts.toBundle()
        }.getOrNull()

        try {
            val comp = android.content.ComponentName(packageName, className)
            launcherApps?.startMainActivity(comp, userHandle, sourceBounds, optsBundle)
        } catch (_: Throwable) {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent, optsBundle)
            }
        }
    }

    fun getAppShortcuts(packageName: String): List<ShortcutInfo> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return emptyList()
        return try {
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                )
            }
            launcherApps?.getShortcuts(query, Process.myUserHandle()) ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun launchShortcut(shortcut: ShortcutInfo) {
        try {
            launcherApps?.startShortcut(shortcut, null, null)
        } catch (t: Throwable) {
            Logger.w("LauncherVM", "Shortcut launch failed", t)
        }
    }

    fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun requestUninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun shareApp(packageName: String, label: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "$label — https://play.google.com/store/apps/details?id=$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share $label").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun pinGlassShortcutToOtherLauncher(item: HomeItemEntity, label: String) {
        viewModelScope.launch {
            shortcutPinner.pinAppWithGlassIcon(
                packageName = item.packageName,
                className = item.className,
                label = label,
                snapshot = snapshot.value
            )
        }
    }

    fun setEditMode(active: Boolean) {
        if (snapshot.value.lockLayout && active) return
        _isEditMode.value = active
    }

    fun openFolder(folderId: Long?) {
        _openFolderId.value = folderId
    }

    fun setSearchOpen(open: Boolean) {
        _isSearchOpen.value = open
    }

    fun setNotificationShadeOpen(open: Boolean) {
        _isNotificationShadeOpen.value = open
    }

    fun setWidgetGalleryOpen(open: Boolean) {
        _isWidgetGalleryOpen.value = open
    }

    fun setPageOverviewOpen(open: Boolean) {
        _isPageOverviewOpen.value = open
    }

    fun setQuickActionItem(item: HomeItemEntity?) {
        _quickActionItem.value = item
    }

    fun setEditingAppItem(item: HomeItemEntity?) {
        _editingAppItem.value = item
    }

    fun setResizingFolderItemId(itemId: Long?) {
        _resizingFolderItemId.value = itemId
    }

    fun setEditingFolderId(folderId: Long?) {
        _editingFolderId.value = folderId
    }

    fun setShowCustomizeSheet(show: Boolean) {
        _showCustomizeSheet.value = show
    }

    fun removeItemFromHome(item: HomeItemEntity) {
        viewModelScope.launch {
            homeDao.deleteItemById(item.id)
        }
    }

    fun moveItem(item: HomeItemEntity, targetPage: Int, cellX: Int, cellY: Int) {
        viewModelScope.launch {
            homeDao.updateItem(item.copy(pageIndex = targetPage, cellX = cellX, cellY = cellY, parentFolderId = null))
        }
    }

    fun swapOrMoveItems(source: HomeItemEntity, target: HomeItemEntity) {
        reorderOrMoveItem(source, target, insertAfter = false)
    }

    fun reorderOrMoveItem(
        source: HomeItemEntity,
        target: HomeItemEntity,
        insertAfter: Boolean = false
    ) {
        if (source.id == target.id) return
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                val all = homeDao.getAllItemsOnce()
                val liveSource = all.find { it.id == source.id } ?: return@withLock
                val liveTarget = all.find { it.id == target.id } ?: return@withLock

                val oldFolderId = liveSource.parentFolderId
                val comesFromFolder = oldFolderId != null

                // Both in Dock -> shift cleanly within Dock
                if (liveSource.isDock && liveTarget.isDock) {
                    val dockOrdered = all
                        .filter { it.isDock }
                        .sortedBy { it.cellX }
                        .toMutableList()
                    val fromIdx = dockOrdered.indexOfFirst { it.id == liveSource.id }
                    if (fromIdx < 0) return@withLock
                    val moved = dockOrdered.removeAt(fromIdx)
                    val targetIdx = dockOrdered.indexOfFirst { it.id == liveTarget.id }.coerceAtLeast(0)
                    val insertIdx = (if (insertAfter) targetIdx + 1 else targetIdx).coerceIn(0, dockOrdered.size)
                    dockOrdered.add(insertIdx, moved)
                    val updated = dockOrdered.mapIndexed { idx, item ->
                        item.copy(cellX = idx, cellY = 0, isDock = true)
                    }
                    homeDao.updateItems(updated)
                    return@withLock
                }

                // Cross between Dock and Grid/Folder -> clean position swap (never push a Dock item back into a folder)
                if (liveSource.isDock != liveTarget.isDock) {
                    val maxDock = snapshot.value.dockIconCount.coerceIn(3, 6)
                    val dockItems = all.filter { it.isDock }.sortedBy { it.cellX }
                    if (comesFromFolder && liveTarget.isDock && dockItems.size < maxDock) {
                        homeDao.updateItem(
                            liveSource.copy(
                                isDock = true,
                                parentFolderId = null,
                                cellX = dockItems.size,
                                cellY = 0
                            )
                        )
                        cleanupEmptyFolderIfNeeded(oldFolderId, liveSource.id, all)
                    } else {
                        val safeTargetDestX = if (comesFromFolder) -1 else liveSource.cellX
                        val safeTargetDestY = if (comesFromFolder) -1 else liveSource.cellY
                        val updatedSource = liveSource.copy(
                            pageIndex = liveTarget.pageIndex,
                            cellX = liveTarget.cellX,
                            cellY = liveTarget.cellY,
                            isDock = liveTarget.isDock,
                            parentFolderId = if (liveTarget.isDock) null else liveTarget.parentFolderId
                        )
                        val updatedTarget = liveTarget.copy(
                            pageIndex = if (comesFromFolder) liveTarget.pageIndex else liveSource.pageIndex,
                            cellX = safeTargetDestX,
                            cellY = safeTargetDestY,
                            isDock = liveSource.isDock,
                            parentFolderId = null
                        )
                        homeDao.updateItems(listOf(updatedSource, updatedTarget))
                        cleanupEmptyFolderIfNeeded(oldFolderId, liveSource.id, all)
                        if (comesFromFolder) {
                            val cols = snapshot.value.gridColumns.coerceIn(3, 6)
                            val rows = snapshot.value.gridRows.coerceIn(4, 8)
                            GridLayoutEngine.normalizeOverflowToSidePages(homeDao, cols, rows)
                        }
                    }
                    return@withLock
                }

                val cols = snapshot.value.gridColumns.coerceIn(3, 6)

                // Same grid page (and NOT extracted from inside a folder) -> insert & shift atomically
                if (!comesFromFolder && liveSource.pageIndex == liveTarget.pageIndex) {
                    val pageMovable = all
                        .filter {
                            !it.isDock &&
                                it.pageIndex == liveTarget.pageIndex &&
                                it.type != "WIDGET" &&
                                (it.type == "FOLDER" || it.parentFolderId == null)
                        }
                        .sortedWith(compareBy<HomeItemEntity>({ it.cellY }, { it.cellX }, { it.id }))
                        .toMutableList()

                    val slots = pageMovable.map { it.cellX to it.cellY }
                    val srcIdx = pageMovable.indexOfFirst { it.id == liveSource.id }
                    val origTargetIdx = pageMovable.indexOfFirst { it.id == liveTarget.id }
                    if (srcIdx >= 0 && origTargetIdx >= 0) {
                        val moved = pageMovable.removeAt(srcIdx)
                        val baseTargetIdx = pageMovable.indexOfFirst { it.id == liveTarget.id }.coerceAtLeast(0)
                        val insertIdx = (if (insertAfter) baseTargetIdx + 1 else baseTargetIdx).coerceIn(0, pageMovable.size)

                        pageMovable.add(insertIdx, moved)
                        val updated = pageMovable.mapIndexed { idx, item ->
                            val (cx, cy) = slots[idx]
                            item.copy(cellX = cx, cellY = cy, parentFolderId = if (item.type == "FOLDER") item.parentFolderId else null)
                        }
                        homeDao.updateItems(updated)
                        return@withLock
                    }
                }

                // Moving across pages OR dragging out of a folder onto any page -> insert at target's slot
                val rows = snapshot.value.gridRows.coerceIn(4, 8)
                val existingPages = homeDao.getPagesOnce()
                if (existingPages.none { it.pageIndex == liveTarget.pageIndex }) {
                    homeDao.insertPage(PageEntity(pageIndex = liveTarget.pageIndex, hidden = false, sortOrder = liveTarget.pageIndex))
                }
                val allOnTargetPage = all.filter {
                    !it.isDock &&
                        it.pageIndex == liveTarget.pageIndex &&
                        it.id != liveSource.id &&
                        (it.type == "FOLDER" || it.type == "WIDGET" || it.parentFolderId == null)
                }
                val targetMovable = allOnTargetPage
                    .filter { it.type != "WIDGET" }
                    .sortedWith(compareBy<HomeItemEntity>({ it.cellY }, { it.cellX }, { it.id }))
                    .toMutableList()

                val existingSlots = targetMovable.map { it.cellX to it.cellY }.toMutableList()
                val nextSlot = GridLayoutEngine.findFirstFreeSlot(allOnTargetPage, cols, rows)

                val tgtIdx = targetMovable.indexOfFirst { it.id == liveTarget.id }.coerceAtLeast(0)
                val insertIdx = (if (insertAfter) tgtIdx + 1 else tgtIdx).coerceIn(0, targetMovable.size)
                val sourceToInsert = liveSource.copy(
                    pageIndex = liveTarget.pageIndex,
                    isDock = false,
                    parentFolderId = if (liveSource.type == "FOLDER") liveSource.parentFolderId else null
                )

                if (nextSlot != null) {
                    existingSlots.add(nextSlot)
                    targetMovable.add(insertIdx, sourceToInsert)
                    val updatedTargetPage = targetMovable.mapIndexed { idx, item ->
                        val (cx, cy) = existingSlots[idx]
                        item.copy(pageIndex = liveTarget.pageIndex, cellX = cx, cellY = cy, isDock = false)
                    }
                    homeDao.updateItems(updatedTargetPage)
                } else {
                    // Target page is full within cols x rows: insert at target slot and carry last item to side page
                    targetMovable.add(insertIdx, sourceToInsert)
                    val updatedOnPage = existingSlots.indices.map { idx ->
                        val (cx, cy) = existingSlots[idx]
                        targetMovable[idx].copy(pageIndex = liveTarget.pageIndex, cellX = cx, cellY = cy, isDock = false)
                    }
                    val spilledItem = targetMovable.last().copy(
                        pageIndex = liveTarget.pageIndex + 1,
                        cellX = -1,
                        cellY = -1,
                        isDock = false
                    )
                    homeDao.updateItems(updatedOnPage + spilledItem)
                    GridLayoutEngine.normalizeOverflowToSidePages(homeDao, cols, rows)
                }
                cleanupEmptyFolderIfNeeded(oldFolderId, liveSource.id, all)
            }
        }
    }

    fun moveItemToCell(source: HomeItemEntity, targetPage: Int, targetX: Int, targetY: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                val all = homeDao.getAllItemsOnce()
                val liveSource = all.find { it.id == source.id } ?: return@withLock
                val oldFolderId = liveSource.parentFolderId
                val cols = snapshot.value.gridColumns.coerceIn(3, 6)
                val rows = snapshot.value.gridRows.coerceIn(4, 8)
                val (sx, sy) = GridLayoutEngine.itemSpan(liveSource, cols, rows)
                val safeX = targetX.coerceIn(0, (cols - sx).coerceAtLeast(0))
                val safeY = targetY.coerceIn(0, (rows - sy).coerceAtLeast(0))

                val existingPages = homeDao.getPagesOnce()
                if (existingPages.none { it.pageIndex == targetPage }) {
                    homeDao.insertPage(PageEntity(pageIndex = targetPage, hidden = false, sortOrder = targetPage))
                }

                val pageOthers = all.filter {
                    !it.isDock &&
                        it.pageIndex == targetPage &&
                        it.id != liveSource.id &&
                        (it.type == "FOLDER" || it.type == "WIDGET" || it.parentFolderId == null)
                }

                // If target cells hit a widget, pick the closest free slot on targetPage instead of snapping back
                val hitsWidget = pageOthers.any { w ->
                    if (w.type != "WIDGET") return@any false
                    val (wx, wy) = GridLayoutEngine.itemSpan(w, cols, rows)
                    val xOverlap = safeX < (w.cellX + wx) && (safeX + sx) > w.cellX
                    val yOverlap = safeY < (w.cellY + wy) && (safeY + sy) > w.cellY
                    xOverlap && yOverlap
                }

                val (finalX, finalY) = if (hitsWidget) {
                    GridLayoutEngine.findNearestFreeSlot(pageOthers, cols, rows, safeX, safeY, sx, sy)
                        ?: run {
                            // Page completely full under widgets -> place on next page
                            var nextPg = targetPage + 1
                            var foundSlot: Pair<Int, Int>? = null
                            for (offset in 1..15) {
                                val cand = targetPage + offset
                                val onCand = all.filter {
                                    !it.isDock && it.pageIndex == cand && it.id != liveSource.id &&
                                        (it.type == "FOLDER" || it.type == "WIDGET" || it.parentFolderId == null)
                                }
                                val fs = GridLayoutEngine.findFirstFreeSlot(onCand, cols, rows, sx, sy)
                                if (fs != null) {
                                    nextPg = cand
                                    foundSlot = fs
                                    break
                                }
                            }
                            if (existingPages.none { it.pageIndex == nextPg }) {
                                homeDao.insertPage(PageEntity(pageIndex = nextPg, hidden = false, sortOrder = nextPg))
                            }
                            homeDao.updateItem(
                                liveSource.copy(
                                    pageIndex = nextPg,
                                    cellX = foundSlot?.first ?: 0,
                                    cellY = foundSlot?.second ?: 0,
                                    isDock = false,
                                    parentFolderId = if (liveSource.type == "FOLDER") liveSource.parentFolderId else null
                                )
                            )
                            cleanupEmptyFolderIfNeeded(oldFolderId, liveSource.id, all)
                            return@withLock
                        }
                } else {
                    safeX to safeY
                }

                val movedItem = liveSource.copy(
                    pageIndex = targetPage,
                    cellX = finalX,
                    cellY = finalY,
                    spanX = sx,
                    spanY = sy,
                    isDock = false,
                    parentFolderId = if (liveSource.type == "FOLDER") liveSource.parentFolderId else null
                )

                // If moving within the same top-level page onto an occupied 1x1 slot, cleanly let the displaced item take liveSource's old slot
                val adjustedOthers = if (oldFolderId == null && !liveSource.isDock && liveSource.pageIndex == targetPage && sx == 1 && sy == 1) {
                    pageOthers.map { other ->
                        val (ox, oy) = GridLayoutEngine.itemSpan(other, cols, rows)
                        if (other.type != "WIDGET" && ox == 1 && oy == 1 && other.cellX == finalX && other.cellY == finalY) {
                            other.copy(cellX = liveSource.cellX, cellY = liveSource.cellY)
                        } else {
                            other
                        }
                    }
                } else {
                    pageOthers
                }

                // Resolve collisions while giving movedItem strict priority so it NEVER snaps back
                val resolved = GridLayoutEngine.resolvePageLayoutClamped(
                    itemsOnPage = listOf(movedItem) + adjustedOthers,
                    cols = cols,
                    rows = rows,
                    priorityItemId = movedItem.id
                )
                val updates = mutableListOf<HomeItemEntity>()
                resolved.placed.forEach { p ->
                    if (p.item.id == movedItem.id) {
                        updates.add(movedItem.copy(cellX = p.cellX, cellY = p.cellY, spanX = p.spanX, spanY = p.spanY))
                    } else {
                        val orig = all.find { it.id == p.item.id } ?: p.item
                        if (orig.cellX != p.cellX || orig.cellY != p.cellY || orig.pageIndex != targetPage) {
                            updates.add(p.item.copy(pageIndex = targetPage, cellX = p.cellX, cellY = p.cellY))
                        }
                    }
                }
                resolved.overflow.forEach { ov ->
                    updates.add(ov.copy(pageIndex = targetPage + 1, cellX = -1, cellY = -1, isDock = false))
                }
                if (updates.isNotEmpty()) {
                    homeDao.updateItems(updates)
                } else {
                    homeDao.updateItem(movedItem)
                }
                cleanupEmptyFolderIfNeeded(oldFolderId, liveSource.id, all)
                if (resolved.overflow.isNotEmpty()) {
                    GridLayoutEngine.normalizeOverflowToSidePages(homeDao, cols, rows)
                }
            }
        }
    }

    fun moveItemToDock(source: HomeItemEntity) {
        if (source.type != "APP" || source.isDock) return
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                val all = homeDao.getAllItemsOnce()
                val liveSource = all.find { it.id == source.id } ?: return@withLock
                val oldFolderId = liveSource.parentFolderId
                val maxDock = snapshot.value.dockIconCount.coerceIn(3, 6)
                val dockItems = all.filter { it.isDock }.sortedBy { it.cellX }
                if (dockItems.size < maxDock) {
                    homeDao.updateItem(
                        liveSource.copy(
                            isDock = true,
                            parentFolderId = null,
                            cellX = dockItems.size,
                            cellY = 0
                        )
                    )
                    cleanupEmptyFolderIfNeeded(oldFolderId, liveSource.id, all)
                }
            }
        }
    }

    fun moveItemToPageEnd(source: HomeItemEntity, targetPage: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                val all = homeDao.getAllItemsOnce()
                val liveSource = all.find { it.id == source.id } ?: return@withLock
                val oldFolderId = liveSource.parentFolderId
                val cols = snapshot.value.gridColumns.coerceIn(3, 6)
                val rows = snapshot.value.gridRows.coerceIn(4, 8)
                val (sx, sy) = GridLayoutEngine.itemSpan(liveSource, cols, rows)

                var chosenPage = targetPage.coerceAtLeast(0)
                var chosenSlot: Pair<Int, Int>? = null
                for (offset in 0..15) {
                    val candidatePage = targetPage.coerceAtLeast(0) + offset
                    val pageOthers = all.filter {
                        !it.isDock &&
                            it.pageIndex == candidatePage &&
                            it.id != liveSource.id &&
                            (it.type == "FOLDER" || it.type == "WIDGET" || it.parentFolderId == null)
                    }
                    val freeSlot = GridLayoutEngine.findFirstFreeSlot(pageOthers, cols, rows, sx, sy)
                    if (freeSlot != null) {
                        chosenPage = candidatePage
                        chosenSlot = freeSlot
                        break
                    }
                }
                if (homeDao.getPagesOnce().none { it.pageIndex == chosenPage }) {
                    homeDao.insertPage(PageEntity(pageIndex = chosenPage, hidden = false, sortOrder = chosenPage))
                }
                val (nx, ny) = chosenSlot ?: (0 to 0)
                homeDao.updateItem(
                    liveSource.copy(
                        pageIndex = chosenPage,
                        cellX = nx,
                        cellY = ny,
                        isDock = false,
                        parentFolderId = if (liveSource.type == "FOLDER") liveSource.parentFolderId else null
                    )
                )
                cleanupEmptyFolderIfNeeded(oldFolderId, liveSource.id, all)
            }
        }
    }

    fun addAppFromLibraryToHome(app: InstalledApp, preferredPage: Int = 0) {
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                val all = homeDao.getAllItemsOnce()
                val existing = all.find {
                    it.type == "APP" && it.packageName == app.packageName && it.className == app.className
                }
                val cols = snapshot.value.gridColumns.coerceIn(3, 6)
                val rows = snapshot.value.gridRows.coerceIn(4, 8)

                var targetPage = preferredPage.coerceAtLeast(0)
                var slot: Pair<Int, Int>? = null
                for (offset in 0..10) {
                    val candidatePage = targetPage + offset
                    val onPage = all.filter {
                        !it.isDock && it.pageIndex == candidatePage &&
                            (it.type == "FOLDER" || it.type == "WIDGET" || it.parentFolderId == null)
                    }
                    slot = GridLayoutEngine.findFirstFreeSlot(onPage, cols, rows)
                    if (slot != null) {
                        targetPage = candidatePage
                        break
                    }
                }
                val (nx, ny) = slot ?: (0 to 0)
                if (homeDao.getPagesOnce().none { it.pageIndex == targetPage }) {
                    homeDao.insertPage(PageEntity(pageIndex = targetPage, hidden = false, sortOrder = targetPage))
                }
                if (existing != null) {
                    homeDao.updateItem(
                        existing.copy(
                            pageIndex = targetPage,
                            cellX = nx,
                            cellY = ny,
                            isDock = false,
                            parentFolderId = null
                        )
                    )
                } else {
                    homeDao.insertItem(
                        HomeItemEntity(
                            type = "APP",
                            packageName = app.packageName,
                            className = app.className,
                            pageIndex = targetPage,
                            cellX = nx,
                            cellY = ny
                        )
                    )
                }
            }
        }
    }

    fun reflowHomeGrid(cols: Int = snapshot.value.gridColumns, rows: Int = snapshot.value.gridRows) {
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                GridLayoutEngine.reflowAllPages(homeDao, cols, rows)
            }
        }
    }

    fun organizeAppsIntoSmartFolders() {
        val snap = snapshot.value
        val categoryMap = _installedApps.value.associate { it.packageName to it.category }
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                GridLayoutEngine.organizeIntoSmartFolders(
                    homeDao = homeDao,
                    categoryByPackage = categoryMap,
                    cols = snap.gridColumns,
                    rows = snap.gridRows
                )
            }
        }
    }

    fun addItemToFolder(item: HomeItemEntity, folderId: Long) {
        if (item.type != "APP") return
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                val all = homeDao.getAllItemsOnce()
                val live = all.find { it.id == item.id } ?: return@withLock
                val oldFolderId = live.parentFolderId
                if (oldFolderId == folderId) return@withLock
                val folderExists = all.any { it.type == "FOLDER" && it.parentFolderId == folderId }
                if (!folderExists) return@withLock
                homeDao.updateItem(live.copy(parentFolderId = folderId, isDock = false))
                cleanupEmptyFolderIfNeeded(oldFolderId, live.id, all)
                _openFolderId.value = folderId
            }
        }
    }

    fun createFolderFromDrop(source: HomeItemEntity, target: HomeItemEntity) {
        if (source.id == target.id || source.type != "APP" || target.type != "APP") return
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                val all = homeDao.getAllItemsOnce()
                val liveSource = all.find { it.id == source.id } ?: return@withLock
                val liveTarget = all.find { it.id == target.id } ?: return@withLock
                if (liveTarget.type != "APP" || liveSource.type != "APP") return@withLock
                val oldSourceFolderId = liveSource.parentFolderId

                val cols = snapshot.value.gridColumns.coerceIn(3, 6)
                val rows = snapshot.value.gridRows.coerceIn(4, 8)
                val targetPage = liveTarget.pageIndex.coerceAtLeast(0)
                val onTargetPage = all.filter {
                    !it.isDock &&
                        it.pageIndex == targetPage &&
                        (it.type == "FOLDER" || it.type == "WIDGET" || it.parentFolderId == null)
                }
                val (resolvedX, resolvedY) = GridLayoutEngine.resolveItemCell(
                    itemsOnPage = onTargetPage,
                    targetId = liveTarget.id,
                    cols = cols,
                    rows = rows,
                    fallbackX = liveTarget.cellX,
                    fallbackY = liveTarget.cellY
                )

                val folderId = homeDao.insertFolder(
                    FolderEntity(
                        title = "Folder",
                        pageIndex = targetPage,
                        cellX = resolvedX,
                        cellY = resolvedY
                    )
                )
                homeDao.updateItems(
                    listOf(
                        liveTarget.copy(parentFolderId = folderId, isDock = false),
                        liveSource.copy(parentFolderId = folderId, isDock = false)
                    )
                )
                homeDao.insertItem(
                    HomeItemEntity(
                        type = "FOLDER",
                        pageIndex = targetPage,
                        cellX = resolvedX,
                        cellY = resolvedY,
                        spanX = 1,
                        spanY = 1,
                        parentFolderId = folderId,
                        isDock = false
                    )
                )
                cleanupEmptyFolderIfNeeded(oldSourceFolderId, liveSource.id, all)
                _openFolderId.value = folderId
            }
        }
    }

    fun createFolderFromSingleItem(target: HomeItemEntity) {
        if (target.type != "APP") return
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                val all = homeDao.getAllItemsOnce()
                val liveTarget = all.find { it.id == target.id } ?: return@withLock
                if (liveTarget.type != "APP" || liveTarget.parentFolderId != null) return@withLock

                val cols = snapshot.value.gridColumns.coerceIn(3, 6)
                val rows = snapshot.value.gridRows.coerceIn(4, 8)
                val targetPage = liveTarget.pageIndex.coerceAtLeast(0)
                val onTargetPage = all.filter {
                    !it.isDock &&
                        it.pageIndex == targetPage &&
                        (it.type == "FOLDER" || it.type == "WIDGET" || it.parentFolderId == null)
                }
                val (resolvedX, resolvedY) = if (liveTarget.isDock) {
                    GridLayoutEngine.findFirstFreeSlot(onTargetPage, cols, rows) ?: (0 to 0)
                } else {
                    GridLayoutEngine.resolveItemCell(
                        itemsOnPage = onTargetPage,
                        targetId = liveTarget.id,
                        cols = cols,
                        rows = rows,
                        fallbackX = liveTarget.cellX,
                        fallbackY = liveTarget.cellY
                    )
                }

                val folderId = homeDao.insertFolder(
                    FolderEntity(
                        title = "Folder",
                        pageIndex = targetPage,
                        cellX = resolvedX,
                        cellY = resolvedY
                    )
                )
                homeDao.updateItem(liveTarget.copy(parentFolderId = folderId, isDock = false))
                homeDao.insertItem(
                    HomeItemEntity(
                        type = "FOLDER",
                        pageIndex = targetPage,
                        cellX = resolvedX,
                        cellY = resolvedY,
                        spanX = 1,
                        spanY = 1,
                        parentFolderId = folderId,
                        isDock = false
                    )
                )
                _openFolderId.value = folderId
            }
        }
    }

    fun renameFolder(folder: FolderEntity, newTitle: String) {
        viewModelScope.launch {
            homeDao.updateFolder(folder.copy(title = newTitle.ifBlank { "Folder" }))
        }
    }

    fun updateFolderAppearance(folder: FolderEntity, newTitle: String, newColorHex: Long) {
        viewModelScope.launch {
            homeDao.updateFolder(
                folder.copy(
                    title = newTitle.trim().ifBlank { "Folder" },
                    colorHex = newColorHex
                )
            )
        }
    }

    fun resizeFolderItem(folderItem: HomeItemEntity, newSpanX: Int, newSpanY: Int) {
        val cols = snapshot.value.gridColumns.coerceIn(3, 6)
        val rows = snapshot.value.gridRows.coerceIn(4, 8)
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                val all = homeDao.getAllItemsOnce()
                val live = all.find { it.id == folderItem.id } ?: return@withLock
                val sx = newSpanX.coerceIn(1, cols)
                val sy = newSpanY.coerceIn(1, minOf(4, rows))
                val clampedX = live.cellX.coerceIn(0, (cols - sx).coerceAtLeast(0))
                val clampedY = live.cellY.coerceIn(0, (rows - sy).coerceAtLeast(0))
                val resizedFolder = live.copy(
                    cellX = clampedX,
                    cellY = clampedY,
                    spanX = sx,
                    spanY = sy
                )
                val pageOthers = all.filter {
                    !it.isDock &&
                        it.pageIndex == live.pageIndex &&
                        it.id != live.id &&
                        (it.type == "FOLDER" || it.type == "WIDGET" || it.parentFolderId == null)
                }
                val resolved = GridLayoutEngine.resolvePageLayoutClamped(
                    itemsOnPage = listOf(resizedFolder) + pageOthers,
                    cols = cols,
                    rows = rows,
                    priorityItemId = resizedFolder.id
                )
                val updates = mutableListOf<HomeItemEntity>()
                resolved.placed.forEach { p ->
                    when {
                        p.item.id == resizedFolder.id -> updates.add(
                            resizedFolder.copy(
                                cellX = p.cellX,
                                cellY = p.cellY,
                                spanX = p.spanX,
                                spanY = p.spanY
                            )
                        )
                        p.item.cellX != p.cellX || p.item.cellY != p.cellY -> updates.add(
                            p.item.copy(
                                cellX = p.cellX,
                                cellY = p.cellY
                            )
                        )
                    }
                }
                resolved.overflow.forEach { ov ->
                    updates.add(ov.copy(pageIndex = live.pageIndex + 1, cellX = -1, cellY = -1))
                }
                if (updates.isNotEmpty()) {
                    homeDao.updateItems(updates)
                } else {
                    homeDao.updateItem(resizedFolder)
                }
                if (resolved.overflow.isNotEmpty()) {
                    GridLayoutEngine.normalizeOverflowToSidePages(homeDao, cols, rows)
                }
            }
        }
    }

    fun ungroupFolder(folderItem: HomeItemEntity) {
        val fid = folderItem.parentFolderId ?: return
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                val all = homeDao.getAllItemsOnce()
                val liveFolderItem = all.find { it.id == folderItem.id } ?: folderItem
                val cols = snapshot.value.gridColumns.coerceIn(3, 6)
                val rows = snapshot.value.gridRows.coerceIn(4, 8)
                val children = all.filter { it.type != "FOLDER" && it.parentFolderId == fid }

                val simulatedPageItems = all.filter {
                    !it.isDock &&
                        it.pageIndex == liveFolderItem.pageIndex &&
                        it.id != liveFolderItem.id &&
                        (it.type == "FOLDER" || it.type == "WIDGET" || it.parentFolderId == null)
                }.toMutableList()

                val updatedChildren = children.mapIndexed { idx, child ->
                    val slot = if (idx == 0) {
                        val safeX = liveFolderItem.cellX.coerceIn(0, cols - 1)
                        val safeY = liveFolderItem.cellY.coerceIn(0, rows - 1)
                        safeX to safeY
                    } else {
                        GridLayoutEngine.findNearestFreeSlot(
                            itemsOnPage = simulatedPageItems,
                            cols = cols,
                            rows = rows,
                            targetX = liveFolderItem.cellX.coerceIn(0, cols - 1),
                            targetY = liveFolderItem.cellY.coerceIn(0, rows - 1)
                        )
                    }
                    val placedChild = if (slot != null) {
                        child.copy(
                            parentFolderId = null,
                            isDock = false,
                            pageIndex = liveFolderItem.pageIndex,
                            cellX = slot.first,
                            cellY = slot.second
                        )
                    } else {
                        child.copy(
                            parentFolderId = null,
                            isDock = false,
                            pageIndex = liveFolderItem.pageIndex + 1,
                            cellX = -1,
                            cellY = -1
                        )
                    }
                    if (placedChild.pageIndex == liveFolderItem.pageIndex) {
                        simulatedPageItems.add(placedChild)
                    }
                    placedChild
                }

                if (updatedChildren.isNotEmpty()) {
                    homeDao.updateItems(updatedChildren)
                }
                homeDao.deleteItemById(liveFolderItem.id)
                homeDao.deleteFolder(fid)
                if (_openFolderId.value == fid) {
                    _openFolderId.value = null
                }
                if (_resizingFolderItemId.value == liveFolderItem.id) {
                    _resizingFolderItemId.value = null
                }
                GridLayoutEngine.normalizeOverflowToSidePages(homeDao, cols, rows)
            }
        }
    }

    fun moveOutOfFolder(item: HomeItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                val all = homeDao.getAllItemsOnce()
                val liveItem = all.find { it.id == item.id } ?: return@withLock
                val oldFolderId = liveItem.parentFolderId
                val folderHomeItem = oldFolderId?.let { fid ->
                    all.find { it.type == "FOLDER" && it.parentFolderId == fid }
                }
                val cols = snapshot.value.gridColumns.coerceIn(3, 6)
                val rows = snapshot.value.gridRows.coerceIn(4, 8)
                val preferredPage = (folderHomeItem?.pageIndex ?: liveItem.pageIndex).coerceAtLeast(0)
                val anchorX = folderHomeItem?.cellX ?: 0
                val anchorY = folderHomeItem?.cellY ?: 0

                var chosenPage = preferredPage
                var slot: Pair<Int, Int>? = null
                for (offset in 0..15) {
                    val candidatePage = preferredPage + offset
                    val onPage = all.filter {
                        !it.isDock && it.pageIndex == candidatePage &&
                            (it.type == "FOLDER" || it.type == "WIDGET" || it.parentFolderId == null)
                    }
                    slot = if (offset == 0) {
                        GridLayoutEngine.findNearestFreeSlot(onPage, cols, rows, anchorX, anchorY)
                    } else {
                        GridLayoutEngine.findFirstFreeSlot(onPage, cols, rows)
                    }
                    if (slot != null) {
                        chosenPage = candidatePage
                        break
                    }
                }
                if (homeDao.getPagesOnce().none { it.pageIndex == chosenPage }) {
                    homeDao.insertPage(PageEntity(pageIndex = chosenPage, hidden = false, sortOrder = chosenPage))
                }
                homeDao.updateItem(
                    liveItem.copy(
                        parentFolderId = null,
                        isDock = false,
                        pageIndex = chosenPage,
                        cellX = slot?.first ?: 0,
                        cellY = slot?.second ?: 0
                    )
                )
                cleanupEmptyFolderIfNeeded(oldFolderId, liveItem.id, all)
            }
        }
    }

    private suspend fun cleanupEmptyFolderIfNeeded(
        oldFolderId: Long?,
        excludeItemId: Long,
        allSnapshot: List<HomeItemEntity>
    ) {
        if (oldFolderId == null) return
        val remaining = allSnapshot.any {
            it.id != excludeItemId && it.type != "FOLDER" && it.parentFolderId == oldFolderId
        }
        if (!remaining) {
            val folderItem = allSnapshot.find { it.type == "FOLDER" && it.parentFolderId == oldFolderId }
            folderItem?.let {
                homeDao.deleteItemById(it.id)
                if (_resizingFolderItemId.value == it.id) {
                    _resizingFolderItemId.value = null
                }
            }
            homeDao.deleteFolder(oldFolderId)
            if (_openFolderId.value == oldFolderId) {
                _openFolderId.value = null
            }
        }
    }

    fun addBuiltInWidget(kind: String, spanX: Int, spanY: Int, pageIndex: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            layoutMutex.withLock {
                val all = homeDao.getAllItemsOnce()
                val cols = snapshot.value.gridColumns.coerceIn(3, 6)
                val rows = snapshot.value.gridRows.coerceIn(4, 8)
                val safeSx = spanX.coerceIn(1, cols)
                val safeSy = spanY.coerceIn(1, rows)

                var chosenPage = pageIndex.coerceAtLeast(0)
                var slot: Pair<Int, Int>? = null
                for (offset in 0..15) {
                    val candidatePage = pageIndex.coerceAtLeast(0) + offset
                    val onPage = all.filter {
                        !it.isDock && it.pageIndex == candidatePage &&
                            (it.type == "FOLDER" || it.type == "WIDGET" || it.parentFolderId == null)
                    }
                    slot = GridLayoutEngine.findFirstFreeSlot(onPage, cols, rows, safeSx, safeSy)
                    if (slot != null) {
                        chosenPage = candidatePage
                        break
                    }
                }
                if (homeDao.getPagesOnce().none { it.pageIndex == chosenPage }) {
                    homeDao.insertPage(PageEntity(pageIndex = chosenPage, hidden = false, sortOrder = chosenPage))
                }
                homeDao.insertItem(
                    HomeItemEntity(
                        type = "WIDGET",
                        pageIndex = chosenPage,
                        cellX = slot?.first ?: 0,
                        cellY = slot?.second ?: 0,
                        spanX = safeSx,
                        spanY = safeSy,
                        widgetKind = kind
                    )
                )
            }
        }
    }

    fun resizeWidget(item: HomeItemEntity, newSpanX: Int, newSpanY: Int) {
        viewModelScope.launch {
            homeDao.updateItem(item.copy(spanX = newSpanX.coerceIn(2, 4), spanY = newSpanY.coerceIn(2, 4)))
        }
    }

    fun togglePageVisibility(page: PageEntity) {
        viewModelScope.launch {
            homeDao.insertPage(page.copy(hidden = !page.hidden))
        }
    }

    fun addPage() {
        viewModelScope.launch {
            val nextIdx = (pages.value.maxOfOrNull { it.pageIndex } ?: 0) + 1
            homeDao.insertPage(PageEntity(pageIndex = nextIdx, hidden = false, sortOrder = nextIdx))
        }
    }

    fun exportLayoutJson(): String {
        val root = JSONObject()
        val itemsArr = JSONArray()
        homeItems.value.forEach { item ->
            itemsArr.put(
                JSONObject().apply {
                    put("type", item.type)
                    put("pkg", item.packageName)
                    put("cls", item.className)
                    put("page", item.pageIndex)
                    put("cx", item.cellX)
                    put("cy", item.cellY)
                    put("sx", item.spanX)
                    put("sy", item.spanY)
                    put("dock", item.isDock)
                    put("widget", item.widgetKind ?: "")
                }
            )
        }
        root.put("items", itemsArr)
        return root.toString(2)
    }

    fun resetLayout() {
        viewModelScope.launch {
            homeDao.clearAllHomeItems()
            homeDao.clearFolders()
            homeDao.clearPages()
            seedInitialLayoutIfEmpty(_installedApps.value)
        }
    }

    private fun fetchOpenMeteoWeather() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Open-Meteo free no-key weather endpoint (uses user-friendly default coords unless location provided)
                val url = URL("https://api.open-meteo.com/v1/forecast?latitude=37.7749&longitude=-122.4194&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min&timezone=auto")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                if (conn.responseCode == 200) {
                    val text = conn.inputStream.bufferedReader().readText()
                    val obj = JSONObject(text)
                    val cur = obj.getJSONObject("current")
                    val temp = cur.getDouble("temperature_2m").toInt()
                    val code = cur.getInt("weather_code")
                    val daily = obj.getJSONObject("daily")
                    val hi = daily.getJSONArray("temperature_2m_max").getDouble(0).toInt()
                    val lo = daily.getJSONArray("temperature_2m_min").getDouble(0).toInt()
                    _weatherState.value = WeatherState(
                        tempCelsius = temp,
                        condition = mapWmoCode(code),
                        highCelsius = hi,
                        lowCelsius = lo,
                        city = settingsStore.snapshot.value.weatherLocationQuery.ifBlank { "Local" }
                    )
                }
            } catch (t: Throwable) {
                Logger.d("LauncherVM", "Weather offline fallback active: ${t.message}")
            }
        }
    }

    private fun mapWmoCode(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2, 3 -> "Partly Cloudy"
        45, 48 -> "Foggy"
        51, 53, 55, 61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        95, 96, 99 -> "Thunderstorm"
        else -> "Mostly Clear"
    }
}

fun classifyAppCategory(appInfo: ApplicationInfo, label: String): AppCategory {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        when (appInfo.category) {
            ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
            ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
            ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_AUDIO -> return AppCategory.ENTERTAINMENT
            ApplicationInfo.CATEGORY_IMAGE -> return AppCategory.PHOTO_VIDEO
            ApplicationInfo.CATEGORY_MAPS -> return AppCategory.TRAVEL
        }
    }
    val lower = "${appInfo.packageName} $label".lowercase(Locale.US)
    return when {
        listOf("chat", "whatsapp", "telegram", "instagram", "facebook", "discord", "x.", "twitter", "snap").any { lower.contains(it) } -> AppCategory.SOCIAL
        listOf("game", "pubg", "clash", "minecraft", "roblox", "chess").any { lower.contains(it) } -> AppCategory.GAMES
        listOf("bank", "pay", "wallet", "cash", "finance", "crypto").any { lower.contains(it) } -> AppCategory.FINANCE
        listOf("camera", "photo", "gallery", "video", "edit", "lightroom").any { lower.contains(it) } -> AppCategory.PHOTO_VIDEO
        listOf("music", "spotify", "youtube", "netflix", "twitch", "tv", "player").any { lower.contains(it) } -> AppCategory.ENTERTAINMENT
        listOf("map", "uber", "lyft", "flight", "hotel", "travel").any { lower.contains(it) } -> AppCategory.TRAVEL
        listOf("note", "docs", "mail", "gmail", "calendar", "drive", "slack", "office").any { lower.contains(it) } -> AppCategory.PRODUCTIVITY
        listOf("calc", "clock", "settings", "files", "terminal", "browser", "chrome").any { lower.contains(it) } -> AppCategory.UTILITIES
        else -> AppCategory.OTHER
    }
}
