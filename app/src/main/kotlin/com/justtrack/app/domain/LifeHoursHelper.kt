package com.justtrack.app.domain

import java.util.Locale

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
            String.format(Locale.getDefault(), "%.0f hrs (%.1fd) of work", hours, days)
        } else if (hours >= 10.0) {
            String.format(Locale.getDefault(), "%.1f hrs of work", hours)
        } else {
            String.format(Locale.getDefault(), "%.1f hrs of work", hours)
        }
    }
}
