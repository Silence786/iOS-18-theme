package com.glassos.theme

import com.glassos.glass.AppAnimStyle
import com.glassos.glass.FontChoice
import com.glassos.glass.GlassPreset
import com.glassos.glass.IconShape
import com.glassos.glass.IconStyle
import com.glassos.glass.ThemeMode
import com.glassos.glass.ThemeSnapshot

object PresetThemes {
    val all: List<GlassThemeItem> = listOf(
        GlassThemeItem(
            id = "preset_ios_light",
            name = "iOS Light",
            builtIn = true,
            previewColors = listOf(0xFFE8F1FF, 0xFF007AFF, 0xFF64D2FF),
            snapshot = ThemeSnapshot(
                themeMode = ThemeMode.LIGHT,
                accentColorHex = 0xFF007AFF,
                autoAccentFromWallpaper = false,
                glassPreset = GlassPreset.FROSTED,
                blurRadiusDp = 34f,
                tintOpacity = 0.34f,
                refractionStrength = 0.45f,
                iconStyle = IconStyle.ORIGINAL,
                useBuiltInIosDarkPack = false
            )
        ),
        GlassThemeItem(
            id = "preset_ios_dark",
            name = "iOS Dark",
            builtIn = true,
            previewColors = listOf(0xFF0B0C10, 0xFF3A3F52, 0xFF636366),
            snapshot = ThemeSnapshot(
                themeMode = ThemeMode.DARK,
                accentColorHex = 0xFF3A3F52,
                autoAccentFromWallpaper = false,
                glassPreset = GlassPreset.LIQUID,
                blurRadiusDp = 30f,
                tintOpacity = 0.24f,
                refractionStrength = 0.72f,
                iconStyle = IconStyle.IOS_DARK,
                useBuiltInIosDarkPack = true
            )
        ),
        GlassThemeItem(
            id = "preset_midnight_glass",
            name = "Midnight Glass",
            builtIn = true,
            previewColors = listOf(0xFF060814, 0xFF64D2FF, 0xFF0A84FF),
            snapshot = ThemeSnapshot(
                themeMode = ThemeMode.DARK,
                accentColorHex = 0xFF64D2FF,
                autoAccentFromWallpaper = false,
                glassPreset = GlassPreset.DARK_SMOKE,
                blurRadiusDp = 42f,
                tintOpacity = 0.42f,
                specularRimIntensity = 0.88f,
                refractionStrength = 0.78f,
                iconStyle = IconStyle.FROSTED_TILE,
                useBuiltInIosDarkPack = false
            )
        ),
        GlassThemeItem(
            id = "preset_sunset_liquid",
            name = "Sunset Liquid",
            builtIn = true,
            previewColors = listOf(0xFF2B1122, 0xFFFF9F0A, 0xFFFF375F),
            snapshot = ThemeSnapshot(
                themeMode = ThemeMode.DARK,
                accentColorHex = 0xFFFF9F0A,
                autoAccentFromWallpaper = false,
                glassPreset = GlassPreset.LIQUID,
                blurRadiusDp = 26f,
                tintOpacity = 0.22f,
                saturationBoost = 1.7f,
                refractionStrength = 0.85f,
                chromaticAberration = 0.012f,
                iconStyle = IconStyle.LIQUID_GLASS,
                useBuiltInIosDarkPack = false
            )
        ),
        GlassThemeItem(
            id = "preset_aurora",
            name = "Aurora",
            builtIn = true,
            previewColors = listOf(0xFF0A1D2B, 0xFF30D158, 0xFF64D2FF),
            snapshot = ThemeSnapshot(
                themeMode = ThemeMode.DARK,
                accentColorHex = 0xFF30D158,
                autoAccentFromWallpaper = false,
                glassPreset = GlassPreset.LIQUID,
                blurRadiusDp = 32f,
                tintOpacity = 0.25f,
                refractionStrength = 0.70f,
                fontChoice = FontChoice.OUTFIT,
                iconStyle = IconStyle.LIQUID_GLASS,
                useBuiltInIosDarkPack = false
            )
        ),
        GlassThemeItem(
            id = "preset_mono_tinted",
            name = "Mono Tinted",
            builtIn = true,
            previewColors = listOf(0xFF1C1C1E, 0xFFE5E5EA, 0xFF8E8E93),
            snapshot = ThemeSnapshot(
                themeMode = ThemeMode.DARK,
                accentColorHex = 0xFFFFFFFF,
                autoAccentFromWallpaper = false,
                glassPreset = GlassPreset.TINTED,
                blurRadiusDp = 36f,
                tintOpacity = 0.28f,
                saturationBoost = 0.7f,
                iconStyle = IconStyle.TINTED_MONO,
                useBuiltInIosDarkPack = false
            )
        ),
        GlassThemeItem(
            id = "preset_pastel",
            name = "Pastel",
            builtIn = true,
            previewColors = listOf(0xFFF3ECFF, 0xFFBF5AF2, 0xFFFF69B4),
            snapshot = ThemeSnapshot(
                themeMode = ThemeMode.LIGHT,
                accentColorHex = 0xFFBF5AF2,
                autoAccentFromWallpaper = false,
                glassPreset = GlassPreset.FROSTED,
                blurRadiusDp = 44f,
                tintOpacity = 0.36f,
                fontChoice = FontChoice.OUTFIT,
                iconStyle = IconStyle.FROSTED_TILE,
                useBuiltInIosDarkPack = false
            )
        ),
        GlassThemeItem(
            id = "preset_neon",
            name = "Neon",
            builtIn = true,
            previewColors = listOf(0xFF0A051E, 0xFFFF375F, 0xFF00C7BE),
            snapshot = ThemeSnapshot(
                themeMode = ThemeMode.DARK,
                accentColorHex = 0xFFFF375F,
                autoAccentFromWallpaper = false,
                glassPreset = GlassPreset.LIQUID,
                blurRadiusDp = 22f,
                tintOpacity = 0.20f,
                saturationBoost = 1.95f,
                specularRimIntensity = 0.95f,
                refractionStrength = 0.90f,
                chromaticAberration = 0.015f,
                iconStyle = IconStyle.OUTLINE_GLASS,
                useBuiltInIosDarkPack = false
            )
        ),
        GlassThemeItem(
            id = "preset_forest",
            name = "Forest",
            builtIn = true,
            previewColors = listOf(0xFF0B1F16, 0xFF30D158, 0xFF00C7BE),
            snapshot = ThemeSnapshot(
                themeMode = ThemeMode.DARK,
                accentColorHex = 0xFF30D158,
                autoAccentFromWallpaper = false,
                glassPreset = GlassPreset.TINTED,
                blurRadiusDp = 30f,
                tintOpacity = 0.26f,
                iconStyle = IconStyle.LIQUID_GLASS,
                useBuiltInIosDarkPack = false
            )
        ),
        GlassThemeItem(
            id = "preset_ocean",
            name = "Ocean",
            builtIn = true,
            previewColors = listOf(0xFF051C36, 0xFF0A84FF, 0xFF64D2FF),
            snapshot = ThemeSnapshot(
                themeMode = ThemeMode.DARK,
                accentColorHex = 0xFF64D2FF,
                autoAccentFromWallpaper = false,
                glassPreset = GlassPreset.CLEAR_GLASS,
                blurRadiusDp = 24f,
                tintOpacity = 0.16f,
                refractionStrength = 0.80f,
                iconStyle = IconStyle.LIQUID_GLASS,
                useBuiltInIosDarkPack = false
            )
        ),
        GlassThemeItem(
            id = "preset_rose",
            name = "Rose",
            builtIn = true,
            previewColors = listOf(0xFF280D18, 0xFFFF375F, 0xFFFF69B4),
            snapshot = ThemeSnapshot(
                themeMode = ThemeMode.DARK,
                accentColorHex = 0xFFFF375F,
                autoAccentFromWallpaper = false,
                glassPreset = GlassPreset.TINTED,
                blurRadiusDp = 32f,
                tintOpacity = 0.28f,
                appAnimStyle = AppAnimStyle.GLASS_MORPH,
                iconStyle = IconStyle.TINTED_MONO,
                useBuiltInIosDarkPack = false
            )
        ),
        GlassThemeItem(
            id = "preset_graphite",
            name = "Graphite",
            builtIn = true,
            previewColors = listOf(0xFF0D0D10, 0xFF2C2C32, 0xFF636366),
            snapshot = ThemeSnapshot(
                themeMode = ThemeMode.DARK,
                accentColorHex = 0xFF636366,
                autoAccentFromWallpaper = false,
                glassPreset = GlassPreset.DARK_SMOKE,
                blurRadiusDp = 46f,
                tintOpacity = 0.45f,
                iconShape = IconShape.SQUIRCLE,
                iconStyle = IconStyle.IOS_DARK,
                useBuiltInIosDarkPack = true
            )
        )
    )
}
