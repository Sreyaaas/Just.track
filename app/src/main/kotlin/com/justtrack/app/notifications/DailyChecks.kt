package com.justtrack.app.notifications

import com.justtrack.app.data.local.getInstance
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.justtrack.app.data.local.NudgeStore
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.domain.CatchUp
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.NoticeText
import com.justtrack.app.domain.localDateOfMillis
import com.justtrack.app.domain.todayLocal
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** One evening alarm a day for checks that don't depend on the tracking reminder being on. */
object DailyChecks {
    private const val REQUEST_CODE = 4300
    private const val HOUR = 20
    private const val MINUTE = 30
    const val NOTIFICATION_ID = 4301
    const val LINK = "justtrack://catchup"

    fun schedule(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = (if (com.justtrack.app.DemoMode.isOn(appContext)) null else appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager) ?: return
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
        EveningNotices.check(context)
        SectionNotices.check(context)
        TrackerRepository(context.applicationContext).applyRecurringIous()
        ChatReminders.rearmAll(context)
        ListReminders.rearmAll(context)
        TicketReminders.sync(context)
        runCatching { OnMeReminders.syncAll(context) }
    }

    private suspend fun checkQuietDays(context: Context) {
        if (!NudgeStore.enabled(context)) return
        val repository = TrackerRepository(context)
        val logged = repository.latestLoggedMillis() ?: return
        // "Nothing spent" counts as having kept up.
        val last = maxOf(logged, NudgeStore.nothingSpentMillis(context))
        val now = System.currentTimeMillis()
        if (!CatchUp.shouldNudge(last, NudgeStore.lastNudgedMillis(context), now)) return
        val prefs = AppPreferences(context).state.value
        val builder = Notices.builder(
            context, Notices.Channel.QUIET, NoticeText.quietDays(localDateOfMillis(last), todayLocal()), "Tap to fill in the days you missed", "Quiet days",
        ).setContentIntent(Notices.open(context, LINK))
        CatchUp.regulars(repository.observeAllTransactions(null).first(), todayLocal(), limit = 2).forEach { regular ->
            val label = regular.name.take(16) + if (prefs.privacyBlurEnabled) "" else " " + MoneyFormat.format(regular.amountMinor, regular.currency)
            builder.addAction(Notices.doAction(context, label, link("regular", "name" to regular.name)))
        }
        builder.addAction(Notices.doAction(context, "Nothing spent", link("nothing"), changesRecords = false))
        if (Notices.post(context, Notices.Channel.QUIET, NOTIFICATION_ID, builder.build())) NudgeStore.setLastNudgedMillis(context, now)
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
