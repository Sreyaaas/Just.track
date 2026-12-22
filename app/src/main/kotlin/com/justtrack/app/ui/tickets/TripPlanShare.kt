package com.justtrack.app.ui.tickets

import android.graphics.Path
import android.text.StaticLayout
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Place
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.drawable.toBitmap
import com.justtrack.app.domain.Ticket
import com.justtrack.app.domain.TicketKind
import com.justtrack.app.domain.TripPlace
import com.justtrack.app.ui.components.InstalledIcon
import com.justtrack.app.ui.trips.LocalTripCovers
import com.justtrack.app.ui.trips.TripLook
import com.justtrack.app.ui.trips.scene
import com.justtrack.app.ui.trips.tripLook
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.justtrack.app.R
import com.justtrack.app.domain.Tickets
import com.justtrack.app.domain.TripTimeline
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The trip's day-by-day plan for people who don't have the app: times, what leaves, lands and checks in, and seats.
 * Booking IDs and QR codes stay on this phone.
 */
internal object TripPlanShare {
    private val dayFmt = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())
    private val dayYearFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault())

    private fun day(d: Long, year: Int): String = LocalDate.ofEpochDay(d).let { if (it.year == year) it.format(dayFmt) else it.format(dayYearFmt) }

    private fun year(days: List<TripTimeline.Day>) = days.firstOrNull()?.let { LocalDate.ofEpochDay(it.day).year } ?: LocalDate.now().year

    fun text(trip: String?, days: List<TripTimeline.Day>): String = buildString {
        val y = year(days)
        append('*').append(trip?.takeIf { it.isNotBlank() } ?: "Trip plan").append(", day by day*\n")
        days.forEach { d ->
            append('\n').append('*').append(day(d.day, y)).append("*\n")
            d.items.forEach { i ->
                append("- ")
                i.minute?.let { append(Tickets.time(it)).append(' ') }
                append(i.title)
                if (i.detail.isNotBlank()) append(" (").append(i.detail).append(')')
                append('\n')
            }
        }
    }.trimEnd()

    private class Stop(val item: TripTimeline.Item, val title: StaticLayout, val detail: StaticLayout?) {
        val words = title.height + (detail?.let { it.height + 6 } ?: 0)
        val height = maxOf(ICON, words) + 2 * GAP
    }

    /** The same plan as on the trip's page: its scene on top, then each date with its stops on a line, logos and all. */
    fun image(context: Context, trip: String?, days: List<TripTimeline.Day>, tickets: List<Ticket>, look: PlanLook): Bitmap {
        val face = runCatching { ResourcesCompat.getFont(context, R.font.google_sans) }.getOrNull() ?: Typeface.DEFAULT
        val bold = Typeface.create(face, Typeface.BOLD)
        fun paint(size: Float, color: Int, heavy: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = if (heavy) bold else face }
        fun lay(s: String, p: TextPaint, width: Int, lines: Int) =
            StaticLayout.Builder.obtain(s, 0, s.length, p, width).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).build()

        val ink = 0xFF17141C.toInt(); val soft = 0xFF575260.toInt(); val white = 0xFFFFFFFF.toInt()
        val deep = look.look.deep.toArgb()
        val titles = paint(42f, ink, true); val details = paint(33f, soft); val times = paint(42f, ink, true)
        val textX = STOPS + ICON + 30
        val textW = W - PAD - 24 - 150 - textX
        val plan = days.map { d -> d to d.items.map { Stop(it, lay(it.title, titles, textW, 3), it.detail.takeIf(String::isNotBlank)?.let { t -> lay(t, details, textW, 2) }) } }
        fun tall(stops: List<Stop>) = maxOf(DATE_H, stops.sumOf { it.height }) + 2 * 20

        val name = lay(trip?.takeIf { it.isNotBlank() } ?: "Trip plan", paint(92f, white, true), W - 2 * PAD, 2)
        val h = HEAD + 40 + plan.sumOf { tall(it.second) + 24 } + 110
        val bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        fun compose(width: Int, height: Int, x: Float = 0f, y: Float = 0f, what: DrawScope.() -> Unit) {
            c.save(); c.translate(x, y); c.clipRect(0, 0, width, height)
            CanvasDrawScope().draw(Density(3f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(c), Size(width.toFloat(), height.toFloat()), what)
            c.restore()
        }
        fun write(l: StaticLayout, x: Float, y: Float) { c.save(); c.translate(x, y); l.draw(c); c.restore() }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)

        c.drawColor(lerp(androidx.compose.ui.graphics.Color.White, look.look.deep, 0.09f).toArgb())
        compose(W, HEAD) { scene(look.place, look.seed) }
        val y0 = year(days)
        val first = days.firstOrNull()?.day; val last = days.lastOrNull()?.day
        if (first != null && last != null) c.drawText(if (first == last) day(first, y0) else "${day(first, y0)} to ${day(last, y0)}", PAD.toFloat(), HEAD - 52f, paint(42f, white))
        write(name, PAD.toFloat(), HEAD - 112f - name.height)

        val byId = tickets.associateBy { it.id }
        var y = HEAD + 40f
        plan.forEach { (d, stops) ->
            val box = tall(stops)
            fill.color = white
            c.drawRoundRect(RectF(PAD - 16f, y, W - PAD + 16f, y + box), 48f, 48f, fill)
            val date = LocalDate.ofEpochDay(d.day)
            fill.color = deep
            c.drawRoundRect(RectF(PAD + 4f, y + 20f, PAD + 4f + DATE_W, y + 20f + DATE_H), 36f, 36f, fill)
            fun mid(s: String, size: Float, at: Float, heavy: Boolean) = paint(size, white, heavy).let { it.textAlign = Paint.Align.CENTER; c.drawText(s, PAD + 4f + DATE_W / 2f, y + 20f + at, it) }
            mid(date.format(weekday), 32f, 46f, false); mid("${date.dayOfMonth}", 66f, 108f, true); mid(date.format(month), 32f, 150f, false)

            var top = y + 20f
            val x = STOPS + ICON / 2f
            fill.strokeWidth = 8f; fill.color = 0xFFDAD6E0.toInt()
            stops.forEachIndexed { i, s -> if (i < stops.lastIndex) c.drawLine(x, top + s.height / 2f, x, top + s.height + stops[i + 1].height / 2f, fill); top += s.height }
            top = y + 20f
            stops.forEach { s ->
                val centre = top + s.height / 2f
                mark(context, c, byId[s.item.ticketId], s.item, look, STOPS.toFloat(), centre - ICON / 2f, ::compose)
                write(s.title, textX.toFloat(), centre - s.words / 2f)
                s.detail?.let { write(it, textX.toFloat(), centre - s.words / 2f + s.title.height + 6f) }
                s.item.minute?.let { m -> times.textAlign = Paint.Align.RIGHT; c.drawText(Tickets.time(m), W - PAD - 20f, centre + 15f, times) }
                top += s.height
            }
            y += box + 24
        }
        c.drawText("Made with just.track", PAD.toFloat(), h - 48f, paint(33f, soft))
        return bmp
    }

    /** Who it's booked with, as its logo; else what kind of stop it is. */
    private fun mark(
        context: Context, c: Canvas, ticket: Ticket?, item: TripTimeline.Item, look: PlanLook, x: Float, y: Float,
        compose: (Int, Int, Float, Float, DrawScope.() -> Unit) -> Unit,
    ) {
        val box = RectF(x, y, x + ICON, y + ICON)
        val round = Path().apply { addRoundRect(box, ICON * 0.28f, ICON * 0.28f, Path.Direction.CW) }
        val passing = item.step == TripTimeline.Step.ARRIVE || item.step == TripTimeline.Step.CHECK_OUT
        val brand = ticket?.takeIf { !passing }?.let(::brandOf)
        val logo = brand?.logo
        val installed = brand?.pkg?.let { InstalledIcon.of(context, it) }?.asAndroidBitmap()
        val picture = installed ?: logo?.takeIf { it.tile == null }?.let { ResourcesCompat.getDrawable(context.resources, it.res, null)?.toBitmap(ICON * 2, ICON * 2) }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        if (picture != null) {
            fill.color = 0xFFFFFFFF.toInt(); c.drawPath(round, fill)
            c.save(); c.clipPath(round); c.drawBitmap(picture, null, box, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)); c.restore()
            return
        }
        val (_, kind, _) = kindStyle(item.kind)
        fill.color = (logo?.tile ?: brand?.tile ?: kind).toArgb(); c.drawPath(round, fill)
        if (logo != null) {
            val side = (ICON * 0.58f).toInt(); val at = (ICON - side) / 2
            ResourcesCompat.getDrawable(context.resources, logo.res, null)?.mutate()?.apply { setTint(logo.ink.toArgb()); setBounds((x + at).toInt(), (y + at).toInt(), (x + at).toInt() + side, (y + at).toInt() + side); draw(c) }
            return
        }
        val icon = when (item.step) {
            TripTimeline.Step.ARRIVE -> look.pin
            TripTimeline.Step.CHECK_OUT -> look.out
            else -> look.icons.getValue(item.kind)
        }
        val side = ICON * 0.56f; val at = (ICON - side) / 2
        compose(side.toInt() + 1, side.toInt() + 1, x + at, y + at) { with(icon) { draw(Size(side, side), colorFilter = ColorFilter.tint(androidx.compose.ui.graphics.Color.White)) } }
    }

    private val weekday = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
    private val month = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
    private const val W = 1080
    private const val PAD = 48
    private const val HEAD = 520
    private const val DATE_W = 150
    private const val DATE_H = 176
    private const val STOPS = 232
    private const val ICON = 100
    private const val GAP = 20

    fun share(context: Context, trip: String?, days: List<TripTimeline.Day>, tickets: List<Ticket>, look: PlanLook, asImage: Boolean) {
        val body = text(trip, days)
        val send = Intent(Intent.ACTION_SEND)
        if (asImage) {
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            val file = File(dir, "trip-plan.png")
            file.outputStream().use { image(context, trip, days, tickets, look).compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            send.type = "image/png"
            send.putExtra(Intent.EXTRA_STREAM, uri)
            send.clipData = ClipData.newRawUri(null, uri)
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            send.type = "text/plain"
            send.putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            com.justtrack.app.ui.theme.Buzz.sending(context)
            context.startActivity(Intent.createChooser(send, "Share the plan"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app here can share it", Toast.LENGTH_SHORT).show()
        }
    }
}

/** What the shared picture borrows from the trip: its scene and colours, and the icons for stops without a logo. */
internal class PlanLook(val look: TripLook, val place: TripPlace, val seed: Int, val icons: Map<TicketKind, Painter>, val pin: Painter, val out: Painter)

@Composable
internal fun planLook(name: String, notes: String) = PlanLook(
    tripLook(name, notes), TripPlace.of(name, notes, LocalTripCovers.current[name.trim().lowercase()]), name.trim().lowercase().hashCode(),
    TicketKind.entries.associateWith { rememberVectorPainter(kindStyle(it).first) },
    rememberVectorPainter(Icons.Rounded.Place), rememberVectorPainter(Icons.AutoMirrored.Rounded.Logout),
)
