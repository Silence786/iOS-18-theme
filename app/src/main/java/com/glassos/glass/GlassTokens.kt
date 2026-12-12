package com.glassos.glass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

object GlassSystemColors {
    val BlueLight = Color(0xFF007AFF)
    val BlueDark = Color(0xFF0A84FF)
    val Green = Color(0xFF30D158)
    val Red = Color(0xFFFF453A)
    val Orange = Color(0xFFFF9F0A)
    val Yellow = Color(0xFFFFD60A)
    val Pink = Color(0xFFFF375F)
    val Purple = Color(0xFFBF5AF2)
    val Teal = Color(0xFF64D2FF)
    val Indigo = Color(0xFF5E5CE6)

    val Gray1 = Color(0xFF8E8E93)
    val Gray2 = Color(0xFF636366)
    val Gray3 = Color(0xFF48484A)
    val Gray4 = Color(0xFF3A3A3C)
    val Gray5 = Color(0xFF2C2C2E)
    val Gray6 = Color(0xFF1C1C1E)

    val AccentPresets = listOf(
        0xFF3A3F52, // Obsidian Slate
        0xFF27272A, // Carbon Dark
        0xFF52586B, // Space Titanium
        0xFF636366, // Graphite
        0xFF8E8E93, // Silver
        0xFF30D158,
        0xFFFF9F0A,
        0xFFFF453A,
        0xFFFF375F,
        0xFFBF5AF2,
        0xFF0A84FF,
        0xFFFFFFFF
    )
}

enum class GlassTintLevel(
    val tintAlpha: Float,
    val blurRadiusDp: Float,
    val saturationBoost: Float,
    val brightnessShift: Float
) {
    ULTRA_THIN(0.22f, 16f, 1.35f, 0.04f),
    THIN(0.34f, 24f, 1.45f, 0.05f),
    REGULAR(0.48f, 34f, 1.55f, 0.06f),
    THICK(0.66f, 48f, 1.65f, 0.08f),
    CHROME(0.78f, 60f, 1.85f, 0.10f)
}

@Serializable
enum class GlassPreset(val label: String) {
    CLEAR_GLASS("Clear Glass"),
    FROSTED("Frosted"),
    LIQUID("Liquid"),
    DARK_SMOKE("Dark Smoke"),
    TINTED("Tinted"),
    SOLID("Solid")
}

@Serializable
enum class ThemeMode(val label: String) {
    FOLLOW_SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    SCHEDULED("Scheduled (Sunset–Sunrise)")
}

@Serializable
enum class FontChoice(val label: String) {
    IOS_PRO("iPhone SF Pro"),
    IOS_ROUNDED("iPhone Rounded"),
    INTER("Inter"),
    OUTFIT("Outfit"),
    ROBOTO_FLEX("Roboto Flex"),
    SYSTEM("System Sans")
}

@Serializable
enum class IconStyle(val label: String) {
    IOS_DARK("iOS 18 Dark"),
    LIQUID_GLASS("Liquid Glass"),
    FROSTED_TILE("Frosted Tile"),
    TINTED_MONO("Tinted Monochrome"),
    ORIGINAL("Original"),
    OUTLINE_GLASS("Outline Glass")
}

@Serializable
enum class IconShape(val label: String) {
    SQUIRCLE("iOS Squircle"),
    CIRCLE("Circle"),
    ROUNDED_SQUARE("Rounded Square"),
    TEARDROP("Teardrop"),
    HEXAGON("Hexagon"),
    CUSTOM_SUPERELLIPSE("Superellipse")
}

@Serializable
enum class AppAnimStyle(val label: String) {
    IOS_ZOOM("iOS Zoom"),
    FADE("Fade"),
    SLIDE("Slide"),
    GLASS_MORPH("Glass Morph")
}

@Serializable
enum class QualityLevel(val label: String) {
    ULTRA("Ultra"),
    HIGH("High"),
    BALANCED("Balanced"),
    BATTERY("Battery"),
    ADAPTIVE("Adaptive")
}

@Serializable
enum class ColorFilterMode(val label: String) {
    NONE("None"),
    PROTANOPIA("Protanopia"),
    DEUTERANOPIA("Deuteranopia"),
    TRITANOPIA("Tritanopia"),
    GRAYSCALE("Grayscale")
}

@Serializable
enum class ControlCenterLayout(val label: String) {
    IOS("iOS 18"),
    COMPACT("Compact"),
    WIDE("Wide")
}

