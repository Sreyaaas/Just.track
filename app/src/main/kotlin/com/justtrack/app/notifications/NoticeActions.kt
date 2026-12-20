package com.justtrack.app.notifications

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.app.RemoteInput
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.NudgeStore
import com.justtrack.app.data.local.SettledTxState
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.UndoEntry
import com.justtrack.app.data.local.UndoJournal
import com.justtrack.app.data.local.UndoKind
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.data.undo
import com.justtrack.app.diagnostics.AppLog
import com.justtrack.app.domain.CatchUp
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.QuickNote
import com.justtrack.app.widget.JustTrackWidgetUpdater
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the buttons on notifications do. Everything that writes a record leaves an Undo behind. */
internal object NoticeActions {
    private const val DAY_MILLIS = 24L * 60 * 60 * 1000

    suspend fun run(context: Context, action: Uri, reply: String?) {
        fun text(key: String) = action.param(key)
        fun long(key: String) = text(key)?.toLongOrNull()
        when (action.host) {
            "settled" -> settled(context, text("name") ?: return, long("net") ?: return)
            "settle-later" -> {
                val name = text("name") ?: return
                SettleUpReminders.set(context, name, System.currentTimeMillis() + DAY_MILLIS)
                Notices.cancel(context, SettleUpReminders.notificationId(name))
            }
            "bill-paid" -> billPaid(context, long("id") ?: return, long("due") ?: return)
            "trial-cancelled", "trial-keep", "trial-back" -> trial(context, long("id") ?: return, action.host.orEmpty())
            "refund-came" -> refundCame(context, long("id") ?: return)
            "later" -> Notices.cancel(context, long("notice")?.toInt() ?: return)
            "log" -> logReply(context, reply.orEmpty())
            "regular" -> logRegular(context, text("name") ?: return)
            "nothing" -> {
                NudgeStore.setNothingSpent(context, LocalDate.now())
                Notices.cancel(context, ReminderScheduler.NOTIFICATION_ID)
                Notices.cancel(context, DailyChecks.NOTIFICATION_ID)
            }
            "list-done" -> ListReminders.done(context, long("id") ?: return)
            "list-later" -> ListReminders.later(context, long("id") ?: return)
            "onme-done" -> OnMeReminders.done(context, long("id") ?: return)
            "onme-later" -> OnMeReminders.snooze(context, long("id") ?: return, text("until") ?: "tomorrow")
            "chat-later" -> ChatReminders.snooze(context, long("id") ?: return, tonight = text("when") == "tonight")
            "undo" -> {
                val journal = UndoJournal.get(context)
                long("id")?.let { id ->
                    journal.find(id)?.let { TrackerRepository(context).undo(it) }
                    journal.remove(id)
                }
                Notices.cancel(context, long("notice")?.toInt() ?: return)
            }
            "unlog" -> {
                val repository = TrackerRepository(context)
                text("ids").orEmpty().split(",").mapNotNull { it.toLongOrNull() }.forEach { repository.deleteTransaction(it) }
                Notices.cancel(context, long("notice")?.toInt() ?: return)
            }
        }
        JustTrackWidgetUpdater.refreshAll(context)
    }

