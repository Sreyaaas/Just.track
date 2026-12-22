package com.justtrack.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay

/**
 * A little town built from your spending: a building for each category, taller the more went there, under a sky
 * that follows the clock. The big ones stand at the edges, so the chart sits in the open between them.
 */
@Composable
internal fun MoneyCity(phase: State<Float>, k: Float, dark: Boolean, paper: Color, spent: List<Pair<Color, Float>>, modifier: Modifier) {
    var hour by remember { mutableFloatStateOf(hourNow()) }
    LaunchedEffect(Unit) { while (true) { delay(5 * 60_000L); hour = hourNow() } }
    Canvas(modifier) { drawCity(phase.value, hour, k, dark, paper, spent) }
}

private fun hourNow(): Float = LocalTime.now().let { it.hour + it.minute / 60f }

/** The sky's top and bottom, and how lit the windows are, at a few hours; the rest is blended. */
private class Sky(val hour: Float, val top: Color, val low: Color, val lit: Float)

private val skies = listOf(
    Sky(0f, Color(0xFF3B3FA8), Color(0xFF7D6BD6), 1f),
    Sky(5f, Color(0xFF4A50B8), Color(0xFFC58BD8), 0.7f),
    Sky(6.5f, Color(0xFF8FA8F0), Color(0xFFFFB48A), 0.2f),
    Sky(9f, Color(0xFF62B6FF), Color(0xFFBFE6FF), 0f),
    Sky(15.5f, Color(0xFF5AA9FF), Color(0xFFC9ECFF), 0f),
    Sky(17.7f, Color(0xFF8E7BEA), Color(0xFFFF9A6B), 0.45f),
    Sky(19f, Color(0xFF5A4CC0), Color(0xFFF0709B), 0.9f),
    Sky(21f, Color(0xFF3B3FA8), Color(0xFF7D6BD6), 1f),
    Sky(24f, Color(0xFF3B3FA8), Color(0xFF7D6BD6), 1f),
)

private fun skyAt(hour: Float): Sky {
    val next = skies.indexOfFirst { it.hour >= hour }.coerceAtLeast(1)
    val a = skies[next - 1]
    val b = skies[next]
    val f = ((hour - a.hour) / (b.hour - a.hour)).coerceIn(0f, 1f)
    return Sky(hour, lerp(a.top, b.top, f), lerp(a.low, b.low, f), a.lit + (b.lit - a.lit) * f)
}

private const val TURN = (2 * PI).toFloat()

/** Where each building stands and how wide it is, as parts of the page: biggest spending first. */
private val plots = listOf(0f to 0.21f, 0.80f to 0.20f, 0.21f to 0.16f, 0.65f to 0.15f, 0.37f to 0.14f, 0.51f to 0.14f)

