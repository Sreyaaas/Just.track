package com.justtrack.app.ui.wishlist

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import com.justtrack.app.ui.theme.LocalHapticsEnabled
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long the tag winds up before it pops. The ticks of [Buzz.windUp] are timed to end here. */
private const val WIND_UP = 900

/**
 * Getting what was wanted. The wish's own tag winds up, then pops: its paper floods the screen, it's stamped,
 * and everything goes flying. A tap anywhere pops again. A slip of the finger is undone here too, before anything is logged.
 */
@Composable
internal fun Bought(
    item: WishlistItemEntity, onAdd: () -> Unit, onUndo: () -> Unit, onDismiss: () -> Unit,
    already: TransactionDetailRow?, onLink: (TransactionDetailRow) -> Unit, onPick: () -> Unit,
) {
    val moving = LocalAnimationsEnabled.current
    val buzzing = LocalHapticsEnabled.current
    val context = LocalContext.current
    val buzz = remember { Buzz(context).takeIf { buzzing } }
    val paper = paperOf(item)
    // The page is the deep end of the paper's colour, so the tag itself still stands out on it.
    val page = lerp(paper, Color.White, 0.42f)
    val waited = today() - item.createdAtEpochDay

    val strain = remember { Animatable(0f) }
    val flood = remember { Animatable(if (moving) 0f else 1f) }
    val tag = remember { Animatable(if (moving) 0.8f else 1f) }
    val stamp = remember { Animatable(if (moving) 0f else 1f) }
    val below = remember { Animatable(if (moving) 0f else 1f) }
    var middle by remember { mutableStateOf(Offset.Unspecified) }
    val pops = remember { mutableStateListOf<Pop>() }
    var clock by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()

    if (moving) {
        LaunchedEffect(Unit) {
            val start = withFrameNanos { it }
            while (true) withFrameNanos { now ->
                clock = (now - start) / 1e9f
                pops.removeAll { clock - it.at > Pop.LASTS }
            }
        }
        LaunchedEffect(Unit) {
            buzz?.windUp()
            launch { tag.animateTo(1f, spring(0.7f, 300f)) }
            strain.animateTo(1f, tween(WIND_UP, easing = FastOutSlowInEasing))
            buzz?.pop()
            if (middle != Offset.Unspecified) pops += Pop(middle, clock, 190)
            launch { strain.snapTo(0f); tag.snapTo(1.22f); tag.animateTo(1f, spring(0.38f, 260f)) }
            launch { flood.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
            launch { below.animateTo(1f, tween(420, delayMillis = 420)) }
            delay(240)
            stamp.animateTo(1f, tween(170))
            buzz?.stamp()
        }
    } else LaunchedEffect(Unit) { buzz?.stamp() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier.fillMaxSize().pointerInput(moving) {
                detectTapGestures { at ->
                    if (!moving || flood.value < 1f || pops.size > 3) return@detectTapGestures
                    pops += Pop(at, clock, 60)
                    buzz?.little()
                    scope.launch { tag.snapTo(1.06f); tag.animateTo(1f, spring(0.4f, 320f)) }
                }
            },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val at = if (middle == Offset.Unspecified) center else middle
                val far = hypot(size.width, size.height)
                drawRect(Color.Black.copy(alpha = 0.55f * (1f - flood.value)))
                if (flood.value > 0f) {
                    drawCircle(paper, far * (flood.value * 1.25f).coerceAtMost(1f), at)
                    drawCircle(page, far * flood.value, at)
                }
                // Behind the tag: the sparks of each pop.
                pops.forEach { sparks(it, clock - it.at) }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
                modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
            ) {
                Box(
                    contentAlignment = Alignment.TopEnd,
                    modifier = Modifier.fillMaxWidth()
                        .onGloballyPositioned { if (middle == Offset.Unspecified) middle = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f) }
                        .graphicsLayer {
                            // Quivers harder the closer it gets.
                            val s = strain.value
                            rotationZ = -3f + s * s * 3.2f * sin(clock * 70f)
                            translationX = s * s * 3.dp.toPx() * sin(clock * 93f)
                            val scale = tag.value * (1f - 0.10f * s)
                            scaleX = scale; scaleY = scale
                        },
                ) {
                    Surface(shape = TagShape, color = paper, contentColor = TagInk, shadowElevation = 10.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(start = 44.dp, end = 28.dp, top = 38.dp, bottom = 34.dp)) {
                            ShopBadge(item.storeName, item.url, size = 52.dp)
                            Text(item.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            Text(MoneyFormat.format(item.priceMinor, item.currency, masked = LocalPrivacyBlur.current), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp), color = TagInk, contentColor = paper,
                        modifier = Modifier.padding(end = 6.dp).graphicsLayer {
                            val s = stamp.value
                            alpha = (s * 2f).coerceAtMost(1f)
                            rotationZ = 9f
                            scaleX = 2.6f - 1.6f * s; scaleY = scaleX
                            translationY = -14.dp.toPx()
                        },
                    ) { Text("Mine!", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = below.value; translationY = (1f - below.value) * 40.dp.toPx() },
                ) {
                    val dark = ButtonDefaults.buttonColors(containerColor = TagInk, contentColor = Color.White)
                    val plain = ButtonDefaults.textButtonColors(contentColor = TagInk)
                    // Nothing can be pressed before it can be seen.
                    val ready = below.value > 0.5f
                    Text(
                        if (waited >= 2) "$waited days of wanting it, and it's yours" else "Wanted it, got it",
                        style = MaterialTheme.typography.bodyLarge, color = TagInk, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 10.dp),
                    )
                    if (already != null) {
                        Text("Was it this payment?", style = MaterialTheme.typography.titleSmall, color = TagInk)
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                            PaymentRow(already, if (already.currency.equals(item.currency, ignoreCase = true)) priceMoved(item.priceMinor, already.amountMinor, already.currency) else null, cheaper = already.amountMinor < item.priceMinor) { if (ready) onLink(already) }
                        }
                        Button(onClick = { onLink(already) }, enabled = ready, colors = dark, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) { Text("Yes, link it", modifier = Modifier.padding(vertical = 6.dp)) }
                        TextButton(onClick = onAdd, enabled = ready, colors = plain) { Text("No, add a new expense") }
                    } else Button(onClick = onAdd, enabled = ready, colors = dark, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("Add ${MoneyFormat.format(item.priceMinor, item.currency, masked = LocalPrivacyBlur.current)} to expenses", modifier = Modifier.padding(vertical = 6.dp))
                    }
                    TextButton(onClick = onPick, enabled = ready, colors = plain) { Text(if (already == null) "I already logged it" else "It was another payment") }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = onUndo, enabled = ready, colors = plain) { Text("Undo") }
                        TextButton(onClick = onDismiss, enabled = ready, colors = plain) { Text("Not now") }
                    }
                }
            }
            // In front of everything: the paper that's flying.
            if (moving) Canvas(Modifier.fillMaxSize()) { pops.forEach { p -> p.bits.forEach { bit(it, p.from, clock - p.at) } } }
        }
    }
}

