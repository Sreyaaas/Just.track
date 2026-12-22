package com.justtrack.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.HomeBackdropStyle
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Decoration settings for the Home screen. Page-level effects (Aurora, Dot Grid, Funky) are drawn
 * by [HomeBackdrop]; chart-centred effects (Spend Glow, Orbit Rings) are drawn by the donut itself so
 * they line up exactly with the chart, read through [LocalHomeDecor].
 */
@Immutable
data class HomeDecor(
    val style: HomeBackdropStyle = HomeBackdropStyle.PLAIN,
    val intensity: Float = 1f,
    val motion: Boolean = false,
)

val LocalHomeDecor = staticCompositionLocalOf { HomeDecor() }

private const val TWO_PI = (2.0 * PI).toFloat()

@Immutable
private data class DecorPalette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val ink: Color,
    val isDark: Boolean,
)

@Composable
private fun rememberDecorPalette(): DecorPalette {
    val cs = MaterialTheme.colorScheme
    return remember(cs.primary, cs.secondary, cs.tertiary, cs.onSurface, cs.surface) {
        DecorPalette(
            primary = cs.primary,
            secondary = cs.secondary,
            tertiary = cs.tertiary,
            ink = cs.onSurface,
            isDark = cs.surface.luminance() < 0.5f,
        )
    }
}

/**
 * A slowly looping 0..1 phase. Read `.value` only inside draw lambdas so motion invalidates drawing,
 * never composition. Frozen at a pleasant still frame when motion is off.
 */
@Composable
private fun rememberDecorPhase(motion: Boolean, periodMillis: Int, label: String): State<Float> {
    return if (motion) {
        rememberInfiniteTransition(label = label).animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(periodMillis, easing = LinearEasing), RepeatMode.Restart),
            label = label,
        )
    } else {
        remember { mutableFloatStateOf(0.18f) }
    }
}

/** Full-page decorative layer that sits behind Home content. */
@Composable
fun HomeBackdrop(
    decor: HomeDecor,
    accents: List<Color>,
    modifier: Modifier = Modifier,
) {
    if (decor.style == HomeBackdropStyle.PLAIN) return
    val palette = rememberDecorPalette()
    val motion = decor.motion && LocalAnimationsEnabled.current
    val phase = rememberDecorPhase(motion, periodMillis = 22_000, label = "homeBackdrop")
    val k = decor.intensity
    Canvas(modifier = modifier) {
        drawPageBackdrop(decor.style, phase.value, k, palette, accents)
    }
}

/** Chart-centred halo / orbit layer, drawn behind the donut. */
@Composable
internal fun DonutDecorLayer(
    decor: HomeDecor,
    donutRadiusPx: Float,
    ringRadiusPx: Float,
    accents: List<Color>,
    modifier: Modifier = Modifier,
) {
    if (decor.style != HomeBackdropStyle.SPEND_GLOW && decor.style != HomeBackdropStyle.ORBIT_RINGS) return
    val palette = rememberDecorPalette()
    val motion = decor.motion && LocalAnimationsEnabled.current
    val phase = rememberDecorPhase(motion, periodMillis = 16_000, label = "donutDecor")
    Canvas(modifier = modifier) {
        drawDonutDecor(
            style = decor.style,
            center = Offset(size.width / 2f, size.height / 2f),
            donutRadius = donutRadiusPx,
            ringRadius = ringRadiusPx,
            phase = phase.value,
            k = decor.intensity,
            palette = palette,
            accents = accents,
        )
    }
}

