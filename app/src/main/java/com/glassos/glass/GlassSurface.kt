package com.glassos.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.cos
import kotlin.math.sin

val LocalThemeSnapshot = compositionLocalOf { ThemeSnapshot() }
val LocalGlassEngine = compositionLocalOf<GlassEngine?> { null }
val LocalGlassTextStyles = compositionLocalOf {
    GlassTypography.buildScale(FontChoice.INTER, 1.0f, boldText = false, trackingOffset = 0f)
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

    CompositionLocalProvider(
        LocalThemeSnapshot provides snapshot,
        LocalGlassEngine provides engine,
        LocalGlassTextStyles provides textStyles,
        content = content
    )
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
    val density = LocalDensity.current
    val preset = presetOverride ?: snapshot.glassPreset

    var size by remember { mutableStateOf(IntSize.Zero) }
    val tilt by (engine?.tilt?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(Offset.Zero) })
    val quality by (engine?.qualityManager?.effectiveQuality?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(EffectiveQuality.HIGH) })

    val canUseLivePanel = remember(useLiveBlur, snapshot.maxLiveBlurPanels) {
        if (!useLiveBlur || engine == null) false
        else engine.qualityManager.registerLiveBlurPanel(snapshot.maxLiveBlurPanels)
    }
    DisposableEffect(canUseLivePanel) {
        onDispose {
            if (canUseLivePanel) engine?.qualityManager?.unregisterLiveBlurPanel()
        }
    }

    val scaledRadius = cornerRadius * snapshot.cornerScale
    val shape: Shape = RoundedCornerShape(scaledRadius)
    val isSolidFallback = snapshot.reduceTransparency || preset == GlassPreset.SOLID

    val resolvedTintColor = when {
        isSolidFallback -> if (snapshot.themeMode == ThemeMode.LIGHT) Color(0xFFF2F2F7) else Color(0xFF1C1C1E)
        preset == GlassPreset.DARK_SMOKE -> Color(0xFF101218)
        preset == GlassPreset.TINTED -> accentTint ?: snapshot.effectiveAccentColor()
        preset == GlassPreset.CLEAR_GLASS -> Color.White
        else -> if (snapshot.themeMode == ThemeMode.LIGHT) Color(0xFFF8FAFF) else Color(0xFF1B2030)
    }

    val effectiveAlpha = when {
        isSolidFallback -> 0.98f
        preset == GlassPreset.CLEAR_GLASS -> (snapshot.tintOpacity * 0.35f).coerceIn(0.04f, 0.25f)
        preset == GlassPreset.FROSTED -> (snapshot.tintOpacity * 1.35f + tintLevel.tintAlpha * 0.5f).coerceIn(0.18f, 0.72f)
        preset == GlassPreset.DARK_SMOKE -> (snapshot.tintOpacity * 1.45f).coerceIn(0.32f, 0.78f)
        preset == GlassPreset.TINTED -> (snapshot.tintOpacity * 1.15f).coerceIn(0.18f, 0.58f)
        else -> ((snapshot.tintOpacity + tintLevel.tintAlpha) * 0.5f).coerceIn(0.12f, 0.65f)
    } * if (snapshot.increaseContrast) 1.25f else 1f

    val blurPx = with(density) {
        ((snapshot.blurRadiusDp + tintLevel.blurRadiusDp) * 0.5f).dp.toPx()
    }
    val cornerPx = with(density) { scaledRadius.toPx() }
    val rimWidthDp = (snapshot.rimThicknessDp * if (snapshot.increaseContrast) 1.4f else 1f).dp
    val rimAlpha = if (isSolidFallback) 0.22f else snapshot.specularRimIntensity.coerceIn(0f, 1f)

    val outerShadowElevation = if (snapshot.outerShadowStrength > 0.02f) {
        (snapshot.outerShadowStrength * 14f).dp
    } else 0.dp

    this
        .onSizeChanged { size = it }
        .shadow(
            elevation = outerShadowElevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.28f * snapshot.outerShadowStrength),
            spotColor = Color.Black.copy(alpha = 0.32f * snapshot.outerShadowStrength)
        )
        .clip(shape)
        .graphicsLayer {
            if (!isSolidFallback && canUseLivePanel && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && engine != null) {
                val effect = engine.buildBlurAndColorRenderEffect(
                    blurPx = blurPx,
                    saturation = snapshot.saturationBoost,
                    brightnessShift = snapshot.brightnessShift,
                    refractionStrength = if (preset == GlassPreset.LIQUID) snapshot.refractionStrength else 0f,
                    chromaticAberration = if (preset == GlassPreset.LIQUID) snapshot.chromaticAberration else 0f,
                    cornerRadiusPx = cornerPx,
                    widthPx = size.width.toFloat(),
                    heightPx = size.height.toFloat(),
                    tilt = if (snapshot.tiltSheenEnabled) tilt * snapshot.tiltSheenSensitivity else Offset.Zero,
                    quality = quality
                )
                if (effect != null) {
                    renderEffect = effect.asComposeRenderEffect()
                }
            }
        }
        .background(resolvedTintColor.copy(alpha = effectiveAlpha.coerceIn(0.04f, 0.98f)))
        .drawWithContent {
            drawContent()
            if (!isSolidFallback) {
                // Specular moving sheen driven by tilt
                if (snapshot.tiltSheenEnabled && preset == GlassPreset.LIQUID && quality != EffectiveQuality.BATTERY) {
                    val sheenCenter = Offset(
                        x = size.width * (0.35f + tilt.x * snapshot.tiltSheenSensitivity * 0.3f),
                        y = size.height * (0.20f + tilt.y * snapshot.tiltSheenSensitivity * 0.3f)
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f * snapshot.specularRimIntensity),
                                Color.Transparent
                            ),
                            center = sheenCenter,
                            radius = (size.width.coerceAtLeast(size.height) * 0.75f).coerceAtLeast(1f)
                        )
                    )
                }

                // Soft inner shadow along bottom-right
                if (snapshot.innerShadowStrength > 0.02f) {
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.22f * snapshot.innerShadowStrength)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(this.size.width, this.size.height)
                        ),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = rimWidthDp.toPx() * 2f)
                    )
                }

                // 2% anti-banding noise overlay on Ultra/High quality
                if (snapshot.grainAmount > 0.002f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    engine != null && quality >= EffectiveQuality.HIGH
                ) {
                    try {
                        val noiseShader = engine.obtainNoiseShader()
                        noiseShader.setFloatUniform("uAmount", snapshot.grainAmount)
                        noiseShader.setFloatUniform("uSeed", 1.37f)
                        drawRect(brush = ShaderBrush(noiseShader), alpha = 0.5f)
                    } catch (_: Throwable) {
                    }
                }
            }
        }
        .border(
            width = rimWidthDp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.72f * rimAlpha).coerceIn(0f, 1f)),
                    Color.White.copy(alpha = (0.18f * rimAlpha).coerceIn(0f, 1f)),
                    Color.White.copy(alpha = (0.04f * rimAlpha).coerceIn(0f, 1f)),
                    Color.White.copy(alpha = (0.30f * rimAlpha).coerceIn(0f, 1f))
                ),
                start = Offset.Zero,
                end = Offset(size.width.toFloat().coerceAtLeast(1f), size.height.toFloat().coerceAtLeast(1f))
            ),
            shape = shape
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
