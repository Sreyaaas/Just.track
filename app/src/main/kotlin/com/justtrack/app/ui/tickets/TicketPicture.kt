package com.justtrack.app.ui.tickets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import com.justtrack.app.domain.Ticket
import com.justtrack.app.domain.TicketKind
import com.justtrack.app.domain.Tickets
import com.justtrack.app.ui.ShareCards
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * One ticket as a wallet pass: one colour, the route or the name big, the details as small labels over their
 * values, a tear line, and the code to scan (or the booking ID) at the foot.
 */
internal object TicketPicture {
    private val shortDay = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())
    private val longDay = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault())
    private fun day(d: Long?, f: DateTimeFormatter = shortDay) = d?.let { LocalDate.ofEpochDay(it).format(f) }.orEmpty()

    private const val PAD = 60f
    private const val X = 116f
    private val RX = ShareCards.W - 116f
    private val INNER = RX - X

    fun draw(context: Context, t: Ticket, withCode: Boolean): Bitmap {
        val code = if (withCode && t.code.isNotBlank()) TicketCodes.draw(t.code, t.codeFormat.ifBlank { "QR_CODE" }, 560) else null
        val probe = Bitmap.createBitmap(ShareCards.W, 3600, Bitmap.Config.RGB_565)
        val h = layout(context, Canvas(probe), t, code, null)
        val bmp = Bitmap.createBitmap(ShareCards.W, h.toInt(), Bitmap.Config.ARGB_8888)
        layout(context, Canvas(bmp), t, code, h)
        return bmp
    }

    private fun layout(context: Context, c: Canvas, t: Ticket, code: Bitmap?, h: Float?): Float {
        val pen = ShareCards.Pen(context, c)
        val color = kindStyle(t.kind).second.toArgb()
        val brand = brandOf(t)
        val white = 0xFFFFFFFF.toInt()
        val label = 0xA6FFFFFF.toInt()
        val bg = 0xFFEEF0F3.toInt()
        val travel = t.kind in setOf(TicketKind.FLIGHT, TicketKind.TRAIN, TicketKind.BUS) && (t.from.isNotBlank() || t.fromCode.isNotBlank())
        val stay = t.kind == TicketKind.STAY

        c.drawColor(bg)
        val card = RectF(PAD, PAD, ShareCards.W - PAD, (h ?: 3600f) - 110f)
        pen.box(card, 44f, color)

        // Header: logo and who it's with, the date on the right.
        var y = PAD + 56f
        val logo = brand?.logo
        if (logo != null) {
            pen.box(RectF(X, y, X + 72f, y + 72f), 18f, logo.tile?.toArgb() ?: white)
            pen.drawable(context, logo.res, RectF(X + 9f, y + 9f, X + 63f, y + 63f))
        }
        val nameX = if (logo != null) X + 96f else X
        pen.text(brand?.label ?: t.kind.label, nameX, y + 48f, 34f, white, b = true, room = 460f)
        if (!stay) pen.text(day(t.startDay).uppercase(), RX, y + 48f, 28f, label, b = true, room = 320f, align = Paint.Align.RIGHT, spacing = 0.08f)
        y += 72f + 64f

        fun field(name: String, value: String, x: Float, top: Float, room: Float, align: Paint.Align = Paint.Align.LEFT) {
            pen.text(name.uppercase(), x, top + 26f, 24f, label, b = true, room = room, align = align, spacing = 0.12f)
            pen.text(value, x, top + 74f, 40f, white, b = true, room = room, align = align)
        }

        if (travel) {
            val from = t.fromCode.ifBlank { Tickets.short(t.from) }
            val to = t.toCode.ifBlank { Tickets.short(t.to) }
            val half = INNER / 2f - 70f
            pen.text("FROM", X, y + 24f, 24f, label, b = true, spacing = 0.12f)
            pen.text("TO", RX, y + 24f, 24f, label, b = true, align = Paint.Align.RIGHT, spacing = 0.12f)
            pen.fit(from, X, y + 132f, 112f, white, half)
            pen.fit(to, RX, y + 132f, 112f, white, half, Paint.Align.RIGHT)
            // A thin line with a dot each end, between the two places.
            val cy = y + 92f
            val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = label; strokeWidth = 3f }
            c.drawLine(ShareCards.W / 2f - 50f, cy, ShareCards.W / 2f + 50f, cy, line)
            c.drawCircle(ShareCards.W / 2f - 50f, cy, 7f, line); c.drawCircle(ShareCards.W / 2f + 50f, cy, 7f, line)
            y += 150f
            val fromName = if (t.fromCode.isNotBlank()) t.from else ""
            val toName = if (t.toCode.isNotBlank()) t.to else ""
            if (fromName.isNotBlank() || toName.isNotBlank()) {
                pen.text(fromName, X, y + 34f, 30f, label, room = half)
                pen.text(toName, RX, y + 34f, 30f, label, room = half, align = Paint.Align.RIGHT)
                y += 50f
            }
        } else {
            pen.text(t.kind.label.uppercase(), X, y + 24f, 24f, label, b = true, spacing = 0.12f)
            y += 44f
            y += pen.para(t.title.ifBlank { t.kind.label }, X, y, 60f, white, INNER.toInt(), 3, b = true)
        }
        y += 56f

        // The details, three to a row; anything long gets its own line.
        val short = buildList {
            if (travel) {
                add("Departs" to Tickets.time(t.startMinute))
                if (t.endMinute != null) {
                    val nextDay = t.endDay?.let { it != t.startDay } ?: (t.startMinute != null && t.endMinute!! < t.startMinute!!)
                    add("Arrives" to Tickets.time(t.endMinute) + if (nextDay) " +1" else "")
                }
            } else if (stay) {
                add("Check-in" to day(t.startDay))
                add("Check-out" to day(t.endDay))
                if (t.startDay != null && t.endDay != null) add("Nights" to (t.endDay!! - t.startDay!!).toString())
            } else {
                add("Date" to day(t.startDay))
                add("Time" to Tickets.time(t.startMinute))
            }
            val seats = t.people.map { it.seat }.filter { it.isNotBlank() }
            if (seats.isNotEmpty()) add((if (seats.size == 1) "Seat" else "Seats") to seats.joinToString(", "))
            if (t.travelClass.isNotBlank()) add("Class" to t.travelClass)
            if (stay && t.rooms > 0) add((if (t.rooms == 1) "Room" else "Rooms") to t.rooms.toString())
        }.filter { it.second.isNotBlank() }
        val (fits, wide) = short.partition { it.second.length <= 12 }
        val col = INNER / 3f
        fits.chunked(3).forEach { row ->
            row.forEachIndexed { i, (n, v) ->
                // A row's last one sits on the right edge, like a pass.
                when {
                    row.size > 1 && i == row.lastIndex -> field(n, v, RX, y, col - 20f, Paint.Align.RIGHT)
                    else -> field(n, v, X + i * col, y, col - 20f)
                }
            }
            y += 116f
        }
        val names = t.people.map { it.name }.filter { it.isNotBlank() }
        val long = wide + listOfNotNull(
            names.takeIf { it.isNotEmpty() }?.let { (if (stay) "Guests" else if (it.size == 1) "Passenger" else "Passengers") to it.joinToString(", ") },
            t.place.takeIf { it.isNotBlank() && !travel }?.let { (if (stay) "Address" else "Venue") to it },
        )
        long.forEach { (n, v) ->
            pen.text(n.uppercase(), X, y + 26f, 24f, label, b = true, spacing = 0.12f)
            y += 44f + pen.para(v, X, y + 44f, 36f, white, INNER.toInt(), 3, b = true) + 24f
        }

        // The tear line, then what's shown at the gate.
        y += 24f
        pen.tear(PAD, ShareCards.W - PAD, y, bg, 0x59FFFFFF)
        y += 64f
        if (code != null) {
            val box = RectF((ShareCards.W - code.width) / 2f - 28f, y, (ShareCards.W + code.width) / 2f + 28f, y + code.height + 56f)
            pen.box(box, 28f, white)
            c.drawBitmap(code, box.left + 28f, box.top + 28f, Paint(Paint.FILTER_BITMAP_FLAG))
            y = box.bottom + 56f
            if (t.ref.isNotBlank()) {
                pen.text("${t.refLabel.ifBlank { "Booking ID" }.uppercase()}  ${t.ref}", ShareCards.W / 2f, y, 30f, label, b = true, align = Paint.Align.CENTER, spacing = 0.08f)
                y += 30f
            }
        } else if (t.ref.isNotBlank()) {
            pen.text(t.refLabel.ifBlank { "Booking ID" }.uppercase(), ShareCards.W / 2f, y + 20f, 24f, label, b = true, align = Paint.Align.CENTER, spacing = 0.12f)
            pen.fit(t.ref, ShareCards.W / 2f, y + 96f, 72f, white, INNER, Paint.Align.CENTER)
            y += 110f
        } else {
            pen.text(day(t.startDay, longDay), ShareCards.W / 2f, y + 30f, 32f, label, b = true, align = Paint.Align.CENTER)
            y += 40f
        }
        y += 60f
        val total = y + 110f
        if (h != null) pen.signature(context, ShareCards.W / 2f, h - 42f, 0xFF8A919C.toInt())
        return total
    }

    fun share(context: Context, t: Ticket, withCode: Boolean) {
        val name = listOf(t.fromCode.ifBlank { Tickets.short(t.from) }, t.toCode.ifBlank { Tickets.short(t.to) }).filter { it.isNotBlank() }.joinToString(" → ").ifBlank { t.title }
        com.justtrack.app.ui.theme.Buzz.sending(context)
        ShareCards.share(context, draw(context, t, withCode), "ticket", caption = "${t.kind.label}: $name", title = "Share ticket")
    }
}
