package com.justtrack.app.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.justtrack.app.ui.tickets.takeIn
import com.justtrack.app.data.importTripShareUndoable
import com.justtrack.app.data.undoTripSync
import com.justtrack.app.data.CsvImportSummary
import com.justtrack.app.CHAT_SHARE_SHORTCUT
import com.justtrack.app.ShareTargets
import com.justtrack.app.domain.SharedLinks
import com.justtrack.app.domain.inCurrency
import com.justtrack.app.domain.moneyIn
import com.justtrack.app.domain.mySpendIn
import com.justtrack.app.ui.sections.SharedItem
import com.justtrack.app.OpenChat
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.undo
import com.justtrack.app.data.importMonefyCsv
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.AppThemeStyle
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.Feature
import com.justtrack.app.ui.tickets.unlinkTrip
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RefundEntity
import com.justtrack.app.data.cardBalance
import com.justtrack.app.data.moveInvestmentMoney
import com.justtrack.app.data.startInvestment
import com.justtrack.app.data.undoInvestmentMove
import com.justtrack.app.data.settleIpo
import com.justtrack.app.data.applyDueSips
import com.justtrack.app.data.withdrawFromPlatform
import com.justtrack.app.data.reopenIpo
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
import com.justtrack.app.domain.ItemPresetMatcher
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PeriodFilter
import com.justtrack.app.domain.PeriodWindow
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.domain.isYours
import com.justtrack.app.domain.mySpendMinor
import com.justtrack.app.widget.JustTrackWidgetUpdater
import java.time.LocalDate
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinDayOfWeek
import kotlinx.datetime.toKotlinLocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.filterNotNull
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

typealias SettleUpPerson = com.justtrack.app.domain.SettleUpPerson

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
    /** Set when this income is a refund that came: saving it marks the refund received. */
    val sourceRefund: RefundEntity? = null,
    /** The side job this is a payment or a cost for. */
    val jobId: Long? = null,
    val initialEpochDay: Long? = null,
    /** Set when this was filled in from something another app shared. */
    val receipt: FromReceipt? = null,
    val requestNonce: Long = System.currentTimeMillis(),
)

/** What to say above an entry filled in from a screenshot or a message. */
data class FromReceipt(
    val note: String,
    /** The other way the amount could be read. */
    val otherAmountMinor: Long? = null,
    val warning: Boolean = false,
)

