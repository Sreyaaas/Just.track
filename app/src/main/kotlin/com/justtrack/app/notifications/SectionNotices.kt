package com.justtrack.app.notifications

import android.content.Context
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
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

    /** Three days before a credit card bill is due and on the day, while some of it is still to be paid. */
    private suspend fun cardBills(context: Context, today: LocalDate, masked: Boolean) {
        if (!NudgeStore.enabled(context, Extra.CARD_DUE)) return
        val repository = TrackerRepository(context)
        val cards = repository.db.cardDao().getAll().filter { it.kind == CardKind.CREDIT && it.dueDay != null }
        if (cards.isEmpty()) return
        val balances = repository.observeAccountBalances().first().associate { it.accountId to it.currentBalanceMinor }
        val rows = repository.observeAllTransactions(null).first()
        cards.forEach { card ->
            val standing = CreditCards.standing(card, balances[card.accountId] ?: return@forEach, rows, today)
            val left = (standing.dueEpochDay ?: return@forEach) - today.toEpochDay()
            if (standing.billLeftMinor <= 0L || (left != 3L && left != 0L)) return@forEach
            val notice = NoticeText.cardBill(card, standing.billLeftMinor, left, masked)
            Notices.post(
                context, Notices.Channel.CARDS, cardNoticeId(card.id),
                Notices.builder(context, Notices.Channel.CARDS, notice.title, notice.text, "A credit card bill is due")
                    .setContentIntent(Notices.open(context, pageLink(Feature.CARDS)))
                    .build(),
            )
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
