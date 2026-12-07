package com.glassos.theme

import com.glassos.glass.ThemeSnapshot
import kotlinx.serialization.Serializable

@Serializable
data class ThemePackage(
    val formatVersion: Int = 1,
    val id: String = "",
    val name: String = "Imported Theme",
    val author: String = "GlassOS User",
    val createdAt: Long = System.currentTimeMillis(),
    val snapshot: ThemeSnapshot = ThemeSnapshot(),
    val wallpaperDataBase64: String? = null,
    val iconOverridesJson: String? = null
)

data class GlassThemeItem(
    val id: String,
    val name: String,
    val snapshot: ThemeSnapshot,
    val builtIn: Boolean,
    val previewColors: List<Long>
)
