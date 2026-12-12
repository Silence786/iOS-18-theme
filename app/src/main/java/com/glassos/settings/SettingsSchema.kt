package com.glassos.settings

import com.glassos.glass.AppAnimStyle
import com.glassos.glass.ColorFilterMode
import com.glassos.glass.ControlCenterLayout
import com.glassos.glass.FontChoice
import com.glassos.glass.GlassPreset
import com.glassos.glass.IconShape
import com.glassos.glass.IconStyle
import com.glassos.glass.QualityLevel
import com.glassos.glass.ThemeMode
import com.glassos.glass.ThemeSnapshot

enum class SettingsCategory(val title: String, val subtitle: String, val iconHex: Long) {
    APPEARANCE("Appearance", "Glass material, blur, refraction, typography", 0xFF3A3F52),
    HOME("Home Screen", "Grid, dock, labels, folders, gestures", 0xFF30D158),
    ICONS("Icons", "Squircle, liquid glass style, alternate icon", 0xFFBF5AF2),
    WALLPAPER("Wallpaper", "Sources, API keys, auto-change, live shader", 0xFFFF375F),
    CONTROL_CENTER("Control Center & Gestures", "Tiles, layout, Dynamic Island, haptics", 0xFFFF9F0A),
    WIDGETS("Widgets", "Radius, Smart Stack, weather units", 0xFF64D2FF),
    ACCESSIBILITY("Accessibility", "Contrast, reduce transparency, color filters", 0xFF5E5CE6),
    PERMISSIONS("Permissions & Health", "Launcher role, overlay, accessibility service", 0xFF30D158),
    PERFORMANCE("Performance & Battery", "Adaptive quality, max blur panels, FPS", 0xFFFFD60A),
    THEMES("Themes", "12 presets, save, export .glasstheme, QR share", 0xFFFF69B4),
    BACKUP("Backup & Reset", "Export layout JSON, reset theme or all data", 0xFF8E8E93),
    ABOUT("About", "Version, privacy policy, developer menu", 0xFF636366)
}

sealed interface SettingItem {
    val key: String
    val category: SettingsCategory
    val title: String
    val subtitle: String
    val keywords: String
    val requiresRestart: Boolean get() = false
    val applyRealtime: Boolean get() = true

    data class Toggle(
        override val key: String,
        override val category: SettingsCategory,
        override val title: String,
        override val subtitle: String = "",
        override val keywords: String = "",
        val getter: (ThemeSnapshot) -> Boolean,
        val setter: (ThemeSnapshot, Boolean) -> ThemeSnapshot
    ) : SettingItem

    data class Slider(
        override val key: String,
        override val category: SettingsCategory,
        override val title: String,
        override val subtitle: String = "",
        override val keywords: String = "",
        val min: Float,
        val max: Float,
        val step: Float = 0f,
        val unit: String = "",
        val getter: (ThemeSnapshot) -> Float,
        val setter: (ThemeSnapshot, Float) -> ThemeSnapshot
    ) : SettingItem

    data class Choice(
        override val key: String,
        override val category: SettingsCategory,
        override val title: String,
        override val subtitle: String = "",
        override val keywords: String = "",
        val options: List<Pair<String, String>>,
        val getter: (ThemeSnapshot) -> String,
        val setter: (ThemeSnapshot, String) -> ThemeSnapshot
    ) : SettingItem

    data class ColorPicker(
        override val key: String,
        override val category: SettingsCategory,
        override val title: String,
        override val subtitle: String = "",
        override val keywords: String = "",
        val getter: (ThemeSnapshot) -> Long,
        val setter: (ThemeSnapshot, Long) -> ThemeSnapshot
    ) : SettingItem

    data class Action(
        override val key: String,
        override val category: SettingsCategory,
        override val title: String,
        override val subtitle: String = "",
        override val keywords: String = "",
        val actionId: String
    ) : SettingItem
}

object SettingsSchema {

