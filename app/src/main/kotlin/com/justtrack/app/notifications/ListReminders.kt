package com.justtrack.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TodoItemEntity
import com.justtrack.app.data.local.getInstance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** One optional reminder per list item. The time is kept with the item; this only arms the alarm and shows it. */
object ListReminders {
    private const val REQUEST_CODE = 4500
    private const val EXTRA_ID = "extra_item_id"
    private const val HOUR = 60L * 60 * 1000

    /** Arms, moves or clears the alarm to match [item]. */
    fun sync(context: Context, item: TodoItemEntity) {
        val at = item.remindAtMillis
        if (at == null || item.remindedAtMillis != null || item.isDone) cancel(context, item.id) else arm(context, item.id, at)
    }

    fun cancel(context: Context, id: Long) {
        alarmManager(context)?.cancel(alarmIntent(context, id))
        Notices.cancel(context, notificationId(id))
    }

    /** Alarms don't survive a reboot, an app update or some phones' battery savers. */
    suspend fun rearmAll(context: Context) {
        JustTrackDatabase.getInstance(context).todoDao().waitingForReminder().forEach { item ->
            item.remindAtMillis?.let { arm(context, item.id, it) }
        }
    }

    internal suspend fun fire(context: Context, intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_ID, 0L)?.takeIf { it != 0L } ?: return
        if (!AppPreferences(context).state.value.shows(Feature.LISTS)) return
        val dao = JustTrackDatabase.getInstance(context).todoDao()
        val item = dao.findItem(id) ?: return
        val at = item.remindAtMillis ?: return
        if (item.remindedAtMillis != null || item.isDone) return
        val now = System.currentTimeMillis()
        // Moved later after this alarm was set.
        if (at > now + 60_000L) return arm(context, id, at)
        dao.markReminded(id, now)
        val list = dao.findList(item.listId)
        show(context.applicationContext, item, list?.let { "${it.emoji.ifEmpty { "📝" }} ${it.name}" })
    }

    /** Ticks it off from the notification. */
    internal suspend fun done(context: Context, id: Long) {
        val dao = JustTrackDatabase.getInstance(context).todoDao()
        val item = dao.findItem(id) ?: return
        dao.setDone(id, true, System.currentTimeMillis())
        if (item.repeatDaily && !item.isDone) dao.addToStreak(id, 1)
        Notices.cancel(context, notificationId(id))
        com.justtrack.app.widget.JustTrackWidgetUpdater.refreshAllAsync(context)
    }

    /** Again in an hour. */
    internal suspend fun later(context: Context, id: Long) {
        val dao = JustTrackDatabase.getInstance(context).todoDao()
        val item = dao.findItem(id) ?: return
        val again = item.copy(remindAtMillis = System.currentTimeMillis() + HOUR, remindedAtMillis = null)
        dao.upsertItem(again)
        Notices.cancel(context, notificationId(id))
        sync(context, again)
    }

    private fun arm(context: Context, id: Long, atMillis: Long) {
        val at = atMillis.coerceAtLeast(System.currentTimeMillis() + 5_000L)
        alarmManager(context)?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(context, id))
    }

    private fun alarmIntent(context: Context, id: Long): PendingIntent {
        val appContext = context.applicationContext
        val intent = Intent(appContext, ListReminderReceiver::class.java).apply {
            // The data address keeps each item's alarm separate.
            data = Uri.parse("justtrack-list-item://$id")
            putExtra(EXTRA_ID, id)
        }
        return PendingIntent.getBroadcast(appContext, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun show(appContext: Context, item: TodoItemEntity, listName: String?) {
        val open = Notices.open(appContext, "justtrack://list?id=${item.listId}")
        val text = listOfNotNull(listName, item.note.trim().ifEmpty { null }).joinToString(" · ").ifEmpty { null }
        val notification = Notices.builder(appContext, Notices.Channel.LISTS, item.text, text, "List reminder")
            .setContentIntent(open)
            .addAction(Notices.doAction(appContext, "Done", link("list-done", "id" to item.id), changesRecords = false))
            .addAction(Notices.doAction(appContext, "In 1 hour", link("list-later", "id" to item.id), changesRecords = false))
            .build()
        Notices.post(appContext, Notices.Channel.LISTS, notificationId(item.id), notification)
    }

    // Clear of the ids the other notifications use.
    private fun notificationId(id: Long) = NoticeIds.of(NoticeIds.LIST, id)

    private fun alarmManager(context: Context) =
        (if (com.justtrack.app.DemoMode.isOn(context.applicationContext)) null else context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)
}

class ListReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ListReminders.fire(context, intent)
            } catch (_: Exception) {
                // Never crash over a reminder; the daily check arms it again.
            } finally {
                pending.finish()
            }
        }
    }
}
