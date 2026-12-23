package com.justtrack.app.ui.trips

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.TripAward
import com.justtrack.app.domain.TripPlace
import com.justtrack.app.domain.TripSummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.datetime.toJavaLocalDate

/** The covers people picked, by the trip's lowercase name, so a trip looks the same wherever it shows. */
internal val LocalTripCovers = androidx.compose.runtime.staticCompositionLocalOf { emptyMap<String, String>() }

/** The two colours a trip's cards borrow from its scene: a deep one to write on in white, and a bright one. */
internal data class TripLook(val deep: Color, val pop: Color, val ink: Color)

@Composable
internal fun tripLook(name: String, notes: String): TripLook = when (TripPlace.of(name, notes, LocalTripCovers.current[name.trim().lowercase()])) {
    TripPlace.SNOW -> TripLook(Color(0xFF1C3566), Color(0xFFA9CBFF), Color(0xFF0A1B3D))
    TripPlace.BEACH -> TripLook(Color(0xFF0C4350), Color(0xFFFFC46B), Color(0xFF2E1A00))
    TripPlace.HILLS -> TripLook(Color(0xFF14523F), Color(0xFFCDE8B5), Color(0xFF0B2A1E))
    TripPlace.DESERT -> TripLook(Color(0xFF7E351D), Color(0xFFFFD98C), Color(0xFF3A1500))
    TripPlace.OLD_TOWN -> TripLook(Color(0xFF4A1942), Color(0xFFFFB84D), Color(0xFF2E0E00))
    TripPlace.CITY -> TripLook(Color(0xFF1D1C52), Color(0xFFFFA8BF), Color(0xFF2B0A2A))
    TripPlace.ROAD -> TripLook(Color(0xFF2A2F3A), Color(0xFFFFD75E), Color(0xFF2B2000))
}

/** A drawn view of where the trip goes. With [moving] it plays for a while after opening, then rests. */
@Composable
internal fun TripScene(name: String, notes: String, modifier: Modifier = Modifier, moving: Boolean = false, chosen: TripPlace? = null, shaded: Boolean = true) {
    val picked = LocalTripCovers.current[name.trim().lowercase()]
    val place = chosen ?: remember(name, notes, picked) { TripPlace.of(name, notes, picked) }
    val seed = remember(name) { name.trim().lowercase().hashCode() }
    val time = remember { Animatable(0f) }
    if (moving) LaunchedEffect(name) { time.animateTo(24f, tween(24_000, easing = LinearEasing)) }
    Canvas(modifier.clipToBounds()) {
        val t = time.value
        scene(place, seed, t, shaded)
    }
}

/** The view itself, for the screen and for a picture that's shared. */
internal fun DrawScope.scene(place: TripPlace, seed: Int, t: Float = 0f, shaded: Boolean = true) {
    when (place) {
        TripPlace.BEACH -> beach(t)
        TripPlace.HILLS -> hills(t, seed)
        TripPlace.SNOW -> snow(t, seed)
        TripPlace.DESERT -> desert(t)
        TripPlace.CITY -> city(t, seed)
        TripPlace.OLD_TOWN -> oldTown(t)
        TripPlace.ROAD -> road(t, seed)
    }
    // Keeps white words readable on every scene.
    if (shaded) drawRect(Brush.verticalGradient(0.25f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.62f)))
}

private fun DrawScope.sky(top: Color, middle: Color, low: Color, horizon: Color = low) =
    drawRect(Brush.verticalGradient(listOf(top, middle, low, horizon)))

/** A filled line of waves from the left edge to the right, down to the bottom. */
private fun DrawScope.waves(y: Float, swell: Float, length: Float, shift: Float, color: Color) {
    val path = Path().apply {
        moveTo(0f, size.height)
        var x = 0f
        while (x <= size.width + 8f) { lineTo(x, y + sin((x / length + shift) * 2 * PI).toFloat() * swell); x += 8f }
        lineTo(size.width, size.height); close()
    }
    drawPath(path, color)
}

