package com.glassos.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.glassos.access.PermissionHealthState
import com.glassos.access.PermissionManager
import com.glassos.data.HomeDao
import com.glassos.data.SettingsStore
import com.glassos.glass.GlassEngine
import com.glassos.glass.ThemeSnapshot
import com.glassos.icons.IconEngine
import com.glassos.icons.ShortcutPinner
import com.glassos.theme.GlassThemeItem
import com.glassos.theme.ThemeExporter
import com.glassos.theme.ThemeRepository
import com.glassos.wallpaper.WallpaperAutoChangeWorker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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
    private val homeDao: HomeDao
) : ViewModel() {

    val snapshot: StateFlow<ThemeSnapshot> = settingsStore.snapshot
    val permissionState: StateFlow<PermissionHealthState> = permissionManager.state
    val themes: StateFlow<List<GlassThemeItem>> = themeRepository.themes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

    fun saveCurrentAsTheme(name: String) {
        viewModelScope.launch {
            themeRepository.saveCurrentTheme(name)
        }
    }

    fun applyTheme(item: GlassThemeItem) {
        themeRepository.applyTheme(item)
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

    suspend fun importThemeUri(uri: Uri) = themeExporter.importFromUri(uri)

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
