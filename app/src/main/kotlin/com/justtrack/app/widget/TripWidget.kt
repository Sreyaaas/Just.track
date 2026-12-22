package com.justtrack.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import com.justtrack.app.MainActivity
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.domain.TripGlance
import com.justtrack.app.domain.TripTotals
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

internal data class TripWidgetData(
    val trip: TripEntity?,
    val totals: TripTotals,
    val start: LocalDate?,
    val end: LocalDate?,
    val style: WidgetStyle,
    val currency: String,
    val hideAmounts: Boolean,
)

/** The trip that matters now: a countdown and savings before it, your share and who owes you from then on. */
internal class TripWidget : LiveWidget<TripWidgetData>() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val placedSize = DpSize(340.dp, 170.dp)

    override suspend fun load(context: Context): TripWidgetData = withContext(Dispatchers.IO) {
        val prefs = AppPreferences(context).state.value
        val found = runCatching {
            val db = JustTrackDatabase.getInstance(context)
            val tagged = db.transactionDao().observeAllDetails(null).first()
                .filter { !it.tripTag.isNullOrBlank() }
                .groupBy { it.tripTag!!.trim().lowercase() }
            val extras = com.justtrack.app.data.TripExtras.decode(context.getSharedPreferences("just_track_trips", Context.MODE_PRIVATE).getString("extras", null))
            val trips = db.tripDao().getAll().filterNot { extras.isArchived(it.name) }.map { trip ->
                TripGlance.withEntryDays(trip, tagged[trip.name.lowercase()].orEmpty().map { it.dateEpochDay }, LocalDate.now())
            }
            TripGlance.pick(trips, prefs.activeTripTag, LocalDate.now())?.let {
                it to TripTotals.of(tagged[it.name.lowercase()].orEmpty().map { tx -> com.justtrack.app.domain.TripBills.counted(tx, prefs.defaultCurrency) }, com.justtrack.app.domain.TripBills.counted(db.tripPaymentDao().getForTrip(it.name), prefs.defaultCurrency))
            }
        }.getOrNull()
        TripWidgetData(
            trip = found?.first,
            totals = found?.second ?: TripTotals(0L, 0L, 0L),
            start = found?.first?.startDateEpochDay?.let(LocalDate::ofEpochDay),
            end = found?.first?.endDateEpochDay?.let(LocalDate::ofEpochDay),
            style = prefs.widgetStyle,
            currency = prefs.defaultCurrency,
            hideAmounts = prefs.widgetHideAmounts,
        )
    }

    override fun sample(context: Context) = WidgetSamples.trip(context)

    @Composable
    override fun Content(context: Context, snapshot: TripWidgetData) {
        val ink = widgetInk(snapshot.style)
        val size = LocalSize.current
        val trip = snapshot.trip
        if (trip == null) {
            Row(modifier = cardModifier(ink, tripIntent(context, null)), verticalAlignment = Alignment.CenterVertically) {
                IconDisc(context, Icons.Rounded.FlightTakeoff, ink.receive, 40.dp)
                Spacer(GlanceModifier.width(12.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    WidgetText("No trip planned", ink.text, 14.sp, FontWeight.Medium)
                    WidgetText("Tap to add one and split it with friends", ink.muted, 12.sp, maxLines = 2)
                }
            }
            return
        }

        val today = LocalDate.now()
        val money = { amount: Long -> widgetMoney(amount, snapshot.currency, snapshot.hideAmounts) }
        val ahead = snapshot.start != null && snapshot.start.isAfter(today)
        val countdown = ahead && snapshot.totals.spentMinor == 0L
        val people = trip.membersCsv.split(",").count { it.isNotBlank() } + 1
        val status = listOfNotNull(
            TripGlance.status(snapshot.start, snapshot.end, today)
                ?.let { if (size.width >= 220.dp) it else it.removePrefix("Ended ").replaceFirstChar(Char::uppercase) }
                .takeUnless { countdown } ?: snapshot.start?.let(::dayMonth).takeIf { countdown },
            "$people people".takeIf { people > 1 && size.width >= 220.dp && size.height >= 126.dp },
        ).joinToString(" · ").ifEmpty { "Trip" }
        val open = tripIntent(context, trip.name)

        // The day it starts, torn off the end like a boarding pass.
        val stub = if (size.width >= 270.dp) 66.dp else 0.dp

        @Composable
        fun ticket(content: @Composable () -> Unit) {
            Box(modifier = cardModifier(ink, open, 0.dp, 0.dp), contentAlignment = Alignment.CenterStart) {
                if (stub > 0.dp) {
                    TicketStub(context, ink.receive, stub, size.height)
                    Column(modifier = GlanceModifier.width(stub).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                        val white = androidx.glance.unit.ColorProvider(androidx.compose.ui.graphics.Color.White)
                        PlainIcon(context, Icons.Rounded.FlightTakeoff, white, 20.dp)
                        snapshot.start?.let {
                            WidgetText("${it.dayOfMonth}", white, 22.sp, FontWeight.Bold)
                            WidgetText(it.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.US), white, 12.sp, FontWeight.Medium)
                        }
                    }
                }
                Box(modifier = GlanceModifier.fillMaxSize().padding(start = stub)) { content() }
            }
        }

        if (size.height < 126.dp) ticket {
            Row(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    WidgetText(trip.name, ink.text, 16.sp, FontWeight.Bold)
                    WidgetText(status, ink.muted, 12.sp)
                }
                if (size.width - stub >= 220.dp) {
                    Column(horizontalAlignment = Alignment.End) {
                        if (countdown) {
                            WidgetText("${snapshot.start!!.toEpochDay() - today.toEpochDay()}", ink.text, 20.sp, FontWeight.Bold)
                            WidgetText("days to go", ink.muted, 12.sp)
                        } else {
                            WidgetText(money(snapshot.totals.yourShareMinor), ink.text, 18.sp, FontWeight.Bold)
                            WidgetText("your share", ink.muted, 12.sp)
                        }
                    }
                    Spacer(GlanceModifier.width(12.dp))
                }
                if (size.width >= TINY) AddButton(context, ink, TransactionType.EXPENSE, tripName = trip.name)
            }
        }
        if (size.height < 126.dp) return

        val inside = size.width - stub - 32.dp
        val wide = inside >= 200.dp
        ticket { Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    WidgetText(trip.name, ink.text, 17.sp, FontWeight.Bold)
                    WidgetText(status, ink.muted, 12.sp)
                }
                AddButton(context, ink, TransactionType.EXPENSE, tripName = trip.name)
            }
            Spacer(GlanceModifier.defaultWeight())

            if (countdown) {
                val days = (snapshot.start!!.toEpochDay() - today.toEpochDay()).toInt()
                val text = "${dayCount(days)} to go"
                WidgetText(text, ink.text, fitText(text, 26f, inside), FontWeight.Bold)
            } else {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Figure(ink, money(snapshot.totals.yourShareMinor), "your share", if (wide) inside / 2 else inside, GlanceModifier.defaultWeight())
                    if (wide) {
                        if (snapshot.totals.owedToYouMinor > 0L) {
                            Figure(ink, money(snapshot.totals.owedToYouMinor), "owed to you", inside / 2, GlanceModifier.defaultWeight(), ink.accent)
                        } else {
                            Figure(ink, money(snapshot.totals.spentMinor), "trip total", inside / 2, GlanceModifier.defaultWeight())
                        }
                    }
                }
            }

            val goal = trip.savingsGoalMinor ?: 0L
            val budget = trip.budgetMinor ?: 0L
            val (done, of, word) = when {
                // Too short for a third part: it would be cut off.
                size.height < 150.dp -> return@Column
                ahead && goal > 0L -> Triple(trip.savedMinor, goal, "saved")
                budget > 0L -> Triple(snapshot.totals.yourShareMinor, budget, "of your budget")
                else -> return@Column
            }
            val part = done.toFloat() / of
            val over = word != "saved" && part > 1f
            Spacer(GlanceModifier.defaultWeight())
            Meter(context, part, if (over) ink.over else ink.accent, ink.track, inside, thickness = 8.dp, describe = "${(part * 100).toInt()}% $word")
            Spacer(GlanceModifier.height(5.dp))
            val percent = "${(part * 100).toInt()}%"
            WidgetText(
                when {
                    snapshot.hideAmounts -> "$percent $word"
                    !wide -> "${widgetMoney(done, snapshot.currency, false, compact = true)} of ${widgetMoney(of, snapshot.currency, false, compact = true)}"
                    word == "saved" -> "${money(done)} of ${money(of)} saved"
                    over -> "${money(done - of)} over your ${money(of)} budget"
                    else -> "$percent of your ${money(of)} budget"
                },
                ink.muted, 12.sp,
            )
        } }
    }

    @Composable
    private fun Figure(
        ink: WidgetInk, number: String, label: String, room: androidx.compose.ui.unit.Dp, modifier: GlanceModifier,
        color: androidx.glance.unit.ColorProvider = ink.text,
    ) {
        Column(modifier = modifier) {
            WidgetText(number, color, fitText(number, 24f, room - 8.dp), FontWeight.Bold)
            WidgetText(label, ink.muted, 12.sp)
        }
    }

    private fun dayMonth(date: LocalDate) =
        "From " + date.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.US))
}

/** Opens the trip, or the list of trips when there's no name. */
internal fun tripIntent(context: Context, name: String?): Intent {
    val uri = "justtrack://trip".toUri().buildUpon().apply { name?.let { appendQueryParameter("name", it) } }.build()
    return Intent(Intent.ACTION_VIEW, uri, context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

class TripWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TripWidget()
}
