package com.glassos.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

val LocalThemeSnapshot = compositionLocalOf { ThemeSnapshot() }
val LocalGlassEngine = compositionLocalOf<GlassEngine?> { null }
val LocalIsDarkTheme = compositionLocalOf { true }
val LocalGlassTextStyles = compositionLocalOf {
    GlassTypography.buildScale(FontChoice.IOS_PRO, 1.0f, boldText = false, trackingOffset = 0f)
}

@Composable
fun GlassThemeProvider(
    snapshot: ThemeSnapshot,
    engine: GlassEngine,
    content: @Composable () -> Unit
) {
    val textStyles = remember(
        snapshot.fontChoice,
        snapshot.fontScale,
        snapshot.boldText,
        snapshot.trackingOffset
    ) {
        GlassTypography.buildScale(
            snapshot.fontChoice,
            snapshot.fontScale,
            snapshot.boldText,
            snapshot.trackingOffset
        )
    }

    LifecycleResumeEffect(snapshot.tiltSheenEnabled) {
        if (snapshot.tiltSheenEnabled) engine.startSensorsIfAvailable() else engine.stopSensors()
        onPauseOrDispose {
            engine.stopSensors()
        }
    }

    val isDark = snapshot.isDarkResolved(isSystemInDarkTheme())
    val accent = snapshot.effectiveAccentColor()
    val colorScheme = if (!isDark) {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = accent,
            onSecondary = Color.White,
            surface = Color(0xFF1C1D22),
            onSurface = Color.White,
            background = Color(0xFF101116),
            onBackground = Color.White,
            surfaceVariant = Color(0xFF26272E),
            onSurfaceVariant = Color(0xFFE5E5EA)
        )
    } else {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = accent,
            onSecondary = Color.White,
            surface = Color(0xFF0A0A0D),
            onSurface = Color.White,
            background = Color(0xFF050507),
            onBackground = Color.White,
            surfaceVariant = Color(0xFF141519),
            onSurfaceVariant = Color(0xFFD1D1D6)
        )
    }

    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(
            LocalThemeSnapshot provides snapshot,
            LocalGlassEngine provides engine,
            LocalIsDarkTheme provides isDark,
            LocalGlassTextStyles provides textStyles,
            content = content
        )
    }
}

