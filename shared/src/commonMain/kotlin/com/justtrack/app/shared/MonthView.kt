package com.justtrack.app.shared

import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.BillingCycleHelper
import com.justtrack.app.domain.CatchUp
import com.justtrack.app.domain.DateText
import com.justtrack.app.domain.MonthInsights
import com.justtrack.app.domain.SpendAnalysisHelper
import com.justtrack.app.domain.atDay
import com.justtrack.app.domain.atEndOfMonth
import com.justtrack.app.domain.dateOfEpochDay
import com.justtrack.app.domain.isBefore
import com.justtrack.app.domain.lengthOfMonth
import com.justtrack.app.domain.mySpendMinor
import com.justtrack.app.domain.minusMonths
import com.justtrack.app.domain.toEpochDay
import com.justtrack.app.domain.todayLocal
import com.justtrack.app.domain.yearMonthOf

data class CategoryUsual(val name: String, val spentMinor: Long, val usualMinor: Long) {
    val diffMinor: Long get() = spentMinor - usualMinor
}

data class CategoryBudgetRow(val category: CategoryEntity, val budgetMinor: Long, val spentMinor: Long) {
    val progress: Float get() = if (budgetMinor > 0L) spentMinor.toFloat() / budgetMinor else 0f
}

data class UpcomingBill(val bill: RecurringBillEntity, val dueEpochDay: Long)

/** One month against the user's own history. [projectedMinor] is 0 while there is too little history. */
data class MonthReport(
    val title: String,
    val isPastMonth: Boolean,
    val canGoBack: Boolean,
    val spentMinor: Long,
    val projectedMinor: Long,
    val projectedForBudgetMinor: Long,
    val usualMonthMinor: Long,
    val expectedDayToDayMinor: Long,
    val expectedBillsMinor: Long,
    val daysLeft: Int,
    val historyMonths: Int,
    val budgetMinor: Long,
    val notable: List<CategoryUsual>,
    val budgets: List<CategoryBudgetRow>,
    val upcomingBills: List<UpcomingBill>,
)

data class DayAmount(val dayOfMonth: Int, val amountMinor: Long, val level: Int)

/** A category's last six months, and this month day by day. [leadingBlanks] pads the calendar's first week. */
data class CategoryHistory(
    val months: List<LabelledAmount>,
    val averageMinor: Long,
    val currentMonthMinor: Long,
    val entryCount: Int,
    val monthTitle: String,
    val leadingBlanks: Int,
    val days: List<DayAmount>,
)

data class CatchUpPlan(val days: List<Long>, val regulars: List<CatchUp.Regular>)

/** Monthly limits by category. Swift can't loop over a Kotlin map of numbers, so it asks for one amount at a time. */
class CategoryBudgets internal constructor(internal val byCategory: Map<Long, Long>) {
    val isEmpty: Boolean get() = byCategory.isEmpty()

    /** 0 when the category has no limit. */
    fun amountMinor(categoryId: Long): Long = byCategory[categoryId] ?: 0L
}

object MonthView {
    /** Follows Android's buildMonthInsights. [monthsBack] 0 is this month. Null when nothing has been spent yet. */
    fun report(snapshot: LedgerSnapshot, monthsBack: Int, budgetMinor: Long, leaveOutFixed: Boolean, categoryBudgets: CategoryBudgets): MonthReport? {
        if (snapshot.transactions.none { it.type == TransactionType.EXPENSE }) return null
        val past = monthsBack > 0
        val month = yearMonthOf(todayLocal()).minusMonths(monthsBack.toLong())
        val today = if (past) month.atEndOfMonth() else todayLocal()
        val todayDay = today.toEpochDay()
        val categories = snapshot.categories.associateBy { it.id }
        fun isFixed(name: String?) = SpendAnalysisHelper.isFixedCategoryName(name)

        val expenses = snapshot.transactions
            .filter { it.type == TransactionType.EXPENSE && !it.excludeFromBudget && it.dateEpochDay <= todayDay && it.mySpendMinor > 0L }
            .map { MonthInsights.Expense(it.categoryId, it.mySpendMinor, dateOfEpochDay(it.dateEpochDay), isFixed(it.categoryName)) }

        val upcoming = if (past) emptyList() else snapshot.bills.filter { it.isActive && !it.isTrial }
            .flatMap { bill -> dueThisMonth(bill, todayDay, month.atEndOfMonth().toEpochDay()) }
            .sortedBy { it.dueEpochDay }
        val forecast = MonthInsights.forecast(
            expenses,
            today,
            upcoming.map { MonthInsights.UpcomingBill(it.bill.amountMinor, isFixed(categories[it.bill.categoryId]?.name) || isFixed(it.bill.name)) },
        )
        val usual = MonthInsights.usualMonthTotal(expenses, today)
        val notable = if (usual != null && usual > 0L) {
            MonthInsights.notable(MonthInsights.compareWithUsual(expenses, today), usual)
                .map { CategoryUsual(it.categoryId?.let(categories::get)?.name ?: "Uncategorized", it.spentMinor, it.usualMinor) }
        } else {
            emptyList()
        }
        val thisMonth = expenses.filter { !it.date.isBefore(month.atDay(1)) }
        val spentByCategory = thisMonth.groupBy { it.categoryId }.mapValues { (_, rows) -> rows.sumOf { it.amountMinor } }
        return MonthReport(
            title = DateText.monthYear(month),
            isPastMonth = past,
            canGoBack = expenses.minOfOrNull { it.date }?.let { yearMonthOf(it).isBefore(month) } ?: false,
            spentMinor = thisMonth.sumOf { it.amountMinor },
            projectedMinor = forecast?.projectedMinor ?: 0L,
            projectedForBudgetMinor = forecast?.let { if (leaveOutFixed) it.projectedVariableMinor else it.projectedMinor } ?: 0L,
            usualMonthMinor = usual ?: 0L,
            expectedDayToDayMinor = forecast?.expectedDayToDayMinor ?: 0L,
            expectedBillsMinor = forecast?.expectedBillsMinor ?: 0L,
            daysLeft = forecast?.daysLeft ?: 0,
            historyMonths = forecast?.historyMonths ?: MonthInsights.historyMonths(expenses, today).size,
            budgetMinor = budgetMinor,
            notable = notable,
            budgets = categoryBudgets.byCategory.mapNotNull { (id, budget) ->
                categories[id]?.takeIf { !it.isArchived }?.let { CategoryBudgetRow(it, budget, spentByCategory[id] ?: 0L) }
            }.sortedByDescending { it.progress },
            upcomingBills = upcoming,
        )
    }

