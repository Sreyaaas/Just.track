package com.justtrack.app.domain

import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RefundEntity
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.CouponKind
import com.justtrack.app.data.local.TransactionType
import kotlin.math.abs
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

/** What the notifications say. [masked] follows Hide amounts. */
object NoticeText {
    data class Notice(val title: String, val text: String)

    /** Null once you're even: there's nothing left to remind you about. */
    fun settle(person: SettleUpPerson, currency: String, masked: Boolean = false): Notice? {
        val net = person.netOwedToYouMinor
        if (net == 0L) return null
        val money = MoneyFormat.format(abs(net), currency, masked = masked)
        val title = if (net > 0L) "${person.personName} owes you $money" else "You owe ${person.personName} $money"
        val parts = openParts(person)
        // The parts are only worth showing when they explain the whole amount.
        val text = if (parts.isNotEmpty() && parts.sumOf { it.second } == abs(net)) {
            parts.take(3).joinToString(" · ") { (name, minor) -> "$name ${MoneyFormat.format(minor, currency, masked = masked)}" } +
                if (parts.size > 3) " · ${parts.size - 3} more" else ""
        } else {
            "Tap to see what it's for"
        }
        return Notice(title, text)
    }

    private fun openParts(person: SettleUpPerson): List<Pair<String, Long>> {
        val theyOwe = person.netOwedToYouMinor > 0L
        return person.recentEntries.mapNotNull { tx ->
            val left = if (theyOwe) {
                TripSettlementEngine.remainingMemberShares(
                    tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, tx.tripPaidBy, tx.tripSettledShares,
                ).entries.firstOrNull { it.key.equals(person.personName, ignoreCase = true) }?.value ?: 0L
            } else if (tx.type == TransactionType.EXPENSE && tx.tripPaidBy.equals(person.personName, ignoreCase = true)) {
                tx.tripOwedMinor
            } else {
                0L
            }
            if (left <= 0L) null else (tx.description.ifBlank { tx.categoryName.orEmpty() }.trim().ifEmpty { "Other" }.take(24)) to left
        }
    }

    fun bill(bill: RecurringBillEntity, today: LocalDate, masked: Boolean = false): Notice {
        val money = MoneyFormat.format(bill.amountMinor, bill.currency, masked = masked)
        val days = bill.nextDueEpochDay - today.toEpochDay()
        val due = when {
            days < -1L -> "was due ${-days} days ago"
            days == -1L -> "was due yesterday"
            days == 0L -> "is due today"
            days == 1L -> "is due tomorrow"
            else -> "is due in $days days"
        }
        return Notice("${bill.name} $money $due", DateText.dayMonth(dateOfEpochDay(bill.nextDueEpochDay)))
    }

    fun trial(bill: RecurringBillEntity, today: LocalDate, masked: Boolean = false): Notice {
        val money = MoneyFormat.format(bill.amountMinor, bill.currency, masked = masked)
        val days = bill.nextDueEpochDay - today.toEpochDay()
        if (days < 0L) return Notice("Did ${bill.name} charge you $money?", "The free trial ended ${DateText.dayMonth(dateOfEpochDay(bill.nextDueEpochDay))}")
        val whenText = when (days) {
            0L -> "today"
            1L -> "tomorrow"
            else -> "in $days days"
        }
        return Notice("${bill.name} charges $money $whenText", "The free trial is ending. Cancel it if you don't want it")
    }

    fun refund(refund: RefundEntity, today: LocalDate, masked: Boolean = false): Notice {
        val money = MoneyFormat.format(refund.amountMinor, refund.currency, masked = masked)
        val late = today.toEpochDay() - refund.expectedEpochDay
        val text = when {
            late <= 0L -> "It was expected by today"
            late == 1L -> "It was expected yesterday"
            else -> "It was expected $late days ago"
        }
        return Notice("Has the $money for ${refund.title} come back?", text)
    }

    fun lowCard(held: Cards.WithBalance, masked: Boolean = false): Notice {
        val left = MoneyFormat.format(held.balanceMinor, held.card.currency, masked = masked)
        return Notice("${held.card.name} is running low", if (held.balanceMinor > 0L) "$left left on it" else "Nothing left on it")
    }

    fun lateJob(job: SideJob, dueText: String, masked: Boolean = false) = Notice(
        "${job.job.client} still owes ${MoneyFormat.format(job.leftMinor, job.job.currency, masked = masked)}",
        listOfNotNull(job.job.work.ifBlank { null }, "due $dueText").joinToString(", ").replaceFirstChar { it.uppercase() },
    )

    fun unused(service: ServiceUse, masked: Boolean = false) =
        Notice("Nothing on ${service.name} in two months", "It's ${MoneyFormat.format(service.monthlyMinor, service.currency, masked = masked)} a month. Still worth it?")
    fun cardBill(card: CardEntity, leftMinor: Long, daysLeft: Long, masked: Boolean = false): Notice =
        Notice("${card.name} bill is due ${if (daysLeft == 0L) "today" else if (daysLeft == 1L) "tomorrow" else "in $daysLeft days"}", "${MoneyFormat.format(leftMinor, card.currency, masked = masked)} still to pay")

