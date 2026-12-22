package com.justtrack.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.justtrack.app.R
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.toBitmap

// The parts every widget but the original is built from. They use the original's card, tile and text
// colours, so any of them looks right next to it on a home screen.

/** Room that lines of text adding up to [sp] need, at the phone's text size. */
internal fun textHeight(context: Context, sp: Int): Dp = (sp * 1.35f * context.resources.configuration.fontScale).dp

internal class WidgetInk(
    val card: ColorProvider,
    val tile: ColorProvider,
    val text: ColorProvider,
    val muted: ColorProvider,
    val accent: ColorProvider,
    val over: ColorProvider,
    val track: ColorProvider,
    /** The accent as a wash, quiet enough to put words on. */
    val soft: ColorProvider,
    val softOver: ColorProvider,
    /** Days still to come. */
    val ahead: ColorProvider,
    val spend: ColorProvider,
    val receive: ColorProvider,
    private val pair: (Color, Color) -> ColorProvider,
) {
    /** A hint of [c] on the card. Mixed here, not see-through: Android below 12 would let white shine through. */
    fun wash(c: Color): ColorProvider = pair(lerp(Color.White, c, 0.16f), lerp(Color(0xFF181C20), c, 0.26f))

    /** [c] for an icon on its own [wash], lighter in the dark. */
    fun mark(c: Color): ColorProvider = pair(c, lerp(c, Color.White, 0.35f))

    /** The metro's board: dark either way. */
    val board: ColorProvider = pair(Color(0xFF14171B), Color(0xFF2A3038))
}

@Composable
internal fun widgetInk(style: WidgetStyle): WidgetInk {
    val base = resolveWidgetColors(style)
    val alwaysDark = style == WidgetStyle.DARK_AMOLED
    fun pair(day: Long, night: Long) =
        if (alwaysDark) ColorProvider(Color(night)) else DayNightColorProvider(day = Color(day), night = Color(night))
    return WidgetInk(
        card = base.cardBg,
        tile = base.pillBg,
        text = base.textPrimary,
        muted = base.textMuted,
        accent = pair(0xFF1F8A5B, 0xFF66D99F),
        over = pair(0xFFC93F3F, 0xFFFF8A80),
        track = if (style == WidgetStyle.TINTED) pair(0xFFB4DFCD, 0xFF2C5C4A) else pair(0xFFDDE4E1, 0xFF333B42),
        soft = if (style == WidgetStyle.TINTED) pair(0xFFB4E3CF, 0xFF26553F) else pair(0xFFD9F1E5, 0xFF1D4031),
        ahead = pair(0xFF97D6B6, 0xFF34755A),
        softOver = pair(0xFFFBDDDA, 0xFF532B2B),
        spend = base.expenseColor,
        receive = base.incomeColor,
        pair = { day, night -> if (alwaysDark) ColorProvider(night) else DayNightColorProvider(day = day, night = night) },
    )
}

/** At the smallest size a button would leave no room for the number, so the number wins. */
internal val TINY = 150.dp

/** The card every widget sits on; tapping anywhere that isn't a button opens [onClick]. */
internal fun cardModifier(ink: WidgetInk, onClick: android.content.Intent, horizontal: Dp = 16.dp, vertical: Dp = 12.dp): GlanceModifier =
    GlanceModifier
        .fillMaxSize()
        .roundedBg(ink.card, 22.dp)
        .clickable(actionStartActivity(onClick))
        .padding(horizontal = horizontal, vertical = vertical)

@Composable
internal fun WidgetText(
    text: String,
    color: ColorProvider,
    size: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    modifier: GlanceModifier = GlanceModifier,
    maxLines: Int = 1,
) {
    Text(text = text, style = TextStyle(color = color, fontSize = size, fontWeight = weight), maxLines = maxLines, modifier = modifier)
}

/** The same red − and green + as in the app and the original widget. */
@Composable
internal fun AddButton(context: Context, ink: WidgetInk, type: TransactionType, size: Dp = 40.dp, tripName: String? = null) {
    val spending = type == TransactionType.EXPENSE
    Box(
        modifier = GlanceModifier
            .size(size)
            .discBg(if (spending) ink.spend else ink.receive, size)
            .clickable(actionStartActivity(entryIntent(context, type, tripName = tripName))),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(if (spending) R.drawable.ic_widget_minus else R.drawable.ic_widget_add),
            contentDescription = if (spending) "Add expense" else "Add income",
            modifier = GlanceModifier.size(size * 0.54f),
        )
    }
}

