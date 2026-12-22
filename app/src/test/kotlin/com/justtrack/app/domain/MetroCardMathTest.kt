package com.justtrack.app.domain

import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetroCardMathTest {
    // A Monday.
    private val monday = java.time.LocalDate.of(2026, 12, 21).toEpochDay()

    /** ₹50 there and ₹50 back every weekday for the four weeks before [monday]. */
    private val weekdays = (1L..27L).map { monday - it }.filter { java.time.LocalDate.ofEpochDay(it).dayOfWeek.value <= 5 }
        .flatMap { d -> List(2) { MetroRunway.Spend(d, 50_00) } }

    @Test
    fun `money runs out on the first day it can't cover, and weekends cost nothing`() {
        // 19 weekdays in the last 27 days: Monday is there 3 times over 4 weeks, the others 4.
        val r = MetroRunway.of(weekdays, 200_00, monday)!!
        assertEquals(475_00L, r.weekMinor)
        assertEquals(listOf(75_00L, 100_00L, 100_00L, 100_00L, 100_00L, 0L, 0L), r.days.map { it.needMinor })
        assertEquals(monday + 2, r.runsOutOn)
        assertEquals(listOf(true, true, false, false, false, false, false), r.days.map { it.covered })
        // 475 a week less the 200 already there is 275, in fifties.
        assertEquals(300_00L, r.topUpMinor)
    }

    @Test
    fun `today's rides already taken aren't counted twice, and plenty of money lasts`() {
        val rode = weekdays + MetroRunway.Spend(monday, 50_00) + MetroRunway.Spend(monday, 50_00)
        assertEquals(0L, MetroRunway.of(rode, 500_00, monday)!!.days.first().needMinor)
        assertNull(MetroRunway.of(weekdays, 9_000_00, monday)!!.runsOutOn)
        assertTrue(MetroRunway.of(weekdays, 9_000_00, monday)!!.days.all { it.covered })
    }

    @Test
    fun `an empty card covers nothing, and two rides aren't enough to go by`() {
        val r = MetroRunway.of(weekdays, 0, monday)!!
        assertEquals(monday, r.runsOutOn)
        assertFalse(r.days.any { it.covered })
        assertNull(MetroRunway.of(weekdays.take(2), 100_00, monday))
        assertNull(MetroRunway.of(emptyList(), 100_00, monday))
    }

    private fun row(id: Long, day: LocalDate, minor: Long, category: String? = "Food", account: Long = 7, type: TransactionType = TransactionType.EXPENSE, card: Long? = null) = TransactionDetailRow(
        id = id, accountId = account, accountName = "", categoryId = null, categoryName = category, categoryIconKey = null, categoryColorHex = null, type = type,
        transferAccountId = null, transferAccountName = null, amountMinor = minor, currency = "INR", dateEpochDay = day.toEpochDays().toLong(), createdAtMillis = 0, description = "", cardId = card,
    )

    @Test
    fun `a month counts rides, not the bank's side of a top-up`() {
        val d = LocalDate(2026, 12, 3)
        val all = listOf(row(1, d, 45_00, card = 1), row(2, d, 45_00, card = 1), row(3, d, 500_00, card = 1, type = TransactionType.TRANSFER), row(4, LocalDate(2026, 11, 30), 45_00, card = 1))
        val sum = MetroMonth.of(all, java.time.LocalDate.of(2026, 12, 1).toEpochDay(), java.time.LocalDate.of(2026, 12, 31).toEpochDay())
        assertEquals(2, sum.rides); assertEquals(90_00L, sum.spentMinor); assertEquals(31, sum.perDay.size); assertEquals(2, sum.perDay[2])
    }

    @Test
    fun `bill dates come soonest first, and paying the bill takes its date away`() {
        val card = CardEntity(id = 1, name = "Card", kind = CardKind.CREDIT, accountId = 7, billDay = 14, dueDay = 3)
        val today = LocalDate(2026, 12, 21)
        fun day(m: Int, d: Int, y: Int = 2027) = java.time.LocalDate.of(y, m, d).toEpochDay()
        val rows = listOf(row(1, LocalDate(2026, 12, 10), 1_000_00), row(2, LocalDate(2026, 12, 20), 300_00, "Fuel"), row(3, LocalDate(2026, 12, 18), 100_00))
        val owing = BillDates.ahead(listOf(Cards.WithBalance(card, -1_400_00)), rows, today)
        assertEquals(listOf(Triple(day(1, 3), true, 1_000_00L), Triple(day(1, 14), false, 400_00L), Triple(day(2, 3), true, 400_00L)), owing.map { Triple(it.epochDay, it.toPay, it.amountMinor) })
        val paid = BillDates.ahead(listOf(Cards.WithBalance(card, -400_00)), rows, today)
        assertEquals(listOf(day(1, 14), day(2, 3)), paid.map { it.epochDay })
        assertEquals(emptyList<BillDates.Date>(), BillDates.ahead(listOf(Cards.WithBalance(card.copy(billDay = null), -400_00)), rows, today))
        // Only what's gone on since the last bill, biggest first.
        assertEquals(listOf("Fuel" to 300_00L, "Food" to 100_00L), BillDates.spentByCategory(card, rows, today).map { it.name to it.amountMinor })
    }
}