    private suspend fun settled(context: Context, name: String, shownNet: Long) {
        val person = SettleUpReminders.person(context, name)
        val id = SettleUpReminders.notificationId(name)
        // The balance moved since this was shown, so let them look at the new one first.
        if (person == null || person.netOwedToYouMinor != shownNet) {
            Notices.cancel(context, id)
            SettleUpReminders.show(context, name)
            return
        }
        val prefs = AppPreferences(context).state.value
        val currency = prefs.defaultCurrency
        val repository = TrackerRepository(context)
        val money = MoneyFormat.format(abs(shownNet), currency, masked = prefs.privacyBlurEnabled)
        if (shownNet < 0L) {
            val paid = repository.addFriendEntry(name, -shownNet, currency, theyOweMe = true, note = "Paid back $name", dateEpochDay = LocalDate.now().toEpochDay())
            done(context, Notices.Channel.SETTLE, id, "Paid $name $money", "You're even now", link("unlog", "ids" to paid, "notice" to id), SETTLE_LINK)
            return
        }
        val outcome = repository.settleFriendExpenseReduction(name, shownNet)
        if (outcome.appliedMinor <= 0L) {
            // Older entries without a split can only be settled by hand.
            done(context, Notices.Channel.SETTLE, id, "Couldn't settle this one here", "Tap to record it in Settle up", null, SETTLE_LINK)
            return
        }
        val journal = UndoJournal.get(context)
        val entry = UndoEntry(
            id = journal.newId(),
            kind = UndoKind.FRIEND_SETTLEMENT,
            createdAtMillis = System.currentTimeMillis(),
            title = name,
            amountMinor = outcome.appliedMinor,
            currency = currency,
            personName = name,
            txBefore = outcome.preSettlementSnapshots.map { SettledTxState.of(it) },
            txAfter = outcome.postSettlementSnapshots.map { SettledTxState.of(it) },
        )
        journal.add(entry)
        val got = MoneyFormat.format(outcome.appliedMinor, currency, masked = prefs.privacyBlurEnabled)
        val left = shownNet - outcome.appliedMinor
        val text = if (left == 0L) "You're even now" else "${MoneyFormat.format(left, currency, masked = prefs.privacyBlurEnabled)} left"
        done(context, Notices.Channel.SETTLE, id, "Got $got from $name", text, link("undo", "id" to entry.id, "notice" to id), SETTLE_LINK)
    }

