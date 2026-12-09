package com.justtrack.app.domain

object CalculatorEngine {
    private val operators = setOf('+', '-', '*', '/')

    /** An exact fraction n/d with d > 0, so keypad sums never pick up floating-point noise. */
    private data class Fraction(val n: Long, val d: Long) {
        fun plus(o: Fraction): Fraction? = combine(o, 1L)

        fun minus(o: Fraction): Fraction? = combine(o, -1L)

        private fun combine(o: Fraction, sign: Long): Fraction? {
            val left = mul(n, o.d) ?: return null
            val right = mul(o.n * sign, d) ?: return null
            val den = mul(d, o.d) ?: return null
            val sum = left + right
            if ((left > 0 && right > 0 && sum < 0) || (left < 0 && right < 0 && sum > 0)) return null
            return of(sum, den)
        }

        fun times(o: Fraction): Fraction? {
            val g1 = gcd(n, o.d)
            val g2 = gcd(o.n, d)
            val num = mul(n / g1, o.n / g2) ?: return null
            val den = mul(d / g2, o.d / g1) ?: return null
            return of(num, den)
        }

        fun div(o: Fraction): Fraction? {
            if (o.n == 0L) return null
            return times(of(o.d, o.n))
        }

        companion object {
            fun of(n: Long, d: Long): Fraction {
                val g = gcd(n, d)
                val (nn, dd) = n / g to d / g
                return if (dd < 0) Fraction(-nn, -dd) else Fraction(nn, dd)
            }

            fun gcd(a: Long, b: Long): Long {
                var x = kotlin.math.abs(a)
                var y = kotlin.math.abs(b)
                while (y != 0L) {
                    val t = x % y
                    x = y
                    y = t
                }
                return if (x == 0L) 1L else x
            }

            fun mul(a: Long, b: Long): Long? {
                if (a == 0L || b == 0L) return 0L
                if (a == Long.MIN_VALUE || b == Long.MIN_VALUE) return null
                val r = a * b
                return if (r / b != a) null else r
            }
        }
    }

    /**
     * Evaluates simple arithmetic expressions entered on the quick-entry keypad
     * (e.g., "120+30", "150*2-40", "500/4"). Returns null if invalid or <= 0.
     */
    fun evaluateMinor(expression: String): Long? {
        val cleaned = expression.replace(",", "").replace(" ", "").trim()
        if (cleaned.isEmpty()) return null

        val value = evaluateExpression(cleaned) ?: return null
        if (value.n <= 0L) return null
        val hundredths = Fraction.mul(value.n, 200L) ?: return null
        val twiceDen = Fraction.mul(value.d, 2L) ?: return null
        // Half up to whole minor units: floor(n * 100 / d + 1/2).
        return (hundredths + value.d) / twiceDen
    }

    fun evaluateDisplay(expression: String): String? {
        val minor = evaluateMinor(expression) ?: return null
        return MoneyFormat.formatPlainNumber(minor)
    }

    fun hasPendingOperator(expression: String): Boolean {
        val trimmed = expression.trim()
        return trimmed.drop(1).any { it in operators }
    }

    private fun evaluateExpression(expr: String): Fraction? {
        val sanitized = if (expr.lastOrNull() in operators) expr.dropLast(1) else expr
        if (sanitized.isEmpty()) return null

        val tokens = tokenize(sanitized) ?: return null
        if (tokens.isEmpty()) return null

        // First pass: * and /
        val reduced = mutableListOf<Any>()
        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            if (token == '*' || token == '/') {
                if (reduced.isEmpty()) return null
                val left = reduced.removeAt(reduced.lastIndex) as? Fraction ?: return null
                val right = tokens.getOrNull(i + 1) as? Fraction ?: return null
                val result = if (token == '*') left.times(right) else left.div(right)
                reduced.add(result ?: return null)
                i += 2
            } else {
                reduced.add(token)
                i++
            }
        }

