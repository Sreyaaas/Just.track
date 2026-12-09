package com.justtrack.app.domain

import kotlin.math.roundToInt

/** Plain-text trip summary for the Android share sheet. */
object TripSummaryFormatter {
    fun buildWhatsAppSummary(
        trip: TripSummary,
        currency: String,
        masked: Boolean = false,
        maxDays: Int = 14,
    ): String {
        fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
        val datePart = when {
            trip.startDate != null && trip.endDate != null ->
                "${DateText.dayMonthYear(trip.startDate)} – ${DateText.dayMonthYear(trip.endDate)}"
            trip.startDate != null -> "From ${DateText.dayMonthYear(trip.startDate)}"
            else -> null
        }

        return buildString {
            appendLine("*${trip.tripName}*")
            if (datePart != null) appendLine(datePart)
            appendLine()
            appendLine("Total spent: ${money(trip.totalSpentMinor)}")
            appendLine("My share: ${money(trip.yourNetSpentMinor)}")
            if (trip.dailyAverageMinor > 0L) appendLine("Per day: ${money(trip.dailyAverageMinor)}")

            if (trip.categories.isNotEmpty()) {
                appendLine()
                appendLine("*By category*")
                trip.categories.take(6).forEach { cat ->
                    val pct = (cat.percentage * 100f).roundToInt()
                    appendLine("- ${cat.categoryName}: ${money(cat.amountMinor)} ($pct%)")
                }
            }

            if (trip.dailySpendBars.size >= 2) {
                appendLine()
                appendLine("*By day*")
                val start = trip.startDate
                trip.dailySpendBars.takeLast(maxDays).forEach { (date, minor) ->
                    val dayNo = start?.let { date.toEpochDay() - it.toEpochDay() + 1L }?.takeIf { it >= 1L }
                    val label = if (dayNo != null) "Day $dayNo, ${DateText.weekdayDayMonth(date)}" else DateText.weekdayDayMonth(date)
                    appendLine("- $label: ${money(minor)}")
                }
            }

            if (trip.memberBalances.isNotEmpty()) {
                appendLine()
                val transfers = TripDebtSimplifier.simplify(trip.memberBalances)
                if (transfers.isNotEmpty()) {
                    appendLine("*To settle*")
                    transfers.forEach { t ->
                        val from = if (t.from == "You") "I" else t.from
                        val to = if (t.to == "You") "me" else t.to
                        val verb = if (from == "I") "pay" else "pays"
                        appendLine("- $from $verb $to ${money(t.amountMinor)}")
                    }
                } else {
                    appendLine("Everyone is settled up.")
                }
            }
        }.trimEnd()
    }
}
