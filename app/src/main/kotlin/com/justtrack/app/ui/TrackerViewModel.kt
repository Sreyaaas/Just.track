package com.justtrack.app.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.justtrack.app.data.CsvImportSummary
import com.justtrack.app.CHAT_SHARE_SHORTCUT
import com.justtrack.app.OpenChat
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.AppThemeStyle
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.SettledTxState
import com.justtrack.app.data.local.UndoEntry
import com.justtrack.app.data.local.UndoJournal
import com.justtrack.app.data.local.UndoKind
import com.justtrack.app.data.local.SavedItemPresetEntity
import com.justtrack.app.data.local.ThemeAppearanceMode
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.UserPreferences
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.WishlistStatus
import com.justtrack.app.data.local.WidgetDisplayMetric
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.data.transfer.ExternalAppCsvImporter
import com.justtrack.app.data.transfer.MigrationSource
import com.justtrack.app.data.transfer.MonefyCsvParseResult
import com.justtrack.app.data.transfer.MonefyCsvParser
import com.justtrack.app.diagnostics.AppLog
import com.justtrack.app.domain.AiApp
import com.justtrack.app.domain.ChatLink
import com.justtrack.app.domain.ChatLinkParser
import com.justtrack.app.notifications.ChatReminders
import com.justtrack.app.domain.TripCategoryBreakdown
import com.justtrack.app.domain.TripMemberBalance
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.domain.TripTotals
import com.justtrack.app.domain.ItemPresetMatcher
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PeriodFilter
import com.justtrack.app.domain.PeriodWindow
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.widget.JustTrackWidgetUpdater
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategorySlice(
    val category: CategoryEntity,
    val amountMinor: Long,
    val percentage: Float,
)

data class MonthSpendPoint(
    val month: YearMonth,
    val label: String,
    val amountMinor: Long,
)

data class CategoryInsightsData(
    val category: CategoryEntity,
    val monthPoints: List<MonthSpendPoint>,
    val sixMonthAverageMinor: Long,
    val currentMonthMinor: Long,
    val dayTotalsByMonth: Map<YearMonth, Map<Int, Long>>,
    val entryCountByMonth: Map<YearMonth, Int>,
    val targetMonth: YearMonth,
)

data class CatchUpState(
    val days: List<LocalDate>,
    val regulars: List<com.justtrack.app.domain.CatchUp.Regular>,
    val added: List<Added> = emptyList(),
) {
    data class Added(val transactionId: Long, val name: String, val day: LocalDate)
}

data class SettleUpPerson(
    val personName: String,
    val givenMinor: Long,
    val receivedMinor: Long,
    val recentEntries: List<TransactionDetailRow>,
) {
    val netOwedToYouMinor: Long get() = givenMinor - receivedMinor
}

data class MonthlyPaceState(
    val budgetMinor: Long,
    val spentMinor: Long,
    val remainingMinor: Long,
    val daysRemaining: Int,
    val safePerDayMinor: Long,
    val progress: Float,
)

data class CategoryUsualRow(
    val category: CategoryEntity?,
    val spentMinor: Long,
    val usualMinor: Long,
) {
    val diffMinor: Long get() = spentMinor - usualMinor
}

data class CategoryBudgetRow(
    val category: CategoryEntity,
    val budgetMinor: Long,
    val spentMinor: Long,
) {
    val progress: Float get() = if (budgetMinor > 0L) spentMinor.toFloat() / budgetMinor else 0f
}

data class UpcomingBillRow(val bill: RecurringBillEntity, val dueDate: LocalDate)

/** The current month seen against the user's own history (Home strip and "This month" sheet). */
data class MonthInsightsState(
    val today: LocalDate,
    val forecast: com.justtrack.app.domain.MonthInsights.Forecast?,
    /** Overall monthly budget, 0 when not set. */
    val budgetMinor: Long,
    /** Projection on the same basis as the budget (rent and EMIs left out when that setting is on). */
    val projectedForBudgetMinor: Long?,
    val notable: List<CategoryUsualRow>,
    val budgets: List<CategoryBudgetRow>,
    val upcomingBills: List<UpcomingBillRow>,
    val historyMonths: Int,
    /** The month shown; [today] is its last day when it is a past month. */
    val month: java.time.YearMonth = java.time.YearMonth.from(today),
    val isPastMonth: Boolean = false,
    /** First month with an expense, so the sheet knows how far back it can go. */
    val earliestMonth: java.time.YearMonth = month,
)

data class DayTransactionGroup(
    val date: LocalDate,
    val netMinor: Long,
    val transactions: List<TransactionDetailRow>,
)

data class EntrySheetRequest(
    val type: TransactionType = TransactionType.EXPENSE,
    val preselectedCategoryId: Long? = null,
    val editingTransaction: TransactionDetailRow? = null,
    val initialAmountMinor: Long? = null,
    val initialDescription: String? = null,
    val preselectedAccountId: Long? = null,
    /** The trip to log this to, instead of the one switched on in the app. */
    val tripTag: String? = null,
    /** Set when this entry pays a subscription/bill: saving it moves the bill to its next cycle. */
    val sourceBill: RecurringBillEntity? = null,
    val requestNonce: Long = System.currentTimeMillis(),
)

