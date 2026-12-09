package com.justtrack.app.domain

import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.RecurringBillEntity
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BillDayAnchorTest {

    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day).toEpochDay()
    private fun Long.date() = LocalDate.ofEpochDay(this)

    private fun walk(start: Long, cycle: BillingCycle, anchor: Int?, steps: Int): List<LocalDate> {
        var due = start
        return (0 until steps).map {
            due = BillingCycleHelper.advanceDueDate(due, cycle, anchor)
            due.date()
        }
    }

    @Test
    fun `monthly bill on the 31st comes back to the 31st after February`() {
        val dates = walk(d(2027, 1, 31), BillingCycle.MONTHLY, 31, 4)
        assertEquals(
            listOf(LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31), LocalDate.of(2027, 4, 30), LocalDate.of(2027, 5, 31)),
            dates,
        )
    }

    @Test
    fun `monthly bill on the 30th uses 29 Feb in a leap year`() {
        assertEquals(LocalDate.of(2028, 2, 29), walk(d(2028, 1, 30), BillingCycle.MONTHLY, 30, 1).single())
    }

    @Test
    fun `quarterly bill keeps its day through short months`() {
        val dates = walk(d(2026, 11, 30), BillingCycle.QUARTERLY, 30, 3)
        assertEquals(listOf(LocalDate.of(2027, 2, 28), LocalDate.of(2027, 5, 30), LocalDate.of(2027, 8, 30)), dates)
    }

    @Test
    fun `yearly bill on 29 Feb returns to the 29th in leap years`() {
        val dates = walk(d(2028, 2, 29), BillingCycle.YEARLY, 29, 4)
        assertEquals(
            listOf(LocalDate.of(2029, 2, 28), LocalDate.of(2030, 2, 28), LocalDate.of(2031, 2, 28), LocalDate.of(2032, 2, 29)),
            dates,
        )
    }

    @Test
    fun `weekly bills ignore the day of month`() {
        assertEquals(LocalDate.of(2027, 2, 7), walk(d(2027, 1, 31), BillingCycle.WEEKLY, 31, 1).single())
    }

    @Test
    fun `previous due date mirrors the anchored step`() {
        assertEquals(LocalDate.of(2027, 2, 28), BillingCycleHelper.previousDueDate(d(2027, 3, 31), BillingCycle.MONTHLY, 31).date())
        assertEquals(LocalDate.of(2027, 1, 31), BillingCycleHelper.previousDueDate(d(2027, 2, 28), BillingCycle.MONTHLY, 31).date())
    }

    @Test
    fun `bills without a stored day use their current due date`() {
        val bill = RecurringBillEntity(name = "Rent", amountMinor = 1, nextDueEpochDay = d(2027, 1, 5))
        assertEquals(5, BillingCycleHelper.anchorDayFor(bill))
        assertEquals(LocalDate.of(2027, 2, 5), BillingCycleHelper.advance(bill).date())
        assertNull(BillingCycleHelper.anchorDayFor(bill.copy(billingCycle = BillingCycle.WEEKLY)))
    }

    @Test
    fun `a stored day wins over a date that was already shortened`() {
        val bill = RecurringBillEntity(name = "Gym", amountMinor = 1, nextDueEpochDay = d(2027, 2, 28), anchorDayOfMonth = 31)
        assertEquals(LocalDate.of(2027, 3, 31), BillingCycleHelper.advance(bill).date())
    }

    @Test
    fun `cycle progress spans the real cycle length`() {
        // 28 Feb -> 31 Mar is 31 days; halfway is mid-March.
        val p = BillingCycleHelper.cycleProgress(d(2027, 3, 31), BillingCycle.MONTHLY, d(2027, 3, 15), 31)
        assertEquals(15f / 31f, p, 0.001f)
    }

    @Test
    fun `stepping months from the 31st and back returns to the 31st`() {
        val jan31 = PeriodWindow(PeriodFilter.MONTH, LocalDate.of(2026, 1, 31))
        val feb = jan31.shift(1)
        assertEquals(LocalDate.of(2026, 2, 28), feb.anchorDate)
        assertEquals(LocalDate.of(2026, 3, 31), feb.shift(1).anchorDate)
        assertEquals(LocalDate.of(2026, 1, 31), feb.shift(-1).anchorDate)
    }

    @Test
    fun `stepping years from 29 Feb comes back to the 29th`() {
        val leap = PeriodWindow(PeriodFilter.YEAR, LocalDate.of(2024, 2, 29))
        assertEquals(LocalDate.of(2023, 2, 28), leap.shift(-1).anchorDate)
        assertEquals(LocalDate.of(2024, 2, 29), leap.shift(-1).shift(1).anchorDate)
    }
}
