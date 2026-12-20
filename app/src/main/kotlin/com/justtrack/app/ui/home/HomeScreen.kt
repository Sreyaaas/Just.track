package com.justtrack.app.ui.home

import com.justtrack.app.ui.components.pullDownToClose
import com.justtrack.app.data.local.HomeBackdropStyle
import com.justtrack.app.ui.components.LocalWindowLayout
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import com.justtrack.app.onThisBuild
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.animate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.justtrack.app.data.local.Feature
import com.justtrack.app.ui.icon
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.MainLayoutStyle
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.CreditDesign
import com.justtrack.app.ui.cards.CreditPicture
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PeriodFilter
import com.justtrack.app.domain.mySpendMinor
import com.justtrack.app.ui.CategorySlice
import com.justtrack.app.ui.DayTransactionGroup
import com.justtrack.app.ui.MonthlyPaceState
import com.justtrack.app.ui.TrackerUiState
import com.justtrack.app.ui.components.HomeBackdrop
import com.justtrack.app.ui.components.HomeDecor
import com.justtrack.app.ui.components.LocalHomeDecor
import com.justtrack.app.ui.components.RadialDonutDashboard
import com.justtrack.app.ui.ledger.GlobalSearchSheet
import com.justtrack.app.ui.ledger.TransactionsLedgerList
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import com.justtrack.app.ui.theme.LocalHapticsEnabled
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import com.justtrack.app.ui.theme.rememberJustTrackHaptics
import java.time.Instant
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toKotlinDayOfWeek
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toKotlinLocalDateTime
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    uiState: TrackerUiState,
    monthlyPace: MonthlyPaceState?,
    monthInsights: com.justtrack.app.ui.MonthInsightsState?,
    sheetInsights: com.justtrack.app.ui.MonthInsightsState? = monthInsights,
    onShowInsightsMonth: (java.time.YearMonth?) -> Unit = {},
    onSetCategoryBudget: (Long, Long) -> Unit,
    globalSearchQuery: String,
    globalSearchResults: List<TransactionDetailRow>,
    onGlobalSearchQueryChange: (String) -> Unit,
    onSelectAccount: (Long?) -> Unit,
    onOpenHistory: (Long?) -> Unit = {},
    onOpenFeatures: () -> Unit = {},
    onSelectPeriodFilter: (PeriodFilter) -> Unit,
    onSelectCustomPeriod: (LocalDate, LocalDate) -> Unit,
    onShiftPeriod: (Long) -> Unit,
    onResetPeriodToday: () -> Unit,
    onToggleBreakdownMode: () -> Unit,
    onCategoryTap: (CategoryEntity) -> Unit,
    onCategoryFilterToggle: (Long?) -> Unit,
    onClearCategoryFilter: () -> Unit,
    onOpenCategoryInsights: (CategoryEntity) -> Unit,
    onOpenQuickEntry: (TransactionType, Long?) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenTrips: () -> Unit,
    onOpenInvestments: () -> Unit,
    onOpenWishlist: () -> Unit,
    onOpenCard: (Long) -> Unit = {},
    onOpenSavedChats: () -> Unit,
    /** The sections that only need opening. */
    onOpenSection: (Feature) -> Unit = {},
    onOpenSettleUp: () -> Unit,
    onOpenSubscriptions: () -> Unit = {},
    dueSubscriptionsCount: Int = 0,
    onOpenSettings: () -> Unit,
    onTogglePrivacyBlur: (Boolean) -> Unit,
    pinnedLists: List<com.justtrack.app.ui.todo.PinnedList> = emptyList(),
    /** Promises due today or late, from On me; 0 hides the chip. */
    onMeDue: Int = 0,
    /** Refunds on their way and replacements coming. */
    ordersStrip: (@Composable () -> Unit)? = null,
    /** IPOs whose result day has come and that haven't been marked yet. */
    dueIpos: List<com.justtrack.app.data.local.InvestmentEntity> = emptyList(),
    onIpoNotAllotted: (com.justtrack.app.data.local.InvestmentEntity) -> Unit = {},
) {
    val trackerColors = LocalTrackerColors.current
    val animationsEnabled = LocalAnimationsEnabled.current
    val privacyBlur = LocalPrivacyBlur.current
    val haptics = rememberJustTrackHaptics()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var showLedgerView by rememberSaveable { mutableStateOf(false) }

    val ledgerSheet = com.justtrack.app.ui.components.rememberPullSheet()
    LaunchedEffect(showLedgerView) {
        if (showLedgerView) com.justtrack.app.diagnostics.AppLog.i("Do", "Opened the list of entries")
    }
    val windowLayout = LocalWindowLayout.current
    var showGlobalSearch by remember { mutableStateOf(false) }
    var showCustomDatePicker by remember { mutableStateOf(false) }
    var showScheduledDialog by remember { mutableStateOf(false) }
    var showMonthInsights by remember { mutableStateOf(false) }
    var expandedPieCategory by remember(uiState.period, uiState.breakdownMode) { mutableStateOf<CategoryEntity?>(null) }
    var isDroplistFullScreen by remember(expandedPieCategory) { mutableStateOf(false) }
    var droplistRoomPx by remember { mutableFloatStateOf(0f) }
    var swipeSettleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var crossedThresholdHaptic by remember { mutableStateOf(false) }

    val selectedAccount = uiState.accounts.firstOrNull { it.accountId == uiState.selectedAccountId }
    val activeCurrency = selectedAccount?.currency ?: uiState.preferences.defaultCurrency

    val activeFilterCategory = uiState.allCategories.firstOrNull { it.id == uiState.selectedCategoryFilterId }
    val categoriesForRing = remember(uiState.activeCategories, uiState.breakdownMode) {
        uiState.activeCategories.filter { it.type == uiState.breakdownMode }
    }
    val received = uiState.breakdownMode == CategoryType.INCOME
    var listEverything by remember(uiState.breakdownMode) { mutableStateOf(false) }
    // The list follows the chart: what went out, or what came in.
    val listed = remember(uiState.transactions, uiState.selectedAccountId, received, listEverything) {
        if (listEverything) uiState.transactions else uiState.transactions.filter { it.cameIn(uiState.selectedAccountId) == received }
    }
    val listedDays = remember(uiState.dayGroups, uiState.selectedAccountId, received, listEverything) {
        if (listEverything) uiState.dayGroups else uiState.dayGroups.mapNotNull { day ->
            val kept = day.transactions.filter { it.cameIn(uiState.selectedAccountId) == received }
            if (kept.isEmpty()) return@mapNotNull null
            // Moving money between your own accounts (paying a card) is not spend or income.
            val moved = kept.filter { it.type != TransactionType.TRANSFER }.sumOf { it.mySpendMinor }
            day.copy(netMinor = if (received) moved else -moved, transactions = kept)
        }
    }
    // Category budgets are monthly, so their rings show only on a month's spending.
    val budgetProgress = remember(uiState.chartSlices, uiState.preferences.categoryBudgetsCsv, uiState.preferences.showBudgetRings, uiState.period.filter, uiState.breakdownMode) {
        if (!uiState.preferences.showBudgetRings || uiState.period.filter != PeriodFilter.MONTH || uiState.breakdownMode != CategoryType.EXPENSE) {
            emptyMap()
        } else {
            val spent = uiState.chartSlices.associate { it.category.id to it.amountMinor }
            uiState.preferences.categoryBudgets.mapValues { (id, budget) -> (spent[id] ?: 0L).toFloat() / budget }
        }
    }

    if (showMonthInsights) {
        MonthInsightsSheet(
            insights = sheetInsights,
            onShowMonth = onShowInsightsMonth,
            pace = monthlyPace,
            expenseCategories = uiState.activeCategories.filter { it.type == CategoryType.EXPENSE },
            currency = activeCurrency,
            onSetCategoryBudget = onSetCategoryBudget,
            onOpenCategory = { cat ->
                showMonthInsights = false
                onOpenCategoryInsights(cat)
            },
            onOpenSettings = {
                showMonthInsights = false
                onOpenSettings()
            },
            onDismiss = {
                showMonthInsights = false
                onShowInsightsMonth(null)
            },
        )
    }

    if (showScheduledDialog) {
        val dateFmt = remember { DateTimeFormatter.ofPattern("dd MMM") }
        AlertDialog(
            onDismissRequest = { showScheduledDialog = false },
            title = { Text("Scheduled Entries (${uiState.upcomingScheduled.size})") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = "Future-dated entries stay here and will appear automatically on their date.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    uiState.upcomingScheduled.forEach { tx ->
                        val dateLabel = LocalDate.ofEpochDay(tx.dateEpochDay).format(dateFmt)
                        val title = tx.description.takeIf { it.isNotBlank() }
                            ?: tx.categoryName
                            ?: tx.type.name.lowercase().replaceFirstChar { it.uppercase() }
                        Surface(
                            onClick = {
                                showScheduledDialog = false
                                onEditTransaction(tx)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "$dateLabel • ${tx.accountName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                com.justtrack.app.ui.components.ViaBadge(tx.via)
                                Text(
                                    text = MoneyFormat.format(tx.mySpendMinor, tx.currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (tx.type == TransactionType.INCOME) trackerColors.income else trackerColors.expense,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showScheduledDialog = false }) { Text("Done") }
            },
        )
    }

    if (showCustomDatePicker) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = uiState.period.startDate.toJavaLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            initialSelectedEndDateMillis = uiState.period.endDate.toJavaLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showCustomDatePicker = false },
            confirmButton = {
                TextButton(
                    enabled = rangeState.selectedStartDateMillis != null && rangeState.selectedEndDateMillis != null,
                    onClick = {
                        val sMillis = rangeState.selectedStartDateMillis ?: return@TextButton
                        val eMillis = rangeState.selectedEndDateMillis ?: sMillis
                        val s = Instant.ofEpochMilli(sMillis).atZone(ZoneOffset.UTC).toLocalDate()
                        val e = Instant.ofEpochMilli(eMillis).atZone(ZoneOffset.UTC).toLocalDate()
                        onSelectCustomPeriod(s, e)
                        showCustomDatePicker = false
                    },
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DateRangePicker(
                state = rangeState,
                modifier = Modifier.heightIn(max = 460.dp),
            )
        }
    }

    if (showGlobalSearch) {
        GlobalSearchSheet(
            query = globalSearchQuery,
            results = globalSearchResults,
            currency = activeCurrency,
            onQueryChange = onGlobalSearchQueryChange,
            onDismiss = { showGlobalSearch = false },
            onTransactionClick = onEditTransaction,
        )
    }

    BackHandler(enabled = showGlobalSearch || isDroplistFullScreen || expandedPieCategory != null || showLedgerView) {
        when {
            showGlobalSearch -> showGlobalSearch = false
            isDroplistFullScreen -> isDroplistFullScreen = false
            expandedPieCategory != null -> expandedPieCategory = null
            showLedgerView -> showLedgerView = false
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(292.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = "just.track",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Offline expense tracker",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    NavigationDrawerItem(
                        label = { Text("Hide amounts") },
                        selected = false,
                        onClick = {
                            haptics.tick()
                            onTogglePrivacyBlur(!privacyBlur)
                        },
                        icon = {
                            Icon(
                                if (privacyBlur) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                            )
                        },
                        badge = {
                            Switch(
                                checked = privacyBlur,
                                onCheckedChange = {
                                    haptics.tick()
                                    onTogglePrivacyBlur(it)
                                },
                            )
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Text(
                        text = "INTERVAL",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                    )
                    val intervalItems = listOf(
                        PeriodFilter.DAY to Icons.Rounded.CalendarToday,
                        PeriodFilter.WEEK to Icons.Rounded.CalendarViewWeek,
                        PeriodFilter.MONTH to Icons.Rounded.CalendarMonth,
                        PeriodFilter.YEAR to Icons.Rounded.DateRange,
                        PeriodFilter.ALL to Icons.Rounded.Timelapse,
                        PeriodFilter.CUSTOM to Icons.Rounded.DateRange,
                    )
                    // One row of chips: a single selected state (the old header pill + selected child
                    // pill stacked two highlighted bars on top of each other).
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 2.dp),
                    ) {
                        intervalItems.forEach { (filter, icon) ->
                            val isSelected = uiState.period.filter == filter
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    if (filter == PeriodFilter.CUSTOM) {
                                        showCustomDatePicker = true
                                    } else {
                                        onSelectPeriodFilter(filter)
                                    }
                                },
                                leadingIcon = if (isSelected) {
                                    { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else {
                                    null
                                },
                                label = { Text(if (filter == PeriodFilter.CUSTOM) "Custom" else filter.label) },
                            )
                        }
                    }

                    val creditCards = uiState.accounts.filter { it.cardId != null }
                    if (uiState.preferences.multiAccountAndTransferEnabled || creditCards.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                        val drawerContext = androidx.compose.ui.platform.LocalContext.current
                        val drawerPrefs = remember { drawerContext.getSharedPreferences("just_track_drawer", android.content.Context.MODE_PRIVATE) }
                        var accountsExpanded by remember { mutableStateOf(drawerPrefs.getBoolean("accounts_expanded", true)) }
                        val chevronTurn by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (accountsExpanded) 0f else -90f,
                            label = "accountsChevron",
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    accountsExpanded = !accountsExpanded
                                    drawerPrefs.edit().putBoolean("accounts_expanded", accountsExpanded).apply()
                                }
                                .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        ) {
                            Text(
                                text = "ACCOUNTS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (!accountsExpanded) {
                                Text(
                                    text = MoneyFormat.formatCompact(uiState.totalAllAccountsBalanceMinor, uiState.preferences.defaultCurrency, masked = privacyBlur),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 6.dp),
                                )
                            }
                            Icon(
                                Icons.Rounded.ExpandMore,
                                contentDescription = if (accountsExpanded) "Hide accounts" else "Show accounts",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = chevronTurn },
                            )
                        }
                        androidx.compose.animation.AnimatedVisibility(visible = accountsExpanded) {
                        Column {
                        val balanceStyle = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        )
                        @Composable
                        fun balanceText(minor: Long, currencyCode: String) {
                            Text(
                                text = MoneyFormat.formatCompact(minor, currencyCode, masked = privacyBlur),
                                style = balanceStyle,
                                color = if (minor < 0L && !privacyBlur) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        NavigationDrawerItem(
                            label = { Text("All accounts") },
                            selected = uiState.selectedAccountId == null,
                            onClick = {
                                scope.launch { drawerState.close() }
                                onSelectAccount(null)
                            },
                            icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
                            badge = { balanceText(uiState.totalAllAccountsBalanceMinor, uiState.preferences.defaultCurrency) },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                        (uiState.accounts - creditCards.toSet()).forEach { acc ->
                            NavigationDrawerItem(
                                label = { Text(acc.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = uiState.selectedAccountId == acc.accountId,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    onSelectAccount(acc.accountId)
                                },
                                icon = { Icon(CategoryIconCatalog.iconFor(acc.iconKey), contentDescription = null) },
                                badge = { balanceText(acc.currentBalanceMinor, acc.currency) },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                            )
                        }
                        // Credit cards open on their own page, where they're also added.
                        creditCards.forEach { acc ->
                            NavigationDrawerItem(
                                label = { Text(acc.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = uiState.selectedAccountId == acc.accountId,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    if (uiState.preferences.shows(Feature.CARDS)) onOpenCard(acc.cardId!!) else onSelectAccount(acc.accountId)
                                },
                                icon = {
                                    CreditPicture(
                                        CreditDesign.fromName(acc.name),
                                        Modifier.size(width = 24.dp, height = 16.dp).clip(RoundedCornerShape(3.dp)),
                                    )
                                },
                                badge = { balanceText(acc.currentBalanceMinor, acc.currency) },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                            )
                        }
                        NavigationDrawerItem(
                            label = { Text("Account history") },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                onOpenHistory(uiState.selectedAccountId)
                            },
                            icon = { Icon(Icons.Rounded.ReceiptLong, contentDescription = null) },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                        if (uiState.accounts.size >= 2) {
                            NavigationDrawerItem(
                                label = { Text("Transfer") },
                                selected = false,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    onOpenQuickEntry(TransactionType.TRANSFER, null)
                                },
                                icon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                            )
                        }
                        }
                        }
                    }

                    @Composable
                    fun heading(t: String) {
                        Text(
                            text = t,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 28.dp, end = 24.dp, top = 12.dp, bottom = 4.dp),
                        )
                    }
                    @Composable
                    fun page(feature: Feature) {
                        if (!uiState.preferences.shows(feature)) return
                        val activeTrip = uiState.preferences.currentTrip
                        NavigationDrawerItem(
                            label = {
                                Text(
                                    when {
                                        feature == Feature.TRIPS && activeTrip != null -> "Trips ($activeTrip)"
                                        else -> feature.title
                                    },
                                )
                            },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                when (feature) {
                                    Feature.TRIPS -> onOpenTrips()
                                    Feature.INVESTMENTS -> onOpenInvestments()
                                    Feature.WISHLIST -> onOpenWishlist()
                                    Feature.CHATS -> onOpenSavedChats()
                                    Feature.SETTLE_UP -> onOpenSettleUp()
                                    Feature.BILLS -> onOpenSubscriptions()
                                    else -> onOpenSection(feature)
                                }
                            },
                            icon = { Icon(feature.icon, contentDescription = null) },
                            badge = if (feature.beta) {
                                { Text("BETA", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary) }
                            } else if (feature == Feature.BILLS && dueSubscriptionsCount > 0) {
                                {
                                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                                        Text(
                                            text = "$dueSubscriptionsCount",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            } else null,
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                    }
                    // Your own order for the trackers: "Arrange" shows grips to drag them by.
                    val menuContext = androidx.compose.ui.platform.LocalContext.current
                    val menuPrefs = remember { menuContext.getSharedPreferences("just_track_drawer", android.content.Context.MODE_PRIVATE) }
                    var menuOrder by remember { mutableStateOf(menuPrefs.getString("menu_order", "").orEmpty().split(',').filter { it.isNotBlank() }) }
                    var arranging by remember { mutableStateOf(false) }
                    val order = Feature.inMenu.sortedBy { f -> menuOrder.indexOf(f.name).let { if (it < 0) Int.MAX_VALUE else it } }
                    if (order.any { uiState.preferences.shows(it) }) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(end = 12.dp)) {
                            Box(Modifier.weight(1f)) { heading("TRACKERS") }
                            androidx.compose.material3.TextButton(onClick = { haptics.tick(); arranging = !arranging }) {
                                Text(if (arranging) "Done" else "Arrange")
                            }
                        }
                        androidx.compose.animation.AnimatedContent(
                            targetState = arranging,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                            label = "arrange",
                        ) { editing ->
                            if (editing) {
                                com.justtrack.app.ui.components.ReorderableColumn(
                                    items = order.filter { uiState.preferences.shows(it) },
                                    keyOf = { it.name },
                                    onPickUp = { haptics.tick() },
                                    onOrder = { now ->
                                        val names = now.map { it.name }
                                        menuOrder = names + order.map { it.name }.filterNot { it in names }
                                        menuPrefs.edit().putString("menu_order", menuOrder.joinToString(",")).apply()
                                    },
                                ) { f, handle, lifted ->
                                    Surface(
                                        shape = RoundedCornerShape(28.dp),
                                        color = if (lifted) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp).height(48.dp)) {
                                            Icon(f.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(Modifier.width(12.dp))
                                            Text(f.title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                            com.justtrack.app.ui.components.DragGrip(handle)
                                        }
                                    }
                                }
                            } else {
                                Column { order.forEach { page(it) } }
                            }
                        }
                    }
                    if (Feature.entries.any { it != Feature.TRENDS && it.onThisBuild && !uiState.preferences.shows(it) }) {
                        NavigationDrawerItem(
                            label = { Text("More features") },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                onOpenFeatures()
                            },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    NavigationDrawerItem(
                        label = { Text("Settings") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenSettings()
                        },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                    val drawerContext = androidx.compose.ui.platform.LocalContext.current
                    val installedVersion = remember(drawerContext) {
                        runCatching {
                            drawerContext.packageManager.getPackageInfo(drawerContext.packageName, 0).versionName
                        }.getOrNull()?.takeIf { it.isNotBlank() }
                    }
                    if (com.justtrack.app.Experiments.ON) {
                        NavigationDrawerItem(
                            label = { Text("Scan a bill") },
                            badge = { Text("BETA", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary) },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                com.justtrack.app.ui.bills.BillScanTarget.open = true
                            },
                            icon = { Icon(Icons.Rounded.ReceiptLong, contentDescription = null) },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                    }
                    NavigationDrawerItem(
                        label = { Text("Check for updates") },
                        badge = {
                            installedVersion?.let {
                                Text(
                                    text = "v${it.removePrefix("v")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            val intent = android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://github.com/Sreyaaas/Just.track/releases/latest"),
                            )
                            runCatching { drawerContext.startActivity(intent) }.onFailure {
                                android.widget.Toast.makeText(drawerContext, "No browser found", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        icon = { Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                }
            }
        },
    ) {
        // Add expense, the spent pill, transfer and add income: a bottom bar or a side column.
        val homeActions: @Composable () -> Unit = {
                        Surface(
                            onClick = {
                                haptics.click()
                                onOpenQuickEntry(TransactionType.EXPENSE, null)
                            },
                            shape = CircleShape,
                            color = trackerColors.expenseContainer,
                            modifier = Modifier
                                .size(62.dp)
                                .border(2.5.dp, trackerColors.expense, CircleShape),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Remove,
                                    contentDescription = "Add Expense",
                                    tint = trackerColors.expense,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                haptics.tick()
                                showLedgerView = !showLedgerView
                            },
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            // Pull up from here to bring the list up with the finger; down to put it away.
                            modifier = Modifier.draggable(
                                orientation = Orientation.Vertical,
                                state = rememberDraggableState { delta ->
                                    ledgerSheet.pullFromOutside(delta, showLedgerView) { haptics.tick(); showLedgerView = true }
                                },
                                onDragStopped = { velocity ->
                                    ledgerSheet.releaseFromOutside(velocity, showLedgerView) { showLedgerView = false }
                                },
                            ),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = if (received) {
                                        "Received ${MoneyFormat.formatCompact(uiState.periodIncomeMinor, activeCurrency, masked = privacyBlur)}"
                                    } else {
                                        "Spent ${MoneyFormat.formatCompact(uiState.periodExpenseMinor, activeCurrency, masked = privacyBlur)}"
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = if (showLedgerView) {
                                        "Chart View"
                                    } else {
                                        "${listed.size} records"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f),
                                )
                            }
                        }

                        if (uiState.preferences.multiAccountAndTransferEnabled && uiState.accounts.size >= 2) {
                            Surface(
                                onClick = {
                                    haptics.click()
                                    onOpenQuickEntry(TransactionType.TRANSFER, null)
                                },
                                shape = CircleShape,
                                color = trackerColors.transfer.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .size(46.dp)
                                    .border(1.5.dp, trackerColors.transfer, CircleShape),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.SwapHoriz,
                                        contentDescription = "Transfer",
                                        tint = trackerColors.transfer,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = {
                                haptics.click()
                                onOpenQuickEntry(TransactionType.INCOME, null)
                            },
                            shape = CircleShape,
                            color = trackerColors.incomeContainer,
                            modifier = Modifier
                                .size(62.dp)
                                .border(2.5.dp, trackerColors.income, CircleShape),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "Add Income",
                                    tint = trackerColors.income,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
        }

        // The page's backdrop runs behind the bars too, so it has no edges; the bars go see-through over it.
        val pageDecor = HomeDecor(
            style = uiState.preferences.homeBackdropStyle,
            intensity = uiState.preferences.homeBackdropIntensity.factor,
            motion = uiState.preferences.homeBackdropMotion && animationsEnabled,
        )
        val decorated = pageDecor.style != HomeBackdropStyle.PLAIN
        val pageAccents = remember(uiState.chartSlices) { uiState.chartSlices.take(3).map { Color(it.category.colorHex) } }
        val barColor = if (decorated) Color.Transparent else MaterialTheme.colorScheme.surface
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val backdropAlpha by androidx.compose.animation.core.animateFloatAsState(if (showLedgerView) 0f else 1f, tween(260), label = "backdrop")
        if (decorated) HomeBackdrop(decor = pageDecor, accents = pageAccents, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = backdropAlpha })
        Scaffold(
            containerColor = if (decorated) Color.Transparent else MaterialTheme.colorScheme.background,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(barColor)
                        .statusBarsPadding(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    ) {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (uiState.period.filter == PeriodFilter.CUSTOM) {
                                        showCustomDatePicker = true
                                    } else {
                                        onResetPeriodToday()
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = uiState.period.formattedTitle(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val activeTrip = uiState.preferences.currentTrip
                            if (activeTrip != null) {
                                Text(
                                    text = "Trip Mode: $activeTrip",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                )
                            } else if (selectedAccount != null) {
                                Text(
                                    text = selectedAccount.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                )
                            }
                        }

                        if (uiState.upcomingScheduled.isNotEmpty()) {
                            Surface(
                                onClick = { showScheduledDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Schedule,
                                        contentDescription = "Scheduled",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "${uiState.upcomingScheduled.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }

                        IconButton(onClick = { showGlobalSearch = true }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search transactions")
                        }
                        IconButton(onClick = onOpenAnalytics) {
                            Icon(Icons.Rounded.BarChart, contentDescription = "Spend Analysis")
                        }
                        IconButton(onClick = { showLedgerView = !showLedgerView }) {
                            Icon(
                                imageVector = if (showLedgerView) {
                                    Icons.Rounded.PieChart
                                } else {
                                    Icons.AutoMirrored.Rounded.FormatListBulleted
                                },
                                contentDescription = if (showLedgerView) "Chart View" else "Transactions List",
                            )
                        }
                    }

                    if (uiState.preferences.showMonthStrip && !windowLayout.twoPane) MonthStrip(
                        pace = monthlyPace,
                        insights = monthInsights,
                        currency = activeCurrency,
                        onClick = { showMonthInsights = true },
                    )
                    com.justtrack.app.ui.todo.PinnedListsStrip(pinnedLists) { onOpenSection(Feature.LISTS) }
                    if (onMeDue > 0) androidx.compose.material3.AssistChip(
                        onClick = { onOpenSection(Feature.ON_ME) },
                        label = { androidx.compose.material3.Text(if (onMeDue == 1) "1 thing on you today" else "$onMeDue things on you today") },
                        leadingIcon = { androidx.compose.material3.Icon(com.justtrack.app.ui.onMeIcon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    )
                    ordersStrip?.invoke()
                    com.justtrack.app.ui.investments.IpoResultCards(dueIpos, onGotIt = { onOpenSection(Feature.INVESTMENTS) }, onNotAllotted = onIpoNotAllotted)
                }
            },
            bottomBar = {
                // A phone on its side gets the buttons in a column at the side instead.
                if (!windowLayout.isShort) {
                    Surface(color = barColor) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .wrapContentWidth(Alignment.CenterHorizontally)
                                .widthIn(max = 560.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                        ) {
                            homeActions()
                        }
                    }
                }
            },
        ) { scaffoldPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(scaffoldPadding)) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            // Two panes: a little room above and below so the icons around the chart aren't cut off.
            val innerPadding = if (windowLayout.twoPane) PaddingValues(vertical = 12.dp) else PaddingValues(0.dp)
            val canSwipePeriod = uiState.period.filter != PeriodFilter.ALL &&
                uiState.period.filter != PeriodFilter.CUSTOM
            val canGoFuture = uiState.period.canShiftForward()
            // Thresholds were raw pixels (90px), so swiping felt hair-trigger on high-density phones
            // and sluggish on low-density ones. Use dp so every device behaves the same.
            val swipeDensity = LocalDensity.current
            val swipeThresholdPx = with(swipeDensity) { 64.dp.toPx() }
            val swipeMaxPx = with(swipeDensity) { 150.dp.toPx() }
            val swipeFlingVelocity = with(swipeDensity) { 900.dp.toPx() }
            var swipeWidthPx by remember { mutableFloatStateOf(0f) }
            val latestPeriod by rememberUpdatedState(uiState.period)
            val draggableState = rememberDraggableState { delta ->
                if (canSwipePeriod) {
                    // 1:1 with the finger; resistance only where there is nothing to swipe to (future).
                    val resisted = if (!canGoFuture && dragOffsetPx + delta < 0f) delta * 0.25f else delta
                    val minDrag = if (canGoFuture) -swipeMaxPx * 2f else -swipeThresholdPx * 0.5f
                    val next = (dragOffsetPx + resisted).coerceIn(minDrag, swipeMaxPx * 2f)
                    dragOffsetPx = next
                    if (!crossedThresholdHaptic && (next > swipeThresholdPx || (canGoFuture && next < -swipeThresholdPx))) {
                        crossedThresholdHaptic = true
                        haptics.tick()
                    }
                }
            }
            val swipeModifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .onSizeChanged { swipeWidthPx = it.width.toFloat() }
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = canSwipePeriod,
                    state = draggableState,
                    onDragStarted = {
                        // A new touch takes over from any running settle animation without a jump.
                        swipeSettleJob?.cancel()
                        crossedThresholdHaptic = false
                    },
                    onDragStopped = { velocity ->
                        val finalDrag = dragOffsetPx
                        crossedThresholdHaptic = false
                        val goBack = canSwipePeriod &&
                            (finalDrag > swipeThresholdPx || (velocity > swipeFlingVelocity && finalDrag > 0f))
                        val goForward = canSwipePeriod && canGoFuture &&
                            (finalDrag < -swipeThresholdPx || (velocity < -swipeFlingVelocity && finalDrag < 0f))
                        swipeSettleJob = scope.launch {
                            if (!animationsEnabled) {
                                dragOffsetPx = 0f
                                if (goBack) onShiftPeriod(-1L) else if (goForward) onShiftPeriod(1L)
                                return@launch
                            }
                            if (goBack || goForward) {
                                val sign = if (goBack) 1f else -1f
                                val width = swipeWidthPx.takeIf { it > 0f } ?: (swipeMaxPx * 3f)
                                val exitTarget = sign * width * 0.6f
                                // Keep the finger's momentum: duration comes from the remaining distance.
                                val speed = maxOf(abs(velocity), with(swipeDensity) { 1800.dp.toPx() })
                                val remaining = abs(exitTarget - finalDrag)
                                val durationMs = (remaining / speed * 1000f).toInt().coerceIn(70, 180)
                                animate(
                                    initialValue = finalDrag,
                                    targetValue = exitTarget,
                                    animationSpec = tween(durationMs, easing = LinearEasing),
                                ) { value, _ -> dragOffsetPx = value }
                                val before = latestPeriod
                                onShiftPeriod(if (goBack) -1L else 1L)
                                // Wait (briefly) for the new period's data so the page slides in already filled.
                                withTimeoutOrNull(220L) {
                                    snapshotFlow { latestPeriod }.first { it != before }
                                }
                                dragOffsetPx = -sign * width * 0.35f
                                animate(
                                    initialValue = dragOffsetPx,
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMediumLow),
                                ) { value, _ -> dragOffsetPx = value }
                            } else if (finalDrag != 0f) {
                                animate(
                                    initialValue = finalDrag,
                                    targetValue = 0f,
                                    initialVelocity = velocity,
                                    animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                                ) { value, _ -> dragOffsetPx = value }
                            }
                        }
                    },
                )

            val homeDecor = HomeDecor(
                style = uiState.preferences.homeBackdropStyle,
                intensity = uiState.preferences.homeBackdropIntensity.factor,
                motion = uiState.preferences.homeBackdropMotion && animationsEnabled,
            )
            val decorAccents = remember(uiState.chartSlices) {
                uiState.chartSlices.take(3).map { Color(it.category.colorHex) }
            }

            CompositionLocalProvider(LocalHomeDecor provides homeDecor) {
            Box(
                modifier = swipeModifier.graphicsLayer {
                    val dx = dragOffsetPx
                    if (dx != 0f) {
                        translationX = dx
                        val w = if (swipeWidthPx > 0f) swipeWidthPx else swipeMaxPx * 3f
                        alpha = 1f - 0.55f * (abs(dx) / w).coerceIn(0f, 1f)
                    }
                },
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // The Spent pill flips between the chart and the list: the list rises in, the chart fades back.
                    androidx.compose.animation.AnimatedContent(
                        targetState = showLedgerView,
                        transitionSpec = {
                            if (targetState && ledgerSheet.risingByHand) {
                                // Pulled up from the Spent pill: it's already rising with the finger.
                                androidx.compose.animation.EnterTransition.None togetherWith fadeOut(tween(220))
                            } else if (targetState) {
                                (androidx.compose.animation.slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 8 } + fadeIn(tween(220))) togetherWith
                                    fadeOut(tween(140))
                            } else {
                                (fadeIn(tween(240)) + androidx.compose.animation.scaleIn(tween(280, easing = FastOutSlowInEasing), initialScale = 0.96f)) togetherWith
                                    (androidx.compose.animation.slideOutVertically(tween(220)) { it / 8 } + fadeOut(tween(180)))
                            }
                        },
                        label = "ledger",
                        modifier = Modifier.fillMaxSize().onSizeChanged { ledgerSheet.height = it.height.toFloat() },
                    ) { ledgerShown ->
                    if (ledgerShown) {
                        TransactionsLedgerList(
                            transactions = listed,
                            dayGroups = listedDays,
                            mode = if (listEverything) null else uiState.breakdownMode,
                            onMode = { mode ->
                                haptics.tick()
                                listEverything = mode == null
                                if (mode != null && mode != uiState.breakdownMode) onToggleBreakdownMode()
                            },
                            allCategories = uiState.allCategories,
                            activeFilterCategory = activeFilterCategory,
                            currency = activeCurrency,
                            defaultByDay = uiState.preferences.defaultLedgerByDay,
                            periodTitle = uiState.period.formattedTitle(),
                            canShiftPeriod = uiState.period.filter != PeriodFilter.ALL &&
                                uiState.period.filter != PeriodFilter.CUSTOM,
                            canShiftForward = uiState.period.canShiftForward(),
                            onShiftPeriod = { step ->
                                haptics.tick()
                                onShiftPeriod(step)
                            },
                            onBackToChart = { showLedgerView = false },
                            onClearCategoryFilter = onClearCategoryFilter,
                            onTransactionClick = onEditTransaction,
                            onOpenCategoryInsights = onOpenCategoryInsights,
                            showTrends = uiState.preferences.shows(Feature.TRENDS),
                            // Pull it down from the top to go back to the chart.
                            modifier = Modifier.fillMaxSize().pullDownToClose(ledgerSheet) { haptics.tick(); showLedgerView = false },
                        )
                    } else {
                        when (uiState.preferences.mainLayoutStyle) {
                            MainLayoutStyle.DONUT_RING -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .onSizeChanged { droplistRoomPx = it.height.toFloat() }
                                        .padding(horizontal = 8.dp),
                                ) {
                                    AnimatedVisibility(
                                        visible = !isDroplistFullScreen,
                                        enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                                        exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
                                        modifier = Modifier.weight(if (isDroplistFullScreen) 0.001f else 1f, fill = !isDroplistFullScreen),
                                    ) {
                                        RadialDonutDashboard(
                                            budgetProgress = budgetProgress,
                                            slices = uiState.chartSlices,
                                            allCategoriesForMode = categoriesForRing,
                                            breakdownMode = uiState.breakdownMode,
                                            periodIncomeMinor = uiState.periodIncomeMinor,
                                            periodExpenseMinor = uiState.periodExpenseMinor,
                                            currency = activeCurrency,
                                            activeFilterCategoryId = uiState.selectedCategoryFilterId,
                                            selectedSliceCategoryId = expandedPieCategory?.id,
                                            ringSlotCount = uiState.preferences.chartRingSlots,
                                            showRingPercentages = uiState.preferences.showRingPercentages,
                                            onCenterClick = onToggleBreakdownMode,
                                            onCategoryTap = onCategoryTap,
                                            onSliceTap = { cat ->
                                                haptics.tick()
                                                expandedPieCategory = cat
                                            },
                                            onOpenCategoryTransactions = { cat ->
                                                haptics.tick()
                                                expandedPieCategory = cat
                                            },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = expandedPieCategory != null && !windowLayout.twoPane,
                                        enter = expandVertically(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMediumLow,
                                            ),
                                        ) + fadeIn(tween(180)),
                                        exit = shrinkVertically(tween(160)) + fadeOut(tween(140)),
                                        modifier = if (isDroplistFullScreen) Modifier.weight(1f) else Modifier,
                                    ) {
                                        expandedPieCategory?.let { cat ->
                                            val catTxs = remember(uiState.transactions, cat.id) {
                                                uiState.transactions.filter { it.categoryId == cat.id }
                                            }
                                            val slicePct = uiState.chartSlices.firstOrNull { it.category.id == cat.id }?.percentage ?: 0f
                                            PieCategoryDroplistCard(
                                                category = cat,
                                                percentage = slicePct,
                                                transactions = catTxs,
                                                currency = activeCurrency,
                                                privacyBlur = privacyBlur,
                                                isFullScreen = isDroplistFullScreen,
                                                onSetFullScreen = { full ->
                                                    haptics.tick()
                                                    isDroplistFullScreen = full
                                                },
                                                onClose = {
                                                    isDroplistFullScreen = false
                                                    expandedPieCategory = null
                                                },
                                                onAddExpense = {
                                                    val txType = if (cat.type == CategoryType.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
                                                    onOpenQuickEntry(txType, cat.id)
                                                },
                                                onEditTransaction = onEditTransaction,
                                                roomPx = droplistRoomPx,
                                            )
                                        }
                                    }

                                    // Comes back gently as the panel closes, rather than popping in.
                                    AnimatedVisibility(
                                        visible = !windowLayout.twoPane && expandedPieCategory == null && uiState.preferences.showBottomCategoryStrip && uiState.chartSlices.isNotEmpty(),
                                        enter = expandVertically(tween(220, delayMillis = 60)) + fadeIn(tween(200, delayMillis = 80)),
                                        exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(bottom = 8.dp, start = 8.dp, end = 8.dp),
                                        ) {
                                            uiState.chartSlices.forEach { slice ->
                                                val sliceColor = Color(slice.category.colorHex)
                                                Surface(
                                                    onClick = {
                                                        haptics.tick()
                                                        expandedPieCategory = slice.category
                                                    },
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    ) {
                                                        Icon(
                                                            CategoryIconCatalog.iconFor(slice.category.iconKey),
                                                            contentDescription = null,
                                                            tint = sliceColor,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                        Spacer(Modifier.width(5.dp))
                                                        Text(
                                                            text = "${slice.category.name} ${(slice.percentage * 100f).roundToInt()}%",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            MainLayoutStyle.PIE_PLUS_RECENT -> {
                                HomePiePlusRecentView(
                                    slices = uiState.chartSlices,
                                    allCategoriesForMode = categoriesForRing,
                                    transactions = uiState.transactions,
                                    breakdownMode = uiState.breakdownMode,
                                    periodIncomeMinor = uiState.periodIncomeMinor,
                                    periodExpenseMinor = uiState.periodExpenseMinor,
                                    currency = activeCurrency,
                                    privacyBlur = privacyBlur,
                                    ringSlotCount = uiState.preferences.chartRingSlots,
                                    showRingPercentages = uiState.preferences.showRingPercentages,
                                    budgetProgress = budgetProgress,
                                    onCenterClick = onToggleBreakdownMode,
                                    onCategoryTap = onCategoryTap,
                                    onEditTransaction = onEditTransaction,
                                    onOpenAllLedger = { showLedgerView = true },
                                )
                            }
                            MainLayoutStyle.CATEGORY_BARS -> {
                                HomeCategoryBarsView(
                                    slices = uiState.chartSlices,
                                    transactions = uiState.transactions,
                                    breakdownMode = uiState.breakdownMode,
                                    periodIncomeMinor = uiState.periodIncomeMinor,
                                    periodExpenseMinor = uiState.periodExpenseMinor,
                                    currency = activeCurrency,
                                    privacyBlur = privacyBlur,
                                    onToggleMode = onToggleBreakdownMode,
                                    onQuickAdd = { cat ->
                                        val txType = if (cat.type == CategoryType.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
                                        onOpenQuickEntry(txType, cat.id)
                                    },
                                    onEditTransaction = onEditTransaction,
                                )
                            }
                            MainLayoutStyle.MINIMAL_CARDS -> {
                                HomeMinimalCardsView(
                                    slices = uiState.chartSlices,
                                    transactions = uiState.transactions,
                                    periodIncomeMinor = uiState.periodIncomeMinor,
                                    periodExpenseMinor = uiState.periodExpenseMinor,
                                    currency = activeCurrency,
                                    privacyBlur = privacyBlur,
                                    onOpenCategoryInsights = onOpenCategoryInsights,
                                    onEditTransaction = onEditTransaction,
                                    onOpenAllLedger = { showLedgerView = true },
                                )
                            }
                            MainLayoutStyle.DAILY_TIMELINE -> {
                                HomeDailyTimelineView(
                                    slices = uiState.chartSlices,
                                    dayGroups = uiState.dayGroups,
                                    currency = activeCurrency,
                                    privacyBlur = privacyBlur,
                                    onCategoryTap = onCategoryTap,
                                    onEditTransaction = onEditTransaction,
                                )
                            }
                        }
                    }
                    }
                }
            }
            }
            }
            if (windowLayout.twoPane) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .width(windowLayout.sidePaneWidthDp.dp)
                        .fillMaxHeight()
                        .padding(end = 12.dp, top = 4.dp, bottom = 8.dp),
                ) {
                    if (uiState.preferences.showMonthStrip) {
                        MonthStrip(
                            pace = monthlyPace,
                            insights = monthInsights,
                            currency = activeCurrency,
                            onClick = { showMonthInsights = true },
                        )
                    }
                    val paneCategory = expandedPieCategory
                    if (paneCategory != null && !showLedgerView) {
                        val paneTxs = remember(uiState.transactions, paneCategory.id) {
                            uiState.transactions.filter { it.categoryId == paneCategory.id }
                        }
                        val panePct = uiState.chartSlices.firstOrNull { it.category.id == paneCategory.id }?.percentage ?: 0f
                        Box(modifier = Modifier.weight(1f)) {
                            PieCategoryDroplistCard(
                                category = paneCategory,
                                percentage = panePct,
                                transactions = paneTxs,
                                currency = activeCurrency,
                                privacyBlur = privacyBlur,
                                isFullScreen = true,
                                onSetFullScreen = { full -> if (!full) expandedPieCategory = null },
                                onClose = { expandedPieCategory = null },
                                onAddExpense = {
                                    val txType = if (paneCategory.type == CategoryType.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
                                    onOpenQuickEntry(txType, paneCategory.id)
                                },
                                onEditTransaction = onEditTransaction,
                            )
                        }
                    } else {
                        SideCategoryList(
                            slices = uiState.chartSlices,
                            breakdownMode = uiState.breakdownMode,
                            currency = activeCurrency,
                            privacyBlur = privacyBlur,
                            selectedCategoryId = expandedPieCategory?.id,
                            onCategoryClick = { cat ->
                                haptics.tick()
                                if (showLedgerView || uiState.preferences.mainLayoutStyle != MainLayoutStyle.DONUT_RING) {
                                    onOpenCategoryInsights(cat)
                                } else {
                                    expandedPieCategory = cat
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (windowLayout.isShort) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                ) {
                    homeActions()
                }
            }
            }
        }
        }
    }
}

@Composable
private fun PieCategoryDroplistCard(
    category: CategoryEntity,
    percentage: Float,
    transactions: List<TransactionDetailRow>,
    currency: String,
    privacyBlur: Boolean,
    isFullScreen: Boolean,
    onSetFullScreen: (Boolean) -> Unit,
    onClose: () -> Unit,
    onAddExpense: () -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
    /** The height it can grow to, in px; 0 when it can't grow (it's already a pane of its own). */
    roomPx: Float = 0f,
) {
    val trackerColors = LocalTrackerColors.current
    val catColor = Color(category.colorHex)
    val totalMinor = remember(transactions) { transactions.sumOf { it.mySpendMinor } }
    val dayFmt = remember { DateTimeFormatter.ofPattern("dd MMM") }
    val amountColor = if (category.type == CategoryType.INCOME) trackerColors.income else trackerColors.expense
    // Like a real sheet: it follows the finger. Up grows it towards full height, down shrinks it back or,
    // from its small size, slides it away. Let go and it settles where the drag and its speed point.
    val density = LocalDensity.current
    val sheetScope = rememberCoroutineScope()
    var naturalPx by remember { mutableFloatStateOf(0f) }
    var measuredPx by remember { mutableFloatStateOf(0f) }
    var heightPx by remember { mutableStateOf<Float?>(null) } // set while it follows the finger or settles
    var offsetPx by remember { mutableFloatStateOf(0f) }
    var pull by remember { mutableFloatStateOf(0f) }
    var startPx by remember { mutableFloatStateOf(0f) }
    var settle by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val canResize = roomPx > naturalPx + 1f && naturalPx > 0f
    val flingPx = with(density) { 800.dp.toPx() }
    val sheetSpring = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
    val tall = isFullScreen || heightPx != null

    fun settleTo(full: Boolean, velocity: Float = 0f) {
        val from = heightPx ?: measuredPx
        if (heightPx == null) heightPx = from
        if (!full && isFullScreen) onSetFullScreen(false)
        settle = sheetScope.launch {
            animate(from, if (full) roomPx else naturalPx, initialVelocity = velocity, animationSpec = sheetSpring) { v, _ -> heightPx = v }
            if (full) onSetFullScreen(true)
            heightPx = null
        }
    }

    fun toggle() {
        settle?.cancel()
        if (!canResize) { onSetFullScreen(!isFullScreen); return }
        settleTo(full = !(isFullScreen || (heightPx ?: 0f) > (naturalPx + roomPx) / 2f))
    }

    val sheetDrag = Modifier.draggable(
        orientation = Orientation.Vertical,
        state = rememberDraggableState { delta ->
            pull += delta
            when {
                startPx > 0f -> heightPx = (startPx - pull).coerceIn(naturalPx, roomPx)
                pull < 0f && canResize -> { offsetPx = 0f; heightPx = (naturalPx - pull).coerceAtMost(roomPx) }
                pull < 0f -> offsetPx = pull * 0.15f // nowhere to grow: a little give
                else -> { heightPx = null; offsetPx = pull }
            }
        },
        onDragStarted = {
            settle?.cancel()
            pull = 0f
            startPx = 0f
            if (canResize && (isFullScreen || heightPx != null)) {
                startPx = heightPx ?: measuredPx
                heightPx = startPx
                if (isFullScreen) onSetFullScreen(false)
            }
        },
        onDragStopped = { velocity ->
            val resizing = startPx > 0f || heightPx != null
            startPx = 0f
            if (resizing && heightPx != null) {
                val h = heightPx!!
                val full = when {
                    velocity < -flingPx -> true
                    velocity > flingPx -> false
                    else -> h > (naturalPx + roomPx) / 2f
                }
                settleTo(full, -velocity)
            } else {
                val o = offsetPx
                val away = o > 0f && (o > measuredPx * 0.3f || velocity > flingPx)
                settle = sheetScope.launch {
                    if (away) {
                        animate(o, measuredPx, initialVelocity = velocity, animationSpec = tween(170, easing = FastOutSlowInEasing)) { v, _ -> offsetPx = v }
                        onClose()
                    } else {
                        animate(o, 0f, initialVelocity = velocity, animationSpec = sheetSpring) { v, _ -> offsetPx = v }
                    }
                }
            }
        },
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                when {
                    heightPx != null -> Modifier.height(with(density) { heightPx!!.toDp() })
                    isFullScreen -> Modifier.fillMaxSize()
                    else -> Modifier
                },
            )
            .onSizeChanged {
                measuredPx = it.height.toFloat()
                if (heightPx == null && !isFullScreen) naturalPx = it.height.toFloat()
            }
            .graphicsLayer {
                translationY = offsetPx.coerceAtLeast(-24f)
                if (offsetPx > 0f && measuredPx > 0f) alpha = 1f - 0.7f * (offsetPx / measuredPx).coerceIn(0f, 1f)
            }
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .then(if (heightPx == null && offsetPx == 0f) Modifier.animateContentSize() else Modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 14.dp),
        ) {
            // Drag handle (pull up to expand full-height, pull down to collapse/close)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(sheetDrag)
                    .clickable { toggle() }
                    .padding(vertical = 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(sheetDrag),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(catColor.copy(alpha = 0.18f)),
                ) {
                    Icon(
                        CategoryIconCatalog.iconFor(category.iconKey),
                        contentDescription = null,
                        tint = catColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${category.name} (${(percentage * 100f).roundToInt()}%)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${transactions.size} ${if (transactions.size == 1) "entry" else "entries"} • ${MoneyFormat.format(totalMinor, currency, masked = privacyBlur)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { toggle() }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (isFullScreen) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                        contentDescription = if (isFullScreen) "Collapse" else "Expand",
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onAddExpense, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add", tint = catColor, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                }
            }

            // How much of it went through each app (Swiggy, Zomato...), as little logo pills.
            val byApp = remember(transactions) {
                transactions.filter { it.via != null }
                    .groupBy { it.via!! }
                    .mapNotNull { (key, rows) -> com.justtrack.app.ui.components.SpendVia.of(key)?.let { Triple(key, it, rows.sumOf { r -> r.mySpendMinor }) } }
                    .filter { it.third > 0L }
                    .sortedByDescending { it.third }
            }
            // Tapping a logo shows only what went through that app; tapping it again shows everything.
            var onlyApp by remember(category.id) { mutableStateOf<String?>(null) }
            if (onlyApp != null && byApp.none { it.first == onlyApp }) onlyApp = null
            val shown = if (onlyApp == null) transactions else transactions.filter { it.via == onlyApp }
            if (byApp.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                ) {
                    byApp.forEach { (key, via, total) ->
                        val picked = onlyApp == key
                        Surface(
                            onClick = { onlyApp = if (picked) null else key },
                            shape = RoundedCornerShape(12.dp),
                            color = if (picked) catColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = if (picked) androidx.compose.foundation.BorderStroke(1.5.dp, catColor) else null,
                            modifier = Modifier.alpha(if (onlyApp == null || picked) 1f else 0.55f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                            ) {
                                com.justtrack.app.ui.components.ViaMark(via, 20.dp)
                                Text(
                                    MoneyFormat.format(total, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }
                }
            }

            if (onlyApp != null) {
                val app = byApp.firstOrNull { it.first == onlyApp }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Text(
                        "Only ${app?.second?.label ?: "this app"} · ${shown.size} ${if (shown.size == 1) "entry" else "entries"} · " +
                            MoneyFormat.format(app?.third ?: 0L, currency, masked = privacyBlur),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = catColor,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { onlyApp = null }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Show all") }
                }
            }
            if (shown.isNotEmpty()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (tall) Modifier.weight(1f) else Modifier.heightIn(max = 190.dp))
                        .verticalScroll(rememberScrollState()),
                ) {
                    shown.forEach { tx ->
                        val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onEditTransaction(tx) }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.description.ifBlank { tx.accountName },
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                com.justtrack.app.ui.returns.OrderTag(tx.id)
                                Text(
                                    text = "${d.format(dayFmt)} • ${tx.accountName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            com.justtrack.app.ui.components.ViaBadge(tx.via)
                            Text(
                                text = MoneyFormat.format(tx.mySpendMinor, tx.currency, masked = privacyBlur),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = amountColor,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeCategoryBarsView(
    slices: List<CategorySlice>,
    transactions: List<TransactionDetailRow>,
    breakdownMode: CategoryType,
    periodIncomeMinor: Long,
    periodExpenseMinor: Long,
    currency: String,
    privacyBlur: Boolean,
    onToggleMode: () -> Unit,
    onQuickAdd: (CategoryEntity) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val expandedIds = remember { mutableStateOf<Set<Long>>(emptySet()) }
    val dayFmt = remember { DateTimeFormatter.ofPattern("dd MMM") }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Surface(
                onClick = onToggleMode,
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Column {
                        Text(
                            text = if (breakdownMode == CategoryType.EXPENSE) "SPENT (Tap to switch)" else "RECEIVED (Tap to switch)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                        )
                        Text(
                            text = MoneyFormat.format(
                                if (breakdownMode == CategoryType.EXPENSE) periodExpenseMinor else periodIncomeMinor,
                                currency,
                                masked = privacyBlur,
                            ),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "+${MoneyFormat.formatCompact(periodIncomeMinor, currency, masked = privacyBlur)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = trackerColors.income,
                        )
                        Text(
                            text = "-${MoneyFormat.formatCompact(periodExpenseMinor, currency, masked = privacyBlur)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = trackerColors.expense,
                        )
                    }
                }
            }
        }

        if (slices.isEmpty()) {
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                ) {
                    Text(
                        text = "No entries in this period yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(slices, key = { it.category.id }) { slice ->
                val catColor = Color(slice.category.colorHex)
                val isExpanded = slice.category.id in expandedIds.value
                val catTxs = remember(transactions, slice.category.id) {
                    transactions.filter { it.categoryId == slice.category.id }
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedIds.value = if (isExpanded) {
                                    expandedIds.value - slice.category.id
                                } else {
                                    expandedIds.value + slice.category.id
                                }
                            }
                            .padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.18f)),
                            ) {
                                Icon(
                                    CategoryIconCatalog.iconFor(slice.category.iconKey),
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${slice.category.name} (${(slice.percentage * 100f).roundToInt()}%)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = MoneyFormat.format(slice.amountMinor, currency, masked = privacyBlur),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (breakdownMode == CategoryType.EXPENSE) trackerColors.expense else trackerColors.income,
                            )
                            IconButton(onClick = { onQuickAdd(slice.category) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add", modifier = Modifier.size(16.dp))
                            }
                            Icon(
                                if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        LinearProgressIndicator(
                            progress = { slice.percentage.coerceIn(0f, 1f) },
                            color = catColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                        )
                        AnimatedVisibility(visible = isExpanded && catTxs.isNotEmpty()) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                catTxs.forEach { tx ->
                                    val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onEditTransaction(tx) }
                                            .padding(horizontal = 4.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = "${tx.description.ifBlank { tx.accountName }} • ${d.format(dayFmt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        com.justtrack.app.ui.components.ViaBadge(tx.via)
                                        Text(
                                            text = MoneyFormat.format(tx.mySpendMinor, tx.currency, masked = privacyBlur),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMinimalCardsView(
    slices: List<CategorySlice>,
    transactions: List<TransactionDetailRow>,
    periodIncomeMinor: Long,
    periodExpenseMinor: Long,
    currency: String,
    privacyBlur: Boolean,
    onOpenCategoryInsights: (CategoryEntity) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
    onOpenAllLedger: () -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val dayFmt = remember { DateTimeFormatter.ofPattern("dd MMM") }
    val net = periodIncomeMinor - periodExpenseMinor

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = trackerColors.expenseContainer,
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Spent", style = MaterialTheme.typography.labelSmall, color = trackerColors.onExpenseContainer)
                        Text(
                            text = MoneyFormat.formatCompact(periodExpenseMinor, currency, masked = privacyBlur),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = trackerColors.expense,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = trackerColors.incomeContainer,
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Income", style = MaterialTheme.typography.labelSmall, color = trackerColors.onIncomeContainer)
                        Text(
                            text = MoneyFormat.formatCompact(periodIncomeMinor, currency, masked = privacyBlur),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = trackerColors.income,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Net", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = MoneyFormat.formatCompact(net, currency, masked = privacyBlur),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (net >= 0L) trackerColors.income else trackerColors.expense,
                        )
                    }
                }
            }
        }

        if (slices.isNotEmpty()) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    slices.forEach { slice ->
                        val sliceColor = Color(slice.category.colorHex)
                        Surface(
                            onClick = { onOpenCategoryInsights(slice.category) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    CategoryIconCatalog.iconFor(slice.category.iconKey),
                                    contentDescription = null,
                                    tint = sliceColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${slice.category.name} • ${(slice.percentage * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Recent Transactions",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                TextButton(onClick = onOpenAllLedger) {
                    Text("See All")
                }
            }
        }

        items(transactions.take(12), key = { it.id }) { tx ->
            val d = LocalDate.ofEpochDay(tx.dateEpochDay)
            val color = when (tx.type) {
                TransactionType.INCOME -> trackerColors.income
                TransactionType.EXPENSE -> trackerColors.expense
                TransactionType.TRANSFER -> trackerColors.transfer
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onEditTransaction(tx) },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tx.description.ifBlank { tx.categoryName ?: tx.accountName },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        com.justtrack.app.ui.returns.OrderTag(tx.id)
                        Text(
                            text = "${d.format(dayFmt)} • ${tx.categoryName ?: tx.type.name} • ${tx.accountName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    com.justtrack.app.ui.components.ViaBadge(tx.via)
                    Text(
                        text = MoneyFormat.format(tx.mySpendMinor, tx.currency, masked = privacyBlur),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = color,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomePiePlusRecentView(
    slices: List<CategorySlice>,
    allCategoriesForMode: List<CategoryEntity>,
    transactions: List<TransactionDetailRow>,
    breakdownMode: CategoryType,
    periodIncomeMinor: Long,
    periodExpenseMinor: Long,
    currency: String,
    privacyBlur: Boolean,
    ringSlotCount: Int,
    showRingPercentages: Boolean,
    budgetProgress: Map<Long, Float>,
    onCenterClick: () -> Unit,
    onCategoryTap: (CategoryEntity) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
    onOpenAllLedger: () -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val dayFmt = remember { DateTimeFormatter.ofPattern("dd MMM") }
    var activeSlice by remember(slices) { mutableStateOf<CategoryEntity?>(null) }

    val displayTxs = remember(transactions, activeSlice) {
        val base = activeSlice?.let { cat -> transactions.filter { it.categoryId == cat.id } } ?: transactions
        base.take(10)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
    ) {
        RadialDonutDashboard(
            budgetProgress = budgetProgress,
            slices = slices,
            allCategoriesForMode = allCategoriesForMode,
            breakdownMode = breakdownMode,
            periodIncomeMinor = periodIncomeMinor,
            periodExpenseMinor = periodExpenseMinor,
            currency = currency,
            activeFilterCategoryId = activeSlice?.id,
            selectedSliceCategoryId = activeSlice?.id,
            ringSlotCount = ringSlotCount,
            showRingPercentages = showRingPercentages,
            compact = true,
            onCenterClick = onCenterClick,
            onCategoryTap = onCategoryTap,
            onSliceTap = { cat -> activeSlice = cat },
            onOpenCategoryTransactions = { cat -> activeSlice = cat },
            modifier = Modifier
                .fillMaxWidth()
                .height(312.dp)
                .clipToBounds(),
        )

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
        ) {
            Text(
                text = activeSlice?.let { "${it.name} (${displayTxs.size})" } ?: "Recent (${transactions.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
            Row {
                if (activeSlice != null) {
                    TextButton(onClick = { activeSlice = null }) { Text("Clear") }
                }
                TextButton(onClick = onOpenAllLedger) { Text("Full Screen") }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            items(displayTxs, key = { it.id }) { tx ->
                val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                val color = when (tx.type) {
                    TransactionType.INCOME -> trackerColors.income
                    TransactionType.EXPENSE -> trackerColors.expense
                    TransactionType.TRANSFER -> trackerColors.transfer
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onEditTransaction(tx) },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.description.ifBlank { tx.categoryName ?: tx.accountName },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            com.justtrack.app.ui.returns.OrderTag(tx.id)
                            Text(
                                text = "${d.format(dayFmt)} • ${tx.categoryName ?: tx.type.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        com.justtrack.app.ui.components.ViaBadge(tx.via)
                        Text(
                            text = MoneyFormat.format(tx.mySpendMinor, tx.currency, masked = privacyBlur),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = color,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDailyTimelineView(
    slices: List<CategorySlice>,
    dayGroups: List<DayTransactionGroup>,
    currency: String,
    privacyBlur: Boolean,
    onCategoryTap: (CategoryEntity) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val dayFmt = remember { DateTimeFormatter.ofPattern("EEE, dd MMM") }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (slices.isNotEmpty()) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    slices.forEach { slice ->
                        val catColor = Color(slice.category.colorHex)
                        Surface(
                            onClick = { onCategoryTap(slice.category) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                Icon(
                                    CategoryIconCatalog.iconFor(slice.category.iconKey),
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "${slice.category.name} ${(slice.percentage * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (dayGroups.isEmpty()) {
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                ) {
                    Text(
                        text = "No entries in this period yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            dayGroups.forEach { group ->
                item(key = "tl_header_${group.date}") {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    ) {
                        Text(
                            text = group.date.format(dayFmt),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = MoneyFormat.formatCompact(group.netMinor, currency, masked = privacyBlur),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (group.netMinor >= 0L) trackerColors.income else trackerColors.expense,
                        )
                    }
                }
                items(group.transactions, key = { "tl_${it.id}" }) { tx ->
                    val color = when (tx.type) {
                        TransactionType.INCOME -> trackerColors.income
                        TransactionType.EXPENSE -> trackerColors.expense
                        TransactionType.TRANSFER -> trackerColors.transfer
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onEditTransaction(tx) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.description.ifBlank { tx.categoryName ?: tx.accountName },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                com.justtrack.app.ui.returns.OrderTag(tx.id)
                                Text(
                                    text = "${tx.categoryName ?: tx.type.name} • ${tx.accountName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            com.justtrack.app.ui.components.ViaBadge(tx.via)
                            Text(
                                text = MoneyFormat.format(tx.mySpendMinor, tx.currency, masked = privacyBlur),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = color,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Category totals for the side pane on wide screens, biggest first. */
@Composable
private fun SideCategoryList(
    slices: List<CategorySlice>,
    breakdownMode: CategoryType,
    currency: String,
    privacyBlur: Boolean,
    selectedCategoryId: Long?,
    onCategoryClick: (CategoryEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = if (breakdownMode == CategoryType.INCOME) "Income by category" else "Spending by category",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
            )
            if (slices.isEmpty()) {
                Text(
                    text = "Nothing logged in this period.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
            LazyColumn(
                contentPadding = PaddingValues(bottom = 8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(slices, key = { it.category.id }) { slice ->
                    val color = Color(slice.category.colorHex)
                    val selected = slice.category.id == selectedCategoryId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCategoryClick(slice.category) }
                            .background(if (selected) color.copy(alpha = 0.12f) else Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color.copy(alpha = 0.16f)),
                        ) {
                            Icon(
                                CategoryIconCatalog.iconFor(slice.category.iconKey),
                                contentDescription = null,
                                tint = color,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(
                                slice.category.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(slice.percentage.coerceIn(0.02f, 1f))
                                        .fillMaxHeight()
                                        .background(color),
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                MoneyFormat.formatCompact(slice.amountMinor, currency, masked = privacyBlur),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                "${(slice.percentage * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Money coming in: income, or a transfer into the account being looked at. */
private fun TransactionDetailRow.cameIn(accountId: Long?): Boolean =
    type == TransactionType.INCOME || (type == TransactionType.TRANSFER && accountId != null && transferAccountId == accountId)