object GlassFonts {
    val IosProFamily: FontFamily by lazy {
        FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
    }
    val IosRoundedFamily: FontFamily by lazy {
        FontFamily(Font(R.font.nunito, FontWeight.Normal))
    }
    val InterFamily: FontFamily by lazy {
        FontFamily(Font(R.font.inter, FontWeight.Normal))
    }
    val OutfitFamily: FontFamily by lazy {
        FontFamily(Font(R.font.outfit, FontWeight.Normal))
    }

    fun resolve(choice: FontChoice): FontFamily = when (choice) {
        FontChoice.IOS_PRO -> IosProFamily
        FontChoice.IOS_ROUNDED -> IosRoundedFamily
        FontChoice.INTER -> InterFamily
        FontChoice.OUTFIT -> OutfitFamily
        FontChoice.ROBOTO_FLEX -> FontFamily.SansSerif
        FontChoice.SYSTEM -> FontFamily.SansSerif
    }
}

object GlassTypography {
    fun buildScale(
        fontChoice: FontChoice,
        scaleFactor: Float,
        boldText: Boolean,
        trackingOffset: Float
    ): GlassTextStyles {
        val family = GlassFonts.resolve(fontChoice)
        val scale = scaleFactor.coerceIn(0.8f, 2.0f)
        val baseWeight = if (boldText) FontWeight.SemiBold else FontWeight.Normal
        val mediumWeight = if (boldText) FontWeight.Bold else FontWeight.Medium
        val semiWeight = if (boldText) FontWeight.Bold else FontWeight.SemiBold

        return GlassTextStyles(
            largeTitle = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = (34f * scale).sp, lineHeight = (41f * scale).sp, letterSpacing = (0.37f + trackingOffset).sp),
            title1 = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = (28f * scale).sp, lineHeight = (34f * scale).sp, letterSpacing = (0.36f + trackingOffset).sp),
            title2 = TextStyle(fontFamily = family, fontWeight = semiWeight, fontSize = (22f * scale).sp, lineHeight = (28f * scale).sp, letterSpacing = (0.35f + trackingOffset).sp),
            title3 = TextStyle(fontFamily = family, fontWeight = semiWeight, fontSize = (20f * scale).sp, lineHeight = (25f * scale).sp, letterSpacing = (0.38f + trackingOffset).sp),
            headline = TextStyle(fontFamily = family, fontWeight = semiWeight, fontSize = (17f * scale).sp, lineHeight = (22f * scale).sp, letterSpacing = (-0.41f + trackingOffset).sp),
            body = TextStyle(fontFamily = family, fontWeight = baseWeight, fontSize = (17f * scale).sp, lineHeight = (22f * scale).sp, letterSpacing = (-0.41f + trackingOffset).sp),
            callout = TextStyle(fontFamily = family, fontWeight = baseWeight, fontSize = (16f * scale).sp, lineHeight = (21f * scale).sp, letterSpacing = (-0.32f + trackingOffset).sp),
            subhead = TextStyle(fontFamily = family, fontWeight = mediumWeight, fontSize = (15f * scale).sp, lineHeight = (20f * scale).sp, letterSpacing = (-0.24f + trackingOffset).sp),
            footnote = TextStyle(fontFamily = family, fontWeight = baseWeight, fontSize = (13f * scale).sp, lineHeight = (18f * scale).sp, letterSpacing = (-0.08f + trackingOffset).sp),
            caption1 = TextStyle(fontFamily = family, fontWeight = mediumWeight, fontSize = (12f * scale).sp, lineHeight = (16f * scale).sp, letterSpacing = trackingOffset.sp),
            caption2 = TextStyle(fontFamily = family, fontWeight = baseWeight, fontSize = (11f * scale).sp, lineHeight = (13f * scale).sp, letterSpacing = (0.07f + trackingOffset).sp)
        )
    }
}

@Immutable
data class GlassTextStyles(
    val largeTitle: TextStyle,
    val title1: TextStyle,
    val title2: TextStyle,
    val title3: TextStyle,
    val headline: TextStyle,
    val body: TextStyle,
    val callout: TextStyle,
    val subhead: TextStyle,
    val footnote: TextStyle,
    val caption1: TextStyle,
    val caption2: TextStyle
)

object GlassSpacing {
    val grid1: Dp = 4.dp
    val grid2: Dp = 8.dp
    val grid3: Dp = 12.dp
    val grid4: Dp = 16.dp
    val grid5: Dp = 20.dp
    val grid6: Dp = 24.dp
    val grid8: Dp = 32.dp
}

