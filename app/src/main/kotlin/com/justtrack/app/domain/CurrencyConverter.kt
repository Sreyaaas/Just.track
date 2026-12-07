package com.justtrack.app.domain

import java.math.BigDecimal
import java.math.RoundingMode

object CurrencyConverter {
    /**
     * Offline reference rates relative to 1 INR (how many INR per 1 unit of currency).
     * Users can override any rate inline when logging an expense.
     */
    private val inrPerUnit: Map<String, Double> = linkedMapOf(
        "INR" to 1.0,
        "USD" to 85.0,
        "EUR" to 92.0,
        "GBP" to 108.0,
        "AED" to 23.15,
        "SGD" to 63.5,
        "THB" to 2.50,
        "JPY" to 0.56,
        "MYR" to 19.2,
        "AUD" to 55.5,
        "CAD" to 61.0,
        "CHF" to 96.5,
    )

    val supportedCurrencies: List<String> = inrPerUnit.keys.toList()

    /**
     * Default rate: how many units of [toCurrency] per 1 [fromCurrency].
     */
    fun defaultRate(fromCurrency: String, toCurrency: String): Double {
        if (fromCurrency.equals(toCurrency, ignoreCase = true)) return 1.0
        val fromInr = inrPerUnit[fromCurrency.uppercase()] ?: return 1.0
        val toInr = inrPerUnit[toCurrency.uppercase()] ?: return 1.0
        return fromInr / toInr
    }

    fun convertMinor(amountMinor: Long, rate: Double): Long {
        if (amountMinor <= 0L || rate <= 0.0) return amountMinor
        return BigDecimal.valueOf(amountMinor)
            .multiply(BigDecimal.valueOf(rate))
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
            .coerceAtLeast(1L)
    }

    fun formatRate(rate: Double): String {
        return BigDecimal.valueOf(rate)
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }
}
