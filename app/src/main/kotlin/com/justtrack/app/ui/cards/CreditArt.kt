package com.justtrack.app.ui.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.R
import com.justtrack.app.domain.CreditDesign
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Credit cards are drawn like the metro cards: each bank's colours and an idea of what the card is for, no logos.

private enum class Motif { MEAL, COINS, SWIGGY, SUPER_AXIS, SUPER_UTKARSH, PIXELS, RIBBONS, FACETS, MANDALA, PARCELS, ROAD, CORAL, PEAKS, ARCS, SPADE, SLICE, LEAVES }

/** The name and amount sit on the left, where it's [from], so [ink] has to be easy to read on it. [marks] colour the picture. */
internal class CreditLook(val from: Color, val to: Color, val ink: Color, private val marks: List<Color>, motif: String) {
    private val motif = Motif.valueOf(motif)

    /** Every colour in the picture. */
    val shades: List<Color> get() = listOf(from, to) + marks

    private fun mark(i: Int) = marks[i % marks.size]

    /** [sheen] goes from 0 to 1 as light passes over the card. */
    fun DrawScope.paint(sheen: Float) {
        val w = size.width
        val h = size.height
        drawRect(Brush.linearGradient(listOf(from, from, to), Offset.Zero, Offset(w, h)))
        when (motif) {
            Motif.MEAL -> meal()
            Motif.COINS -> coins()
            Motif.SWIGGY -> swiggyCard()
            Motif.SUPER_AXIS -> superAxisCard()
            Motif.SUPER_UTKARSH -> superUtkarshCard()
            Motif.PIXELS -> pixels()
            Motif.RIBBONS -> ribbons()
            Motif.FACETS -> facets()
            Motif.MANDALA -> mandala()
            Motif.PARCELS -> parcels()
            Motif.ROAD -> road()
            Motif.CORAL -> coral(Offset(w * 0.86f, h * 1.02f), -90f, h * 0.30f, h * 0.055f, 5, 0)
            Motif.PEAKS -> peaks()
            Motif.ARCS -> for (i in 5 downTo 1) drawCircle(mark(i), h * 0.14f * i, Offset(w * 0.94f, h * 0.88f))
            Motif.SPADE -> spade()
            Motif.SLICE -> slice()
            Motif.LEAVES -> leaves()
        }
        chip()
        if (sheen > 0f && sheen < 1f) {
            val x = w * (-0.4f + 1.8f * sheen)
            drawPath(
                Path().apply { moveTo(x, 0f); lineTo(x + w * 0.16f, 0f); lineTo(x - w * 0.06f, h); lineTo(x - w * 0.22f, h); close() },
                Color.White.copy(alpha = 0.22f),
            )
        }
    }

    private fun DrawScope.chip() {
        val h = size.height
        val s = Size(h * 0.17f, h * 0.13f)
        val at = Offset(h * 0.075f, h * 0.40f)
        drawRoundRect(Color(0xFFE9C46A), at, s, CornerRadius(h * 0.022f))
        val line = Color(0xFF8A6A1F)
        val thin = h * 0.006f
        listOf(0.33f, 0.67f).forEach { y ->
            drawLine(line, at + Offset(0f, s.height * y), at + Offset(s.width * 0.34f, s.height * y), thin)
            drawLine(line, at + Offset(s.width * 0.66f, s.height * y), at + Offset(s.width, s.height * y), thin)
        }
        drawRoundRect(line, at + Offset(s.width * 0.34f, s.height * 0.18f), Size(s.width * 0.32f, s.height * 0.64f), CornerRadius(h * 0.012f), Stroke(thin))
        for (i in 1..3) {
            val r = h * 0.022f * i
            drawArc(ink.copy(alpha = 0.75f), -42f, 84f, false, Offset(at.x + s.width + h * 0.02f - r, at.y + s.height / 2 - r), Size(r * 2, r * 2), style = Stroke(h * 0.009f, cap = StrokeCap.Round))
        }
    }

