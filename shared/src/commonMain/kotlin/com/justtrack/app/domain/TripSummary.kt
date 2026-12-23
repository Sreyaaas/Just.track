package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TripEntity
import kotlinx.datetime.LocalDate

data class TripSummary(
    val tripEntity: TripEntity,
    val tripName: String,
    val totalSpentMinor: Long,
    val totalPaidGrossMinor: Long = totalSpentMinor,
    val totalSettledBackMinor: Long = 0L,
    val yourNetSpentMinor: Long,
    val totalOwedToYouMinor: Long,
    val dailyAverageMinor: Long,
    val entryCount: Int,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val members: List<String>,
    val budgetMinor: Long?,
    val memberBalances: List<TripMemberBalance>,
    val dailySpendBars: List<Pair<LocalDate, Long>>,
    val biggestExpense: TransactionDetailRow?,
    val categories: List<TripCategoryBreakdown>,
    val transactions: List<TransactionDetailRow>,
    val group: TripGroup = TripGroup.EMPTY,
    /** Your share of each day in [dailySpendBars]. */
    val yourDailyBars: List<Pair<LocalDate, Long>> = emptyList(),
    val yourDailyAverageMinor: Long = 0L,
)