    /** [daysLeft] until a coupon ends, or until cashback is due. */
    fun coupon(coupon: CouponEntity, daysLeft: Long, masked: Boolean = false): Notice {
        val worth = coupon.valueMinor?.let { MoneyFormat.format(it, coupon.currency, masked = masked) }
        if (coupon.kind == CouponKind.CASHBACK) {
            return Notice("Did the cashback come?", listOfNotNull(coupon.title, worth).joinToString(", "))
        }
        val ends = if (daysLeft == 0L) "ends today" else "ends in $daysLeft days"
        val details = listOfNotNull(coupon.store.ifEmpty { null }, worth, coupon.code.ifEmpty { null }?.let { "code $it" })
        return Notice("${coupon.title} $ends", details.joinToString(", "))
    }

    /** [leftPerDayMinor] is null without a monthly budget, and negative or zero once it's used up. */
    fun daily(spentTodayMinor: Long, entriesToday: Int, leftPerDayMinor: Long?, currency: String, masked: Boolean = false): Notice {
        val title = if (entriesToday == 0) "Nothing logged today" else "${MoneyFormat.format(spentTodayMinor, currency, masked = masked)} logged today"
        val text = when {
            leftPerDayMinor == null -> if (entriesToday == 0) "Type it here, like \"chai 20\"" else "Anything else? Type it here, like \"chai 20\""
            leftPerDayMinor <= 0L -> "This month's budget is used up"
            else -> "${MoneyFormat.format(leftPerDayMinor / 100 * 100, currency, masked = masked)} a day left this month"
        }
        return Notice(title, text)
    }

    /** Null until [BUDGET_WARNING] percent of the budget is gone. */
    fun budget(spentMinor: Long, budgetMinor: Long, leftPerDayMinor: Long, daysLeft: Int, currency: String, masked: Boolean = false): Notice? {
        if (budgetMinor <= 0L) return null
        val percent = spentMinor * 100 / budgetMinor
        if (percent < BUDGET_WARNING) return null
        val soFar = "${MoneyFormat.format(spentMinor, currency, masked = masked)} of ${MoneyFormat.format(budgetMinor, currency, masked = masked)}"
        if (percent >= 100) return Notice("This month's budget is used up", soFar)
        val days = if (daysLeft == 1) "the last day" else "$daysLeft days"
        return Notice("$percent% of this month's budget is used", "$soFar. ${MoneyFormat.format(leftPerDayMinor / 100 * 100, currency, masked = masked)} a day for $days")
    }

    fun tripDay(trip: String, day: Long, spentTodayMinor: Long, currency: String, masked: Boolean = false, logged: Boolean = spentTodayMinor > 0L): Notice =
        if (spentTodayMinor <= 0L && logged) {
            Notice("$trip, day $day", "None of today's spending is yours. Anything missing?")
        } else if (spentTodayMinor <= 0L) {
            Notice("$trip, day $day", "Nothing logged today")
        } else {
            Notice("$trip, day $day: ${MoneyFormat.format(spentTodayMinor, currency, masked = masked)} today", "Your share so far. Anything missing?")
        }

    /** [owedToYou] is who still owes you from the trip and how much. Null when nobody does. */
    fun tripOver(trip: String, owedToYou: Map<String, Long>, currency: String, masked: Boolean = false): Notice? {
        if (owedToYou.isEmpty()) return null
        val total = MoneyFormat.format(owedToYou.values.sum(), currency, masked = masked)
        val who = if (owedToYou.size == 1) "${owedToYou.keys.single()} owes you" else "${owedToYou.size} friends owe you"
        return Notice("$who $total from $trip", owedToYou.entries.sortedByDescending { it.value }.take(4).joinToString(" · ") { "${it.key} ${MoneyFormat.format(it.value, currency, masked = masked)}" })
    }

    /** Null when nothing was spent that month. [topCategory] is where most of it went. */
    fun month(month: YearMonth, spentMinor: Long, beforeMinor: Long, topCategory: String?, currency: String, masked: Boolean = false): Notice? {
        if (spentMinor <= 0L) return null
        val change = spentMinor - beforeMinor
        val compared = when {
            beforeMinor <= 0L -> null
            change == 0L -> "The same as ${name(month.minusMonths(1))}"
            else -> "${MoneyFormat.format(abs(change), currency, masked = masked)} ${if (change < 0L) "less" else "more"} than ${name(month.minusMonths(1))}"
        }
        val most = topCategory?.let { if (compared == null) "Most of it on $it" else "most of it on $it" }
        return Notice("${name(month)}: ${MoneyFormat.format(spentMinor, currency, masked = masked)} spent", listOfNotNull(compared, most).joinToString(", "))
    }

    private fun name(month: YearMonth) = month.month.name.lowercase().replaceFirstChar { it.uppercase() }

    const val BUDGET_WARNING = 80

    fun quietDays(lastLogged: LocalDate, today: LocalDate): String {
        val days = today.toEpochDay() - lastLogged.toEpochDay()
        val since = if (days < 7L) weekday(lastLogged) else DateText.dayMonth(lastLogged)
        return "Nothing logged since $since"
    }

    private fun weekday(day: LocalDate) = day.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
}