    private fun DrawScope.meal() {
        val h = size.height
        val c = Offset(size.width * 0.83f, h * 0.62f)
        drawCircle(mark(1).copy(alpha = 0.35f), h * 0.46f, c + Offset(h * 0.02f, h * 0.03f))
        drawCircle(mark(0), h * 0.43f, c)
        drawCircle(mark(1), h * 0.43f, c, style = Stroke(h * 0.012f))
        drawCircle(mark(1).copy(alpha = 0.5f), h * 0.35f, c, style = Stroke(h * 0.006f))
        // A heap of rice, two bowls, a wedge of lime and some coriander.
        drawOval(mark(2), c + Offset(-h * 0.25f, -h * 0.02f), Size(h * 0.36f, h * 0.24f))
        for (i in 0 until 9) drawCircle(mark(3), h * 0.011f, c + Offset(h * (-0.19f + 0.032f * i), h * (0.07f + 0.045f * sin(i * 2.1f))))
        listOf(Offset(h * 0.14f, -h * 0.17f) to mark(3), Offset(-h * 0.10f, -h * 0.21f) to mark(4)).forEach { (at, fill) ->
            drawCircle(mark(1), h * 0.115f, c + at)
            drawCircle(fill, h * 0.092f, c + at)
            drawCircle(Color.White.copy(alpha = 0.35f), h * 0.025f, c + at + Offset(-h * 0.03f, -h * 0.03f))
        }
        drawArc(mark(5), 20f, 180f, true, c + Offset(h * 0.14f, h * 0.06f), Size(h * 0.17f, h * 0.17f))
        for (i in 0 until 3) drawOval(mark(5), c + Offset(h * (-0.02f + i * 0.045f), h * (0.24f - (i % 2) * 0.03f)), Size(h * 0.07f, h * 0.035f))
        for (i in 0 until 3) {
            val x = c.x - h * 0.20f + i * h * 0.16f
            val top = h * 0.05f
            drawPath(
                Path().apply { moveTo(x, top + h * 0.12f); cubicTo(x - h * 0.05f, top + h * 0.08f, x + h * 0.05f, top + h * 0.04f, x, top) },
                mark(0).copy(alpha = 0.55f), style = Stroke(h * 0.013f, cap = StrokeCap.Round),
            )
        }
    }

    private fun DrawScope.coins() {
        val w = size.width
        val h = size.height
        // Stacks that grow to the right, with an arrow over them.
        listOf(2, 4, 6).forEachIndexed { stack, tall ->
            val x = w * (0.60f + stack * 0.14f)
            for (i in 0 until tall) {
                val y = h * 0.93f - i * h * 0.082f
                val wide = w * 0.125f
                drawRoundRect(mark(i + stack), Offset(x, y - h * 0.072f), Size(wide, h * 0.074f), CornerRadius(h * 0.037f))
                for (t in 1..4) drawLine(from.copy(alpha = 0.35f), Offset(x + wide * t / 5, y - h * 0.055f), Offset(x + wide * t / 5, y - h * 0.02f), h * 0.006f)
            }
        }
        val line = Path().apply { moveTo(w * 0.58f, h * 0.66f); lineTo(w * 0.70f, h * 0.50f); lineTo(w * 0.78f, h * 0.55f); lineTo(w * 0.93f, h * 0.20f) }
        drawPath(line, mark(3), style = Stroke(h * 0.035f, cap = StrokeCap.Round))
        drawPath(Path().apply { moveTo(w * 0.965f, h * 0.10f); lineTo(w * 0.965f, h * 0.29f); lineTo(w * 0.865f, h * 0.20f); close() }, mark(3))
    }

