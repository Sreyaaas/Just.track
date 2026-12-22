package com.justtrack.app.notifications

import android.content.Context
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CardReminderStore
import com.justtrack.app.domain.CardReminders
import com.justtrack.app.domain.CardReminders.Kind
import com.justtrack.app.data.local.CouponKind
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.NudgeStore
import com.justtrack.app.data.local.NudgeStore.Extra
import com.justtrack.app.domain.Cards
import com.justtrack.app.domain.CreditCards
import com.justtrack.app.domain.NoticeText
import com.justtrack.app.domain.ServiceUse
import com.justtrack.app.domain.SideJobs
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.domain.Watchlist
import com.justtrack.app.domain.toEpochDay
import com.justtrack.app.domain.todayLocal
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate

/** Evening notifications from Cards & coupons, Side income and the Watchlist. */
internal object SectionNotices {
    fun cardNoticeId(cardId: Long) = NoticeIds.of(NoticeIds.CARD, cardId)
    private fun couponNoticeId(couponId: Long) = NoticeIds.of(NoticeIds.COUPON, couponId)

    /** Opens the page of [feature]. */
    fun pageLink(feature: Feature) = link("justtrack://open", "page" to feature.name)

    /** Right after a ride or top-up, so a low card is told then, not in the evening. */
    suspend fun cardsNow(context: Context) {
        val prefs = AppPreferences(context).state.value
        if (prefs.shows(Feature.CARDS)) lowCards(context, prefs.privacyBlurEnabled)
    }

    suspend fun check(context: Context, today: LocalDate = todayLocal()) {
        val prefs = AppPreferences(context).state.value
        if (prefs.shows(Feature.CARDS)) {
            lowCards(context, prefs.privacyBlurEnabled)
            cardBills(context, today, prefs.privacyBlurEnabled)
            coupons(context, today, prefs.privacyBlurEnabled)
        }
        if (prefs.shows(Feature.SIDE_INCOME)) lateJobs(context, today, prefs.privacyBlurEnabled)
        if (com.justtrack.app.Experiments.ON && prefs.shows(Feature.BILLS)) returns(context, today)
        if (prefs.shows(Feature.WATCHLIST) && prefs.shows(Feature.BILLS)) unused(context, today, prefs.privacyBlurEnabled)
    }

    /** Once when a card drops below its limit, and again only after it has been topped up past it. */
    private suspend fun lowCards(context: Context, masked: Boolean) {
        if (!NudgeStore.enabled(context, Extra.CARD_LOW)) return
        val db = TrackerRepository(context).db
        val left = db.cardDao().getBalances().associate { it.cardId to it.balanceMinor }
        db.cardDao().getAll().filter { !it.isArchived }.forEach { card: CardEntity ->
            val held = Cards.WithBalance(card, left[card.id] ?: 0L)
            val key = card.id.toString()
            if (!held.isLow) return@forEach NudgeStore.forget(context, Extra.CARD_LOW, key)
            if (key in NudgeStore.shownFor(context, Extra.CARD_LOW)) return@forEach
            val notice = NoticeText.lowCard(held, masked)
            val shown = Notices.post(
                context, Notices.Channel.CARDS, cardNoticeId(card.id),
                Notices.builder(context, Notices.Channel.CARDS, notice.title, notice.text, "A card is running low")
                    .setContentIntent(Notices.open(context, pageLink(Feature.CARDS)))
                    .addAction(Notices.openAction("Note a top-up", Notices.open(context, pageLink(Feature.CARDS))))
                    .build(),
            )
            if (shown) NudgeStore.setShownFor(context, Extra.CARD_LOW, key)
        }
    }

    /** Returns: a window about to close, a pickup tomorrow, a late refund. Each once a day at most. */
    private fun returns(context: Context, today: LocalDate) {
        val day = today.toEpochDays().toLong()
        val told = context.getSharedPreferences("returns_told", Context.MODE_PRIVATE)
        com.justtrack.app.domain.Returns.nudges(com.justtrack.app.data.local.ReturnsStore.read(context), day).take(3).forEach { nudge ->
            val key = "${nudge.item.id}:${nudge.kind}"
            if (told.getLong(key, -1L) == day) return@forEach
            val shown = Notices.post(
                context, Notices.Channel.BILLS, NoticeIds.of(NoticeIds.RETURN, nudge.item.id),
                Notices.builder(context, Notices.Channel.BILLS, nudge.text, "${nudge.item.store.ifBlank { "Returns" }} · tap to update it", "A return needs you")
                    .setContentIntent(Notices.open(context, pageLink(Feature.BILLS)))
                    .build(),
            )
            if (shown) told.edit().putLong(key, day).apply()
        }
    }

