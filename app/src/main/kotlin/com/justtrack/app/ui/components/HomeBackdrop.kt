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
 * Decoration settings for the Home screen. Page-level effects (Aurora, Dot Grid, Soft Waves) are drawn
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

        // Chart-centred styles get a gentle wash here so the rest of the page isn't flat.
        HomeBackdropStyle.SPEND_GLOW, HomeBackdropStyle.ORBIT_RINGS -> {
            val wash = accents.firstOrNull() ?: palette.primary
            drawRect(
                brush = Brush.verticalGradient(
                    0f to wash.copy(alpha = (0.10f * k * boost).coerceAtMost(0.3f)),
                    0.55f to Color.Transparent,
                    1f to palette.tertiary.copy(alpha = (0.06f * k * boost).coerceAtMost(0.2f)),
                ),
            )
        }

        HomeBackdropStyle.DOT_GRID -> {
            val spacing = 20.dp.toPx()
            val dotR = 1.25.dp.toPx()
            val center = Offset(w / 2f, h * 0.42f)
            val maxD = hypot(w, h) * 0.62f
            val rippleR = phase * maxD * 1.3f
            val rippleWidth = 46.dp.toPx()
            val baseAlpha = (0.22f * k * boost).coerceAtMost(0.55f)
            var y = spacing / 2f
            while (y < h) {
                var x = spacing / 2f
                while (x < w) {
                    val d = hypot(x - center.x, y - center.y)
                    val fade = (1f - d / maxD).coerceIn(0f, 1f).pow(1.3f)
                    if (fade > 0.01f) {
                        val ripple = exp(-((d - rippleR) / rippleWidth).pow(2))
                        val a = baseAlpha * fade + ripple * 0.30f * k * fade
                        val color = if (ripple > 0.25f) palette.primary else palette.ink
                        drawCircle(color.copy(alpha = a.coerceIn(0f, 0.8f)), radius = dotR * (1f + ripple * 0.6f), center = Offset(x, y))
                    }
                    x += spacing
                }
                y += spacing
            }
        }

        HomeBackdropStyle.SOFT_WAVES -> {
            softBlob(palette.primary, Offset(w * 0.5f, 0f), w * 0.9f, (0.10f * k * boost).coerceAtMost(0.3f))
            val colors = listOf(palette.tertiary, palette.secondary, palette.primary)
            colors.forEachIndexed { i, color ->
                val amp = h * 0.022f * (1f + i * 0.45f)
                val wavelength = w * (1.25f - i * 0.22f)
                val baseY = h * (0.76f + i * 0.065f)
                val shift = t * (1f + i * 0.5f) * (if (i % 2 == 0) 1f else -1f)
                val path = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, baseY + amp * sin(shift))
                    var x = 0f
                    val step = max(6f, w / 90f)
                    while (x <= w) {
                        lineTo(x, baseY + amp * sin(TWO_PI * x / wavelength + shift))
                        x += step
                    }
                    lineTo(w, baseY + amp * sin(TWO_PI * w / wavelength + shift))
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            color.copy(alpha = ((0.12f + i * 0.03f) * k * boost).coerceAtMost(0.45f)),
                            color.copy(alpha = 0.02f),
                        ),
                        startY = baseY - amp,
                        endY = h,
                    ),
                )
            }
        }
    }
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
        HomeBackdropStyle.SPEND_GLOW -> {
            val colors = accents.take(3).ifEmpty { listOf(palette.primary, palette.tertiary) }
            val breathe = 1f + 0.05f * sin(t * 2f)
            val haloR = ringRadius * 1.15f * breathe
            colors.forEachIndexed { i, color ->
                val angle = t + i * (TWO_PI / colors.size)
                val drift = donutRadius * 0.22f
                val c = Offset(center.x + drift * cos(angle), center.y + drift * sin(angle))
                softBlob(color, c, haloR, (0.30f * k * boost / colors.size.coerceAtLeast(1) * 1.6f).coerceAtMost(0.55f))
            }
            // Thin luminous rim just outside the donut.
            drawCircle(
                color = (colors.firstOrNull() ?: palette.primary).copy(alpha = (0.22f * k).coerceAtMost(0.5f)),
                radius = donutRadius * 1.04f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        HomeBackdropStyle.ORBIT_RINGS -> {
            val lineAlpha = (0.13f * k * boost).coerceAtMost(0.4f)
            val rings = listOf(
                (donutRadius + ringRadius) / 2f * 0.98f,
                ringRadius,
                ringRadius * 1.20f,
            )
            rings.forEachIndexed { i, r ->
                drawCircle(
                    color = palette.ink.copy(alpha = lineAlpha * (1f - i * 0.2f)),
                    radius = r,
                    center = center,
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = if (i == 1) PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 6.dp.toPx())) else null,
                    ),
                )
            }
            val satellites = listOf(
                Triple(rings[0], 1f, accents.getOrNull(0) ?: palette.primary),
                Triple(rings[2], -0.65f, accents.getOrNull(1) ?: palette.tertiary),
                Triple(rings[2], 0.4f, accents.getOrNull(2) ?: palette.secondary),
            )
            val dotR = 3.5.dp.toPx()
            satellites.forEachIndexed { i, (r, speed, color) ->
                val base = t * speed + i * 2.1f
                // Fading comet trail behind each satellite.
                for (trail in 7 downTo 0) {
                    val a = base - trail * 0.07f * (if (speed > 0) 1f else -1f)
                    val p = Offset(center.x + r * cos(a), center.y + r * sin(a))
                    val fade = 1f - trail / 8f
                    drawCircle(
                        color = color.copy(alpha = (0.75f * k * fade * fade).coerceAtMost(0.95f)),
                        radius = dotR * (0.45f + 0.55f * fade),
                        center = p,
                    )
                }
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