    /** Real Swiggy ornge HDFC look: orange → magenta → HDFC blue gradient, subtle wavy contours, Mastercard circles. */
    private fun DrawScope.swiggyCard() {
        val w = size.width
        val h = size.height
        // Full-bleed horizontal orange -> coral/magenta -> deep HDFC blue gradient.
        drawRect(
            Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFF5500),
                    0.42f to Color(0xFFFF5D08),
                    0.66f to Color(0xFFDF3B55),
                    0.82f to Color(0xFF6B3F9E),
                    1.00f to Color(0xFF104698),
                ),
                start = Offset(0f, h * 0.65f),
                end = Offset(w, h * 0.25f),
            ),
        )
        // Subtle wavy horizontal contour lines across the whole card.
        val waveCount = 26
        val lineStroke = Stroke(h * 0.0055f)
        val waveColor = Color.White.copy(alpha = 0.095f)
        for (i in 0 until waveCount) {
            val baseY = (i + 0.5f) * (h / waveCount)
            val path = Path().apply {
                val steps = 36
                for (s in 0..steps) {
                    val x = w * s / steps
                    val t = s.toFloat() / steps
                    val y = baseY + sin(t * 2f * PI.toFloat() * 1.45f + i * 0.14f) * (h * 0.022f) +
                        cos(t * PI.toFloat() * 2.2f - i * 0.08f) * (h * 0.012f)
                    if (s == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            drawPath(path, waveColor, style = lineStroke)
        }
        // Subtle Mastercard overlapping circles at bottom-right.
        val mr = h * 0.082f
        val my = h * 0.82f
        drawCircle(Color(0xFFEB001B).copy(alpha = 0.95f), mr, Offset(w * 0.845f, my))
        drawCircle(Color(0xFFF79E1B).copy(alpha = 0.92f), mr, Offset(w * 0.902f, my))
    }

    /** Real Axis super.money look: pitch black with a glowing magenta → violet → blue horizontal aurora band. */
    private fun DrawScope.superAxisCard() {
        val w = size.width
        val h = size.height
        drawRect(Color(0xFF040406))
        // Wide soft outer glow across the middle.
        val centerBand = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFFF1A9B),
                0.38f to Color(0xFFE118B8),
                0.62f to Color(0xFF7B2CFF),
                0.85f to Color(0xFF223EFF),
                1.00f to Color(0xFF070C28),
            ),
            start = Offset(0f, h * 0.50f),
            end = Offset(w, h * 0.50f),
        )
        drawRect(centerBand, alpha = 0.92f)
        // Brighter hot horizontal streak through the center.
        drawRect(
            Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFF5EC4),
                    0.35f to Color(0xFFFF2EA6),
                    0.65f to Color(0xFF8C45FF),
                    1.00f to Color(0xFF2655FF),
                ),
                start = Offset(0f, h * 0.48f),
                end = Offset(w, h * 0.48f),
            ),
            topLeft = Offset(0f, h * 0.36f),
            size = Size(w, h * 0.24f),
            alpha = 0.65f,
        )
        // Feather cleanly back to pitch black at top and bottom.
        drawRect(
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF040406),
                    0.22f to Color(0xFF040406),
                    0.46f to Color.Transparent,
                    0.56f to Color.Transparent,
                    0.82f to Color(0xFF040406),
                    1.00f to Color(0xFF040406),
                ),
                startY = 0f,
                endY = h,
            ),
        )
        // Soft subtle speed streaks like the real card.
        drawLine(
            Color(0xFFFFB8E6).copy(alpha = 0.35f),
            Offset(0f, h * 0.47f),
            Offset(w * 0.62f, h * 0.47f),
            strokeWidth = h * 0.018f,
        )
        drawLine(
            Color(0xFF9FB8FF).copy(alpha = 0.28f),
            Offset(w * 0.28f, h * 0.56f),
            Offset(w, h * 0.56f),
            strokeWidth = h * 0.015f,
        )
    }

    /** Real Utkarsh super.money look: vivid electric indigo-blue with giant subtle vertical "SUPER" watermark. */
    private fun DrawScope.superUtkarshCard() {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.linearGradient(
                listOf(Color(0xFF4F4FFF), Color(0xFF4545F5), Color(0xFF3E3EE8)),
                start = Offset.Zero,
                end = Offset(w, h),
            ),
        )
        // Giant embossed vertical "SUPER" lettering along the right edge.
        drawIntoCanvas { canvas ->
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.White.copy(alpha = 0.14f).toArgb()
                textSize = h * 0.30f
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                letterSpacing = 0.06f
                textAlign = android.graphics.Paint.Align.CENTER
            }
            val native = canvas.nativeCanvas
            native.save()
            native.translate(w * 0.87f, h * 0.50f)
            native.rotate(-90f)
            val baseline = -(paint.descent() + paint.ascent()) / 2f
            native.drawText("SUPER", 0f, baseline, paint)
            native.restore()
        }
    }

    private fun DrawScope.pixels() {
        val h = size.height
        val step = h * 0.125f
        for (row in 0 until 8) for (col in 0 until 8) {
            val x = size.width - step * (col + 1)
            // Thins out to the left, so it stays clear of the name.
            val seed = (row * 7 + col * 13 + row * col * 3) % 10
            if (seed < col * 1.5f) continue
            drawRoundRect(mark(seed).copy(alpha = 1f - col * 0.09f), Offset(x + step * 0.07f, row * step + step * 0.07f), Size(step * 0.86f, step * 0.86f), CornerRadius(step * if (seed % 3 == 0) 0.5f else 0.2f))
        }
    }

    private fun DrawScope.ribbons() {
        val w = size.width
        val h = size.height
        for (i in 0 until 6) {
            val d = i * 0.075f
            val band = Path().apply {
                moveTo(w * (0.52f + d), h * 1.02f)
                cubicTo(w * (0.78f + d * 0.4f), h * 0.80f, w * (0.60f + d), h * 0.42f, w * 1.02f, h * (-0.06f + d * 1.5f))
                lineTo(w * 1.02f, h * (0.06f + d * 1.5f))
                cubicTo(w * (0.66f + d), h * 0.48f, w * (0.86f + d * 0.4f), h * 0.84f, w * (0.60f + d), h * 1.02f)
                close()
            }
            drawPath(band, mark(i))
        }
    }

    private fun DrawScope.facets() {
        val w = size.width
        val h = size.height
        val xs = listOf(0.54f, 0.68f, 0.84f, 1.02f)
        val ys = listOf(-0.02f, 0.30f, 0.66f, 1.02f)
        fun point(c: Int, r: Int): Offset {
            val inside = c in 1..2 && r in 1..2
            return Offset(w * (xs[c] + (if (r % 2 == 0) 0.05f else -0.02f) * (if (c == 3) 0 else 1)), h * (ys[r] + if (inside) 0.07f * (if (c == 1) 1 else -1) else 0f))
        }
        for (r in 0 until 3) for (c in 0 until 3) {
            val (a, b, d, e) = listOf(point(c, r), point(c + 1, r), point(c, r + 1), point(c + 1, r + 1))
            listOf(Triple(a, b, d), Triple(b, e, d)).forEachIndexed { k, (p, q, s) ->
                if (c == 0 && k == 0) return@forEachIndexed
                drawPath(Path().apply { moveTo(p.x, p.y); lineTo(q.x, q.y); lineTo(s.x, s.y); close() }, mark(r * 5 + c * 3 + k))
            }
        }
    }

    private fun DrawScope.mandala() {
        val h = size.height
        val c = Offset(size.width * 0.90f, h * 0.50f)
        fun petals(count: Int, inner: Float, outer: Float, wide: Float, fill: Color, turn: Float) {
            for (i in 0 until count) rotate(i * 360f / count + turn, c) {
                drawPath(
                    Path().apply {
                        moveTo(c.x, c.y - h * inner)
                        quadraticTo(c.x + h * wide, c.y - h * (inner + outer) / 2, c.x, c.y - h * outer)
                        quadraticTo(c.x - h * wide, c.y - h * (inner + outer) / 2, c.x, c.y - h * inner)
                    },
                    fill,
                )
            }
        }
        petals(16, 0.30f, 0.60f, 0.10f, mark(0), 0f)
        petals(16, 0.26f, 0.48f, 0.075f, mark(1), 11.25f)
        drawCircle(mark(2), h * 0.29f, c)
        petals(12, 0.10f, 0.27f, 0.07f, mark(0), 0f)
        petals(12, 0.08f, 0.20f, 0.045f, mark(3), 15f)
        drawCircle(mark(2), h * 0.075f, c)
        for (i in 0 until 24) {
            val a = (i * PI / 12).toFloat()
            drawCircle(mark(3), h * 0.011f, c + Offset(cos(a), sin(a)) * (h * 0.635f))
        }
    }

    private fun DrawScope.parcels() {
        val w = size.width
        val h = size.height
        fun box(x: Float, y: Float, wide: Float, tall: Float, i: Int) {
            drawRect(mark(i), Offset(w * x, h * y), Size(w * wide, h * tall))
            drawRect(Color.Black.copy(alpha = 0.10f), Offset(w * x, h * y), Size(w * wide, h * tall * 0.18f))
            drawRect(mark(i + 1), Offset(w * (x + wide * 0.42f), h * y), Size(w * wide * 0.16f, h * tall))
            drawRoundRect(Color.White.copy(alpha = 0.75f), Offset(w * (x + wide * 0.66f), h * (y + tall * 0.62f)), Size(w * wide * 0.25f, h * tall * 0.2f), CornerRadius(h * 0.008f))
        }
        box(0.58f, 0.64f, 0.22f, 0.40f, 0)
        box(0.81f, 0.52f, 0.24f, 0.52f, 2)
        box(0.64f, 0.38f, 0.14f, 0.26f, 1)
        // A carrier bag on top.
        val left = w * 0.83f
        val top = h * 0.24f
        drawArc(mark(3), 180f, 180f, false, Offset(left + w * 0.035f, top - h * 0.09f), Size(w * 0.06f, h * 0.18f), style = Stroke(h * 0.018f))
        drawPath(Path().apply { moveTo(left, top); lineTo(left + w * 0.13f, top); lineTo(left + w * 0.145f, h * 0.52f); lineTo(left - w * 0.015f, h * 0.52f); close() }, mark(3))
        drawArc(mark(0), 20f, 140f, false, Offset(left + w * 0.035f, top + h * 0.06f), Size(w * 0.06f, h * 0.10f), style = Stroke(h * 0.014f, cap = StrokeCap.Round))
    }

    private fun DrawScope.road() {
        val w = size.width
        val h = size.height
        drawCircle(mark(0), h * 0.17f, Offset(w * 0.80f, h * 0.30f))
        drawPath(Path().apply { moveTo(w * 0.48f, h * 1.01f); quadraticTo(w * 0.68f, h * 0.46f, w * 0.84f, h * 0.52f); quadraticTo(w * 0.95f, h * 0.44f, w * 1.01f, h * 0.48f); lineTo(w * 1.01f, h * 1.01f); close() }, mark(1))
        drawPath(Path().apply { moveTo(w * 0.60f, h * 1.01f); cubicTo(w * 1.02f, h * 0.84f, w * 0.70f, h * 0.70f, w * 0.865f, h * 0.50f); lineTo(w * 0.885f, h * 0.50f); cubicTo(w * 0.80f, h * 0.70f, w * 1.20f, h * 0.80f, w * 0.92f, h * 1.01f); close() }, mark(2))
        drawPath(Path().apply { moveTo(w * 0.76f, h * 1.0f); cubicTo(w * 1.08f, h * 0.83f, w * 0.76f, h * 0.70f, w * 0.875f, h * 0.51f) }, mark(3), style = Stroke(h * 0.012f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(h * 0.05f, h * 0.04f))))
        val d = Offset(w * 0.635f, h * 0.40f)
        drawPath(Path().apply { moveTo(d.x, d.y - h * 0.15f); cubicTo(d.x + h * 0.14f, d.y + h * 0.02f, d.x + h * 0.08f, d.y + h * 0.12f, d.x, d.y + h * 0.12f); cubicTo(d.x - h * 0.08f, d.y + h * 0.12f, d.x - h * 0.14f, d.y + h * 0.02f, d.x, d.y - h * 0.15f) }, mark(3))
    }

    private fun DrawScope.coral(at: Offset, angle: Float, long: Float, thick: Float, left: Int, i: Int) {
        val a = angle * PI.toFloat() / 180f
        val end = at + Offset(cos(a), sin(a)) * long
        if (left > 1) listOf(-34f, 6f, 38f).forEachIndexed { k, turn ->
            if (k == 1 && left % 2 == 0) return@forEachIndexed
            coral(end, angle + turn, long * 0.70f, thick * 0.74f, left - 1, i + k + 1)
        } else drawCircle(mark(i + 1), thick * 1.15f, end)
        drawLine(mark(i), at, end, thick, StrokeCap.Round)
    }

    private fun DrawScope.peaks() {
        val w = size.width
        val h = size.height
        drawCircle(mark(3), h * 0.12f, Offset(w * 0.88f, h * 0.22f))
        fun range(i: Int, vararg p: Float) = drawPath(Path().apply { moveTo(w * p[0], h * p[1]); for (k in 2 until p.size step 2) lineTo(w * p[k], h * p[k + 1]); close() }, mark(i))
        range(0, 0.50f, 1.01f, 0.72f, 0.42f, 0.80f, 0.56f, 0.93f, 0.34f, 1.01f, 0.48f, 1.01f, 1.01f)
        range(4, 0.72f, 0.42f, 0.683f, 0.53f, 0.71f, 0.51f, 0.725f, 0.56f, 0.75f, 0.50f, 0.766f, 0.50f)
        range(4, 0.93f, 0.34f, 0.89f, 0.41f, 0.915f, 0.42f, 0.935f, 0.46f, 0.955f, 0.41f, 0.975f, 0.42f)
        range(1, 0.44f, 1.01f, 0.64f, 0.70f, 0.73f, 0.80f, 0.86f, 0.62f, 1.01f, 0.80f, 1.01f, 1.01f)
        range(2, 0.50f, 1.01f, 0.76f, 0.86f, 0.90f, 0.91f, 1.01f, 0.84f, 1.01f, 1.01f)
        // A plane and the line it leaves.
        drawPath(Path().apply { moveTo(w * 0.50f, h * 0.44f); quadraticTo(w * 0.60f, h * 0.36f, w * 0.68f, h * 0.19f) }, mark(4).copy(alpha = 0.7f), style = Stroke(h * 0.009f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(h * 0.03f, h * 0.025f))))
        range(4, 0.708f, 0.09f, 0.652f, 0.175f, 0.678f, 0.185f, 0.690f, 0.235f)
    }

    private fun DrawScope.spade() {
        val h = size.height
        fun one(c: Offset, s: Float, fill: Color) {
            drawPath(
                Path().apply {
                    moveTo(c.x, c.y - s)
                    cubicTo(c.x + s * 0.25f, c.y - s * 0.55f, c.x + s * 0.95f, c.y - s * 0.25f, c.x + s * 0.85f, c.y + s * 0.30f)
                    cubicTo(c.x + s * 0.75f, c.y + s * 0.72f, c.x + s * 0.25f, c.y + s * 0.68f, c.x + s * 0.09f, c.y + s * 0.38f)
                    lineTo(c.x + s * 0.28f, c.y + s * 0.95f); lineTo(c.x - s * 0.28f, c.y + s * 0.95f); lineTo(c.x - s * 0.09f, c.y + s * 0.38f)
                    cubicTo(c.x - s * 0.25f, c.y + s * 0.68f, c.x - s * 0.75f, c.y + s * 0.72f, c.x - s * 0.85f, c.y + s * 0.30f)
                    cubicTo(c.x - s * 0.95f, c.y - s * 0.25f, c.x - s * 0.25f, c.y - s * 0.55f, c.x, c.y - s)
                },
                fill,
            )
        }
        val c = Offset(size.width * 0.82f, h * 0.50f)
        for (i in 3 downTo 0) one(c, h * (0.24f + i * 0.13f), mark(i))
    }

    private fun DrawScope.slice() {
        val h = size.height
        val c = Offset(size.width * 0.86f, h * 0.60f)
        drawCircle(mark(0), h * 0.50f, c)
        drawCircle(mark(1), h * 0.465f, c)
        drawCircle(mark(2), h * 0.36f, c)
        for (i in 0 until 36) rotate(i * 10f, c) {
            drawLine(mark(3).copy(alpha = 0.5f), c + Offset(0f, -h * 0.14f), c + Offset(0f, -h * 0.42f), h * 0.006f)
            drawOval(mark(4), c + Offset(-h * 0.009f, -h * (0.22f + (i % 2) * 0.035f)), Size(h * 0.018f, h * 0.042f))
        }
        drawCircle(mark(3), h * 0.125f, c)
    }

    private fun DrawScope.leaves() {
        val w = size.width
        val h = size.height
        listOf(Triple(0.98f, -62f, 0.72f), Triple(0.90f, -20f, 0.80f), Triple(0.80f, 12f, 0.62f), Triple(0.97f, -100f, 0.60f), Triple(0.72f, 34f, 0.42f)).forEachIndexed { i, (x, turn, long) ->
            val at = Offset(w * x, h * 1.03f)
            rotate(turn, at) {
                val tip = at.y - h * long
                drawPath(Path().apply { moveTo(at.x, at.y); quadraticTo(at.x + h * 0.21f, at.y - h * long * 0.5f, at.x, tip); quadraticTo(at.x - h * 0.21f, at.y - h * long * 0.5f, at.x, at.y) }, mark(i))
                drawLine(from.copy(alpha = 0.4f), at, Offset(at.x, tip + h * 0.05f), h * 0.008f)
                for (v in 1..4) {
                    val y = at.y - h * long * v * 0.18f
                    listOf(-1f, 1f).forEach { side -> drawLine(from.copy(alpha = 0.3f), Offset(at.x, y), Offset(at.x + side * h * 0.06f, y - h * 0.06f), h * 0.006f) }
                }
            }
        }
    }
}

