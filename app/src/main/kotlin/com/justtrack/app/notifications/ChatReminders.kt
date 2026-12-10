package com.justtrack.app.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.justtrack.app.OpenChatActivity
import com.justtrack.app.R
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.domain.AiApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** One optional reminder per saved chat. The time is kept with the chat; this only arms the alarm. */
object ChatReminders {
    private const val CHANNEL_ID = "saved_chat_reminders"
    private const val REQUEST_CODE = 4400
    private const val EXTRA_ID = "extra_chat_id"

    /** Arms, moves or clears the alarm to match [chat]. */
    fun sync(context: Context, chat: SavedChatEntity) {
        val at = chat.remindAtMillis
        if (at == null || chat.remindedAtMillis != null) cancel(context, chat.id) else arm(context, chat.id, at)
    }

    fun cancel(context: Context, id: Long) {
        alarmManager(context)?.cancel(alarmIntent(context, id))
        notificationManager(context)?.cancel(notificationId(id))
    }

    /** Alarms don't survive a reboot, an app update or some phones' battery savers. */
    suspend fun rearmAll(context: Context) {
        JustTrackDatabase.getInstance(context).savedChatDao().waitingForReminder().forEach { chat ->
            chat.remindAtMillis?.let { arm(context, chat.id, it) }
        }
    }

    internal suspend fun fire(context: Context, intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_ID, 0L)?.takeIf { it != 0L } ?: return
        val dao = JustTrackDatabase.getInstance(context).savedChatDao()
        val chat = dao.findById(id) ?: return
        val now = System.currentTimeMillis()
        val at = chat.remindAtMillis ?: return
        if (chat.remindedAtMillis != null) return
        // The reminder was moved later after this alarm was set.
        if (at > now + 60_000L) return arm(context, id, at)
        dao.markReminded(id, now)
        show(context.applicationContext, chat)
        com.justtrack.app.widget.JustTrackWidgetUpdater.refreshAllAsync(context)
    }

    private fun arm(context: Context, id: Long, atMillis: Long) {
        val at = atMillis.coerceAtLeast(System.currentTimeMillis() + 5_000L)
        alarmManager(context)?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(context, id))
    }

    private fun alarmIntent(context: Context, id: Long): PendingIntent {
        val appContext = context.applicationContext
        val intent = Intent(appContext, ChatReminderReceiver::class.java).apply {
            // The data address keeps each chat's alarm separate from the others.
            data = Uri.parse("justtrack-chat://$id")
            putExtra(EXTRA_ID, id)
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun show(appContext: Context, chat: SavedChatEntity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = notificationManager(appContext) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Saved chats", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Reminders you set on saved AI chats"
                },
            )
        }
        val open = PendingIntent.getActivity(
            appContext,
            REQUEST_CODE,
            OpenChatActivity.intent(appContext, chat),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val app = AiApp.fromUrl(chat.url)
        val where = if (app == AiApp.OTHER) "Tap to open the chat" else "Tap to open it in ${app.label}"
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(chat.title)
            .setContentText(chat.notes.ifBlank { where })
            .setStyle(NotificationCompat.BigTextStyle().bigText(chat.notes.ifBlank { where }))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(notificationId(chat.id), notification)
    }

    // Well clear of the fixed ids the other notifications use.
    private fun notificationId(id: Long) = 1_000_000 + (id % 1_000_000).toInt()

    private fun alarmManager(context: Context) =
        context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    private fun notificationManager(context: Context) =
        context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
}

class ChatReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ChatReminders.fire(context, intent)
            } catch (_: Exception) {
                // Never crash over a reminder; the daily check tries again.
            } finally {
                pending.finish()
            }
        }
    }
}
