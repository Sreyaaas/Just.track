package com.justtrack.app.notifications

import com.justtrack.app.domain.mySpendIn
import com.justtrack.app.data.local.getInstance
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.UserPreferences
import com.justtrack.app.data.local.NudgeStore
import com.justtrack.app.diagnostics.AppLog
import com.justtrack.app.domain.NoticeText
import com.justtrack.app.domain.isBetweenOthers
import com.justtrack.app.domain.mySpendMinor
import com.justtrack.app.domain.todayLocal
import com.justtrack.app.domain.toEpochDay
import com.justtrack.app.widget.monthPace
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object ReminderScheduler {
    private const val REQUEST_CODE_LEGACY = 4102
    private const val REQUEST_CODE_BASE = 4200
    private const val MAX_SLOTS = 10
    const val NOTIFICATION_ID = 4103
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
        val alarmManager = (if (com.justtrack.app.DemoMode.isOn(appContext)) null else appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager) ?: return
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
        val alarmManager = (if (com.justtrack.app.DemoMode.isOn(appContext)) null else appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager) ?: return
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

    /** The daily reminder: what you logged today, what's left, and a box to type a spend into. */
    suspend fun showNotification(context: Context, onlyIfWanted: Boolean = false) {
        if (onlyIfWanted && NudgeStore.nothingSpentOn(context, LocalDate.now())) return
        val prefs = AppPreferences(context).state.value
        val today = LocalDate.now().toEpochDay()
        val spent = JustTrackDatabase.getInstance(context).transactionDao().observeInPeriod(today, today, null).first()
            .filter { it.type == TransactionType.EXPENSE && !it.isBetweenOthers }
        val pace = monthPace(context, prefs, accountId = null)
        val notice = NoticeText.daily(spent.sumOf { it.mySpendIn(prefs.defaultCurrency) }, spent.size, pace?.safePerDayMinor, prefs.defaultCurrency, prefs.privacyBlurEnabled)
        val builder = Notices.builder(context, Notices.Channel.DAILY, notice.title, notice.text, "Daily reminder")
            .setContentIntent(Notices.open(context, NoticeActions.ADD_LINK))
            // Already logging today, so no need to buzz.
            .setSilent(spent.isNotEmpty())
            .addAction(Notices.doAction(context, "Type it", link("log"), replyHint = "chai 20"))
        if (spent.isEmpty()) builder.addAction(Notices.doAction(context, "Nothing today", link("nothing"), changesRecords = false))
        Notices.post(context, Notices.Channel.DAILY, NOTIFICATION_ID, builder.build())
    }
}

/** One notification per bill that's due soon. */
internal object BillNotices {
    const val LINK = "justtrack://bills"

    fun notificationId(billId: Long) = NoticeIds.of(NoticeIds.BILL, billId)

    fun refundNoticeId(refundId: Long) = NoticeIds.of(NoticeIds.REFUND, refundId)

    /** On the expected day, then every third day until it's marked as received. */
    suspend fun showRefunds(context: Context) {
        val today = todayLocal()
        val prefs = AppPreferences(context).state.value
        JustTrackDatabase.getInstance(context).refundDao().getWaiting()
            .filter { (today.toEpochDay() - it.expectedEpochDay).let { late -> late >= 0L && late % REFUND_EVERY_DAYS == 0L } }
            .forEach { refund ->
                val notice = NoticeText.refund(refund, today, prefs.privacyBlurEnabled)
                val id = refundNoticeId(refund.id)
                Notices.post(
                    context, Notices.Channel.BILLS, id,
                    Notices.builder(context, Notices.Channel.BILLS, notice.title, notice.text, "A refund is due")
                        .setContentIntent(Notices.open(context, LINK))
                        .addAction(Notices.doAction(context, "It came", link("refund-came", "id" to refund.id)))
                        .addAction(Notices.doAction(context, "Not yet", link("later", "notice" to id), changesRecords = false))
                        .build(),
                )
            }
    }

    private fun showTrial(context: Context, bill: com.justtrack.app.data.local.RecurringBillEntity, masked: Boolean) {
        val today = todayLocal()
        val notice = NoticeText.trial(bill, today, masked)
        val builder = Notices.builder(context, Notices.Channel.BILLS, notice.title, notice.text, "A free trial is ending")
            .setContentIntent(Notices.open(context, LINK))
        if (bill.nextDueEpochDay < today.toEpochDay()) {
            builder.addAction(Notices.doAction(context, "Yes, log it", link("bill-paid", "id" to bill.id, "due" to bill.nextDueEpochDay)))
                .addAction(Notices.doAction(context, "No, I cancelled", link("trial-cancelled", "id" to bill.id)))
        } else {
            builder.addAction(Notices.doAction(context, "I cancelled it", link("trial-cancelled", "id" to bill.id)))
                .addAction(Notices.doAction(context, "Keep it", link("trial-keep", "id" to bill.id)))
        }
        Notices.post(context, Notices.Channel.BILLS, notificationId(bill.id), builder.build())
    }

    private const val REFUND_EVERY_DAYS = 3L

    suspend fun showDue(context: Context) {
        val today = todayLocal()
        val prefs = AppPreferences(context).state.value
        JustTrackDatabase.getInstance(context).recurringBillDao().getActive()
            .filter { it.nextDueEpochDay <= today.toEpochDay() + it.reminderDaysBefore.coerceAtLeast(0) }
            .forEach { bill ->
                if (bill.isTrial) return@forEach showTrial(context, bill, prefs.privacyBlurEnabled)
                val notice = NoticeText.bill(bill, today, prefs.privacyBlurEnabled)
                val id = notificationId(bill.id)
                Notices.post(
                    context, Notices.Channel.BILLS, id,
                    Notices.builder(context, Notices.Channel.BILLS, notice.title, notice.text, "A bill is due")
                        .setContentIntent(Notices.open(context, LINK))
                        .addAction(Notices.doAction(context, "Paid", link("bill-paid", "id" to bill.id, "due" to bill.nextDueEpochDay)))
                        // It comes back by itself tomorrow while it's still due.
                        .addAction(Notices.doAction(context, "Tomorrow", link("later", "notice" to id), changesRecords = false))
                        .build(),
                )
            }
    }
}

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = AppPreferences(context).state.value
        // Re-arm the next day's alarms first (setAndAllowWhileIdle is one-shot).
        ReminderScheduler.sync(context, prefs)

        val billsOn = prefs.subscriptionsAndRecurringEnabled && prefs.subscriptionRenewalAlertsEnabled
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (prefs.reminderEnabled) ReminderScheduler.showNotification(context, onlyIfWanted = true)
                if (billsOn && ReminderScheduler.isRenewalCheckSlot(intent)) {
                    BillNotices.showDue(context)
                    BillNotices.showRefunds(context)
                }
            } catch (e: Exception) {
                AppLog.w("Remind", "The daily reminder failed", e)
            } finally {
                pendingResult.finish()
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
        runCatching { TicketReminders.sync(context) }
        runCatching { OnMeReminders.syncAll(context) }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ChatReminders.rearmAll(context)
                ListReminders.rearmAll(context)
            } catch (_: Exception) {
                // The daily check arms them again.
            } finally {
                pending.finish()
            }
        }
    }
}
