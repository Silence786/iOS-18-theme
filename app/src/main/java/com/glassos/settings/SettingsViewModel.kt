package com.glassos.settings

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.net.Uri
import android.os.Process
import android.os.UserManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.glassos.access.PermissionHealthState
import com.glassos.access.PermissionManager
import com.glassos.data.HomeDao
import com.glassos.data.IconOverrideDao
import com.glassos.data.IconOverrideEntity
import com.glassos.data.SettingsStore
import com.glassos.glass.GlassEngine
import com.glassos.glass.IconStyle
import com.glassos.glass.ThemeSnapshot
import com.glassos.icons.IconEngine
import com.glassos.icons.ShortcutPinner
import com.glassos.launcher.AppCategory
import com.glassos.launcher.InstalledApp
import com.glassos.launcher.classifyAppCategory
import com.glassos.theme.GlassThemeItem
import com.glassos.theme.ThemeExporter
import com.glassos.theme.ThemePackage
import com.glassos.theme.ThemeRepository
import com.glassos.wallpaper.WallpaperAutoChangeWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val context: Context,
    val settingsStore: SettingsStore,
    val glassEngine: GlassEngine,
    val iconEngine: IconEngine,
    val shortcutPinner: ShortcutPinner,
    val permissionManager: PermissionManager,
    val themeRepository: ThemeRepository,
    val themeExporter: ThemeExporter,
    private val homeDao: HomeDao,
    private val iconOverrideDao: IconOverrideDao? = null
) : ViewModel() {

    val snapshot: StateFlow<ThemeSnapshot> = settingsStore.snapshot
    val permissionState: StateFlow<PermissionHealthState> = permissionManager.state
    val themes: StateFlow<List<GlassThemeItem>> = themeRepository.themes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    val iconOverrides: StateFlow<Map<String, IconOverrideEntity>> =
        (iconOverrideDao?.observeOverrides() ?: flowOf(emptyList()))
            .map { list -> list.associateBy { it.packageName } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _appIconPreviews = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val appIconPreviews: StateFlow<Map<String, Bitmap>> = _appIconPreviews.asStateFlow()

    init {
        loadInstalledApps()
        observeIconPreviewUpdates()
    }

    private fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val launcherApps = context.getSystemService(LauncherApps::class.java)
            val userManager = context.getSystemService(UserManager::class.java)
            val profiles = userManager?.userProfiles ?: listOf(Process.myUserHandle())
            val result = ArrayList<InstalledApp>()
            for (profile in profiles) {
                val isWork = profile != Process.myUserHandle()
                val activities = runCatching {
                    launcherApps?.getActivityList(null, profile) ?: emptyList()
                }.getOrElse { emptyList() }
                for (act in activities) {
                    val pkg = act.componentName.packageName
                    val cls = act.componentName.className
                    val label = act.label?.toString() ?: pkg
                    result.add(
                        InstalledApp(
                            packageName = pkg,
                            className = cls,
                            label = label,
                            category = classifyAppCategory(act.applicationInfo, label),
                            userHandle = profile,
                            isWorkProfile = isWork
                        )
                    )
                }
            }
            _installedApps.value = result
                .distinctBy { "${it.packageName}/${it.className}" }
                .sortedBy { it.label.lowercase() }
        }
    }

    @OptIn(FlowPreview::class)
    private fun observeIconPreviewUpdates() {
        viewModelScope.launch(Dispatchers.IO) {
            combine(
                _installedApps,
                snapshot.map {
                    listOf(
                        it.iconStyle,
                        it.iconShape,
                        it.themeMode,
                        it.useBuiltInIosDarkPack,
                        it.squircleExponent,
                        it.accentColorHex,
                        it.selectedIconPack
                    )
                }.distinctUntilChanged().debounce(140),
                iconEngine.cacheVersion
            ) { apps, _, _ -> apps }.collect { apps ->
                if (apps.isEmpty()) return@collect
                val snap = snapshot.value
                val overridesMap = iconEngine.getOverridesMap()
                val working = _appIconPreviews.value.toMutableMap()
                var count = 0
                for (app in apps) {
                    val bmp = iconEngine.getRenderedIcon(
                        packageName = app.packageName,
                        className = app.className,
                        userHandle = app.userHandle,
                        snapshot = snap,
                        label = app.label,
                        preloadedOverrides = overridesMap
                    )
                    if (bmp != null) {
                        working["${app.packageName}/${app.className}"] = bmp
                    }
                    count++
                    if (count >= 28) {
                        _appIconPreviews.value = working.toMap()
                        count = 0
                    }
                }
                _appIconPreviews.value = working.toMap()
            }
        }
    }

    fun applySettingUpdate(transform: (ThemeSnapshot) -> ThemeSnapshot) {
        settingsStore.update { cur ->
            val next = transform(cur)
            if (next.wallpaperAutoChangeHours != cur.wallpaperAutoChangeHours ||
                next.wifiOnlyDownloads != cur.wifiOnlyDownloads
            ) {
                WallpaperAutoChangeWorker.schedule(context, next.wallpaperAutoChangeHours, next.wifiOnlyDownloads)
            }
            next
        }
        glassEngine.qualityManager.evaluate(settingsStore.snapshot.value)
    }

    fun switchAlternateIcon(aliasKey: String): Boolean {
        val ok = iconEngine.switchAlternateAppIcon(aliasKey)
        if (ok) {
            settingsStore.update { it.copy(activeAppIconAlias = aliasKey) }
        }
        return ok
    }

    fun clearIconCache() {
        iconEngine.clearCache()
    }

    suspend fun saveCustomAppIcon(
        app: InstalledApp,
        styleOverride: IconStyle?,
        customImageUri: Uri?,
        resetToDefault: Boolean
    ): Result<Unit> {
        val res = iconEngine.saveCustomAppIcon(
            packageName = app.packageName,
            styleOverride = styleOverride,
            customImageUri = customImageUri,
            resetToDefault = resetToDefault
        )
        if (res.isSuccess) {
            val fresh = iconEngine.getRenderedIcon(
                packageName = app.packageName,
                className = app.className,
                userHandle = app.userHandle,
                snapshot = snapshot.value,
                label = app.label
            )
            if (fresh != null) {
                val updated = _appIconPreviews.value.toMutableMap()
                updated["${app.packageName}/${app.className}"] = fresh
                _appIconPreviews.value = updated
            }
        }
        return res
    }

    suspend fun importIconPackZip(uri: Uri): Result<Int> {
        val pairs = _installedApps.value.map { it.packageName to it.label }
        return iconEngine.importCustomIconPackZip(uri, pairs)
    }

    fun applyGridPreset(cols: Int, rows: Int) {
        val safeCols = cols.coerceIn(3, 6)
        val safeRows = rows.coerceIn(4, 8)
        settingsStore.update { it.copy(gridColumns = safeCols, gridRows = safeRows) }
        viewModelScope.launch {
            com.glassos.launcher.GridLayoutEngine.reflowAllPages(homeDao, safeCols, safeRows)
        }
    }

    fun reflowHomePages() {
        val snap = settingsStore.snapshot.value
        viewModelScope.launch {
            com.glassos.launcher.GridLayoutEngine.reflowAllPages(
                homeDao,
                snap.gridColumns,
                snap.gridRows
            )
        }
    }

    fun organizeAppsIntoSmartFolders() {
        val snap = settingsStore.snapshot.value
        val categoryMap = _installedApps.value.associate { it.packageName to it.category }
        viewModelScope.launch {
            com.glassos.launcher.GridLayoutEngine.organizeIntoSmartFolders(
                homeDao = homeDao,
                categoryByPackage = categoryMap,
                cols = snap.gridColumns,
                rows = snap.gridRows
            )
        }
    }

    fun saveCurrentAsTheme(name: String) {
        viewModelScope.launch {
            themeRepository.saveCurrentTheme(name)
        }
    }

    fun applyTheme(item: GlassThemeItem) {
        themeRepository.applyTheme(item)
        glassEngine.qualityManager.evaluate(settingsStore.snapshot.value)
    }

    fun deleteCustomTheme(id: String) {
        viewModelScope.launch {
            themeRepository.deleteCustomTheme(id)
        }
    }

    suspend fun exportThemeFile(name: String): Intent {
        val file = themeExporter.exportCurrentTheme(name)
        return themeExporter.shareThemeFile(file)
    }

    suspend fun exportThemeJsonFile(name: String): Intent {
        val file = themeExporter.exportCurrentThemeJson(name)
        return themeExporter.shareThemeFile(file)
    }

    suspend fun importThemeUri(uri: Uri): Result<ThemePackage> {
        val res = themeExporter.importFromUri(uri)
        if (res.isSuccess) {
            glassEngine.qualityManager.evaluate(settingsStore.snapshot.value)
        }
        return res
    }

    suspend fun importThemeJsonText(rawJson: String): Result<ThemePackage> {
        val res = themeExporter.importFromJsonText(rawJson)
        if (res.isSuccess) {
            glassEngine.qualityManager.evaluate(settingsStore.snapshot.value)
        }
        return res
    }

    fun resetTheme() {
        settingsStore.resetThemeOnly()
    }

    fun resetEverything() {
        viewModelScope.launch {
            homeDao.clearAllHomeItems()
            homeDao.clearFolders()
            homeDao.clearPages()
            settingsStore.replaceSnapshot(ThemeSnapshot(onboardingCompleted = true))
            iconEngine.clearCache()
        }
    }
}
