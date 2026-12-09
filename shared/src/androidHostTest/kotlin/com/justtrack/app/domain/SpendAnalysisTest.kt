package com.justtrack.app.domain

import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

class SpendAnalysisTest {

    private val food = 1L
    private val rent = 2L
    private val travel = 3L
    private var nextId = 1L

    private fun tx(
        amountRupees: Long,
        date: LocalDate,
        category: Long? = food,
        note: String = "",
        type: TransactionType = TransactionType.EXPENSE,
    ) = TransactionDetailRow(
        id = nextId++,
        accountId = 1L,
        accountName = "Cash",
        categoryId = category,
        categoryName = when (category) {
            food -> "Food"
            rent -> "Rent"
            travel -> "Travel"
            else -> null
        },
        categoryIconKey = null,
        categoryColorHex = null,
        type = type,
        transferAccountId = null,
        transferAccountName = null,
        amountMinor = amountRupees * 100,
        currency = "INR",
        dateEpochDay = date.toEpochDay(),
        createdAtMillis = 0L,
        description = note,
    )

    @Test
    fun previousPeriodShiftsByMonthsOrDays() {
        val nov = SpendAnalysis.Period.month(YearMonth.of(2026, 11))
        assertEquals(SpendAnalysis.Period.month(YearMonth.of(2026, 10)), nov.previous())

        val quarter = SpendAnalysis.Period.lastMonths(3, LocalDate.of(2026, 12, 8))
        assertEquals(LocalDate.of(2026, 10, 1), quarter.start)
        assertEquals(LocalDate.of(2026, 7, 1), quarter.previous().start)
        assertEquals(LocalDate.of(2026, 9, 30), quarter.previous().end)

        val custom = SpendAnalysis.Period(LocalDate.of(2026, 11, 11), LocalDate.of(2026, 11, 20))
        assertEquals(LocalDate.of(2026, 11, 1), custom.previous().start)
        assertEquals(LocalDate.of(2026, 11, 10), custom.previous().end)
    }

    @Test
    fun runningMonthComparesWithSameDayLastMonth() {
        val today = LocalDate.of(2026, 3, 30)
        val march = SpendAnalysis.Period.month(YearMonth.of(2026, 3))
        assertTrue(march.isRunning(today))
        val comparable = march.comparable(today)
        assertEquals(LocalDate.of(2026, 2, 1), comparable.start)
        assertEquals(LocalDate.of(2026, 2, 28), comparable.end)

        val dec = SpendAnalysis.Period.month(YearMonth.of(2026, 12))
        assertEquals(LocalDate.of(2026, 11, 8), dec.comparable(LocalDate.of(2026, 12, 8)).end)
    }

    @Test
    fun headlineComparesAndCountsOnlyUpToToday() {
        val today = LocalDate.of(2026, 12, 8)
        val all = SpendAnalysis.expenses(
            listOf(
                tx(1_000, LocalDate.of(2026, 12, 2)),
                tx(500, LocalDate.of(2026, 12, 20)),
                tx(1_500, LocalDate.of(2026, 11, 5)),
                tx(9_000, LocalDate.of(2026, 11, 25)),
                tx(4_000, LocalDate.of(2026, 12, 3), type = TransactionType.INCOME),
            ),
        )
        val h = SpendAnalysis.headline(all, SpendAnalysis.Period.month(YearMonth.of(2026, 12)), today, 0L)
        assertEquals(1_000_00L, h.totalMinor)
        assertEquals(1_500_00L, h.previousMinor)
        assertEquals(-500_00L, h.changeMinor)
        assertTrue(h.comparedSoFar)
        assertEquals(1_000_00L / 8, h.dailyAvgMinor)
        assertNull(h.savedPercent)
    }

