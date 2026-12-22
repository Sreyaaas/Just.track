package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType

/**
 * What an entry adds to your own spending: only your share of a bill a friend paid, the whole
 * amount of everything else. MY_SPEND_SQL in Daos.kt is the same rule in SQL.
 */
fun mySpendMinor(type: TransactionType, amountMinor: Long, tripPaidBy: String?, tripOwedMinor: Long): Long =
    if (type == TransactionType.EXPENSE && !tripPaidBy.isNullOrBlank()) {
        tripOwedMinor.coerceIn(0L, amountMinor.coerceAtLeast(0L))
    } else {
        amountMinor
    }

val TransactionDetailRow.mySpendMinor: Long get() = mySpendMinor(type, amountMinor, tripPaidBy, tripOwedMinor)

val TransactionEntity.mySpendMinor: Long get() = mySpendMinor(type, amountMinor, tripPaidBy, tripOwedMinor)

/**
 * Your share in the budget's currency: a $50 trip bill counts as about ₹4,250 against a rupee budget,
 * not ₹50. Uses the app's offline reference rates.
 */
fun TransactionDetailRow.mySpendIn(budgetCurrency: String): Long {
    val own = mySpendMinor
    if (currency.isBlank() || currency.equals(budgetCurrency, ignoreCase = true)) return own
    return CurrencyConverter.convertMinor(own, CurrencyConverter.defaultRate(currency, budgetCurrency))
}

/** A trip bill between other people. It counts towards the trip, not towards you. */
val TransactionDetailRow.isBetweenOthers: Boolean
    get() = type == TransactionType.EXPENSE && !tripPaidBy.isNullOrBlank() && tripOwedMinor <= 0L

/**
 * Entries that belong in your own lists: not paid back in full, not between other people, and not a friend's money
 * you're holding (that's theirs, in Settle up).
 */
val TransactionDetailRow.isYours: Boolean
    get() = !(amountMinor == 0L && tripSettledMinor > 0L) && !isBetweenOthers && !HeldMoney.isHeld(type, via)

/** [amountMinor] of [from] in [to], at the app's offline rates; unchanged when they're the same or unknown. */
fun moneyIn(amountMinor: Long, from: String, to: String): Long {
    if (from.isBlank() || from.equals(to, ignoreCase = true)) return amountMinor
    val rate = CurrencyConverter.defaultRate(from, to)
    // convertMinor only takes amounts above zero; an overdrawn balance keeps its sign.
    return if (amountMinor < 0L) -CurrencyConverter.convertMinor(-amountMinor, rate) else CurrencyConverter.convertMinor(amountMinor, rate)
}

/**
 * The entry with its amounts in [currency], for adding up. Only for totals and charts: never save it, or open it to
 * edit, since the real entry keeps the currency it was paid in.
 */
fun TransactionDetailRow.inCurrency(currency: String): TransactionDetailRow =
    if (this.currency.isBlank() || this.currency.equals(currency, ignoreCase = true)) this else copy(
        amountMinor = moneyIn(amountMinor, this.currency, currency),
        tripOwedMinor = moneyIn(tripOwedMinor, this.currency, currency),
        currency = currency,
    )

fun TransactionEntity.inCurrency(currency: String): TransactionEntity =
    if (this.currency.isBlank() || this.currency.equals(currency, ignoreCase = true)) this else copy(
        amountMinor = moneyIn(amountMinor, this.currency, currency),
        tripOwedMinor = moneyIn(tripOwedMinor, this.currency, currency),
        currency = currency,
    )
