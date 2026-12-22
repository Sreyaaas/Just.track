package com.justtrack.app.ui.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import com.justtrack.app.domain.MetroDesign
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Metro cards are drawn rather than shipped as pictures: a sky, three bands of city and a train or two.
// They follow each metro's colours and landmarks, and leave out the operators' logos.

/** A landmark drawn in a box as wide as it is tall, standing on the bottom edge. */
private enum class Sight { TEMPLE, DOME, GATE, TOWER, CHARMINAR, BRIDGE, PALACE, FORT, PALMS, BOAT, VIDHANA, STEPS, BLOCKS, SEA_LINK, ARCH }

/** [sky] is behind the name and balance, so [ink] has to be easy to read on it. [bands] run from far to near. */
internal class MetroLook(val sky: Color, val ink: Color, val sun: Color, val bands: List<Color>, val buildings: List<Color>, val train: Color, sights: String) {
    private val sights = sights.split(' ').map { Sight.valueOf(it) }

    fun DrawScope.paint(travelled: Float) {
        val w = size.width
        val h = size.height
        drawRect(sky)
        sunAt(Offset(w * 0.885f, h * 0.20f), h * 0.075f)
        cloud(Offset(w * 0.60f, h * 0.15f), h * 0.05f)
        cloud(Offset(w * 0.73f, h * 0.36f), h * 0.04f)

        // Far, middle, near. The first two have sights, the last two a train. The far left stays clear for the balance.
        val tops = listOf(0.50f, 0.665f, 0.835f)
        val tall = listOf(0.20f, 0.185f, 0.0f)
        val places = listOf(listOf(0.45f, 0.65f, 0.85f), listOf(0.20f, 0.46f, 0.72f, 0.93f))
        bands.forEachIndexed { i, colour ->
            val top = h * tops[i]
            if (i < 2) {
                val box = h * tall[i]
                places[i].forEachIndexed { k, x ->
                    val sight = if (k % 2 == 0) sights[(i * 2 + k / 2) % sights.size] else Sight.BLOCKS
                    translate(w * x - box / 2, top - box + 1f) { draw(sight, box, buildings[(k + i) % buildings.size], bands[i]) }
                }
            }
            drawRect(colour, Offset(0f, top), Size(w, h - top))
        }
        val car = h * 0.085f
        train(h * tops[1] + car * 0.25f, car, 3, w * (1.02f - 0.62f * travelled), facingRight = false)
        train(h * tops[2] - car * 0.55f, car * 1.2f, 4, w * (-0.75f + 0.80f * travelled), facingRight = true)
    }

    private fun DrawScope.sunAt(middle: Offset, r: Float) {
        drawCircle(sun, r * 0.62f, middle)
        for (i in 0 until 12) {
            val a = (i * PI / 6).toFloat()
            val way = Offset(cos(a), sin(a))
            drawLine(sun, middle + way * (r * 0.88f), middle + way * (r * 1.35f), strokeWidth = r * 0.11f)
        }
    }

    private fun DrawScope.cloud(at: Offset, r: Float) {
        val white = Color.White.copy(alpha = 0.75f)
        drawCircle(white, r * 0.75f, at)
        drawCircle(white, r, at + Offset(r * 1.1f, -r * 0.25f))
        drawCircle(white, r * 0.7f, at + Offset(r * 2.2f, r * 0.05f))
        drawRoundRect(white, Offset(at.x - r * 0.75f, at.y), Size(r * 3.65f, r * 0.75f), CornerRadius(r * 0.37f))
    }

    /** [top] is the roof of the cars; [front] is the left end of the train. */
    private fun DrawScope.train(top: Float, car: Float, cars: Int, front: Float, facingRight: Boolean) {
        val long = car * 2.3f
        val gap = car * 0.10f
        drawRect(ink.copy(alpha = 0.22f), Offset(0f, top + car * 1.06f), Size(size.width, car * 0.10f))
        for (i in 0 until cars) {
            val x = front + i * (long + gap)
            val leads = if (facingRight) i == cars - 1 else i == 0
            val nose = car * 0.55f
            val body = Path().apply {
                val left = x + if (leads && !facingRight) nose else 0f
                val right = x + long - if (leads && facingRight) nose else 0f
                moveTo(left, top)
                lineTo(right, top)
                if (leads && facingRight) quadraticTo(x + long, top, x + long, top + car * 0.75f)
                lineTo(x + long, top + car)
                lineTo(x, top + car)
                if (leads && !facingRight) {
                    lineTo(x, top + car * 0.75f)
                    quadraticTo(x, top, left, top)
                }
                close()
            }
            drawPath(body, Color.White)
            drawRect(train, Offset(x, top + car * 0.70f), Size(long, car * 0.16f))
            val glass = car * 0.34f
            val first = x + if (leads && !facingRight) nose * 0.75f else car * 0.18f
            val last = x + long - if (leads && facingRight) nose * 0.75f else car * 0.18f
            val panes = 4
            val each = (last - first) / panes
            for (p in 0 until panes) {
                drawRoundRect(ink.copy(alpha = 0.72f), Offset(first + p * each + each * 0.08f, top + car * 0.22f), Size(each * 0.84f, glass), CornerRadius(car * 0.06f))
            }
        }
    }

