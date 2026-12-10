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
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.UserPreferences
import com.justtrack.app.domain.MoneyFormat
import java.time.LocalDate
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object ReminderScheduler {
    private const val CHANNEL_ID = "daily_tracking_reminder"
    private const val SUBS_CHANNEL_ID = "subscription_renewal_alerts"
    private const val REQUEST_CODE_LEGACY = 4102
    private const val REQUEST_CODE_BASE = 4200
    private const val MAX_SLOTS = 10
    private const val NOTIFICATION_ID = 4103
    private const val NOTIFICATION_ID_SUBS = 4108
    private const val EXTRA_SLOT = "extra_reminder_slot"
    private const val EXTRA_HOUR = "extra_reminder_hour"
    private const val EXTRA_MINUTE = "extra_reminder_minute"
    private const val EXTRA_DAILY = "extra_reminder_daily"
    private const val SUBS_ONLY_HOUR = 9

    /**
     * Single entry point that (re)schedules every alarm from the current preferences.
     * Renewal alerts need an alarm even when the daily "track your spends" reminder is off,
     * so when only subscription alerts are on we keep one morning slot alive.
     */
    fun sync(context: Context, prefs: UserPreferences) {
        val dailyOn = prefs.reminderEnabled
        val subsOn = prefs.subscriptionsAndRecurringEnabled && prefs.subscriptionRenewalAlertsEnabled
        when {
            dailyOn -> scheduleAll(context, prefs.reminderTimes, daily = true)
            subsOn -> scheduleAll(context, listOf(SUBS_ONLY_HOUR to 0), daily = false)
            else -> cancelAll(context)
        }
    }

    /** Only the first slot of the day checks renewals, so multiple reminder times don't spam. */
    internal fun isRenewalCheckSlot(intent: Intent?): Boolean = (intent?.getIntExtra(EXTRA_SLOT, 0) ?: 0) == 0

    fun scheduleDaily(context: Context, hour: Int, minute: Int) {
        scheduleAll(context, listOf(hour to minute))
    }

    fun scheduleAll(context: Context, times: List<Pair<Int, Int>>, daily: Boolean = true) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelAll(appContext)

        val cleanTimes = times
            .map { (h, m) -> h.coerceIn(0, 23) to m.coerceIn(0, 59) }
            .distinct()
            .take(MAX_SLOTS)

        cleanTimes.forEachIndexed { index, (hour, minute) ->
            val intent = Intent(appContext, DailyReminderReceiver::class.java).apply {
                putExtra(EXTRA_SLOT, index)
                putExtra(EXTRA_HOUR, hour)
                putExtra(EXTRA_MINUTE, minute)
                putExtra(EXTRA_DAILY, daily)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                REQUEST_CODE_BASE + index,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                pendingIntent,
            )
        }
    }

    fun cancel(context: Context) {
        cancelAll(context)
    }

    fun cancelAll(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val legacyIntent = Intent(appContext, DailyReminderReceiver::class.java)
        PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_LEGACY,
            legacyIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )?.let { alarmManager.cancel(it) }

        for (i in 0 until MAX_SLOTS) {
            val intent = Intent(appContext, DailyReminderReceiver::class.java)
            PendingIntent.getBroadcast(
                appContext,
                REQUEST_CODE_BASE + i,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )?.let { alarmManager.cancel(it) }
        }
    }

    fun showNotification(context: Context) {
        val appContext = context.applicationContext
        if (!hasNotificationPermission(appContext)) return

        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Daily Tracking Reminder",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Reminds you at your chosen times to log today's expenses"
            }
            nm.createNotificationChannel(channel)
        }

        val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            appContext,
            4104,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val logExpenseIntent = Intent(appContext, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = "justtrack://entry?type=${TransactionType.EXPENSE.name}".toUri()
            setPackage(appContext.packageName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val logExpensePending = PendingIntent.getActivity(
            appContext,
            4105,
            logExpenseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Did you track your spends today?")
            .setContentText("Take 10 seconds to log today's cash, UPI, or trip expenses.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppPending)
            .setAutoCancel(true)
            .addAction(0, "Log Expense", logExpensePending)
            .addAction(0, "Open App", openAppPending)
            .build()

        nm.notify(NOTIFICATION_ID, notification)
    }

    fun showDueSubscriptionsNotification(
        context: Context,
        dueBills: List<RecurringBillEntity>,
    ) {
        if (dueBills.isEmpty()) return
        val appContext = context.applicationContext
        if (!hasNotificationPermission(appContext)) return

        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                SUBS_CHANNEL_ID,
                "Subscriptions & Bill Renewals",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Alerts you when subscriptions or recurring bills like Rent are due"
            }
            nm.createNotificationChannel(channel)
        }

        val todayEpoch = LocalDate.now().toEpochDay()
        val summary = dueBills.take(3).joinToString(" • ") { bill ->
            val diff = bill.nextDueEpochDay - todayEpoch
            val whenText = when {
                diff < 0L -> "overdue"
                diff == 0L -> "today"
                diff == 1L -> "tomorrow"
                else -> "in ${diff}d"
            }
            "${bill.name} (${MoneyFormat.formatCompact(bill.amountMinor, bill.currency)}) $whenText"
        }

        val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            appContext,
            4109,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (dueBills.size == 1) {
            "Upcoming renewal: ${dueBills.first().name}"
        } else {
            "${dueBills.size} subscriptions & bills due soon"
        }

        val notification = NotificationCompat.Builder(appContext, SUBS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppPending)
            .setAutoCancel(true)
            .build()

        nm.notify(NOTIFICATION_ID_SUBS, notification)
    }

    private fun hasNotificationPermission(appContext: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }
}

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = AppPreferences(context).state.value
        if (prefs.reminderEnabled) {
            ReminderScheduler.showNotification(context)
        }
        // Re-arm the next day's alarms first (setAndAllowWhileIdle is one-shot).
        ReminderScheduler.sync(context, prefs)

        val subsOn = prefs.subscriptionsAndRecurringEnabled && prefs.subscriptionRenewalAlertsEnabled
        if (subsOn && ReminderScheduler.isRenewalCheckSlot(intent)) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val todayEpoch = LocalDate.now().toEpochDay()
                    val activeBills = JustTrackDatabase.getInstance(context)
                        .recurringBillDao()
                        .getActive()
                    val dueSoon = activeBills.filter { bill ->
                        bill.nextDueEpochDay <= todayEpoch + bill.reminderDaysBefore.coerceAtLeast(0)
                    }
                    if (dueSoon.isNotEmpty()) {
                        ReminderScheduler.showDueSubscriptionsNotification(context, dueSoon)
                    }
                } catch (_: Exception) {
                    // Never crash a broadcast receiver over a reminder.
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        ReminderScheduler.sync(context, AppPreferences(context).state.value)
        SettleUpReminders.rearmAll(context)
        DailyChecks.schedule(context)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ChatReminders.rearmAll(context)
            } catch (_: Exception) {
                // The daily check arms them again.
            } finally {
                pending.finish()
            }
        }
    }
}