private fun DrawScope.birds(t: Float, y: Float, color: Color) {
    val u = size.height / 100f
    repeat(3) { i ->
        val x = ((t * 0.02f + 0.3f + i * 0.07f) % 1.2f) * size.width
        val by = y + (i % 2) * 7 * u
        val flap = (2.5f + sin(t * 5 + i) * 1.8f) * u
        val wing = Path().apply { moveTo(x - 5 * u, by - flap); quadraticTo(x - 2 * u, by - flap, x, by); quadraticTo(x + 2 * u, by - flap, x + 5 * u, by - flap) }
        drawPath(wing, color, style = Stroke(1.2f * u, cap = StrokeCap.Round))
    }
}

private fun DrawScope.beach(t: Float) {
    val w = size.width; val h = size.height
    sky(Color(0xFF2B2A6B), Color(0xFFB3386D), Color(0xFFFF8A4C), Color(0xFFFFC46B))
    val sun = Offset(w * 0.62f, h * 0.56f)
    drawCircle(Color(0xFFFFE29A).copy(alpha = 0.35f), h * 0.36f, sun)
    drawCircle(Color(0xFFFFE9B0), h * 0.24f, sun)
    birds(t, h * 0.26f, Color(0xFF3A1740))
    waves(h * 0.60f, h * 0.008f, w * 0.30f, t * 0.10f, Color(0xFF1F7A8C))
    repeat(4) { i -> drawRoundRect(Color(0xFFFFE9B0).copy(alpha = 0.55f), Offset(sun.x - h * (0.16f - i * 0.03f) + sin(t * 1.5f + i) * h * 0.02f, h * (0.64f + i * 0.045f)), Size(h * (0.32f - i * 0.06f), h * 0.014f), CornerRadius(h * 0.01f)) }
    waves(h * 0.74f, h * 0.018f, w * 0.38f, -t * 0.12f, Color(0xFF14606F))
    waves(h * 0.86f, h * 0.024f, w * 0.46f, t * 0.09f, Color(0xFF0C4350))
    // A palm leaning in from the right.
    val dark = Color(0xFF1B0F2B)
    val top = Offset(w * 0.88f + sin(t * 0.9f) * h * 0.012f, h * 0.26f)
    drawPath(Path().apply { moveTo(w * 0.985f, h); quadraticTo(w * 0.97f, h * 0.55f, top.x, top.y) }, dark, style = Stroke(h * 0.035f, cap = StrokeCap.Round))
    listOf(-165f, -125f, -80f, -35f, 5f, 40f, 150f).forEachIndexed { i, angle ->
        rotate(angle + sin(t * 1.2f + i) * 3f, top) {
            drawPath(Path().apply { moveTo(top.x, top.y); quadraticTo(top.x + h * 0.16f, top.y - h * 0.09f, top.x + h * 0.33f, top.y + h * 0.05f); quadraticTo(top.x + h * 0.15f, top.y - h * 0.01f, top.x, top.y) }, dark)
        }
    }
}

/** A ridge of peaks that's the same each time for the same trip. */
private fun DrawScope.ridge(y: Float, height: Float, count: Int, seed: Int, color: Color, cap: Color? = null) {
    val r = Random(seed)
    val step = size.width / count
    val peaks = List(count + 2) { i -> Offset((i - 0.5f) * step + (r.nextFloat() - 0.5f) * step * 0.4f, y - height * (0.45f + r.nextFloat() * 0.55f)) }
    val valleys = List(count + 3) { i -> Offset((i - 1f) * step, y - height * r.nextFloat() * 0.2f) }
    val path = Path().apply {
        moveTo(valleys[0].x, size.height); lineTo(valleys[0].x, valleys[0].y)
        peaks.forEachIndexed { i, p -> lineTo(p.x, p.y); lineTo(valleys[i + 1].x, valleys[i + 1].y) }
        lineTo(size.width * 1.2f, size.height); close()
    }
    drawPath(path, color)
    if (cap != null) peaks.forEachIndexed { i, p ->
        val l = valleys[i]; val v = valleys[i + 1]
        fun toward(o: Offset, f: Float) = Offset(p.x + (o.x - p.x) * f, p.y + (o.y - p.y) * f)
        val a = toward(l, 0.34f); val b = toward(v, 0.34f)
        drawPath(Path().apply { moveTo(p.x, p.y); lineTo(a.x, a.y); lineTo(p.x - (p.x - a.x) * 0.3f, a.y - height * 0.06f); lineTo(p.x, a.y + height * 0.05f); lineTo(p.x + (b.x - p.x) * 0.4f, b.y - height * 0.05f); lineTo(b.x, b.y); close() }, cap)
    }
}

