package com.justtrack.app.ui.components

import android.graphics.Bitmap
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** One blob: where it is, how big, and its colour. */
internal class Blob(val at: Offset, val radius: Float, val color: Color)

private const val TURN = (2.0 * PI).toFloat()
private const val MOST = 12

/**
 * Your month as a lava lamp. Each big category is wax of its own colour, as much of it as you spent there. Blobs rise
 * and sink along the sides, melt into each other when they meet, and leave the middle to the chart. [phase] goes 0 to 1
 * and every blob moves a whole number of times in it, so it never jumps.
 */
internal fun lavaBlobs(size: Size, phase: Float, wax: List<Pair<Color, Float>>): List<Blob> {
    if (wax.isEmpty()) return emptyList()
    val w = size.width
    val h = size.height
    val t = phase * TURN
    val total = wax.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(0.0001f)
    val blobs = wax.take(6).mapIndexed { i, (color, amount) ->
        val r = w * (0.075f + 0.17f * sqrt(amount / total))
        val left = i % 2 == 0
        // Big ones move slowly, small ones twice as often.
        val pace = if (i < 2) 1 else 2
        val x = (if (left) 0.05f else 0.95f) + 0.07f * sin(t * pace + i * 1.9f)
        val y = 0.52f + 0.40f * sin(t * pace + i * 2.35f + 0.6f)
        Blob(Offset(w * x, h * y), r, vivid(color))
    }
    // Drops that break off the biggest ones and get swallowed again.
    val drops = blobs.take(4).mapIndexed { i, b ->
        val away = 1.15f + 0.55f * sin(t * 3 + i * 1.4f)
        Blob(Offset(b.at.x + b.radius * 0.35f * sin(t * 2 + i), b.at.y - b.radius * away), b.radius * 0.36f, b.color)
    }
    // What has settled at the bottom, and a little that has gathered at the top.
    val pools = listOf(
        Blob(Offset(w * (0.30f + 0.05f * sin(t)), h * 1.045f), w * 0.30f, vivid(wax[0].first)),
        Blob(Offset(w * (0.80f - 0.05f * sin(t)), h * 1.05f), w * 0.27f, vivid(wax.getOrElse(1) { wax[0] }.first)),
    )
    return (blobs + pools + drops).take(MOST)
}

/** The same colour, lit from inside: a brown category glows orange instead of looking like mud. */
private fun vivid(c: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    // Greys have no hue to bring out.
    if (hsv[1] < 0.12f) return c
    return Color.hsv(hsv[0], hsv[1].coerceAtLeast(0.72f), hsv[2].coerceAtLeast(0.95f))
}

@Composable
internal fun LavaLamp(phase: State<Float>, strength: Float, dark: Boolean, wax: List<Pair<Color, Float>>, modifier: Modifier) {
    val shader = remember { if (Build.VERSION.SDK_INT >= 33) runCatching { lavaShader() }.getOrNull() else null }
    Canvas(modifier) { drawLava(phase.value, strength, dark, wax, shader) }
}

/** [shader] is a RuntimeShader where the phone has them (Android 13 on). Without one, or on a canvas that can't use it, a small picture is worked out here and stretched. */
internal fun DrawScope.drawLava(phase: Float, strength: Float, dark: Boolean, wax: List<Pair<Color, Float>>, shader: Any?) {
    val blobs = lavaBlobs(size, phase, wax)
    if (blobs.isEmpty() || size.minDimension <= 0f) return
    val alpha = ((if (dark) 0.40f else 0.42f) * strength).coerceAtMost(0.62f)
    if (Build.VERSION.SDK_INT >= 33 && shader is RuntimeShader && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
        shader.pour(size, blobs, alpha)
        drawRect(ShaderBrush(shader))
        return
    }
    drawImage(melt(size, blobs, alpha).asImageBitmap(), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Medium)
}

