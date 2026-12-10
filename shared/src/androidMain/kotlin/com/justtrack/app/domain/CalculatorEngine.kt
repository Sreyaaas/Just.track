package com.justtrack.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToLong

object CalculatorEngine {
    private val operators = setOf('+', '-', '*', '/')

    /**
     * Evaluates simple arithmetic expressions entered on the quick-entry keypad
     * (e.g., "120+30", "150*2-40", "500/4"). Returns null if invalid or <= 0.
     */
    fun evaluateMinor(expression: String): Long? {
        val cleaned = expression.replace(",", "").replace(" ", "").trim()
        if (cleaned.isEmpty()) return null

        val value = evaluateExpression(cleaned) ?: return null
        if (value <= BigDecimal.ZERO) return null
        return value.multiply(BigDecimal(100))
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
    }

    fun evaluateDisplay(expression: String): String? {
        val minor = evaluateMinor(expression) ?: return null
        return MoneyFormat.formatPlainNumber(minor)
    }

    fun hasPendingOperator(expression: String): Boolean {
        val trimmed = expression.trim()
        return trimmed.drop(1).any { it in operators }
    }

    private fun evaluateExpression(expr: String): BigDecimal? {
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
                val left = reduced.removeAt(reduced.lastIndex) as? BigDecimal ?: return null
                val right = tokens.getOrNull(i + 1) as? BigDecimal ?: return null
                val result = if (token == '*') {
                    left.multiply(right)
                } else {
                    if (right.compareTo(BigDecimal.ZERO) == 0) return null
                    left.divide(right, 6, RoundingMode.HALF_UP)
                }
                reduced.add(result)
                i += 2
            } else {
                reduced.add(token)
                i++
            }
        }

        // Second pass: + and -
        var acc = reduced.firstOrNull() as? BigDecimal ?: return null
        var j = 1
        while (j < reduced.size) {
            val op = reduced[j] as? Char ?: return null
            val right = reduced.getOrNull(j + 1) as? BigDecimal ?: return null
            acc = if (op == '+') acc.add(right) else acc.subtract(right)
            j += 2
        }
        return acc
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
                    val num = expr.substring(numStart, idx).toBigDecimalOrNull() ?: return null
                    result.add(num)
                } else if (result.lastOrNull() is BigDecimal) {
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
                val num = normalized.toBigDecimalOrNull() ?: return null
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
            "%,d".format(java.util.Locale.US, whole)
        }
        val sym = symbolFor(currency)
        return if (fraction == 0) {
            "$sign$sym$formattedWhole"
        } else {
            "$sign$sym$formattedWhole.${"%02d".format(java.util.Locale.US, fraction)}"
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
            rupees >= 10_00_000 -> "$sign$sym${"%.1f".format(java.util.Locale.US, rupees / 1_00_000)}L"
            rupees >= 1_00_000 -> "$sign$sym${"%.1f".format(java.util.Locale.US, rupees / 1_00_000)}L"
            rupees >= 10_000 -> "$sign$sym${"%.1f".format(java.util.Locale.US, rupees / 1000)}k"
            else -> format(amountMinor, currency)
        }
    }

    fun formatPlainNumber(amountMinor: Long): String {
        val absMinor = kotlin.math.abs(amountMinor)
        val whole = absMinor / 100
        val fraction = (absMinor % 100).toInt()
        return if (fraction == 0) whole.toString() else "$whole.${"%02d".format(java.util.Locale.US, fraction)}".trimEnd('0').trimEnd('.')
    }

    private fun formatIndianGrouping(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val lastThree = s.takeLast(3)
        val rest = s.dropLast(3)
        val grouped = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$grouped,$lastThree"
    }
}
