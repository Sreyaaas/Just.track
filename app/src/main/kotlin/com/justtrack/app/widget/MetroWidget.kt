package com.justtrack.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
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
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.domain.Cards
import com.justtrack.app.domain.Metro
import com.justtrack.app.domain.MetroHabits
import com.justtrack.app.domain.MetroTimes
import com.justtrack.app.ui.metro.MetroData
import com.justtrack.app.ui.metro.boardNow
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class MetroWidgetData(
    /** "Majestic → Indiranagar"; null before a ride with stations is logged. */
    val ride: String?,
    /** The next trains as clock times. A widget is only redrawn now and then, so "in 4 min" would soon be wrong. */
    val trains: List<String>,
    /** Said when there are none, like "First train tomorrow". */
    val note: String,
    val at: String,
    val cardName: String?,
    val balanceMinor: Long,
    val low: Boolean,
    val currency: String,
    val hideAmounts: Boolean,
    val style: WidgetStyle,
)

/** The next trains on your usual ride, and what's on the card. */
internal class MetroWidget : LiveWidget<MetroWidgetData>() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val placedSize = DpSize(340.dp, 170.dp)

    override suspend fun load(context: Context): MetroWidgetData = withContext(Dispatchers.IO) {
        val prefs = AppPreferences(context).state.value
        val now = LocalDateTime.now()
        val minute = now.hour * 60 + now.minute
        var ride: String? = null
        var trains = emptyList<String>()
        var note = ""
        var held: Cards.WithBalance? = null
        if (prefs.shows(Feature.METRO)) runCatching {
            val db = JustTrackDatabase.getInstance(context)
            val balances = db.cardDao().getBalances().associate { it.cardId to it.balanceMinor }
            held = db.cardDao().getAll().firstOrNull { it.kind == CardKind.METRO && !it.isArchived }?.let { Cards.WithBalance(it, balances[it.id] ?: 0L) }
            val rides = db.transactionDao().metroRidesWithStops().map {
                MetroHabits.Ride(it.fromStop!!, it.toStop!!, it.dateEpochDay, Instant.ofEpochMilli(it.createdAtMillis).atZone(ZoneId.systemDefault()).hour, it.amountMinor)
            }
            val top = MetroHabits.routes(rides, now.toLocalDate().toEpochDay(), now.hour, limit = 1).firstOrNull() ?: return@runCatching
            val (city, from) = Metro.splitStop(top.from) ?: return@runCatching
            val to = Metro.splitStop(top.to)?.second ?: return@runCatching
            val net = MetroData.network(context, city) ?: return@runCatching
            val leg = net.route(from, to)?.legs?.firstOrNull() ?: return@runCatching
            ride = "${net.station(from)?.name} → ${net.station(to)?.name}"
            trains = MetroTimes.departures(net, leg, minute, minute + 120, now.dayOfWeek.value).take(8).map(MetroTimes::clock)
            if (trains.isEmpty()) note = when (val then = MetroTimes.nextTrain(net, leg, minute, now.dayOfWeek.value)) {
                is MetroTimes.NextTrain.Done -> "No more trains tonight" + (then.at?.let { ", first ~${MetroTimes.clock(it)}" } ?: "")
                is MetroTimes.NextTrain.First -> "First train ~${MetroTimes.clock(then.at)}"
                else -> null
            } ?: "Times aren't known for this line"
        }
        MetroWidgetData(
            ride, trains, note, MetroTimes.clock(minute), held?.card?.name, held?.balanceMinor ?: 0L, held?.isLow == true,
            held?.card?.currency ?: prefs.defaultCurrency, prefs.widgetHideAmounts, prefs.widgetStyle,
        )
    }

    override fun sample(context: Context) = WidgetSamples.metro(context)

    @Composable
    override fun Content(context: Context, snapshot: MetroWidgetData) {
        val ink = widgetInk(snapshot.style)
        val size = LocalSize.current
        val open = Intent(Intent.ACTION_VIEW, "justtrack://open?page=METRO".toUri(), context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val low = size.height < textHeight(context, 93)
        val narrow = size.width < 220.dp
        if (snapshot.ride == null) {
            Row(modifier = cardModifier(ink, open, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!narrow) {
                    IconDisc(context, Icons.Rounded.DirectionsSubway, ink.receive, 40.dp)
                    Spacer(GlanceModifier.width(12.dp))
                }
                Column(modifier = GlanceModifier.defaultWeight()) {
                    WidgetText("No usual ride yet", ink.text, 14.sp, FontWeight.Medium)
                    WidgetText("Log a metro ride with its stations and the next trains show here", ink.muted, 12.sp, maxLines = if (low) 1 else 3)
                }
            }
            return
        }
        val next = snapshot.trains.firstOrNull()
        Column(modifier = cardModifier(ink, open, vertical = if (low) 8.dp else 12.dp)) {
            WidgetText(snapshot.ride, ink.text, if (low) 13.sp else 14.sp, FontWeight.Medium, maxLines = if (narrow && !low) 2 else 1)
            if (!low && next != null) {
                // Always a dark board with amber times, like the one on the platform.
                val amber = androidx.glance.unit.ColorProvider(androidx.compose.ui.graphics.Color(0xFFFFC04D))
                val dim = androidx.glance.unit.ColorProvider(androidx.compose.ui.graphics.Color(0xFFB9A680))
                Spacer(GlanceModifier.height(8.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth().let { if (size.height > 230.dp) it.height(104.dp) else it.defaultWeight() }.roundedBg(ink.board, 14.dp).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WidgetText(next, amber, if (size.height < 150.dp) 24.sp else 30.sp, FontWeight.Bold)
                    val more = ((size.width.value - 32f - 28f - 96f) / 52f).toInt().coerceIn(0, 5)
                    snapshot.trains.drop(1).take(more).forEach {
                        Spacer(GlanceModifier.width(14.dp))
                        WidgetText(it, dim, 14.sp, FontWeight.Medium)
                    }
                }
                if (size.height > 230.dp) Spacer(GlanceModifier.defaultWeight()) else Spacer(GlanceModifier.height(4.dp))
                Footer(context, ink, snapshot, narrow)
                return@Column
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (next == null) WidgetText(snapshot.note, ink.text, 16.sp, FontWeight.Bold, maxLines = 2)
                else {
                    WidgetText(next, ink.accent, if (low) 22.sp else 32.sp, FontWeight.Bold)
                    // As many of the ones after it as fit.
                    val room = ((size.width.value - 32f - (if (low) 70f else 100f)) / 54f).toInt().coerceIn(0, if (low) 4 else 5)
                    snapshot.trains.drop(1).take(room).forEach {
                        Spacer(GlanceModifier.width(6.dp))
                        Box(modifier = GlanceModifier.roundedBg(ink.tile, 8.dp).padding(horizontal = 6.dp, vertical = 4.dp)) { WidgetText(it, ink.text, 13.sp) }
                    }
                }
            }
            if (low) return@Column
            Spacer(GlanceModifier.defaultWeight())
            Footer(context, ink, snapshot, narrow)
        }
    }

    @Composable
    private fun Footer(context: Context, ink: WidgetInk, snapshot: MetroWidgetData, narrow: Boolean) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                if (snapshot.cardName != null) WidgetText(
                    widgetMoney(snapshot.balanceMinor, snapshot.currency, snapshot.hideAmounts) + if (narrow) "" else " on ${snapshot.cardName}",
                    if (snapshot.low) ink.over else ink.text, 13.sp, FontWeight.Medium,
                )
                WidgetText(if (narrow) "As of ${snapshot.at}" else "Estimated, as of ${snapshot.at}", ink.muted, 12.sp)
            }
            Box(modifier = GlanceModifier.height(40.dp).clickable(actionRunCallback<RefreshMetroTimes>()).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                WidgetText("Refresh", ink.accent, 13.sp, FontWeight.Medium)
            }
        }
    }
}

class RefreshMetroTimes : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = JustTrackWidgetUpdater.refreshAll(context)
}

class MetroWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MetroWidget()
}