fun Modifier.liquidGlass(
    cornerRadius: Dp = GlassRadii.large,
    tintLevel: GlassTintLevel = GlassTintLevel.REGULAR,
    presetOverride: GlassPreset? = null,
    accentTint: Color? = null,
    useLiveBlur: Boolean = true
): Modifier = composed {
    val snapshot = LocalThemeSnapshot.current
    val engine = LocalGlassEngine.current
    val isDark = LocalIsDarkTheme.current
    val preset = presetOverride ?: snapshot.glassPreset

    val quality by (engine?.qualityManager?.effectiveQuality?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(EffectiveQuality.HIGH) })

    val scaledRadius = cornerRadius * snapshot.cornerScale
    val shape: Shape = RoundedCornerShape(scaledRadius)
    val isSolidFallback = snapshot.reduceTransparency || preset == GlassPreset.SOLID

    val resolvedTintColor = when {
        isSolidFallback -> if (isDark) Color(0xFF0D0E13) else Color(0xFF1D1E25)
        preset == GlassPreset.DARK_SMOKE -> Color(0xFF06070A)
        preset == GlassPreset.TINTED -> accentTint ?: snapshot.effectiveAccentColor()
        preset == GlassPreset.CLEAR_GLASS -> if (isDark) Color(0xFF101218) else Color(0xFF21232B)
        else -> if (isDark) Color(0xFF0E1016) else Color(0xFF1B1D24)
    }

    val effectiveAlpha = when {
        isSolidFallback -> 0.96f
        preset == GlassPreset.CLEAR_GLASS -> (snapshot.tintOpacity * 0.68f + 0.24f).coerceIn(0.28f, 0.56f)
        preset == GlassPreset.FROSTED -> (snapshot.tintOpacity * 1.35f + tintLevel.tintAlpha * 0.62f).coerceIn(0.48f, 0.86f)
        preset == GlassPreset.DARK_SMOKE -> (snapshot.tintOpacity * 1.45f + 0.36f).coerceIn(0.58f, 0.90f)
        preset == GlassPreset.TINTED -> (snapshot.tintOpacity * 1.15f + 0.24f).coerceIn(0.36f, 0.74f)
        else -> ((snapshot.tintOpacity + tintLevel.tintAlpha) * 0.72f + 0.20f).coerceIn(0.38f, 0.86f)
    } * if (snapshot.increaseContrast) 1.25f else 1f

    val rimWidthDp = (snapshot.rimThicknessDp * if (snapshot.increaseContrast) 1.4f else 1f).dp
    val rimAlpha = if (isSolidFallback) 0.30f else snapshot.specularRimIntensity.coerceIn(0f, 1f)

    val outerShadowElevation = if (snapshot.outerShadowStrength > 0.02f && quality != EffectiveQuality.BATTERY) {
        (snapshot.outerShadowStrength * 12f).dp
    } else 0.dp

    val topGlossAlpha = if (isSolidFallback) 0.08f else (0.18f * snapshot.specularRimIntensity).coerceIn(0.06f, 0.28f)
    val baseAlpha = effectiveAlpha.coerceIn(0.24f, 0.94f)

    // Note: Background blur is handled by BlurredBackdropLayer / Window blurBehind so
    // Modifier.liquidGlass renders crisp specular frost & refraction rims at 120fps without AGSL noise overhead.
    this
        .shadow(
            elevation = outerShadowElevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.26f * snapshot.outerShadowStrength),
            spotColor = Color.Black.copy(alpha = 0.32f * snapshot.outerShadowStrength)
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    resolvedTintColor.copy(alpha = (baseAlpha * 0.92f).coerceIn(0.22f, 0.94f))
                        .compositeOverHighlight(topGlossAlpha),
                    resolvedTintColor.copy(alpha = (baseAlpha + 0.07f).coerceIn(0.24f, 0.95f))
                )
            )
        )
        .drawWithContent {
            val cornerPx = scaledRadius.toPx()
            val w = this.size.width.coerceAtLeast(1f)
            val h = this.size.height.coerceAtLeast(1f)

            if (!isSolidFallback) {
                // Crisp Liquid Glass upper edge catchlight
                if (preset == GlassPreset.LIQUID || preset == GlassPreset.CLEAR_GLASS) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.14f * snapshot.specularRimIntensity),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = h * 0.42f
                        )
                    )
                }

                if (accentTint != null && preset != GlassPreset.TINTED) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accentTint.copy(alpha = 0.24f),
                                accentTint.copy(alpha = 0.08f)
                            )
                        )
                    )
                }
            }

            drawContent()

            // Specular Liquid Glass rim border
            if (rimWidthDp > 0.dp) {
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (0.74f * rimAlpha).coerceIn(0f, 1f)),
                            Color.White.copy(alpha = (0.20f * rimAlpha).coerceIn(0f, 1f)),
                            Color.White.copy(alpha = (0.08f * rimAlpha).coerceIn(0f, 1f)),
                            Color.White.copy(alpha = (0.36f * rimAlpha).coerceIn(0f, 1f))
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    ),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = rimWidthDp.toPx())
                )
            }
        }
}

private fun Color.compositeOverHighlight(highlightAlpha: Float): Color {
    val a = highlightAlpha.coerceIn(0f, 0.4f)
    return Color(
        red = (red * (1f - a) + a).coerceIn(0f, 1f),
        green = (green * (1f - a) + a).coerceIn(0f, 1f),
        blue = (blue * (1f - a) + a).coerceIn(0f, 1f),
        alpha = alpha
    )
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = GlassRadii.large,
    tintLevel: GlassTintLevel = GlassTintLevel.REGULAR,
    presetOverride: GlassPreset? = null,
    accentTint: Color? = null,
    useLiveBlur: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.liquidGlass(
            cornerRadius = cornerRadius,
            tintLevel = tintLevel,
            presetOverride = presetOverride,
            accentTint = accentTint,
            useLiveBlur = useLiveBlur
        ),
        content = content
    )
}

fun buildColorBlindMatrixFilter(mode: ColorFilterMode): ColorFilter? {
    val matrix = when (mode) {
        ColorFilterMode.NONE -> return null
        ColorFilterMode.GRAYSCALE -> ColorMatrix().apply { setToSaturation(0f) }
        ColorFilterMode.PROTANOPIA -> ColorMatrix(
            floatArrayOf(
                0.567f, 0.433f, 0f, 0f, 0f,
                0.558f, 0.442f, 0f, 0f, 0f,
                0f, 0.242f, 0.758f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ColorFilterMode.DEUTERANOPIA -> ColorMatrix(
            floatArrayOf(
                0.625f, 0.375f, 0f, 0f, 0f,
                0.700f, 0.300f, 0f, 0f, 0f,
                0f, 0.300f, 0.700f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ColorFilterMode.TRITANOPIA -> ColorMatrix(
            floatArrayOf(
                0.950f, 0.050f, 0f, 0f, 0f,
                0f, 0.433f, 0.567f, 0f, 0f,
                0f, 0.475f, 0.525f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
    return ColorFilter.colorMatrix(matrix)
}