private fun DrawScope.hills(t: Float, seed: Int) {
    val w = size.width; val h = size.height
    sky(Color(0xFF7CC6C3), Color(0xFFCDE8B5), Color(0xFFFFE7A3))
    drawCircle(Color(0xFFFFF6CF), h * 0.15f, Offset(w * 0.70f, h * 0.34f))
    birds(t, h * 0.24f, Color(0xFF1E4D43))
    val s = (seed and 0xff) / 255f
    waves(h * 0.52f, h * 0.09f, w * 0.62f, s, Color(0xFF6FB08A))
    val mist = ((t * 0.015f) % 1f) * w * 0.3f
    drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(w * 0.05f + mist, h * 0.52f), Size(w * 0.42f, h * 0.05f), CornerRadius(h))
    drawRoundRect(Color.White.copy(alpha = 0.28f), Offset(w * 0.55f - mist, h * 0.60f), Size(w * 0.5f, h * 0.045f), CornerRadius(h))
    waves(h * 0.66f, h * 0.08f, w * 0.5f, s + 0.35f, Color(0xFF2F8060))
    waves(h * 0.84f, h * 0.06f, w * 0.7f, s + 0.7f, Color(0xFF14523F))
    val r = Random(seed)
    repeat(9) { i ->
        val x = w * (0.02f + i * 0.12f) + r.nextFloat() * w * 0.05f
        val tall = h * (0.16f + r.nextFloat() * 0.12f)
        val base = h * 0.93f
        repeat(3) { k ->
            val top = base - tall + k * tall * 0.24f; val half = tall * (0.16f + k * 0.07f)
            drawPath(Path().apply { moveTo(x, top); lineTo(x - half, top + tall * 0.42f); lineTo(x + half, top + tall * 0.42f); close() }, Color(0xFF0B3529))
        }
    }
}

private fun DrawScope.snow(t: Float, seed: Int) {
    val w = size.width; val h = size.height
    sky(Color(0xFF173A73), Color(0xFF5C8FD0), Color(0xFFF2C9D4))
    ridge(h * 0.78f, h * 0.62f, 3, seed, Color(0xFF8AA6D6), Color(0xFFFFFFFF))
    ridge(h * 0.96f, h * 0.52f, 4, seed + 7, Color(0xFF3E5E9C), Color(0xFFEAF2FF))
    ridge(h * 1.08f, h * 0.36f, 6, seed + 13, Color(0xFF1C3566))
    val r = Random(3)
    repeat(46) {
        val x0 = r.nextFloat(); val y0 = r.nextFloat(); val speed = 0.03f + r.nextFloat() * 0.05f
        val y = (y0 + t * speed) % 1f
        drawCircle(Color.White.copy(alpha = 0.85f), h * (0.004f + r.nextFloat() * 0.009f), Offset((x0 + sin(t * 0.6f + it) * 0.01f) * w, y * h))
    }
}

