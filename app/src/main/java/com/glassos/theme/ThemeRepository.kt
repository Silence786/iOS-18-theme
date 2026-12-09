package com.glassos.theme

import com.glassos.data.SettingsStore
import com.glassos.data.ThemeDao
import com.glassos.data.ThemeEntity
import com.glassos.glass.ThemeSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID

class ThemeRepository(
    private val themeDao: ThemeDao,
    private val settingsStore: SettingsStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch {
            seedBuiltInThemes()
        }
    }

    private suspend fun seedBuiltInThemes() {
        val entities = PresetThemes.all.map { item ->
            ThemeEntity(
                id = item.id,
                name = item.name,
                json = settingsStore.encodeSnapshotJson(item.snapshot),
                builtIn = true
            )
        }
        themeDao.insertThemes(entities)
    }

    val themes: Flow<List<GlassThemeItem>> = themeDao.observeThemes().map { list ->
        list.mapNotNull { entity ->
            val snap = settingsStore.decodeSnapshotJson(entity.json) ?: return@mapNotNull null
            val preset = PresetThemes.all.find { it.id == entity.id }
            GlassThemeItem(
                id = entity.id,
                name = entity.name,
                snapshot = snap,
                builtIn = entity.builtIn,
                previewColors = preset?.previewColors ?: listOf(
                    0xFF101322,
                    snap.accentColorHex,
                    0xFF64D2FF
                )
            )
        }
    }

    fun applyTheme(item: GlassThemeItem) {
        val current = settingsStore.snapshot.value
        settingsStore.replaceSnapshot(
            item.snapshot.copy(
                onboardingCompleted = current.onboardingCompleted,
                appLanguageTag = current.appLanguageTag,
                gridColumns = current.gridColumns,
                gridRows = current.gridRows,
                iconSizeScale = current.iconSizeScale,
                showIconLabels = current.showIconLabels,
                iconLabelLines = current.iconLabelLines,
                dockIconCount = current.dockIconCount,
                hideStatusBar = current.hideStatusBar,
                lockLayout = current.lockLayout,
                liquidVolumeHudEnabled = current.liquidVolumeHudEnabled,
                showNotificationDots = current.showNotificationDots,
                showNotificationCount = current.showNotificationCount,
                showAppLibrary = current.showAppLibrary,
                reduceMotion = current.reduceMotion,
                hapticStrength = current.hapticStrength
            )
        )
    }

    suspend fun saveCurrentTheme(name: String): GlassThemeItem {
        val current = settingsStore.snapshot.value
        val id = "custom_${UUID.randomUUID().toString().take(8)}"
        val entity = ThemeEntity(
            id = id,
            name = name.ifBlank { "My Liquid Theme" },
            json = settingsStore.encodeSnapshotJson(current),
            builtIn = false
        )
        themeDao.insertTheme(entity)
        return GlassThemeItem(
            id = id,
            name = entity.name,
            snapshot = current,
            builtIn = false,
            previewColors = listOf(0xFF101322, current.accentColorHex, 0xFF64D2FF)
        )
    }

    suspend fun deleteCustomTheme(id: String) {
        themeDao.deleteCustomTheme(id)
    }
}