private fun DrawScope.drawPageBackdrop(
    style: HomeBackdropStyle,
    phase: Float,
    k: Float,
    palette: DecorPalette,
    accents: List<Color>,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val boost = if (palette.isDark) 1.15f else 0.9f
    val t = phase * TWO_PI

    when (style) {
        HomeBackdropStyle.PLAIN -> Unit

        HomeBackdropStyle.AURORA -> {
            val blobs = listOf(
                Triple(palette.primary, Offset(w * (0.18f + 0.10f * sin(t)), h * (0.16f + 0.05f * cos(t))), w * 0.80f),
                Triple(palette.tertiary, Offset(w * (0.88f + 0.08f * cos(t + 1.3f)), h * (0.40f + 0.07f * sin(t + 2.1f))), w * 0.70f),
                Triple(palette.secondary, Offset(w * (0.38f + 0.14f * sin(t + 3.4f)), h * (0.86f + 0.04f * cos(t + 0.7f))), w * 0.85f),
            )
            blobs.forEach { (color, c, r) -> softBlob(color, c, r, (0.20f * k * boost).coerceAtMost(0.5f)) }
        }

        // A wash of your top categories' colours: one up top, one low down, so the chart sits in their light.
        HomeBackdropStyle.SPEND_GLOW -> {
            val c = accents.ifEmpty { listOf(palette.primary, palette.tertiary, palette.secondary) }
            val a = (0.16f * k * boost).coerceAtMost(0.42f)
            softBlob(c[0], Offset(w * (0.25f + 0.05f * sin(t)), h * 0.10f), w * 0.95f, a)
            softBlob(c.getOrElse(1) { c[0] }, Offset(w * (0.95f - 0.05f * cos(t)), h * 0.62f), w * 0.75f, a * 0.8f)
            softBlob(c.getOrElse(2) { c[0] }, Offset(w * 0.10f, h * (0.95f + 0.02f * sin(t))), w * 0.70f, a * 0.7f)
        }

        // Night sky: the page darkens towards the edges, with a faint light above where the rings turn.
        HomeBackdropStyle.ORBIT_RINGS -> {
            softBlob(palette.primary, Offset(w * 0.5f, h * 0.42f), w * 0.85f, (0.10f * k * boost).coerceAtMost(0.3f))
            val rng = java.util.Random(7)
            repeat(70) {
                val x = rng.nextFloat() * w
                val y = rng.nextFloat() * h
                val twinkle = 0.5f + 0.5f * sin(t * 3f + it * 1.7f)
                drawCircle(palette.ink.copy(alpha = ((0.05f + 0.16f * twinkle) * k).coerceAtMost(0.4f)), radius = (0.6f + rng.nextFloat() * 1.1f).dp.toPx(), center = Offset(x, y))
            }
        }

        // Dots that take your theme's colours from one side to the other, brighter near the chart.
        HomeBackdropStyle.DOT_GRID -> {
            softBlob(palette.primary, Offset(w * 0.5f, h * 0.38f), w * 0.9f, (0.08f * k * boost).coerceAtMost(0.25f))
            val spacing = 18.dp.toPx()
            val dotR = 1.1.dp.toPx()
            val center = Offset(w / 2f, h * 0.42f)
            val maxD = hypot(w, h) * 0.6f
            val rippleR = phase * maxD * 1.3f
            val rippleWidth = 60.dp.toPx()
            val baseAlpha = (0.42f * k * boost).coerceAtMost(0.7f)
            var y = spacing / 2f
            var row = 0
            while (y < h) {
                var x = spacing / 2f + if (row % 2 == 1) spacing / 2f else 0f
                while (x < w) {
                    val d = hypot(x - center.x, y - center.y)
                    val fade = (1f - d / maxD).coerceIn(0f, 1f).pow(1.6f)
                    if (fade > 0.01f) {
                        val ripple = exp(-((d - rippleR) / rippleWidth).pow(2))
                        val tint = lerpColor(palette.primary, palette.tertiary, x / w)
                        val a = baseAlpha * fade * (0.55f + 0.45f * ripple)
                        drawCircle(tint.copy(alpha = a.coerceIn(0f, 0.8f)), radius = dotR * (0.8f + 0.7f * fade + ripple * 0.5f), center = Offset(x, y))
                    }
                    x += spacing
                }
                y += spacing
                row++
            }
        }

        // Seventies stripes: a sunburst of bands round the top corner, a groovy wave along the bottom, daisies turning slowly.
        // Its own colours whatever the theme, kept to the edges so the chart and the numbers stay clear.
        HomeBackdropStyle.FUNKY -> {
            val a = ((if (palette.isDark) 0.34f else 0.42f) * k).coerceAtMost(0.8f)
            val band = w * 0.062f
            val corner = Offset(w * 1.04f, -h * 0.01f)
            funky.forEachIndexed { i, color ->
                val bob = 1f + 0.03f * sin(t + i * 0.7f)
                drawCircle(color.copy(alpha = a), radius = (w * 0.16f + band * i) * bob, center = corner, style = Stroke(width = band))
            }
            val step = max(4f, w / 90f)
            val xs = generateSequence(-step) { it + step }.takeWhile { it <= w + step * 2 }.toList()
            val stripe = h * 0.021f
            fun edge(n: Int, x: Float) = h * 0.875f + n * stripe + h * 0.028f * sin(TWO_PI * x / (w * 0.95f) + t) + h * 0.008f * sin(TWO_PI * x / (w * 0.5f) - t * 2f)
            funky.forEachIndexed { i, color ->
                val path = Path()
                xs.forEachIndexed { n, x -> if (n == 0) path.moveTo(x, edge(i, x)) else path.lineTo(x, edge(i, x)) }
                xs.asReversed().forEach { x -> path.lineTo(x, edge(i + 1, x)) }
                path.close()
                drawPath(path, color.copy(alpha = a))
            }
            daisy(Offset(w * 0.09f, h * 0.20f), w * 0.105f, t, funky[3], funky[0], a)
            daisy(Offset(w * 0.95f, h * 0.785f), w * 0.075f, -t, funky[1], funky[4], a)
            daisy(Offset(w * 0.06f, h * 0.77f), w * 0.060f, t, funky[2], funky[0], a)
        }
    }
}

