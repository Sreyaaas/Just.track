package com.justtrack.app.domain

import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.TransactionType
import kotlin.math.abs
import kotlinx.datetime.LocalDate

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

    fun quietDays(lastLogged: LocalDate, today: LocalDate): String {
        val days = today.toEpochDay() - lastLogged.toEpochDay()
        val since = if (days < 7L) weekday(lastLogged) else DateText.dayMonth(lastLogged)
        return "Nothing logged since $since"
    }

    private fun weekday(day: LocalDate) = day.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
}