data class TrackerUiState(
    val isReady: Boolean = false,
    val period: PeriodWindow = PeriodWindow(PeriodFilter.MONTH, LocalDate.now().toKotlinLocalDate()),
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
        PeriodWindow.opening(
            saved = prefs.state.value.defaultPeriod,
            today = LocalDate.now().toKotlinLocalDate(),
            weekStart = prefs.state.value.weekStart.toKotlinDayOfWeek(),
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

    /** After a friend pays back: where did the money come in? */
    data class PaybackPrompt(
        val person: String,
        val amountMinor: Long,
        val currency: String,
        val transactionIds: List<Long>,
        /** Where it's counted now. */
        val currentAccountId: Long?,
        /** The card it was paid with, when it was; offers "paid my card directly". */
        val cardAccountId: Long?,
    )

    private val _paybackPrompt = MutableStateFlow<PaybackPrompt?>(null)
    val paybackPrompt: StateFlow<PaybackPrompt?> = _paybackPrompt

    /** A card a ride just left running low, for a "Top up" on the message. */
    var lowCardId: Long? = null
        private set

    fun forgetLowCard() { lowCardId = null }

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    private val undoJournal = UndoJournal.get(appContext)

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
            val doubles = runCatching { repository.removeTripDoubles() }.getOrDefault(0)
            if (doubles > 0) _statusMessage.value = if (doubles == 1) "Removed 1 trip bill that was here twice" else "Removed $doubles trip bills that were here twice"
            readyFlow.value = true
            JustTrackWidgetUpdater.refreshAll(appContext)
            checkAndRunWeeklyAutoBackup()
            val added = runCatching { repository.applyRecurringIous() }.getOrDefault(0)
            refreshRecurringIous()
            if (added > 0) _statusMessage.value = "Added $added monthly settle-up ${if (added == 1) "entry" else "entries"}"
            val sips = runCatching { repository.applyDueSips() }.getOrDefault(0)
            if (sips > 0) _statusMessage.value = "Put in $sips SIP ${if (sips == 1) "instalment" else "instalments"}"
            runCatching { nameMetroRides() }
        }
    }

    /**
     * Once: metro rides saved with From and To before their note followed them ("metro") get "Metro · A → B",
     * so a month's notes and searches show the route. New and edited rides get it when saved.
     */
    private suspend fun nameMetroRides() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val prefs = appContext.getSharedPreferences("metro_prefs", android.content.Context.MODE_PRIVATE)
        if (prefs.getBoolean("ride_notes_named", false)) return@withContext
        val dao = repository.db.transactionDao()
        dao.metroRidesWithStops().forEach { t ->
            val named = com.justtrack.app.ui.metro.metroRideNote(appContext, t.description, t.fromStop, t.toStop)
            if (named != t.description) dao.setDescription(t.id, named)
        }
        prefs.edit().putBoolean("ride_notes_named", true).apply()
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

    /** Every entry, read once for everything below that needs them all; null until the first read. */
    private val everyEntry: StateFlow<List<TransactionDetailRow>?> = repository.observeAllTransactions(null)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val allTransactionsForAnalysis: StateFlow<List<TransactionDetailRow>> =
        everyEntry.filterNotNull()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    private val builtTrips: StateFlow<List<TripSummary>?> = combine(
        repository.observeTrips(),
        everyEntry.filterNotNull(),
        repository.observeTripPayments(),
        prefs.state.map { it.defaultCurrency }.distinctUntilChanged(),
    ) { tripEntities, allTxs, payments, currency ->
        com.justtrack.app.domain.TripSummaries.build(tripEntities, allTxs, payments, currency)
    }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val trips: StateFlow<List<TripSummary>> = builtTrips.filterNotNull()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Whether trips have been read yet, so the page doesn't say there are none while it's still looking. */
    val tripsRead: StateFlow<Boolean> = builtTrips.map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Metro rides with both stations, newest first, for the routes and fares you usually take. */
    val metroRides: StateFlow<List<com.justtrack.app.domain.MetroHabits.Ride>> = repository.db.transactionDao().observeMetroRides()
        .map { list ->
            val zone = java.time.ZoneId.systemDefault()
            list.mapNotNull { t ->
                val f = t.fromStop ?: return@mapNotNull null
                val to = t.toStop ?: return@mapNotNull null
                com.justtrack.app.domain.MetroHabits.Ride(f, to, t.dateEpochDay, java.time.Instant.ofEpochMilli(t.createdAtMillis).atZone(zone).hour, t.amountMinor)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tripExtras: StateFlow<com.justtrack.app.data.TripExtras> = repository.observeTripExtras()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.justtrack.app.data.TripExtras())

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
            .sumOf { it.mySpendIn(userPrefs.defaultCurrency) }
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

    private val _settleArchive = MutableStateFlow(com.justtrack.app.data.local.SettleArchiveStore.all(appContext))

    val settleUpPeople: StateFlow<List<SettleUpPerson>> = combine(everyEntry.filterNotNull(), _settleArchive) { allTxs, archive ->
        com.justtrack.app.domain.SettleArchive.visible(allTxs, archive)
    }
        .flowOn(kotlinx.coroutines.Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /** Friends put away from Settle up, as they stood then. */
    val archivedFriends: StateFlow<List<SettleUpPerson>> = combine(everyEntry.filterNotNull(), _settleArchive) { allTxs, archive ->
        com.justtrack.app.domain.SettleArchive.archived(allTxs, archive)
    }
        .flowOn(kotlinx.coroutines.Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Puts [names] away from Settle up. Their entries stay; only ones added after this show again. */
    fun archiveFriends(names: List<String>) {
        if (names.isEmpty()) return
        viewModelScope.launch {
            val newest = repository.observeAllTransactions(null).first().maxOfOrNull { it.id } ?: 0L
            com.justtrack.app.data.local.SettleArchiveStore.archive(appContext, names, newest)
            _settleArchive.value = com.justtrack.app.data.local.SettleArchiveStore.all(appContext)
            _statusMessage.value = if (names.size == 1) "${names[0]} archived" else "${names.size} friends archived"
        }
    }

    fun unarchiveFriend(name: String) {
        com.justtrack.app.data.local.SettleArchiveStore.unarchive(appContext, name)
        _settleArchive.value = com.justtrack.app.data.local.SettleArchiveStore.all(appContext)
        _statusMessage.value = "$name is back in Settle up"
    }

    /** Gift pools, newest first. */
    val giftPools: StateFlow<List<com.justtrack.app.domain.GiftPool>> = everyEntry.filterNotNull()
        .map { rows ->
            rows.mapNotNull { com.justtrack.app.domain.GiftPool.fromRow(it) }
                .sortedWith(compareByDescending<com.justtrack.app.domain.GiftPool> { it.dateEpochDay }.thenByDescending { it.transactionId })
        }
        .flowOn(kotlinx.coroutines.Dispatchers.Default)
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

    val billPayments: StateFlow<List<com.justtrack.app.data.local.TransactionEntity>> = repository.observeBillPayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recurringBills: StateFlow<List<RecurringBillEntity>> = repository.observeRecurringBills()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val refunds: StateFlow<List<RefundEntity>> = repository.observeRefunds()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5_000), initialValue = emptyList())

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
            buildMonthInsights(allTxs.map { it.inCurrency(userPrefs.defaultCurrency) }, bills, categories, userPrefs, now)
        } else {
            buildMonthInsights(allTxs.map { it.inCurrency(userPrefs.defaultCurrency) }, emptyList(), categories, userPrefs, picked.atEndOfMonth(), isPastMonth = true)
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
        buildMonthInsights(allTxs.map { it.inCurrency(userPrefs.defaultCurrency) }, bills, categories, userPrefs, LocalDate.now())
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
                    tx.tripPaidBy,
                    amountStr,
                    MoneyFormat.formatPlainNumber(tx.mySpendMinor),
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
            it.dateEpochDay <= todayEpochDay && it.isYours
        }
        // What the totals are shown in: the picked account's currency, else yours.
        val shownCurrency = data.accounts.firstOrNull { it.accountId == filters.accountId }?.currency ?: data.preferences.defaultCurrency
        val upcomingScheduled = data.allTransactions
            .filter { it.dateEpochDay > todayEpochDay }
            .sortedWith(compareBy<TransactionDetailRow> { it.dateEpochDay }.thenBy { it.createdAtMillis })

        val periodIncome = visiblePeriodTxs
            .filter { tx ->
                when (tx.type) {
                    TransactionType.INCOME -> true
                    TransactionType.TRANSFER -> false // between your own accounts: not income
                    TransactionType.EXPENSE -> false
                }
            }
            .sumOf { moneyIn(it.amountMinor, it.currency, shownCurrency) }

        val periodExpense = visiblePeriodTxs
            .filter { tx ->
                when (tx.type) {
                    TransactionType.EXPENSE -> true
                    TransactionType.TRANSFER -> false // paying a card or moving money: not spend
                    TransactionType.INCOME -> false
                }
            }
            .sumOf { it.mySpendIn(shownCurrency) }

        val targetTxType = if (filters.breakdownMode == CategoryType.EXPENSE) {
            TransactionType.EXPENSE
        } else {
            TransactionType.INCOME
        }

        val amountByCategoryId = visiblePeriodTxs
            .filter { it.type == targetTxType && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, list) -> list.sumOf { it.mySpendIn(shownCurrency) } }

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
                        TransactionType.INCOME -> moneyIn(tx.amountMinor, tx.currency, shownCurrency)
                        TransactionType.EXPENSE -> -tx.mySpendIn(shownCurrency)
                        TransactionType.TRANSFER -> 0L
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
            totalAllAccountsBalanceMinor = data.accounts.sumOf { moneyIn(it.currentBalanceMinor, it.currency, data.preferences.defaultCurrency) },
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
        prefs.setDefaultPeriod(periodFlow.value.saved())
    }

    fun setCustomPeriod(startDate: LocalDate, endDate: LocalDate) {
        val s = if (startDate <= endDate) startDate else endDate
        val e = if (endDate >= startDate) endDate else startDate
        periodFlow.value = PeriodWindow(
            filter = PeriodFilter.CUSTOM,
            anchorDate = e.toKotlinLocalDate(),
            customStartDate = s.toKotlinLocalDate(),
            customEndDate = e.toKotlinLocalDate(),
            weekStart = prefs.state.value.weekStart.toKotlinDayOfWeek(),
        )
        prefs.setDefaultPeriod(periodFlow.value.saved())
    }

    fun shiftPeriod(delta: Long) {
        if (delta > 0L && !periodFlow.value.canShiftForward()) return
        periodFlow.value = periodFlow.value.shift(delta)
    }

    fun resetPeriodToToday() {
        periodFlow.value = periodFlow.value.copy(anchorDate = LocalDate.now().toKotlinLocalDate(), stickyDayOfMonth = null)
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
        jobId: Long? = null,
        accountId: Long? = null,
        /** From Home: on a day other than today, the entry starts on that day. */
        onShownDay: Boolean = false,
    ) {
        if (editing != null && com.justtrack.app.domain.AccountLedger.isCardTopUp(editing)) {
            // It's half of a card's top-up. Saved from here it would turn into a transfer to another account.
            _statusMessage.value = "Card top-ups are changed on the card, in Cards & coupons"
            return
        }
        AppLog.i("Do", "Opened an entry")
        val shownDay = periodFlow.value.takeIf { onShownDay && editing == null && it.filter == PeriodFilter.DAY }
            ?.anchorDate?.toJavaLocalDate()?.toEpochDay()
        _entryRequest.value = EntrySheetRequest(
            type = editing?.type ?: type,
            preselectedCategoryId = editing?.categoryId ?: categoryId,
            editingTransaction = editing,
            initialAmountMinor = initialAmountMinor,
            initialDescription = initialDescription,
            tripTag = tripTag,
            jobId = jobId ?: editing?.jobId,
            preselectedAccountId = accountId,
            initialEpochDay = shownDay,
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
            openTripJson(text)
        }
    }

    /** Opens a shared trip JSON payload (from a file or NFC tap) for preview. */
    fun openTripJson(text: String?): Boolean {
        val file = text?.let { com.justtrack.app.domain.TripShare.decodeOrNull(it) }
        if (file == null) {
            _statusMessage.value = "That file isn't a just.track trip"
            return false
        }
        viewModelScope.launch {
            val choices = com.justtrack.app.domain.TripShare.receiverChoices(file)
            val saved = com.justtrack.app.data.local.PaymentStore.selfName(appContext)
            val forTrip = com.justtrack.app.data.local.PaymentStore.tripSelf(appContext, file.trip.name)
            fun exact(n: String?) = n?.let { want -> choices.firstOrNull { it.equals(want, ignoreCase = true) } }
            // A name spelled a little differently ("Shreyas" / "Sreyas") is picked, but you're asked to check it.
            val near = saved?.let { want -> choices.minByOrNull { nameDistance(it, want) }?.takeIf { nameDistance(it, want) <= 2 } }
            val me = exact(forTrip) ?: exact(saved) ?: near ?: choices.singleOrNull()
            val hint = if (me != null && me == near && exact(forTrip) == null && exact(saved) == null) {
                "Picked $me, the closest to your name $saved. Change it if that's not you."
            } else null
            _pendingTripImport.value = TripImportState(file, choices, me, me?.let { repository.planTripImport(file, it) }.orEmpty(), hint, repository.sameNameOtherTrip(file), repository.unknownSender(file), newTickets(file))
        }
        return true
    }

    fun chooseTripImportSelf(name: String) {
        val state = _pendingTripImport.value ?: return
        viewModelScope.launch {
            _pendingTripImport.value = state.copy(me = name, items = repository.planTripImport(state.file, name), hint = null)
        }
    }

    private fun newTickets(file: com.justtrack.app.domain.TripShareFile): List<com.justtrack.app.domain.Ticket> {
        val mine = com.justtrack.app.ui.tickets.TicketStore.flow(appContext).value.orEmpty()
        return file.ticketList().filter { t -> com.justtrack.app.domain.Tickets.duplicateOf(t.copy(id = Long.MIN_VALUE), mine) == null }
    }

    /** Puts the chosen tickets in the wallet, on this trip, and turns Tickets on so they can be seen. */
    private suspend fun takeTickets(file: com.justtrack.app.domain.TripShareFile, ids: Set<Long>): List<com.justtrack.app.domain.Ticket> {
        val chosen = file.ticketList().filter { it.id in ids }
        if (chosen.isEmpty()) return emptyList()
        val trip = repository.tripIdFor(file)
        val added = com.justtrack.app.ui.tickets.TicketStore.takeIn(appContext, chosen) { trip }
        if (added.isNotEmpty() && !prefs.state.value.shows(Feature.TICKETS)) {
            setFeatureShown(Feature.TICKETS, true)
            // Saved while it was off, so their reminders are only set now.
            runCatching { com.justtrack.app.notifications.TicketReminders.sync(appContext) }
        }
        return added
    }

    /** Takes out tickets a sync brought, leaving any changed since. Gives back how many were left. */
    private fun giveBackTickets(came: List<com.justtrack.app.domain.Ticket>): Int {
        if (came.isEmpty()) return 0
        val store = com.justtrack.app.ui.tickets.TicketStore
        val now = store.flow(appContext).value.orEmpty()
        val same = came.toSet()
        val ids = came.map { it.id }.toSet()
        store.save(appContext, now.filterNot { it in same })
        return now.count { it.id in ids && it !in same }
    }

    fun confirmTripImport(keys: Set<Long>, ticketIds: Set<Long> = emptySet()) {
        val state = _pendingTripImport.value ?: return
        val me = state.me ?: return
        viewModelScope.launch {
            com.justtrack.app.data.local.PaymentStore.setSelfName(appContext, me)
            com.justtrack.app.data.local.PaymentStore.setTripSelf(appContext, state.file.trip.name, me)
            val (count, back) = repository.importTripShareUndoable(state.file, me, keys)
            val tickets = takeTickets(state.file, ticketIds)
            _pendingTripImport.value = null
            val ticketsSaid = if (tickets.size == 1) "1 ticket added" else "${tickets.size} tickets added"
            if (back == null) {
                if (tickets.isEmpty()) _statusMessage.value = "Nothing new in ${state.file.trip.name}"
                else undo.add("triptickets", { giveBackTickets(tickets) }) { ticketsSaid }
                return@launch
            }
            val whole = back.copy(tickets = tickets)
            rememberTripSync(whole)
            val said = (if (count == 1) "1 change made to ${back.tripName}" else "$count changes made to ${back.tripName}") +
                if (tickets.isEmpty()) "" else ", $ticketsSaid"
            undo.add("tripsync", { takeBackTripSync(whole) }) { said }
        }
    }

    private val tripSyncFile get() = java.io.File(appContext.filesDir, "last_trip_sync.json")

    /** The last sync, while it can still be taken back from the trip's menu. */
    private val _lastTripSync = MutableStateFlow<com.justtrack.app.data.TripSyncUndo?>(null)
    val lastTripSync: StateFlow<com.justtrack.app.data.TripSyncUndo?> = _lastTripSync.asStateFlow()

    init {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val kept = runCatching { com.justtrack.app.data.TripSyncUndo.decode(tripSyncFile.takeIf { it.exists() }?.readText()) }.getOrNull()
            if (kept != null && kept.atMillis > System.currentTimeMillis() - TRIP_SYNC_KEPT) _lastTripSync.compareAndSet(null, kept) else tripSyncFile.delete()
        }
    }

    private suspend fun rememberTripSync(back: com.justtrack.app.data.TripSyncUndo?) {
        _lastTripSync.value = back
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { if (back == null) tripSyncFile.delete() else tripSyncFile.writeText(back.encode()) }
        }
    }

    private suspend fun takeBackTripSync(back: com.justtrack.app.data.TripSyncUndo) {
        val left = repository.undoTripSync(back) + giveBackTickets(back.tickets)
        if (_lastTripSync.value == back) rememberTripSync(null)
        _statusMessage.value = when (left) {
            0 -> "${back.tripName} is as it was before the sync"
            1 -> "Sync undone, except 1 entry changed since"
            else -> "Sync undone, except $left entries changed since"
        }
    }

    fun undoLastTripSync() {
        val back = _lastTripSync.value ?: return
        viewModelScope.launch { runCatching { takeBackTripSync(back) }.onFailure { _statusMessage.value = "Couldn't undo that" } }
    }

    fun dismissTripImport() {
        _pendingTripImport.value = null
    }

    /** Builds the file to send for [tripName], written from [senderName]'s side. */
    /** Gives blank contents when the trip can't be built, so whoever asked can say so instead of waiting. */
    fun buildTripShare(tripName: String, senderName: String, onReady: (fileName: String, contents: String) -> Unit) {
        viewModelScope.launch {
            val file = runCatching { repository.exportTripShare(tripName, senderName) }.getOrNull()
            if (file == null) {
                onReady("", "")
                return@launch
            }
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
        val sharedClip = if (intent.action == Intent.ACTION_SEND) {
            runCatching {
                intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(appContext)?.toString()
            }.getOrNull()
        } else null
        val extraTextJoined = listOfNotNull(
            intent.getStringExtra(Intent.EXTRA_SUBJECT),
            intent.getStringExtra(Intent.EXTRA_TEXT),
            sharedClip?.takeIf { it.isNotBlank() && !it.startsWith("content://") },
        ).filter { it.isNotBlank() }.distinct().joinToString("\n")
        // Shared with "Sort it out": the words and pictures wait on the Scan page for an AI app to be picked.
        if (com.justtrack.app.ComingLater.SORT_ANYTHING && intent.component?.className?.endsWith(".SortItOut") == true && intent.action in setOf(Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE)) {
            @Suppress("DEPRECATION")
            val many = if (intent.action == Intent.ACTION_SEND_MULTIPLE) intent.getParcelableArrayListExtra<android.net.Uri>(Intent.EXTRA_STREAM).orEmpty() else listOfNotNull(stream)
            val words = if (intent.action == Intent.ACTION_SEND) extraTextJoined else intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            intent.action = null
            viewModelScope.launch {
                // Copied now: the right to read a shared picture ends with this visit.
                val kept = com.justtrack.app.ui.sections.AiPhotos.keep(appContext, many)
                if (kept.isEmpty() && words.isBlank()) _statusMessage.value = "Nothing came with that share"
                else com.justtrack.app.ui.bills.SnapTarget.take(words, kept)
            }
            return
        }
        // Shared with "Add gift card": always opens Cards & coupons pre-filled as a gift card.
        if (intent.action == Intent.ACTION_SEND && (intent.component?.className?.endsWith(".AddToCards") == true || intent.getStringExtra(Intent.EXTRA_SHORTCUT_ID) == com.justtrack.app.CARDS_SHARE_SHORTCUT)) {
            when {
                stream != null && intent.type?.startsWith("image/") == true -> {
                    viewModelScope.launch {
                        val readText = when (val result = readPicture(stream)) {
                            is com.justtrack.app.PictureText.Result.Found -> com.justtrack.app.PictureText.rows(result.lines)
                            else -> ""
                        }
                        val combined = listOf(extraTextJoined, readText).filter { it.isNotBlank() }.joinToString("\n")
                        com.justtrack.app.ui.cards.CardsTarget.incomingText = combined.ifBlank { "Gift card" }
                    }
                }
                extraTextJoined.isNotBlank() -> com.justtrack.app.ui.cards.CardsTarget.incomingText = extraTextJoined
                else -> _statusMessage.value = "Nothing came with that share"
            }
            intent.action = null
            return
        }
        // Shared with "Add to tickets": always the tickets wallet, whatever it looks like.
        if (intent.component?.className?.endsWith(".AddToOnMe") == true && intent.action == Intent.ACTION_SEND) {
            val text = listOfNotNull(
                intent.getStringExtra(Intent.EXTRA_SUBJECT)?.takeIf { s -> intent.getStringExtra(Intent.EXTRA_TEXT)?.contains(s) != true },
                intent.getStringExtra(Intent.EXTRA_TEXT),
            ).joinToString("\n").trim()
            if (text.isNotEmpty() && prefs.state.value.shows(Feature.ON_ME)) {
                com.justtrack.app.ui.onme.OnMeTarget.incoming = text
                _openPageRequest.value = Feature.ON_ME
            }
            intent.action = null
            return
        }
        // "Places" or "Watchlist" picked by name in the share menu: straight there, whatever the link looks like.
        val named = when {
            intent.action != Intent.ACTION_SEND -> null
            intent.component?.className?.endsWith(".AddToPlaces") == true -> Feature.PLACES
            intent.component?.className?.endsWith(".AddToWatchlist") == true -> Feature.WATCHLIST
            else -> null
        }
        if (named != null) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: sharedClip.orEmpty()
            if (text.isNotBlank() || extraTextJoined.isNotBlank()) {
                sharedItem = SharedItem(text.ifBlank { extraTextJoined }, intent.getStringExtra(Intent.EXTRA_SUBJECT), named)
                saveSharedTo(named)
            } else _statusMessage.value = "Nothing came with that share"
            intent.action = null
            return
        }
        if (intent.component?.className?.endsWith(".AddToTickets") == true && intent.action == Intent.ACTION_SEND) {
            val text = listOfNotNull(intent.getStringExtra(Intent.EXTRA_SUBJECT), intent.getStringExtra(Intent.EXTRA_TEXT)).filter { it.isNotBlank() }.distinct().joinToString("\n")
            when {
                stream != null -> { com.justtrack.app.ui.tickets.TicketsTarget.incomingFileText = text.ifBlank { null }; openTicketFile(stream) }
                text.isNotBlank() -> com.justtrack.app.ui.tickets.TicketsTarget.incoming = text
                else -> _statusMessage.value = "Nothing came with that share"
            }
            intent.action = null
            return
        }
        // A PDF e-ticket, shared or opened from a mail attachment.
        if (stream != null && (intent.type == "application/pdf" || stream.toString().endsWith(".pdf", true)) && prefs.state.value.shows(Feature.TICKETS)) {
            openTicketFile(stream)
            intent.action = null
            return
        }
        if (stream != null && intent.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
            openReceipt(stream)
            intent.action = null
            return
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
            // An AI's answer about places, shared back instead of copied.
            if (prefs.state.value.shows(Feature.PLACES) && com.justtrack.app.domain.PlaceAi.looksLikeAnswer(sharedText)) {
                sharedItem = SharedItem(sharedText, sharedSubject, Feature.PLACES)
                saveSharedTo(Feature.PLACES)
                intent.action = null
                return
            }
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
            val pickedSection = intent.getStringExtra(Intent.EXTRA_SHORTCUT_ID) != null
            // A shared gift card / voucher goes straight to Cards & coupons.
            if (!pickedSection && prefs.state.value.shows(Feature.CARDS) && com.justtrack.app.ui.cards.looksLikeGiftCard(extraTextJoined)) {
                com.justtrack.app.ui.cards.CardsTarget.incomingText = extraTextJoined
                intent.action = null
                return
            }
            // A booking mail or SMS goes to the tickets wallet.
            if (!pickedSection && prefs.state.value.shows(Feature.TICKETS) && com.justtrack.app.domain.Tickets.looksLikeTicket(listOfNotNull(sharedSubject, sharedText).joinToString("\n"))) {
                com.justtrack.app.ui.tickets.TicketsTarget.incoming = listOfNotNull(sharedSubject?.takeIf { !sharedText.contains(it) }, sharedText).joinToString("\n")
                intent.action = null
                return
            }
            val receipt = if (pickedSection) null else com.justtrack.app.domain.ReceiptReader.readText(sharedText, LocalDate.now().toEpochDay())
            if (receipt != null) {
                viewModelScope.launch { openReceipt(receipt, "message") }
                intent.action = null
                return
            }
            if (sharedText.isNotBlank() || !sharedSubject.isNullOrBlank()) {
                val picked = ShareTargets.sectionOf(intent.getStringExtra(Intent.EXTRA_SHORTCUT_ID))
                // A message with several things and no link is a list.
                val looksLikeList = !sharedText.contains("http") && com.justtrack.app.domain.ListParser.parse(sharedText).size > 1
                val fits = when (SharedLinks.sectionFor(sharedText)) {
                    SharedLinks.Goes.PLACES -> Feature.PLACES
                    SharedLinks.Goes.WATCHLIST -> Feature.WATCHLIST
                    null -> if (looksLikeList) Feature.LISTS else Feature.WISHLIST
                }
                val to = picked ?: fits.takeIf { prefs.state.value.shows(it) } ?: Feature.WISHLIST
                sharedItem = SharedItem(sharedText, sharedSubject, to)
                saveSharedTo(to)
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
        if (data.scheme == "justtrack" && data.host == "settle") {
            _openSettleRequest.value = SettleRequest(
                name = data.getQueryParameter("name"),
                askNow = data.getQueryParameter("ask") == "1",
            )
            intent.data = null
            return
        }
        if (data.scheme == "justtrack" && data.host == "analysis") {
            _openAnalysisRequest.value = true
            intent.data = null
            return
        }
        if (data.scheme == "justtrack" && data.host == "open") {
            _openPageRequest.value = Feature.entries.firstOrNull { it.name == data.getQueryParameter("page") && prefs.state.value.shows(it) }
            intent.data = null
            return
        }
        if (data.scheme == "justtrack" && data.host == "bills") {
            _openBillsRequest.value = true
            intent.data = null
            return
        }
        if (data.scheme == "justtrack" && data.host == "list") {
            _openListRequest.value = data.getQueryParameter("id")?.toLongOrNull()
            _openPageRequest.value = Feature.LISTS
            intent.data = null
            return
        }
        if (data.scheme == "justtrack" && data.host == "ticket") {
            // From a ticket reminder: straight to that ticket and its QR.
            data.getQueryParameter("id")?.toLongOrNull()?.takeIf { it != 0L }?.let { com.justtrack.app.ui.tickets.TicketsTarget.openId = it }
            _openPageRequest.value = Feature.TICKETS
            intent.data = null
            return
        }
        if (data.scheme == "justtrack" && data.host == "onme") {
            // From an On me reminder: straight to that promise.
            data.getQueryParameter("id")?.toLongOrNull()?.let { com.justtrack.app.ui.onme.OnMeTarget.openId = it }
            _openPageRequest.value = Feature.ON_ME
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
            val days = com.justtrack.app.domain.CatchUp.blankDays(repository.latestLoggedMillis(), today.toKotlinLocalDate()).map { it.toJavaLocalDate() }.ifEmpty { listOf(today) }
            val rows = repository.observeAllTransactions(null).first()
            _catchUp.value = CatchUpState(days = days, regulars = com.justtrack.app.domain.CatchUp.regulars(rows, today.toKotlinLocalDate()))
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

    internal var readPicture: suspend (android.net.Uri) -> com.justtrack.app.PictureText.Result = { com.justtrack.app.PictureText.read(appContext, it) }

    /** Reads a PDF ticket on the phone and opens it in the tickets wallet. */
    /** The tickets page reads it: its barcodes and QR codes first, then its words, and keeps the file. */
    private fun openTicketFile(uri: android.net.Uri) {
        com.justtrack.app.ui.tickets.TicketsTarget.incomingFile = uri
    }

    /** Reads a payment screenshot and opens an entry with what it says. */
    private fun openReceipt(uri: android.net.Uri) {
        viewModelScope.launch {
            // A ticket's barcode or QR says it's a ticket, even where the phone can't read the words.
            if (prefs.state.value.shows(Feature.TICKETS)) {
                val ticketCode = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    runCatching {
                        com.justtrack.app.PictureText.pictures(appContext, uri, 1).flatMap { com.justtrack.app.ui.tickets.TicketCodes.find(it) }
                            .any { (code, _) -> com.justtrack.app.domain.TicketReader.fromCode(code, LocalDate.now().toEpochDay())?.ticket?.kind.let { it != null && it != com.justtrack.app.domain.TicketKind.OTHER } }
                    }.getOrDefault(false)
                }
                if (ticketCode) {
                    com.justtrack.app.ui.tickets.TicketsTarget.incomingFile = uri
                    return@launch
                }
            }
            val blank = when (val result = readPicture(uri)) {
                is com.justtrack.app.PictureText.Result.Found -> {
                    // A screenshot of a ticket or booking goes to the tickets wallet, not a new expense.
                    if (prefs.state.value.shows(Feature.TICKETS)) {
                        val text = com.justtrack.app.PictureText.rows(result.lines)
                        if (com.justtrack.app.domain.Tickets.looksLikeTicket(text)) {
                            com.justtrack.app.ui.tickets.TicketsTarget.incomingFile = uri
                            return@launch
                        }
                    }
                    val receipt = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                        com.justtrack.app.domain.ReceiptReader.read(result.lines, LocalDate.now().toEpochDay(), result.picture)
                    }
                    return@launch openReceipt(receipt, "screenshot")
                }
                com.justtrack.app.PictureText.Result.NotReady ->
                    "Android is downloading its text reader, just this once. Type this one in, or share it again in a minute."
                com.justtrack.app.PictureText.Result.Unavailable -> "Reading screenshots needs Google Play services, which this phone doesn't have."
                com.justtrack.app.PictureText.Result.Unreadable -> "Couldn't open that picture."
            }
            openQuickEntry()
            _entryRequest.value = _entryRequest.value?.copy(receipt = FromReceipt(blank))
        }
    }

    private suspend fun openReceipt(receipt: com.justtrack.app.domain.Receipt, from: String) {
        if (receipt.failed) {
            _statusMessage.value = "That payment failed, so there's nothing to add"
            return
        }
        repository.ensureSeeded()
        val amount = receipt.amountMinor
        val day = receipt.epochDay ?: LocalDate.now().toEpochDay()
        val type = if (receipt.income) TransactionType.INCOME else TransactionType.EXPENSE
        val already = amount != null && receipt.person.isNotEmpty() && repository.observeAllTransactions(null).first().any {
            it.type == type && it.dateEpochDay == day && it.amountMinor + it.tripSettledMinor == amount && it.description.contains(receipt.person, ignoreCase = true)
        }
        openQuickEntry(type = type, initialAmountMinor = amount, initialDescription = receipt.description)
        _entryRequest.value = _entryRequest.value?.copy(
            initialEpochDay = day,
            receipt = FromReceipt(
                note = when {
                    amount == null -> "Couldn't find an amount in that $from."
                    already -> "You already have this one: same amount, name and day."
                    else -> "Filled in from your $from. Check it before you add it."
                },
                otherAmountMinor = receipt.otherAmountMinor,
                warning = already,
            ),
        )
    }

    private var sharedItem: SharedItem? = null
    private val _pendingShare = MutableStateFlow<SharedItem?>(null)

    /** Something shared that's about to be saved, unless it goes to the wishlist. */
    val pendingShare: StateFlow<SharedItem?> = _pendingShare.asStateFlow()

    /** Saves what was just shared to [feature] instead. */
    fun saveSharedTo(feature: Feature) {
        val item = sharedItem ?: return
        if (feature == Feature.WISHLIST) {
            _pendingShare.value = null
            _pendingSharedWishlist.value = com.justtrack.app.domain.WishlistShareParser.parse(item.text, item.subject)
        } else {
            _pendingShare.value = item.copy(to = feature)
        }
    }

    fun clearPendingShare() {
        _pendingShare.value = null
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
    /** Opens Settle up, on [name] when given; [askNow] goes straight to asking or paying them. */
    data class SettleRequest(val name: String?, val askNow: Boolean)

    private val _openSettleRequest = MutableStateFlow<SettleRequest?>(null)
    val openSettleRequest: StateFlow<SettleRequest?> = _openSettleRequest.asStateFlow()

    /** Opens Settle up at [name]. */
    fun openSettleFor(name: String) {
        _openSettleRequest.value = SettleRequest(name = name.ifBlank { null }, askNow = false)
    }

    fun clearOpenSettleRequest() {
        _openSettleRequest.value = null
    }

    private val _openListRequest = MutableStateFlow<Long?>(null)

    /** A list to open, from a reminder or the widget. Read once. */
    val openListRequest: StateFlow<Long?> = _openListRequest.asStateFlow()

    fun requestOpenList(id: Long) {
        _openListRequest.value = id
        _openPageRequest.value = Feature.LISTS
    }

    fun consumeOpenListRequest() {
        _openListRequest.value = null
    }

    private val _openPageRequest = MutableStateFlow<Feature?>(null)

    /** A section a notification wants opened. */
    val openPageRequest: StateFlow<Feature?> = _openPageRequest.asStateFlow()

    fun clearOpenPageRequest() {
        _openPageRequest.value = null
    }

    private val _openAnalysisRequest = MutableStateFlow(false)
    val openAnalysisRequest: StateFlow<Boolean> = _openAnalysisRequest.asStateFlow()

    fun clearOpenAnalysisRequest() {
        _openAnalysisRequest.value = false
    }

    private val _openBillsRequest = MutableStateFlow(false)
    val openBillsRequest: StateFlow<Boolean> = _openBillsRequest.asStateFlow()

    fun clearOpenBillsRequest() {
        _openBillsRequest.value = false
    }

    private val _openTripRequest = MutableStateFlow<String?>(null)
    val openTripRequest: StateFlow<String?> = _openTripRequest.asStateFlow()

    fun clearOpenTripRequest() {
        _openTripRequest.value = null
    }

    fun saveChat(chat: SavedChatEntity) {
        AppLog.i("Do", "Saved a chat link")
        viewModelScope.launch {
            repository.saveChat(chat) { ChatReminders.sync(appContext, it) }
            showIfHidden(Feature.CHATS)
        }
    }

    fun openedChat(id: Long) {
        viewModelScope.launch { repository.markChatOpened(id) }
    }

    fun deleteChat(chat: SavedChatEntity) {
        viewModelScope.launch {
            ChatReminders.cancel(appContext, chat.id)
            repository.deleteSavedChat(chat.id)
        }
    }

    fun saveWishlistItem(item: WishlistItemEntity) {
        viewModelScope.launch {
            repository.upsertWishlistItem(item)
            _statusMessage.value = if (showIfHidden(Feature.WISHLIST)) "Saved. Wishlist is in your menu now" else "Saved to Wishlist"
        }
    }

    /** Something shared into a section that's off would be saved where nobody looks, so the section comes on with it. */
    private fun showIfHidden(feature: Feature): Boolean {
        if (prefs.state.value.shows(feature)) return false
        setFeatureShown(feature, true)
        return true
    }

    /** Puts it on another list. Also what Undo calls, with how it was before. */
    fun moveWishlistItem(item: WishlistItemEntity, to: WishlistStatus) {
        viewModelScope.launch {
            val day = when (to) {
                WishlistStatus.WAITING -> null
                item.status -> item.resolvedAtEpochDay
                else -> LocalDate.now().toEpochDay()
            }
            repository.upsertWishlistItem(item.copy(status = to, resolvedAtEpochDay = day))
        }
    }

    fun logWishlistItem(item: WishlistItemEntity) {
        val shopping = uiState.value.activeCategories.firstOrNull { it.type == CategoryType.EXPENSE && it.name.equals("Shopping", ignoreCase = true) }?.id
        openQuickEntry(type = TransactionType.EXPENSE, categoryId = shopping, initialAmountMinor = item.priceMinor, initialDescription = item.title)
    }

    fun deleteWishlistItem(id: Long) {
        viewModelScope.launch {
            repository.deleteWishlistItem(id)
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
        cardId: Long? = null,
        via: String? = null,
        boughtForTrip: String? = null,
        fromStop: String? = null,
        toStop: String? = null,
    ) {
        AppLog.i("Do", "Saved an entry")
        val jobId = _entryRequest.value?.jobId
        val paidBill = _entryRequest.value?.sourceBill?.takeIf { existingId == null && type == TransactionType.EXPENSE }
        val cameBack = _entryRequest.value?.sourceRefund?.takeIf { existingId == null && type == TransactionType.INCOME }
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
            val card = cardId?.takeIf { type == TransactionType.EXPENSE }
            // A bank top-up is a transfer tagged with its card: editing it keeps the tag.
            if (type != TransactionType.TRANSFER) repository.db.cardDao().payWith(savedId, card)
            // The first split on a credit card turns on its friends' shares.
            val onCredit = uiState.value.accounts.any { it.accountId == accountId && it.cardId != null }
            if (com.justtrack.app.Experiments.ON && onCredit && type == TransactionType.EXPENSE && !tripSplitWith.isNullOrBlank() && tripPaidBy.isNullOrBlank() && !prefs.cardSharesDecided) {
                prefs.setShowCardShares(true)
                _statusMessage.value = "Turned on 'Friends' shares' for your cards. You can turn it off in Settings."
            }
            if (type == TransactionType.EXPENSE) repository.db.transactionDao().setVia(savedId, via)
            val stops = type == TransactionType.EXPENSE && fromStop != null && toStop != null && fromStop != toStop
            repository.db.transactionDao().setStops(savedId, fromStop.takeIf { stops }, toStop.takeIf { stops })
            repository.db.transactionDao().setBoughtForTrip(savedId, boughtForTrip?.trim()?.takeIf { it.isNotEmpty() && type == TransactionType.EXPENSE && tripTag.isNullOrBlank() })
            repository.db.sideJobDao().linkTo(savedId, jobId.takeIf { type != TransactionType.TRANSFER })
            _entryRequest.value = null
            // Bought for a friend whose money you're holding: it goes towards this, and they owe the rest.
            val used = if (existingId == null && type == TransactionType.EXPENSE && tripTag.isNullOrBlank() && tripPaidBy.isNullOrBlank() && !tripSplitWith.isNullOrBlank()) {
                repository.useHeldMoney(savedId)
            } else null
            if (used != null) {
                undoJournal.add(
                    UndoEntry(
                        id = undoJournal.newId(), kind = UndoKind.FRIEND_SETTLEMENT, createdAtMillis = System.currentTimeMillis(),
                        title = "Used money you held", amountMinor = used.appliedMinor, currency = currency,
                        personName = used.held.keys.joinToString(", "), txBefore = used.before, txAfter = used.after,
                    ),
                )
                val after = repository.db.transactionDao().findById(savedId)
                _statusMessage.value = "Saved. Used " + used.held.entries.joinToString(" and ") { (who, minor) -> "${MoneyFormat.formatCompact(minor, currency)} of $who's" } +
                    " you were holding" + (after?.tripOwedMinor?.takeIf { it > 0L }?.let { ". ${used.held.keys.singleOrNull() ?: "They"} owes ${MoneyFormat.formatCompact(it, currency)} more" } ?: ". All paid")
                return@launch
            }
            if (paidBill != null) {
                repository.linkBillPayment(savedId, paidBill.id)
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
            if (cameBack != null && repository.markRefundReceived(cameBack.id, dateEpochDay)) {
                addRefundUndo(cameBack, amountMinor, savedId)
                _statusMessage.value = "Refund for ${cameBack.title} logged"
                return@launch
            }
            val todayEpochDay = LocalDate.now().toEpochDay()
            _statusMessage.value = when {
                dateEpochDay > todayEpochDay -> {
                    val dateLabel = LocalDate.ofEpochDay(dateEpochDay)
                        .format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))
                    "Scheduled for $dateLabel — will appear on that date"
                }
                card != null && tripPaidBy == null -> afterPaying(card)
                existingId != null -> "Record updated"
                else -> "Saved"
            }
        }
    }

    /** A usual ride in one tap: saved like the last one, paid by [card], with an Undo. */
    fun logMetroRide(card: com.justtrack.app.data.local.CardEntity, from: String, to: String, fareMinor: Long) {
        AppLog.i("Do", "Logged a ride")
        viewModelScope.launch {
            val dao = repository.db.transactionDao()
            val before = dao.metroRidesWithStops().maxByOrNull { it.createdAtMillis }
            val accounts = uiState.value.accounts.filter { it.cardId == null }
            val account = before?.accountId?.takeIf { id -> accounts.any { it.accountId == id } }
                ?: uiState.value.selectedAccountId?.takeIf { id -> accounts.any { it.accountId == id } } ?: accounts.firstOrNull()?.accountId ?: 1L
            val id = repository.saveTransaction(
                accountId = account, categoryId = before?.categoryId ?: card.categoryId, type = TransactionType.EXPENSE, amountMinor = fareMinor, currency = card.currency,
                dateEpochDay = LocalDate.now().toEpochDay(),
                description = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.justtrack.app.ui.metro.metroRideNote(appContext, "Metro", from, to) },
            )
            repository.db.cardDao().payWith(id, card.id)
            dao.setVia(id, "metro")
            dao.setStops(id, from, to)
            val said = afterPaying(card.id).removePrefix("Saved. ")
            // The Undo message has the balance in it; a second one about running low would hide the Undo.
            lowCardId = null
            undo.add("ride", { repository.deleteTransaction(id) }) { n -> if (n == 1) "Ride logged. $said" else "$n rides logged. $said" }
        }
    }

    private suspend fun afterPaying(cardId: Long): String {
        val card = repository.db.cardDao().findById(cardId) ?: return "Saved"
        runCatching { com.justtrack.app.notifications.SectionNotices.cardsNow(getApplication()) }
        val held = com.justtrack.app.domain.Cards.WithBalance(card, repository.cardBalance(cardId) ?: 0L)
        val left = MoneyFormat.format(held.balanceMinor, card.currency, masked = uiState.value.preferences.privacyBlurEnabled)
        lowCardId = card.id.takeIf { held.isLow }
        return if (held.isLow) "Saved. ${card.name} is running low: $left left" else "Saved. $left left on ${card.name}"
    }

    val undo = UndoQueue()

    fun runUndo(offer: UndoQueue.Offer) {
        viewModelScope.launch { runCatching { undo.run(offer) }.onFailure { _statusMessage.value = "Couldn't undo that" } }
    }

    fun deleteTransaction(id: Long) {
        AppLog.i("Do", "Deleted an entry")
        viewModelScope.launch {
            val restore = repository.deleteTransactionUndoable(id)
            _entryRequest.value = null
            if (restore != null) undo.add("entry", restore) { n -> if (n == 1) "Entry deleted" else "$n entries deleted" }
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
        val fallback = uiState.value.accounts.firstOrNull { it.accountId != row.accountId && it.cardId == null } ?: return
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
        val anchorMonth = YearMonth.from(periodFlow.value.anchorDate.toJavaLocalDate())
        val sixMonthsAgo = anchorMonth.minusMonths(5).atDay(1)
        val txs = repository.getCategoryHistorySince(category.id, sixMonthsAgo.toEpochDay())
            .map { it.inCurrency(uiState.value.accounts.firstOrNull { a -> a.accountId == uiState.value.selectedAccountId }?.currency ?: prefs.state.value.defaultCurrency) }
        val monthFormatter = DateTimeFormatter.ofPattern("MMM")

        val points = (0..5).map { offset ->
            val ym = anchorMonth.minusMonths((5 - offset).toLong())
            val start = ym.atDay(1).toEpochDay()
            val end = ym.atEndOfMonth().toEpochDay()
            val sum = txs.filter { it.dateEpochDay in start..end }.sumOf { it.mySpendMinor }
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
                .mapValues { (_, list) -> list.sumOf { it.mySpendMinor } }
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

    val investmentMoves: StateFlow<List<com.justtrack.app.data.local.InvestmentMoveEntity>> = repository.observeInvestmentMoves()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** [accountId] is only for a new one: where the money came from, if it came from an account here. */
    fun saveInvestment(item: InvestmentEntity, accountId: Long?) {
        viewModelScope.launch {
            if (item.id == 0L) repository.startInvestment(item, accountId) else repository.upsertInvestment(item)
            _statusMessage.value = if (item.id == 0L) "${item.name} added" else "Saved"
        }
    }

    /** Holdings read off a screenshot. The new ones were paid for long ago, so no account changes. */
    fun saveHoldings(updated: List<InvestmentEntity>, added: List<InvestmentEntity>) {
        viewModelScope.launch {
            updated.forEach { repository.upsertInvestment(it) }
            added.forEach { repository.startInvestment(it, null) }
            _statusMessage.value = listOfNotNull(if (added.isEmpty()) null else "${added.size} added", if (updated.isEmpty()) null else "${updated.size} brought up to date").joinToString(", ").replaceFirstChar { it.uppercase() }.ifEmpty { "Nothing to change" }
        }
    }

    fun moveInvestmentMoney(item: InvestmentEntity, amountMinor: Long, accountId: Long?, epochDay: Long) {
        viewModelScope.launch {
            repository.moveInvestmentMoney(item.id, amountMinor, accountId, epochDay)
            _statusMessage.value = if (amountMinor > 0L) "Added to ${item.name}" else "Taken out of ${item.name}"
        }
    }

    fun settleIpo(item: InvestmentEntity, allottedMinor: Long, worthMinor: Long?) {
        viewModelScope.launch {
            repository.settleIpo(item.id, allottedMinor, worthMinor)
            _statusMessage.value = if (allottedMinor > 0L) "${item.name} allotted. Anything left over is back in your account" else "${item.name}: the blocked money is back in your account"
        }
    }

    fun withdrawFromPlatform(platform: String, amountMinor: Long, accountId: Long?, currency: String) {
        viewModelScope.launch {
            repository.withdrawFromPlatform(platform, amountMinor, accountId, currency)
            _statusMessage.value = "Withdrawal from $platform saved"
        }
    }

    fun reopenIpo(item: InvestmentEntity) {
        viewModelScope.launch {
            repository.reopenIpo(item.id)
            _statusMessage.value = "${item.name} is waiting for its result again"
        }
    }

    fun undoInvestmentMove(move: com.justtrack.app.data.local.InvestmentMoveEntity) {
        viewModelScope.launch { repository.undoInvestmentMove(move) }
    }

    fun deleteInvestment(id: Long) {
        viewModelScope.launch {
            repository.deleteInvestmentUndoable(id)?.let { restore ->
                undo.add("investment", restore) { n -> if (n == 1) "Investment deleted" else "$n investments deleted" }
            }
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
                    periodFlow.value = PeriodWindow(PeriodFilter.MONTH, latest.toKotlinLocalDate(), weekStart = prefs.state.value.weekStart.toKotlinDayOfWeek())
                }
            }
            _statusMessage.value = "Imported ${summary.importedCount} records from ${parseResult.sourceName}"
            onComplete(summary)
        }
    }

    /** The backup file's contents, encrypted with [password] when one is given. */
    suspend fun buildJsonBackup(password: String?): String {
        val json = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { repository.exportJsonBackup(com.justtrack.app.data.transfer.AppExtras.collect(appContext)) }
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
        if (password.isNullOrEmpty()) {
            _statusMessage.value = "Auto-backups are no longer locked"
        } else {
            // A locked one straight away, so there's no week's wait for the first.
            runAutoBackupNow("Backed up and locked. Older files in Downloads/JustTrack aren't; delete them if you like")
        }
    }

    private suspend fun autoBackupContents(): String {
        val json = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { repository.exportJsonBackup(com.justtrack.app.data.transfer.AppExtras.collect(appContext)) }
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
            val result = runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    repository.restoreJsonBackup(rawJson) { extras ->
                        com.justtrack.app.data.transfer.AppExtras.restore(appContext, extras)
                        prefs.reload()
                        // The restored reminder times, not the ones set before.
                        com.justtrack.app.notifications.ReminderScheduler.sync(appContext, prefs.state.value)
                    }
                }
            }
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

    /** Hiding only takes a part of the app out of sight; its reminders wait until it's back. */
    fun needsFeaturePick(): Boolean = prefs.needsFeaturePick()

    /** What's new is shown once, to people who had the app before this version. */
    fun needsWhatsNew(): Boolean = !prefs.needsFeaturePick() && prefs.whatsNewSeen < com.justtrack.app.ui.start.WHATS_NEW && runCatching {
        appContext.packageManager.getPackageInfo(appContext.packageName, 0).let { it.lastUpdateTime > it.firstInstallTime }
    }.getOrDefault(false)

    fun sawWhatsNew() { prefs.whatsNewSeen = com.justtrack.app.ui.start.WHATS_NEW }

    /** A backup restored on the first screen brought its own choice of sections with it. */
    fun keepRestoredFeatures() { prefs.featuresPicked(); sawWhatsNew() }

    fun coreFeatures(): Set<Feature> = Feature.entries.toSet() - com.justtrack.app.data.local.startingOff

    fun pickFeatures(on: Set<Feature>) { prefs.pickFeatures(on); sawWhatsNew() }

    fun setFeatureShown(feature: Feature, shown: Boolean) {
        prefs.setFeatureShown(feature, shown)
        com.justtrack.app.notifications.ReminderScheduler.sync(appContext, prefs.state.value)
        com.justtrack.app.ShareTargets.publish(appContext)
        // On me's alarms follow the switch both ways.
        if (feature == Feature.ON_ME) runCatching { com.justtrack.app.notifications.OnMeReminders.syncAll(appContext) }
        if (!shown) return
        when (feature) {
            Feature.SETTLE_UP -> com.justtrack.app.notifications.SettleUpReminders.rearmAll(appContext)
            Feature.CHATS -> viewModelScope.launch { ChatReminders.rearmAll(appContext) }
            else -> Unit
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

    /** Saves a bill. A new one already paid on [paidOnEpochDay] also logs that payment as an expense. */
    fun saveRecurringBill(bill: RecurringBillEntity, paidOnEpochDay: Long? = null) {
        viewModelScope.launch {
            if (paidOnEpochDay != null && bill.id == 0L) {
                repository.addPaidRecurringBill(bill, paidOnEpochDay)
                _statusMessage.value = "Added '${bill.name}' and logged the payment"
            } else {
                repository.upsertRecurringBill(bill)
                _statusMessage.value = "Saved '${bill.name}'"
            }
        }
    }

    fun deleteRecurringBill(id: Long, removePayments: Boolean = false) {
        viewModelScope.launch {
            repository.deleteRecurringBill(id, removePayments)
            _statusMessage.value = if (removePayments) "Removed it and its payments" else "Removed recurring entry"
        }
    }

    /** Opens the expense sheet pre-filled from [bill]; saving it logs the payment and advances the bill. */
    fun setWeekStartsOnSunday(enabled: Boolean) {
        prefs.setWeekStartsOnSunday(enabled)
        periodFlow.value = periodFlow.value.copy(weekStart = prefs.state.value.weekStart.toKotlinDayOfWeek())
        JustTrackWidgetUpdater.refreshAllAsync(appContext)
    }

    fun setKeypadCalculatorLayout(enabled: Boolean) = prefs.setKeypadCalculatorLayout(enabled)

    fun setShowMonthStrip(enabled: Boolean) = prefs.setShowMonthStrip(enabled)

    fun setViaShown(id: String, shown: Boolean) = prefs.setViaShown(id, shown)
    fun setCustomVia(group: String, name: String, add: Boolean) = prefs.setCustomVia(group, name, add)
    fun setShowCardShares(on: Boolean) = prefs.setShowCardShares(on)
    fun setEntryHints(on: Boolean) = prefs.setEntryHints(on)
    fun closeHint(kind: String) = prefs.closeHint(kind)
    fun resetHints() {
        prefs.resetHints()
        _statusMessage.value = "Hints will show again"
    }

    fun setShowBudgetRings(enabled: Boolean) = prefs.setShowBudgetRings(enabled)

    fun setCategoryBudget(categoryId: Long, amountMinor: Long) {
        prefs.setCategoryBudget(categoryId, amountMinor)
    }

    suspend fun lastViaFor(categoryId: Long): String? = repository.db.transactionDao().lastViaFor(categoryId)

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

    /** Keeps the trial in the list as cancelled, so it can be brought back if that was a slip. */
    fun cancelTrial(bill: RecurringBillEntity) {
        viewModelScope.launch {
            repository.upsertRecurringBill(bill.copy(isActive = false))
            _statusMessage.value = "Cancelled ${bill.name}"
        }
    }

    fun keepTrial(bill: RecurringBillEntity) {
        viewModelScope.launch {
            repository.upsertRecurringBill(bill.copy(isTrial = false))
            _statusMessage.value = "Keeping ${bill.name}"
        }
    }

    fun saveRefund(refund: RefundEntity) {
        viewModelScope.launch {
            repository.upsertRefund(refund)
            _statusMessage.value = "Saved '${refund.title}'"
        }
    }

    fun deleteRefund(refund: RefundEntity) {
        viewModelScope.launch {
            repository.deleteRefund(refund.id)
            _statusMessage.value = "Removed ${refund.title}"
        }
    }

    /** Opens the income sheet filled in; saving it marks the refund as received. */
    fun startRefundIncome(refund: RefundEntity) {
        val category = uiState.value.activeCategories.firstOrNull { it.type == CategoryType.INCOME && it.name.contains("refund", ignoreCase = true) }
        _entryRequest.value = EntrySheetRequest(
            type = TransactionType.INCOME,
            preselectedCategoryId = category?.id,
            initialAmountMinor = refund.amountMinor,
            initialDescription = "Refund: ${refund.title}",
            sourceRefund = refund,
        )
    }

    fun refundCameWithoutLogging(refund: RefundEntity) {
        viewModelScope.launch {
            if (!repository.markRefundReceived(refund.id, LocalDate.now().toEpochDay())) return@launch
            addRefundUndo(refund, refund.amountMinor, null)
            _statusMessage.value = "${refund.title} received"
        }
    }

    private fun addRefundUndo(refund: RefundEntity, amountMinor: Long, loggedId: Long?) {
        undoJournal.add(
            UndoEntry(
                id = undoJournal.newId(),
                kind = UndoKind.REFUND,
                createdAtMillis = System.currentTimeMillis(),
                title = refund.title,
                amountMinor = amountMinor,
                currency = refund.currency,
                refundId = refund.id,
                loggedTransactionId = loggedId,
            ),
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
            val undone = repository.undo(entry)
            _statusMessage.value = when (entry.kind) {
                UndoKind.FRIEND_SETTLEMENT, UndoKind.TRIP_SETTLEMENT ->
                    if (undone) "Undid settlement with ${entry.personName ?: entry.title}" else "Nothing to undo: those entries were changed since"
                UndoKind.BILL_PAYMENT, UndoKind.BILL_SKIP, UndoKind.REFUND -> if (undone) "Undid ${entry.title}" else "Nothing to undo"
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
            tripPaymentKey = outcome.paymentKey,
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
        viewModelScope.launch { com.justtrack.app.notifications.ReminderScheduler.showNotification(appContext) }
    }

    private suspend fun checkAndRunWeeklyAutoBackup() {
        val currentPrefs = prefs.state.value
        if (!currentPrefs.autoBackupEnabled) return
        val todayEpoch = LocalDate.now().toEpochDay()
        if (todayEpoch - currentPrefs.lastAutoBackupEpochDay < 7L) return
        // A weekly backup that quietly stopped is worse than none: say so.
        val json = runCatching { autoBackupContents() }.getOrElse { err ->
            _statusMessage.value = "This week's backup didn't run: ${err.localizedMessage ?: "Error"}"
            return
        }
        com.justtrack.app.data.transfer.AutoBackupManager.writeBackupToDownloads(appContext, json)
            .onSuccess { prefs.setLastAutoBackupEpochDay(todayEpoch) }
            .onFailure { err -> _statusMessage.value = "This week's backup didn't run: ${err.localizedMessage ?: "Error"}" }
    }

    fun runAutoBackupNow() = runAutoBackupNow(null)

    private fun runAutoBackupNow(said: String?) {
        viewModelScope.launch {
            val json = runCatching { autoBackupContents() }.getOrElse { err ->
                _statusMessage.value = "Auto-backup failed: ${err.localizedMessage ?: "Error"}"
                return@launch
            }
            com.justtrack.app.data.transfer.AutoBackupManager.writeBackupToDownloads(appContext, json)
                .onSuccess { path ->
                    prefs.setLastAutoBackupEpochDay(LocalDate.now().toEpochDay())
                    _statusMessage.value = said ?: "Saved to $path"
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
        cover: String? = null,
    ) {
        viewModelScope.launch {
            repository.upsertTrip(trip, previousName)
            repository.updateTripExtras { extras ->
                // A new trip with an archived one's name is that trip, wanted again.
                extras.withCover(trip.name, cover).let { if (previousName == null) it.withArchived(trip.name, false) else it }
            }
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

    /** Puts a trip away with everything in it. */
    fun archiveTrip(trip: TripEntity) {
        viewModelScope.launch {
            repository.updateTripExtras { it.withArchived(trip.name, true) }
            val wasActive = prefs.state.value.activeTripTag.equals(trip.name, ignoreCase = true)
            if (wasActive) prefs.setActiveTripTag(null)
            undo.add("trip", {
                repository.updateTripExtras { it.withArchived(trip.name, false) }
                if (wasActive) prefs.setActiveTripTag(trip.name)
            }) { n -> if (n == 1) "${trip.name} moved to the archive" else "$n trips moved to the archive" }
        }
    }

    fun restoreTrip(trip: TripEntity) {
        viewModelScope.launch {
            repository.updateTripExtras { it.withArchived(trip.name, false) }
            _statusMessage.value = "${trip.name} is back"
        }
    }

    /** For good, from the archive only. */
    fun deleteTrip(trip: TripEntity) {
        viewModelScope.launch {
            repository.deleteTrip(trip)
            com.justtrack.app.ui.tickets.TicketStore.unlinkTrip(appContext, trip.id)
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
        accountId: Long? = null,
        /** The day it happened, when that isn't today. */
        day: Long? = null,
        /** The app it was ordered on, like "amazon". */
        via: String? = null,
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
            val accId = accountId ?: selectedAccountIdFlow.value ?: uiState.value.accounts.firstOrNull()?.accountId ?: 1L
            val id = repository.addFriendEntry(
                personName = cleanName,
                amountMinor = amountMinor,
                currency = currency,
                theyOweMe = !iOweThem,
                note = note,
                dateEpochDay = LocalDate.now().toEpochDay().let { today -> day?.coerceAtMost(today) ?: today },
                accountId = accId,
            )
            if (via != null) repository.db.transactionDao().setVia(id, via)
            _statusMessage.value = when {
                iOweThem -> "Recorded you owe $cleanName"
                else -> "Recorded $cleanName owes you ${MoneyFormat.formatCompact(amountMinor, currency)}"
            }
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
                askWherePaybackCame(personName, outcome.appliedMinor, currency, outcome.postSettlementSnapshots)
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

    /**
     * Puts what [person] paid back on [settled] into an account. With one ordinary account there's
     * nothing to ask. Otherwise it asks the first time for each friend, then uses that account and
     * says so, with a way to change it.
     */
    private suspend fun askWherePaybackCame(person: String, amountMinor: Long, currency: String, settled: List<com.justtrack.app.data.local.TransactionEntity>) {
        if (!com.justtrack.app.Experiments.ON || settled.isEmpty() || amountMinor <= 0L) return
        val accounts = uiState.value.accounts
        val ordinary = accounts.filter { it.cardId == null }
        val card = settled.firstNotNullOfOrNull { tx -> accounts.firstOrNull { it.accountId == tx.accountId && it.cardId != null }?.accountId }
        val ids = settled.map { it.id }
        val dao = repository.db.transactionDao()
        if (ordinary.size <= 1) {
            ordinary.firstOrNull()?.let { dao.setPaybackAccount(ids, it.accountId) }
            repository.notifyChanged()
            return
        }
        val remembered = prefs.paybackAccountFor(person)?.takeIf { id -> ordinary.any { it.accountId == id } }
        if (remembered == null) {
            val current = settled.first().paybackAccountId ?: settled.first().accountId.takeIf { card == null } ?: ordinary.first().accountId
            _paybackPrompt.value = PaybackPrompt(person, amountMinor, currency, ids, current, card)
            return
        }
        dao.setPaybackAccount(ids, remembered)
        repository.notifyChanged()
        _paybackChangeable.value = PaybackPrompt(person, amountMinor, currency, ids, remembered, card)
        val name = ordinary.first { it.accountId == remembered }.name
        _statusMessage.value = "${MoneyFormat.formatCompact(amountMinor, currency)} from $person → $name"
    }

    /** The last payback put in a remembered account, while its "Change" can still be tapped. */
    private val _paybackChangeable = MutableStateFlow<PaybackPrompt?>(null)
    val paybackChangeable: StateFlow<PaybackPrompt?> = _paybackChangeable

    fun changeLastPayback() {
        _paybackPrompt.value = _paybackChangeable.value
        _paybackChangeable.value = null
    }

    fun forgetPaybackChange() {
        _paybackChangeable.value = null
    }

    /** Where friends' paybacks on one expense came in, from a card's sheet. */
    fun changePaybackFor(row: com.justtrack.app.data.local.TransactionDetailRow) {
        if (row.tripSettledMinor <= 0L) return
        val card = uiState.value.accounts.firstOrNull { it.accountId == row.accountId && it.cardId != null }?.accountId
        val who = row.tripSplitWith?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        _paybackPrompt.value = PaybackPrompt(
            person = who.joinToString(", ").ifEmpty { "friends" },
            amountMinor = row.tripSettledMinor,
            currency = row.currency,
            transactionIds = listOf(row.id),
            currentAccountId = row.paybackAccountId ?: uiState.value.accounts.firstOrNull { it.cardId == null }?.accountId,
            cardAccountId = card,
        )
    }

    /** The answer to [paybackPrompt]: [accountId] is where it came in (the card: they paid the card). */
    fun setPaybackAccount(accountId: Long) {
        val prompt = _paybackPrompt.value ?: return
        _paybackPrompt.value = null
        viewModelScope.launch {
            repository.db.transactionDao().setPaybackAccount(prompt.transactionIds, accountId)
            repository.notifyChanged()
            if (accountId != prompt.cardAccountId && !prompt.person.contains(",")) prefs.rememberPaybackAccount(prompt.person, accountId)
            val name = uiState.value.accounts.firstOrNull { it.accountId == accountId }?.name ?: "it"
            _statusMessage.value = if (accountId == prompt.cardAccountId) "${prompt.person} paid your card" else "Added to $name"
        }
    }

    /**
     * Money back on an expense: it comes off that expense, so spend and the account both go back.
     * [fromTracker] is the waited-for refund it settles, if any.
     */
    fun refundExpense(expenseId: Long, amountMinor: Long, fromTracker: RefundEntity? = null) {
        viewModelScope.launch {
            val change = repository.refundExpense(expenseId, amountMinor) ?: return@launch
            if (fromTracker != null) repository.markRefundReceived(fromTracker.id, LocalDate.now().toEpochDay())
            undoJournal.add(
                UndoEntry(
                    id = undoJournal.newId(),
                    kind = UndoKind.REFUND,
                    createdAtMillis = System.currentTimeMillis(),
                    title = "Refund: " + (fromTracker?.title ?: "expense"),
                    amountMinor = change.appliedMinor,
                    currency = change.currency,
                    refundId = fromTracker?.id,
                    txBefore = change.before,
                    txAfter = change.after,
                    createdTxIds = change.createdIds,
                ),
            )
            _statusMessage.value = "Refunded ${MoneyFormat.formatCompact(change.appliedMinor, change.currency)}" + heldSaid(change.held, change.currency)
        }
    }

    /** " · Ravi's ₹1,000 is kept for him in Settle up", when a refund left friends' money with you. */
    private fun heldSaid(held: Map<String, Long>, currency: String): String =
        if (held.isEmpty()) "" else ". " + held.entries.joinToString(" and ") { (who, minor) -> "$who's ${MoneyFormat.formatCompact(minor, currency)}" } +
            " stays theirs: it goes to the next thing you buy for them, or give it back in Settle up"

    /** You paid [person] back from [accountId]: clears what you owe without adding spend. */
    fun payFriendBack(person: String, amountMinor: Long, currency: String, accountId: Long? = null, note: String = "") {
        val name = person.trim()
        if (name.isEmpty() || amountMinor <= 0L) return
        viewModelScope.launch {
            val acc = accountId ?: selectedAccountIdFlow.value ?: uiState.value.accounts.firstOrNull { it.cardId == null }?.accountId ?: 1L
            val change = repository.payFriendBack(name, amountMinor, acc, LocalDate.now().toEpochDay(), note.ifBlank { "Paid back $name" })
            val entry = UndoEntry(
                id = undoJournal.newId(),
                kind = UndoKind.FRIEND_SETTLEMENT,
                createdAtMillis = System.currentTimeMillis(),
                title = "Paid back $name",
                amountMinor = amountMinor,
                currency = currency,
                personName = name,
                txBefore = change.before,
                txAfter = change.after,
                createdTxIds = change.createdIds,
            )
            undoJournal.add(entry)
            _lastSettlementUndoState.value = entry.id
            _statusMessage.value = if (change.appliedMinor > 0L) "Paid back ${MoneyFormat.formatCompact(change.appliedMinor, currency)} to $name" else "Recorded $name owes you"
        }
    }

    fun dismissPaybackPrompt() {
        _paybackPrompt.value = null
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
                currency = currency,
            )
            if (outcome.appliedMinor > 0L) {
                recordSettlementUndo(UndoKind.TRIP_SETTLEMENT, memberName, tripName, currency, outcome)
                _statusMessage.value = "Settled ${MoneyFormat.formatCompact(outcome.appliedMinor, currency)} with $memberName"
                askWherePaybackCame(memberName, outcome.appliedMinor, currency, outcome.postSettlementSnapshots)
            } else {
                _statusMessage.value = "No unsettled split expenses found for $memberName"
            }
        }
    }

    /** [from] paid [to] on a trip; an empty name is you. */
    fun recordTripPayment(tripName: String, from: String, to: String, amountMinor: Long, currency: String) {
        viewModelScope.launch {
            val outcome = repository.recordTripPayment(tripName, from, to, amountMinor, currency)
            if (outcome.appliedMinor <= 0L) return@launch
            val who = listOf(from, to).filter { it.isNotBlank() }.joinToString(" and ")
            recordSettlementUndo(UndoKind.TRIP_SETTLEMENT, who, tripName, currency, outcome)
            _statusMessage.value = "Marked ${MoneyFormat.formatCompact(outcome.appliedMinor, currency)} as paid"
            if (to.isBlank() && from.isNotBlank()) askWherePaybackCame(from, outcome.appliedMinor, currency, outcome.postSettlementSnapshots)
        }
    }

    /** A bill between anyone on the trip, or several at once from a group chat. One Undo takes them all back. */
    fun saveTripBills(tripName: String, bills: List<com.justtrack.app.domain.TripBills.Bill>, gave: List<com.justtrack.app.domain.TripBills.Gave>, newPeople: List<String> = emptyList(), accountId: Long? = null) {
        viewModelScope.launch {
            val saved = runCatching { repository.saveTripBills(tripName, bills, gave, newPeople, accountId) }.getOrNull()
            if (saved == null || saved.isEmpty) {
                _statusMessage.value = "Couldn't save that"
                return@launch
            }
            val n = bills.size + gave.size
            val said = if (n > 1) "$n added to $tripName" else gave.firstOrNull()?.let { g ->
                if (g.from.equals(g.to, ignoreCase = true)) "${g.from.ifEmpty { "Your" }.let { if (it == "Your") it else "$it's" }} trip cash ${MoneyFormat.formatCompact(g.amountMinor, g.currency)}"
                else "${g.from.ifEmpty { "You" }} gave ${g.to.ifEmpty { "you" }} ${MoneyFormat.formatCompact(g.amountMinor, g.currency)}"
            } ?: "${bills.first().note.ifBlank { "Bill" }} added to $tripName"
            undo.add("tripbill", { repository.removeTripBills(saved) }) { said }
        }
    }

    fun renameTripMember(trip: TripEntity, from: String, to: String) {
        val now = to.trim().replace(Regex("[,;=]"), " ").trim()
        if (now.isEmpty() || now == from.trim()) return
        viewModelScope.launch {
            repository.renameTripMember(trip.name, from, now)
            _statusMessage.value = "$from is now $now on ${trip.name}"
        }
    }

    fun setTripBillCash(tripName: String, key: Long, fromCash: Boolean) {
        viewModelScope.launch { repository.setTripBillCash(tripName, key, fromCash) }
    }

    fun removeTripPayment(key: Long) {
        viewModelScope.launch {
            if (repository.deleteTripPayment(key)) _statusMessage.value = "Payment removed"
        }
    }

    fun removeTripMemberSettlements(tripName: String, memberName: String) {
        viewModelScope.launch {
            if (repository.revertTripMemberSettlements(tripName, memberName)) {
                _lastSettlementUndoState.value = null
                _statusMessage.value = "Payment removed"
            }
        }
    }

    fun setTripThroughYou(tripName: String, on: Boolean) {
        viewModelScope.launch { repository.updateTripExtras { it.withThroughYou(tripName, on) } }
    }

    fun setTripMemberLeft(tripName: String, memberName: String, gone: Boolean) {
        viewModelScope.launch { repository.updateTripExtras { it.withLeft(tripName, memberName, gone) } }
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
        .filter { it.type == TransactionType.EXPENSE && !it.excludeFromBudget && it.dateEpochDay <= todayDay && it.mySpendMinor > 0L }
        .map {
            com.justtrack.app.domain.MonthInsights.Expense(
                categoryId = it.categoryId,
                amountMinor = it.mySpendMinor,
                date = com.justtrack.app.domain.dateOfEpochDay(it.dateEpochDay),
                fixed = isFixed(it.categoryName),
            )
        }

    // Each bill occurrence still due this month (an overdue bill counts once).
    val upcoming = bills
        .filter { it.isActive && !it.isTrial }
        .flatMap { bill ->
            val dates = mutableListOf<LocalDate>()
            var due = bill.nextDueEpochDay
            var guard = 0
            while (due <= monthEnd.toEpochDay() && guard < 10) {
                if (due > todayDay || dates.isEmpty()) dates += LocalDate.ofEpochDay(maxOf(due, todayDay))
                due = com.justtrack.app.domain.BillingCycleHelper.nextAfter(bill, due)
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
    val forecast = insights.forecast(expenses, today.toKotlinLocalDate(), upcomingForForecast)
    val usualMonth = insights.usualMonthTotal(expenses, today.toKotlinLocalDate())
    val notable = if (usualMonth != null && usualMonth > 0L) {
        insights.notable(insights.compareWithUsual(expenses, today.toKotlinLocalDate()), usualMonth)
            .map { CategoryUsualRow(it.categoryId?.let(categoryById::get), it.spentMinor, it.usualMinor) }
    } else {
        emptyList()
    }

    val monthStart = month.atDay(1)
    val spentThisMonthByCategory = expenses
        .filter { !it.date.toJavaLocalDate().isBefore(monthStart) }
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
        historyMonths = forecast?.historyMonths ?: insights.historyMonths(expenses, today.toKotlinLocalDate()).size,
        month = month,
        isPastMonth = isPastMonth,
        earliestMonth = expenses.minOfOrNull { it.date }?.let { YearMonth.from(it.toJavaLocalDate()) }?.takeIf { it.isBefore(month) } ?: month,
    )
}

data class TripImportState(
    val file: com.justtrack.app.domain.TripShareFile,
    val choices: List<String>,
    val me: String?,
    val items: List<com.justtrack.app.domain.ImportItem>,
    val hint: String? = null,
    /** A trip here by this name that shares no bills with the one sent. */
    val sameNameOnly: String? = null,
    /** You have this trip, but nobody in it by the sender's name. */
    val unknownSender: Boolean = false,
    /** Tickets sent along that aren't in the wallet yet. */
    val tickets: List<com.justtrack.app.domain.Ticket> = emptyList(),
)

/** A sync can be taken back for a week. */
private const val TRIP_SYNC_KEPT = 7 * 86_400_000L

private fun nameDistance(a: String, b: String): Int {
    val x = a.trim().lowercase(); val y = b.trim().lowercase()
    var prev = IntArray(y.length + 1) { it }
    for (i in 1..x.length) {
        val cur = IntArray(y.length + 1); cur[0] = i
        for (j in 1..y.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (x[i - 1] == y[j - 1]) 0 else 1)
        prev = cur
    }
    return prev[y.length]
}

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
