package com.justtrack.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import com.justtrack.app.domain.TicketAlerts
import com.justtrack.app.ui.settings.SettingSwitchRow
import com.justtrack.app.ui.tickets.TicketStore
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/**
 * Reminders for what's in the tickets wallet: the evening before, time to leave, check-in and check-out mornings.
 * One alarm at a time, for the next one due; when it goes off, whatever is due shows and the next is armed.
 */
object TicketReminders {
    private const val PREFS = "ticket_reminders"
    private const val KEY_SETTINGS = "settings"
    private const val KEY_SHOWN = "shown"
    private const val KEY_ASKED = "asked_to_notify"
    private const val REQUEST_CODE = 4700
    /** A reminder more than this late (the phone was off) isn't worth showing: it's gone by. */
    private const val STALE_MINUTES = 90L
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun settings(context: Context): TicketAlerts.Settings =
        prefs(context).getString(KEY_SETTINGS, null)?.let { runCatching { json.decodeFromString<TicketAlerts.Settings>(it) }.getOrNull() } ?: TicketAlerts.Settings()

    fun setSettings(context: Context, s: TicketAlerts.Settings) {
        prefs(context).edit().putString(KEY_SETTINGS, json.encodeToString(TicketAlerts.Settings.serializer(), s)).apply()
        sync(context)
    }

    /** Whether to ask Android to allow notifications: once, and only with reminders on and not allowed yet. */
    fun shouldAsk(context: Context): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU || !settings(context).on || com.justtrack.app.DemoMode.isOn(context)) return false
        if (context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) return false
        if (prefs(context).getBoolean(KEY_ASKED, false)) return false
        prefs(context).edit().putBoolean(KEY_ASKED, true).apply()
        return true
    }

    /** Local minutes since 1970, as tickets keep their times. */
    private fun nowLocal(): Long = LocalDateTime.now().let { it.toLocalDate().toEpochDay() * TicketAlerts.DAY + it.hour * 60 + it.minute }

    private fun millisOf(local: Long): Long =
        LocalDate.ofEpochDay(Math.floorDiv(local, TicketAlerts.DAY)).atStartOfDay().plusMinutes(Math.floorMod(local, TicketAlerts.DAY))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun shown(context: Context): Set<String> = prefs(context).getStringSet(KEY_SHOWN, emptySet()).orEmpty()

    private fun plan(context: Context, from: Long): List<TicketAlerts.Alert> {
        if (!AppPreferences(context).state.value.shows(Feature.TICKETS)) return emptyList()
        val tickets = TicketStore.flow(context).value.orEmpty()
        return TicketAlerts.plan(tickets, settings(context), from)
    }

    /** Arms the alarm for the next reminder, or clears it. Call after any change to tickets or settings. */
    fun sync(context: Context) {
        val app = context.applicationContext
        val am = (if (com.justtrack.app.DemoMode.isOn(app)) null else app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager) ?: return
        val done = shown(app)
        val next = plan(app, nowLocal()).firstOrNull { it.key !in done }
        if (next == null) { am.cancel(alarmIntent(app)); return }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millisOf(next.at).coerceAtLeast(System.currentTimeMillis() + 5_000L), alarmIntent(app))
    }

    internal fun fire(context: Context) {
        val app = context.applicationContext
        val now = nowLocal()
        val done = shown(app)
        val due = plan(app, now - STALE_MINUTES).filter { it.at <= now + 1 && it.key !in done }
        due.forEach { show(app, it) }
        // Keep the list short: only keys still to come or just gone.
        val keep = plan(app, now - TicketAlerts.DAY).map { it.key }.toSet()
        prefs(app).edit().putStringSet(KEY_SHOWN, (done + due.map { it.key }).filter { it in keep }.toSet()).apply()
        sync(app)
    }

    /** A sample, so the look can be checked from Settings. */
    fun test(context: Context) {
        val app = context.applicationContext
        val next = plan(app, nowLocal()).firstOrNull()
        show(app, next ?: TicketAlerts.Alert(0, 0, TicketAlerts.Kind.LEAVE, "Time to leave: Bus Delhi → Manali", "Leaves 21:15 · from Kashmere Gate ISBT · Seats 31, 32 · Tap for the QR"))
    }

    private fun show(app: Context, a: TicketAlerts.Alert) {
        val open = Notices.open(app, "justtrack://ticket?id=${a.ticketId}")
        val notification = Notices.builder(app, Notices.Channel.TICKETS, a.title, a.text, "Ticket reminder")
            .setContentIntent(open)
            .setCategory(androidx.core.app.NotificationCompat.CATEGORY_REMINDER)
            .apply { if (a.kind == TicketAlerts.Kind.LEAVE) addAction(Notices.openAction("Show ticket", open)) }
            .build()
        Notices.post(app, Notices.Channel.TICKETS, NoticeIds.of(NoticeIds.TICKET, a.ticketId * 4 + a.kind.ordinal), notification)
    }

    private fun alarmIntent(app: Context): PendingIntent =
        PendingIntent.getBroadcast(app, REQUEST_CODE, Intent(app, TicketReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

class TicketReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                TicketReminders.fire(context)
            } catch (_: Exception) {
                // Never crash over a reminder; the daily check arms it again.
            } finally {
                pending.finish()
            }
        }
    }
}