    val allItems: List<SettingItem> = listOf(
        // A. APPEARANCE
        SettingItem.Choice(
            key = "theme_mode",
            category = SettingsCategory.APPEARANCE,
            title = "Theme Mode",
            subtitle = "Light, Dark, System, or Scheduled",
            keywords = "dark light theme auto schedule",
            options = ThemeMode.entries.map { it.name to it.label },
            getter = { it.themeMode.name },
            setter = { s, v -> s.copy(themeMode = ThemeMode.valueOf(v)) }
        ),
        SettingItem.Toggle(
            key = "auto_accent",
            category = SettingsCategory.APPEARANCE,
            title = "Auto Accent from Wallpaper",
            subtitle = "Extract dominant color using Palette & k-means",
            keywords = "dynamic accent wallpaper color",
            getter = { it.autoAccentFromWallpaper },
            setter = { s, v -> s.copy(autoAccentFromWallpaper = v) }
        ),
        SettingItem.ColorPicker(
            key = "accent_color",
            category = SettingsCategory.APPEARANCE,
            title = "Accent Color",
            subtitle = "Choose from 12 iOS system colors",
            keywords = "accent color tint blue",
            getter = { it.accentColorHex },
            setter = { s, v -> s.copy(accentColorHex = v, autoAccentFromWallpaper = false) }
        ),
        SettingItem.Choice(
            key = "glass_preset",
            category = SettingsCategory.APPEARANCE,
            title = "Glass Material Preset",
            subtitle = "Clear, Frosted, Liquid, Dark Smoke, Tinted, Solid",
            keywords = "preset frosted liquid clear smoke solid",
            options = GlassPreset.entries.map { it.name to it.label },
            getter = { it.glassPreset.name },
            setter = { s, v -> s.copy(glassPreset = GlassPreset.valueOf(v)) }
        ),
        SettingItem.Slider(
            key = "blur_radius",
            category = SettingsCategory.APPEARANCE,
            title = "Glass Blur Radius",
            keywords = "blur radius gaussian",
            min = 0f, max = 80f, unit = "dp",
            getter = { it.blurRadiusDp },
            setter = { s, v -> s.copy(blurRadiusDp = v) }
        ),
        SettingItem.Slider(
            key = "tint_opacity",
            category = SettingsCategory.APPEARANCE,
            title = "Glass Tint Opacity",
            keywords = "tint alpha opacity",
            min = 0f, max = 1f, unit = "",
            getter = { it.tintOpacity },
            setter = { s, v -> s.copy(tintOpacity = v) }
        ),
        SettingItem.Slider(
            key = "saturation_boost",
            category = SettingsCategory.APPEARANCE,
            title = "Glass Saturation",
            keywords = "saturation vibrancy",
            min = 0.5f, max = 2.2f,
            getter = { it.saturationBoost },
            setter = { s, v -> s.copy(saturationBoost = v) }
        ),
        SettingItem.Slider(
            key = "brightness_shift",
            category = SettingsCategory.APPEARANCE,
            title = "Glass Brightness Shift",
            keywords = "brightness luminance",
            min = -0.3f, max = 0.3f,
            getter = { it.brightnessShift },
            setter = { s, v -> s.copy(brightnessShift = v) }
        ),
        SettingItem.Slider(
            key = "refraction_strength",
            category = SettingsCategory.APPEARANCE,
            title = "Refraction Strength",
            subtitle = "AGSL edge bending (Android 13+)",
            keywords = "refraction agsl shader liquid",
            min = 0f, max = 1f,
            getter = { it.refractionStrength },
            setter = { s, v -> s.copy(refractionStrength = v) }
        ),
        SettingItem.Slider(
            key = "chromatic_aberration",
            category = SettingsCategory.APPEARANCE,
            title = "Chromatic Aberration",
            keywords = "chromatic prism rgb split",
            min = 0f, max = 0.02f,
            getter = { it.chromaticAberration },
            setter = { s, v -> s.copy(chromaticAberration = v) }
        ),
        SettingItem.Slider(
            key = "specular_rim",
            category = SettingsCategory.APPEARANCE,
            title = "Specular Rim Intensity",
            keywords = "rim highlight border specular",
            min = 0f, max = 1f,
            getter = { it.specularRimIntensity },
            setter = { s, v -> s.copy(specularRimIntensity = v) }
        ),
        SettingItem.Slider(
            key = "rim_thickness",
            category = SettingsCategory.APPEARANCE,
            title = "Rim Thickness",
            keywords = "rim border width",
            min = 0.5f, max = 3f, unit = "dp",
            getter = { it.rimThicknessDp },
            setter = { s, v -> s.copy(rimThicknessDp = v) }
        ),
        SettingItem.Slider(
            key = "inner_shadow",
            category = SettingsCategory.APPEARANCE,
            title = "Inner Shadow Strength",
            keywords = "inner shadow depth",
            min = 0f, max = 1f,
            getter = { it.innerShadowStrength },
            setter = { s, v -> s.copy(innerShadowStrength = v) }
        ),
        SettingItem.Slider(
            key = "outer_shadow",
            category = SettingsCategory.APPEARANCE,
            title = "Outer Shadow Strength",
            keywords = "outer shadow elevation",
            min = 0f, max = 1f,
            getter = { it.outerShadowStrength },
            setter = { s, v -> s.copy(outerShadowStrength = v) }
        ),
        SettingItem.Slider(
            key = "grain_amount",
            category = SettingsCategory.APPEARANCE,
            title = "Noise Grain Amount",
            keywords = "grain noise dithering",
            min = 0f, max = 0.1f,
            getter = { it.grainAmount },
            setter = { s, v -> s.copy(grainAmount = v) }
        ),
        SettingItem.Toggle(
            key = "tilt_sheen",
            category = SettingsCategory.APPEARANCE,
            title = "Gyroscope Tilt Sheen",
            subtitle = "Moving specular highlight on device tilt",
            keywords = "tilt gyroscope sheen",
            getter = { it.tiltSheenEnabled },
            setter = { s, v -> s.copy(tiltSheenEnabled = v) }
        ),
        SettingItem.Slider(
            key = "tilt_sensitivity",
            category = SettingsCategory.APPEARANCE,
            title = "Tilt Sheen Sensitivity",
            keywords = "tilt sensitivity",
            min = 0.1f, max = 1.5f,
            getter = { it.tiltSheenSensitivity },
            setter = { s, v -> s.copy(tiltSheenSensitivity = v) }
        ),
        SettingItem.Slider(
            key = "corner_scale",
            category = SettingsCategory.APPEARANCE,
            title = "Global Corner Roundness",
            keywords = "corner radius roundness",
            min = 0.7f, max = 1.3f,
            getter = { it.cornerScale },
            setter = { s, v -> s.copy(cornerScale = v) }
        ),
        SettingItem.Choice(
            key = "font_choice",
            category = SettingsCategory.APPEARANCE,
            title = "Font Family",
            keywords = "font inter outfit roboto",
            options = FontChoice.entries.map { it.name to it.label },
            getter = { it.fontChoice.name },
            setter = { s, v -> s.copy(fontChoice = FontChoice.valueOf(v)) }
        ),
        SettingItem.Slider(
            key = "font_scale",
            category = SettingsCategory.APPEARANCE,
            title = "Dynamic Text Size",
            keywords = "font size text scale",
            min = 0.8f, max = 2.0f,
            getter = { it.fontScale },
            setter = { s, v -> s.copy(fontScale = v) }
        ),
        SettingItem.Toggle(
            key = "bold_text",
            category = SettingsCategory.APPEARANCE,
            title = "Bold Text",
            keywords = "bold weight font",
            getter = { it.boldText },
            setter = { s, v -> s.copy(boldText = v) }
        ),
        SettingItem.Choice(
            key = "app_anim_style",
            category = SettingsCategory.APPEARANCE,
            title = "App Open Animation",
            keywords = "animation zoom morph fade slide",
            options = AppAnimStyle.entries.map { it.name to it.label },
            getter = { it.appAnimStyle.name },
            setter = { s, v -> s.copy(appAnimStyle = AppAnimStyle.valueOf(v)) }
        ),
        SettingItem.Slider(
            key = "anim_speed",
            category = SettingsCategory.APPEARANCE,
            title = "Animation Speed",
            keywords = "animation speed duration",
            min = 0.5f, max = 2.0f,
            getter = { it.animSpeed },
            setter = { s, v -> s.copy(animSpeed = v) }
        ),

        // B. HOME SCREEN
        SettingItem.Slider(
            key = "grid_cols",
            category = SettingsCategory.HOME,
            title = "Grid Columns",
            keywords = "grid columns home",
            min = 3f, max = 6f, step = 1f,
            getter = { it.gridColumns.toFloat() },
            setter = { s, v -> s.copy(gridColumns = v.toInt()) }
        ),
        SettingItem.Slider(
            key = "grid_rows",
            category = SettingsCategory.HOME,
            title = "Grid Rows",
            keywords = "grid rows home",
            min = 4f, max = 8f, step = 1f,
            getter = { it.gridRows.toFloat() },
            setter = { s, v -> s.copy(gridRows = v.toInt()) }
        ),
        SettingItem.Slider(
            key = "icon_size_scale",
            category = SettingsCategory.HOME,
            title = "Icon Size Scale",
            keywords = "icon size scale",
            min = 0.5f, max = 1.2f,
            getter = { it.iconSizeScale },
            setter = { s, v -> s.copy(iconSizeScale = v) }
        ),
        SettingItem.Toggle(
            key = "show_labels",
            category = SettingsCategory.HOME,
            title = "Show Icon Labels",
            keywords = "icon labels text",
            getter = { it.showIconLabels },
            setter = { s, v -> s.copy(showIconLabels = v) }
        ),
        SettingItem.Toggle(
            key = "free_placement",
            category = SettingsCategory.HOME,
            title = "iOS 18 Free Placement Mode",
            subtitle = "Place icons freely anywhere on the grid",
            keywords = "free placement ios 18",
            getter = { it.freePlacementMode },
            setter = { s, v -> s.copy(freePlacementMode = v) }
        ),
        SettingItem.Slider(
            key = "dock_count",
            category = SettingsCategory.HOME,
            title = "Dock Icons Count",
            keywords = "dock icons count",
            min = 3f, max = 6f, step = 1f,
            getter = { it.dockIconCount.toFloat() },
            setter = { s, v -> s.copy(dockIconCount = v.toInt()) }
        ),
        SettingItem.Slider(
            key = "dock_height",
            category = SettingsCategory.HOME,
            title = "Dock Height",
            keywords = "dock height",
            min = 68f, max = 110f, unit = "dp",
            getter = { it.dockHeightDp },
            setter = { s, v -> s.copy(dockHeightDp = v) }
        ),
        SettingItem.Toggle(
            key = "lock_layout",
            category = SettingsCategory.HOME,
            title = "Lock Home Layout",
            keywords = "lock layout edit",
            getter = { it.lockLayout },
            setter = { s, v -> s.copy(lockLayout = v) }
        ),
        SettingItem.Toggle(
            key = "notif_dots",
            category = SettingsCategory.HOME,
            title = "Notification Badges",
            keywords = "badges dots notification",
            getter = { it.showNotificationDots },
            setter = { s, v -> s.copy(showNotificationDots = v) }
        ),
        SettingItem.Toggle(
            key = "show_app_library",
            category = SettingsCategory.HOME,
            title = "Show App Library",
            keywords = "app library page",
            getter = { it.showAppLibrary },
            setter = { s, v -> s.copy(showAppLibrary = v) }
        ),
        SettingItem.Toggle(
            key = "double_tap_lock",
            category = SettingsCategory.HOME,
            title = "Double-Tap Empty Space to Lock",
            keywords = "double tap lock screen",
            getter = { it.doubleTapToLock },
            setter = { s, v -> s.copy(doubleTapToLock = v) }
        ),

        // C. ICONS
        SettingItem.Toggle(
            key = "dark_icons_toggle",
            category = SettingsCategory.ICONS,
            title = "Dark Icons (iOS 18)",
            subtitle = "On for dark iOS 18 icons, off for original mobile icons",
            keywords = "dark black white original mobile icons toggle",
            getter = { it.iconStyle == IconStyle.IOS_DARK || it.useBuiltInIosDarkPack },
            setter = { s, enabled ->
                if (enabled) {
                    s.copy(iconStyle = IconStyle.IOS_DARK, useBuiltInIosDarkPack = true)
                } else {
                    s.copy(iconStyle = IconStyle.ORIGINAL, useBuiltInIosDarkPack = false)
                }
            }
        ),
        SettingItem.Choice(
            key = "icon_style",
            category = SettingsCategory.ICONS,
            title = "Icon Glass Style",
            keywords = "icon style liquid frosted tinted outline original dark",
            options = IconStyle.entries.map { it.name to it.label },
            getter = { it.iconStyle.name },
            setter = { s, v ->
                val chosen = IconStyle.valueOf(v)
                s.copy(
                    iconStyle = chosen,
                    useBuiltInIosDarkPack = (chosen == IconStyle.IOS_DARK)
                )
            }
        ),
        SettingItem.Choice(
            key = "icon_shape",
            category = SettingsCategory.ICONS,
            title = "Icon Shape",
            keywords = "icon shape squircle circle hexagon",
            options = IconShape.entries.map { it.name to it.label },
            getter = { it.iconShape.name },
            setter = { s, v -> s.copy(iconShape = IconShape.valueOf(v)) }
        ),
        SettingItem.Slider(
            key = "squircle_exp",
            category = SettingsCategory.ICONS,
            title = "Superellipse Curvature",
            keywords = "squircle exponent curvature",
            min = 3.0f, max = 6.0f,
            getter = { it.squircleExponent },
            setter = { s, v -> s.copy(squircleExponent = v) }
        ),
        SettingItem.Slider(
            key = "icon_gloss",
            category = SettingsCategory.ICONS,
            title = "Icon Gloss Highlight",
            keywords = "icon gloss highlight",
            min = 0f, max = 1f,
            getter = { it.iconGloss },
            setter = { s, v -> s.copy(iconGloss = v) }
        ),
        SettingItem.Slider(
            key = "icon_rim",
            category = SettingsCategory.ICONS,
            title = "Icon Rim Light",
            keywords = "icon rim border",
            min = 0f, max = 1f,
            getter = { it.iconRimLight },
            setter = { s, v -> s.copy(iconRimLight = v) }
        ),
        SettingItem.Slider(
            key = "icon_glyph_scale",
            category = SettingsCategory.ICONS,
            title = "Foreground Glyph Size",
            keywords = "icon glyph size",
            min = 0.55f, max = 1.05f,
            getter = { it.iconGlyphScale },
            setter = { s, v -> s.copy(iconGlyphScale = v) }
        ),
        SettingItem.Slider(
            key = "icon_padding",
            category = SettingsCategory.ICONS,
            title = "Icon Inner Padding",
            keywords = "icon padding",
            min = 0f, max = 18f, unit = "dp",
            getter = { it.iconPaddingDp },
            setter = { s, v -> s.copy(iconPaddingDp = v) }
        ),
        SettingItem.Action(
            key = "alt_app_icon",
            category = SettingsCategory.ICONS,
            title = "Alternate GlassOS App Icon",
            subtitle = "Switch Clear, Dark, Tinted, Rainbow, Monochrome",
            keywords = "alternate app icon switch alias",
            actionId = "switch_alt_icon"
        ),
        SettingItem.Action(
            key = "pin_glass_shortcuts",
            category = SettingsCategory.ICONS,
            title = "Pin Liquid Glass Shortcuts to Other Launchers",
            subtitle = "Add Settings & Wallpaper Hub icons to your stock launcher",
            keywords = "pin shortcut other launcher",
            actionId = "pin_shortcuts"
        ),
        SettingItem.Action(
            key = "clear_icon_cache",
            category = SettingsCategory.ICONS,
            title = "Regenerate Icon Cache",
            subtitle = "Clear memory and WebP disk cache",
            keywords = "clear regenerate cache",
            actionId = "clear_icon_cache"
        ),

        // D. WALLPAPER
        SettingItem.Choice(
            key = "live_wallpaper_mode",
            category = SettingsCategory.WALLPAPER,
            title = "Live Wallpaper Shader Mode",
            keywords = "live wallpaper mesh aurora bubbles",
            options = listOf(
                "mesh_gradient" to "iOS 18 Mesh Blobs",
                "aurora" to "Northern Aurora",
                "glass_bubbles" to "Floating Glass Bubbles"
            ),
            getter = { it.liveWallpaperMode },
            setter = { s, v -> s.copy(liveWallpaperMode = v) }
        ),
        SettingItem.Slider(
            key = "live_wallpaper_fps",
            category = SettingsCategory.WALLPAPER,
            title = "Live Wallpaper Target FPS",
            keywords = "live wallpaper fps",
            min = 30f, max = 60f, step = 30f,
            getter = { it.liveWallpaperFps.toFloat() },
            setter = { s, v -> s.copy(liveWallpaperFps = v.toInt()) }
        ),
        SettingItem.Choice(
            key = "wallpaper_auto_change",
            category = SettingsCategory.WALLPAPER,
            title = "Auto-Change Wallpaper Interval",
            keywords = "auto change wallpaper schedule worker",
            options = listOf("0" to "Off", "1" to "Every 1 Hour", "6" to "Every 6 Hours", "24" to "Daily"),
            getter = { it.wallpaperAutoChangeHours.toString() },
            setter = { s, v -> s.copy(wallpaperAutoChangeHours = v.toIntOrNull() ?: 0) }
        ),
        SettingItem.Toggle(
            key = "wifi_only_dl",
            category = SettingsCategory.WALLPAPER,
            title = "Wi-Fi Only Wallpaper Downloads",
            keywords = "wifi downloads",
            getter = { it.wifiOnlyDownloads },
            setter = { s, v -> s.copy(wifiOnlyDownloads = v) }
        ),
        SettingItem.Toggle(
            key = "sfw_filter",
            category = SettingsCategory.WALLPAPER,
            title = "Safe Content Filter (SFW Only)",
            keywords = "sfw safe filter",
            getter = { it.sfwFilterEnabled },
            setter = { s, v -> s.copy(sfwFilterEnabled = v) }
        ),
        SettingItem.Action(
            key = "configure_api_keys",
            category = SettingsCategory.WALLPAPER,
            title = "Manage Wallpaper API Keys",
            subtitle = "Optional Unsplash, Pexels, Pixabay, Custom Feed URL",
            keywords = "api key unsplash pexels pixabay",
            actionId = "manage_api_keys"
        ),

        // E. CONTROL CENTER & GESTURES
        SettingItem.Choice(
            key = "cc_layout",
            category = SettingsCategory.CONTROL_CENTER,
            title = "Control Center Layout",
            keywords = "control center layout ios compact wide",
            options = ControlCenterLayout.entries.map { it.name to it.label },
            getter = { it.controlCenterLayout.name },
            setter = { s, v -> s.copy(controlCenterLayout = ControlCenterLayout.valueOf(v)) }
        ),
        SettingItem.Slider(
            key = "haptic_strength",
            category = SettingsCategory.CONTROL_CENTER,
            title = "Haptic Feedback Strength",
            keywords = "haptics vibration strength",
            min = 0f, max = 1f,
            getter = { it.hapticStrength },
            setter = { s, v -> s.copy(hapticStrength = v) }
        ),
        SettingItem.Toggle(
            key = "dynamic_island",
            category = SettingsCategory.CONTROL_CENTER,
            title = "Dynamic Island Style Pill",
            subtitle = "Decorative glass capsule near camera cutout",
            keywords = "dynamic island pill cutout",
            getter = { it.dynamicIslandEnabled },
            setter = { s, v -> s.copy(dynamicIslandEnabled = v) }
        ),
        SettingItem.Slider(
            key = "dynamic_island_scale",
            category = SettingsCategory.CONTROL_CENTER,
            title = "Dynamic Island Size",
            keywords = "dynamic island scale",
            min = 0.7f, max = 1.4f,
            getter = { it.dynamicIslandScale },
            setter = { s, v -> s.copy(dynamicIslandScale = v) }
        ),
        SettingItem.Toggle(
            key = "background_overlay_enabled",
            category = SettingsCategory.CONTROL_CENTER,
            title = "Background Edge Overlay Service",
            subtitle = "Keep Control Center edge swipe & wake lock screen active outside Silence Launcher (off saves battery)",
            keywords = "background service running battery overlay edge",
            getter = { it.backgroundOverlayEnabled },
            setter = { s, v -> s.copy(backgroundOverlayEnabled = v) }
        ),
        SettingItem.Toggle(
            key = "lock_screen_overlay",
            category = SettingsCategory.CONTROL_CENTER,
            title = "iOS Lock Screen & Dynamic Island on Wake",
            subtitle = "Show Liquid Glass lock screen & animated Dynamic Island on screen wake",
            keywords = "lock screen dynamic island wake",
            getter = { it.lockScreenOverlayEnabled },
            setter = { s, v -> s.copy(lockScreenOverlayEnabled = v) }
        ),
        SettingItem.Toggle(
            key = "swipe_down_shade",
            category = SettingsCategory.CONTROL_CENTER,
            title = "Glass Notification Shade on Home Swipe",
            keywords = "notification shade swipe down",
            getter = { it.swipeDownNotificationShade },
            setter = { s, v -> s.copy(swipeDownNotificationShade = v) }
        ),
        SettingItem.Toggle(
            key = "hide_status_bar",
            category = SettingsCategory.CONTROL_CENTER,
            title = "Use iOS Top Bar & Block System Shade",
            subtitle = "Hides Android status bar inside Launcher so top swipe opens Silence Control Center",
            keywords = "status bar hide system control center top bar",
            getter = { it.hideStatusBar },
            setter = { s, v -> s.copy(hideStatusBar = v) }
        ),
        SettingItem.Toggle(
            key = "liquid_volume_hud",
            category = SettingsCategory.CONTROL_CENTER,
            title = "iPhone Liquid Glass Side Volume Bar",
            subtitle = "Show iOS Liquid Glass volume capsule on side hardware volume buttons",
            keywords = "volume bar side buttons liquid glass iphone hud",
            getter = { it.liquidVolumeHudEnabled },
            setter = { s, v -> s.copy(liquidVolumeHudEnabled = v) }
        ),

        // F. WIDGETS
        SettingItem.Slider(
            key = "widget_radius",
            category = SettingsCategory.WIDGETS,
            title = "Widget Corner Radius",
            keywords = "widget corner radius",
            min = 12f, max = 36f, unit = "dp",
            getter = { it.widgetCornerRadiusDp },
            setter = { s, v -> s.copy(widgetCornerRadiusDp = v) }
        ),
        SettingItem.Toggle(
            key = "smart_stack_rotate",
            category = SettingsCategory.WIDGETS,
            title = "Smart Stack Auto-Rotation",
            keywords = "smart stack widget rotate",
            getter = { it.smartStackAutoRotate },
            setter = { s, v -> s.copy(smartStackAutoRotate = v) }
        ),
        SettingItem.Toggle(
            key = "weather_celsius",
            category = SettingsCategory.WIDGETS,
            title = "Use Celsius (°C)",
            keywords = "weather celsius fahrenheit units",
            getter = { it.weatherUnitCelsius },
            setter = { s, v -> s.copy(weatherUnitCelsius = v) }
        ),

        // G. ACCESSIBILITY
        SettingItem.Toggle(
            key = "reduce_transparency",
            category = SettingsCategory.ACCESSIBILITY,
            title = "Reduce Transparency",
            subtitle = "Replaces glass blur with solid high-legibility panels",
            keywords = "reduce transparency solid accessibility",
            getter = { it.reduceTransparency },
            setter = { s, v -> s.copy(reduceTransparency = v) }
        ),
        SettingItem.Toggle(
            key = "increase_contrast",
            category = SettingsCategory.ACCESSIBILITY,
            title = "Increase Contrast",
            subtitle = "Stronger specular borders and opacity",
            keywords = "contrast borders accessibility",
            getter = { it.increaseContrast },
            setter = { s, v -> s.copy(increaseContrast = v) }
        ),
        SettingItem.Toggle(
            key = "reduce_motion",
            category = SettingsCategory.ACCESSIBILITY,
            title = "Reduce Motion",
            subtitle = "Replaces springs with 150ms cross-fades",
            keywords = "reduce motion animation accessibility",
            getter = { it.reduceMotion },
            setter = { s, v -> s.copy(reduceMotion = v) }
        ),
        SettingItem.Toggle(
            key = "button_shapes",
            category = SettingsCategory.ACCESSIBILITY,
            title = "Button Shapes",
            keywords = "button shapes accessibility",
            getter = { it.buttonShapes },
            setter = { s, v -> s.copy(buttonShapes = v) }
        ),
        SettingItem.Choice(
            key = "color_filter",
            category = SettingsCategory.ACCESSIBILITY,
            title = "Color Blindness Filter",
            keywords = "protanopia deuteranopia tritanopia grayscale",
            options = ColorFilterMode.entries.map { it.name to it.label },
            getter = { it.colorFilterMode.name },
            setter = { s, v -> s.copy(colorFilterMode = ColorFilterMode.valueOf(v)) }
        ),

        // I. PERFORMANCE & BATTERY
        SettingItem.Choice(
            key = "quality_level",
            category = SettingsCategory.PERFORMANCE,
            title = "Glass Rendering Quality",
            keywords = "quality ultra high balanced battery adaptive",
            options = QualityLevel.entries.map { it.name to it.label },
            getter = { it.qualityLevel.name },
            setter = { s, v -> s.copy(qualityLevel = QualityLevel.valueOf(v)) }
        ),
        SettingItem.Slider(
            key = "max_blur_panels",
            category = SettingsCategory.PERFORMANCE,
            title = "Max Simultaneous Live Blur Panels",
            keywords = "max live blur panels performance",
            min = 2f, max = 12f, step = 1f,
            getter = { it.maxLiveBlurPanels.toFloat() },
            setter = { s, v -> s.copy(maxLiveBlurPanels = v.toInt()) }
        ),
        SettingItem.Slider(
            key = "battery_cutoff",
            category = SettingsCategory.PERFORMANCE,
            title = "Disable Heavy Glass Below Battery %",
            keywords = "battery saver threshold",
            min = 5f, max = 40f, step = 5f, unit = "%",
            getter = { it.disableEffectsBelowBatteryPct.toFloat() },
            setter = { s, v -> s.copy(disableEffectsBelowBatteryPct = v.toInt()) }
        ),

        // K. BACKUP & RESET
        SettingItem.Action(
            key = "export_theme_action",
            category = SettingsCategory.BACKUP,
            title = "Export Theme (.glasstheme)",
            subtitle = "Shareable zip package (never includes API keys)",
            keywords = "export theme zip share",
            actionId = "export_theme"
        ),
        SettingItem.Action(
            key = "import_theme_action",
            category = SettingsCategory.BACKUP,
            title = "Import Theme (.glasstheme)",
            keywords = "import theme file",
            actionId = "import_theme"
        ),
        SettingItem.Action(
            key = "reset_theme_action",
            category = SettingsCategory.BACKUP,
            title = "Reset Appearance to Default",
            keywords = "reset theme appearance",
            actionId = "reset_theme"
        ),
        SettingItem.Action(
            key = "reset_all_action",
            category = SettingsCategory.BACKUP,
            title = "Reset All Settings & Layout",
            subtitle = "Requires typing RESET to confirm",
            keywords = "reset everything factory",
            actionId = "reset_all"
        )
    )
}