    private fun DrawScope.draw(sight: Sight, s: Float, c: Color, hole: Color) {
        fun block(x: Float, y: Float, w: Float, h: Float, colour: Color = c) = drawRect(colour, Offset(s * x, s * y), Size(s * w, s * h))
        fun shape(vararg p: Float, colour: Color = c) = drawPath(
            Path().apply {
                moveTo(s * p[0], s * p[1])
                for (i in 2 until p.size step 2) lineTo(s * p[i], s * p[i + 1])
                close()
            },
            colour,
        )
        fun dome(cx: Float, base: Float, r: Float) {
            drawArc(c, 180f, 180f, true, Offset(s * (cx - r), s * (base - r)), Size(s * r * 2, s * r * 2))
            block(cx - 0.012f, base - r * 1.45f, 0.024f, r * 0.5f)
        }
        fun door(cx: Float, w: Float, h: Float, colour: Color = hole) {
            block(cx - w / 2, 1f - h + w / 2, w, h - w / 2, colour)
            drawArc(colour, 180f, 180f, true, Offset(s * (cx - w / 2), s * (1f - h)), Size(s * w, s * w))
        }
        when (sight) {
            Sight.TEMPLE -> {
                for (i in 0 until 6) {
                    val half = 0.36f - i * 0.045f
                    block(0.5f - half, 0.86f - i * 0.13f, half * 2, 0.105f)
                }
                shape(0.36f, 0.21f, 0.40f, 0.08f, 0.60f, 0.08f, 0.64f, 0.21f)
                door(0.5f, 0.14f, 0.24f)
            }
            Sight.DOME -> {
                block(0.14f, 0.58f, 0.72f, 0.42f)
                dome(0.5f, 0.58f, 0.24f)
                dome(0.22f, 0.58f, 0.09f)
                dome(0.78f, 0.58f, 0.09f)
                block(0.00f, 0.30f, 0.06f, 0.70f)
                block(0.94f, 0.30f, 0.06f, 0.70f)
                door(0.5f, 0.2f, 0.34f)
                door(0.26f, 0.1f, 0.2f)
                door(0.74f, 0.1f, 0.2f)
            }
            Sight.GATE -> {
                block(0.14f, 0.30f, 0.72f, 0.70f)
                block(0.08f, 0.24f, 0.84f, 0.08f)
                block(0.22f, 0.13f, 0.56f, 0.12f)
                block(0.32f, 0.06f, 0.36f, 0.08f)
                door(0.5f, 0.30f, 0.56f)
                door(0.22f, 0.09f, 0.28f)
                door(0.78f, 0.09f, 0.28f)
            }
            Sight.TOWER -> {
                shape(0.34f, 1f, 0.43f, 0.06f, 0.57f, 0.06f, 0.66f, 1f)
                listOf(0.22f, 0.42f, 0.64f).forEachIndexed { i, y -> block(0.37f - i * 0.03f, y, 0.26f + i * 0.06f, 0.045f) }
                block(0.485f, 0f, 0.03f, 0.08f)
                block(0.02f, 0.80f, 0.26f, 0.20f)
                dome(0.15f, 0.80f, 0.09f)
            }
            Sight.CHARMINAR -> {
                block(0.16f, 0.42f, 0.68f, 0.58f)
                listOf(0.10f, 0.80f).forEach { x ->
                    block(x, 0.14f, 0.10f, 0.86f)
                    dome(x + 0.05f, 0.14f, 0.06f)
                    block(x - 0.02f, 0.36f, 0.14f, 0.04f)
                    block(x - 0.02f, 0.56f, 0.14f, 0.04f)
                }
                dome(0.5f, 0.42f, 0.10f)
                door(0.5f, 0.32f, 0.46f)
            }
            Sight.BRIDGE -> {
                listOf(-0.18f, 1.06f).forEach { x ->
                    block(x, 0.18f, 0.05f, 0.82f)
                    block(x + 0.09f, 0.18f, 0.05f, 0.82f)
                    block(x, 0.36f, 0.14f, 0.04f)
                    block(x, 0.18f, 0.14f, 0.04f)
                }
                drawPath(
                    Path().apply {
                        moveTo(-s * 0.55f, s * 0.80f)
                        lineTo(-s * 0.11f, s * 0.20f)
                        quadraticTo(s * 0.5f, s * 0.95f, s * 1.13f, s * 0.20f)
                        lineTo(s * 1.55f, s * 0.80f)
                    },
                    c, style = Stroke(s * 0.05f),
                )
                for (i in 0..8) block(-0.05f + i * 0.135f, 0.48f, 0.016f, 0.34f)
                block(-0.55f, 0.80f, 2.1f, 0.07f)
            }
            Sight.PALACE -> {
                for (row in 0 until 4) {
                    val half = 0.5f - row * 0.095f
                    block(0.5f - half, 0.78f - row * 0.2f, half * 2, 0.22f)
                    val n = 5 - row
                    for (i in 0 until n) {
                        val x = 0.5f - half + (i + 0.5f) * half * 2 / n
                        drawCircle(hole, s * 0.038f, Offset(s * x, s * (0.87f - row * 0.2f)))
                        block(x - 0.038f, 0.87f - row * 0.2f, 0.076f, 0.07f, hole)
                    }
                }
                dome(0.5f, 0.18f, 0.08f)
            }
            Sight.FORT -> {
                block(0f, 0.46f, 1f, 0.54f)
                listOf(0f, 0.74f).forEach { x -> block(x, 0.30f, 0.26f, 0.70f) }
                for (i in 0 until 4) block(0.28f + i * 0.125f, 0.38f, 0.07f, 0.10f)
                listOf(0f, 0.10f, 0.20f, 0.74f, 0.84f, 0.94f).forEach { x -> block(x, 0.22f, 0.06f, 0.10f) }
                door(0.5f, 0.22f, 0.40f)
            }
            Sight.PALMS -> listOf(Triple(0.28f, 0.22f, 1f), Triple(0.72f, 0.40f, 0.8f)).forEach { (x, y, k) ->
                drawPath(
                    Path().apply { moveTo(s * (x + 0.06f), s); quadraticTo(s * (x - 0.04f), s * 0.7f, s * x, s * y) },
                    c, style = Stroke(s * 0.05f),
                )
                for (i in 0 until 6) {
                    val a = (PI + i * PI / 5).toFloat()
                    drawPath(
                        Path().apply {
                            moveTo(s * x, s * y)
                            quadraticTo(s * (x + cos(a) * 0.17f * k), s * (y + sin(a) * 0.2f * k - 0.05f), s * (x + cos(a) * 0.28f * k), s * (y + sin(a) * 0.10f * k + 0.12f * k))
                        },
                        c, style = Stroke(s * 0.05f),
                    )
                }
            }
            Sight.BOAT -> {
                shape(0.02f, 0.78f, 0.98f, 0.78f, 0.82f, 0.98f, 0.18f, 0.98f)
                block(0.47f, 0.08f, 0.04f, 0.70f)
                shape(0.43f, 0.16f, 0.43f, 0.72f, 0.10f, 0.72f)
                shape(0.55f, 0.08f, 0.55f, 0.72f, 0.92f, 0.72f)
            }
            Sight.VIDHANA -> {
                block(-0.12f, 0.50f, 1.24f, 0.50f)
                block(-0.16f, 0.46f, 1.32f, 0.06f)
                block(0.30f, 0.34f, 0.40f, 0.14f)
                dome(0.5f, 0.34f, 0.17f)
                dome(-0.06f, 0.46f, 0.08f)
                dome(1.06f, 0.46f, 0.08f)
                for (i in 0 until 9) if (i != 4) block(-0.07f + i * 0.135f, 0.60f, 0.06f, 0.34f, hole)
                door(0.5f, 0.14f, 0.36f)
            }
            Sight.STEPS -> {
                for (i in 0 until 5) block(i * 0.09f, 0.86f - i * 0.13f, 1f - i * 0.18f, 0.14f)
                dome(0.5f, 0.34f, 0.13f)
                door(0.5f, 0.12f, 0.30f)
            }
            Sight.BLOCKS -> {
                block(0.04f, 0.46f, 0.22f, 0.54f, c.copy(alpha = 0.75f))
                block(0.30f, 0.22f, 0.22f, 0.78f)
                block(0.56f, 0.38f, 0.18f, 0.62f, c.copy(alpha = 0.75f))
                block(0.78f, 0.56f, 0.18f, 0.44f)
                for (i in 0 until 4) block(0.35f, 0.30f + i * 0.15f, 0.12f, 0.05f, hole.copy(alpha = 0.6f))
            }
            Sight.SEA_LINK -> {
                listOf(0.10f, 0.90f).forEach { x ->
                    shape(x - 0.10f, 1f, x - 0.02f, 0.05f, x + 0.02f, 0.05f, x + 0.10f, 1f, x + 0.05f, 1f, x, 0.30f, x - 0.05f, 1f)
                    for (i in 1..4) listOf(-1f, 1f).forEach { side ->
                        drawLine(c, Offset(s * x, s * (0.06f + i * 0.05f)), Offset(s * (x + side * i * 0.095f), s * 0.76f), strokeWidth = s * 0.014f)
                    }
                }
                block(-0.35f, 0.76f, 1.7f, 0.055f)
            }
            Sight.ARCH -> {
                block(0.06f, 0.26f, 0.88f, 0.74f)
                listOf(0.02f, 0.86f).forEach { x ->
                    block(x, 0.14f, 0.12f, 0.86f)
                    dome(x + 0.06f, 0.14f, 0.07f)
                }
                for (i in 0 until 5) dome(0.22f + i * 0.14f, 0.26f, 0.05f)
                door(0.5f, 0.44f, 0.60f)
                door(0.5f, 0.26f, 0.42f, c.copy(alpha = 0.55f))
            }
        }
    }
}

