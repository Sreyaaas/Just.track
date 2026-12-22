package com.justtrack.app.shared

import com.justtrack.app.domain.mySpendIn
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.domain.BillingCycleHelper
import com.justtrack.app.domain.CalculatorEngine
import com.justtrack.app.domain.DateText
import com.justtrack.app.domain.GiftPool
import com.justtrack.app.domain.ItemPresetMatcher
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PeriodFilter
import com.justtrack.app.domain.PeriodWindow
import com.justtrack.app.domain.SpendAnalysis
import com.justtrack.app.domain.SpendAnalysisHelper
import com.justtrack.app.domain.TripSavingsPlan
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.domain.atDay
import com.justtrack.app.domain.atEndOfMonth
import com.justtrack.app.domain.dateOfEpochDay
import com.justtrack.app.domain.isYours
import com.justtrack.app.domain.lengthOfMonth
import com.justtrack.app.domain.mySpendMinor
import com.justtrack.app.domain.todayLocal
import com.justtrack.app.domain.toEpochDay
import com.justtrack.app.domain.yearMonthOf
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/** Amounts as text, the same as on Android. */
object Money {
    fun format(minor: Long, currency: String, masked: Boolean): String =
        MoneyFormat.format(minor, currency, false, masked)

    fun signed(minor: Long, currency: String, masked: Boolean): String =
        MoneyFormat.format(minor, currency, true, masked)

    fun symbol(currency: String): String = MoneyFormat.symbolFor(currency)

    /** Reads "120", "1,250.50" or a sum like "120+45". Returns 0 when it can't. */
    fun parseMinor(text: String): Long = CalculatorEngine.evaluateMinor(text.replace(",", "")) ?: 0L

    /** The amount as typed text without grouping, e.g. 125050 → "1250.5". */
    fun plain(minor: Long): String = MoneyFormat.formatPlainNumber(minor)
}

/** Dates as epoch days, the same numbers the database stores. */
object Dates {
    fun today(): Long = todayLocal().toEpochDay()

    fun dayMonth(day: Long): String = DateText.dayMonth(dateOfEpochDay(day))

    fun dayMonthYear(day: Long): String = DateText.dayMonthYear(dateOfEpochDay(day))

    fun fullDay(day: Long): String = DateText.fullDay(dateOfEpochDay(day))

    fun weekdayDayMonth(day: Long): String = DateText.weekdayDayMonth(dateOfEpochDay(day))

    fun monthYear(day: Long): String = DateText.monthYear(yearMonthOf(dateOfEpochDay(day)))

    fun iso(day: Long): String = DateText.iso(dateOfEpochDay(day))

    /** "Today", "Yesterday", "Tomorrow" or the full day. */
    fun relative(day: Long): String = when (day - today()) {
        0L -> "Today"
        -1L -> "Yesterday"
        1L -> "Tomorrow"
        else -> fullDay(day)
    }

    fun of(year: Int, month: Int, dayOfMonth: Int): Long = LocalDate(year, month, dayOfMonth).toEpochDay()

    fun year(day: Long): Int = dateOfEpochDay(day).year

    fun month(day: Long): Int = dateOfEpochDay(day).month.ordinal + 1

    fun dayOfMonth(day: Long): Int = dateOfEpochDay(day).day
}

data class CategoryTotal(val category: CategoryEntity, val amountMinor: Long, val share: Float)

data class DayGroup(val epochDay: Long, val title: String, val netMinor: Long, val rows: List<TransactionDetailRow>)

/** The home screen for one period: totals, the category breakdown and entries by day. */
data class Overview(
    val title: String,
    val startEpochDay: Long,
    val endEpochDay: Long,
    val canGoForward: Boolean,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val categories: List<CategoryTotal>,
    val days: List<DayGroup>,
    val upcoming: List<TransactionDetailRow>,
)

/** Spending against the monthly budget, leaving out trips kept off the budget. */
data class BudgetPace(
    val budgetMinor: Long,
    val spentMinor: Long,
    val remainingMinor: Long,
    val daysRemaining: Int,
    val safePerDayMinor: Long,
    val progress: Float,
)

data class BillRow(val bill: RecurringBillEntity, val daysUntilDue: Long, val monthlyMinor: Long, val progress: Float)

