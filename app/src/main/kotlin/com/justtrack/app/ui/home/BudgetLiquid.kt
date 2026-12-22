package com.justtrack.app.ui.home

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.justtrack.app.data.local.LiquidStore
import com.justtrack.app.domain.MoneyPet
import com.justtrack.app.domain.PetMood
import com.justtrack.app.ui.MonthlyPaceState
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.awaitCancellation

/** What's left of the month's budget, from 1 (all of it) to 0, and the colour that goes with how it's going. */
internal data class BudgetLiquid(val left: Float, val color: Color)

internal val LocalBudgetLiquid = compositionLocalOf<BudgetLiquid?> { null }

/** Hands the chart its liquid, when it's turned on and there's a budget to pour. */
@Composable
internal fun WithBudgetLiquid(pace: MonthlyPaceState?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val on by remember { LiquidStore.flow(context) }.collectAsState()
    val today = LocalDate.now()
    val liquid = if (on != true || pace == null || pace.budgetMinor <= 0L) null else remember(pace, today) {
        val left = (1f - pace.spentMinor.toFloat() / pace.budgetMinor).coerceIn(0f, 1f)
        val fast = MoneyPet.mood(null, today.toEpochDay(), pace.spentMinor, pace.budgetMinor, today.dayOfMonth, today.lengthOfMonth()) == PetMood.WORRIED
        BudgetLiquid(left, if (left <= 0f) Color(0xFFE5484D) else if (fast) Color(0xFFF08C2E) else Color(0xFF2F9BE8))
    }
    CompositionLocalProvider(LocalBudgetLiquid provides liquid) { Box(modifier) { content() } }
}

/**
 * The liquid itself, filling whatever round it's put in. It stays level with the world as the phone tilts, sloshes past
 * and settles, and drops with a splash when money is spent. Nothing runs while it lies still or the app is out of sight.
 */
@Composable
internal fun LiquidFill(liquid: BudgetLiquid, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    val animated = LocalAnimationsEnabled.current
    val target = remember { floatArrayOf(0f) }
    var awake by remember { mutableStateOf(false) }
    var angle by remember { mutableFloatStateOf(0f) }
    var level by remember { mutableFloatStateOf(liquid.left) }
    var swell by remember { mutableFloatStateOf(0f) }
    var phase by remember { mutableFloatStateOf(0f) }

    if (animated) LaunchedEffect(Unit) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return@LaunchedEffect
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return@LaunchedEffect
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]; val y = event.values[1]
                // Lying flat on a table there's no "down" to lean to, so it keeps its place.
                if (hypot(x, y) < 2.5f) return
                val turned = when (view.display?.rotation) { Surface.ROTATION_90 -> 90f; Surface.ROTATION_180 -> 180f; Surface.ROTATION_270 -> 270f; else -> 0f }
                val now = near(Math.toDegrees(atan2(x, y).toDouble()).toFloat() - turned, 0f)
                if (abs(near(now, target[0]) - target[0]) > 1.2f) { target[0] = now; awake = true }
            }
        }
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            try { awaitCancellation() } finally { sensors.unregisterListener(listener) }
        }
    }
    LaunchedEffect(liquid.left, animated) {
        if (!animated) level = liquid.left
        else if (abs(level - liquid.left) > 0.001f) { swell = 0.09f; awake = true }
    }
    LaunchedEffect(awake, liquid.left) {
        if (!awake) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var spin = 0f; var fall = 0f
            var last = withFrameNanos { it }
            while (awake) withFrameNanos { t ->
                val dt = ((t - last) / 1_000_000_000f).coerceIn(0f, 0.033f); last = t
                // Springs that give a little: it swings past level a couple of times, like water in a glass.
                spin += ((near(target[0], angle) - angle) * 60f - spin * 3.6f) * dt
                angle += spin * dt
                fall += ((liquid.left - level) * 26f - fall * 6f) * dt
                level += fall * dt
                swell = (maxOf(swell, (abs(spin) / 2200f).coerceAtMost(0.1f)) - swell * 1.1f * dt).coerceAtLeast(0f)
                phase += dt * 6f
                if (abs(spin) < 1.5f && abs(near(target[0], angle) - angle) < 0.4f && abs(level - liquid.left) < 0.002f && abs(fall) < 0.004f && swell < 0.004f) {
                    level = liquid.left; swell = 0f; awake = false
                }
            }
        }
    }
    Canvas(modifier) { liquid(level, angle, swell, phase, liquid.color) }
}

/** [angle] brought to the turn nearest [to], so it never goes the long way round. */
private fun near(angle: Float, to: Float): Float {
    var a = angle
    while (a - to > 180f) a -= 360f
    while (a - to < -180f) a += 360f
    return a
}

internal fun DrawScope.liquid(level: Float, angle: Float, swell: Float, phase: Float, color: Color) {
    val r = size.minDimension / 2f
    // Never quite dry: an empty budget leaves a red puddle to look at. Never quite full, so there's a surface to see.
    val y = center.y + r - 2f * r * (0.07f + level.coerceIn(0f, 1f) * 0.83f)
    fun wave(shift: Float, up: Float) = Path().apply {
        moveTo(center.x - 2f * r, center.y + 3f * r)
        var x = -2f * r
        while (x <= 2f * r) { lineTo(center.x + x, y - up + sin(x / r * PI.toFloat() * 1.25f + shift) * r * (swell + 0.018f)); x += r / 18f }
        lineTo(center.x + 2f * r, center.y + 3f * r); close()
    }
    rotate(angle, Offset(center.x, center.y)) {
        drawPath(wave(phase + 2f, r * 0.035f), color.copy(alpha = 0.16f))
        drawPath(wave(-phase, 0f), color.copy(alpha = 0.26f))
    }
}