internal fun DrawScope.drawCity(phase: Float, hour: Float, k: Float, dark: Boolean, paper: Color, spent: List<Pair<Color, Float>>) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f || spent.isEmpty()) return
    val t = phase * TURN
    val sky = skyAt(hour)
    // Everything is mixed into the page's own colour, so the words on top always read.
    val much = (if (dark) 0.34f else 0.42f) * k.coerceAtMost(1.35f)
    val top = lerp(paper, sky.top, much * 0.55f)
    val low = lerp(paper, sky.low, much)
    drawRect(Brush.verticalGradient(0f to top, 0.45f to lerp(paper, lerp(sky.top, sky.low, 0.5f), much * 0.6f), 0.85f to low))
    val unit = w / 400f

    // Stars come out with the windows.
    if (sky.lit > 0.4f) {
        val rng = java.util.Random(11)
        repeat(46) { i ->
            val at = Offset(rng.nextFloat() * w, rng.nextFloat() * h * 0.62f)
            val twinkle = 0.55f + 0.45f * sin(t * 6 + i * 1.7f)
            drawCircle((if (dark) Color.White else sky.top).copy(alpha = (sky.lit - 0.4f) * 0.9f * twinkle * k.coerceAtMost(1f)), (0.8f + rng.nextFloat() * 1.2f) * unit * 1.2f, at)
        }
    }

    // The sun from six to half past six, the moon the rest of the time, both crossing from left to right.
    val day = hour in 6f..18.5f
    val across = if (day) (hour - 6f) / 12.5f else ((hour - 18.5f + 24f) % 24f) / 11.5f
    val light = Offset(w * (0.10f + 0.80f * across), h * (0.60f - 0.42f * sin(across * PI.toFloat())))
    val glow = if (day) lerp(Color(0xFFFFC93C), Color(0xFFFF7A3C), abs(across - 0.5f) * 1.6f) else Color(0xFFFFF1C9)
    val moonOnPaper = if (day || dark) glow else Color(0xFFB9A6F2)
    drawCircle(Brush.radialGradient(listOf(moonOnPaper.copy(alpha = 0.35f * much / 0.42f), Color.Transparent), light, 90 * unit), 90 * unit, light)
    val disc = lerp(paper, moonOnPaper, (much * 1.9f).coerceAtMost(0.95f))
    drawCircle(disc, 24 * unit, light)
    if (!day) drawCircle(lerp(top, low, light.y / h), 20 * unit, light + Offset(11 * unit, -7 * unit))

    // Clouds go once round in a loop, each at its own height.
    listOf(Triple(0.12f, 0.20f, 1f), Triple(0.62f, 0.31f, 0.72f), Triple(0.40f, 0.56f, 0.85f)).forEachIndexed { i, (start, y, s) ->
        val x = ((start + phase * (if (i == 1) 2 else 1)) % 1f) * (w + 160 * unit) - 80 * unit
        cloud(Offset(x, h * y), 30 * unit * s, lerp(paper, if (dark) lerp(sky.low, Color.White, 0.35f) else Color.White, if (dark) much * 0.75f else 0.85f))
    }

    // A far row of rooftops, faded by the distance.
    val far = lerp(low, lerp(sky.top, Color.Black, if (dark) 0f else 0.1f), if (dark) 0.22f else 0.24f)
    val rng = java.util.Random(5)
    var fx = -4 * unit
    while (fx < w) {
        val fw = (22 + rng.nextInt(26)) * unit
        val middle = 1f - abs((fx + fw / 2) / w - 0.5f) * 1.3f
        val fh = h * (0.155f + 0.05f * rng.nextFloat() + 0.05f * (1f - middle))
        drawRect(far, Offset(fx, h - fh), Size(fw + 1, fh))
        fx += fw
    }

    val most = spent.maxOf { it.second }.coerceAtLeast(1f)
    // The inner, smaller ones first, so the big ones at the edges stand in front.
    plots.indices.reversed().forEach { i ->
        val (color, amount) = spent.getOrNull(i) ?: (spent[i % spent.size].first to 0f)
        val (x, wide) = plots[i]
        val tall = h * (0.115f + 0.195f * sqrt((amount / most).coerceIn(0f, 1f)))
        building(i, x * w, wide * w, tall, lerp(paper, vivid(color), much * (if (dark) 1.15f else 1.05f)), sky.lit, dark, paper, t, unit)
    }

    // The metro runs along the front, right to left, with a wait between trains.
    val track = h * 0.905f
    val deck = lerp(paper, sky.top, much * 0.8f)
    val run = (phase * 5f) % 1f
    drawRect(deck, Offset(0f, track), Size(w, 5 * unit))
    for (p in 0..5) drawRect(deck, Offset((30 + p * 70) * unit, track), Size(7 * unit, h - track))
    if (run < 0.55f) {
        val car = 46 * unit
        val head = w - (run / 0.55f) * (w + car * 4)
        val body = lerp(paper, Color(0xFF7A3FD0), (much * 1.5f).coerceAtMost(0.8f))
        repeat(4) { c ->
            val cx = head + c * car
            drawRoundRect(body, Offset(cx, track - 15 * unit), Size(car - 2 * unit, 15 * unit), CornerRadius(4 * unit))
            repeat(4) { n -> drawRoundRect(lerp(paper, Color(0xFFFFE08A), 0.35f + 0.5f * sky.lit), Offset(cx + (5 + n * 10) * unit, track - 11.5f * unit), Size(6.5f * unit, 5 * unit), CornerRadius(1.2f * unit)) }
        }
    }
}

private fun DrawScope.cloud(at: Offset, r: Float, color: Color) {
    val shape = Path().apply {
        addRoundRect(androidx.compose.ui.geometry.RoundRect(at.x - r * 1.5f, at.y - r * 0.32f, at.x + r * 1.5f, at.y + r * 0.32f, CornerRadius(r * 0.32f)))
        addOval(androidx.compose.ui.geometry.Rect(Offset(at.x - r * 0.45f, at.y - r * 0.32f), r * 0.55f))
        addOval(androidx.compose.ui.geometry.Rect(Offset(at.x + r * 0.42f, at.y - r * 0.22f), r * 0.42f))
    }
    drawPath(shape, color)
}

