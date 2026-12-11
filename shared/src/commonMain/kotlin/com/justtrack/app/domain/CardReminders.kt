package com.justtrack.app.domain

import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** When to speak up about a credit card. Each kind can be turned off or moved. */
object CardReminders {
    data class Choices(
        /** Days before a bill is due; 0 is the day itself. */
        val daysBefore: Set<Int> = setOf(3, 0),
        val ifUnpaid: Boolean = true,
        val billReady: Boolean = true,
        /** Percent of the limit, or null for never. */
        val limitPercent: Int? = 80,
        val fee: Boolean = true,
    )

    enum class Kind { DUE, UNPAID, READY, LIMIT, FEE }

    /** The yearly fee. [toGoMinor] is how much more to spend to have it waived, or null when it can't be. */
    data class Fee(val amountMinor: Long, val epochDay: Long, val spentMinor: Long, val toGoMinor: Long?)

    fun fee(card: CardEntity, rows: List<TransactionDetailRow>, today: LocalDate): Fee? {
        val amount = card.feeMinor?.takeIf { it > 0L } ?: return null
        var next = dateOfEpochDay(card.feeEpochDay ?: return null)
        // It comes back every year, so a day that has passed means the next one.
        val first = next
        var years = 0
        while (next < today) next = first.plus(++years, DateTimeUnit.YEAR)
        val start = next.minus(1, DateTimeUnit.YEAR).toEpochDay()
        val spent = rows.filter { it.accountId == card.accountId && it.type == TransactionType.EXPENSE && it.dateEpochDay in start..today.toEpochDay() }.sumOf(CreditCards::spentOn)
        return Fee(amount, next.toEpochDay(), spent, card.feeWaivedAtMinor?.takeIf { it > 0L }?.let { (it - spent).coerceAtLeast(0L) })
    }

    /** What to say about [card] on [today]. The limit is there for as long as it's passed, so it has to be told only once. */
    fun on(card: CardEntity, standing: CreditCards.Standing, fee: Fee?, choices: Choices, today: LocalDate, masked: Boolean = false): List<Pair<Kind, NoticeText.Notice>> = buildList {
        fun money(minor: Long) = MoneyFormat.format(minor, card.currency, masked = masked)
        val day = today.toEpochDay()
        val left = standing.billLeftMinor
        if (left > 0L) {
            val until = standing.dueEpochDay?.let { it - day }
            if (until != null && until >= 0 && until.toInt() in choices.daysBefore) add(Kind.DUE to NoticeText.cardBill(card, left, until, masked))
            if (choices.ifUnpaid && (until == -1L || until == -3L)) {
                add(Kind.UNPAID to NoticeText.Notice("Did you pay the ${card.name} bill?", "${money(left)} is still marked as unpaid. Paying late usually adds a fee and interest."))
            }
            val billDay = card.billDay
            if (choices.billReady && billDay != null && day - CreditCards.lastOn(billDay, today).toEpochDay() == 1L) {
                val by = standing.dueEpochDay?.let { ", due in ${it - day} days" }.orEmpty()
                add(Kind.READY to NoticeText.Notice("Your ${card.name} bill should be ready", "About ${money(left)}$by. Check it against the bank's."))
            }
        }
        val used = standing.used
        if (choices.limitPercent != null && used != null && used * 100 >= choices.limitPercent) {
            val room = standing.availableMinor ?: 0L
            add(Kind.LIMIT to NoticeText.Notice("${(used * 100).toInt()}% of your ${card.name} limit is used", if (room > 0L) "${money(room)} is left" else "There's nothing left on it"))
        }
        if (choices.fee && fee != null) {
            val until = fee.epochDay - day
            val toGo = fee.toGoMinor
            if ((until == 30L || until == 7L) && toGo != 0L) {
                add(Kind.FEE to NoticeText.Notice("${card.name} yearly fee in $until days", if (toGo == null) money(fee.amountMinor) else "Spend ${money(toGo)} more on it by then to skip the ${money(fee.amountMinor)}"))
            }
        }
    }
}
