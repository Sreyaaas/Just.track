package com.justtrack.app.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.justtrack.app.data.local.AppPreferences

/** How the big moments feel: ticks that come quicker and stronger, then a thump. */
internal class Buzz(context: Context) {
    private val motor: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
    }.getOrNull()?.takeIf { it.hasVibrator() }

    /** Phones with a good motor play crisp ready-made ticks; the rest get very short buzzes at the same moments. */
    private val crisp = Build.VERSION.SDK_INT >= 30 && motor?.areAllPrimitivesSupported(
        VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_CLICK,
    ) == true

    private fun play(effect: () -> VibrationEffect) { runCatching { motor?.vibrate(effect()) } }

    /** Ticks [gaps] milliseconds apart, building up, and the thump on the end if [bang]. */
    private fun ticks(gaps: List<Int>, bang: Boolean) = play {
        if (Build.VERSION.SDK_INT >= 30 && crisp) VibrationEffect.startComposition().apply {
            gaps.forEachIndexed { i, gap -> addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.25f + 0.65f * i / gaps.lastIndex, (gap - TICK).coerceAtLeast(0)) }
            if (bang) addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 40)
        }.compose()
        else VibrationEffect.createWaveform(
            (gaps.flatMap { listOf((it - TICK).toLong(), TICK.toLong()) } + if (bang) listOf(40L, 45L) else emptyList()).toLongArray(),
            (gaps.indices.flatMap { listOf(0, 40 + 130 * it / gaps.lastIndex) } + if (bang) listOf(0, 255) else emptyList()).toIntArray(), -1,
        )
    }

    /** Lasts [WIND_UP]; the thump is up to whoever draws it, with [pop]. */
    fun windUp() = ticks(LONG, bang = false)

    /** All of it in one go, for two phones meeting. */
    fun windUpAndPop() = ticks(LONG, bang = true)

    /** A quick run of it, while the share sheet comes up. */
    fun send() = ticks(SHORT, bang = true)

    /** The bang, then a patter that dies away. */
    fun pop() = play {
        if (Build.VERSION.SDK_INT >= 30 && crisp) VibrationEffect.startComposition().apply {
            addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f)
            listOf(0.5f, 0.4f, 0.3f).forEach { addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, it, 45) }
        }.compose()
        else VibrationEffect.createWaveform(longArrayOf(0, 45, 45, 10, 50, 10), intArrayOf(0, 255, 0, 90, 0, 50), -1)
    }

    fun stamp() = little()

    fun little() = play {
        if (Build.VERSION.SDK_INT >= 30 && crisp) VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.7f).compose()
        else VibrationEffect.createOneShot(22, 180)
    }

    companion object {
        const val WIND_UP = 900
        private const val TICK = 12

        /** From each tick to the next, in milliseconds; they add up to just under [WIND_UP]. */
        private val LONG = listOf(20, 140, 125, 110, 95, 85, 75, 65, 55, 50, 45)
        private val SHORT = listOf(15, 90, 75, 60, 50, 42)

        /** Null when vibration is switched off in Settings. */
        fun ifOn(context: Context): Buzz? = if (AppPreferences(context).state.value.hapticsEnabled) Buzz(context) else null

        /** For anything that sends a ticket or a trip to another app. */
        fun sending(context: Context) { ifOn(context)?.send() }
    }
}
