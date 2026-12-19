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

/** A trip bill between other people. It counts towards the trip, not towards you. */
val TransactionDetailRow.isBetweenOthers: Boolean
    get() = type == TransactionType.EXPENSE && !tripPaidBy.isNullOrBlank() && tripOwedMinor <= 0L

/**
 * Entries that belong in your own lists: not paid back in full, not between other people, and not a friend's money
 * you're holding (that's theirs, in Settle up).
 */
val TransactionDetailRow.isYours: Boolean
    get() = !(amountMinor == 0L && tripSettledMinor > 0L) && !isBetweenOthers && !HeldMoney.isHeld(type, via)
