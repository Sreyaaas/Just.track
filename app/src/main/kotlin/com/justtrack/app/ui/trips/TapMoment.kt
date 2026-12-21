package com.justtrack.app.ui.trips

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * How long the moment plays before the trip lands, even when the data was quicker: long enough to feel it,
 * short enough not to wait on it.
 */
const val TAP_MOMENT_MILLIS = 1900L

/** The feel of two phones meeting: a rising rumble that ends in a firm knock, and a light double tap when it's done. */
object TapFeel {
    private fun vibrator(context: Context): Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun meet(context: Context) {
        val v = vibrator(context) ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= 30 && v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, VibrationEffect.Composition.PRIMITIVE_THUD)) {
            v.vibrate(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.6f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 1f, 40)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f, 60)
                    .compose(),
            )
        } else {
            // A swell that builds, then one strong knock.
            val timings = longArrayOf(0, 60, 40, 70, 30, 90, 60, 120)
            val amps = intArrayOf(0, 40, 0, 90, 0, 160, 0, 255)
            v.vibrate(if (v.hasAmplitudeControl()) VibrationEffect.createWaveform(timings, amps, -1) else VibrationEffect.createWaveform(timings, -1))
        }
    }

    fun landed(context: Context) {
        val v = vibrator(context) ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= 30 && v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
            v.vibrate(VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f).addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 90).compose())
        } else if (Build.VERSION.SDK_INT >= 29) {
            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK))
        } else {
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 30, 80, 40), -1))
        }
    }

    /** A soft tick while the phones come closer, stronger the closer they are. */
    fun closer(context: Context, closeness: Float) {
        val v = vibrator(context) ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= 30 && v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)) {
            v.vibrate(VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, (0.3f + closeness * 0.7f).coerceAtMost(1f)).compose())
        }
    }
}

/**
 * Full screen, on both phones at once: a light pours from the top edge where the phones meet, a ring of it spreads
 * down the screen, sparks drift, and the trip's card rises into the middle and settles with a tick when it's in.
 * [sending] says which side this is; [done] turns the card's mark into a tick.
 */
@Composable
fun TapMoment(title: String, sending: Boolean, progress: Float?, done: Boolean, thing: String) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val wave = remember { Animatable(0f) }
    val card = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        wave.animateTo(1f, tween(1300, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(350)
        card.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow))
    }
    val loop = rememberInfiniteTransition(label = "tap")
    val spin by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "spin")
    val breathe by loop.animateFloat(0.85f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe")

    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = wave.value
                val top = Offset(size.width / 2f, 0f)
                // Dim everything first, then let the light take over the screen from the top edge.
                drawRect(Color.Black.copy(alpha = 0.55f + 0.25f * w))
                drawRect(
                    Brush.radialGradient(
                        listOf(primary.copy(alpha = 0.85f), tertiary.copy(alpha = 0.45f), Color.Transparent),
                        center = top, radius = (size.height * 1.3f * w).coerceAtLeast(1f),
                    ),
                )
                // The ring that rolls down from where the phones touch.
                for (i in 0..2) {
                    val t = ((w * 1.25f) - i * 0.18f).coerceIn(0f, 1f)
                    if (t <= 0f) continue
                    drawCircle(
                        color = Color.White.copy(alpha = (1f - t) * 0.7f),
                        radius = size.height * 1.15f * t,
                        center = top,
                        style = Stroke(width = (18f * (1f - t) + 2f).dp.toPx()),
                    )
                }
                // Sparks drifting down and out.
                val center = Offset(size.width / 2f, size.height * 0.46f)
                for (i in 0 until 26) {
                    val a = (i / 26f) * 2f * PI.toFloat() + spin * 2f * PI.toFloat() * (if (i % 2 == 0) 1f else -0.6f)
                    val r = size.minDimension * (0.28f + 0.14f * ((i * 37) % 10) / 10f) * card.value
                    val ca = cos(a.toDouble()).toFloat(); val sa = sin(a.toDouble()).toFloat()
                    drawCircle(
                        color = (if (i % 3 == 0) tertiary else Color.White).copy(alpha = 0.75f * card.value),
                        radius = (2f + (i % 4)).dp.toPx() * breathe,
                        center = Offset(center.x + ca * r, center.y + sa * r),
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.padding(32.dp).graphicsLayer {
                    translationY = (1f - card.value) * 420f
                    alpha = card.value.coerceIn(0f, 1f)
                },
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 24.dp,
                    modifier = Modifier.scale(0.9f + 0.1f * card.value),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 36.dp, vertical = 28.dp)) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
                            Canvas(Modifier.fillMaxSize()) {
                                drawCircle(Brush.linearGradient(listOf(primary, tertiary)))
                                if (progress != null && !done) {
                                    drawArc(Color.White.copy(alpha = 0.9f), -90f, 360f * progress.coerceIn(0f, 1f), false, style = Stroke(4.dp.toPx()))
                                }
                            }
                            Icon(
                                if (done) Icons.Rounded.Check else Icons.Rounded.Luggage,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(40.dp).scale(if (done) 1.1f else breathe),
                            )
                        }
                        Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
                        Text(
                            when {
                                done && sending -> "Sent"
                                done -> "It's in"
                                sending -> "Sending this $thing…"
                                else -> "Receiving a $thing…"
                            },
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    if (done) "" else "Keep the phones together",
                    style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.alpha(0.9f),
                )
            }
        }
    }
}

/** While waiting: a glow at the top edge that grows as the other phone comes closer. */
@Composable
fun ApproachGlow(closeness: Float, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val loop = rememberInfiniteTransition(label = "glow")
    val pulse by loop.animateFloat(0.6f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    Canvas(modifier.fillMaxWidth().height(120.dp)) {
        val strength = 0.25f + 0.75f * closeness
        drawRect(
            Brush.radialGradient(
                listOf(primary.copy(alpha = 0.55f * strength * pulse), Color.Transparent),
                center = Offset(size.width / 2f, 0f),
                radius = (size.width * (0.35f + 0.5f * closeness) * pulse).coerceAtLeast(1f),
            ),
        )
        drawCircle(primary.copy(alpha = 0.9f * strength), radius = (6f + 10f * closeness).dp.toPx() * pulse, center = Offset(size.width / 2f, 14.dp.toPx()))
    }
}
