package com.justtrack.app.notifications

import com.justtrack.app.data.local.getInstance
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.justtrack.app.MainActivity
import com.justtrack.app.R
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.NudgeStore
import com.justtrack.app.domain.CatchUp
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** One evening alarm a day for checks that don't depend on the tracking reminder being on. */
object DailyChecks {
    private const val REQUEST_CODE = 4300
    private const val HOUR = 20
    private const val MINUTE = 30
    private const val CHANNEL_ID = "quiet_days"
    private const val NOTIFICATION_ID = 4301

    fun schedule(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            Intent(appContext, DailyChecksReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val at = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, HOUR)
            set(Calendar.MINUTE, MINUTE)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 5_000L) add(Calendar.DAY_OF_YEAR, 1)
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.timeInMillis, pending)
    }

    suspend fun run(context: Context) {
        // Quiet days first: entries added automatically shouldn't count as you logging something.
        checkQuietDays(context)
        com.justtrack.app.data.TrackerRepository(context.applicationContext).applyRecurringIous()
        ChatReminders.rearmAll(context)
    }

    private suspend fun checkQuietDays(context: Context) {
        if (!NudgeStore.enabled(context)) return
        val last = JustTrackDatabase.getInstance(context).transactionDao().latestCreatedAtMillis()
        val now = System.currentTimeMillis()
        if (!CatchUp.shouldNudge(last, NudgeStore.lastNudgedMillis(context), now)) return
        val days = ((now - (last ?: now)) / (24L * 60 * 60 * 1000)).toInt()
        if (showQuietDaysNotification(context, days)) NudgeStore.setLastNudgedMillis(context, now)
    }

    private fun showQuietDaysNotification(context: Context, days: Int): Boolean {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Quiet days", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "A nudge when nothing has been logged for a few days"
                },
            )
        }
        val open = Intent(appContext, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = "justtrack://catchup".toUri()
            setPackage(appContext.packageName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            appContext,
            4302,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("$days days blank")
            .setContentText("Nothing spent, or forgot? Catch up in a few taps.")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFICATION_ID, notification)
        return true
    }
}

class DailyChecksReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        DailyChecks.schedule(context)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                DailyChecks.run(context)
            } catch (_: Exception) {
                // A missed check isn't worth crashing over; tomorrow's alarm tries again.
            } finally {
                pending.finish()
            }
        }
    }
}
