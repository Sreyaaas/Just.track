package com.justtrack.app.domain

import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RecurringBillKind
import org.junit.Assert.assertEquals
import org.junit.Test

class RechargeDatesTest {
    private val due = 20_000L
    private val plan = RecurringBillEntity(name = "Jio", kind = RecurringBillKind.RECHARGE, amountMinor = 349_00, nextDueEpochDay = due, validityDays = 28)

    @Test
    fun `a lapsed plan starts again from the day it is recharged`() =
        assertEquals(due + 10 + 28, BillingCycleHelper.dueAfterPaying(plan, due + 10))

    @Test
    fun `recharging early keeps the days left`() =
        assertEquals(due + 28, BillingCycleHelper.dueAfterPaying(plan, due - 5))

    @Test
    fun `going back is by the plan's days, not a month`() =
        assertEquals(due, BillingCycleHelper.cycleStart(plan.copy(nextDueEpochDay = due + 28)))

    @Test
    fun `a monthly bill keeps its day when it is paid late`() {
        val rent = plan.copy(kind = RecurringBillKind.RECURRING_BILL, validityDays = null)
        assertEquals(BillingCycleHelper.advance(rent), BillingCycleHelper.dueAfterPaying(rent, due + 12))
    }
}