    /** Once per job and due date. Ones that were due long ago stay quiet. */
    private suspend fun lateJobs(context: Context, today: LocalDate, masked: Boolean) {
        if (!NudgeStore.enabled(context, Extra.JOB_LATE)) return
        val repository = TrackerRepository(context)
        val told = NudgeStore.shownFor(context, Extra.JOB_LATE)
        val day = today.toEpochDay()
        SideJobs.build(repository.db.sideJobDao().getAll().filterNot { with(com.justtrack.app.domain.JobAi) { it.isArchived } }, repository.observeAllTransactions(null).first()).forEach { job ->
            val due = job.job.dueEpochDay ?: return@forEach
            val key = "${job.job.id}:$due"
            if (!job.isLate(day) || day - due > 7L || key in told) return@forEach
            val notice = NoticeText.lateJob(job, dayText(due), masked)
            val open = Notices.open(context, pageLink(Feature.SIDE_INCOME))
            val shown = Notices.post(
                context, Notices.Channel.JOBS, NoticeIds.of(NoticeIds.JOB, job.job.id),
                Notices.builder(context, Notices.Channel.JOBS, notice.title, notice.text, "A payment is late")
                    .setContentIntent(open)
                    .addAction(Notices.openAction("Ask for it", open))
                    .build(),
            )
            if (shown) NudgeStore.setShownFor(context, Extra.JOB_LATE, key)
        }
    }

    /** Once per subscription, until something on it is watched again. */
    private suspend fun unused(context: Context, today: LocalDate, masked: Boolean) {
        if (!NudgeStore.enabled(context, Extra.UNUSED)) return
        val db = TrackerRepository(context).db
        val told = NudgeStore.shownFor(context, Extra.UNUSED)
        val service = Watchlist.services(db.watchDao().getAll(), db.recurringBillDao().getAll(), today.toEpochDay())
            .firstOrNull { it.isIdle && key(it) !in told } ?: return
        val notice = NoticeText.unused(service, masked)
        val shown = Notices.post(
            context, Notices.Channel.BILLS, NoticeIds.of(NoticeIds.UNUSED, service.billId),
            Notices.builder(context, Notices.Channel.BILLS, notice.title, notice.text, "A subscription you may not be using")
                .setContentIntent(Notices.open(context, pageLink(Feature.BILLS)))
                .build(),
        )
        if (shown) NudgeStore.setShownFor(context, Extra.UNUSED, key(service))
    }

    private fun key(service: ServiceUse) = "${service.billId}:${service.lastUsedEpochDay ?: 0}"

    /** The credit card reminders that were picked in Cards & coupons. */
    private suspend fun cardBills(context: Context, today: LocalDate, masked: Boolean) {
        if (!NudgeStore.enabled(context, Extra.CARD_DUE)) return
        val repository = TrackerRepository(context)
        val cards = repository.db.cardDao().getAll().filter { !it.isArchived && it.kind == CardKind.CREDIT && !CardReminderStore.isQuiet(context, it) }
        if (cards.isEmpty()) return
        val choices = CardReminderStore.load(context)
        val balances = repository.observeAccountBalances().first().associate { it.accountId to it.currentBalanceMinor }
        val rows = repository.observeAllTransactions(null).first()
        cards.forEach { card ->
            val standing = CreditCards.standing(card, balances[card.accountId] ?: return@forEach, rows, today)
            val said = CardReminders.on(card, standing, CardReminders.fee(card, rows, today), choices, today, masked)
            // Once it's back under the limit, going over it again is news.
            if (said.none { it.first == Kind.LIMIT }) CardReminderStore.setTold(context, card, Kind.LIMIT, null)
            said.forEach { (kind, notice) ->
                val key = if (kind == Kind.LIMIT) "${choices.limitPercent}" else today.toString()
                if (CardReminderStore.lastTold(context, card, kind) == key) return@forEach
                val open = Notices.open(context, pageLink(Feature.CARDS))
                val builder = Notices.builder(context, Notices.Channel.CARDS, notice.title, notice.text, "A credit card reminder").setContentIntent(open)
                if (kind == Kind.DUE || kind == Kind.UNPAID) builder.addAction(Notices.openAction("Note a payment", open))
                // Bill, limit and fee reminders can be up at the same time.
                val id = if (kind == Kind.LIMIT || kind == Kind.FEE) NoticeIds.of(NoticeIds.CARD_KINDS + kind.ordinal * 1_000_000, card.id) else cardNoticeId(card.id)
                if (Notices.post(context, Notices.Channel.CARDS, id, builder.build())) CardReminderStore.setTold(context, card, kind, key)
            }
        }
    }

    /** Three days before a coupon ends and on its last day. Cashback is asked about on the day it's due. */
    private suspend fun coupons(context: Context, today: LocalDate, masked: Boolean) {
        if (!NudgeStore.enabled(context, Extra.COUPON)) return
        val day = today.toEpochDay()
        TrackerRepository(context).db.cardDao().getCoupons().filter { !it.isArchived && it.usedEpochDay == null }.forEach { coupon ->
            val left = (coupon.expiryEpochDay ?: return@forEach) - day
            if (left != 0L && (left != 3L || coupon.kind == CouponKind.CASHBACK)) return@forEach
            val notice = NoticeText.coupon(coupon, left, masked)
            Notices.post(
                context, Notices.Channel.CARDS, couponNoticeId(coupon.id),
                Notices.builder(context, Notices.Channel.CARDS, notice.title, notice.text.ifEmpty { null }, "A coupon is about to end")
                    .setContentIntent(Notices.open(context, pageLink(Feature.CARDS)))
                    .build(),
            )
        }
    }
}
