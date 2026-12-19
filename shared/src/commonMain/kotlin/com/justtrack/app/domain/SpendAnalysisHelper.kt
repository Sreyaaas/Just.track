package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType

data class DailyAverageSummary(
    val coreDailyAvgMinor: Long,
    val rawDailyAvgMinor: Long,
    val coreTotalMinor: Long,
    val totalMinor: Long,
    val excludedMinor: Long,
    val excludedCount: Int,
    val excludedItems: List<TransactionDetailRow> = emptyList(),
)

object SpendAnalysisHelper {
    private val fixedCategoryKeywords = listOf(
        "rent", "pg", "hostel", "housing", "emi", "lease", "deposit", "tuition", "insurance",
    )

    private val notALetter = Regex("[^a-z0-9]+")

    /** Whole words only ("House rent", "Car EMI", "PG"), so "Gemini", "Chemist" or "Sent to parents" aren't fixed. */
    fun isFixedCategoryName(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val words = name.lowercase().split(notALetter)
        return words.any { word -> fixedCategoryKeywords.any { word == it || word == it + "s" } }
    }

    /**
     * Computes a realistic daily average spend by excluding:
     * 1) Fixed/housing categories (rent, PG, EMI, etc.) FIRST so they don't skew the median.
     * 2) Large one-off variable spikes (e.g., buying a ₹50k laptop/phone) that exceed
     *    4x the variable median (with a >1000 minor-unit floor) or >3x median & >=20% of variable spend.
     */
    fun computeDailyAverage(
        expenses: List<TransactionDetailRow>,
        daySpan: Long,
        excludeOutliers: Boolean = true,
    ): DailyAverageSummary {
        val safeDays = daySpan.coerceAtLeast(1L)
        val expenseOnly = expenses.filter { it.type == TransactionType.EXPENSE && it.mySpendMinor > 0L }
        if (expenseOnly.isEmpty()) {
            return DailyAverageSummary(0L, 0L, 0L, 0L, 0L, 0, emptyList())
        }
        val total = expenseOnly.sumOf { it.mySpendMinor }
        val rawAvg = total / safeDays

        if (!excludeOutliers) {
            return DailyAverageSummary(
                coreDailyAvgMinor = rawAvg,
                rawDailyAvgMinor = rawAvg,
                coreTotalMinor = total,
                totalMinor = total,
                excludedMinor = 0L,
                excludedCount = 0,
                excludedItems = emptyList(),
            )
        }

        // Step 1: Separate fixed/rent categories first
        val (fixedOutliers, variableExpenses) = expenseOnly.partition { tx ->
            isFixedCategoryName(tx.categoryName) || isFixedCategoryName(tx.description)
        }

        if (variableExpenses.isEmpty()) {
            return DailyAverageSummary(
                coreDailyAvgMinor = rawAvg,
                rawDailyAvgMinor = rawAvg,
                coreTotalMinor = total,
                totalMinor = total,
                excludedMinor = 0L,
                excludedCount = 0,
                excludedItems = emptyList(),
            )
        }

        // Step 2: Detect large one-off spikes among variable expenses
        val sortedVar = variableExpenses.map { it.mySpendMinor }.sorted()
        val varMedian = sortedVar[sortedVar.size / 2]
        val varTotal = variableExpenses.sumOf { it.mySpendMinor }

        val (spikeOutliers, core) = if (variableExpenses.size >= 3) {
            variableExpenses.partition { tx ->
                val overFourX = tx.mySpendMinor > maxOf(varMedian * 4L, 100_000L) // > 4x median and > ₹1,000
                val overThreeXAndSignificant = tx.mySpendMinor > varMedian * 3L &&
                    tx.mySpendMinor * 10L >= varTotal * 2L // >= 20% of variable total
                overFourX || overThreeXAndSignificant
            }
        } else {
            emptyList<TransactionDetailRow>() to variableExpenses
        }

        if (core.isEmpty()) {
            return DailyAverageSummary(
                coreDailyAvgMinor = rawAvg,
                rawDailyAvgMinor = rawAvg,
                coreTotalMinor = total,
                totalMinor = total,
                excludedMinor = 0L,
                excludedCount = 0,
                excludedItems = emptyList(),
            )
        }

        val allExcluded = fixedOutliers + spikeOutliers
        val coreTotal = core.sumOf { it.mySpendMinor }
        val excludedTotal = total - coreTotal
        return DailyAverageSummary(
            coreDailyAvgMinor = coreTotal / safeDays,
            rawDailyAvgMinor = rawAvg,
            coreTotalMinor = coreTotal,
            totalMinor = total,
            excludedMinor = excludedTotal,
            excludedCount = allExcluded.size,
            excludedItems = allExcluded.sortedByDescending { it.mySpendMinor },
        )
    }
}