/** Like roundedBg, but round at any size on Android below 12 too. */
private fun GlanceModifier.discBg(color: ColorProvider, size: Dp): GlanceModifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        background(color).cornerRadius(size / 2)
    } else {
        background(ImageProvider(R.drawable.widget_shape_circle), colorFilter = ColorFilter.tint(color))
    }

/** A white icon on its colour. */
@Composable
internal fun IconDisc(context: Context, icon: ImageVector, color: ColorProvider, size: Dp) {
    Box(
        modifier = GlanceModifier.size(size).discBg(color, size),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(icon.toBitmap(context.px(size * 0.55f))),
            contentDescription = null,
            modifier = GlanceModifier.size(size * 0.55f),
        )
    }
}

/** Budget ring: how much of it is gone. Whatever goes in the middle is drawn by [content]. */
@Composable
internal fun Ring(
    context: Context, fraction: Float, fill: ColorProvider, track: ColorProvider, size: Dp, stroke: Dp, describe: String,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = GlanceModifier.size(size).semantics { contentDescription = describe },
        contentAlignment = Alignment.Center,
    ) {
        val px = context.px(size)
        val width = context.px(stroke).toFloat()
        Tinted(arc(px, width, 1f), track, GlanceModifier.size(size))
        if (fraction > 0f) Tinted(arc(px, width, fraction.coerceIn(0.02f, 1f)), fill, GlanceModifier.size(size))
        content()
    }
}

/** [marker] is where today falls, so being ahead of or behind the month shows at a glance. */
@Composable
internal fun Meter(
    context: Context, fraction: Float, fill: ColorProvider, track: ColorProvider, width: Dp, thickness: Dp = 10.dp,
    marker: Float? = null, markerColor: ColorProvider = fill, describe: String,
) {
    val tall = if (marker == null) thickness else thickness + 8.dp
    val w = context.px(width).coerceAtLeast(1)
    val h = context.px(tall)
    val thick = context.px(thickness).toFloat()
    val whole = GlanceModifier.width(width).height(tall)
    Box(modifier = whole.semantics { contentDescription = describe }, contentAlignment = Alignment.CenterStart) {
        Tinted(bar(w, h, thick, 1f), track, whole)
        if (fraction > 0f) Tinted(bar(w, h, thick, fraction.coerceIn(0f, 1f)), fill, whole)
        if (marker != null) Tinted(tick(w, h, context.px(2.5.dp).toFloat(), marker), markerColor, whole)
    }
}

/**
 * The whole card as a gauge: it fills from the left up to [fraction], behind everything else.
 * [marker] is where today falls, as a notch at the bottom edge.
 */
@Composable
internal fun CardFill(context: Context, fraction: Float, fill: ColorProvider, width: Dp, height: Dp, describe: String, marker: Float? = null, markerColor: ColorProvider = fill) {
    // Big widgets are drawn a little coarser: what a widget may send to the launcher is limited.
    val fine = minOf(1f, kotlin.math.sqrt(500_000f / (context.px(width).toFloat() * context.px(height)).coerceAtLeast(1f)))
    val w = (context.px(width) * fine).toInt().coerceAtLeast(1)
    val h = (context.px(height) * fine).toInt().coerceAtLeast(1)
    val dp = context.resources.displayMetrics.density * fine
    val whole = GlanceModifier.fillMaxSize()
    Box(modifier = whole.semantics { contentDescription = describe }) {
        if (fraction > 0f) Tinted(canvasOf(w, h) { paint ->
            clipPath(android.graphics.Path().apply { addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 22 * dp, 22 * dp, android.graphics.Path.Direction.CW) })
            val end = w * fraction.coerceIn(0.03f, 1f)
            val round = if (fraction >= 1f) 0f else 10 * dp
            drawRoundRect(-round, 0f, end, h.toFloat(), round, round, paint)
        }, fill, whole)
        if (marker != null) Tinted(canvasOf(w, h) { paint ->
            val x = (w * marker).coerceIn(24 * dp, w - 24 * dp)
            drawRoundRect(x - 1.25f * dp, h - 9 * dp, x + 1.25f * dp, h + 4 * dp, 1.25f * dp, 1.25f * dp, paint)
        }, markerColor, whole)
    }
}