private fun rgb(hex: Long) = Color(0xFF000000 or hex)
private fun look(from: Long, to: Long, ink: Long, motif: String, vararg marks: Long) = CreditLook(rgb(from), rgb(to), rgb(ink), marks.map(::rgb), motif)

private val LOOKS: Map<CreditDesign, CreditLook> = mapOf(
    CreditDesign.SWIGGY_ORANGE to look(0xA83800, 0x104698, 0xFFFFFF, "SWIGGY", 0xFFFFFF, 0xEB001B, 0xF79E1B),
    CreditDesign.SUPERMONEY_AXIS to look(0x040406, 0x040406, 0xFFFFFF, "SUPER_AXIS", 0xFF1EA8, 0x7B2CFF, 0x223EFF),
    CreditDesign.SUPERMONEY_UTKARSH to look(0x3D3DF0, 0x3E3EE8, 0xFFFFFF, "SUPER_UTKARSH", 0xFFFFFF),
    CreditDesign.HDFC_MILLENNIA to look(0x0B2A5B, 0x143F86, 0xFFFFFF, "PIXELS", 0x27C4D9, 0xF5A623, 0xE8466A, 0x5B8DEF, 0xFFFFFF),
    CreditDesign.HDFC_REGALIA to look(0x2A2118, 0x4A3A22, 0xF6E3B8, "MANDALA", 0xC89B3C, 0x8F6B24, 0x33281A, 0xF1D48A),
    CreditDesign.HDFC_INFINIA to look(0x121417, 0x23272D, 0xF2F2F2, "FACETS", 0x2B3037, 0x3D444E, 0x191C21, 0x59626E, 0x8A93A0),
    CreditDesign.HDFC_DINERS to look(0x0E0E10, 0x1C1C22, 0xE9EDF3, "RIBBONS", 0x24262E, 0x3A3E4A, 0x555B6B, 0x7C8498, 0xAEB6C8, 0x2E313B),
    CreditDesign.HDFC_TATA_NEU to look(0x32104F, 0x6A1B8A, 0xFFFFFF, "RIBBONS", 0xE0218A, 0xB01BA5, 0xFF6F61, 0x7B2FF7, 0xFFB347, 0x4B1A8C),
    CreditDesign.HDFC_MONEYBACK to look(0xDDF1FF, 0x9AD1F5, 0x06335C, "ARCS", 0x0B4F8A, 0x1E7FC4, 0x4DA6E0, 0xF26B4E, 0xFFFFFF),
    CreditDesign.SBI_CASHBACK to look(0x1D1450, 0x3B2AA0, 0xFFFFFF, "ARCS", 0x00B5E2, 0x6C5CE7, 0x9B8CFF, 0x00D1B2, 0xFFE66D),
    CreditDesign.SBI_SIMPLYCLICK to look(0x00506B, 0x0089A8, 0xFFFFFF, "PIXELS", 0x7FE3F2, 0xFFD166, 0x00B4D8, 0xFFFFFF, 0xF78C6B),
    CreditDesign.SBI_SIMPLYSAVE to look(0xFFE7C2, 0xFFC46B, 0x4A2500, "LEAVES", 0xE0682B, 0xF08C2E, 0x9C3D12, 0x6A8F3A, 0xC7512A),
    CreditDesign.SBI_BPCL to look(0xFFDE3B, 0xFFC400, 0x1A2B5F, "ROAD", 0xFFF6CF, 0x2F9E55, 0x29406F, 0xFFFFFF),
    CreditDesign.SBI_ELITE to look(0x1A1A1F, 0x34303B, 0xF3E9D6, "MANDALA", 0xA88B5C, 0x6E5B3D, 0x24222A, 0xE6CFA0),
    CreditDesign.ICICI_AMAZON to look(0x17212E, 0x2B3D54, 0xFFFFFF, "PARCELS", 0xD9A066, 0xC07F3F, 0xE8BE8C, 0xFF9F1C),
    CreditDesign.ICICI_CORAL to look(0xFFE1D9, 0xFFB5A3, 0x5E1609, "CORAL", 0xE8553A, 0xF47C61, 0xC43D25),
    CreditDesign.ICICI_SAPPHIRO to look(0x0A1B4A, 0x1B3C9C, 0xFFFFFF, "FACETS", 0x2A56D8, 0x1840A8, 0x4F7DF2, 0x12307E, 0x8FB0FF),
    CreditDesign.AXIS_FLIPKART to look(0x1B4FC0, 0x2F74F0, 0xFFFFFF, "PARCELS", 0xFFD43B, 0xF2B705, 0xFFE680, 0xFF6161),
    CreditDesign.AXIS_ACE to look(0xEAE6DF, 0xCFC7BA, 0x2B1420, "SPADE", 0x97144D, 0xB94A78, 0xD391AD, 0xE4C6D0),
    CreditDesign.AXIS_ATLAS to look(0x10304A, 0x1F5A7A, 0xFFFFFF, "PEAKS", 0x4A8FAF, 0x2B6A88, 0x15435E, 0xFFC56B, 0xF4FBFF),
    CreditDesign.AXIS_MAGNUS to look(0x3A0A1F, 0x6B1238, 0xFCE8EF, "FACETS", 0x97144D, 0x7A0F3D, 0xB8396C, 0x560A2B, 0xD97BA0),
    CreditDesign.AXIS_AIRTEL to look(0xB00014, 0xE4002B, 0xFFFFFF, "ARCS", 0xFFFFFF, 0xFF8A8A, 0xFF5A5F, 0xD40020, 0x8E0012),
    CreditDesign.IDFC_FIRST to look(0x5B0F1C, 0x9D1D27, 0xFFFFFF, "RIBBONS", 0xC8323A, 0xE8604F, 0xF4A261, 0xFFD9A0, 0xB0242F, 0x7C1620),
    CreditDesign.AU_LIT to look(0x2C0B47, 0x5A189A, 0xFFFFFF, "PIXELS", 0xFF7A00, 0xFFB700, 0xFF2E93, 0x9D4EDD, 0xFFF1C1),
    CreditDesign.KOTAK to look(0xB31217, 0xE52D27, 0xFFFFFF, "RIBBONS", 0x1E3A7B, 0x3C62B8, 0xFFFFFF, 0xF9C9C9, 0x8E0F14, 0x1E3A7B),
    CreditDesign.INDUSIND to look(0x3D1A10, 0x7A3420, 0xFFEBDD, "MANDALA", 0xD2793F, 0x9C4F27, 0x4D2115, 0xF6C28B),
    CreditDesign.YES_KIWI to look(0xE4F7C5, 0xB6E26A, 0x23400A, "SLICE", 0x7A5230, 0x8CC63F, 0xB5E05A, 0xF1FBD9, 0x1E2A0A),
    CreditDesign.SCAPIA to look(0xFFE3D3, 0xFFB38A, 0x46193B, "PEAKS", 0xE9785E, 0xA8466B, 0x5B2A5E, 0xFFF0B8, 0xFFFFFF),
    CreditDesign.ONECARD to look(0x17181A, 0x2C2E31, 0xF4F4F4, "ARCS", 0x101113, 0x3A3D41, 0x55595F, 0x2A2C30, 0x8B9097),
    CreditDesign.AMEX_PLATINUM to look(0xDCE3EA, 0xAEBBC8, 0x14304D, "PEAKS", 0x8FA3B8, 0x5F7C99, 0x2F5577, 0xFFFFFF, 0xFFFFFF),
    CreditDesign.PLAIN to look(0x17392F, 0x2C6E59, 0xF1FAF6, "RIBBONS", 0x3F8C73, 0x5FA58C, 0xA9CDBE, 0x2C6E59, 0xF2B75C, 0x1F5645),
)