data class LabelledAmount(val label: String, val amountMinor: Long)

data class AnalysisReport(
    val title: String,
    val totalMinor: Long,
    val previousMinor: Long,
    val dailyAverageMinor: Long,
    val everydayDailyAverageMinor: Long,
    val savedPercent: Int?,
    val comparedSoFar: Boolean,
    val categories: List<SpendAnalysis.CategoryShare>,
    val rose: List<SpendAnalysis.CategoryChange>,
    val fell: List<SpendAnalysis.CategoryChange>,
    val months: List<LabelledAmount>,
    val monthlyAverageMinor: Long,
    val weekdays: List<LabelledAmount>,
    val fixedMinor: Long,
    val everydayMinor: Long,
    val smallSpends: SpendAnalysis.SmallSpends,
    val biggest: List<TransactionDetailRow>,
    val paceCurrent: List<Long>,
    val pacePrevious: List<Long>,
    val paceAverage: List<Long>,
)

object Screens {
    private fun visible(rows: List<TransactionDetailRow>) = rows.filter { !(it.amountMinor == 0L && it.tripSettledMinor > 0L) }

    /** [filter] is one of PeriodFilter's names: DAY, WEEK, MONTH, YEAR, ALL or CUSTOM. Account 0 means every account. */
    fun overview(
        snapshot: LedgerSnapshot,
        filter: String,
        anchorEpochDay: Long,
        customStart: Long,
        customEnd: Long,
        weekStartsMonday: Boolean,
        accountId: Long,
        income: Boolean,
        categoryId: Long,
    ): Overview {
        val window = window(filter, anchorEpochDay, customStart, customEnd, weekStartsMonday)
        val today = Dates.today()
        val account = accountId.takeIf { it > 0L }
        val inAccount = snapshot.transactions.filter { account == null || it.accountId == account || it.transferAccountId == account }
        val inPeriod = inAccount.filter { it.isYours && it.dateEpochDay in window.startEpochDay..window.endEpochDay && it.dateEpochDay <= today }
        val incomeMinor = inPeriod.filter {
            it.type == TransactionType.INCOME || (it.type == TransactionType.TRANSFER && account != null && it.transferAccountId == account)
        }.sumOf { it.amountMinor }
        val expenseMinor = inPeriod.filter {
            it.type == TransactionType.EXPENSE || (it.type == TransactionType.TRANSFER && account != null && it.accountId == account)
        }.sumOf { it.mySpendMinor }
        val target = if (income) TransactionType.INCOME else TransactionType.EXPENSE
        val byCategory = inPeriod.filter { it.type == target && it.categoryId != null }
            .groupBy { it.categoryId!! }.mapValues { (_, l) -> l.sumOf { it.mySpendMinor } }
        val sliceTotal = byCategory.values.sum()
        val categories = byCategory.mapNotNull { (id, amount) ->
            val cat = snapshot.category(id) ?: return@mapNotNull null
            CategoryTotal(cat, amount, if (sliceTotal > 0L) amount.toFloat() / sliceTotal else 0f)
        }.sortedByDescending { it.amountMinor }
        val shown = inPeriod.filter { categoryId <= 0L || it.categoryId == categoryId }
        return Overview(
            title = window.formattedTitle(todayLocal()),
            startEpochDay = window.startEpochDay,
            endEpochDay = window.endEpochDay,
            canGoForward = window.canShiftForward(todayLocal()),
            incomeMinor = incomeMinor,
            expenseMinor = expenseMinor,
            categories = categories,
            days = groupByDay(shown, account),
            upcoming = inAccount.filter { it.dateEpochDay > today }.sortedWith(compareBy({ it.dateEpochDay }, { it.createdAtMillis })),
        )
    }

    /** Moves a period backwards (negative) or forwards. Returns the new anchor day. */
    fun shift(filter: String, anchorEpochDay: Long, delta: Long, weekStartsMonday: Boolean): Long =
        window(filter, anchorEpochDay, 0L, 0L, weekStartsMonday).shift(delta, todayLocal()).anchorDate.toEpochDay()

