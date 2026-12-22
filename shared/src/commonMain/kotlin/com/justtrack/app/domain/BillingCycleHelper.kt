package com.justtrack.app.domain

import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.RecurringBillEntity

object BillingCycleHelper {

    /**
     * Moves a due date by whole cycles. Monthly, quarterly and yearly bills keep their day of the
     * month ([anchorDay]): a bill on the 31st is due on 28/29 Feb and back on 31 Mar, instead of
     * drifting to the 28th for good. Without an anchor, the current date's day is used.
     */
    fun shiftDueDate(currentEpochDay: Long, cycle: BillingCycle, cycles: Long, anchorDay: Int? = null): Long {
        val date = dateOfEpochDay(currentEpochDay)
        val months = when (cycle) {
            BillingCycle.WEEKLY -> return date.plusWeeks(cycles).toEpochDay()
            BillingCycle.MONTHLY -> 1L
            BillingCycle.QUARTERLY -> 3L
            BillingCycle.YEARLY -> 12L
        }
        val target = yearMonthOf(date).plusMonths(months * cycles)
        val day = (anchorDay ?: date.day).coerceIn(1, 31)
        return target.atDay(minOf(day, target.lengthOfMonth())).toEpochDay()
    }

    fun advanceDueDate(currentEpochDay: Long, cycle: BillingCycle, anchorDay: Int? = null): Long =
        shiftDueDate(currentEpochDay, cycle, 1, anchorDay)

    fun previousDueDate(currentEpochDay: Long, cycle: BillingCycle, anchorDay: Int? = null): Long =
        shiftDueDate(currentEpochDay, cycle, -1, anchorDay)

    fun advance(bill: RecurringBillEntity): Long = nextAfter(bill, bill.nextDueEpochDay)

    /** The due date after [fromEpochDay]: a recharge's validity in days, otherwise one cycle on. */
    fun nextAfter(bill: RecurringBillEntity, fromEpochDay: Long): Long =
        bill.validityDays?.takeIf { it > 0 }?.let { fromEpochDay + it }
            ?: advanceDueDate(fromEpochDay, bill.billingCycle, anchorDayFor(bill))

    /**
     * The due date once it's paid on [paidOnEpochDay]. A recharge that had run out starts again from the day it's
     * recharged; one done early adds to what was left. Other bills keep their own day, however late they're paid.
     */
    fun dueAfterPaying(bill: RecurringBillEntity, paidOnEpochDay: Long): Long =
        bill.validityDays?.takeIf { it > 0 }?.let { maxOf(bill.nextDueEpochDay, paidOnEpochDay) + it } ?: advance(bill)

    /** When the cycle the bill is in now began. */
    fun cycleStart(bill: RecurringBillEntity): Long =
        bill.validityDays?.takeIf { it > 0 }?.let { bill.nextDueEpochDay - it }
            ?: previousDueDate(bill.nextDueEpochDay, bill.billingCycle, anchorDayFor(bill))

    fun cycleProgress(bill: RecurringBillEntity, todayEpochDay: Long): Float {
        val start = cycleStart(bill)
        val length = (bill.nextDueEpochDay - start).coerceAtLeast(1L)
        return ((todayEpochDay - start).toFloat() / length).coerceIn(0f, 1f)
    }

    /** The day of the month a bill is due on; null for weekly bills. */
    fun anchorDayFor(bill: RecurringBillEntity): Int? =
        if (bill.billingCycle == BillingCycle.WEEKLY) {
            null
        } else {
            bill.anchorDayOfMonth ?: dateOfEpochDay(bill.nextDueEpochDay).day
        }

    /** Anchor to store when a bill's due date is set to [dueEpochDay] by hand. */
    fun anchorForNewDueDate(cycle: BillingCycle, dueEpochDay: Long): Int? =
        if (cycle == BillingCycle.WEEKLY) null else dateOfEpochDay(dueEpochDay).day

    /** How far through the current cycle [today] is, 0 (just renewed) .. 1 (due). */
    fun cycleProgress(nextDueEpochDay: Long, cycle: BillingCycle, todayEpochDay: Long, anchorDay: Int? = null): Float {
        val start = previousDueDate(nextDueEpochDay, cycle, anchorDay)
        val length = (nextDueEpochDay - start).coerceAtLeast(1L)
        return ((todayEpochDay - start).toFloat() / length).coerceIn(0f, 1f)
    }

    fun monthlyEquivalentMinor(bill: RecurringBillEntity): Long {
        if (!bill.isActive) return 0L
        bill.validityDays?.takeIf { it > 0 }?.let { return (bill.amountMinor * 365L) / (12L * it) }
        return when (bill.billingCycle) {
            BillingCycle.WEEKLY -> (bill.amountMinor * 52L) / 12L
            BillingCycle.MONTHLY -> bill.amountMinor
            BillingCycle.QUARTERLY -> bill.amountMinor / 3L
            BillingCycle.YEARLY -> bill.amountMinor / 12L
        }
    }

    fun yearlyEquivalentMinor(bill: RecurringBillEntity): Long {
        if (!bill.isActive) return 0L
        bill.validityDays?.takeIf { it > 0 }?.let { return (bill.amountMinor * 365L) / it }
        return when (bill.billingCycle) {
            BillingCycle.WEEKLY -> bill.amountMinor * 52L
            BillingCycle.MONTHLY -> bill.amountMinor * 12L
            BillingCycle.QUARTERLY -> bill.amountMinor * 4L
            BillingCycle.YEARLY -> bill.amountMinor
        }
    }
}
