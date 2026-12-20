package com.justtrack.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import com.justtrack.app.domain.OnMe
import com.justtrack.app.domain.OnMeItem
import com.justtrack.app.domain.OnMeState
import com.justtrack.app.domain.OnMeWay
import com.justtrack.app.ui.onme.OnMeStore
import com.justtrack.app.ui.onme.phoneClock
import com.justtrack.app.ui.onme.whenLabel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * On me's reminders: one alarm per promise, set for its next nudge ([OnMe.nextNudge]). Each nudge is shown
 * once and the alarm moves on to the next; Done, Tonight and Tomorrow work from the notification.
 */
object OnMeReminders {
    private const val REQUEST_CODE = 4600
    private const val EXTRA_ID = "extra_on_me_id"

    private fun on(context: Context) = AppPreferences(context).state.value.shows(Feature.ON_ME)

    /** Arms every promise's next nudge; clears the ones with none. */
    fun syncAll(context: Context) {
        val items = OnMeStore.all(context)
        val showing = on(context)
        items.forEach { item ->
            val next = if (showing) OnMe.nextNudge(item, phoneClock) else null
            if (next == null) cancelAlarm(context, item.id) else arm(context, item.id, next)
            if (item.state == OnMeState.DONE) Notices.cancel(context, notificationId(item.id))
        }
    }

    fun cancel(context: Context, id: Long) {
        cancelAlarm(context, id)
        Notices.cancel(context, notificationId(id))
    }

    internal fun fire(context: Context, intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_ID, 0L)?.takeIf { it != 0L } ?: return
        if (!on(context)) return
        val item = OnMeStore.find(context, id) ?: return
        val due = OnMe.nextNudge(item, phoneClock) ?: return
        val now = System.currentTimeMillis()
        // Moved later after this alarm was set.
        if (due > now + 60_000L) return arm(context, id, due)
        val shown = item.copy(nudgedAtMillis = now)
        show(context.applicationContext, shown)
        // Saving re-arms the next one in the sequence.
        OnMeStore.put(context, shown)
    }

    internal fun done(context: Context, id: Long) {
        val item = OnMeStore.find(context, id) ?: return
        OnMeStore.done(context, id)
        Notices.cancel(context, notificationId(id))
        // A gentle second step: tell whoever asked.
        if (item.way == OnMeWay.ON_ME && item.who.isNotBlank()) showTell(context.applicationContext, item)
    }

    /** "tonight", "tomorrow" or "later" (a few days, for something you're waiting on). */
    internal fun snooze(context: Context, id: Long, until: String) {
        val item = OnMeStore.find(context, id) ?: return
        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()
        val at = when (until) {
            "tonight" -> now.toLocalDate().atTime(OnMe.TONIGHT / 60, 0).let { if (it.isAfter(now.plusMinutes(30))) it else now.plusHours(2) }
            "later" -> now.toLocalDate().plusDays(OnMe.FOLLOW_UP_DAYS).atTime(10, 0)
            else -> now.toLocalDate().plusDays(1).atTime(OnMe.MORNING / 60, 0)
        }.atZone(zone).toInstant().toEpochMilli()
        val moved = if (until == "later") item.copy(followUpDay = LocalDate.now().plusDays(OnMe.FOLLOW_UP_DAYS).toEpochDay(), snoozedUntilMillis = null)
        else item.copy(snoozedUntilMillis = at)
        Notices.cancel(context, notificationId(id))
        OnMeStore.put(context, moved)
    }

    private fun show(appContext: Context, item: OnMeItem) {
        val open = Notices.open(appContext, "justtrack://onme?id=${item.id}")
        val today = LocalDate.now().toEpochDay()
        val theirs = item.state == OnMeState.WAITING || item.way == OnMeWay.ON_THEM
        val title = if (theirs) OnMe.followUpQuestion(item) else item.what
        val text = if (theirs) item.what.takeIf { item.state == OnMeState.WAITING } else listOfNotNull(
            item.who.takeIf { it.isNotBlank() }?.let { "For $it" },
            whenLabel(item, today),
            item.note.trim().lines().firstOrNull()?.takeIf { it.isNotBlank() },
        ).joinToString(" · ").ifEmpty { null }
        val builder = Notices.builder(appContext, Notices.Channel.ON_ME, title, text, "Something on you")
            .setContentIntent(open)
        if (theirs) {
            builder.addAction(Notices.doAction(appContext, if (item.way == OnMeWay.ON_THEM) "They did it" else "Heard back", link("onme-done", "id" to item.id), changesRecords = false))
            builder.addAction(Notices.doAction(appContext, "Ask in ${OnMe.FOLLOW_UP_DAYS} days", link("onme-later", "id" to item.id, "until" to "later"), changesRecords = false))
        } else {
            builder.addAction(Notices.doAction(appContext, "Done", link("onme-done", "id" to item.id), changesRecords = false))
            if (item.link.isNotBlank()) {
                val uri = Uri.parse(if (item.link.startsWith("http", true)) item.link else "https://${item.link}")
                val view = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val pending = PendingIntent.getActivity(appContext, item.id.toInt(), view, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                builder.addAction(Notices.openAction("Open link", pending))
            } else {
                val evening = LocalDateTime.now().hour < OnMe.TONIGHT / 60 - 1
                builder.addAction(Notices.doAction(appContext, if (evening) "Tonight" else "In 2 hours", link("onme-later", "id" to item.id, "until" to "tonight"), changesRecords = false))
            }
            builder.addAction(Notices.doAction(appContext, "Tomorrow", link("onme-later", "id" to item.id, "until" to "tomorrow"), changesRecords = false))
        }
        Notices.post(appContext, Notices.Channel.ON_ME, notificationId(item.id), builder.build())
    }

    /** After Done from a reminder: "Tell Vishal" opens the share sheet with the message ready. */
    private fun showTell(appContext: Context, item: OnMeItem) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, OnMe.doneMessage(item))
        val chooser = Intent.createChooser(send, "Tell ${item.who}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(appContext, item.id.toInt() xor 0x5a5a, chooser, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = Notices.builder(appContext, Notices.Channel.ON_ME, "Done ✅ Tell ${item.who}?", item.what, "Done")
            .setContentIntent(pending)
            .addAction(Notices.openAction("Tell ${item.who}", pending))
            .setTimeoutAfter(30 * 60 * 1000L)
            .build()
        Notices.post(appContext, Notices.Channel.ON_ME, notificationId(item.id), notification)
    }

    private fun arm(context: Context, id: Long, atMillis: Long) {
        val at = atMillis.coerceAtLeast(System.currentTimeMillis() + 5_000L)
        alarmManager(context)?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(context, id))
    }

    private fun cancelAlarm(context: Context, id: Long) {
        alarmManager(context)?.cancel(alarmIntent(context, id))
    }

    private fun alarmIntent(context: Context, id: Long): PendingIntent {
        val appContext = context.applicationContext
        val intent = Intent(appContext, OnMeReminderReceiver::class.java).apply {
            // The data address keeps each promise's alarm separate.
            data = Uri.parse("justtrack-on-me://$id")
            putExtra(EXTRA_ID, id)
        }
        return PendingIntent.getBroadcast(appContext, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun notificationId(id: Long) = NoticeIds.of(NoticeIds.ON_ME, id)

    private fun alarmManager(context: Context) =
        (if (com.justtrack.app.DemoMode.isOn(context.applicationContext)) null else context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)
}

class OnMeReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                OnMeReminders.fire(context, intent)
            } catch (_: Exception) {
                // Never crash over a reminder; the daily check arms it again.
            } finally {
                pending.finish()
            }
        }
    }
}
