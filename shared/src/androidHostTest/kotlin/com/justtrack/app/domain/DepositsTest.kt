package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DepositsTest {
    private fun day(y: Int, m: Int, d: Int) = LocalDate(y, m, d).toEpochDays().toLong()

    @Test fun `a one lakh FD at 7 percent for a year is worth about 1,07,186`() {
        val v = Deposits.fdMaturity(1_00_000_00, 7.0, day(2025, 1, 1), day(2026, 1, 1))
        assertEquals(1_07_186.0, v / 100.0, 1.0)
    }

    @Test fun `a short FD earns simple interest`() {
        val v = Deposits.fdValue(1_00_000_00, 6.0, day(2025, 1, 1), day(2025, 4, 1)) // 90 days
        assertEquals(1_01_479.0, v / 100.0, 1.0)
    }

    @Test fun `an RD of 5000 a month at 7 percent for a year matures near 62,500`() {
        val v = Deposits.rdMaturity(5_000_00, 7.0, 12)
        assertTrue(v / 100.0 in 62_250.0..62_600.0)
    }

    @Test fun `months count only once the day comes round`() {
        assertEquals(11, Deposits.monthsBetween(day(2025, 1, 15), day(2026, 1, 14)))
        assertEquals(12, Deposits.monthsBetween(day(2025, 1, 15), day(2026, 1, 15)))
    }
}
