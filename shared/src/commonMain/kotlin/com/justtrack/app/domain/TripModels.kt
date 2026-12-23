package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow

data class TripMemberBalance(
    val memberName: String,
    val owedByMemberMinor: Long,
    val paidBackMinor: Long,
    val entries: List<TransactionDetailRow>,
) {
    val netOwedToYouMinor: Long get() = owedByMemberMinor - paidBackMinor
}

data class TripCategoryBreakdown(
    val categoryName: String,
    val iconKey: String?,
    val colorHex: Long,
    val amountMinor: Long,
    val percentage: Float,
    /** Your part of it. [amountMinor] is everyone's. */
    val yourMinor: Long = 0L,
)