data class TrackerUiState(
    val isReady: Boolean = false,
    val period: PeriodWindow = PeriodWindow(PeriodFilter.MONTH, LocalDate.now()),
    val selectedAccountId: Long? = null,
    val breakdownMode: CategoryType = CategoryType.EXPENSE,
    val searchQuery: String = "",
    val selectedCategoryFilterId: Long? = null,
    val accounts: List<AccountBalanceRow> = emptyList(),
    val activeCategories: List<CategoryEntity> = emptyList(),
    val allCategories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionDetailRow> = emptyList(),
    val dayGroups: List<DayTransactionGroup> = emptyList(),
    val chartSlices: List<CategorySlice> = emptyList(),
    val periodIncomeMinor: Long = 0L,
    val periodExpenseMinor: Long = 0L,
    val totalAllAccountsBalanceMinor: Long = 0L,
    val upcomingScheduled: List<TransactionDetailRow> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class TrackerViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = AppPreferences(appContext)
    private val backupPasswordStore = com.justtrack.app.data.local.BackupPasswordStore(appContext)
    private val _autoBackupLocked = MutableStateFlow(backupPasswordStore.hasPassword())

    /** True when weekly auto-backups are encrypted with a saved password. */
    val autoBackupLocked: StateFlow<Boolean> = _autoBackupLocked
    private val repository = TrackerRepository(appContext).apply {
        onDataChanged = { JustTrackWidgetUpdater.refreshAll(appContext) }
    }

    private val periodFlow = MutableStateFlow(
        PeriodWindow(
            filter = PeriodFilter.entries.firstOrNull { it.name == prefs.state.value.defaultPeriod }
                ?: PeriodFilter.MONTH,
            anchorDate = LocalDate.now(),
            weekStart = prefs.state.value.weekStart,
        ),
    )
    private val selectedAccountIdFlow = MutableStateFlow<Long?>(null)
    private val breakdownModeFlow = MutableStateFlow(CategoryType.EXPENSE)
    private val searchQueryFlow = MutableStateFlow("")
    private val categoryFilterFlow = MutableStateFlow<Long?>(null)
    private val readyFlow = MutableStateFlow(false)

    private val _globalSearchQuery = MutableStateFlow("")
    val globalSearchQuery: StateFlow<String> = _globalSearchQuery

    private val _entryRequest = MutableStateFlow<EntrySheetRequest?>(null)
    val entryRequest: StateFlow<EntrySheetRequest?> = _entryRequest

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    private val undoJournal = UndoJournal(appContext)

    private val _recurringIous = MutableStateFlow<List<com.justtrack.app.domain.RecurringIou>>(emptyList())
    val recurringIous: StateFlow<List<com.justtrack.app.domain.RecurringIou>> = _recurringIous.asStateFlow()

    /** Settle-ups and bill payments from the last 24h that can still be reverted. */
    val recentUndoables: StateFlow<List<UndoEntry>> = undoJournal.entries

    /** Most recent settlement, offered as the snackbar's Undo action right after settling. */
    private val _lastSettlementUndoState = MutableStateFlow<Long?>(null)
    val canUndoLastSettlement: StateFlow<Boolean> = _lastSettlementUndoState
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            readyFlow.value = true
            JustTrackWidgetUpdater.refreshAll(appContext)
            checkAndRunWeeklyAutoBackup()
            val added = runCatching { repository.applyRecurringIous() }.getOrDefault(0)
            refreshRecurringIous()
            if (added > 0) _statusMessage.value = "Added $added monthly settle-up ${if (added == 1) "entry" else "entries"}"
        }
    }

    private val transactionsFlow = combine(periodFlow, selectedAccountIdFlow) { period, accountId ->
        period to accountId
    }.flatMapLatest { key ->
        // Tag each emission with the (period, account) it belongs to, so uiState never pairs a new
        // period with the previous period's rows (that mismatch made swipes flash old numbers).
        repository.observeTransactions(key.first, key.second).map { key to it }
    }

    private val allTransactionsFlow = selectedAccountIdFlow.flatMapLatest { accountId ->
        repository.observeAllTransactions(accountId)
    }

    val allTransactionsForAnalysis: StateFlow<List<TransactionDetailRow>> =
        repository.observeAllTransactions(null)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    val trips: StateFlow<List<TripSummary>> = combine(
        repository.observeTrips(),
        allTransactionsForAnalysis,
    ) { tripEntities, allTxs ->
        val txsByTripLower = allTxs
            .filter { !it.tripTag.isNullOrBlank() }
            .groupBy { it.tripTag!!.trim().lowercase() }

        val mergedEntities = tripEntities.toMutableList()
        val knownNames = tripEntities.map { it.name.lowercase() }.toMutableSet()
        txsByTripLower.keys.forEach { lowerName ->
            if (lowerName !in knownNames) {
                val sampleName = txsByTripLower[lowerName]?.firstOrNull()?.tripTag?.trim() ?: lowerName
                mergedEntities.add(TripEntity(name = sampleName))
                knownNames.add(lowerName)
            }
        }

        mergedEntities.map { entity ->
            val list = txsByTripLower[entity.name.lowercase()].orEmpty()
            val expenses = list.filter { it.type == TransactionType.EXPENSE }
            val total = expenses.sumOf { it.amountMinor }
            val catBreakdown = expenses
                .groupBy { it.categoryName ?: "Uncategorized" }
                .map { (catName, catList) ->
                    val first = catList.first()
                    val catSum = catList.sumOf { it.amountMinor }
                    val pct = if (total > 0L) (catSum.toFloat() / total.toFloat()) else 0f
                    TripCategoryBreakdown(
                        categoryName = catName,
                        iconKey = first.categoryIconKey,
                        colorHex = first.categoryColorHex ?: 0xFF03A9F4L,
                        amountMinor = catSum,
                        percentage = pct,
                    )
                }
                .sortedByDescending { it.amountMinor }

            val startDate = entity.startDateEpochDay?.let { LocalDate.ofEpochDay(it) }
                ?: list.minOfOrNull { LocalDate.ofEpochDay(it.dateEpochDay) }
            val endDate = entity.endDateEpochDay?.let { LocalDate.ofEpochDay(it) }
                ?: list.maxOfOrNull { LocalDate.ofEpochDay(it.dateEpochDay) }

            val configuredMembers = entity.membersCsv
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val txMembers = list
                .flatMap { tx ->
                    tx.tripSplitWith?.split(",").orEmpty() + listOfNotNull(tx.tripPaidBy)
                }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val allMembers = (configuredMembers + txMembers)
                .distinctBy { it.lowercase() }

            val owedByMember = mutableMapOf<String, Long>()
            val paidBackByMember = mutableMapOf<String, Long>()
            val entriesByMember = mutableMapOf<String, MutableList<TransactionDetailRow>>()

            fun canonicalMember(raw: String): String =
                allMembers.firstOrNull { it.equals(raw, ignoreCase = true) } ?: raw

            list.forEach { tx ->
                val payerRaw = tx.tripPaidBy?.trim()?.takeIf { it.isNotEmpty() }
                if (tx.type == TransactionType.EXPENSE && payerRaw != null) {
                    val payer = canonicalMember(payerRaw)
                    val yourShare = tx.tripOwedMinor.coerceIn(0L, tx.amountMinor)
                    if (yourShare > 0L) {
                        paidBackByMember[payer] = (paidBackByMember[payer] ?: 0L) + yourShare
                    }
                    entriesByMember.getOrPut(payer) { mutableListOf() }.add(tx)
                    return@forEach
                }

                if (tx.type == TransactionType.EXPENSE) {
                    val initialShares = TripSettlementEngine.initialMemberShares(
                        type = tx.type,
                        tripOwedMinor = tx.tripOwedMinor,
                        tripSettledMinor = tx.tripSettledMinor,
                        tripSplitWith = tx.tripSplitWith,
                        tripSplitShares = tx.tripSplitShares,
                        tripPaidBy = tx.tripPaidBy,
                    )
                    if (initialShares.isNotEmpty()) {
                        val settledShares = TripSettlementEngine.settledMemberShares(tx.tripSettledShares)
                        initialShares.forEach { (rawName, initialShare) ->
                            val member = canonicalMember(rawName)
                            owedByMember[member] = (owedByMember[member] ?: 0L) + initialShare
                            val settledAmt = settledShares.entries
                                .firstOrNull { it.key.equals(rawName, ignoreCase = true) }
                                ?.value ?: 0L
                            if (settledAmt > 0L) {
                                paidBackByMember[member] = (paidBackByMember[member] ?: 0L) + settledAmt
                            }
                            entriesByMember.getOrPut(member) { mutableListOf() }.add(tx)
                        }
                    }
                } else if (tx.type == TransactionType.INCOME) {
                    val splitList = tx.tripSplitWith
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        .orEmpty()
                    if (splitList.isNotEmpty()) {
                        val backMinor = if (tx.tripOwedMinor > 0L) tx.tripOwedMinor else tx.amountMinor
                        val perPerson = backMinor / splitList.size
                        val rem = backMinor % splitList.size
                        splitList.forEachIndexed { idx, rawName ->
                            val member = canonicalMember(rawName)
                            val share = perPerson + if (idx == 0) rem else 0L
                            paidBackByMember[member] = (paidBackByMember[member] ?: 0L) + share
                            entriesByMember.getOrPut(member) { mutableListOf() }.add(tx)
                        }
                    }
                }
            }

            val memberBalances = allMembers.map { member ->
                TripMemberBalance(
                    memberName = member,
                    owedByMemberMinor = owedByMember[member] ?: 0L,
                    paidBackMinor = paidBackByMember[member] ?: 0L,
                    entries = entriesByMember[member]
                        ?.sortedWith(compareByDescending<TransactionDetailRow> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
                        .orEmpty(),
                )
            }.sortedByDescending { it.netOwedToYouMinor }

            val totalPaidGross = expenses.sumOf { it.amountMinor + it.tripSettledMinor }
            val totalSettledBack = expenses.sumOf { it.tripSettledMinor }
            val totals = TripTotals.of(list)

            val dayCount = if (startDate != null && endDate != null) {
                (endDate.toEpochDay() - startDate.toEpochDay() + 1L).coerceAtLeast(1L)
            } else {
                expenses.map { it.dateEpochDay }.distinct().size.toLong().coerceAtLeast(1L)
            }
            val dailyAverage = if (total > 0L) total / dayCount else 0L

            val dailySpendBars = expenses
                .groupBy { LocalDate.ofEpochDay(it.dateEpochDay) }
                .mapValues { (_, txs) -> txs.sumOf { it.amountMinor } }
                .entries
                .sortedBy { it.key }
                .map { it.key to it.value }

            val biggestExpense = expenses.maxByOrNull { it.amountMinor }

            TripSummary(
                tripEntity = entity,
                tripName = entity.name,
                totalSpentMinor = total,
                totalPaidGrossMinor = totalPaidGross,
                totalSettledBackMinor = totalSettledBack,
                yourNetSpentMinor = totals.yourShareMinor,
                totalOwedToYouMinor = totals.owedToYouMinor,
                dailyAverageMinor = dailyAverage,
                entryCount = list.size,
                startDate = startDate,
                endDate = endDate,
                members = allMembers,
                budgetMinor = entity.budgetMinor,
                memberBalances = memberBalances,
                dailySpendBars = dailySpendBars,
                biggestExpense = biggestExpense,
                categories = catBreakdown,
                transactions = list.sortedWith(
                    compareByDescending<TransactionDetailRow> { it.dateEpochDay }
                        .thenByDescending { it.createdAtMillis },
                ),
            )
        }.sortedByDescending { it.endDate ?: LocalDate.ofEpochDay(it.tripEntity.createdAtMillis / 86_400_000L) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val monthlyPace: StateFlow<MonthlyPaceState?> = combine(
        allTransactionsForAnalysis,
        prefs.state,
    ) { allTxs, userPrefs ->
        val budget = userPrefs.monthlyBudgetMinor
        if (budget <= 0L) return@combine null
        val today = LocalDate.now()
        val ym = YearMonth.from(today)
        val monthStart = ym.atDay(1).toEpochDay()
        val monthEnd = ym.atEndOfMonth().toEpochDay()
        // Trip expenses marked excludeFromBudget don't count toward the daily pace.
        val regularSpent = allTxs
            .filter {
                it.type == TransactionType.EXPENSE &&
                    !it.excludeFromBudget &&
                    (!userPrefs.excludeOutliersFromDailyAvg || !com.justtrack.app.domain.SpendAnalysisHelper.isFixedCategoryName(it.categoryName)) &&
                    it.dateEpochDay in monthStart..monthEnd
            }
            .sumOf { it.amountMinor }
        val remaining = budget - regularSpent
        val daysRemaining = (ym.lengthOfMonth() - today.dayOfMonth + 1).coerceAtLeast(1)
        val safePerDay = if (remaining > 0L) remaining / daysRemaining else 0L
        val progress = (regularSpent.toFloat() / budget.toFloat()).coerceIn(0f, 1.5f)
        MonthlyPaceState(
            budgetMinor = budget,
            spentMinor = regularSpent,
            remainingMinor = remaining,
            daysRemaining = daysRemaining,
            safePerDayMinor = safePerDay,
            progress = progress,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val investments: StateFlow<List<InvestmentEntity>> = repository.observeInvestments()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val wishlistItems: StateFlow<List<WishlistItemEntity>> = repository.observeWishlist()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /** Null until the first read, so the screen doesn't flash its empty state. */
    val savedChats: StateFlow<List<SavedChatEntity>?> = repository.observeSavedChats()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    private val _pendingSharedChat = MutableStateFlow<ChatLink?>(null)
    val pendingSharedChat: StateFlow<ChatLink?> = _pendingSharedChat.asStateFlow()

    private val _pendingSharedWishlist = MutableStateFlow<com.justtrack.app.domain.ParsedWishlistShare?>(null)
    val pendingSharedWishlist: StateFlow<com.justtrack.app.domain.ParsedWishlistShare?> = _pendingSharedWishlist.asStateFlow()

    val settleUpPeople: StateFlow<List<SettleUpPerson>> = repository.observeAllTransactions(null)
        .map { allTxs ->
            val normalizeRegex = Regex("""\s*\((?:recieve|receive|owe)\)\s*$""", RegexOption.IGNORE_CASE)
            val givenMap = linkedMapOf<String, Long>()
            val receivedMap = linkedMapOf<String, Long>()
            val entriesMap = linkedMapOf<String, MutableList<TransactionDetailRow>>()

            fun canonicalPerson(raw: String): String {
                val trimmed = raw.trim()
                val existing = (givenMap.keys + receivedMap.keys + entriesMap.keys)
                    .firstOrNull { it.equals(trimmed, ignoreCase = true) }
                return existing ?: trimmed
            }

            // Keep Friend Settle-Up strictly separate from Trips
            allTxs
                .filter { it.tripTag.isNullOrBlank() }
                .forEach { tx ->
                val payerRaw = tx.tripPaidBy?.trim()?.takeIf { it.isNotEmpty() }
                if (tx.type == TransactionType.EXPENSE && payerRaw != null) {
                    val payer = canonicalPerson(payerRaw)
                    val yourShare = tx.tripOwedMinor.coerceIn(0L, tx.amountMinor)
                    if (yourShare > 0L) {
                        receivedMap[payer] = (receivedMap[payer] ?: 0L) + yourShare
                    }
                    entriesMap.getOrPut(payer) { mutableListOf() }.add(tx)
                    return@forEach
                }

                if (tx.type == TransactionType.EXPENSE) {
                    val initialShares = TripSettlementEngine.initialMemberShares(
                        type = tx.type,
                        tripOwedMinor = tx.tripOwedMinor,
                        tripSettledMinor = tx.tripSettledMinor,
                        tripSplitWith = tx.tripSplitWith,
                        tripSplitShares = tx.tripSplitShares,
                        tripPaidBy = tx.tripPaidBy,
                    )
                    if (initialShares.isNotEmpty()) {
                        val settledShares = TripSettlementEngine.settledMemberShares(tx.tripSettledShares)
                        initialShares.forEach { (rawName, initialShare) ->
                            val person = canonicalPerson(rawName)
                            givenMap[person] = (givenMap[person] ?: 0L) + initialShare
                            val settledAmt = settledShares.entries
                                .firstOrNull { it.key.equals(rawName, ignoreCase = true) }
                                ?.value ?: 0L
                            if (settledAmt > 0L) {
                                receivedMap[person] = (receivedMap[person] ?: 0L) + settledAmt
                            }
                            entriesMap.getOrPut(person) { mutableListOf() }.add(tx)
                        }
                        return@forEach
                    }
                } else if (tx.type == TransactionType.INCOME) {
                    val splitList = tx.tripSplitWith
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        .orEmpty()
                    if (splitList.isNotEmpty()) {
                        val backMinor = if (tx.tripOwedMinor > 0L) tx.tripOwedMinor else tx.amountMinor
                        val perPerson = backMinor / splitList.size
                        val rem = backMinor % splitList.size
                        splitList.forEachIndexed { idx, rawName ->
                            val person = canonicalPerson(rawName)
                            val share = perPerson + if (idx == 0) rem else 0L
                            receivedMap[person] = (receivedMap[person] ?: 0L) + share
                            entriesMap.getOrPut(person) { mutableListOf() }.add(tx)
                        }
                        return@forEach
                    }
                }

                // Fallback: legacy category-based friend tracking (e.g. "Friends", "X (receive)")
                val catName = tx.categoryName ?: return@forEach
                val isReceiveCat = normalizeRegex.containsMatchIn(catName)
                val baseName = catName.replace(normalizeRegex, "").trim()
                val isKnownSettleCat = isReceiveCat ||
                    baseName.equals("Friends", ignoreCase = true) ||
                    baseName.equals("Loan", ignoreCase = true) ||
                    baseName.equals("Lend", ignoreCase = true)
                if (isKnownSettleCat && baseName.isNotEmpty()) {
                    val person = canonicalPerson(baseName)
                    if (tx.type == TransactionType.EXPENSE) {
                        givenMap[person] = (givenMap[person] ?: 0L) + tx.amountMinor
                    } else if (tx.type == TransactionType.INCOME) {
                        receivedMap[person] = (receivedMap[person] ?: 0L) + tx.amountMinor
                    }
                    entriesMap.getOrPut(person) { mutableListOf() }.add(tx)
                }
            }

            entriesMap.map { (name, list) ->
                SettleUpPerson(
                    personName = name,
                    givenMinor = givenMap[name] ?: 0L,
                    receivedMinor = receivedMap[name] ?: 0L,
                    recentEntries = list
                        .sortedWith(compareByDescending<TransactionDetailRow> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
                        .take(20),
                )
            }.sortedWith(
                compareByDescending<SettleUpPerson> { kotlin.math.abs(it.netOwedToYouMinor) }
                    .thenBy { it.personName.lowercase() },
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /** Gift pools, newest first. */
    val giftPools: StateFlow<List<com.justtrack.app.domain.GiftPool>> = repository.observeAllTransactions(null)
        .map { rows ->
            rows.mapNotNull { com.justtrack.app.domain.GiftPool.fromRow(it) }
                .sortedWith(compareByDescending<com.justtrack.app.domain.GiftPool> { it.dateEpochDay }.thenByDescending { it.transactionId })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Records the gift as paid by you and splits it between the friends chipping in. */
    fun createGiftPool(name: String, totalMinor: Long, currency: String, friends: List<String>, includeMe: Boolean) {
        val cleanName = name.trim()
        val cleanFriends = friends.map { it.replace(",", " ").replace(";", " ").replace("=", " ").trim() }
        val shares = com.justtrack.app.domain.GiftPool.split(totalMinor, cleanFriends, includeMe)
        if (cleanName.isEmpty() || shares.isEmpty()) return
        viewModelScope.launch {
            val accId = selectedAccountIdFlow.value ?: uiState.value.accounts.firstOrNull()?.accountId ?: 1L
            val cats = uiState.value.activeCategories.filter { it.type == CategoryType.EXPENSE }
            val catId = (cats.firstOrNull { it.name.equals("Gifts", ignoreCase = true) }
                ?: cats.firstOrNull { it.name.equals("Friends", ignoreCase = true) })?.id
            repository.saveTransaction(
                accountId = accId,
                categoryId = catId,
                type = TransactionType.EXPENSE,
                amountMinor = totalMinor,
                currency = currency,
                dateEpochDay = LocalDate.now().toEpochDay(),
                description = com.justtrack.app.domain.GiftPool.note(cleanName),
                tripSplitWith = shares.keys.joinToString(","),
                tripOwedMinor = shares.values.sum(),
                tripSplitShares = com.justtrack.app.domain.TripSplitCodec.encodeShares(shares),
            )
            _statusMessage.value = "Started the pool for $cleanName"
        }
    }

    val savedItemPresets: StateFlow<List<SavedItemPresetEntity>> = repository.observeSavedItemPresets()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val recurringBills: StateFlow<List<RecurringBillEntity>> = repository.observeRecurringBills()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /** Month picked in the month sheet; null means the current month. */
    private val _insightsMonth = MutableStateFlow<java.time.YearMonth?>(null)

    fun showInsightsMonth(month: java.time.YearMonth?) {
        val current = java.time.YearMonth.now()
        _insightsMonth.value = month?.takeIf { it.isBefore(current) }
    }

    /** Insights for the month picked in the sheet (the current month unless the user went back). */
    val sheetInsights: StateFlow<MonthInsightsState?> = combine(
        allTransactionsForAnalysis,
        repository.observeRecurringBills(),
        repository.observeAllCategories(),
        prefs.state,
        _insightsMonth,
    ) { allTxs, bills, categories, userPrefs, picked ->
        val now = LocalDate.now()
        if (picked == null || !picked.isBefore(java.time.YearMonth.from(now))) {
            buildMonthInsights(allTxs, bills, categories, userPrefs, now)
        } else {
            buildMonthInsights(allTxs, emptyList(), categories, userPrefs, picked.atEndOfMonth(), isPastMonth = true)
        }
    }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val monthInsights: StateFlow<MonthInsightsState?> = combine(
        allTransactionsForAnalysis,
        repository.observeRecurringBills(),
        repository.observeAllCategories(),
        prefs.state,
    ) { allTxs, bills, categories, userPrefs ->
        buildMonthInsights(allTxs, bills, categories, userPrefs, LocalDate.now())
    }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val globalSearchResults: StateFlow<List<TransactionDetailRow>> = combine(
        _globalSearchQuery,
        allTransactionsFlow,
    ) { rawQuery, allTxs ->
        val visibleTxs = allTxs.filter { !(it.amountMinor == 0L && it.tripSettledMinor > 0L) }
        val q = rawQuery.trim()
        if (q.isEmpty()) {
            visibleTxs.take(40)
        } else {
            val rawTokens = q.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            val normTokens = ItemPresetMatcher.tokenize(q)
            visibleTxs.filter { tx ->
                val amountStr = MoneyFormat.formatPlainNumber(tx.amountMinor)
                val haystack = listOfNotNull(
                    tx.description,
                    tx.categoryName,
                    tx.accountName,
                    tx.transferAccountName,
                    tx.tripTag,
                    tx.tripSplitWith,
                    amountStr,
                ).joinToString(" ").lowercase()
                val rawMatch = rawTokens.all { token -> haystack.contains(token) }
                if (rawMatch) {
                    true
                } else if (normTokens.isNotEmpty()) {
                    val normHaystack = ItemPresetMatcher.normalizeKey(haystack)
                    normTokens.all { token -> normHaystack.contains(token) }
                } else {
                    false
                }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private data class FilterInputs(
        val period: PeriodWindow,
        val accountId: Long?,
        val breakdownMode: CategoryType,
        val searchQuery: String,
        val categoryFilterId: Long?,
    )

    private val filterInputsFlow = combine(
        periodFlow,
        selectedAccountIdFlow,
        breakdownModeFlow,
        searchQueryFlow,
        categoryFilterFlow,
    ) { period, accountId, mode, query, catFilter ->
        FilterInputs(period, accountId, mode, query, catFilter)
    }

    private data class DataInputs(
        val ready: Boolean,
        val accounts: List<AccountBalanceRow>,
        val activeCategories: List<CategoryEntity>,
        val allCategories: List<CategoryEntity>,
        val transactions: List<TransactionDetailRow>,
        val allTransactions: List<TransactionDetailRow>,
        val preferences: UserPreferences,
        val transactionsKey: Pair<PeriodWindow, Long?>? = null,
    )

    private val dataInputsFlow = combine(
        readyFlow,
        repository.observeAccountBalances(),
        repository.observeActiveCategories(),
        repository.observeAllCategories(),
        transactionsFlow,
    ) { ready, accounts, activeCats, allCats, keyedTxs ->
        DataInputs(ready, accounts, activeCats, allCats, keyedTxs.second, emptyList(), prefs.state.value, keyedTxs.first)
    }.combine(allTransactionsFlow) { data, allTxs ->
        data.copy(allTransactions = allTxs)
    }.combine(prefs.state) { data, userPrefs ->
        data.copy(preferences = userPrefs)
    }

    val uiState: StateFlow<TrackerUiState> = combine(filterInputsFlow, dataInputsFlow) { filters, data ->
        filters to data
    }.filter { (filters, data) ->
        data.transactionsKey == null || data.transactionsKey == (filters.period to filters.accountId)
    }.map { (filters, data) ->
        val todayEpochDay = LocalDate.now().toEpochDay()
        val visiblePeriodTxs = data.transactions.filter {
            it.dateEpochDay <= todayEpochDay && !(it.amountMinor == 0L && it.tripSettledMinor > 0L)
        }
        val upcomingScheduled = data.allTransactions
            .filter { it.dateEpochDay > todayEpochDay }
            .sortedWith(compareBy<TransactionDetailRow> { it.dateEpochDay }.thenBy { it.createdAtMillis })

        val periodIncome = visiblePeriodTxs
            .filter { tx ->
                when (tx.type) {
                    TransactionType.INCOME -> true
                    TransactionType.TRANSFER -> filters.accountId != null && tx.transferAccountId == filters.accountId
                    TransactionType.EXPENSE -> false
                }
            }
            .sumOf { it.amountMinor }

        val periodExpense = visiblePeriodTxs
            .filter { tx ->
                when (tx.type) {
                    TransactionType.EXPENSE -> true
                    TransactionType.TRANSFER -> filters.accountId != null && tx.accountId == filters.accountId
                    TransactionType.INCOME -> false
                }
            }
            .sumOf { it.amountMinor }

        val targetTxType = if (filters.breakdownMode == CategoryType.EXPENSE) {
            TransactionType.EXPENSE
        } else {
            TransactionType.INCOME
        }

        val amountByCategoryId = visiblePeriodTxs
            .filter { it.type == targetTxType && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }

        val categoryById = data.allCategories.associateBy { it.id }
        val totalSliceAmount = amountByCategoryId.values.sum()

        val slices = amountByCategoryId.entries
            .mapNotNull { (catId, amt) ->
                val cat = categoryById[catId] ?: return@mapNotNull null
                val pct = if (totalSliceAmount > 0L) (amt.toFloat() / totalSliceAmount.toFloat()) else 0f
                CategorySlice(category = cat, amountMinor = amt, percentage = pct)
            }
            .sortedByDescending { it.amountMinor }

        val filteredTransactions = visiblePeriodTxs.filter { tx ->
            val matchesCat = filters.categoryFilterId == null || tx.categoryId == filters.categoryFilterId
            val q = filters.searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                tx.description.contains(q, ignoreCase = true) ||
                (tx.categoryName?.contains(q, ignoreCase = true) == true) ||
                tx.accountName.contains(q, ignoreCase = true)
            matchesCat && matchesQuery
        }

        val grouped = filteredTransactions
            .groupBy { LocalDate.ofEpochDay(it.dateEpochDay) }
            .entries
            .sortedByDescending { it.key }
            .map { (date, items) ->
                val net = items.sumOf { tx ->
                    when (tx.type) {
                        TransactionType.INCOME -> tx.amountMinor
                        TransactionType.EXPENSE -> -tx.amountMinor
                        TransactionType.TRANSFER -> when (filters.accountId) {
                            null -> 0L
                            tx.accountId -> -tx.amountMinor
                            tx.transferAccountId -> tx.amountMinor
                            else -> 0L
                        }
                    }
                }
                DayTransactionGroup(date = date, netMinor = net, transactions = items)
            }

        TrackerUiState(
            isReady = data.ready,
            period = filters.period,
            selectedAccountId = filters.accountId,
            breakdownMode = filters.breakdownMode,
            searchQuery = filters.searchQuery,
            selectedCategoryFilterId = filters.categoryFilterId,
            accounts = data.accounts,
            activeCategories = data.activeCategories,
            allCategories = data.allCategories,
            transactions = filteredTransactions,
            dayGroups = grouped,
            chartSlices = slices,
            periodIncomeMinor = periodIncome,
            periodExpenseMinor = periodExpense,
            totalAllAccountsBalanceMinor = data.accounts.sumOf { it.currentBalanceMinor },
            upcomingScheduled = upcomingScheduled,
            preferences = data.preferences,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrackerUiState(preferences = prefs.state.value),
    )

    fun setPeriodFilter(filter: PeriodFilter) {
        periodFlow.value = periodFlow.value.copy(filter = filter, stickyDayOfMonth = null)
    }

    fun setCustomPeriod(startDate: LocalDate, endDate: LocalDate) {
        val s = if (startDate <= endDate) startDate else endDate
        val e = if (endDate >= startDate) endDate else startDate
        periodFlow.value = PeriodWindow(
            filter = PeriodFilter.CUSTOM,
            anchorDate = e,
            customStartDate = s,
            customEndDate = e,
            weekStart = prefs.state.value.weekStart,
        )
    }

    fun shiftPeriod(delta: Long) {
        if (delta > 0L && !periodFlow.value.canShiftForward()) return
        periodFlow.value = periodFlow.value.shift(delta)
    }

    fun resetPeriodToToday() {
        periodFlow.value = periodFlow.value.copy(anchorDate = LocalDate.now(), stickyDayOfMonth = null)
    }

    fun setSelectedAccount(accountId: Long?) {
        selectedAccountIdFlow.value = accountId
    }

    fun toggleBreakdownMode() {
        AppLog.i("Do", "Switched the chart between spent and received")
        breakdownModeFlow.value = if (breakdownModeFlow.value == CategoryType.EXPENSE) {
            CategoryType.INCOME
        } else {
            CategoryType.EXPENSE
        }
    }

    fun setBreakdownMode(mode: CategoryType) {
        breakdownModeFlow.value = mode
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun setGlobalSearchQuery(query: String) {
        _globalSearchQuery.value = query
    }

    fun setCategoryFilter(categoryId: Long?) {
        categoryFilterFlow.value = if (categoryFilterFlow.value == categoryId) null else categoryId
    }

    fun clearCategoryFilter() {
        categoryFilterFlow.value = null
    }

    fun openQuickEntry(
        type: TransactionType = TransactionType.EXPENSE,
        categoryId: Long? = null,
        editing: TransactionDetailRow? = null,
        initialAmountMinor: Long? = null,
        initialDescription: String? = null,
        tripTag: String? = null,
    ) {
        AppLog.i("Do", "Opened an entry")
        _entryRequest.value = EntrySheetRequest(
            type = editing?.type ?: type,
            preselectedCategoryId = editing?.categoryId ?: categoryId,
            editingTransaction = editing,
            initialAmountMinor = initialAmountMinor,
            initialDescription = initialDescription,
            tripTag = tripTag,
        )
    }

    fun dismissQuickEntry() {
        _entryRequest.value = null
    }

    private val _pendingTripImport = MutableStateFlow<TripImportState?>(null)
    val pendingTripImport: StateFlow<TripImportState?> = _pendingTripImport.asStateFlow()

    /** Opens a shared trip file for preview. Anything that isn't one is ignored with a message. */
    fun openTripFile(uri: android.net.Uri) {
        viewModelScope.launch {
            val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        val bytes = input.readNBytesCompat(MAX_TRIP_FILE_BYTES + 1)
                        if (bytes.size > MAX_TRIP_FILE_BYTES) null else String(bytes, Charsets.UTF_8)
                    }
                }.getOrNull()
            }
            val file = text?.let { com.justtrack.app.domain.TripShare.decodeOrNull(it) }
            if (file == null) {
                _statusMessage.value = "That file isn't a just.track trip"
                return@launch
            }
            val choices = com.justtrack.app.domain.TripShare.receiverChoices(file)
            val saved = com.justtrack.app.data.local.PaymentStore.selfName(appContext)
            val me = choices.firstOrNull { saved != null && it.equals(saved, ignoreCase = true) }
                ?: choices.singleOrNull()
            _pendingTripImport.value = TripImportState(file, choices, me, me?.let { repository.planTripImport(file, it) }.orEmpty())
        }
    }

    fun chooseTripImportSelf(name: String) {
        val state = _pendingTripImport.value ?: return
        viewModelScope.launch {
            _pendingTripImport.value = state.copy(me = name, items = repository.planTripImport(state.file, name))
        }
    }

    fun confirmTripImport(keys: Set<Long>) {
        val state = _pendingTripImport.value ?: return
        val me = state.me ?: return
        viewModelScope.launch {
            com.justtrack.app.data.local.PaymentStore.setSelfName(appContext, me)
            val count = repository.importTripShare(state.file, me, keys)
            _pendingTripImport.value = null
            _statusMessage.value = when (count) {
                0 -> "Nothing new in ${state.file.trip.name}"
                1 -> "Added 1 expense to ${state.file.trip.name}"
                else -> "Added $count expenses to ${state.file.trip.name}"
            }
        }
    }

    fun dismissTripImport() {
        _pendingTripImport.value = null
    }

    /** Builds the file to send for [tripName], written from [senderName]'s side. */
    fun buildTripShare(tripName: String, senderName: String, onReady: (fileName: String, contents: String) -> Unit) {
        viewModelScope.launch {
            com.justtrack.app.data.local.PaymentStore.setSelfName(appContext, senderName)
            val file = repository.exportTripShare(tripName, senderName) ?: return@launch
            val safeName = file.trip.name.replace(Regex("""[^A-Za-z0-9 _-]"""), "").trim().ifEmpty { "trip" }
            onReady("$safeName.justtrip.json", com.justtrack.app.domain.TripShare.encode(file))
        }
    }

    /** [sharedFrom] is the package of the app that shared, when Android says. */
    fun handleLaunchIntent(intent: Intent?, sharedFrom: String? = null) {
        if (intent == null) return
        val stream = if (intent.action == Intent.ACTION_SEND && intent.type != "text/plain") {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
        } else if (intent.action == Intent.ACTION_VIEW && intent.data?.scheme in setOf("content", "file")) {
            intent.data
        } else {
            null
        }
        if (stream != null) {
            openTripFile(stream)
            intent.action = null
            intent.data = null
            return
        }
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            val chat = ChatLinkParser.parse(sharedText, sharedSubject)
            val pickedChats = intent.getStringExtra(Intent.EXTRA_SHORTCUT_ID) == CHAT_SHARE_SHORTCUT
            val fromAiApp = OpenChat.isAiApp(sharedFrom)
            if (chat != null && (pickedChats || fromAiApp || chat.app != AiApp.OTHER)) {
                _pendingSharedChat.value = chat
                intent.action = null
                return
            }
            if (pickedChats || fromAiApp) {
                _statusMessage.value = "There's no link in that. Share the whole chat from the AI app instead"
                intent.action = null
                return
            }
            if (sharedText.isNotBlank() || !sharedSubject.isNullOrBlank()) {
                _pendingSharedWishlist.value = com.justtrack.app.domain.WishlistShareParser.parse(sharedText, sharedSubject)
                intent.action = null
            }
            return
        }
        val data = intent.data ?: return
        if (data.scheme == "justtrack" && data.host == "catchup") {
            openCatchUp()
            intent.data = null
            return
        }
        if (data.scheme == "justtrack" && data.host == "chats") {
            _openChatsRequest.value = true
            intent.data = null
            return
        }
        if (data.scheme == "justtrack" && data.host == "trip") {
            _openTripRequest.value = data.getQueryParameter("name").orEmpty()
            intent.data = null
            return
        }
        if (data.scheme == "justtrack" && data.host == "wishlist") {
            _pendingSharedWishlist.value = com.justtrack.app.domain.ParsedWishlistShare(title = "", storeName = "", url = "", priceMinor = null)
            intent.data = null
            return
        }
        if (data.scheme == "justtrack" && data.host == "entry") {
            val typeStr = data.getQueryParameter("type")
            val catId = data.getQueryParameter("categoryId")?.toLongOrNull()
            val txType = TransactionType.entries.firstOrNull { it.name == typeStr } ?: TransactionType.EXPENSE
            openQuickEntry(type = txType, categoryId = catId, tripTag = data.getQueryParameter("trip"))
            intent.data = null
        }
    }

    private val _catchUp = MutableStateFlow<CatchUpState?>(null)
    val catchUp: StateFlow<CatchUpState?> = _catchUp.asStateFlow()

    /** Opens the catch-up sheet for the days since anything was logged. */
    fun openCatchUp() {
        viewModelScope.launch {
            repository.ensureSeeded()
            val today = LocalDate.now()
            val days = com.justtrack.app.domain.CatchUp.blankDays(repository.latestLoggedMillis(), today).ifEmpty { listOf(today) }
            val rows = repository.observeAllTransactions(null).first()
            _catchUp.value = CatchUpState(days = days, regulars = com.justtrack.app.domain.CatchUp.regulars(rows, today))
        }
    }

    fun addCatchUpEntry(regular: com.justtrack.app.domain.CatchUp.Regular, day: LocalDate) {
        viewModelScope.launch {
            val accId = selectedAccountIdFlow.value ?: uiState.value.accounts.firstOrNull()?.accountId ?: 1L
            val id = repository.saveTransaction(
                accountId = accId,
                categoryId = regular.categoryId,
                type = TransactionType.EXPENSE,
                amountMinor = regular.amountMinor,
                currency = regular.currency,
                dateEpochDay = day.toEpochDay(),
                description = regular.name,
            )
            _catchUp.value = _catchUp.value?.let { it.copy(added = it.added + CatchUpState.Added(id, regular.name, day)) }
        }
    }

    fun undoLastCatchUpEntry() {
        val last = _catchUp.value?.added?.lastOrNull() ?: return
        viewModelScope.launch {
            repository.deleteTransaction(last.transactionId)
            _catchUp.value = _catchUp.value?.let { it.copy(added = it.added.dropLast(1)) }
        }
    }

    fun dismissCatchUp() {
        val added = _catchUp.value?.added.orEmpty().size
        _catchUp.value = null
        if (added > 0) _statusMessage.value = "Added $added ${if (added == 1) "entry" else "entries"}"
    }

    fun clearPendingSharedWishlist() {
        _pendingSharedWishlist.value = null
    }

    fun clearPendingSharedChat() {
        _pendingSharedChat.value = null
    }

    private val _openChatsRequest = MutableStateFlow(false)
    val openChatsRequest: StateFlow<Boolean> = _openChatsRequest.asStateFlow()

    fun clearOpenChatsRequest() {
        _openChatsRequest.value = false
    }

    /** A trip to open from a widget; empty for the list of trips. */
    private val _openTripRequest = MutableStateFlow<String?>(null)
    val openTripRequest: StateFlow<String?> = _openTripRequest.asStateFlow()

    fun clearOpenTripRequest() {
        _openTripRequest.value = null
    }

    fun saveChat(chat: SavedChatEntity) {
        AppLog.i("Do", "Saved a chat link")
        viewModelScope.launch {
            val id = repository.saveChat(chat)
            ChatReminders.sync(appContext, chat.copy(id = id))
        }
    }

    fun openedChat(id: Long) {
        viewModelScope.launch { repository.markChatOpened(id) }
    }

    fun deleteChat(chat: SavedChatEntity) {
        viewModelScope.launch {
            repository.deleteSavedChat(chat.id)
            ChatReminders.cancel(appContext, chat.id)
        }
    }

    fun saveWishlistItem(item: WishlistItemEntity) {
        viewModelScope.launch {
            repository.upsertWishlistItem(item)
            _statusMessage.value = "Saved to Wishlist"
        }
    }

    fun markWishlistSkipped(item: WishlistItemEntity) {
        viewModelScope.launch {
            repository.upsertWishlistItem(
                item.copy(
                    status = WishlistStatus.SKIPPED,
                    resolvedAtEpochDay = LocalDate.now().toEpochDay(),
                ),
            )
            _statusMessage.value = "Marked ${item.title} as skipped"
        }
    }

    fun markWishlistBoughtAndLog(item: WishlistItemEntity) {
        viewModelScope.launch {
            repository.upsertWishlistItem(
                item.copy(
                    status = WishlistStatus.BOUGHT,
                    resolvedAtEpochDay = LocalDate.now().toEpochDay(),
                ),
            )
            val shopCatId = uiState.value.activeCategories
                .firstOrNull { it.type == CategoryType.EXPENSE && it.name.equals("Shopping", ignoreCase = true) }?.id
            openQuickEntry(
                type = TransactionType.EXPENSE,
                categoryId = shopCatId,
                initialAmountMinor = item.priceMinor,
                initialDescription = item.title,
            )
        }
    }

    fun deleteWishlistItem(id: Long) {
        viewModelScope.launch {
            repository.deleteWishlistItem(id)
            _statusMessage.value = "Wishlist item removed"
        }
    }

    fun saveTransaction(
        existingId: Long?,
        accountId: Long,
        categoryId: Long?,
        type: TransactionType,
        transferAccountId: Long?,
        amountMinor: Long,
        currency: String,
        dateEpochDay: Long,
        description: String,
        tripTag: String? = null,
        excludeFromBudget: Boolean = false,
        tripSplitWith: String? = null,
        tripOwedMinor: Long = 0L,
        tripSplitShares: String? = null,
        tripPaidBy: String? = null,
    ) {
        AppLog.i("Do", "Saved an entry")
        val paidBill = _entryRequest.value?.sourceBill?.takeIf { existingId == null && type == TransactionType.EXPENSE }
        viewModelScope.launch {
            val savedId = repository.saveTransaction(
                existingId = existingId,
                accountId = accountId,
                categoryId = categoryId,
                type = type,
                transferAccountId = transferAccountId,
                amountMinor = amountMinor,
                currency = currency,
                dateEpochDay = dateEpochDay,
                description = description,
                tripTag = tripTag,
                excludeFromBudget = excludeFromBudget,
                tripSplitWith = tripSplitWith,
                tripOwedMinor = tripOwedMinor,
                tripSplitShares = tripSplitShares,
                tripPaidBy = tripPaidBy,
            )
            _entryRequest.value = null
            if (paidBill != null) {
                val states = repository.advanceRecurringBill(paidBill.id, paidOnEpochDay = dateEpochDay)
                if (states != null) {
                    undoJournal.add(
                        UndoEntry(
                            id = undoJournal.newId(),
                            kind = UndoKind.BILL_PAYMENT,
                            createdAtMillis = System.currentTimeMillis(),
                            title = paidBill.name,
                            amountMinor = amountMinor,
                            currency = currency,
                            billBefore = states.first,
                            billAfter = states.second,
                            loggedTransactionId = savedId,
                        ),
                    )
                    val nextLabel = LocalDate.ofEpochDay(states.second.nextDueEpochDay)
                        .format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))
                    _statusMessage.value = "Paid ${paidBill.name} · next due $nextLabel"
                    return@launch
                }
            }
            val todayEpochDay = LocalDate.now().toEpochDay()
            _statusMessage.value = when {
                dateEpochDay > todayEpochDay -> {
                    val dateLabel = LocalDate.ofEpochDay(dateEpochDay)
                        .format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))
                    "Scheduled for $dateLabel — will appear on that date"
                }
                existingId != null -> "Record updated"
                else -> "Saved"
            }
        }
    }

    fun deleteTransaction(id: Long) {
        AppLog.i("Do", "Deleted an entry")
        viewModelScope.launch {
            repository.deleteTransaction(id)
            _entryRequest.value = null
            _statusMessage.value = "Record deleted"
        }
    }

    fun saveCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.upsertCategory(category)
            _statusMessage.value = "Category saved"
        }
    }

    fun toggleCategoryWidgetPin(category: CategoryEntity) {
        viewModelScope.launch {
            repository.upsertCategory(category.copy(pinnedForWidget = !category.pinnedForWidget))
        }
    }

    fun toggleCategoryArchive(category: CategoryEntity) {
        viewModelScope.launch {
            repository.upsertCategory(category.copy(isArchived = !category.isArchived))
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCategory(category)
            _statusMessage.value = "${category.name} deleted"
        }
    }

    fun saveAccount(account: AccountEntity) {
        viewModelScope.launch {
            repository.upsertAccount(account)
            _statusMessage.value = "Account saved"
        }
    }

    fun setAccountBalance(row: AccountBalanceRow, targetBalanceMinor: Long) {
        viewModelScope.launch {
            repository.setAccountCurrentBalance(row, targetBalanceMinor)
            _statusMessage.value = "${row.name} balance updated"
        }
    }

    fun deleteAccount(row: AccountBalanceRow) {
        val fallback = uiState.value.accounts.firstOrNull { it.accountId != row.accountId } ?: return
        viewModelScope.launch {
            repository.deleteAccountReassigning(
                account = AccountEntity(
                    id = row.accountId,
                    name = row.name,
                    initialBalanceMinor = row.initialBalanceMinor,
                    currency = row.currency,
                    iconKey = row.iconKey,
                    colorHex = row.colorHex,
                ),
                fallbackAccountId = fallback.accountId,
            )
            if (selectedAccountIdFlow.value == row.accountId) {
                selectedAccountIdFlow.value = null
            }
            _statusMessage.value = "Removed ${row.name} (entries moved to ${fallback.name})"
        }
    }

    fun reorderCategories(orderedCategories: List<CategoryEntity>) {
        viewModelScope.launch {
            repository.updateCategoryOrders(orderedCategories)
        }
    }

    suspend fun suggestCategoryForNote(type: TransactionType, note: String): Long? =
        repository.suggestCategoryIdForNote(type, note)

    suspend fun loadCategoryInsights(category: CategoryEntity): CategoryInsightsData {
        val anchorMonth = YearMonth.from(periodFlow.value.anchorDate)
        val sixMonthsAgo = anchorMonth.minusMonths(5).atDay(1)
        val txs = repository.getCategoryHistorySince(category.id, sixMonthsAgo.toEpochDay())
        val monthFormatter = DateTimeFormatter.ofPattern("MMM")

        val points = (0..5).map { offset ->
            val ym = anchorMonth.minusMonths((5 - offset).toLong())
            val start = ym.atDay(1).toEpochDay()
            val end = ym.atEndOfMonth().toEpochDay()
            val sum = txs.filter { it.dateEpochDay in start..end }.sumOf { it.amountMinor }
            MonthSpendPoint(
                month = ym,
                label = ym.format(monthFormatter),
                amountMinor = sum,
            )
        }
        val currentMonthSum = points.lastOrNull()?.amountMinor ?: 0L
        val nonZeroOrAllAvg = points.map { it.amountMinor }.average().toLong()

        val dayTotalsByMonth = mutableMapOf<YearMonth, Map<Int, Long>>()
        val entryCountByMonth = mutableMapOf<YearMonth, Int>()
        points.forEach { pt ->
            val mStart = pt.month.atDay(1).toEpochDay()
            val mEnd = pt.month.atEndOfMonth().toEpochDay()
            val monthTxs = txs.filter { it.dateEpochDay in mStart..mEnd }
            entryCountByMonth[pt.month] = monthTxs.size
            dayTotalsByMonth[pt.month] = monthTxs
                .groupBy { LocalDate.ofEpochDay(it.dateEpochDay).dayOfMonth }
                .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
        }

        return CategoryInsightsData(
            category = category,
            monthPoints = points,
            sixMonthAverageMinor = nonZeroOrAllAvg,
            currentMonthMinor = currentMonthSum,
            dayTotalsByMonth = dayTotalsByMonth,
            entryCountByMonth = entryCountByMonth,
            targetMonth = anchorMonth,
        )
    }

    fun saveInvestment(
        id: Long = 0L,
        name: String,
        kind: InvestmentKind,
        investedMinor: Long,
        currentValueMinor: Long,
        currency: String,
        dateEpochDay: Long,
        notes: String,
    ) {
        viewModelScope.launch {
            repository.upsertInvestment(
                InvestmentEntity(
                    id = id,
                    name = name.trim(),
                    kind = kind,
                    investedMinor = investedMinor,
                    currentValueMinor = currentValueMinor,
                    currency = currency,
                    dateEpochDay = dateEpochDay,
                    notes = notes.trim(),
                ),
            )
            _statusMessage.value = "Investment saved"
        }
    }

    fun deleteInvestment(id: Long) {
        viewModelScope.launch {
            repository.deleteInvestment(id)
            _statusMessage.value = "Investment deleted"
        }
    }

    fun parseMonefyCsv(rawCsv: String): MonefyCsvParseResult = MonefyCsvParser.parse(rawCsv)

    fun parseImportCsv(source: MigrationSource, rawCsv: String): MonefyCsvParseResult =
        ExternalAppCsvImporter.parse(source, rawCsv)

    fun importMonefyCsv(
        parseResult: MonefyCsvParseResult,
        replaceExisting: Boolean,
        enableMultiAccount: Boolean = false,
        onComplete: (CsvImportSummary) -> Unit,
    ) {
        AppLog.i("Do", "Imported a CSV file")
        viewModelScope.launch {
            val summary = repository.importMonefyCsv(parseResult, replaceExisting)
            if (enableMultiAccount && !prefs.state.value.multiAccountAndTransferEnabled) {
                prefs.setMultiAccountAndTransferEnabled(true)
            }
            if (parseResult.latestDate != null) {
                // Jump period anchor to the latest imported record month if current month has no imported data
                val latest = parseResult.latestDate
                val now = LocalDate.now()
                if (latest.year != now.year || latest.month != now.month) {
                    periodFlow.value = PeriodWindow(PeriodFilter.MONTH, latest, weekStart = prefs.state.value.weekStart)
                }
            }
            _statusMessage.value = "Imported ${summary.importedCount} records from ${parseResult.sourceName}"
            onComplete(summary)
        }
    }

    /** The backup file's contents, encrypted with [password] when one is given. */
    suspend fun buildJsonBackup(password: String?): String {
        val json = repository.exportJsonBackup()
        if (password.isNullOrEmpty()) return json
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            com.justtrack.app.domain.BackupCrypto.encrypt(json, password)
        }
    }

    fun decryptBackup(content: String, password: String, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                runCatching { com.justtrack.app.domain.BackupCrypto.decrypt(content, password) }
            }
            onResult(result)
        }
    }

    /** Saves (or with null, forgets) the password weekly auto-backups are encrypted with. */
    fun setAutoBackupPassword(password: String?) {
        if (password.isNullOrEmpty()) backupPasswordStore.clear() else backupPasswordStore.set(password)
        _autoBackupLocked.value = backupPasswordStore.hasPassword()
        _statusMessage.value = if (password.isNullOrEmpty()) "Auto-backups are no longer locked" else "Auto-backups will be locked with your password"
    }

    private suspend fun autoBackupContents(): String {
        val json = repository.exportJsonBackup()
        if (!backupPasswordStore.hasPassword()) return json
        // If the saved password can't be read (e.g. keystore reset), don't write an unlocked file.
        val password = backupPasswordStore.get() ?: error("The auto-backup password needs to be set again")
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            com.justtrack.app.domain.BackupCrypto.encrypt(json, password)
        }
    }

    suspend fun buildMonefyCsvExport(): String = repository.exportMonefyCsv()

    fun restoreJsonBackup(rawJson: String, onComplete: (Result<Int>) -> Unit) {
        AppLog.i("Do", "Restored a backup")
        viewModelScope.launch {
            val result = runCatching { repository.restoreJsonBackup(rawJson) }
            result.onSuccess { count ->
                _statusMessage.value = "Restored $count records from JSON"
            }.onFailure { err ->
                _statusMessage.value = "Restore failed: ${err.localizedMessage ?: "Invalid file"}"
            }
            onComplete(result)
        }
    }

    fun setThemeStyle(style: AppThemeStyle) {
        prefs.setThemeStyle(style)
        JustTrackWidgetUpdater.refreshAllAsync(appContext)
    }

    fun setAppearanceMode(mode: ThemeAppearanceMode) {
        prefs.setAppearanceMode(mode)
        JustTrackWidgetUpdater.refreshAllAsync(appContext)
    }

    fun setWidgetPeriod(filter: PeriodFilter) {
        prefs.setWidgetPeriod(filter.name)
        JustTrackWidgetUpdater.refreshAllAsync(appContext)
    }

    fun setWidgetStyle(style: WidgetStyle) {
        prefs.setWidgetStyle(style)
        JustTrackWidgetUpdater.refreshAllAsync(appContext)
    }

    fun setWidgetAccountId(accountId: Long?) {
        prefs.setWidgetAccountId(accountId)
        JustTrackWidgetUpdater.refreshAllAsync(appContext)
    }

    fun setWidgetDisplayMetric(metric: WidgetDisplayMetric) {
        prefs.setWidgetDisplayMetric(metric)
        JustTrackWidgetUpdater.refreshAllAsync(appContext)
    }

    fun setWidgetHideAmounts(hide: Boolean) {
        prefs.setWidgetHideAmounts(hide)
        JustTrackWidgetUpdater.refreshAllAsync(appContext)
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        prefs.setAnimationsEnabled(enabled)
    }

    fun setChartRingSlots(slots: Int) {
        prefs.setChartRingSlots(slots)
    }

    fun setShowRingPercentages(show: Boolean) {
        prefs.setShowRingPercentages(show)
    }

    fun setHomeBackdropStyle(style: com.justtrack.app.data.local.HomeBackdropStyle) {
        prefs.setHomeBackdropStyle(style)
    }

    fun setHomeBackdropIntensity(intensity: com.justtrack.app.data.local.BackdropIntensity) {
        prefs.setHomeBackdropIntensity(intensity)
    }

    fun setHomeBackdropMotion(enabled: Boolean) {
        prefs.setHomeBackdropMotion(enabled)
    }

    fun setMainLayoutStyle(style: com.justtrack.app.data.local.MainLayoutStyle) {
        prefs.setMainLayoutStyle(style)
    }

    fun setExcludeOutliersFromDailyAvg(exclude: Boolean) {
        prefs.setExcludeOutliersFromDailyAvg(exclude)
        JustTrackWidgetUpdater.refreshAllAsync(appContext)
    }

    fun setShowBottomCategoryStrip(show: Boolean) {
        prefs.setShowBottomCategoryStrip(show)
    }

    fun setSmartNoteAutoCategory(enabled: Boolean) {
        prefs.setSmartNoteAutoCategory(enabled)
    }

    fun setDefaultPeriod(filter: PeriodFilter) {
        prefs.setDefaultPeriod(filter.name)
    }

    fun setDefaultLedgerByDay(byDay: Boolean) {
        prefs.setDefaultLedgerByDay(byDay)
    }

    fun setDefaultCurrency(currency: String) {
        prefs.setDefaultCurrency(currency)
        viewModelScope.launch { JustTrackWidgetUpdater.refreshAll(appContext) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.setHapticsEnabled(enabled)
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.setBiometricLockEnabled(enabled)
    }

    fun setPrivacyBlurEnabled(enabled: Boolean) {
        prefs.setPrivacyBlurEnabled(enabled)
    }

    fun setMonthlyBudgetMinor(amountMinor: Long) {
        prefs.setMonthlyBudgetMinor(amountMinor)
        JustTrackWidgetUpdater.refreshAllAsync(appContext)
    }

    fun setMonthlyIncomeMinor(amountMinor: Long) {
        prefs.setMonthlyIncomeMinor(amountMinor)
    }

    fun setMonthlyWorkHours(hours: Int) {
        prefs.setMonthlyWorkHours(hours)
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        prefs.setAutoBackupEnabled(enabled)
    }

    fun setReminderEnabled(enabled: Boolean) {
        prefs.setReminderEnabled(enabled)
        com.justtrack.app.notifications.ReminderScheduler.sync(appContext, prefs.state.value)
        _statusMessage.value = if (enabled) "Daily reminders scheduled" else "Daily reminders turned off"
    }

    fun setReminderTime(hour: Int, minute: Int) {
        prefs.setReminderTime(hour, minute)
        com.justtrack.app.notifications.ReminderScheduler.sync(appContext, prefs.state.value)
    }

    fun addReminderTime(hour: Int, minute: Int) {
        prefs.addReminderTime(hour, minute)
        com.justtrack.app.notifications.ReminderScheduler.sync(appContext, prefs.state.value)
        _statusMessage.value = "Added reminder at %02d:%02d".format(java.util.Locale.US, hour, minute)
    }

    fun removeReminderTime(hour: Int, minute: Int) {
        prefs.removeReminderTime(hour, minute)
        com.justtrack.app.notifications.ReminderScheduler.sync(appContext, prefs.state.value)
    }

    fun setSubscriptionsAndRecurringEnabled(enabled: Boolean) {
        prefs.setSubscriptionsAndRecurringEnabled(enabled)
        com.justtrack.app.notifications.ReminderScheduler.sync(appContext, prefs.state.value)
        _statusMessage.value = if (enabled) {
            "Subscriptions & Recurring Bills enabled"
        } else {
            "Subscriptions & Recurring Bills hidden"
        }
    }

    fun setSubscriptionRenewalAlertsEnabled(enabled: Boolean) {
        prefs.setSubscriptionRenewalAlertsEnabled(enabled)
        com.justtrack.app.notifications.ReminderScheduler.sync(appContext, prefs.state.value)
        _statusMessage.value = if (enabled) {
            "Subscription renewal alerts enabled"
        } else {
            "Subscription renewal alerts turned off"
        }
    }

    fun pinItemPreset(
        title: String,
        categoryId: Long?,
        txType: TransactionType,
        amountMinor: Long,
        currency: String,
    ) {
        val trimmed = title.trim()
        if (trimmed.length < 2) return
        viewModelScope.launch {
            repository.upsertSavedItemPreset(
                title = trimmed,
                categoryId = categoryId,
                txType = txType,
                amountMinor = amountMinor,
                currency = currency,
                pin = true,
            )
            _statusMessage.value = "Saved '$trimmed' to presets"
        }
    }

    fun unpinItemPreset(title: String) {
        viewModelScope.launch {
            if (repository.setSavedItemPinned(title, pinned = false)) {
                _statusMessage.value = "Removed '${title.trim()}' from saved items"
            }
        }
    }

    fun saveRecurringBill(bill: RecurringBillEntity) {
        viewModelScope.launch {
            repository.upsertRecurringBill(bill)
            _statusMessage.value = "Saved '${bill.name}'"
        }
    }

    fun deleteRecurringBill(id: Long) {
        viewModelScope.launch {
            repository.deleteRecurringBill(id)
            _statusMessage.value = "Removed recurring entry"
        }
    }

    /** Opens the expense sheet pre-filled from [bill]; saving it logs the payment and advances the bill. */
    fun setWeekStartsOnSunday(enabled: Boolean) {
        prefs.setWeekStartsOnSunday(enabled)
        periodFlow.value = periodFlow.value.copy(weekStart = prefs.state.value.weekStart)
        JustTrackWidgetUpdater.refreshAllAsync(appContext)
    }

    fun setKeypadCalculatorLayout(enabled: Boolean) = prefs.setKeypadCalculatorLayout(enabled)

    fun setShowMonthStrip(enabled: Boolean) = prefs.setShowMonthStrip(enabled)

    fun setShowBudgetRings(enabled: Boolean) = prefs.setShowBudgetRings(enabled)

    fun setCategoryBudget(categoryId: Long, amountMinor: Long) {
        prefs.setCategoryBudget(categoryId, amountMinor)
    }

    fun startBillPayment(bill: RecurringBillEntity) {
        _entryRequest.value = EntrySheetRequest(
            type = TransactionType.EXPENSE,
            preselectedCategoryId = bill.categoryId,
            initialAmountMinor = bill.amountMinor,
            initialDescription = bill.name,
            preselectedAccountId = bill.accountId,
            sourceBill = bill,
        )
    }

    /** Moves [bill] to its next cycle without logging an expense. */
    fun skipBillCycle(bill: RecurringBillEntity) {
        viewModelScope.launch {
            val states = repository.advanceRecurringBill(bill.id, LocalDate.now().toEpochDay(), markPaid = false) ?: return@launch
            undoJournal.add(
                UndoEntry(
                    id = undoJournal.newId(),
                    kind = UndoKind.BILL_SKIP,
                    createdAtMillis = System.currentTimeMillis(),
                    title = bill.name,
                    amountMinor = bill.amountMinor,
                    currency = bill.currency,
                    billBefore = states.first,
                    billAfter = states.second,
                ),
            )
            _statusMessage.value = "Skipped ${bill.name} this cycle"
        }
    }

    fun setRecurringBillActive(bill: RecurringBillEntity, active: Boolean) {
        viewModelScope.launch {
            repository.upsertRecurringBill(bill.copy(isActive = active))
            _statusMessage.value = if (active) "Resumed ${bill.name}" else "Paused ${bill.name}"
        }
    }

    fun pruneUndoJournal() = undoJournal.prune()

    /** Reverts a journal entry (settlement, bill payment or skip). */
    fun undoAction(entryId: Long) {
        val entry = undoJournal.find(entryId) ?: run {
            _statusMessage.value = "That action can no longer be undone"
            return
        }
        undoJournal.remove(entryId)
        if (_lastSettlementUndoState.value == entryId) _lastSettlementUndoState.value = null
        viewModelScope.launch {
            when (entry.kind) {
                UndoKind.FRIEND_SETTLEMENT, UndoKind.TRIP_SETTLEMENT -> {
                    val restored = repository.undoSettlement(entry.txBefore, entry.txAfter)
                    _statusMessage.value = if (restored > 0) {
                        "Undid settlement with ${entry.personName ?: entry.title}"
                    } else {
                        "Nothing to undo: those entries were changed since"
                    }
                }
                UndoKind.BILL_PAYMENT, UndoKind.BILL_SKIP -> {
                    val before = entry.billBefore
                    val after = entry.billAfter
                    val ok = before != null && after != null &&
                        repository.undoRecurringBillAdvance(before, after, entry.loggedTransactionId)
                    _statusMessage.value = if (ok) "Undid ${entry.title}" else "Nothing to undo"
                }
            }
        }
    }

    private fun recordSettlementUndo(
        kind: UndoKind,
        personName: String,
        tripName: String?,
        currency: String,
        outcome: TrackerRepository.TripSettlementOutcome,
    ) {
        val entry = UndoEntry(
            id = undoJournal.newId(),
            kind = kind,
            createdAtMillis = System.currentTimeMillis(),
            title = if (tripName != null) "$personName · $tripName" else personName,
            amountMinor = outcome.appliedMinor,
            currency = currency,
            personName = personName,
            tripName = tripName,
            txBefore = outcome.preSettlementSnapshots.map { SettledTxState.of(it) },
            txAfter = outcome.postSettlementSnapshots.map { SettledTxState.of(it) },
        )
        undoJournal.add(entry)
        _lastSettlementUndoState.value = entry.id
    }

    fun setMultiAccountAndTransferEnabled(enabled: Boolean) {
        prefs.setMultiAccountAndTransferEnabled(enabled)
        if (!enabled) {
            selectedAccountIdFlow.value = null
        }
        _statusMessage.value = if (enabled) {
            "Multiple Accounts & Transfers enabled"
        } else {
            "Multiple Accounts & Transfers hidden"
        }
    }

    fun sendTestReminderNotification() {
        com.justtrack.app.notifications.ReminderScheduler.showNotification(appContext)
    }

    private suspend fun checkAndRunWeeklyAutoBackup() {
        val currentPrefs = prefs.state.value
        if (!currentPrefs.autoBackupEnabled) return
        val todayEpoch = LocalDate.now().toEpochDay()
        if (todayEpoch - currentPrefs.lastAutoBackupEpochDay < 7L) return
        val json = runCatching { autoBackupContents() }.getOrElse { return }
        com.justtrack.app.data.transfer.AutoBackupManager.writeBackupToDownloads(appContext, json)
            .onSuccess {
                prefs.setLastAutoBackupEpochDay(todayEpoch)
            }
    }

    fun runAutoBackupNow() {
        viewModelScope.launch {
            val json = runCatching { autoBackupContents() }.getOrElse { err ->
                _statusMessage.value = "Auto-backup failed: ${err.localizedMessage ?: "Error"}"
                return@launch
            }
            com.justtrack.app.data.transfer.AutoBackupManager.writeBackupToDownloads(appContext, json)
                .onSuccess { path ->
                    prefs.setLastAutoBackupEpochDay(LocalDate.now().toEpochDay())
                    _statusMessage.value = "Saved to $path"
                }
                .onFailure { err ->
                    _statusMessage.value = "Auto-backup failed: ${err.localizedMessage ?: "Error"}"
                }
        }
    }

    fun setActiveTripTag(tag: String?) {
        val cleaned = tag?.trim()?.takeIf { it.isNotEmpty() }
        if (cleaned != null) {
            viewModelScope.launch { repository.upsertTrip(TripEntity(name = cleaned)) }
        }
        prefs.setActiveTripTag(cleaned)
        JustTrackWidgetUpdater.refreshAllAsync(appContext)
        _statusMessage.value = if (cleaned == null) "Trip Mode turned off" else "Trip Mode active: $cleaned"
    }

    fun saveTrip(
        trip: TripEntity,
        previousName: String? = null,
        activateTripMode: Boolean = false,
    ) {
        viewModelScope.launch {
            repository.upsertTrip(trip, previousName)
            if (activateTripMode) {
                prefs.setActiveTripTag(trip.name.trim())
            } else if (previousName != null && prefs.state.value.activeTripTag.equals(previousName, ignoreCase = true)) {
                prefs.setActiveTripTag(trip.name.trim())
            }
            _statusMessage.value = "Trip '${trip.name.trim()}' saved"
        }
    }

    fun addTripSavings(trip: TripEntity, deltaMinor: Long) {
        if (deltaMinor == 0L) return
        viewModelScope.launch {
            repository.addTripSavings(trip.id, deltaMinor)
            _statusMessage.value = if (deltaMinor > 0) "Added to ${trip.name} savings" else "Taken from ${trip.name} savings"
        }
    }

    fun setTripSavingsGoal(trip: TripEntity, goalMinor: Long?, savedMinor: Long, byEpochDay: Long?) {
        viewModelScope.launch {
            repository.setTripSavingsGoal(trip.id, goalMinor, savedMinor, byEpochDay)
            _statusMessage.value = if (goalMinor == null) "Savings goal removed" else "Savings goal saved"
        }
    }

    fun deleteTrip(trip: TripEntity) {
        viewModelScope.launch {
            repository.deleteTrip(trip)
            if (prefs.state.value.activeTripTag.equals(trip.name, ignoreCase = true)) {
                prefs.setActiveTripTag(null)
            }
            _statusMessage.value = "Trip '${trip.name}' deleted"
        }
    }

    fun assignTransactionsToTrip(
        transactionIds: List<Long>,
        tripName: String,
        excludeFromBudget: Boolean = true,
    ) {
        viewModelScope.launch {
            repository.assignTransactionsToTrip(transactionIds, tripName, excludeFromBudget)
            _statusMessage.value = "Tagged ${transactionIds.size} entries to $tripName"
        }
    }

    fun updateTripMembers(trip: TripEntity, members: List<String>) {
        val cleanedCsv = members.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.joinToString(",")
        viewModelScope.launch {
            repository.upsertTrip(trip.copy(membersCsv = cleanedCsv), trip.name)
            _statusMessage.value = "Trip members updated"
        }
    }

    fun recordFriendEntry(
        personName: String,
        amountMinor: Long,
        currency: String,
        iPaidForThem: Boolean,
        iOweThem: Boolean = false,
        note: String = "",
    ) {
        val cleanName = personName.trim()
        if (cleanName.isEmpty() || amountMinor <= 0L) return
        viewModelScope.launch {
            if (!iPaidForThem && !iOweThem) {
                val outcome = repository.settleFriendExpenseReduction(
                    personName = cleanName,
                    amountMinor = amountMinor,
                )
                if (outcome.appliedMinor > 0L) {
                    recordSettlementUndo(UndoKind.FRIEND_SETTLEMENT, cleanName, null, currency, outcome)
                    _statusMessage.value = "Settled ${MoneyFormat.formatCompact(outcome.appliedMinor, currency)} with $cleanName"
                } else {
                    _statusMessage.value = "No unsettled friend expenses found for $cleanName"
                }
                return@launch
            }
            val accId = selectedAccountIdFlow.value ?: uiState.value.accounts.firstOrNull()?.accountId ?: 1L
            repository.addFriendEntry(
                personName = cleanName,
                amountMinor = amountMinor,
                currency = currency,
                theyOweMe = !iOweThem,
                note = note,
                dateEpochDay = LocalDate.now().toEpochDay(),
                accountId = accId,
            )
            _statusMessage.value = if (iOweThem) "Recorded you owe $cleanName" else "Recorded $cleanName owes you"
        }
    }

    private fun refreshRecurringIous() {
        _recurringIous.value = com.justtrack.app.data.local.RecurringIouStore.all(appContext)
    }

    /** Records this month's entry now and repeats it on the same day every month. */
    fun addRecurringIou(personName: String, amountMinor: Long, currency: String, theyOweMe: Boolean, note: String) {
        val cleanName = personName.trim()
        if (cleanName.isEmpty() || amountMinor <= 0L) return
        val today = LocalDate.now()
        val rule = com.justtrack.app.domain.RecurringIou(
            id = System.currentTimeMillis(),
            friend = cleanName,
            amountMinor = amountMinor,
            currency = currency,
            theyOweMe = theyOweMe,
            note = note.trim(),
            dayOfMonth = today.dayOfMonth,
            lastAddedMonth = java.time.YearMonth.from(today).toString(),
        )
        com.justtrack.app.data.local.RecurringIouStore.save(appContext, com.justtrack.app.data.local.RecurringIouStore.all(appContext) + rule)
        refreshRecurringIous()
        recordFriendEntry(cleanName, amountMinor, currency, iPaidForThem = theyOweMe, iOweThem = !theyOweMe, note = note)
    }

    /** Stops future entries; ones already added stay. */
    fun stopRecurringIou(id: Long) {
        com.justtrack.app.data.local.RecurringIouStore.save(
            appContext,
            com.justtrack.app.data.local.RecurringIouStore.all(appContext).filterNot { it.id == id },
        )
        refreshRecurringIous()
        _statusMessage.value = "Stopped. Entries already added stay."
    }

    fun settleFriendMember(
        personName: String,
        amountMinor: Long,
        currency: String,
        targetTransactionId: Long? = null,
    ) {
        if (amountMinor <= 0L) return
        viewModelScope.launch {
            val outcome = repository.settleFriendExpenseReduction(
                personName = personName,
                amountMinor = amountMinor,
                targetTransactionId = targetTransactionId,
            )
            if (outcome.appliedMinor > 0L) {
                recordSettlementUndo(UndoKind.FRIEND_SETTLEMENT, personName, null, currency, outcome)
                _statusMessage.value = "Settled ${MoneyFormat.formatCompact(outcome.appliedMinor, currency)} with $personName"
            } else {
                _statusMessage.value = "No unsettled expenses found for $personName"
            }
        }
    }

    fun undoFriendExpenseSettlement(
        personName: String,
        transactionId: Long,
    ) {
        viewModelScope.launch {
            val ok = repository.revertFriendExpenseSettlement(
                personName = personName,
                transactionId = transactionId,
            )
            if (ok) {
                _lastSettlementUndoState.value = null
                _statusMessage.value = "Restored $personName's expense"
            }
        }
    }

    fun settleTripMember(
        tripName: String,
        memberName: String,
        amountMinor: Long,
        currency: String,
        targetTransactionId: Long? = null,
    ) {
        if (amountMinor <= 0L) return
        viewModelScope.launch {
            val outcome = repository.settleTripMemberExpenseReduction(
                tripName = tripName,
                memberName = memberName,
                amountMinor = amountMinor,
                targetTransactionId = targetTransactionId,
            )
            if (outcome.appliedMinor > 0L) {
                recordSettlementUndo(UndoKind.TRIP_SETTLEMENT, memberName, tripName, currency, outcome)
                _statusMessage.value = "Settled ${MoneyFormat.formatCompact(outcome.appliedMinor, currency)} with $memberName"
            } else {
                _statusMessage.value = "No unsettled split expenses found for $memberName"
            }
        }
    }

    fun undoLastTripSettlement() {
        val pending = _lastSettlementUndoState.value ?: return
        undoAction(pending)
    }

    fun undoTripExpenseSettlement(
        tripName: String,
        memberName: String,
        transactionId: Long,
    ) {
        viewModelScope.launch {
            val ok = repository.revertTripMemberExpenseSettlement(
                tripName = tripName,
                memberName = memberName,
                transactionId = transactionId,
            )
            if (ok) {
                _lastSettlementUndoState.value = null
                _statusMessage.value = "Restored $memberName's expense in $tripName"
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearSettlementUndo() {
        _lastSettlementUndoState.value = null
    }
}

internal fun buildMonthInsights(
    allTxs: List<TransactionDetailRow>,
    bills: List<RecurringBillEntity>,
    categories: List<CategoryEntity>,
    userPrefs: UserPreferences,
    today: LocalDate,
    isPastMonth: Boolean = false,
): MonthInsightsState? {
    if (!allTxs.any { it.type == TransactionType.EXPENSE }) return null
    val categoryById = categories.associateBy { it.id }
    val todayDay = today.toEpochDay()
    val month = YearMonth.from(today)
    val monthEnd = month.atEndOfMonth()
    fun isFixed(name: String?) = com.justtrack.app.domain.SpendAnalysisHelper.isFixedCategoryName(name)

    // Same basis as the daily pace: future-dated entries and trip spend kept out of the budget are skipped.
    val expenses = allTxs
        .filter { it.type == TransactionType.EXPENSE && !it.excludeFromBudget && it.dateEpochDay <= todayDay && it.amountMinor > 0L }
        .map {
            com.justtrack.app.domain.MonthInsights.Expense(
                categoryId = it.categoryId,
                amountMinor = it.amountMinor,
                date = LocalDate.ofEpochDay(it.dateEpochDay),
                fixed = isFixed(it.categoryName),
            )
        }

    // Each bill occurrence still due this month (an overdue bill counts once).
    val upcoming = bills
        .filter { it.isActive }
        .flatMap { bill ->
            val dates = mutableListOf<LocalDate>()
            var due = bill.nextDueEpochDay
            var guard = 0
            while (due <= monthEnd.toEpochDay() && guard < 10) {
                if (due > todayDay || dates.isEmpty()) dates += LocalDate.ofEpochDay(maxOf(due, todayDay))
                due = com.justtrack.app.domain.BillingCycleHelper.advanceDueDate(due, bill.billingCycle, com.justtrack.app.domain.BillingCycleHelper.anchorDayFor(bill))
                guard++
            }
            dates.map { UpcomingBillRow(bill, it) }
        }
        .sortedBy { it.dueDate }
    val upcomingForForecast = upcoming.map { row ->
        com.justtrack.app.domain.MonthInsights.UpcomingBill(
            amountMinor = row.bill.amountMinor,
            fixed = isFixed(categoryById[row.bill.categoryId]?.name) || isFixed(row.bill.name),
        )
    }

    val insights = com.justtrack.app.domain.MonthInsights
    val forecast = insights.forecast(expenses, today, upcomingForForecast)
    val usualMonth = insights.usualMonthTotal(expenses, today)
    val notable = if (usualMonth != null && usualMonth > 0L) {
        insights.notable(insights.compareWithUsual(expenses, today), usualMonth)
            .map { CategoryUsualRow(it.categoryId?.let(categoryById::get), it.spentMinor, it.usualMinor) }
    } else {
        emptyList()
    }

    val monthStart = month.atDay(1)
    val spentThisMonthByCategory = expenses
        .filter { !it.date.isBefore(monthStart) }
        .groupBy { it.categoryId }
        .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
    val budgets = userPrefs.categoryBudgets.mapNotNull { (id, budget) ->
        val category = categoryById[id]?.takeIf { !it.isArchived } ?: return@mapNotNull null
        CategoryBudgetRow(category, budget, spentThisMonthByCategory[id] ?: 0L)
    }.sortedByDescending { it.progress }

    val budget = userPrefs.monthlyBudgetMinor
    val projectedForBudget = forecast?.let {
        if (userPrefs.excludeOutliersFromDailyAvg) it.projectedVariableMinor else it.projectedMinor
    }
    return MonthInsightsState(
        today = today,
        forecast = forecast,
        budgetMinor = budget,
        projectedForBudgetMinor = projectedForBudget,
        notable = notable,
        budgets = budgets,
        upcomingBills = upcoming,
        historyMonths = forecast?.historyMonths ?: insights.historyMonths(expenses, today).size,
        month = month,
        isPastMonth = isPastMonth,
        earliestMonth = expenses.minOfOrNull { it.date }?.let { YearMonth.from(it) }?.takeIf { it.isBefore(month) } ?: month,
    )
}

data class TripImportState(
    val file: com.justtrack.app.domain.TripShareFile,
    val choices: List<String>,
    val me: String?,
    val items: List<com.justtrack.app.domain.ImportItem>,
)

private const val MAX_TRIP_FILE_BYTES = 5 * 1024 * 1024

private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (out.size() < limit) {
        val n = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (n < 0) break
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}