private fun DrawScope.desert(t: Float) {
    val w = size.width; val h = size.height
    sky(Color(0xFFD9482B), Color(0xFFF59A3E), Color(0xFFFFD98C))
    drawCircle(Color(0xFFFFF0B8), h * 0.2f, Offset(w * 0.68f, h * 0.38f))
    // Domes on the horizon.
    val far = Color(0xFFA9462D)
    listOf(0.10f to 0.9f, 0.19f to 1.25f, 0.28f to 0.9f).forEach { (x, k) ->
        val r = h * 0.055f * k; val base = h * 0.64f
        drawRect(far, Offset(w * x - r, base - r * 1.6f), Size(r * 2, r * 1.6f + h * 0.06f))
        drawCircle(far, r, Offset(w * x, base - r * 1.6f)); drawLine(far, Offset(w * x, base - r * 3.4f), Offset(w * x, base - r * 2f), h * 0.01f)
    }
    waves(h * 0.66f, h * 0.05f, w * 0.9f, 0.1f, Color(0xFFD9803A))
    waves(h * 0.76f, h * 0.06f, w * 0.75f, 0.55f, Color(0xFFB85A2A))
    waves(h * 0.90f, h * 0.05f, w * 0.95f, 0.85f, Color(0xFF7E351D))
    // A kite, the way Jaipur's sky has them.
    val k = Offset(w * 0.45f + sin(t * 0.8f) * w * 0.02f, h * 0.24f + sin(t * 1.3f) * h * 0.03f); val s = h * 0.06f
    drawLine(Color.White.copy(alpha = 0.7f), k, Offset(w * 0.33f, h * 0.68f), h * 0.005f)
    drawPath(Path().apply { moveTo(k.x, k.y - s); lineTo(k.x + s, k.y); lineTo(k.x, k.y + s); lineTo(k.x - s, k.y); close() }, Color(0xFF7A1FA2))
}

private fun DrawScope.city(t: Float, seed: Int) {
    val w = size.width; val h = size.height
    sky(Color(0xFF0D1440), Color(0xFF3B2A7A), Color(0xFFD0587E))
    drawCircle(Color(0xFFFFF3D1), h * 0.1f, Offset(w * 0.64f, h * 0.26f))
    drawCircle(Color(0xFF1D1C52), h * 0.085f, Offset(w * 0.64f + h * 0.05f, h * 0.24f))
    fun row(base: Int, count: Int, low: Float, high: Float, color: Color, lit: Color) {
        val r = Random(seed + base); val each = w / count
        repeat(count) { i ->
            val tall = h * (low + r.nextFloat() * (high - low)); val left = i * each
            drawRect(color, Offset(left, h - tall), Size(each * 0.94f, tall))
            if (r.nextInt(4) == 0) drawLine(color, Offset(left + each * 0.47f, h - tall - h * 0.09f), Offset(left + each * 0.47f, h - tall), h * 0.01f)
            val cell = h * 0.05f; var y = h - tall + cell * 0.7f
            while (y < h * 0.95f) {
                var x = left + cell * 0.5f
                while (x < left + each * 0.94f - cell * 0.6f) {
                    val on = r.nextFloat(); val blink = on in 0.40f..0.46f && sin(t + on * 90) > 0f
                    if (on < 0.40f || blink) drawRect(lit, Offset(x, y), Size(cell * 0.38f, cell * 0.5f))
                    x += cell * 0.8f
                }
                y += cell
            }
        }
    }
    row(1, 9, 0.38f, 0.66f, Color(0xFF2A2360), Color(0xFFFFC46B).copy(alpha = 0.45f))
    row(2, 7, 0.22f, 0.46f, Color(0xFF120F35), Color(0xFFFFD98C))
}

