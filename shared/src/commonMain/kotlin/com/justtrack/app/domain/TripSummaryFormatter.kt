package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionType
import kotlin.math.roundToInt

/** Plain-text trip summary for the Android share sheet. */
object TripSummaryFormatter {
    /**
     * The trip as a WhatsApp message for the people on it: what it cost, who pays whom, then the detail under it.
     * [myName] is how friends know you; without it, "I" and "me". Only shared expenses are named.
     */
    fun buildWhatsAppSummary(
        trip: TripSummary,
        currency: String,
        masked: Boolean = false,
        maxDays: Int = 14,
        throughYou: Boolean = false,
        payTo: (name: String) -> String? = { null },
        myName: String? = null,
        cash: List<TripCash.Pot> = emptyList(),
    ): String {
        fun money(minor: Long, code: String = currency) = MoneyFormat.format(minor, code, masked = masked)
        val me = myName?.trim()?.takeIf { it.isNotEmpty() }
        val people = trip.group.people.filter { it.shareMinor > 0L || it.paidMinor > 0L }
        val withFriends = people.any { it.name != TripGroup.YOU }
        val start = trip.startDate
        val end = trip.endDate
        val days = if (start != null && end != null) (end.toEpochDay() - start.toEpochDay() + 1L).takeIf { it >= 1L } else null

        return buildString {
            fun section(title: String) { appendLine(); appendLine("*$title*") }

            appendLine("*${trip.tripName}*")
            val dates = when {
                start != null && end != null && start == end -> DateText.dayMonthYear(start)
                start != null && end != null && start.year == end.year -> "${DateText.dayMonth(start)} to ${DateText.dayMonthYear(end)}"
                start != null && end != null -> "${DateText.dayMonthYear(start)} to ${DateText.dayMonthYear(end)}"
                start != null -> "From ${DateText.dayMonthYear(start)}"
                else -> null
            }
            val about = listOfNotNull(dates, days?.let { if (it == 1L) "1 day" else "$it days" }, "${people.size} people".takeIf { withFriends && people.size > 1 })
            if (about.isNotEmpty()) appendLine(about.joinToString(", "))

            appendLine()
            appendLine("Total spent: *${money(trip.totalPaidGrossMinor)}*")
            if (!withFriends && trip.dailyAverageMinor > 0L) appendLine("About ${money(trip.dailyAverageMinor)} a day")

            if (trip.group.friends.isNotEmpty()) {
                val transfers = trip.group.transfers(throughYou)
                if (transfers.isEmpty()) { appendLine(); appendLine("Everyone is settled up.") } else {
                    section("Who pays whom")
                    transfers.forEach { t ->
                        val line = when {
                            me != null -> "${t.from.ifEmpty { me }} pays ${t.to.ifEmpty { me }}"
                            t.from == TripGroup.YOU -> "I pay ${t.to}"
                            t.to == TripGroup.YOU -> "${t.from} pays me"
                            else -> "${t.from} pays ${t.to}"
                        }
                        appendLine("- $line *${money(t.amountMinor)}*" + payTo(t.to)?.let { " ($it)" }.orEmpty())
                    }
                }
                val unknown = trip.group.billsWithoutSharers
                if (unknown > 0) appendLine("Not counting who else shared $unknown ${if (unknown == 1) "expense" else "expenses"}.")
            }

            if (withFriends) {
                section("Each person's share")
                people.sortedByDescending { it.shareMinor }.forEach {
                    appendLine("- ${it.name.ifEmpty { me ?: "Me" }}: ${money(it.shareMinor)}, paid ${money(it.paidMinor)}")
                }
            }

            if (cash.isNotEmpty()) {
                section("Trip cash")
                cash.forEach { pot ->
                    val back = if (pot.backMinor > 0L) ", ${money(pot.backMinor)} handed back" else ""
                    appendLine("- With ${pot.holder.ifEmpty { me ?: "me" }}: ${money(pot.inMinor)} put in, ${money(pot.spentMinor)} spent$back, *${money(pot.leftMinor)} left*")
                }
            }

            if (trip.categories.isNotEmpty()) {
                section("Where it went")
                val shown = if (trip.categories.size > 6) 5 else 6
                trip.categories.take(shown).forEach { cat -> appendLine("- ${cat.categoryName}: ${money(cat.amountMinor)} (${(cat.percentage * 100f).roundToInt()}%)") }
                val rest = trip.categories.drop(shown).sumOf { it.amountMinor }
                if (rest > 0L) appendLine("- Everything else: ${money(rest)}")
            }

            val big = trip.transactions
                .filter { it.type == TransactionType.EXPENSE && it.currency == currency && (!it.tripPaidBy.isNullOrBlank() || !it.tripSplitWith.isNullOrBlank()) }
                .sortedByDescending { it.amountMinor }.take(3)
            if (big.size == 3) {
                section("Biggest shared expenses")
                big.forEach { tx ->
                    val payer = tx.tripPaidBy?.takeIf { it.isNotBlank() } ?: me ?: "I"
                    appendLine("- ${tx.description.ifBlank { tx.categoryName ?: "Expense" }}: ${money(tx.amountMinor + if (tx.tripPaidBy.isNullOrBlank()) tx.tripSettledMinor else 0L)}, $payer paid")
                }
            }

            if (trip.dailySpendBars.size >= 2) {
                section("Day by day")
                trip.dailySpendBars.takeLast(maxDays).forEach { (date, minor) ->
                    val dayNo = start?.let { date.toEpochDay() - it.toEpochDay() + 1L }?.takeIf { it >= 1L }
                    val label = if (dayNo != null) "Day $dayNo, ${DateText.weekdayDayMonth(date)}" else DateText.weekdayDayMonth(date)
                    appendLine("- $label: ${money(minor)}")
                }
            }
        }.trimEnd()
    }
}
