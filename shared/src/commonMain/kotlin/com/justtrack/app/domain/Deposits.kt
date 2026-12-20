package com.justtrack.app.domain

import kotlinx.datetime.plus
import kotlin.math.pow

/**
 * What a bank deposit is worth, the way Indian banks work it out: interest added every quarter (compounded
 * quarterly), and simple interest for a fixed deposit under six months. Amounts in paise, days as epoch days.
 */
object Deposits {
    private const val YEAR = 365.0

    /** A fixed deposit of [principal] at [ratePercent] a year, from [startDay], as it stands on [onDay]. */
    fun fdValue(principal: Long, ratePercent: Double, startDay: Long, onDay: Long): Long {
        if (principal <= 0L || ratePercent <= 0.0 || onDay <= startDay) return principal.coerceAtLeast(0L)
        val days = (onDay - startDay).toDouble()
        val years = days / YEAR
        val value = if (days < 182) {
            principal * (1 + ratePercent / 100.0 * years)
        } else {
            principal * (1 + ratePercent / 400.0).pow(4 * years)
        }
        return value.toLong()
    }

    /** At maturity: the same, on the maturity day. */
    fun fdMaturity(principal: Long, ratePercent: Double, startDay: Long, maturityDay: Long) =
        fdValue(principal, ratePercent, startDay, maturityDay)

    /**
     * A recurring deposit of [instalment] a month for [months] months: each instalment earns from the month it goes in
     * until maturity, compounded quarterly.
     */
    fun rdMaturity(instalment: Long, ratePercent: Double, months: Int): Long {
        if (instalment <= 0L || months <= 0) return 0L
        if (ratePercent <= 0.0) return instalment * months
        val q = ratePercent / 400.0
        return (1..months).sumOf { k ->
            // The k-th instalment from the end has k months to grow.
            instalment * (1 + q).pow(k / 3.0)
        }.toLong()
    }

    /** What a recurring deposit holds after [paid] instalments, [monthsSinceFirst] months after the first. */
    fun rdValue(instalment: Long, ratePercent: Double, paid: Int, monthsSinceFirst: Int): Long {
        if (instalment <= 0L || paid <= 0) return 0L
        if (ratePercent <= 0.0) return instalment * paid
        val q = ratePercent / 400.0
        return (0 until paid).sumOf { i ->
            val grown = (monthsSinceFirst - i).coerceAtLeast(0)
            instalment * (1 + q).pow(grown / 3.0)
        }.toLong()
    }

    /** Whole months from [startDay] to [endDay], counting a month only when its day has come. */
    fun monthsBetween(startDay: Long, endDay: Long): Int {
        val a = kotlinx.datetime.LocalDate.fromEpochDays(startDay.toInt())
        val b = kotlinx.datetime.LocalDate.fromEpochDays(endDay.toInt())
        var m = (b.year - a.year) * 12 + (b.monthNumber - a.monthNumber)
        if (b.dayOfMonth < a.dayOfMonth) m--
        return m.coerceAtLeast(0)
    }

    /** The day [months] months after [startDay]. */
    fun plusMonths(startDay: Long, months: Int): Long =
        kotlinx.datetime.LocalDate.fromEpochDays(startDay.toInt()).plus(kotlinx.datetime.DatePeriod(months = months)).toEpochDays().toLong()
}