private val funky = listOf(Color(0xFFFFC233), Color(0xFFFF8A3D), Color(0xFFEF4E7B), Color(0xFF8B5CF6), Color(0xFF1FB6A6))

/** Eight round petals and a middle, turned by [turn]. One shape, so see-through petals don't show where they meet. */
private fun DrawScope.daisy(at: Offset, r: Float, turn: Float, petal: Color, middle: Color, alpha: Float) {
    var shape = Path()
    repeat(8) { n ->
        val angle = turn + n * TWO_PI / 8f
        val c = Offset(at.x + cos(angle) * r * 0.62f, at.y + sin(angle) * r * 0.62f)
        val one = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r * 0.36f)) }
        shape = Path.combine(androidx.compose.ui.graphics.PathOperation.Union, shape, one)
    }
    val core = Path().apply { addOval(androidx.compose.ui.geometry.Rect(at, r * 0.34f)) }
    drawPath(Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, shape, core), petal.copy(alpha = alpha))
    drawPath(core, middle.copy(alpha = (alpha * 1.4f).coerceAtMost(0.95f)))
}

private fun lerpColor(a: Color, b: Color, f: Float): Color {
    val t = f.coerceIn(0f, 1f)
    return Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, a.alpha + (b.alpha - a.alpha) * t)
}

