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
import com.justtrack.app.MainActivity
import com.justtrack.app.R

/**
 * Optional one-off reminders to settle up with a friend. Kept in their own preferences file
 * (friend name -> time), so no database change is needed. Each friend has at most one reminder.
 */
object SettleUpReminders {
    private const val PREFS = "just_track_settle_reminders"
    private const val CHANNEL_ID = "settle_up_reminders"
    private const val EXTRA_NAME = "extra_settle_name"
    private const val REQUEST_CODE = 4300

    /** Friend name (as shown) -> reminder time in epoch millis. */
    fun all(context: Context): Map<String, Long> =
        prefs(context).all.mapNotNull { (key, value) ->
            val millis = (value as? Long) ?: return@mapNotNull null
            key to millis
        }.toMap()

    fun timeFor(context: Context, name: String): Long? =
        all(context).entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    fun set(context: Context, name: String, atMillis: Long) {
        cancel(context, name)
        prefs(context).edit().putLong(name, atMillis).apply()
        arm(context, name, atMillis)
    }

    fun cancel(context: Context, name: String) {
        val prefs = prefs(context)
        val keys = prefs.all.keys.filter { it.equals(name, ignoreCase = true) }
        val editor = prefs.edit()
        keys.forEach { key ->
            alarmManager(context)?.cancel(pendingIntent(context, key))
            editor.remove(key)
        }
        editor.apply()
    }

    /** Re-arms every saved reminder; alarms don't survive a reboot or an app update. */
    fun rearmAll(context: Context) {
        all(context).forEach { (name, millis) -> arm(context, name, millis) }
    }

    private fun arm(context: Context, name: String, atMillis: Long) {
        val am = alarmManager(context) ?: return
        val at = atMillis.coerceAtLeast(System.currentTimeMillis() + 5_000L)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent(context, name))
    }

    private fun pendingIntent(context: Context, name: String): PendingIntent {
        val appContext = context.applicationContext
        val intent = Intent(appContext, SettleUpReminderReceiver::class.java).apply {
            // The data URI keeps each friend's alarm separate from the others.
            data = Uri.Builder().scheme("justtrack-settle").appendPath(name.lowercase()).build()
            putExtra(EXTRA_NAME, name)
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    internal fun fire(context: Context, intent: Intent?) {
        val name = intent?.getStringExtra(EXTRA_NAME) ?: return
        val appContext = context.applicationContext
        prefs(appContext).edit().remove(name).apply()
        show(appContext, name)
    }

    private fun show(appContext: Context, name: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Settle-Up reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Reminders you set to settle up with a friend"
                },
            )
        }
        val open = PendingIntent.getActivity(
            appContext,
            REQUEST_CODE + 1,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Settle up with $name")
            .setContentText("You asked to be reminded. Open Friend Settle-Up to see what's left.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(REQUEST_CODE + (name.lowercase().hashCode() and 0x3FF), notification)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun alarmManager(context: Context) =
        context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
}

class SettleUpReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        SettleUpReminders.fire(context, intent)
    }
}