    private suspend fun billPaid(context: Context, billId: Long, dueEpochDay: Long) {
        val notice = BillNotices.notificationId(billId)
        val bill = JustTrackDatabase.getInstance(context).recurringBillDao().findById(billId)
        // Already paid or moved in the app since this was shown.
        if (bill == null || bill.nextDueEpochDay != dueEpochDay) return Notices.cancel(context, notice)
        val repository = TrackerRepository(context)
        val today = LocalDate.now().toEpochDay()
        val logged = repository.saveTransaction(
            accountId = bill.accountId,
            categoryId = bill.categoryId,
            type = TransactionType.EXPENSE,
            amountMinor = bill.amountMinor,
            currency = bill.currency,
            dateEpochDay = today,
            description = bill.name,
        )
        val states = repository.advanceRecurringBill(bill.id, today) ?: return
        val journal = UndoJournal.get(context)
        val entry = UndoEntry(
            id = journal.newId(),
            kind = UndoKind.BILL_PAYMENT,
            createdAtMillis = System.currentTimeMillis(),
            title = bill.name,
            amountMinor = bill.amountMinor,
            currency = bill.currency,
            billBefore = states.first,
            billAfter = states.second,
            loggedTransactionId = logged,
        )
        journal.add(entry)
        val next = LocalDate.ofEpochDay(states.second.nextDueEpochDay).format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.US))
        done(
            context, Notices.Channel.BILLS, notice, "Paid ${bill.name}", "Logged for today. Next due $next",
            link("undo", "id" to entry.id, "notice" to notice), BillNotices.LINK,
        )
    }

    private suspend fun trial(context: Context, billId: Long, what: String) {
        val notice = BillNotices.notificationId(billId)
        val dao = JustTrackDatabase.getInstance(context).recurringBillDao()
        val bill = dao.findById(billId) ?: return Notices.cancel(context, notice)
        if (what == "trial-back") {
            dao.upsert(bill.copy(isActive = true, isTrial = true))
            return Notices.cancel(context, notice)
        }
        // Already answered in the app since this was shown.
        if (!bill.isTrial || !bill.isActive) return Notices.cancel(context, notice)
        val cancelled = what == "trial-cancelled"
        dao.upsert(if (cancelled) bill.copy(isActive = false) else bill.copy(isTrial = false))
        val undo = link("trial-back", "id" to bill.id)
        val first = LocalDate.ofEpochDay(bill.nextDueEpochDay).format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.US))
        if (cancelled) {
            done(context, Notices.Channel.BILLS, notice, "Marked ${bill.name} as cancelled", "No more reminders about it", undo, BillNotices.LINK)
        } else {
            done(context, Notices.Channel.BILLS, notice, "Keeping ${bill.name}", "First payment $first", undo, BillNotices.LINK)
        }
    }

    private suspend fun refundCame(context: Context, refundId: Long) {
        val notice = BillNotices.refundNoticeId(refundId)
        val db = JustTrackDatabase.getInstance(context)
        val refund = db.refundDao().findById(refundId)
        val repository = TrackerRepository(context)
        val today = LocalDate.now().toEpochDay()
        if (refund == null || !repository.markRefundReceived(refundId, today)) return Notices.cancel(context, notice)
        val category = db.categoryDao().getAll().firstOrNull { it.type == CategoryType.INCOME && !it.isArchived && it.name.contains("refund", ignoreCase = true) }
        val logged = repository.saveTransaction(
            accountId = db.accountDao().getAll().firstOrNull()?.id ?: 1L,
            categoryId = category?.id,
            type = TransactionType.INCOME,
            amountMinor = refund.amountMinor,
            currency = refund.currency,
            dateEpochDay = today,
            description = "Refund: ${refund.title}",
        )
        val journal = UndoJournal.get(context)
        val entry = UndoEntry(
            id = journal.newId(),
            kind = UndoKind.REFUND,
            createdAtMillis = System.currentTimeMillis(),
            title = refund.title,
            amountMinor = refund.amountMinor,
            currency = refund.currency,
            refundId = refund.id,
            loggedTransactionId = logged,
        )
        journal.add(entry)
        val money = MoneyFormat.format(refund.amountMinor, refund.currency, masked = AppPreferences(context).state.value.privacyBlurEnabled)
        done(
            context, Notices.Channel.BILLS, notice, "Got $money back", "Logged as income: ${refund.title}",
            link("undo", "id" to entry.id, "notice" to notice), BillNotices.LINK,
        )
    }

    private suspend fun logReply(context: Context, typed: String) {
        val items = QuickNote.parse(typed)
        val again = Notices.doAction(context, "Type it", link("log"), replyHint = "chai 20")
        if (items.isEmpty()) {
            Notices.post(
                context, Notices.Channel.DAILY, ReminderScheduler.NOTIFICATION_ID,
                Notices.builder(context, Notices.Channel.DAILY, "Couldn't read that", "Write what and how much, like \"chai 20\" or \"auto 60, dinner 240\"", "Daily reminder")
                    .setContentIntent(Notices.open(context, ADD_LINK)).addAction(again).setSilent(true).build(),
            )
            return
        }
        val repository = TrackerRepository(context)
        val prefs = AppPreferences(context).state.value
        val db = JustTrackDatabase.getInstance(context)
        val categories = db.categoryDao().getAll().associateBy { it.id }
        val account = db.accountDao().getAll().firstOrNull()
        val trip = prefs.currentTrip
        val ids = mutableListOf<Long>()
        val lines = items.map { item ->
            val category = repository.suggestCategoryIdForNote(TransactionType.EXPENSE, item.name)
            ids += repository.saveTransaction(
                accountId = account?.id ?: 1L,
                categoryId = category,
                type = TransactionType.EXPENSE,
                amountMinor = item.amountMinor,
                currency = account?.currency ?: prefs.defaultCurrency,
                dateEpochDay = LocalDate.now().toEpochDay(),
                description = item.name,
                tripTag = trip,
                excludeFromBudget = trip != null,
            )
            val money = MoneyFormat.format(item.amountMinor, account?.currency ?: prefs.defaultCurrency, masked = prefs.privacyBlurEnabled)
            listOf(item.name, money).filter { it.isNotEmpty() }.joinToString(" ") to categories[category]?.name
        }
        val title = if (lines.size == 1) "Logged ${lines[0].first}" else "Logged ${lines.size} spends"
        val where = if (lines.size == 1) lines[0].second ?: "No category" else lines.joinToString(" · ") { it.first }
        Notices.post(
            context, Notices.Channel.DAILY, ReminderScheduler.NOTIFICATION_ID,
            Notices.builder(context, Notices.Channel.DAILY, title, listOfNotNull(where, trip).joinToString(" · "), "Daily reminder")
                .setContentIntent(Notices.open(context, HOME_LINK))
                .addAction(Notices.doAction(context, "Undo", link("unlog", "ids" to ids.joinToString(","), "notice" to ReminderScheduler.NOTIFICATION_ID)))
                .addAction(again)
                .setSilent(true)
                .build(),
        )
    }

    private suspend fun logRegular(context: Context, name: String) {
        val rows = TrackerRepository(context).observeAllTransactions(null).first()
        val today = LocalDate.now()
        val regular = CatchUp.regulars(rows, com.justtrack.app.domain.dateOfEpochDay(today.toEpochDay())).firstOrNull { it.name == name } ?: return
        val account = JustTrackDatabase.getInstance(context).accountDao().getAll().firstOrNull()?.id ?: 1L
        val id = TrackerRepository(context).saveTransaction(
            accountId = account,
            categoryId = regular.categoryId,
            type = TransactionType.EXPENSE,
            amountMinor = regular.amountMinor,
            currency = regular.currency,
            dateEpochDay = today.toEpochDay(),
            description = regular.name,
        )
        val money = MoneyFormat.format(regular.amountMinor, regular.currency, masked = AppPreferences(context).state.value.privacyBlurEnabled)
        done(
            context, Notices.Channel.QUIET, DailyChecks.NOTIFICATION_ID, "Logged ${regular.name} $money", "For today. Tap to fill in the other days",
            link("unlog", "ids" to id, "notice" to DailyChecks.NOTIFICATION_ID), DailyChecks.LINK,
        )
    }

    private fun done(context: Context, channel: Notices.Channel, id: Int, title: String, text: String, undo: String?, opens: String) {
        val builder = Notices.builder(context, channel, title, text, channel.label)
            .setContentIntent(Notices.open(context, opens))
            .setSilent(true)
            .setTimeoutAfter(DAY_MILLIS)
        if (undo != null) builder.addAction(Notices.doAction(context, "Undo", undo))
        Notices.post(context, channel, id, builder.build())
    }

    const val SETTLE_LINK = "justtrack://settle"
    const val ADD_LINK = "justtrack://entry?type=EXPENSE"
    const val HOME_LINK = "justtrack://home"
}

/** getQueryParameter turns "+" into a space, which would change some names. */
private fun Uri.param(key: String): String? = encodedQuery?.split("&")?.firstOrNull { it.startsWith("$key=") }?.substringAfter("=")?.let(Uri::decode)

/** 8 PM today, or an hour from now when that's too close. */
internal fun tonightMillis(now: java.time.LocalDateTime = java.time.LocalDateTime.now()): Long {
    val evening = now.toLocalDate().atTime(LocalTime.of(20, 0))
    val at = if (now.plusMinutes(30).isBefore(evening)) evening else now.plusHours(1)
    return at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

class NoticeActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.data ?: return
        // Android 12 and later ask for the unlock themselves; older ones don't.
        if ((context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceLocked == true) {
            Toast.makeText(context, "Unlock your phone first", Toast.LENGTH_SHORT).show()
            return
        }
        val reply = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(Notices.KEY_REPLY)?.toString()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                NoticeActions.run(context.applicationContext, action, reply)
            } catch (e: Exception) {
                AppLog.w("Do", "A notification button failed", e)
            } finally {
                pending.finish()
            }
        }
    }
}
