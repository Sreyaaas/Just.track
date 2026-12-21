package com.justtrack.app.domain

/** Who a recharge is with: mobile operators and DTH, each with the validities their plans come in. */
enum class RechargeOperator(val label: String, val dth: Boolean, val validities: List<Int>, val appPackage: String? = null, val appName: String = label) {
    JIO("Jio", false, listOf(28, 56, 84, 365), "com.jio.myjio", "MyJio"),
    AIRTEL("Airtel", false, listOf(28, 56, 84, 365), "com.myairtelapp", "Airtel Thanks"),
    VI("Vi", false, listOf(28, 56, 84, 365), "com.mventus.selfcare.activity", "Vi"),
    BSNL("BSNL", false, listOf(28, 54, 90, 365), "com.bsnl.selfcare", "BSNL Selfcare"),
    TATA_PLAY("Tata Play", true, listOf(30, 90, 180, 365), "com.ryzmedia.tatasky", "Tata Play"),
    AIRTEL_DTH("Airtel DTH", true, listOf(30, 90, 180, 365), "com.myairtelapp", "Airtel Thanks"),
    DISH_TV("Dish TV", true, listOf(30, 90, 180, 365)),
    SUN_DIRECT("Sun Direct", true, listOf(30, 90, 180, 365)),
    ;

    /** The operator's own recharge page, opened in the browser when its app isn't on the phone. */
    val web: String get() = when (this) {
        JIO -> "https://www.jio.com/selfcare/recharge/mobility/"
        AIRTEL -> "https://www.airtel.in/recharge-online"
        VI -> "https://www.myvi.in/prepaid/online-mobile-recharge"
        BSNL -> "https://portal2.bsnl.in/myportal/quickrecharge.do"
        TATA_PLAY -> "https://www.tataplay.com/recharge"
        AIRTEL_DTH -> "https://www.airtel.in/dth-recharge"
        DISH_TV -> "https://www.dishtv.in/recharge"
        SUN_DIRECT -> "https://www.sundirect.in/recharge"
    }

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
