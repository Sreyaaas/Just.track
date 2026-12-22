package com.justtrack.app.domain

import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.shared.CategoryBudgets
import com.justtrack.app.shared.Dates
import com.justtrack.app.shared.LedgerSnapshot
import com.justtrack.app.shared.MonthView
import com.justtrack.app.shared.Screens
import org.junit.Assert.assertEquals
import org.junit.Test

/** A bill a friend paid counts for your share only, everywhere your own spending is added up. */
class MySpendTest {
    private val today = Dates.today()
    private val food = CategoryEntity(id = 1, name = "Food", type = CategoryType.EXPENSE, iconKey = "food", colorHex = 0xFF4CAF50L)

    private fun row(id: Long, amount: Long, paidBy: String? = null, owed: Long = 0L) = TransactionDetailRow(
        id = id, accountId = 1, accountName = "Bank", categoryId = 1, categoryName = "Food", categoryIconKey = "food",
        categoryColorHex = 0xFF4CAF50L, type = TransactionType.EXPENSE, transferAccountId = null, transferAccountName = null,
        amountMinor = amount, currency = "INR", dateEpochDay = today, createdAtMillis = id, description = "Lunch",
        tripTag = "Goa", tripPaidBy = paidBy, tripSplitWith = paidBy, tripOwedMinor = owed,
    )

    /** ₹100 of your own, and ₹400 that Ravi paid with ₹100 of it yours. */
    private val snapshot = LedgerSnapshot.EMPTY.copy(
        categories = listOf(food),
        transactions = listOf(row(1, 10_000), row(2, 40_000, "Ravi", 10_000)),
    )

    @Test
    fun `home totals and categories`() {
        val o = Screens.overview(snapshot, "DAY", today, 0, 0, true, 0, false, 0)
        assertEquals(20_000, o.expenseMinor)
        assertEquals(20_000, o.categories.single().amountMinor)
        assertEquals(-20_000, o.days.single().netMinor)
    }

    @Test
    fun `budget, month report and category history`() {
        assertEquals(20_000, Screens.budgetPace(snapshot, 100_000, false)!!.spentMinor)
        assertEquals(20_000, MonthView.report(snapshot, 0, 100_000, false, CategoryBudgets(emptyMap()))!!.spentMinor)
        assertEquals(20_000, MonthView.categoryHistory(snapshot, 1, today, true).currentMonthMinor)
    }

    @Test
    fun `a foreign bill counts in the budget's currency`() {
        val usd = row(3, 5_000).copy(currency = "USD")
        val withUsd = snapshot.copy(transactions = snapshot.transactions + usd)
        val inr = CurrencyConverter.convertMinor(5_000, CurrencyConverter.defaultRate("USD", "INR"))
        assertEquals(20_000 + inr, Screens.budgetPace(withUsd, 1_000_000, false, "INR")!!.spentMinor)
        assertEquals(5_000, usd.mySpendIn("USD"))
    }

    @Test
    fun `month recap counts your share and compares`() {
        val before = row(9, 10_000).copy(dateEpochDay = today - 40)
        val r = MonthRecap.build(snapshot.transactions + before, today - 5, today + 5, today - 45, today - 6, "INR")!!
        assertEquals(20_000, r.spentMinor)
        assertEquals(10_000, r.previousSpentMinor)
        assertEquals(100, r.changePercent)
        assertEquals(10, r.noSpendDays)
        assertEquals("Food", r.top.single().name)
    }

    @Test
    fun `analysis and daily average`() {
        val report = Screens.analysis(snapshot, 1, 0, true)
        assertEquals(20_000, report.totalMinor)
        assertEquals(20_000, report.categories.single().totalMinor)
        assertEquals(20_000, SpendAnalysisHelper.computeDailyAverage(snapshot.transactions, 1, false).totalMinor)
    }

    @Test
    fun `the trip still counts the whole bill`() {
        val trip = TripSummaries.build(emptyList(), snapshot.transactions).single()
        assertEquals(50_000, trip.totalSpentMinor)
        assertEquals(20_000, trip.yourNetSpentMinor)
    }
}
