package com.justtrack.app.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.justtrack.app.MainActivity
import com.justtrack.app.R

/** The parts every notification is built from. */
internal object Notices {
    const val KEY_REPLY = "reply"

    /** [urgent] ones pop up on screen: a train about to leave can't wait in the shade. */
    enum class Channel(val id: String, val label: String, val about: String, val urgent: Boolean = false) {
        DAILY("daily_tracking_reminder", "Daily reminder", "Reminds you at your chosen times to log today's spends"),
        BILLS("subscription_renewal_alerts", "Subscriptions and bills", "When a subscription or bill is due"),
        SETTLE("settle_up_reminders", "Settle up", "Reminders you set about a friend"),
        QUIET("quiet_days", "Quiet days", "When nothing has been logged for a few days"),
        MONEY("budget_and_month", "Budget and monthly summary", "When most of the budget is used, and how last month went"),
        TRIPS("trips", "Trips", "What you spent today on a trip, and who owes you after it"),
        CARDS("cards_and_coupons", "Cards and coupons", "When a card runs low or a coupon is about to end"),
        JOBS("side_income", "Side income", "When a payment for your work is late"),
        CHATS("saved_chat_reminders", "Saved chats", "Reminders you set on saved AI chats"),
        LISTS("list_reminders", "Lists", "Reminders you set on things in your lists"),
        TICKETS("ticket_reminders", "Tickets", "Before a journey, a stay or a show in your tickets", urgent = true),
        ON_ME("on_me", "On me", "Things you said you'd do, before they're due, and things others said they'd do"),
    }

    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Amounts stay off the lock screen when the phone hides sensitive notifications; [lockScreen] shows there instead. */
    fun builder(context: Context, channel: Channel, title: String, text: String?, lockScreen: String): NotificationCompat.Builder {
        fun base() = NotificationCompat.Builder(context, channel.id)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(0xFF1F8A5B.toInt())
            .setAutoCancel(true)
        return base()
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(text?.let { NotificationCompat.BigTextStyle().bigText(it) })
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(base().setContentTitle(lockScreen).build())
    }

    /** True when it was shown. */
    fun post(context: Context, channel: Channel, id: Int, notification: Notification): Boolean {
        if (!allowed(context)) return false
        val manager = manager(context) ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channel.id, channel.label, if (channel.urgent) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT).apply { description = channel.about },
            )
        }
        manager.notify(id, notification)
        return true
    }

    fun cancel(context: Context, id: Int) {
        manager(context)?.cancel(id)
    }

    /** Opens the app at [link], such as justtrack://settle?name=Asha. */
    fun open(context: Context, link: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(link)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** A button that opens a screen. */
    fun openAction(label: String, target: PendingIntent): NotificationCompat.Action =
        NotificationCompat.Action.Builder(0, label, target).build()

    /**
     * A button that does something without opening the app. [link] says what, such as
     * "settled?name=Asha&net=124000". Changing records needs an unlocked phone.
     */
    fun doAction(context: Context, label: String, link: String, changesRecords: Boolean = true, replyHint: String? = null): NotificationCompat.Action {
        val intent = Intent(context, NoticeActionReceiver::class.java).setData(Uri.parse("justtrack-do://$link"))
        // Android writes the typed reply into the intent, so that one can't be immutable.
        val mutable = if (replyHint != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val immutable = if (replyHint == null) PendingIntent.FLAG_IMMUTABLE else 0
        val pending = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable or immutable)
        return NotificationCompat.Action.Builder(0, label, pending)
            .setAuthenticationRequired(changesRecords)
            .apply {
                if (replyHint != null) {
                    addRemoteInput(RemoteInput.Builder(KEY_REPLY).setLabel(replyHint).build())
                    setAllowGeneratedReplies(false)
                }
            }
            .build()
    }

    private fun manager(context: Context) = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
}

/** "settled?name=Asha%20K&net=100" with every value escaped. */
internal fun link(host: String, vararg params: Pair<String, Any?>): String {
    val query = params.filter { it.second != null }.joinToString("&") { (k, v) -> "$k=" + Uri.encode(v.toString()) }
    return if (query.isEmpty()) host else "$host?$query"
}