/** One burst. Where each bit is follows from the time alone, so nothing is stepped or stored per frame. */
private class Pop(val from: Offset, val at: Float, count: Int) {
    val bits = Random(from.hashCode() + at.toBits()).let { r -> List(count) { Bit(r) } }

    companion object { const val LASTS = 5f }
}

private class Bit(r: Random) {
    val kind = r.nextInt(10)
    val color = inks[r.nextInt(inks.size)]
    // Mostly up and out, like a party popper; a few go down.
    val angle = (-PI / 2 + (r.nextFloat() + r.nextFloat() - 1f) * PI * 0.95).toFloat()
    val speed = 500f + 1900f * r.nextFloat()
    val drag = 1.9f + 1.5f * r.nextFloat()
    /** What it settles to on the way down: paper floats. */
    val fall = 130f + 190f * r.nextFloat()
    val sway = 10f + 26f * r.nextFloat()
    val swing = 2f + 3f * r.nextFloat()
    val turn = (r.nextFloat() - 0.5f) * 500f
    val flip = 5f + 9f * r.nextFloat()
    val phase = r.nextFloat() * 6.28f
    /** Nearer ones are bigger. */
    val size = 8f + 12f * r.nextFloat() * r.nextFloat()

    companion object {
        val inks = listOf(0xFFFF3D7F, 0xFF6C3BFF, 0xFF1477FF, 0xFF00A878, 0xFFFF7A00, 0xFFFFC400, 0xFFFFFFFF, 0xFF1B1426).map(::Color)
        val heart = Path().apply {
            moveTo(0f, 0.9f)
            cubicTo(-1.5f, -0.2f, -0.8f, -1.2f, 0f, -0.45f)
            cubicTo(0.8f, -1.2f, 1.5f, -0.2f, 0f, 0.9f)
            close()
        }
    }
}