private fun DrawScope.oldTown(t: Float) {
    val w = size.width; val h = size.height
    sky(Color(0xFF2A1454), Color(0xFFA83A5B), Color(0xFFFF9D4D), Color(0xFFFFCB73))
    drawCircle(Color(0xFFFFE6A8), h * 0.17f, Offset(w * 0.60f, h * 0.44f))
    birds(t, h * 0.22f, Color(0xFF3A1236))
    // A tower: tiers that narrow to a pot and a flag.
    fun tower(x: Float, tall: Float, wide: Float, color: Color) {
        val base = h * 0.70f; val tiers = 6
        repeat(tiers) { i ->
            val f = 1f - i * 0.135f; val top = base - tall * (i + 1) / tiers
            drawRoundRect(color, Offset(x - wide * f / 2, top), Size(wide * f, tall / tiers + 1f), CornerRadius(h * 0.012f))
            drawRect(color, Offset(x - wide * (f + 0.05f) / 2, top + tall / tiers * 0.72f), Size(wide * (f + 0.05f), tall / tiers * 0.28f))
        }
        val tip = base - tall
        drawCircle(color, wide * 0.10f, Offset(x, tip - wide * 0.05f))
        drawLine(color, Offset(x, tip), Offset(x, tip - h * 0.12f), h * 0.009f)
        val fly = sin(t * 3f + x) * h * 0.012f
        drawPath(Path().apply { moveTo(x, tip - h * 0.12f); lineTo(x + h * 0.09f, tip - h * 0.095f + fly); lineTo(x, tip - h * 0.065f); close() }, Color(0xFFFF7A2F))
    }
    val far = Color(0xFF7A2B52); val near = Color(0xFF3B1238)
    tower(w * 0.40f, h * 0.30f, h * 0.24f, far); tower(w * 0.80f, h * 0.34f, h * 0.26f, far)
    tower(w * 0.16f, h * 0.46f, h * 0.36f, near); tower(w * 0.95f, h * 0.42f, h * 0.34f, near)
    // Steps down to the river, and lamps set afloat.
    repeat(4) { i -> drawRect(if (i % 2 == 0) Color(0xFF52204A) else near, Offset(0f, h * (0.70f + i * 0.03f)), Size(w, h * 0.03f)) }
    waves(h * 0.83f, h * 0.008f, w * 0.3f, t * 0.06f, Color(0xFF2B1846))
    repeat(7) { i ->
        val x = ((0.05f + i * 0.15f + t * 0.008f) % 1f) * w; val y = h * (0.87f + (i % 3) * 0.04f)
        val glow = 0.75f + sin(t * 4 + i * 2f) * 0.25f
        drawCircle(Color(0xFFFFB84D).copy(alpha = 0.30f * glow), h * 0.045f, Offset(x, y)); drawCircle(Color(0xFFFFE6A8), h * 0.012f, Offset(x, y))
    }
}

private fun DrawScope.road(t: Float, seed: Int) {
    val w = size.width; val h = size.height
    val hue = seed.mod(360).toFloat()
    sky(Color.hsl(hue, 0.55f, 0.32f), Color.hsl((hue + 30f) % 360f, 0.65f, 0.55f), Color.hsl((hue + 55f) % 360f, 0.8f, 0.76f))
    drawCircle(Color.White.copy(alpha = 0.75f), h * 0.12f, Offset(w * 0.66f, h * 0.36f))
    waves(h * 0.60f, h * 0.06f, w * 0.55f, (seed and 0xff) / 255f, Color.hsl(hue, 0.4f, 0.34f))
    drawRect(Color.hsl(hue, 0.42f, 0.22f), Offset(0f, h * 0.66f), Size(w, h * 0.34f))
    val far = Offset(w * 0.5f, h * 0.64f)
    drawPath(Path().apply { moveTo(far.x - w * 0.012f, far.y); lineTo(far.x + w * 0.012f, far.y); lineTo(w * 0.80f, h); lineTo(w * 0.20f, h); close() }, Color(0xFF23262E))
    repeat(6) { i ->
        val f = ((i / 6f) + t * 0.12f) % 1f; val near = f * f
        val y = far.y + (h - far.y) * near
        drawRect(Color(0xFFFFD75E), Offset(w * 0.5f - w * 0.008f * near - 1f, y), Size(w * 0.016f * near + 2f, h * 0.07f * near))
    }
}