/** One category's building. [kind] picks its roof and windows, so each keeps its look as its height changes. */
private fun DrawScope.building(kind: Int, x: Float, wide: Float, tall: Float, wall: Color, lit: Float, dark: Boolean, paper: Color, t: Float, unit: Float) {
    val h = size.height
    val top = h - tall
    val gap = 3 * unit
    val left = x + gap / 2
    val width = wide - gap
    val shade = lerp(wall, Color.Black, if (dark) 0.22f else 0.10f)
    when (kind) {
        // A tower with a mast that blinks.
        0 -> {
            drawRect(wall, Offset(left + width * 0.18f, top - 16 * unit), Size(width * 0.5f, 17 * unit))
            val mast = left + width * 0.43f
            drawRect(shade, Offset(mast - unit, top - 44 * unit), Size(2 * unit, 28 * unit))
            drawCircle(Color(0xFFFF4D4D).copy(alpha = 0.35f + 0.5f * (0.5f + 0.5f * sin(t * 30))), 2.6f * unit, Offset(mast, top - 45 * unit))
        }
        // Steps up to one side.
        1 -> {
            drawRect(wall, Offset(left + width * 0.45f, top - 26 * unit), Size(width * 0.55f, 27 * unit))
            drawRect(wall, Offset(left + width * 0.7f, top - 42 * unit), Size(width * 0.3f, 17 * unit))
        }
        // A pitched roof.
        2 -> drawPath(Path().apply { moveTo(left - 2 * unit, top); lineTo(left + width / 2, top - 24 * unit); lineTo(left + width + 2 * unit, top); close() }, shade)
        // A dome.
        3 -> drawArc(shade, 180f, 180f, true, Offset(left + width * 0.12f, top - width * 0.38f), Size(width * 0.76f, width * 0.76f))
        // A water tank.
        4 -> {
            drawRect(shade, Offset(left + width * 0.56f, top - 8 * unit), Size(2 * unit, 9 * unit))
            drawRect(shade, Offset(left + width * 0.56f + 14 * unit, top - 8 * unit), Size(2 * unit, 9 * unit))
            drawRoundRect(shade, Offset(left + width * 0.56f - 2 * unit, top - 20 * unit), Size(20 * unit, 13 * unit), CornerRadius(3 * unit))
        }
        // A slanted top.
        else -> drawPath(Path().apply { moveTo(left, top + unit); lineTo(left + width, top - 18 * unit); lineTo(left + width, top + unit); close() }, wall)
    }
    drawRect(wall, Offset(left, top), Size(width, tall))
    // The side away from the light.
    drawRect(shade.copy(alpha = 0.55f), Offset(left + width * 0.82f, top), Size(width * 0.18f, tall))

    val columns = (width * 0.82f / (15 * unit)).toInt().coerceAtLeast(2)
    val step = width * 0.82f / columns
    val rowStep = (if (kind % 2 == 0) 19 else 16) * unit
    val off = lerp(wall, if (dark) Color.Black else Color.White, if (dark) 0.22f else 0.42f)
    val on = lerp(paper, Color(0xFFFFD45E), if (dark) 0.62f else 0.85f)
    clipRect(left, top, left + width, h) {
        var y = top + 11 * unit
        var row = 0
        while (y < h) {
            repeat(columns) { c ->
                val seed = (row * 31 + c * 17 + kind * 53) % 23
                // Someone turns a light on or off now and then.
                val flick = if (seed == 7 || seed == 15) (sin(t * 4 + seed + c) > 0f) else true
                val isLit = flick && seed / 23f < lit * 0.72f
                val ww = step * (if (kind == 1) 0.66f else 0.46f)
                val hh = rowStep * (if (kind == 3) 0.62f else 0.50f)
                val at = Offset(left + step * c + (step - ww) / 2, y)
                drawRoundRect(if (isLit) on else off, at, Size(ww, hh), CornerRadius(if (kind == 3) ww / 2 else 1.5f * unit))
            }
            y += rowStep
            row++
        }
    }
}

/** The same colour, brighter: a brown category becomes terracotta rather than mud. */
private fun vivid(c: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(android.graphics.Color.rgb((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt()), hsv)
    // Greys have no hue to bring out.
    if (hsv[1] < 0.12f) return c
    return Color.hsv(hsv[0], hsv[1].coerceAtLeast(0.62f), hsv[2].coerceAtLeast(0.88f))
}
