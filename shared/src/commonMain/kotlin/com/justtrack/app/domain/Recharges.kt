package com.justtrack.app.domain

/** Who a recharge is with: mobile operators and DTH, each with the validities their plans come in. */
enum class RechargeOperator(val label: String, val dth: Boolean, val validities: List<Int>) {
    JIO("Jio", false, listOf(28, 56, 84, 365)),
    AIRTEL("Airtel", false, listOf(28, 56, 84, 365)),
    VI("Vi", false, listOf(28, 56, 84, 365)),
    BSNL("BSNL", false, listOf(28, 54, 90, 365)),
    TATA_PLAY("Tata Play", true, listOf(30, 90, 180, 365)),
    AIRTEL_DTH("Airtel DTH", true, listOf(30, 90, 180, 365)),
    DISH_TV("Dish TV", true, listOf(30, 90, 180, 365)),
    SUN_DIRECT("Sun Direct", true, listOf(30, 90, 180, 365)),
    ;

    companion object {
        fun of(name: String?): RechargeOperator? = entries.firstOrNull { it.name == name }
    }
}

object Recharges {
    /** What mobile plans usually give a day. */
    val dataOptions = listOf("1 GB/day", "1.5 GB/day", "2 GB/day", "2.5 GB/day", "3 GB/day", "Unlimited 5G")

    /** "98•••••210": enough to tell numbers apart without showing the whole thing. */
    fun maskNumber(number: String): String {
        val digits = number.filter { it.isLetterOrDigit() }
        return if (digits.length <= 5) digits else digits.take(2) + "•".repeat(digits.length - 5) + digits.takeLast(3)
    }

    /** "Jio · 98•••••210" when there's no better name. */
    fun defaultName(operator: RechargeOperator?, number: String): String =
        listOfNotNull(operator?.label, number.takeIf { it.isNotBlank() }?.let { maskNumber(it) }).joinToString(" · ").ifBlank { "Recharge" }

    fun validityText(days: Int): String = when {
        days % 365 == 0 -> if (days == 365) "1 year" else "${days / 365} years"
        days == 28 -> "28 days"
        else -> "$days days"
    }
}
