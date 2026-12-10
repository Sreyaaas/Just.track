package com.justtrack.app.domain

import kotlin.math.roundToInt

/** Plain-text trip summary for the Android share sheet. */
object TripSummaryFormatter {
    fun buildWhatsAppSummary(
        trip: TripSummary,
        currency: String,
        masked: Boolean = false,
        maxDays: Int = 14,
        throughYou: Boolean = false,
        payTo: (name: String) -> String? = { null },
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
            appendLine("Total spent: ${money(trip.totalPaidGrossMinor)}")
            appendLine("My share: ${money(trip.yourNetSpentMinor)}")
            if (trip.dailyAverageMinor > 0L) appendLine("Per day: ${money(trip.dailyAverageMinor)}")

            val spenders = trip.group.people.filter { it.shareMinor > 0L }
            if (spenders.any { it.name != TripGroup.YOU }) {
                appendLine()
                appendLine("*Each person*")
                spenders.forEach { appendLine("- ${it.name.ifEmpty { "Me" }}: ${money(it.shareMinor)}") }
            }
            toSettle(trip, throughYou, payTo, ::money)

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
        }.trimEnd()
    }

    private fun StringBuilder.toSettle(trip: TripSummary, throughYou: Boolean, payTo: (String) -> String?, money: (Long) -> String) {
        if (trip.group.friends.isEmpty()) return
        appendLine()
        val transfers = trip.group.transfers(throughYou)
        if (transfers.isEmpty()) {
            appendLine("Everyone is settled up.")
        } else {
            appendLine("*To settle*")
            transfers.forEach { t ->
                val line = when (TripGroup.YOU) {
                    t.from -> "I pay ${t.to}"
                    t.to -> "${t.from} pays me"
                    else -> "${t.from} pays ${t.to}"
                }
                val id = payTo(t.to)?.let { " ($it)" }.orEmpty()
                appendLine("- $line ${money(t.amountMinor)}$id")
            }
        }
        val unknown = trip.group.billsWithoutSharers
        if (unknown > 0) appendLine("Not counting who else shared $unknown ${if (unknown == 1) "expense" else "expenses"}.")
    }
}