        // Second pass: + and -
        var acc = reduced.firstOrNull() as? Fraction ?: return null
        var j = 1
        while (j < reduced.size) {
            val op = reduced[j] as? Char ?: return null
            val right = reduced.getOrNull(j + 1) as? Fraction ?: return null
            acc = (if (op == '+') acc.plus(right) else acc.minus(right)) ?: return null
            j += 2
        }
        return acc
    }

    private fun number(text: String): Fraction? {
        val dec = ExactDecimal.parse(text) ?: return null
        return Fraction.of(dec.unscaled, ExactDecimal.pow10(dec.scale))
    }

    private fun tokenize(expr: String): List<Any>? {
        val result = mutableListOf<Any>()
        var idx = 0
        while (idx < expr.length) {
            val ch = expr[idx]
            if (ch in operators) {
                if (result.isEmpty() && ch == '-') {
                    val numStart = idx
                    idx++
                    while (idx < expr.length && (expr[idx].isDigit() || expr[idx] == '.')) idx++
                    val num = number(expr.substring(numStart, idx)) ?: return null
                    result.add(num)
                } else if (result.lastOrNull() is Fraction) {
                    result.add(ch)
                    idx++
                } else {
                    return null
                }
            } else if (ch.isDigit() || ch == '.') {
                val numStart = idx
                var dotCount = if (ch == '.') 1 else 0
                idx++
                while (idx < expr.length && (expr[idx].isDigit() || expr[idx] == '.')) {
                    if (expr[idx] == '.') dotCount++
                    if (dotCount > 1) return null
                    idx++
                }
                val sub = expr.substring(numStart, idx)
                val normalized = if (sub == ".") "0" else sub
                val num = number(normalized) ?: return null
                result.add(num)
            } else {
                return null
            }
        }
        return result
    }
}

object MoneyFormat {
    fun symbolFor(currency: String): String = when (currency.uppercase()) {
        "INR" -> "₹"
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        "JPY" -> "¥"
        else -> "$currency "
    }

    fun format(
        amountMinor: Long,
        currency: String = "INR",
        showPlus: Boolean = false,
        masked: Boolean = false,
    ): String {
        if (masked) return "${symbolFor(currency)}••••"
        val sign = when {
            amountMinor < 0 -> "-"
            showPlus && amountMinor > 0 -> "+"
            else -> ""
        }
        val absMinor = kotlin.math.abs(amountMinor)
        val whole = absMinor / 100
        val fraction = (absMinor % 100).toInt()
        val formattedWhole = if (currency.equals("INR", ignoreCase = true)) {
            formatIndianGrouping(whole)
        } else {
            formatWesternGrouping(whole)
        }
        val sym = symbolFor(currency)
        return if (fraction == 0) {
            "$sign$sym$formattedWhole"
        } else {
            "$sign$sym$formattedWhole.${fraction.toString().padStart(2, '0')}"
        }
    }

    fun formatCompact(
        amountMinor: Long,
        currency: String = "INR",
        masked: Boolean = false,
    ): String {
        if (masked) return "${symbolFor(currency)}••••"
        val absMinor = kotlin.math.abs(amountMinor)
        val sym = symbolFor(currency)
        val sign = if (amountMinor < 0) "-" else ""
        val rupees = absMinor / 100.0
        return when {
            rupees >= 1_00_000 -> "$sign$sym${ExactDecimal.formatFixed(rupees / 1_00_000, 1)}L"
            rupees >= 10_000 -> "$sign$sym${ExactDecimal.formatFixed(rupees / 1000, 1)}k"
            else -> format(amountMinor, currency)
        }
    }

    fun formatPlainNumber(amountMinor: Long): String {
        val absMinor = kotlin.math.abs(amountMinor)
        val whole = absMinor / 100
        val fraction = (absMinor % 100).toInt()
        return if (fraction == 0) {
            whole.toString()
        } else {
            "$whole.${fraction.toString().padStart(2, '0')}".trimEnd('0').trimEnd('.')
        }
    }

    private fun formatWesternGrouping(value: Long): String =
        value.toString().reversed().chunked(3).joinToString(",").reversed()

    private fun formatIndianGrouping(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val lastThree = s.takeLast(3)
        val rest = s.dropLast(3)
        val grouped = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$grouped,$lastThree"
    }
}
