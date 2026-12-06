package com.justtrack.app.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

class JustTrackHaptics(
    private val view: View,
    private val vibrator: Vibrator?,
    private val enabled: Boolean,
) {
    fun tick() {
        if (!enabled) return
        vibrateOrFallback(
            predefinedEffect = VibrationEffect.EFFECT_TICK,
            fallbackDurationMs = 12L,
            viewConstant = HapticFeedbackConstants.CLOCK_TICK,
        )
    }

    fun click() {
        if (!enabled) return
        vibrateOrFallback(
            predefinedEffect = VibrationEffect.EFFECT_CLICK,
            fallbackDurationMs = 18L,
            viewConstant = HapticFeedbackConstants.KEYBOARD_TAP,
        )
    }

    fun heavy() {
        if (!enabled) return
        vibrateOrFallback(
            predefinedEffect = VibrationEffect.EFFECT_HEAVY_CLICK,
            fallbackDurationMs = 30L,
            viewConstant = HapticFeedbackConstants.LONG_PRESS,
        )
    }

    fun confirm() {
        if (!enabled) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        vibrateOrFallback(
            predefinedEffect = VibrationEffect.EFFECT_CLICK,
            fallbackDurationMs = 24L,
            viewConstant = constant,
        )
    }

    @Suppress("DEPRECATION")
    private fun vibrateOrFallback(
        predefinedEffect: Int,
        fallbackDurationMs: Long,
        viewConstant: Int,
    ) {
        val ranVibrator = runCatching {
            val vib = vibrator ?: return@runCatching false
            if (!vib.hasVibrator()) return@runCatching false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(predefinedEffect))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(
                    VibrationEffect.createOneShot(
                        fallbackDurationMs,
                        VibrationEffect.DEFAULT_AMPLITUDE,
                    ),
                )
            } else {
                vib.vibrate(fallbackDurationMs)
            }
            true
        }.getOrDefault(false)

        if (!ranVibrator) {
            view.performHapticFeedback(
                viewConstant,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING,
            )
        }
    }
}

@Suppress("DEPRECATION")
@Composable
fun rememberJustTrackHaptics(enabledOverride: Boolean? = null): JustTrackHaptics {
    val context = LocalContext.current
    val view = LocalView.current
    val enabled = enabledOverride ?: LocalHapticsEnabled.current
    val vibrator = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
    return remember(view, vibrator, enabled) {
        JustTrackHaptics(view = view, vibrator = vibrator, enabled = enabled)
    }
}
