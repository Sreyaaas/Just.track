package com.justtrack.app.domain

import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.RecurringBillEntity
import java.time.LocalDate

object BillingCycleHelper {
    fun advanceDueDate(currentEpochDay: Long, cycle: BillingCycle): Long {
        val date = LocalDate.ofEpochDay(currentEpochDay)
        val next = when (cycle) {
            BillingCycle.WEEKLY -> date.plusWeeks(1)
            BillingCycle.MONTHLY -> date.plusMonths(1)
            BillingCycle.QUARTERLY -> date.plusMonths(3)
            BillingCycle.YEARLY -> date.plusYears(1)
        }
        return next.toEpochDay()
    }

    fun previousDueDate(currentEpochDay: Long, cycle: BillingCycle): Long {
        val date = LocalDate.ofEpochDay(currentEpochDay)
        val prev = when (cycle) {
            BillingCycle.WEEKLY -> date.minusWeeks(1)
            BillingCycle.MONTHLY -> date.minusMonths(1)
            BillingCycle.QUARTERLY -> date.minusMonths(3)
            BillingCycle.YEARLY -> date.minusYears(1)
        }
        return prev.toEpochDay()
    }

    /** How far through the current cycle [today] is, 0 (just renewed) .. 1 (due). */
    fun cycleProgress(nextDueEpochDay: Long, cycle: BillingCycle, todayEpochDay: Long): Float {
        val start = previousDueDate(nextDueEpochDay, cycle)
        val length = (nextDueEpochDay - start).coerceAtLeast(1L)
        return ((todayEpochDay - start).toFloat() / length).coerceIn(0f, 1f)
    }

    fun monthlyEquivalentMinor(bill: RecurringBillEntity): Long {
        if (!bill.isActive) return 0L
        return when (bill.billingCycle) {
            BillingCycle.WEEKLY -> (bill.amountMinor * 52L) / 12L
            BillingCycle.MONTHLY -> bill.amountMinor
            BillingCycle.QUARTERLY -> bill.amountMinor / 3L
            BillingCycle.YEARLY -> bill.amountMinor / 12L
        }
    }

    fun yearlyEquivalentMinor(bill: RecurringBillEntity): Long {
        if (!bill.isActive) return 0L
        return when (bill.billingCycle) {
            BillingCycle.WEEKLY -> bill.amountMinor * 52L
            BillingCycle.MONTHLY -> bill.amountMinor * 12L
            BillingCycle.QUARTERLY -> bill.amountMinor * 4L
            BillingCycle.YEARLY -> bill.amountMinor
        }
    }
}
