package com.glassos.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

object Haptics {
    enum class Type {
        TAP,
        LONG_PRESS,
        TICK,
        CONFIRM,
        REJECT
    }

    fun perform(view: View?, type: Type, strength: Float = 1.0f) {
        if (strength <= 0.01f) return
        if (view != null) {
            val constant = when (type) {
                Type.TAP -> HapticFeedbackConstants.KEYBOARD_TAP
                Type.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
                Type.TICK -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    HapticFeedbackConstants.TEXT_HANDLE_MOVE
                } else {
                    HapticFeedbackConstants.CLOCK_TICK
                }
                Type.CONFIRM -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                }
                Type.REJECT -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.REJECT
                } else {
                    HapticFeedbackConstants.LONG_PRESS
                }
            }
            view.performHapticFeedback(constant)
            return
        }
    }

    fun vibrateOneShot(context: Context, durationMs: Long = 14L, strength: Float = 1.0f) {
        if (strength <= 0.01f) return
        val amplitude = (strength.coerceIn(0f, 1f) * 180).toInt().coerceIn(1, 255)
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
        }
    }
}