/** "15 days to go", "Day 2 of 5", "Done". */
internal fun tripMoment(start: LocalDate?, end: LocalDate?, today: LocalDate = LocalDate.now()): String? {
    if (start == null) return null
    val until = start.toEpochDay() - today.toEpochDay()
    return when {
        until > 1L -> "$until days to go"
        until == 1L -> "Tomorrow!"
        end == null -> if (until == 0L) "It's today" else null
        !end.isBefore(today) -> "Day ${1 - until} of ${end.toEpochDay() - start.toEpochDay() + 1}"
        else -> "What a trip"
    }
}

/** The top of a trip's page: its scene, how long to go, and a boarding pass underneath. */
@Composable
internal fun TripHero(trip: TripSummary) {
    val start = trip.startDate?.toJavaLocalDate()
    val end = trip.endDate?.toJavaLocalDate()
    val fmt = DateTimeFormatter.ofPattern("d MMM")
    val page = MaterialTheme.colorScheme.background
    val line = MaterialTheme.colorScheme.outlineVariant
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column {
            Box(Modifier.fillMaxWidth().height(152.dp)) {
                TripScene(trip.tripName, trip.tripEntity.notes, Modifier.matchParentSize(), moving = true)
                if (end != null && end.isBefore(LocalDate.now())) Stamp(Modifier.align(Alignment.TopEnd).padding(16.dp))
                Text(
                    tripMoment(start, end) ?: trip.tripName,
                    style = MaterialTheme.typography.headlineMedium, color = Color.White,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                )
            }
            // The tear between the picture and the stub.
            Canvas(Modifier.fillMaxWidth().height(16.dp)) {
                val r = size.height / 2
                drawCircle(page, r, Offset(0f, r)); drawCircle(page, r, Offset(size.width, r))
                drawLine(line, Offset(r * 2, r), Offset(size.width - r * 2, r), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stub("Leaving", start?.format(fmt) ?: "Any day", Modifier.weight(1f))
                Stub("Back", end?.format(fmt) ?: "Open", Modifier.weight(1f))
                Stub("People", "${trip.members.count { !it.equals("You", ignoreCase = true) } + 1}", Modifier.weight(0.7f))
            }
        }
    }
}

@Composable
private fun Stub(label: String, value: String, modifier: Modifier) = Column(modifier) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Pressed on once you're home. */
@Composable
internal fun Stamp(modifier: Modifier = Modifier) {
    Box(modifier) {
        Text(
            "BEEN THERE",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White,
            modifier = Modifier
                .padding(4.dp)
                .rotate(-9f)
                .clip(RoundedCornerShape(8.dp)).background(Color(0xFFC62828)).padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
internal fun TripAwardsCard(awards: List<TripAward>, currency: String, masked: Boolean, onBiggest: () -> Unit = {}) {
    if (awards.isEmpty()) return
    val shades = listOf(Color(0xFFFFC928) to Color(0xFF2B2000), Color(0xFFFF7A59) to Color(0xFF330A00), Color(0xFF7FD8BE) to Color(0xFF00281D), Color(0xFFB9A2FF) to Color(0xFF1B0A4A), Color(0xFFFF9FC6) to Color(0xFF3A0520))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Trip awards, for the whole group", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
        awards.chunked(2).forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Max)) {
                pair.forEachIndexed { i, award ->
                    val (bg, ink) = shades[(row * 2 + i) % shades.size]
                    Surface(onClick = onBiggest, enabled = award.isBiggest, shape = RoundedCornerShape(16.dp), color = bg, contentColor = ink, modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(award.title, style = MaterialTheme.typography.labelLarge)
                            Text(award.winner, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            award.amountMinor?.let { Text(MoneyFormat.format(it, currency, masked = masked), style = MaterialTheme.typography.titleSmall) }
                        }
                    }
                }
            }
        }
    }
}
