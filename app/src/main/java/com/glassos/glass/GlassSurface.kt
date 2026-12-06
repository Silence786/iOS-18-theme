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
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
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

    LaunchedEffect(snapshot.tiltSheenEnabled) {
        if (snapshot.tiltSheenEnabled) engine.startSensorsIfAvailable() else engine.stopSensors()
    }

    val isDark = snapshot.isDarkResolved(isSystemInDarkTheme())
    val accent = snapshot.effectiveAccentColor()
    val colorScheme = if (!isDark) {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = accent,
            onSecondary = Color.White,
            surface = Color(0xFF1A2034),
            onSurface = Color.White,
            background = Color(0xFF0A1022),
            onBackground = Color.White,
            surfaceVariant = Color(0xFF232B45),
            onSurfaceVariant = Color(0xFFDCE3F5)
        )
    } else {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = accent,
            onSecondary = Color.White,
            surface = Color(0xFF0B0E18),
            onSurface = Color.White,
            background = Color(0xFF04060D),
            onBackground = Color.White,
            surfaceVariant = Color(0xFF141928),
            onSurfaceVariant = Color(0xFFD2DAEE)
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

    var size by remember { mutableStateOf(IntSize.Zero) }
    val tilt by (engine?.tilt?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(Offset.Zero) })
    val quality by (engine?.qualityManager?.effectiveQuality?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(EffectiveQuality.HIGH) })

    val scaledRadius = cornerRadius * snapshot.cornerScale
    val shape: Shape = RoundedCornerShape(scaledRadius)
    val isSolidFallback = snapshot.reduceTransparency || preset == GlassPreset.SOLID

    val resolvedTintColor = when {
        isSolidFallback -> if (isDark) Color(0xFF10131C) else Color(0xFF1E263B)
        preset == GlassPreset.DARK_SMOKE -> Color(0xFF080A12)
        preset == GlassPreset.TINTED -> accentTint ?: snapshot.effectiveAccentColor()
        preset == GlassPreset.CLEAR_GLASS -> if (isDark) Color(0xFF101628) else Color(0xFF243356)
        else -> if (isDark) Color(0xFF0C101C) else Color(0xFF1C2744)
    }

    val effectiveAlpha = when {
        isSolidFallback -> 0.96f
        preset == GlassPreset.CLEAR_GLASS -> (snapshot.tintOpacity * 0.65f + 0.14f).coerceIn(0.18f, 0.42f)
        preset == GlassPreset.FROSTED -> (snapshot.tintOpacity * 1.35f + tintLevel.tintAlpha * 0.55f).coerceIn(0.32f, 0.78f)
        preset == GlassPreset.DARK_SMOKE -> (snapshot.tintOpacity * 1.45f + 0.25f).coerceIn(0.45f, 0.84f)
        preset == GlassPreset.TINTED -> (snapshot.tintOpacity * 1.15f + 0.12f).coerceIn(0.24f, 0.62f)
        else -> ((snapshot.tintOpacity + tintLevel.tintAlpha) * 0.65f + 0.14f).coerceIn(0.26f, 0.76f)
    } * if (snapshot.increaseContrast) 1.25f else 1f

    val rimWidthDp = (snapshot.rimThicknessDp * if (snapshot.increaseContrast) 1.4f else 1f).dp
    val rimAlpha = if (isSolidFallback) 0.25f else snapshot.specularRimIntensity.coerceIn(0f, 1f)

    val outerShadowElevation = if (snapshot.outerShadowStrength > 0.02f) {
        (snapshot.outerShadowStrength * 14f).dp
    } else 0.dp

    val topGlossAlpha = if (isSolidFallback) 0.06f else (0.14f * snapshot.specularRimIntensity).coerceIn(0.04f, 0.24f)
    val baseAlpha = effectiveAlpha.coerceIn(0.16f, 0.96f)

    // Note: Background blur is handled by BlurredBackdropLayer / Window blurBehind so
    // Modifier.liquidGlass never blurs foreground text, buttons, or icons inside the card.
    this
        .onSizeChanged { size = it }
        .shadow(
            elevation = outerShadowElevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.28f * snapshot.outerShadowStrength),
            spotColor = Color.Black.copy(alpha = 0.34f * snapshot.outerShadowStrength)
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    resolvedTintColor.copy(alpha = baseAlpha).compositeOverHighlight(topGlossAlpha),
                    resolvedTintColor.copy(alpha = (baseAlpha + 0.08f).coerceIn(0.20f, 0.96f))
                )
            )
        )
        .drawWithContent {
            if (!isSolidFallback) {
                val cornerPx = scaledRadius.toPx()
                // Subtle liquid top sheen behind content
                if (snapshot.tiltSheenEnabled && preset == GlassPreset.LIQUID && quality != EffectiveQuality.BATTERY) {
                    val sheenCenter = Offset(
                        x = size.width * (0.35f + tilt.x * snapshot.tiltSheenSensitivity * 0.3f),
                        y = size.height * (0.20f + tilt.y * snapshot.tiltSheenSensitivity * 0.3f)
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.11f * snapshot.specularRimIntensity),
                                Color.Transparent
                            ),
                            center = sheenCenter,
                            radius = (size.width.coerceAtLeast(size.height) * 0.78f).coerceAtLeast(1f)
                        )
                    )
                }

                if (accentTint != null && preset != GlassPreset.TINTED) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accentTint.copy(alpha = 0.20f),
                                accentTint.copy(alpha = 0.06f)
                            )
                        )
                    )
                }

                // Soft inner edge depth behind content
                if (snapshot.innerShadowStrength > 0.02f) {
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.09f * snapshot.specularRimIntensity),
                                Color.Black.copy(alpha = 0.22f * snapshot.innerShadowStrength)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(this.size.width, this.size.height)
                        ),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = rimWidthDp.toPx() * 1.5f)
                    )
                }

                // Subtle anti-banding grain behind text
                if (snapshot.grainAmount > 0.002f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    engine != null && quality >= EffectiveQuality.HIGH && useLiveBlur
                ) {
                    try {
                        val noiseShader = engine.obtainNoiseShader()
                        noiseShader.setFloatUniform("uAmount", snapshot.grainAmount)
                        noiseShader.setFloatUniform("uSeed", 1.37f)
                        drawRect(brush = ShaderBrush(noiseShader), alpha = 0.25f)
                    } catch (_: Throwable) {
                    }
                }
            }
            drawContent()
        }
        .border(
            width = rimWidthDp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.72f * rimAlpha).coerceIn(0f, 1f)),
                    Color.White.copy(alpha = (0.20f * rimAlpha).coerceIn(0f, 1f)),
                    Color.White.copy(alpha = (0.06f * rimAlpha).coerceIn(0f, 1f)),
                    Color.White.copy(alpha = (0.34f * rimAlpha).coerceIn(0f, 1f))
                ),
                start = Offset.Zero,
                end = Offset(size.width.toFloat().coerceAtLeast(1f), size.height.toFloat().coerceAtLeast(1f))
            ),
            shape = shape
        )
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