private fun DrawScope.drawDonutDecor(
    style: HomeBackdropStyle,
    center: Offset,
    donutRadius: Float,
    ringRadius: Float,
    phase: Float,
    k: Float,
    palette: DecorPalette,
    accents: List<Color>,
) {
    val boost = if (palette.isDark) 1.2f else 0.95f
    val t = phase * TWO_PI
    when (style) {
        // A halo in your top categories' colours, brightest right behind the donut and fading out.
        HomeBackdropStyle.SPEND_GLOW -> {
            val colors = accents.take(3).ifEmpty { listOf(palette.primary, palette.tertiary) }
            val sweep = (colors + colors.first())
            val breathe = 1f + 0.04f * sin(t * 2f)
            val outer = donutRadius * 1.75f * breathe
            val a = (0.55f * k * boost).coerceAtMost(0.85f)
            // One smooth halo: the colours sweep round it, and a soft radial fade (applied as a mask) makes it
            // brightest right at the donut's edge and gone well before the category circles.
            drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(center, outer), androidx.compose.ui.graphics.Paint())
            rotate(degrees = Math.toDegrees(t.toDouble()).toFloat() * 0.25f, pivot = center) {
                drawCircle(brush = Brush.sweepGradient(sweep, center = center), radius = outer * 0.9f, center = center)
            }
            val edge = donutRadius / outer
            drawCircle(
                brush = Brush.radialGradient(
                    0f to Color.Transparent,
                    (edge * 0.75f) to Color.Transparent,
                    edge to Color.Black.copy(alpha = a),
                    (edge + (1f - edge) * 0.45f) to Color.Black.copy(alpha = a * 0.3f),
                    0.88f to Color.Transparent,
                    1f to Color.Transparent,
                    center = center,
                    radius = outer,
                ),
                radius = outer,
                center = center,
                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
            )
            drawContext.canvas.restore()
        }

        // Light arcs that fade round each ring, with a soft glowing body travelling on two of them.
        HomeBackdropStyle.ORBIT_RINGS -> {
            val lineAlpha = (0.30f * k * boost).coerceAtMost(0.6f)
            val rings = listOf((donutRadius + ringRadius) / 2f, ringRadius * 1.16f)
            rings.forEachIndexed { i, r ->
                val turn = t * (if (i == 0) 1f else -0.6f) + i * 2.4f
                // The arc brightens towards its head and the light rides on that head.
                rotate(degrees = Math.toDegrees(turn.toDouble()).toFloat(), pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            0f to Color.Transparent,
                            0.75f to palette.ink.copy(alpha = lineAlpha * (1f - i * 0.3f)),
                            0.751f to Color.Transparent,
                            1f to Color.Transparent,
                            center = center,
                        ),
                        radius = r,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                }
                val color = accents.getOrNull(i) ?: if (i == 0) palette.primary else palette.tertiary
                val head = turn + TWO_PI * 0.75f
                val p = Offset(center.x + r * cos(head), center.y + r * sin(head))
                softBlob(color, p, 14.dp.toPx(), (0.5f * k).coerceAtMost(0.8f))
                drawCircle(color.copy(alpha = 0.95f), radius = 3.dp.toPx(), center = p)
            }
        }

        else -> Unit
    }
}

private fun DrawScope.softBlob(color: Color, center: Offset, radius: Float, alpha: Float) {
    if (radius <= 0f) return
    drawCircle(
        brush = Brush.radialGradient(
            0f to color.copy(alpha = alpha),
            0.55f to color.copy(alpha = alpha * 0.35f),
            1f to Color.Transparent,
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

/** Small live preview tile used in Settings to pick a backdrop. */
@Composable
fun HomeBackdropPreviewTile(
    style: HomeBackdropStyle,
    intensity: Float,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberDecorPalette()
    val shape = RoundedCornerShape(14.dp)
    val surface = MaterialTheme.colorScheme.surface
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.width(84.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 84.dp, height = 96.dp)
                .clip(shape)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = shape,
                )
                .clickable(onClick = onClick),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(surface)
                val accents = listOf(palette.primary, palette.tertiary, palette.secondary)
                drawPageBackdrop(style, 0.18f, intensity, palette, accents)
                val c = Offset(size.width / 2f, size.height * 0.45f)
                val donutR = size.minDimension * 0.22f
                val ringR = size.minDimension * 0.36f
                drawDonutDecor(style, c, donutR, ringR, 0.18f, intensity, palette, accents)
                // Mini donut so the preview reads as the Home screen.
                drawCircle(
                    color = palette.primary.copy(alpha = 0.85f),
                    radius = donutR,
                    center = c,
                    style = Stroke(width = donutR * 0.42f),
                )
                drawCircle(color = surface, radius = donutR * 0.62f, center = c)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = style.displayName,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            ),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
