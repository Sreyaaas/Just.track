package com.justtrack.app.domain

enum class PetMood { THRILLED, HAPPY, CALM, WORRIED, SLEEPY }

object MoneyPet {
    /**
     * How the pet feels. [lastLoggedDay] is the last epoch day something was written down. [spentMinor] and
     * [budgetMinor] are this month's; with no budget (0) it's simply calm. [dayOfMonth] of [daysInMonth] says how much should be left.
     */
    fun mood(lastLoggedDay: Long?, today: Long, spentMinor: Long, budgetMinor: Long, dayOfMonth: Int, daysInMonth: Int): PetMood {
        val used = if (budgetMinor > 0L) spentMinor.toDouble() / budgetMinor else null
        val gone = dayOfMonth.toDouble() / daysInMonth.coerceAtLeast(1)
        return when {
            used != null && (used > 1.0 || used > gone + 0.15) -> PetMood.WORRIED
            lastLoggedDay != null && today - lastLoggedDay >= 3 -> PetMood.SLEEPY
            used == null || lastLoggedDay == null -> PetMood.CALM
            used < gone - 0.1 -> PetMood.THRILLED
            else -> PetMood.HAPPY
        }
    }
}