/** A dot for every day of the month: gone, today, still to come. */
@Composable
internal fun MonthDots(context: Context, today: Int, days: Int, gone: ColorProvider, now: ColorProvider, ahead: ColorProvider, width: Dp, height: Dp, perRow: Int, describe: String) {
    val size = GlanceModifier.width(width).height(height)
    fun dots(which: (Int) -> Boolean) = canvasOf(context.px(width), context.px(height)) { paint ->
        val rows = (days + perRow - 1) / perRow
        val slotX = this.width.toFloat() / perRow
        val slotY = this.height.toFloat() / rows
        val r = minOf(slotX, slotY) * 0.32f
        for (d in 1..days) if (which(d)) drawCircle(slotX * ((d - 1) % perRow) + slotX / 2, slotY * ((d - 1) / perRow) + slotY / 2, if (d == today) minOf(minOf(slotX, slotY) * 0.5f, r * 1.5f) else r, paint)
    }
    Box(modifier = size.semantics { contentDescription = describe }) {
        Tinted(dots { it < today }, gone, size)
        Tinted(dots { it > today }, ahead, size)
        Tinted(dots { it == today }, now, size)
    }
}

/** An icon in one colour, on nothing. */
@Composable
internal fun PlainIcon(context: Context, icon: ImageVector, color: ColorProvider, size: Dp) =
    Tinted(icon.toBitmap(context.px(size)), color, GlanceModifier.size(size))

/** An empty circle to tick. */
@Composable
internal fun OpenCircle(context: Context, color: ColorProvider, size: Dp) =
    Tinted(arc(context.px(size), context.px(2.dp).toFloat(), 1f), color, GlanceModifier.size(size))

/** The end of a ticket: its left edge filled with colour, with half circles bitten out along the tear. */
@Composable
internal fun TicketStub(context: Context, color: ColorProvider, width: Dp, height: Dp, modifier: GlanceModifier = GlanceModifier) {
    val dp = context.resources.displayMetrics.density
    Tinted(canvasOf(context.px(width), context.px(height)) { paint ->
        val w = this.width.toFloat(); val h = this.height.toFloat()
        val shape = android.graphics.Path().apply { addRoundRect(RectF(0f, 0f, w + 40 * dp, h), 22 * dp, 22 * dp, android.graphics.Path.Direction.CW) }
        val bites = android.graphics.Path().apply {
            val n = (h / (11 * dp)).toInt().coerceAtLeast(3)
            for (i in 0 until n) addCircle(w, h * (i + 0.5f) / n, 3 * dp, android.graphics.Path.Direction.CW)
        }
        shape.op(bites, android.graphics.Path.Op.DIFFERENCE)
        drawPath(shape, paint)
    }, color, modifier.width(width).height(height))
}

/** The last days side by side, with today picked out. */
@Composable
internal fun DayBars(
    context: Context, amounts: List<Long>, today: ColorProvider, others: ColorProvider, empty: ColorProvider, width: Dp, height: Dp,
) {
    val w = context.px(width)
    val h = context.px(height)
    val size = GlanceModifier.width(width).height(height)
    Box(modifier = size) {
        Tinted(tubes(w, h, amounts.size), empty, size)
        Tinted(bars(w, h, amounts) { it < amounts.lastIndex }, others, size)
        Tinted(bars(w, h, amounts) { it == amounts.lastIndex }, today, size)
    }
}

@Composable
internal fun Tinted(bitmap: Bitmap, color: ColorProvider, modifier: GlanceModifier) {
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        colorFilter = ColorFilter.tint(color),
        modifier = modifier,
    )
}

internal fun Context.px(size: Dp): Int = (size.value * resources.displayMetrics.density).toInt().coerceAtLeast(1)

private fun canvasOf(width: Int, height: Int, draw: Canvas.(Paint) -> Unit): Bitmap =
    Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
        Canvas(it).draw(Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    }

private fun arc(size: Int, stroke: Float, fraction: Float) = canvasOf(size, size) { paint ->
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = stroke
    paint.strokeCap = Paint.Cap.ROUND
    val inset = stroke / 2f
    drawArc(RectF(inset, inset, size - inset, size - inset), -90f, 360f * fraction, false, paint)
}

