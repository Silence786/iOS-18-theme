package com.glassos.vault

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassos.glass.BlurredBackdropLayer
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.util.Haptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Clean, responsive iOS-style Liquid Glass 4-Digit PIN Overlay used for App Locker and Privacy Vault.
 */
@Composable
fun LiquidGlassPinGate(
    title: String,
    subtitle: String,
    isCreateMode: Boolean,
    verifyPin: (String) -> Boolean,
    onCreatePin: (String) -> Unit,
    onUnlocked: () -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val accent = snapshot.effectiveAccentColor()
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var pinInput by remember { mutableStateOf("") }
    var firstCreatedPin by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val shakeX = remember { Animatable(0f) }

    suspend fun triggerWrongPin(msg: String) {
        errorMessage = msg
        Haptics.perform(view, Haptics.Type.REJECT, snapshot.hapticStrength)
        for (dx in listOf(-22f, 22f, -16f, 16f, -8f, 8f, 0f)) {
            shakeX.animateTo(dx, tween(34))
        }
        delay(120L)
        pinInput = ""
    }

    fun onDigitPressed(digit: Int) {
        if (pinInput.length >= 4) return
        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
        errorMessage = null
        val next = pinInput + digit.toString()
        pinInput = next
        if (next.length == 4) {
            scope.launch {
                if (isCreateMode) {
                    val stage1 = firstCreatedPin
                    if (stage1 == null) {
                        delay(80L)
                        firstCreatedPin = next
                        pinInput = ""
                    } else if (stage1 == next) {
                        onCreatePin(next)
                        delay(80L)
                        onUnlocked()
                    } else {
                        firstCreatedPin = null
                        triggerWrongPin("PINs did not match. Try again.")
                    }
                } else {
                    if (verifyPin(next)) {
                        Haptics.perform(view, Haptics.Type.CONFIRM, snapshot.hapticStrength)
                        onUnlocked()
                    } else {
                        triggerWrongPin("Incorrect PIN")
                    }
                }
            }
        }
    }

    val resolvedTitle = when {
        isCreateMode && firstCreatedPin == null -> "Create Vault PIN"
        isCreateMode -> "Confirm Vault PIN"
        else -> title
    }
    val resolvedSubtitle = when {
        isCreateMode && firstCreatedPin == null -> "Enter a 4-digit PIN to protect locked apps & hidden media"
        isCreateMode -> "Re-enter your 4-digit PIN to confirm"
        else -> subtitle
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = false) {}
            .testTag("liquid_glass_pin_gate"),
        contentAlignment = Alignment.Center
    ) {
        BlurredBackdropLayer(
            heavyBlur = true,
            scrimAlpha = 0.62f,
            extraBlurDp = 36.dp
        )

        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .liquidGlass(cornerRadius = 27.dp, tintLevel = GlassTintLevel.REGULAR, accentTint = accent, useLiveBlur = false),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = resolvedTitle,
                    color = Color.White,
                    style = textStyles.title2,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = errorMessage ?: resolvedSubtitle,
                    color = if (errorMessage != null) Color(0xFFFF6961) else Color.White.copy(alpha = 0.72f),
                    style = textStyles.caption1,
                    textAlign = TextAlign.Center
                )
            }

            // 4 Liquid Glass PIN Dots
            Row(
                modifier = Modifier.graphicsLayer { translationX = shakeX.value },
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until 4) {
                    val filled = i < pinInput.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) Color.White else Color.Transparent)
                            .border(
                                width = 1.6.dp,
                                color = if (filled) Color.White else Color.White.copy(alpha = 0.55f),
                                shape = CircleShape
                            )
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // 3x4 Keypad
            val rows = listOf(
                listOf(1, 2, 3),
                listOf(4, 5, 6),
                listOf(7, 8, 9)
            )
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rows.forEach { rowDigits ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowDigits.forEach { d ->
                            PinDigitKey(digit = d, onClick = { onDigitPressed(d) })
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onCancel != null) {
                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .glassPressScale(0.94f)
                                .clip(CircleShape)
                                .clickable(onClick = onCancel)
                                .testTag("pin_cancel"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Cancel", color = Color.White.copy(alpha = 0.85f), style = textStyles.subhead)
                        }
                    } else {
                        Spacer(Modifier.size(70.dp))
                    }

                    PinDigitKey(digit = 0, onClick = { onDigitPressed(0) })

                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .glassPressScale(0.94f)
                            .clip(CircleShape)
                            .clickable(enabled = pinInput.isNotEmpty()) {
                                Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                                if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                            }
                            .testTag("pin_backspace"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "Backspace",
                            tint = Color.White.copy(alpha = if (pinInput.isNotEmpty()) 0.92f else 0.35f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDigitKey(
    digit: Int,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(70.dp)
            .glassPressScale(0.92f)
            .liquidGlass(cornerRadius = 35.dp, tintLevel = GlassTintLevel.REGULAR, useLiveBlur = false)
            .clickable(onClick = onClick)
            .testTag("pin_key_$digit"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = digit.toString(),
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