    @Test
    fun savedPercentUsesIncomeForTheDaysCovered() {
        val today = LocalDate.of(2026, 12, 8)
        val all = listOf(tx(30_000, LocalDate.of(2026, 11, 10)))
        val h = SpendAnalysis.headline(all, SpendAnalysis.Period.month(YearMonth.of(2026, 11)), today, 1_00_000_00L)
        assertEquals(70, h.savedPercent)
        assertFalse(h.comparedSoFar)
        assertFalse(h.hasPrevious)

        assertEquals(1_00_000_00.0 * 15 / 30, SpendAnalysis.incomeFor(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15), 1_00_000_00L), 0.001)
    }

    @Test
    fun monthPaceRunsToTodayAndAveragesEarlierMonths() {
        val today = LocalDate.of(2026, 12, 3)
        val all = listOf(
            tx(100, LocalDate.of(2026, 12, 1)),
            tx(50, LocalDate.of(2026, 12, 3)),
            tx(300, LocalDate.of(2026, 11, 2)),
            tx(100, LocalDate.of(2026, 10, 1)),
        )
        val pace = SpendAnalysis.monthPace(all, YearMonth.of(2026, 12), today)
        assertEquals(listOf(100_00L, 100_00L, 150_00L), pace.current)
        assertEquals(30, pace.previous.size)
        assertEquals(0L, pace.previous[0])
        assertEquals(300_00L, pace.previous.last())
        assertEquals(2, pace.todayIndex)
        // October and November have data, September does not.
        assertEquals(50_00L, pace.average!![0])
        assertEquals(200_00L, pace.average!![30])
    }

    @Test
    fun monthlyAverageSkipsRunningMonth() {
        val today = LocalDate.of(2026, 12, 8)
        val all = listOf(
            tx(1_000, LocalDate.of(2026, 10, 3)),
            tx(3_000, LocalDate.of(2026, 11, 3)),
            tx(200, LocalDate.of(2026, 12, 3)),
        )
        val totals = SpendAnalysis.monthlyTotals(all, SpendAnalysis.Period.lastMonths(3, today), today)
        assertEquals(listOf(1_000_00L, 3_000_00L, 200_00L), totals.map { it.totalMinor })
        assertEquals(2_000_00L, SpendAnalysis.monthlyAverage(totals, today))
    }

    @Test
    fun categoryChangesSplitRisesAndFalls() {
        val today = LocalDate.of(2026, 12, 20)
        val nov = SpendAnalysis.Period.month(YearMonth.of(2026, 11))
        val all = listOf(
            tx(1_200, LocalDate.of(2026, 10, 4), food),
            tx(1_000, LocalDate.of(2026, 10, 5), travel),
            tx(3_300, LocalDate.of(2026, 11, 4), food),
            tx(400, LocalDate.of(2026, 11, 6), travel),
            tx(700, LocalDate.of(2026, 11, 7), null),
        )
        val changes = SpendAnalysis.categoryChanges(all, nov, today)
        assertEquals(listOf("Food", "Uncategorized"), changes.rose.map { it.name })
        assertEquals(2_100_00L, changes.rose[0].changeMinor)
        assertEquals(175, changes.rose[0].percent)
        assertNull(changes.rose[1].percent)
        assertEquals("Travel", changes.fell.single().name)
        assertEquals(-60, changes.fell.single().percent)
    }

    @Test
    fun categorySharesCarrySixMonthTrend() {
        val today = LocalDate.of(2026, 12, 20)
        val nov = SpendAnalysis.Period.month(YearMonth.of(2026, 11))
        val all = listOf(
            tx(300, LocalDate.of(2026, 11, 4), food),
            tx(100, LocalDate.of(2026, 11, 5), travel),
            tx(200, LocalDate.of(2026, 6, 5), food),
            tx(999, LocalDate.of(2026, 5, 5), food),
        )
        val shares = SpendAnalysis.categoryShares(all, nov, today)
        assertEquals("Food", shares.first().name)
        assertEquals(0.75f, shares.first().share, 0.001f)
        assertEquals(listOf(200_00L, 0L, 0L, 0L, 0L, 300_00L), shares.first().trend)
    }

    @Test
    fun fixedNeedsBothBillCategoryAndName() {
        val bills = listOf(
            RecurringBillEntity(name = "Flat rent", amountMinor = 0L, categoryId = rent, nextDueEpochDay = 0L),
        )
        val d = LocalDate.of(2026, 11, 1)
        val current = listOf(
            tx(15_000, d, rent, "Flat rent"),
            tx(15_000, d, rent, "flat RENT Nov"),
            tx(2_000, d, rent, "Deposit"),
            tx(500, d, food, "Flat rent"),
        )
        val split = SpendAnalysis.fixedSplit(current, bills)
        assertEquals(30_000_00L, split.fixedMinor)
        assertEquals(2_500_00L, split.everydayMinor)
    }

    @Test
    fun smallSpendsUseThirtiethPercentileWithFloor() {
        val d = LocalDate.of(2026, 11, 1)
        val current = (1..10).map { tx(it * 100L, d) } + listOf(tx(20, d, note = "Chai"), tx(20, d, note = " chai "))
        val small = SpendAnalysis.smallSpends(current)
        // Sorted: 20, 20, 100, 200, ... 1000; 30th percentile index 3 is ₹200.
        assertEquals(200_00L, small.thresholdMinor)
        assertEquals(4, small.count)
        assertEquals(340_00L, small.totalMinor)
        assertEquals(RepeatedNoteView("Chai", 2, 40_00L), small.repeated.single().let { RepeatedNoteView(it.note, it.count, it.totalMinor) })

        val tiny = SpendAnalysis.smallSpends(listOf(tx(10, d), tx(20, d), tx(500, d)))
        assertEquals(SpendAnalysis.SMALL_SPEND_FLOOR_MINOR, tiny.thresholdMinor)
        assertEquals(2, tiny.count)
    }

    private data class RepeatedNoteView(val note: String, val count: Int, val total: Long)

    @Test
    fun calendarLevelsRankSpendDays() {
        val month = YearMonth.of(2026, 11)
        val current = listOf(
            tx(100, month.atDay(1)),
            tx(200, month.atDay(2)),
            tx(300, month.atDay(3)),
            tx(5_000, month.atDay(4)),
        )
        val cells = SpendAnalysis.calendar(current, month)
        assertEquals(30, cells.size)
        assertEquals(listOf(1, 2, 3, 4, 0), cells.take(5).map { it.level })
    }

    @Test
    fun weekdayAveragesDivideByDaysInRange() {
        val today = LocalDate.of(2026, 12, 20)
        val nov = SpendAnalysis.Period.month(YearMonth.of(2026, 11))
        // November 2026 has five Sundays.
        val current = listOf(tx(500, LocalDate.of(2026, 11, 1)), tx(500, LocalDate.of(2026, 11, 8)))
        val avgs = SpendAnalysis.weekdayAverages(current, nov, today, DayOfWeek.SUNDAY)
        assertEquals(DayOfWeek.SUNDAY, avgs.first().day)
        assertEquals(200_00L, avgs.first().averageMinor)
        assertEquals(0L, avgs[1].averageMinor)
    }

    @Test
    fun biggestTakesTopFive() {
        val d = LocalDate.of(2026, 11, 1)
        val current = (1..8).map { tx(it * 10L, d) }
        assertEquals(listOf(80_00L, 70_00L, 60_00L, 50_00L, 40_00L), SpendAnalysis.biggest(current).map { it.amountMinor })
    }

    @Test
    fun percentOnlyShownWhenItMeansSomething() {
        fun change(now: Long, before: Long) = SpendAnalysis.CategoryChange(1L, "Food", now * 100, before * 100)
        assertEquals(50, change(1_500, 1_000).percent)
        assertNull(change(3_100, 57).percent) // tiny base
        assertNull(change(5_000, 600).percent) // more than threefold
        assertNull(change(0, 24_858).percent) // gone, shown as "none"
        assertNull(change(300, 0).percent) // new
        assertEquals(-84, change(800, 5_000).percent)
    }
}