    private fun window(filter: String, anchor: Long, customStart: Long, customEnd: Long, weekStartsMonday: Boolean) = PeriodWindow(
        filter = PeriodFilter.entries.firstOrNull { it.name == filter } ?: PeriodFilter.MONTH,
        anchorDate = dateOfEpochDay(anchor),
        customStartDate = customStart.takeIf { it > 0L }?.let { dateOfEpochDay(it) },
        customEndDate = customEnd.takeIf { it > 0L }?.let { dateOfEpochDay(it) },
        weekStart = if (weekStartsMonday) DayOfWeek.MONDAY else DayOfWeek.SUNDAY,
    )

    fun groupByDay(rows: List<TransactionDetailRow>, accountId: Long?): List<DayGroup> =
        rows.groupBy { it.dateEpochDay }.entries.sortedByDescending { it.key }.map { (day, items) ->
            val net = items.sumOf { tx ->
                when (tx.type) {
                    TransactionType.INCOME -> tx.amountMinor
                    TransactionType.EXPENSE -> -tx.mySpendMinor
                    TransactionType.TRANSFER -> when (accountId) {
                        null -> 0L
                        tx.accountId -> -tx.amountMinor
                        tx.transferAccountId -> tx.amountMinor
                        else -> 0L
                    }
                }
            }
            DayGroup(day, Dates.relative(day), net, items.sortedByDescending { it.createdAtMillis })
        }

    /** Every entry matching all the words, by note, category, account, trip, people or amount. */
    fun search(snapshot: LedgerSnapshot, query: String): List<TransactionDetailRow> {
        val rows = visible(snapshot.transactions)
        val q = query.trim()
        if (q.isEmpty()) return rows.take(40)
        val rawTokens = q.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val normTokens = ItemPresetMatcher.tokenize(q)
        return rows.filter { tx ->
            val haystack = listOfNotNull(
                tx.description, tx.categoryName, tx.accountName, tx.transferAccountName,
                tx.tripTag, tx.tripSplitWith, tx.tripPaidBy, MoneyFormat.formatPlainNumber(tx.amountMinor),
                MoneyFormat.formatPlainNumber(tx.mySpendMinor),
            ).joinToString(" ").lowercase()
            when {
                rawTokens.all { haystack.contains(it) } -> true
                normTokens.isNotEmpty() -> {
                    val norm = ItemPresetMatcher.normalizeKey(haystack)
                    normTokens.all { norm.contains(it) }
                }
                else -> false
            }
        }
    }

    /** Null when no monthly budget is set. */
    fun budgetPace(snapshot: LedgerSnapshot, budgetMinor: Long, leaveOutFixed: Boolean, budgetCurrency: String = "INR"): BudgetPace? {
        if (budgetMinor <= 0L) return null
        val today = todayLocal()
        val month = yearMonthOf(today)
        val range = month.atDay(1).toEpochDay()..month.atEndOfMonth().toEpochDay()
        val spent = snapshot.transactions.filter {
            it.type == TransactionType.EXPENSE && !it.excludeFromBudget && it.dateEpochDay in range &&
                (!leaveOutFixed || !SpendAnalysisHelper.isFixedCategoryName(it.categoryName))
        }.sumOf { it.mySpendIn(budgetCurrency) }
        val remaining = budgetMinor - spent
        val daysRemaining = (month.lengthOfMonth() - today.day + 1).coerceAtLeast(1)
        return BudgetPace(
            budgetMinor = budgetMinor,
            spentMinor = spent,
            remainingMinor = remaining,
            daysRemaining = daysRemaining,
            safePerDayMinor = if (remaining > 0L) remaining / daysRemaining else 0L,
            progress = (spent.toFloat() / budgetMinor).coerceIn(0f, 1.5f),
        )
    }

    fun bills(snapshot: LedgerSnapshot): List<BillRow> {
        val today = Dates.today()
        return snapshot.bills.sortedWith(compareBy({ !it.isActive }, { it.nextDueEpochDay })).map { bill ->
            BillRow(
                bill = bill,
                daysUntilDue = bill.nextDueEpochDay - today,
                monthlyMinor = if (bill.isTrial) 0L else BillingCycleHelper.monthlyEquivalentMinor(bill),
                progress = BillingCycleHelper.cycleProgress(bill, today),
            )
        }
    }

    fun giftPools(snapshot: LedgerSnapshot): List<GiftPool> = snapshot.transactions.mapNotNull { GiftPool.fromRow(it) }
        .sortedWith(compareByDescending<GiftPool> { it.dateEpochDay }.thenByDescending { it.transactionId })