private fun bar(width: Int, height: Int, thick: Float, fraction: Float) = canvasOf(width, height) { paint ->
    val top = (height - thick) / 2f
    val end = (width * fraction).coerceAtLeast(thick)
    drawRoundRect(0f, top, end, top + thick, thick / 2f, thick / 2f, paint)
}

private fun tick(width: Int, height: Int, thick: Float, at: Float) = canvasOf(width, height) { paint ->
    val x = (width * at.coerceIn(0f, 1f) - thick / 2f).coerceIn(0f, width - thick)
    drawRoundRect(x, 0f, x + thick, height.toFloat(), thick / 2f, thick / 2f, paint)
}

private fun tubeWidth(slot: Float, height: Int) = minOf(slot * 0.62f, height * 0.42f)

/** What the days are poured into, so a day with nothing spent still shows. */
private fun tubes(width: Int, height: Int, count: Int) = canvasOf(width, height) { paint ->
    val slot = width / count.coerceAtLeast(1).toFloat()
    val thick = tubeWidth(slot, height)
    repeat(count) { i ->
        val left = slot * i + (slot - thick) / 2f
        drawRoundRect(left, 0f, left + thick, height.toFloat(), thick / 2f, thick / 2f, paint)
    }
}

private fun bars(width: Int, height: Int, amounts: List<Long>, include: (Int) -> Boolean) = canvasOf(width, height) { paint ->
    if (amounts.isEmpty()) return@canvasOf
    val most = amounts.max().coerceAtLeast(1L)
    val slot = width / amounts.size.toFloat()
    val thick = tubeWidth(slot, height)
    amounts.forEachIndexed { i, amount ->
        if (!include(i)) return@forEachIndexed
        val tall = (height * (amount.toFloat() / most)).coerceAtLeast(if (amount > 0L) thick else 0f)
        if (tall <= 0f) return@forEachIndexed
        val round = minOf(thick, tall) / 2f
        val left = slot * i + (slot - thick) / 2f
        drawRoundRect(left, height - tall, left + thick, height.toFloat(), round, round, paint)
    }
}

/** A drawable centred on a coloured tile, for logos. */
internal fun logoTile(context: Context, @DrawableRes mark: Int, colors: List<Long>, markScale: Float, size: Dp): Bitmap {
    val px = context.px(size)
    return canvasOf(px, px) { paint ->
        if (colors.size > 1) {
            paint.shader = android.graphics.LinearGradient(
                0f, 0f, px.toFloat(), px.toFloat(), colors.map { it.toInt() }.toIntArray(), null, android.graphics.Shader.TileMode.CLAMP,
            )
        } else {
            paint.color = colors.first().toInt()
        }
        val round = px * 0.28f
        drawRoundRect(0f, 0f, px.toFloat(), px.toFloat(), round, round, paint)
        // Keeps the black tiles visible on a black card.
        val edge = context.resources.displayMetrics.density
        paint.shader = null
        paint.color = 0x24FFFFFF
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = edge
        drawRoundRect(edge / 2, edge / 2, px - edge / 2, px - edge / 2, round, round, paint)
        val inset = (px * (1f - markScale) / 2f).toInt()
        androidx.core.content.ContextCompat.getDrawable(context, mark)?.mutate()?.run {
            setTint(android.graphics.Color.WHITE)
            setBounds(inset, inset, px - inset, px - inset)
            draw(this@canvasOf)
        }
    }
}

/** Whole rupees: paise on a home screen are noise. */
internal fun widgetMoney(amountMinor: Long, currency: String, hidden: Boolean, compact: Boolean = false): String = when {
    hidden -> "••••"
    compact -> MoneyFormat.formatCompact(roundToWhole(amountMinor), currency).replace(Regex("""\.0(?=[kL]$)"""), "")
    else -> MoneyFormat.format(roundToWhole(amountMinor), currency)
}

private fun roundToWhole(amountMinor: Long): Long = (amountMinor + if (amountMinor < 0) -50 else 50) / 100 * 100

internal fun dayCount(days: Int): String = if (days == 1) "1 day" else "$days days"

/** Number sizes that shrink for long amounts instead of cutting them off. */
internal fun fitText(text: String, big: Float, room: Dp, smallest: Float = 14f): TextUnit {
    val perChar = 0.60f
    return (room.value / (text.length.coerceAtLeast(1) * perChar)).coerceIn(smallest, big).sp
}
