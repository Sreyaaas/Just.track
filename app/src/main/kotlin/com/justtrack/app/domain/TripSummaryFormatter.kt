package com.justtrack.app.domain

import com.justtrack.app.ui.TripSummary
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

object TripSummaryFormatter {
    fun buildWhatsAppSummary(
        trip: TripSummary,
        currency: String,
    ): String {
        val dateFmt = DateTimeFormatter.ofPattern("dd MMM yy")
        val datePart = when {
            trip.startDate != null && trip.endDate != null ->
                " (${trip.startDate.format(dateFmt)} – ${trip.endDate.format(dateFmt)})"
            trip.startDate != null -> " (From ${trip.startDate.format(dateFmt)})"
            else -> ""
        }

        return buildString {
            appendLine("✈️ *${trip.tripName}*$datePart")
            appendLine("💰 Total Trip Spend: ${MoneyFormat.format(trip.totalSpentMinor, currency)}")
            appendLine("👤 Your Net Share: ${MoneyFormat.format(trip.yourNetSpentMinor, currency)}")

            if (trip.categories.isNotEmpty()) {
                appendLine()
                appendLine("📊 *Category Breakdown*")
                trip.categories.take(6).forEach { cat ->
                    val pct = (cat.percentage * 100f).roundToInt()
                    appendLine("• ${cat.categoryName}: ${MoneyFormat.format(cat.amountMinor, currency)} ($pct%)")
                }
            }

            if (trip.memberBalances.isNotEmpty()) {
                appendLine()
                appendLine("🤝 *Balances*")
                trip.memberBalances.forEach { m ->
                    val net = m.netOwedToYouMinor
                    when {
                        net > 0L -> appendLine("• ${m.memberName} owes you ${MoneyFormat.format(net, currency)}")
                        net < 0L -> appendLine("• You owe ${m.memberName} ${MoneyFormat.format(-net, currency)}")
                        else -> appendLine("• ${m.memberName}: All settled ✅")
                    }
                }
            }
            appendLine()
            append("Tracked with just.track")
        }
    }
}
