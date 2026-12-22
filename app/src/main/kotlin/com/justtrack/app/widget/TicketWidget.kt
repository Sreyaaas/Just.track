package com.justtrack.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.unit.ColorProvider
import com.justtrack.app.MainActivity
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.domain.Ticket
import com.justtrack.app.domain.TicketKind
import com.justtrack.app.domain.Tickets
import com.justtrack.app.ui.tickets.TicketStore
import com.justtrack.app.ui.tickets.brandOf
import com.justtrack.app.ui.tickets.kindStyle
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The tickets still to come, soonest first. */
internal data class TicketWidgetData(val next: List<Ticket>, val today: Long, val style: WidgetStyle)

/** Your next ticket: where, when and which seat. The booking number stays in the app, since a home screen is for anyone to see. */
internal class TicketWidget : LiveWidget<TicketWidgetData>() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val placedSize = DpSize(340.dp, 170.dp)

    override suspend fun load(context: Context): TicketWidgetData = withContext(Dispatchers.IO) {
        val prefs = AppPreferences(context).state.value
        val today = LocalDate.now().toEpochDay()
        val now = LocalTime.now().let { it.hour * 60 + it.minute }
        val all = if (prefs.shows(Feature.TICKETS)) runCatching { TicketStore.flow(context).value.orEmpty() }.getOrDefault(emptyList()) else emptyList()
        TicketWidgetData(Tickets.sorted(all, today).first.filter { it.startDay != null && !it.isOver(today, now) }.take(5), today, prefs.widgetStyle)
    }

    override fun sample(context: Context) = WidgetSamples.tickets(context)

    @Composable
    override fun Content(context: Context, snapshot: TicketWidgetData) {
        val ink = widgetInk(snapshot.style)
        val size = LocalSize.current
        val t = snapshot.next.firstOrNull()
        if (t == null) {
            Row(modifier = cardModifier(ink, ticketIntent(context, null)), verticalAlignment = Alignment.CenterVertically) {
                if (size.width >= TINY) {
                    IconDisc(context, Icons.Rounded.ConfirmationNumber, ink.receive, 40.dp)
                    Spacer(GlanceModifier.width(12.dp))
                }
                Column(modifier = GlanceModifier.defaultWeight()) {
                    WidgetText("No tickets coming up", ink.text, 14.sp, FontWeight.Medium)
                    WidgetText("Share a booking to just.track and it shows here", ink.muted, 12.sp, maxLines = if (size.height < 72.dp) 1 else 2)
                }
            }
            return
        }

        val low = size.height < textHeight(context, 93)
        val stub = if (size.width >= 230.dp) (if (low) 62.dp else 78.dp) else 0.dp
        val room = size.width - stub - 32.dp
        val white = ColorProvider(Color.White)
        val where = place(t, room < 200.dp)

        Box(modifier = cardModifier(ink, ticketIntent(context, t.id), 0.dp, 0.dp), contentAlignment = Alignment.CenterStart) {
            if (stub > 0.dp) {
                // The torn-off end, in the colour this kind has in the app.
                TicketStub(context, ColorProvider(stubColor(t.kind)), stub, size.height)
                Column(modifier = GlanceModifier.width(stub).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                    Badge(context, t, if (low) 26.dp else 34.dp)
                    Spacer(GlanceModifier.height(if (low) 2.dp else 8.dp))
                    val days = (t.startDay!! - snapshot.today).toInt()
                    if (days > 1) {
                        WidgetText("$days", white, if (low) 16.sp else 24.sp, FontWeight.Bold)
                        WidgetText("days", white, 12.sp, FontWeight.Medium)
                    } else WidgetText(soon(days), white, if (low) 11.sp else 13.sp, FontWeight.Bold)
                }
            }
            Column(
                modifier = GlanceModifier.fillMaxSize().padding(start = stub + 16.dp, end = 16.dp, top = if (low) 6.dp else 14.dp, bottom = if (low) 6.dp else 14.dp),
                verticalAlignment = if (low) Alignment.CenterVertically else Alignment.Top,
            ) {
                if (!low) WidgetText(if (where == t.title) t.kind.label else t.title.ifBlank { t.kind.label }, ink.muted, 12.sp, FontWeight.Medium)
                WidgetText(where, ink.text, fitText(where, if (low) 18f else 26f, room * 0.86f), FontWeight.Bold)
                WidgetText(whenText(t, room < 170.dp), ink.text, if (low) 12.sp else 14.sp)
                val seat = seatText(t)
                if (low) {
                    if (size.height >= 16.dp + textHeight(context, 42)) WidgetText(seat ?: t.title.ifBlank { t.kind.label }, ink.muted, 12.sp)
                    return@Column
                }
                val more = snapshot.next.drop(1).take(((size.height - 28.dp - textHeight(context, 64) - 34.dp) / 40.dp).toInt().coerceAtLeast(0))
                Spacer(GlanceModifier.height(8.dp))
                if (seat != null) Box(modifier = GlanceModifier.roundedBg(ink.wash(kindStyle(t.kind).third), 9.dp).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    WidgetText(seat, ink.text, 12.sp, FontWeight.Medium)
                }
                if (more.isNotEmpty()) {
                    Spacer(GlanceModifier.defaultWeight())
                    more.forEach { After(context, ink, it) }
                }
            }
        }
    }

    /** One of the tickets after the next, when there's room for them. */
    @Composable
    private fun After(context: Context, ink: WidgetInk, t: Ticket) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().height(40.dp).clickable(actionStartActivity(ticketIntent(context, t.id))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Badge(context, t, 26.dp)
            Spacer(GlanceModifier.width(10.dp))
            WidgetText(place(t, true), ink.text, 13.sp, FontWeight.Medium, GlanceModifier.defaultWeight())
            WidgetText(LocalDate.ofEpochDay(t.startDay!!).format(dayMonth), ink.muted, 12.sp)
        }
    }

    /** Who it's booked with, by their real logo, or the kind's icon when we don't know. */
    @Composable
    private fun Badge(context: Context, t: Ticket, size: Dp) {
        val (icon, dark, _) = kindStyle(t.kind)
        val logo = brandOf(t)?.logo
        if (logo == null) IconDisc(context, icon, ColorProvider(lerp(dark, Color.Black, 0.15f)), size)
        else Image(ImageProvider(logoOn(context, logo.res, logo.tile ?: Color.White, size)), contentDescription = null, modifier = GlanceModifier.size(size))
    }

    private fun logoOn(context: Context, res: Int, tile: Color, size: Dp): Bitmap {
        val px = context.px(size)
        return Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { out ->
            val canvas = Canvas(out)
            canvas.drawRoundRect(0f, 0f, px.toFloat(), px.toFloat(), px * 0.26f, px * 0.26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tile.toArgb() })
            val inset = (px * 0.125f).toInt()
            ContextCompat.getDrawable(context, res)?.mutate()?.run { setBounds(inset, inset, px - inset, px - inset); draw(canvas) }
        }
    }

    private fun stubColor(kind: TicketKind): Color = kindStyle(kind).let { (_, dark, light) -> lerp(dark, light, 0.45f) }

    /** "SBC → MYS" for a ride; the hotel's or the show's name otherwise. */
    private fun place(t: Ticket, tight: Boolean): String {
        val rides = t.kind == TicketKind.TRAIN || t.kind == TicketKind.FLIGHT || t.kind == TicketKind.BUS
        fun end(name: String, code: String) = if (code.isNotBlank() && (tight || name.isBlank() || name.length > 9)) code else name
        val from = end(t.from, t.fromCode)
        val to = end(t.to, t.toCode)
        return if (rides && from.isNotBlank() && to.isNotBlank()) "$from → $to" else t.title.ifBlank { t.place.ifBlank { t.kind.label } }
    }

    private fun whenText(t: Ticket, tight: Boolean): String {
        val start = LocalDate.ofEpochDay(t.startDay!!)
        if (t.kind == TicketKind.STAY && t.endDay != null && t.endDay!! > t.startDay!!) {
            return "${start.format(dayMonth)} → ${LocalDate.ofEpochDay(t.endDay!!).format(dayMonth)}"
        }
        val time = Tickets.time(t.startMinute)
        val till = Tickets.time(t.endMinute).takeIf { it.isNotEmpty() && time.isNotEmpty() && !tight }
        return listOf(start.format(if (tight) dayMonth else weekday), time + if (till != null) " → $till" else "").filter { it.isNotBlank() }.joinToString(if (tight) " " else " · ")
    }

    private fun seatText(t: Ticket): String? = when {
        t.seat.isNotBlank() -> (if (t.seat.contains(',') || t.people.size > 1) "Seats " else "Seat ") + t.seat
        t.people.size > 1 -> "${t.people.size} people"
        t.kind == TicketKind.STAY && t.rooms > 0 -> if (t.rooms == 1) "1 room" else "${t.rooms} rooms"
        else -> null
    }

    private fun soon(days: Int) = when {
        days == 1 -> "Tomorrow"
        days == 0 -> "Today"
        else -> "Now"
    }

    /** Done for good: past its end, or three hours after it started when no end is known. */
    private fun Ticket.isOver(today: Long, now: Int): Boolean {
        val lastDay = endDay ?: startDay ?: return false
        val lastMinute = endMinute ?: if (kind == TicketKind.STAY || endDay != null && endDay != startDay) 1439 else (startMinute ?: 1259) + 180
        return lastDay * 1440 + lastMinute < today * 1440 + now
    }

    private companion object {
        val dayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.US)
        val weekday: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.US)
    }
}

/** Opens the ticket, or all of them when there's no id. */
internal fun ticketIntent(context: Context, id: Long?): Intent =
    Intent(Intent.ACTION_VIEW, (if (id == null) "justtrack://open?page=TICKETS" else "justtrack://ticket?id=$id").toUri(), context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

class TicketWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TicketWidget()
}