object GlassRadii {
    val small: Dp = 8.dp
    val medium: Dp = 14.dp
    val large: Dp = 22.dp
    val xlarge: Dp = 34.dp
    val widget: Dp = 24.dp
    val dock: Dp = 36.dp
}

object GlassShapes {
    /**
     * Generates a true superellipse (Lamé curve / iOS continuous-corner squircle) Path.
     * Exponent n=4.2 closely approximates iOS continuous corner curvature.
     */
    fun createSuperellipsePath(
        width: Float,
        height: Float,
        exponent: Float = 4.2f,
        steps: Int = 72
    ): Path {
        val path = Path()
        if (width <= 0f || height <= 0f) return path
        val a = width / 2f
        val b = height / 2f
        val n = exponent.coerceIn(2.0f, 8.0f)
        val p = 2f / n
        for (i in 0..steps) {
            val theta = (2.0 * Math.PI * i) / steps
            val cosT = cos(theta).toFloat()
            val sinT = sin(theta).toFloat()
            val x = a + a * sign(cosT) * abs(cosT).pow(p)
            val y = b + b * sign(sinT) * abs(sinT).pow(p)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }
}

object GlassMotion {
    const val DURATION_FAST = 120
    const val DURATION_MEDIUM = 220
    const val DURATION_NORMAL = 350
    const val DURATION_SLOW = 500
    const val REDUCE_MOTION_MS = 150

