package com.glassos.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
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
import com.glassos.data.PageEntity
import com.glassos.data.SettingsStore
import com.glassos.glass.ThemeSnapshot
import com.glassos.icons.IconEngine
import com.glassos.icons.ShortcutPinner
import com.glassos.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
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
            iconEngine.clearCache()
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
            combine(
                _installedApps,
                snapshot.debounce(150),
                iconEngine.cacheVersion
            ) { apps, snap, _ ->
                apps to snap
            }.collect { (apps, snap) ->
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
            val sorted = list.sortedBy { it.label.lowercase(Locale.getDefault()) }
            _installedApps.value = sorted
            seedInitialLayoutIfEmpty(sorted)
        }
    }

    private suspend fun seedInitialLayoutIfEmpty(apps: List<InstalledApp>) {
        if (homeDao.getAllItemsOnce().isNotEmpty() || apps.isEmpty()) return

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

        // Remaining apps on pages 0 & 1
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
                if (page > 3) break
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

    private suspend fun regenerateIconsProgressively(apps: List<InstalledApp>, snap: ThemeSnapshot) {
        withContext(Dispatchers.IO) {
            val map = _iconBitmaps.value.toMutableMap()
            for (app in apps) {
                val bmp = iconEngine.getRenderedIcon(app.packageName, app.className, app.userHandle, snap)
                if (bmp != null) {
                    map["${app.packageName}/${app.className}"] = bmp
                }
            }
            _iconBitmaps.value = map
        }
    }

    private fun classifyApp(appInfo: ApplicationInfo, label: String): AppCategory {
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

    fun launchApp(
        packageName: String,
        className: String,
        userHandle: UserHandle = Process.myUserHandle(),
        sourceBounds: android.graphics.Rect? = null
    ) {
        val optsBundle = runCatching {
            val animStyle = snapshot.value.appAnimStyle
            val viewForAnim = android.view.View(context)
            val opts = when {
                animStyle == com.glassos.glass.AppAnimStyle.FADE ->
                    android.app.ActivityOptions.makeCustomAnimation(context, android.R.anim.fade_in, android.R.anim.fade_out)
                animStyle == com.glassos.glass.AppAnimStyle.SLIDE ->
                    android.app.ActivityOptions.makeCustomAnimation(context, android.R.anim.slide_in_left, android.R.anim.slide_out_right)
                sourceBounds != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ->
                    android.app.ActivityOptions.makeClipRevealAnimation(
                        viewForAnim,
                        sourceBounds.left,
                        sourceBounds.top,
                        sourceBounds.width().coerceAtLeast(48),
                        sourceBounds.height().coerceAtLeast(48)
                    )
                sourceBounds != null ->
                    android.app.ActivityOptions.makeScaleUpAnimation(
                        viewForAnim,
                        sourceBounds.left,
                        sourceBounds.top,
                        sourceBounds.width().coerceAtLeast(48),
                        sourceBounds.height().coerceAtLeast(48)
                    )
                else ->
                    android.app.ActivityOptions.makeCustomAnimation(context, android.R.anim.fade_in, android.R.anim.fade_out)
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

    fun createFolderFromDrop(source: HomeItemEntity, target: HomeItemEntity) {
        viewModelScope.launch {
            val folderId = homeDao.insertFolder(
                FolderEntity(
                    title = "Folder",
                    pageIndex = target.pageIndex,
                    cellX = target.cellX,
                    cellY = target.cellY
                )
            )
            homeDao.insertItem(
                HomeItemEntity(
                    type = "FOLDER",
                    pageIndex = target.pageIndex,
                    cellX = target.cellX,
                    cellY = target.cellY,
                    parentFolderId = folderId
                )
            )
            homeDao.updateItem(target.copy(parentFolderId = folderId, isDock = false))
            homeDao.updateItem(source.copy(parentFolderId = folderId, isDock = false))
        }
    }

    fun renameFolder(folder: FolderEntity, newTitle: String) {
        viewModelScope.launch {
            homeDao.updateFolder(folder.copy(title = newTitle.ifBlank { "Folder" }))
        }
    }

    fun moveOutOfFolder(item: HomeItemEntity) {
        viewModelScope.launch {
            homeDao.updateItem(item.copy(parentFolderId = null))
        }
    }

    fun addBuiltInWidget(kind: String, spanX: Int, spanY: Int, pageIndex: Int) {
        viewModelScope.launch {
            homeDao.insertItem(
                HomeItemEntity(
                    type = "WIDGET",
                    pageIndex = pageIndex,
                    cellX = 0,
                    cellY = 0,
                    spanX = spanX,
                    spanY = spanY,
                    widgetKind = kind
                )
            )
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
