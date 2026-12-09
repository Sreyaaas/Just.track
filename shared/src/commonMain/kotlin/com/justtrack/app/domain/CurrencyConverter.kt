package com.justtrack.app.domain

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
        val exact = ExactDecimal.ofDouble(rate)
        val product = exact?.let { r ->
            val p = amountMinor * r.unscaled
            if (r.unscaled != 0L && p / r.unscaled != amountMinor) null else ExactDecimal(p, r.scale)
        }
        val rounded = product?.rounded(0)?.unscaled
            ?: kotlin.math.floor(amountMinor * rate + 0.5).toLong()
        return rounded.coerceAtLeast(1L)
    }

    fun formatRate(rate: Double): String {
        val exact = ExactDecimal.ofDouble(rate) ?: return ExactDecimal.formatFixed(rate, 2).trimEnd('0').trimEnd('.')
        return exact.rounded(2).stripped().plain()
    }
}