/** Settings → Reminders → Tickets: what to be told, and how early. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TicketReminderSettings(withPermission: (() -> Unit) -> Unit) {
    val context = LocalContext.current
    var s by remember { mutableStateOf(TicketReminders.settings(context)) }
    fun set(next: TicketAlerts.Settings) { s = next; TicketReminders.setSettings(context, next) }
    fun hm(min: Int) = "%d:%02d %s".format(if (min / 60 % 12 == 0) 12 else min / 60 % 12, min % 60, if (min < 12 * 60) "AM" else "PM")
    fun lead(min: Int) = if (min < 60) "$min min" else if (min % 60 == 0) "${min / 60} h" else "${min / 60} h ${min % 60}"

    @Composable
    fun Choices(label: String, options: List<Int>, value: Int, text: (Int) -> String, onPick: (Int) -> Unit) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { o -> FilterChip(selected = o == value, onClick = { onPick(o) }, label = { Text(text(o)) }) }
            }
        }
    }

    SettingSwitchRow(
        title = "Ticket reminders",
        subtitle = if (s.on) "Before each journey, stay and show in your tickets" else "Off",
        checked = s.on,
        onCheckedChange = { on -> if (on) withPermission { set(s.copy(on = true)) } else set(s.copy(on = false)) },
    )
    if (!s.on) return
    SettingSwitchRow(title = "The evening before", subtitle = "What's tomorrow: time, seats, where from", checked = s.dayBefore, onCheckedChange = { set(s.copy(dayBefore = it)) })
    if (s.dayBefore) Choices("At", listOf(18 * 60, 19 * 60, 20 * 60, 21 * 60, 22 * 60), s.dayBeforeMinute, ::hm) { set(s.copy(dayBeforeMinute = it)) }
    SettingSwitchRow(title = "Time to leave", subtitle = "With the ticket and its QR a tap away", checked = s.leaveBy, onCheckedChange = { set(s.copy(leaveBy = it)) })
    if (s.leaveBy) {
        Choices("Flights, before take-off", listOf(120, 150, 180, 240), s.flightLead, ::lead) { set(s.copy(flightLead = it)) }
        Choices("Trains", listOf(30, 45, 60, 90), s.trainLead, ::lead) { set(s.copy(trainLead = it)) }
        Choices("Buses", listOf(30, 45, 60, 90), s.busLead, ::lead) { set(s.copy(busLead = it)) }
        Choices("Shows and events", listOf(30, 45, 60, 90), s.eventLead, ::lead) { set(s.copy(eventLead = it)) }
    }
    SettingSwitchRow(title = "Stays", subtitle = "The morning of check-in, and of check-out", checked = s.stays, onCheckedChange = { set(s.copy(stays = it)) })
    if (s.stays) Choices("Morning at", listOf(7 * 60, 8 * 60, 9 * 60, 10 * 60), s.stayMorningMinute, ::hm) { set(s.copy(stayMorningMinute = it)) }
    SettingSwitchRow(title = "On the day of a late show", subtitle = "A morning note when a show starts after noon", checked = s.showDay, onCheckedChange = { set(s.copy(showDay = it)) })
    TextButton(onClick = { withPermission { TicketReminders.test(context) } }) { Text("Send a test reminder") }
}