private fun rgb(hex: Long) = Color(0xFF000000 or hex)
private fun look(sky: Long, ink: Long, sun: Long, bands: List<Long>, buildings: List<Long>, train: Long, sights: String) =
    MetroLook(rgb(sky), rgb(ink), rgb(sun), bands.map(::rgb), buildings.map(::rgb), rgb(train), sights)

private val LOOKS: Map<MetroDesign, MetroLook> = mapOf(
    MetroDesign.BHARAT_YATRA to look(0xBDF0DC, 0x0B4436, 0xF49A7C, listOf(0xFBCB6B, 0xF98168, 0x2FD3AC), listOf(0x1FA287, 0xE2604C, 0xFBE3B4), 0x0F8A70, "TEMPLE DOME GATE TOWER"),
    MetroDesign.NAMMA to look(0xE9DDF7, 0x3B1A63, 0xF6B25E, listOf(0xB58BE0, 0x7E45B8, 0x3FA66B), listOf(0x8E5CC8, 0xF2E6FF, 0x5B2C93), 0x7E45B8, "VIDHANA TEMPLE PALMS DOME"),
    MetroDesign.DELHI to look(0xFFE3DC, 0x6B1420, 0xF39B3C, listOf(0xF5A08C, 0xD93A42, 0x2B4C9B), listOf(0xC9453F, 0xFFE2D4, 0x8E1F2E), 0xD93A42, "GATE TOWER DOME FORT"),
    MetroDesign.MUMBAI to look(0xCFE9FB, 0x0B3A63, 0xFFC247, listOf(0xFFD166, 0x3E9BDC, 0x155C9C), listOf(0x1E6FB5, 0xFFF0CC, 0x0D4A82), 0xF2A20C, "SEA_LINK GATE BOAT BLOCKS"),
    MetroDesign.CHENNAI to look(0xD3EEF8, 0x0A3D5C, 0xF7A546, listOf(0x8FD0B2, 0x1E88C0, 0x12618F), listOf(0x2E9C72, 0xEAF8F1, 0x0E5B86), 0x2E9C72, "TEMPLE PALMS STEPS TEMPLE"),
    MetroDesign.HYDERABAD to look(0xFCEBCB, 0x5A2A0C, 0xF28B3B, listOf(0xF2B872, 0xD9573B, 0x1F7A8C), listOf(0xB5502F, 0xFFEBCB, 0x7C2D1B), 0x1F7A8C, "CHARMINAR FORT DOME CHARMINAR"),
    MetroDesign.KOLKATA to look(0xDCE9FF, 0x14306E, 0xF6B645, listOf(0xA9C6F7, 0x3D6FD1, 0x1F8A5F), listOf(0x3457A6, 0xF3F7FF, 0x1D3C86), 0x1F8A5F, "BRIDGE DOME BOAT DOME"),
    MetroDesign.KOCHI to look(0xCDF3F0, 0x06474C, 0xFFB454, listOf(0x8ADCC8, 0x12A5A6, 0x0B6E7A), listOf(0x1C8F79, 0xE4FFFA, 0x085C63), 0x12A5A6, "PALMS BOAT PALMS BOAT"),
    MetroDesign.PUNE to look(0xEEE2F8, 0x43205F, 0xF5A14B, listOf(0xD3A7E6, 0x8A3FA0, 0x1AA3B8), listOf(0xA15BB8, 0xF9EEFF, 0x5E2575), 0x1AA3B8, "FORT DOME FORT TEMPLE"),
    MetroDesign.AHMEDABAD to look(0xFFEBD2, 0x5F2E07, 0xF08A3C, listOf(0xF7BE7E, 0xE0752D, 0x2C7BB6), listOf(0xC4622A, 0xFFF0DB, 0x8A3D12), 0x2C7BB6, "ARCH STEPS DOME ARCH"),
    MetroDesign.NAGPUR to look(0xFFE9C9, 0x663600, 0xFF8A1F, listOf(0xFFC05C, 0xF58220, 0x3F8F46), listOf(0xD96C12, 0xFFF2D9, 0x9A4A07), 0x3F8F46, "TOWER STEPS DOME TEMPLE"),
    MetroDesign.JAIPUR to look(0xFFE0E6, 0x6E1838, 0xF7A654, listOf(0xF6A9B8, 0xDF5F80, 0x9C2C55), listOf(0xD35476, 0xFFEAF0, 0x7E2145), 0xDF5F80, "PALACE FORT ARCH PALACE"),
    MetroDesign.UP to look(0xFBE6EE, 0x5C1533, 0xF2A13A, listOf(0xEFB3C6, 0xB72D5E, 0x2A7F9E), listOf(0xA63A63, 0xFFF0F5, 0x761B3F), 0x2A7F9E, "ARCH DOME GATE DOME"),
    MetroDesign.NOIDA to look(0xD2F4F7, 0x06444F, 0xFFC04D, listOf(0x9DE0E4, 0x25AFC0, 0x117486), listOf(0x1E93A3, 0xECFEFF, 0x0B5D6C), 0x25AFC0, "BLOCKS TOWER BLOCKS GATE"),
    MetroDesign.BHOPAL to look(0xE2F1DA, 0x1E4620, 0xF29B38, listOf(0xB5D99C, 0xF08A3A, 0x2F7FB8), listOf(0x5C9A48, 0xFFF3E0, 0xA8551A), 0xF08A3A, "DOME BOAT PALACE STEPS"),
    MetroDesign.NAMO_BHARAT to look(0xDDEBFA, 0x123763, 0xF58A3C, listOf(0xF7B27A, 0x2F6EB5, 0x1B4477), listOf(0x3F79BA, 0xFFEFE0, 0x183E6D), 0xF58A3C, "GATE BLOCKS FORT TOWER"),
    MetroDesign.PLAIN to look(0xDDE9E4, 0x17392F, 0xF2B75C, listOf(0xA9CDBE, 0x5FA58C, 0x2C6E59), listOf(0x3F8C73, 0xF1FAF6, 0x1F5645), 0x2C6E59, "BLOCKS DOME BLOCKS TOWER"),
)

internal val MetroDesign.look: MetroLook get() = LOOKS.getValue(this)

/** The whole picture. The trains pull in once when it first shows, and again whenever [arrive] changes. [near] keeps them as far off as the real one, 0 to 1. */
@Composable
internal fun MetroPicture(design: MetroDesign, modifier: Modifier = Modifier, moving: Boolean = false, arrive: Any? = null, near: Float? = null) {
    val animate = moving && LocalAnimationsEnabled.current
    // A real train's distance never leaves the picture without one.
    val at = near?.let { 0.35f + 0.65f * it.coerceIn(0f, 1f) } ?: 1f
    val travelled = remember { Animatable(if (animate) 0f else at) }
    val drawnFor = remember { mutableStateOf<Any?>(Unit) }
    LaunchedEffect(arrive, animate, at) {
        if (animate) {
            // A new balance, or a train that has left, starts from the edge again.
            if (drawnFor.value != arrive || travelled.value > at) travelled.snapTo(0f)
            drawnFor.value = arrive
            travelled.animateTo(at, tween(1_500, easing = FastOutSlowInEasing))
        } else {
            travelled.snapTo(at)
        }
    }
    Canvas(modifier) { clipRect { with(design.look) { paint(travelled.value) } } }
}