    /** Each time [bill] still falls due this month; an overdue bill counts once, today. */
    private fun dueThisMonth(bill: RecurringBillEntity, today: Long, monthEnd: Long): List<UpcomingBill> {
        val dates = mutableListOf<Long>()
        var due = bill.nextDueEpochDay
        var guard = 0
        while (due <= monthEnd && guard < 10) {
            if (due > today || dates.isEmpty()) dates += maxOf(due, today)
            due = BillingCycleHelper.advanceDueDate(due, bill.billingCycle, BillingCycleHelper.anchorDayFor(bill))
            guard++
        }
        return dates.map { UpcomingBill(bill, it) }
    }

    /** Six months of a category ending with the month that holds [anchorEpochDay]. */
    fun categoryHistory(snapshot: LedgerSnapshot, categoryId: Long, anchorEpochDay: Long, weekStartsMonday: Boolean): CategoryHistory {
        val anchor = yearMonthOf(dateOfEpochDay(anchorEpochDay))
        val rows = snapshot.transactions.filter { it.categoryId == categoryId }
        val points = (5 downTo 0).map { back ->
            val month = anchor.minusMonths(back.toLong())
            val range = month.atDay(1).toEpochDay()..month.atEndOfMonth().toEpochDay()
            LabelledAmount(DateText.monthShort(month.month.ordinal + 1), rows.filter { it.dateEpochDay in range }.sumOf { it.mySpendMinor })
        }
        val range = anchor.atDay(1).toEpochDay()..anchor.atEndOfMonth().toEpochDay()
        val inMonth = rows.filter { it.dateEpochDay in range }
        val byDay = inMonth.groupBy { dateOfEpochDay(it.dateEpochDay).day }.mapValues { (_, list) -> list.sumOf { it.mySpendMinor } }
        val highest = byDay.values.maxOrNull() ?: 0L
        val mondayOffset = anchor.atDay(1).dayOfWeek.ordinal
        return CategoryHistory(
            months = points,
            averageMinor = points.sumOf { it.amountMinor } / points.size,
            currentMonthMinor = points.last().amountMinor,
            entryCount = inMonth.size,
            monthTitle = DateText.monthYear(anchor),
            leadingBlanks = if (weekStartsMonday) mondayOffset else (mondayOffset + 1) % 7,
            days = (1..anchor.lengthOfMonth()).map { day ->
                val amount = byDay[day] ?: 0L
                DayAmount(day, amount, if (amount <= 0L || highest <= 0L) 0 else (1 + amount * 3 / highest).toInt())
            },
        )
    }

    /** The days since anything was logged, with expenses you often repeat. */
    fun catchUp(snapshot: LedgerSnapshot, lastLoggedMillis: Long): CatchUpPlan {
        val today = todayLocal()
        val days = CatchUp.blankDays(lastLoggedMillis.takeIf { it > 0L }, today).ifEmpty { listOf(today) }
        return CatchUpPlan(days.map { it.toEpochDay() }, CatchUp.regulars(snapshot.transactions, today))
    }
}
