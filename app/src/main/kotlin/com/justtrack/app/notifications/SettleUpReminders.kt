package com.justtrack.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.PaymentStore
import com.justtrack.app.diagnostics.AppLog
import com.justtrack.app.domain.NoticeText
import com.justtrack.app.domain.SettleUp
import com.justtrack.app.domain.SettleUpPerson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Optional one-off reminders to settle up with a friend. Kept in their own preferences file
 * (friend name -> time), so no database change is needed. Each friend has at most one reminder.
 */
object SettleUpReminders {
    private const val PREFS = "just_track_settle_reminders"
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

    internal suspend fun fire(context: Context, intent: Intent?) {
        val name = intent?.getStringExtra(EXTRA_NAME) ?: return
        // It comes once Settle up is shown again.
        if (!AppPreferences(context).state.value.shows(Feature.SETTLE_UP)) return
        val appContext = context.applicationContext
        prefs(appContext).edit().remove(name).apply()
        show(appContext, name)
    }

    /** [name]'s balance outside trips, or null when there's nothing with them. */
    internal suspend fun person(context: Context, name: String): SettleUpPerson? =
        SettleUp.people(TrackerRepository(context).observeAllTransactions(null).first()).firstOrNull { it.personName.equals(name, ignoreCase = true) }

    /** Nothing is shown once you're even. */
    internal suspend fun show(context: Context, name: String) {
        val person = person(context, name) ?: return
        val prefs = AppPreferences(context).state.value
        val notice = NoticeText.settle(person, prefs.defaultCurrency, prefs.privacyBlurEnabled) ?: return
        val net = person.netOwedToYouMinor
        val theyOwe = net > 0L
        val screen = link("justtrack://settle", "name" to person.personName)
        val builder = Notices.builder(context, Notices.Channel.SETTLE, notice.title, notice.text, "Settle up reminder")
            .setContentIntent(Notices.open(context, screen))
        if (PaymentStore.enabled(context)) {
            builder.addAction(Notices.openAction(if (theyOwe) "Ask on WhatsApp" else "Pay", Notices.open(context, "$screen&ask=1")))
        }
        builder.addAction(Notices.doAction(context, if (theyOwe) "Got paid" else "Paid", link("settled", "name" to person.personName, "net" to net)))
        builder.addAction(Notices.doAction(context, "Tomorrow", link("settle-later", "name" to person.personName), changesRecords = false))
        Notices.post(context, Notices.Channel.SETTLE, notificationId(name), builder.build())
    }

    internal fun notificationId(name: String) = NoticeIds.of(NoticeIds.SETTLE_UP, (name.trim().lowercase().hashCode() and 0x7FFFFFFF).toLong())

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun alarmManager(context: Context) =
        (if (com.justtrack.app.DemoMode.isOn(context.applicationContext)) null else context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)
}

class SettleUpReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SettleUpReminders.fire(context, intent)
            } catch (e: Exception) {
                AppLog.w("Remind", "A settle up reminder failed", e)
            } finally {
                pending.finish()
            }
        }
    }
}