private fun DrawScope.bit(b: Bit, from: Offset, t: Float) {
    if (t < 0f) return
    val dp = density
    val eased = (1f - exp(-b.drag * t)) / b.drag
    val x = from.x + (cos(b.angle) * b.speed * eased + b.sway * sin(b.swing * t + b.phase) * t.coerceAtMost(1f)) * dp
    val y = from.y + (sin(b.angle) * b.speed * eased + b.fall * (t - eased)) * dp
    if (y > size.height + 40 * dp || x < -40 * dp || x > size.width + 40 * dp) return
    val fade = ((Pop.LASTS - t) / 0.8f).coerceIn(0f, 1f)
    val face = cos(b.flip * t + b.phase)
    // The back of the paper is in shade, which is what makes it look like it's tumbling.
    val color = (if (face < 0f) lerp(b.color, Color.Black, 0.22f) else b.color).copy(alpha = fade)
    val s = b.size * dp
    withTransform({
        translate(x, y)
        rotate(b.turn * t + b.phase * 57f, Offset.Zero)
        if (b.kind < 9) scale(1f, face.let { if (it in -0.12f..0.12f) 0.12f else it }, Offset.Zero)
    }) {
        when (b.kind) {
            0, 1, 2, 3 -> drawRoundRect(color, Offset(-s * 0.5f, -s * 0.8f), Size(s, s * 1.6f), CornerRadius(1.5f * dp))
            4, 5 -> drawCircle(color, s * 0.55f, Offset.Zero)
            6 -> withTransform({ scale(s * 0.85f, s * 0.85f, Offset.Zero) }) { drawPath(Bit.heart, color) }
            7, 8 -> withTransform({ scale(s * 0.022f, s * 0.022f, Offset.Zero) }) {
                // A little price tag.
                drawPath(Path().apply { moveTo(-30f, 0f); lineTo(-12f, -24f); lineTo(44f, -24f); lineTo(44f, 24f); lineTo(-12f, 24f); close() }, color)
                drawCircle(Color.Black.copy(alpha = 0.35f * fade), 6f, Offset(-10f, 0f))
            }
            else -> {
                // A streamer that ripples as it comes down.
                val ribbon = Path()
                for (i in 0..14) {
                    val px = (i - 7) * s * 0.42f
                    val py = sin(i * 0.95f + t * 9f + b.phase) * s * 0.55f
                    if (i == 0) ribbon.moveTo(px, py) else ribbon.lineTo(px, py)
                }
                drawPath(ribbon, b.color.copy(alpha = fade), style = Stroke(3.2f * dp, cap = StrokeCap.Round))
            }
        }
    }
}

/** The crack of the pop: a ring that thins out as it grows, and short lines shooting away. */
private fun DrawScope.sparks(p: Pop, t: Float) {
    if (t !in 0f..0.7f) return
    val k = 1f - (1f - t / 0.7f).let { it * it * it }
    val big = if (p.bits.size > 100) 1f else 0.45f
    val r = 330 * density * big * k
    drawCircle(Color.White.copy(alpha = 1f - k), r, p.from, style = Stroke(26 * density * big * (1f - k) + 1f))
    repeat(18) { i ->
        val a = i / 18f * 2 * PI.toFloat() + 0.1f
        val way = Offset(cos(a), sin(a))
        val far = r * (if (i % 2 == 0) 1.12f else 0.92f)
        drawLine(TagInk.copy(alpha = 1f - k), p.from + way * (far * (0.72f + 0.26f * k)), p.from + way * far, 5 * density * big, StrokeCap.Round)
    }
}

/** What the pop feels like: ticks that come quicker and stronger, then a thump. */
private class Buzz(context: Context) {
    private val motor: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
    }.getOrNull()?.takeIf { it.hasVibrator() }

    /** Phones with a good motor play crisp ready-made ticks; the rest get very short buzzes at the same moments. */
    private val crisp = Build.VERSION.SDK_INT >= 30 && motor?.areAllPrimitivesSupported(
        VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_CLICK,
    ) == true

    private fun play(effect: () -> VibrationEffect) { runCatching { motor?.vibrate(effect()) } }

    fun windUp() = play {
        if (Build.VERSION.SDK_INT >= 30 && crisp) VibrationEffect.startComposition().apply {
            GAPS.forEachIndexed { i, gap -> addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.25f + 0.65f * i / GAPS.lastIndex, (gap - TICK).coerceAtLeast(0)) }
        }.compose()
        else VibrationEffect.createWaveform(
            GAPS.flatMap { listOf((it - TICK).toLong(), TICK.toLong()) }.toLongArray(),
            GAPS.indices.flatMap { listOf(0, 40 + 130 * it / GAPS.lastIndex) }.toIntArray(), -1,
        )
    }

    /** The bang, then a patter that dies away as the paper scatters. */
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

    private companion object {
        /** From each tick to the next, in milliseconds; they add up to just under [WIND_UP]. */
        val GAPS = listOf(20, 140, 125, 110, 95, 85, 75, 65, 55, 50, 45)
        const val TICK = 12
    }
}