    fun tripSavings(trip: TripEntity): TripSavingsPlan? {
        val goal = trip.savingsGoalMinor ?: return null
        val by = TripSavingsPlan.deadline(trip.savingsByEpochDay?.let { dateOfEpochDay(it) }, trip.startDateEpochDay?.let { dateOfEpochDay(it) })
        return TripSavingsPlan(goal, trip.savedMinor, by, todayLocal())
    }

    fun tripTransfers(trip: TripSummary) = trip.group.transfers().map { t ->
        t.copy(from = t.from.ifEmpty { "You" }, to = t.to.ifEmpty { "You" })
    }

    fun tripDailyBars(trip: TripSummary): List<LabelledAmount> =
        trip.dailySpendBars.map { (day, amount) -> LabelledAmount(DateText.dayMonth(day), amount) }

    /** [months] of 1, 3, 6 or 12 ending this month, or 0 for this calendar year. */
    fun analysis(snapshot: LedgerSnapshot, months: Int, monthlyIncomeMinor: Long, weekStartsMonday: Boolean): AnalysisReport {
        val today = todayLocal()
        val period = when {
            months <= 0 -> SpendAnalysis.Period.year(today.year)
            months == 1 -> SpendAnalysis.Period.month(yearMonthOf(today))
            else -> SpendAnalysis.Period.lastMonths(months, today)
        }
        val expenses = SpendAnalysis.expenses(snapshot.transactions)
        val current = SpendAnalysis.counted(expenses, period, today)
        val headline = SpendAnalysis.headline(expenses, period, today, monthlyIncomeMinor)
        val changes = SpendAnalysis.categoryChanges(expenses, period, today, 3)
        val totals = SpendAnalysis.monthlyTotals(expenses, period, today)
        val split = SpendAnalysis.fixedSplit(current, snapshot.bills)
        val pace = SpendAnalysis.monthPace(expenses, yearMonthOf(today), today)
        val weekStart = if (weekStartsMonday) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
        return AnalysisReport(
            title = when {
                months <= 0 -> "${today.year}"
                months == 1 -> DateText.monthYear(yearMonthOf(today))
                else -> "Last $months months"
            },
            totalMinor = headline.totalMinor,
            previousMinor = headline.previousMinor,
            dailyAverageMinor = headline.dailyAvgMinor,
            everydayDailyAverageMinor = headline.everydayDailyAvgMinor,
            savedPercent = headline.savedPercent,
            comparedSoFar = headline.comparedSoFar,
            categories = SpendAnalysis.categoryShares(expenses, period, today),
            rose = changes.rose,
            fell = changes.fell,
            months = totals.map { LabelledAmount(DateText.monthShort(it.month.month.ordinal + 1), it.totalMinor) },
            monthlyAverageMinor = SpendAnalysis.monthlyAverage(totals, today),
            weekdays = SpendAnalysis.weekdayAverages(current, period, today, weekStart).map { LabelledAmount(DateText.dayShort(it.day), it.averageMinor) },
            fixedMinor = split.fixedMinor,
            everydayMinor = split.everydayMinor,
            smallSpends = SpendAnalysis.smallSpends(current, 5),
            biggest = SpendAnalysis.biggest(current, 5),
            paceCurrent = pace.current,
            pacePrevious = pace.previous,
            paceAverage = pace.average ?: emptyList(),
        )
    }

    /** Most-used notes first, for the quick-entry suggestions. */
    fun noteSuggestions(snapshot: LedgerSnapshot, typed: String, income: Boolean, limit: Int): List<String> {
        val type = if (income) TransactionType.INCOME else TransactionType.EXPENSE
        val q = ItemPresetMatcher.normalizeKey(typed)
        return snapshot.savedNotes.filter { it.txType == type && (q.isEmpty() || it.normalizedKey.contains(q)) }
            .sortedWith(compareByDescending<com.justtrack.app.data.local.SavedItemPresetEntity> { it.isPinned }.thenByDescending { it.useCount })
            .take(limit).map { it.title }
    }

    fun isIncomeCategory(category: CategoryEntity): Boolean = category.type == CategoryType.INCOME
}
