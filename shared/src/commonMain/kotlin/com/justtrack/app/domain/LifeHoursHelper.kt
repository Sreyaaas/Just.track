package com.justtrack.app.domain

object LifeHoursHelper {
    /**
     * Translates an expense amount into hours of work based on monthly income & work hours.
     * Returns null when income is unset or the amount represents < 0.5 hours of work.
     */
    fun formatWorkHours(
        amountMinor: Long,
        monthlyIncomeMinor: Long,
        monthlyWorkHours: Int = 160,
    ): String? {
        if (monthlyIncomeMinor <= 0L || amountMinor <= 0L || monthlyWorkHours <= 0) return null
        val hourlyMinor = monthlyIncomeMinor.toDouble() / monthlyWorkHours.toDouble()
        if (hourlyMinor <= 0.0) return null
        val hours = amountMinor.toDouble() / hourlyMinor
        if (hours < 0.5) return null
        return if (hours >= 40.0) {
            val days = hours / 8.0
            "${ExactDecimal.formatFixed(hours, 0)} hrs (${ExactDecimal.formatFixed(days, 1)}d) of work"
        } else {
            "${ExactDecimal.formatFixed(hours, 1)} hrs of work"
        }
    }
}