internal val CreditDesign.look: CreditLook get() = LOOKS.getValue(this)

/** The whole picture. Light passes over it once when it first shows, and again whenever [arrive] changes. */
@Composable
internal fun CreditPicture(design: CreditDesign, modifier: Modifier = Modifier, moving: Boolean = false, arrive: Any? = null) {
    val animate = moving && LocalAnimationsEnabled.current
    val sheen = remember { Animatable(0f) }
    LaunchedEffect(arrive, animate) {
        sheen.snapTo(0f)
        if (animate) sheen.animateTo(1f, tween(1_300, easing = FastOutSlowInEasing))
    }
    Canvas(modifier) { clipRect { with(design.look) { paint(sheen.value) } } }
}

/** A credit card's face, with what's owed on it. */
@Composable
internal fun CreditFace(design: CreditDesign, name: String, label: String, amount: String, modifier: Modifier = Modifier, arrive: Any? = null) {
    val ink = design.look.ink
    Box(modifier.fillMaxWidth().aspectRatio(1.586f).clip(RoundedCornerShape(16.dp))) {
        CreditPicture(design, Modifier.fillMaxSize(), moving = true, arrive = arrive)
        Column(Modifier.align(Alignment.TopStart).padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth(0.62f)) {
            Text(name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (design != CreditDesign.PLAIN) Text(design.bank, style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth(0.56f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1)
            Text(amount, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = ink, maxLines = 1, softWrap = false)
        }
        if (design == CreditDesign.SUPERMONEY_AXIS || design == CreditDesign.SUPERMONEY_UTKARSH) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.align(Alignment.TopEnd).padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.logo_supermoney_mark),
                    contentDescription = "super.money",
                    modifier = Modifier.size(22.dp),
                )
                Column {
                    Text(
                        "super.",
                        color = ink,
                        fontSize = 10.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        "money",
                        color = ink,
                        fontSize = 10.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            Image(
                painter = painterResource(R.drawable.logo_rupay_white),
                contentDescription = "RuPay",
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .height(17.dp),
            )
        }
    }
}