/** The same sums as the shader, for each point of a picture 120 wide. */
private fun melt(size: Size, blobs: List<Blob>, alpha: Float): Bitmap {
    val wide = 120
    val tall = (wide * size.height / size.width).roundToInt().coerceIn(1, 320)
    val scale = size.width / wide
    val out = IntArray(wide * tall)
    for (y in 0 until tall) for (x in 0 until wide) {
        var pull = 0f; var r = 0f; var g = 0f; var b = 0f; var lean = 0f
        val px = (x + 0.5f) * scale
        val py = (y + 0.5f) * scale
        for (blob in blobs) {
            val dx = px - blob.at.x
            val dy = py - blob.at.y
            val near = blob.radius * blob.radius / (dx * dx + dy * dy).coerceAtLeast(1f)
            val w = near * near
            pull += w; r += blob.color.red * w; g += blob.color.green * w; b += blob.color.blue * w
            lean += (0.32f * dy + 0.18f * dx) / blob.radius * w
        }
        val share = pull.coerceAtLeast(0.00001f)
        val inside = step(0.88f, 1.12f, pull)
        val a = alpha * maxOf(step(0.10f, 1f, pull) * 0.22f, inside * 0.9f)
        val light = (0.5f - lean / share).coerceIn(0f, 1f)
        fun lit(c: Float) = (c / share).let { it * 0.86f * (1 - light) + (it + (1 - it) * 0.32f) * light }.coerceIn(0f, 1f)
        out[y * wide + x] = Color(lit(r), lit(g), lit(b), a).toArgb()
    }
    return Bitmap.createBitmap(out, wide, tall, Bitmap.Config.ARGB_8888)
}

private fun step(from: Float, to: Float, x: Float) = ((x - from) / (to - from)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

@RequiresApi(33)
internal fun lavaShader() = RuntimeShader(LAVA)

@RequiresApi(33)
private fun RuntimeShader.pour(size: Size, blobs: List<Blob>, alpha: Float) {
    val balls = FloatArray(MOST * 3)
    val tints = FloatArray(MOST * 3)
    blobs.forEachIndexed { i, b ->
        balls[i * 3] = b.at.x; balls[i * 3 + 1] = b.at.y; balls[i * 3 + 2] = b.radius
        tints[i * 3] = b.color.red; tints[i * 3 + 1] = b.color.green; tints[i * 3 + 2] = b.color.blue
    }
    setFloatUniform("balls", balls)
    setFloatUniform("tints", tints)
    setFloatUniform("alpha", alpha)
}

// Every blob pulls on every point near it. Where the pulls add up to 1 there's wax, so two that come close reach for each other first.
private const val LAVA = """
uniform float3 balls[12];
uniform float3 tints[12];
uniform float alpha;
half4 main(float2 p) {
    float pull = 0.0;
    float share = 0.0;
    float3 tint = float3(0.0);
    float2 lean = float2(0.0);
    for (int i = 0; i < 12; i++) {
        float r = balls[i].z;
        float2 to = p - balls[i].xy;
        float d2 = max(dot(to, to), 1.0);
        float near = r * r / d2;
        float w = near * near;
        pull += w;
        share += w;
        tint += tints[i] * w;
        lean += to / max(r, 1.0) * w;
    }
    tint /= max(share, 0.00001);
    float inside = smoothstep(0.94, 1.06, pull);
    float glow = smoothstep(0.10, 1.0, pull) * 0.22;
    float2 slope = lean / max(share, 0.00001);
    float light = clamp(0.5 - 0.32 * slope.y - 0.18 * slope.x, 0.0, 1.0);
    float rim = inside * (1.0 - smoothstep(1.0, 2.4, pull));
    float3 wax = mix(tint * 0.86, mix(tint, float3(1.0), 0.32), light);
    wax = mix(wax, mix(tint, float3(1.0), 0.45), rim * 0.45);
    float a = alpha * max(glow, inside * (0.86 + 0.14 * rim));
    return half4(half3(clamp(wax, 0.0, 1.0) * a), half(a));
}
"""
