package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpendDeepDiveTest {
    private var next = 1L
    private fun row(day: LocalDate, minor: Long, via: String? = null, account: String = "HDFC", category: String = "Food") = TransactionDetailRow(
        id = next++, accountId = 1, accountName = account, categoryId = null, categoryName = category, categoryIconKey = null,
        categoryColorHex = null, type = TransactionType.EXPENSE, transferAccountId = null, transferAccountName = null,
        amountMinor = minor, currency = "INR", dateEpochDay = day.toEpochDays().toLong(), createdAtMillis = 0, description = "x", via = via,
    )

    private val fri = LocalDate(2026, 12, 4)

    @Test fun `apps add up with how often, average, usual day and the change on before`() {
        val now = listOf(
            row(fri, 30000, "swiggy"), row(LocalDate(2026, 12, 11), 50000, "swiggy"), row(LocalDate(2026, 12, 12), 10000, "swiggy"),
            row(fri, 20000, "zudio", category = "Clothes"), row(fri, 5000),
        )
        val before = listOf(row(LocalDate(2026, 11, 6), 45000, "swiggy"))
        val places = SpendDeepDive.places(now, before) { it.via }
        assertEquals(listOf("swiggy", "zudio"), places.map { it.key })
        val s = places.first()
        assertEquals(90000L, s.totalMinor)
        assertEquals(3, s.count)
        assertEquals(30000L, s.averageMinor)
        assertEquals(DayOfWeek.FRIDAY, s.usualDay)
        assertEquals(100, s.changePercent)
        assertEquals(78, s.percent)
        assertNull(places[1].changePercent)
    }

    @Test fun `peaks find the biggest day, the costliest week and the no-spend runs`() {
        val start = LocalDate(2026, 12, 1)
        val end = LocalDate(2026, 12, 14)
        val rows = listOf(row(LocalDate(2026, 12, 2), 1000), row(LocalDate(2026, 12, 3), 1000), row(LocalDate(2026, 12, 10), 9000), row(LocalDate(2026, 12, 10), 500))
        val p = SpendDeepDive.peaks(rows, start, end)
        assertEquals(LocalDate(2026, 12, 10).toEpochDays().toLong(), p.day!!.day)
        assertEquals(9500L, p.day!!.totalMinor)
        assertEquals(LocalDate(2026, 12, 7).toEpochDays().toLong(), p.week!!.day) // the Monday of that week
        assertEquals(14, p.countedDays)
        assertEquals(11, p.noSpendDays)
        assertEquals(6, p.longestNoSpend) // 4th to 9th
        assertEquals(2, p.longestSpending)
    }

    @Test fun `online, in a shop and not marked are split by share`() {
        val rows = listOf(row(fri, 6000, "swiggy"), row(fri, 3000, "zudio"), row(fri, 1000))
        val c = SpendDeepDive.channels(rows) { when (it.via) { "swiggy" -> SpendDeepDive.Channel.ONLINE; null -> SpendDeepDive.Channel.UNSAID; else -> SpendDeepDive.Channel.IN_STORE } }
        assertEquals(listOf(60, 30, 10), c.map { it.percent })
    }
}
