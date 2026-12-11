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
import com.justtrack.app.domain.toEpochDay
import com.justtrack.app.domain.todayLocal
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate

/** Evening notifications from Cards & coupons. */
internal object SectionNotices {
    fun cardNoticeId(cardId: Long) = 6_000_000 + (cardId % 1_000_000).toInt()
    private fun couponNoticeId(couponId: Long) = 7_000_000 + (couponId % 1_000_000).toInt()

    /** Opens the page of [feature]. */
    fun pageLink(feature: Feature) = link("justtrack://open", "page" to feature.name)

    suspend fun check(context: Context, today: LocalDate = todayLocal()) {
        val prefs = AppPreferences(context).state.value
        if (prefs.shows(Feature.CARDS)) {
            lowCards(context, prefs.privacyBlurEnabled)
            cardBills(context, today, prefs.privacyBlurEnabled)
            coupons(context, today, prefs.privacyBlurEnabled)
        }
    }

    /** Once when a card drops below its limit, and again only after it has been topped up past it. */
    private suspend fun lowCards(context: Context, masked: Boolean) {
        if (!NudgeStore.enabled(context, Extra.CARD_LOW)) return
        val db = TrackerRepository(context).db
        val left = db.cardDao().getBalances().associate { it.cardId to it.balanceMinor }
        db.cardDao().getAll().forEach { card: CardEntity ->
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

    /** The credit card reminders that were picked in Cards & coupons. */
    private suspend fun cardBills(context: Context, today: LocalDate, masked: Boolean) {
        if (!NudgeStore.enabled(context, Extra.CARD_DUE)) return
        val repository = TrackerRepository(context)
        val cards = repository.db.cardDao().getAll().filter { it.kind == CardKind.CREDIT && !CardReminderStore.isQuiet(context, it) }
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
                val id = if (kind == Kind.LIMIT || kind == Kind.FEE) 60_000_000 + kind.ordinal * 1_000_000 + (card.id % 1_000_000).toInt() else cardNoticeId(card.id)
                if (Notices.post(context, Notices.Channel.CARDS, id, builder.build())) CardReminderStore.setTold(context, card, kind, key)
            }
        }
    }

    /** Three days before a coupon ends and on its last day. Cashback is asked about on the day it's due. */
    private suspend fun coupons(context: Context, today: LocalDate, masked: Boolean) {
        if (!NudgeStore.enabled(context, Extra.COUPON)) return
        val day = today.toEpochDay()
        TrackerRepository(context).db.cardDao().getCoupons().filter { it.usedEpochDay == null }.forEach { coupon ->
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
