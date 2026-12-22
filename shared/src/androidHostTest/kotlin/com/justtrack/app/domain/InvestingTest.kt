package com.justtrack.app.domain

import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class InvestingTest {
    private val today = LocalDate.of(2026, 12, 22).toEpochDay()
    private fun item(name: String, kind: InvestmentKind = InvestmentKind.MUTUAL_FUND, app: String? = null) =
        InvestmentEntity(name = name, kind = kind, investedMinor = 10_000_00, currentValueMinor = 10_000_00, dateEpochDay = today - 100, platform = app)

    @Test
    fun `the next instalment is the coming one, not one already in`() {
        val sip = item("Index").copy(sipAmountMinor = 5_000_00, sipDay = 22, sipLastEpochDay = today)
        assertEquals(LocalDate.of(2027, 1, 22).toEpochDay(), InvestAhead.next(listOf(sip), today).single().day)
        val waiting = sip.copy(sipDay = 5, sipLastEpochDay = today - 17)
        assertEquals(LocalDate.of(2027, 1, 5).toEpochDay(), InvestAhead.next(listOf(waiting), today).single().day)
    }

    @Test
    fun `a deposit about to mature says what it pays`() {
        val fd = item("SBI FD", InvestmentKind.FIXED_DEPOSIT).copy(ratePercent = 7.0, dateEpochDay = today - 335, maturityEpochDay = today + 30)
        val next = InvestAhead.next(listOf(fd, fd.copy(maturityEpochDay = today + 400)), today).single()
        assertEquals(InvestAhead.What.MATURES, next.what)
        assertEquals(Deposits.fdMaturity(10_000_00, 7.0, today - 335, today + 30), next.amountMinor)
    }

    @Test
    fun `growing without a rate is only what went in`() {
        assertEquals(12 * 5_000_00L + 1_00, InvestAhead.grows(5_000_00, 1_00, 0.0, 1))
        // A lump sum at 10% for a year is exactly 10% more.
        assertEquals(110_000.0, InvestAhead.grows(0, 1_000_00, 10.0, 1).toDouble(), 2.0)
    }

    @Test
    fun `holdings are read and matched to what's here`() {
        val held = InvestAi.read("Holding: Nifty 50 Index Fund - Direct Growth\nKind: Mutual fund\nApp: Coin\nInvested: ₹50,000\nNow: 54,210.55\n\nHolding: Tata Motors\nKind: stock\nApp: Kite\nInvested: 1.2 L\nNow: n/a\n\nHolding: Mystery\nKind: stock")
        assertEquals(2, held.size)
        assertEquals(5_421_055L, held[0].worthMinor)
        assertEquals(120_000_00L, held[1].investedMinor)
        assertNull(held[1].worthMinor)
        val changes = InvestAi.compare(held, listOf(item("Nifty 50 index"), item("Tata Motors", InvestmentKind.STOCK, "Groww")))
        assertEquals("Nifty 50 index", changes[0].old?.name)
        assertNull("in another app it's another holding", changes[1].old)
        assertTrue(InvestAi.read("I can't see any picture").isEmpty())
    }
}