    fun <T> snappy(reduceMotion: Boolean = false): SpringSpec<T> =
        if (reduceMotion) SpringSpec(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
        else SpringSpec(dampingRatio = 0.86f, stiffness = 640f)

    fun <T> smooth(reduceMotion: Boolean = false): SpringSpec<T> =
        if (reduceMotion) SpringSpec(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
        else SpringSpec(dampingRatio = 0.90f, stiffness = 400f)

    fun <T> bouncy(reduceMotion: Boolean = false): SpringSpec<T> =
        if (reduceMotion) SpringSpec(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
        else SpringSpec(dampingRatio = 0.68f, stiffness = 460f)

    fun <T> interactive(): SpringSpec<T> =
        SpringSpec(dampingRatio = 0.90f, stiffness = 760f)

    fun <T> crossFadeTween() = tween<T>(durationMillis = REDUCE_MOTION_MS)
}

@Immutable
@Serializable
data class ThemeSnapshot(
    // Appearance
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val accentColorHex: Long = 0xFF3A3F52,
    val autoAccentFromWallpaper: Boolean = false,
    val glassPreset: GlassPreset = GlassPreset.LIQUID,
    val blurRadiusDp: Float = 28f,
    val tintOpacity: Float = 0.16f,
    val saturationBoost: Float = 1.55f,
    val brightnessShift: Float = 0.06f,
    val refractionStrength: Float = 0.80f,
    val chromaticAberration: Float = 0.010f,
    val specularRimIntensity: Float = 1.0f,
    val rimThicknessDp: Float = 1.25f,
    val innerShadowStrength: Float = 0.26f,
    val outerShadowStrength: Float = 0.20f,
    val grainAmount: Float = 0.015f,
    val tiltSheenEnabled: Boolean = true,
    val tiltSheenSensitivity: Float = 0.72f,
    val cornerScale: Float = 1.0f,
    val fontChoice: FontChoice = FontChoice.IOS_PRO,
    val fontScale: Float = 1.0f,
    val boldText: Boolean = false,
    val trackingOffset: Float = 0f,
    val appAnimStyle: AppAnimStyle = AppAnimStyle.IOS_ZOOM,
    val animSpeed: Float = 1.0f,

    // Home Screen
    val gridColumns: Int = 4,
    val gridRows: Int = 6,
    val iconSizeScale: Float = 1.0f,
    val showIconLabels: Boolean = true,
    val iconLabelSizeSp: Float = 12f,
    val iconLabelLines: Int = 1,
    val iconLabelColorMode: String = "auto",
    val iconLabelShadow: Boolean = true,
    val freePlacementMode: Boolean = false,
    val dockIconCount: Int = 4,
    val dockHeightDp: Float = 86f,
    val dockBlurScale: Float = 1.0f,
    val dockMagnifyOnDrag: Boolean = true,
    val dockHideInLandscape: Boolean = false,
    val lockLayout: Boolean = false,
    val showNotificationDots: Boolean = true,
    val showNotificationCount: Boolean = true,
    val showAppLibrary: Boolean = true,
    val hideStatusBar: Boolean = true,
    val hideNavBar: Boolean = false,
    val autoAddNewApps: Boolean = true,
    val folderStyle: String = "glass",
    val wallpaperScrollWithPages: Boolean = true,
    val doubleTapToLock: Boolean = true,
    val orientationMode: String = "portrait",

    // Icons
    val iconStyle: IconStyle = IconStyle.ORIGINAL,
    val iconShape: IconShape = IconShape.SQUIRCLE,
    val squircleExponent: Float = 4.2f,
    val iconGloss: Float = 0.75f,
    val iconRimLight: Float = 0.80f,
    val iconInnerShadow: Float = 0.35f,
    val iconGlyphScale: Float = 0.90f,
    val iconPaddingDp: Float = 4.0f,
    val iconSaturation: Float = 1.02f,
    val useBuiltInIosDarkPack: Boolean = false,
    val selectedIconPack: String = "",
    val legacyBgHandling: String = "auto_tint",
    val activeAppIconAlias: String = "default",

    // Wallpaper
    val activeWallpaperId: String = "curated_1",
    val activeWallpaperTarget: String = "both",
    val wallpaperAutoChangeHours: Int = 0,
    val liveWallpaperMode: String = "mesh_gradient",
    val liveWallpaperFps: Int = 60,
    val liveWallpaperParallax: Float = 0.6f,
    val wifiOnlyDownloads: Boolean = true,
    val sfwFilterEnabled: Boolean = true,

    // Control Center & Gestures
    val controlCenterLayout: ControlCenterLayout = ControlCenterLayout.IOS,
    val hotZoneWidthDp: Float = 88f,
    val hotZoneHeightFraction: Float = 0.35f,
    val hapticStrength: Float = 0.8f,
    val liquidVolumeHudEnabled: Boolean = true,
    val dynamicIslandEnabled: Boolean = true,
    val dynamicIslandScale: Float = 1.0f,
    val dynamicIslandOffsetX: Float = 0f,
    val dynamicIslandOffsetY: Float = 0f,
    val lockScreenOverlayEnabled: Boolean = true,
    val backgroundOverlayEnabled: Boolean = false,
    val lockClockColorHex: Long = 0xFFFFFFFF,
    val lockClockFontChoice: FontChoice = FontChoice.IOS_ROUNDED,
    val lockClockBold: Boolean = true,
    val swipeDownNotificationShade: Boolean = true,
    val gestureSwipeUp: String = "home",
    val gestureSwipeDownLeft: String = "notifications",
    val gestureSwipeDownRight: String = "control_center",
    val gestureDoubleTap: String = "lock_screen",
    val gesturePinch: String = "edit_mode",

    // Widgets
    val widgetCornerRadiusDp: Float = 26f,
    val smartStackAutoRotate: Boolean = true,
    val weatherUnitCelsius: Boolean = true,
    val weatherLocationQuery: String = "Auto",

    // Accessibility
    val reduceTransparency: Boolean = false,
    val increaseContrast: Boolean = false,
    val reduceMotion: Boolean = false,
    val buttonShapes: Boolean = false,
    val colorFilterMode: ColorFilterMode = ColorFilterMode.NONE,

    // Performance & Experimental Flags
    val qualityLevel: QualityLevel = QualityLevel.ADAPTIVE,
    val maxLiveBlurPanels: Int = 6,
    val targetFps: Int = 120,
    val disableEffectsBelowBatteryPct: Int = 15,
    val showFpsOverlay: Boolean = false,
    val experimentalTouchRipple: Boolean = false,
    val experimentalDepthWallpaper: Boolean = false,
    val experimentalHapticSheen: Boolean = false,

    // Onboarding & App Language
    val onboardingCompleted: Boolean = false,
    val appLanguageTag: String = "en",
    val dynamicWallpaperLuminance: Float = 0.25f,
    val dynamicWallpaperAccentHex: Long = 0xFF3A3F52
) {
    fun effectiveAccentColor(): Color {
        val hex = if (autoAccentFromWallpaper) dynamicWallpaperAccentHex else accentColorHex
        return Color(hex)
    }

    fun isDarkResolved(systemDark: Boolean): Boolean = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.FOLLOW_SYSTEM -> systemDark
        ThemeMode.SCHEDULED -> {
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            hour < 6 || hour >= 18
        }
    }
}
