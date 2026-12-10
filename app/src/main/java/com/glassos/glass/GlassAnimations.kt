package com.glassos.glass

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R

/**
 * Non-consuming spring press scale modifier so icons, tiles, and cards
 * compress smoothly on touch without blocking clickable or combinedClickable.
 */
fun Modifier.glassPressScale(
    pressedScale: Float = 0.88f
): Modifier = composed {
    val snapshot = LocalThemeSnapshot.current
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !snapshot.reduceMotion) pressedScale else 1f,
        animationSpec = GlassMotion.bouncy(snapshot.reduceMotion),
        label = "glass_press_scale"
    )

    this
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val downPos = down.position
                val slop = viewConfiguration.touchSlop
                isPressed = true
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val ch = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (ch == null || !ch.pressed || ch.isConsumed || (ch.position - downPos).getDistance() > slop) {
                            break
                        }
                    }
                } finally {
                    isPressed = false
                }
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

/**
 * Full-bleed wallpaper & frosted backdrop layer.
 * When [heavyBlur] is false (Home / Lock Screen), renders the wallpaper razor-sharp with zero blur.
 * When [heavyBlur] is true (Control Center / Shade / Folders / Spotlight), renders a rich blurred glass backdrop.
 */
@Composable
fun BlurredBackdropLayer(
    modifier: Modifier = Modifier,
    heavyBlur: Boolean = true,
    scrimAlpha: Float = 0.46f,
    extraBlurDp: Dp = 28.dp
) {
    val engine = LocalGlassEngine.current
    val snapshot = LocalThemeSnapshot.current
    val isDark = LocalIsDarkTheme.current
    val analysisState = engine?.backdropCache?.analysis?.collectAsStateWithLifecycle()
    val analysis = analysisState?.value

    val bmp = if (heavyBlur) {
        analysis?.heavyBlurBitmap ?: analysis?.mediumBlurBitmap ?: analysis?.sourceBitmap
    } else {
        analysis?.sourceBitmap
    }

    val blurModifier = if (heavyBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !snapshot.reduceTransparency && extraBlurDp > 0.dp) {
        Modifier.fillMaxSize().blur(extraBlurDp)
    } else {
        Modifier.fillMaxSize()
    }

    val imageBitmap = remember(bmp) { bmp?.asImageBitmap() }

    Box(modifier = modifier.fillMaxSize()) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = blurModifier
            )
        } else {
            val fallbackRes = if (isDark) R.drawable.wall_ios_purple_1796539511392 else R.drawable.wall_ios_blue_1796539511893
            Image(
                painter = painterResource(id = fallbackRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = blurModifier
            )
        }

        val effectiveScrim = when {
            snapshot.reduceTransparency -> 0.90f
            heavyBlur -> scrimAlpha.coerceIn(0f, 0.92f)
            isDark -> (scrimAlpha + 0.14f).coerceIn(0f, 0.45f)
            else -> scrimAlpha.coerceIn(0f, 0.25f)
        }

        if (effectiveScrim > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (snapshot.reduceTransparency) Color(0xEA0C0E14)
                        else Color(0xFF040710).copy(alpha = effectiveScrim)
                    )
            )
        }
    }
}
