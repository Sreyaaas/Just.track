package com.justtrack.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material3.DrawerValue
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PeriodFilter
import com.justtrack.app.ui.MonthlyPaceState
import com.justtrack.app.ui.TrackerUiState
import com.justtrack.app.ui.components.RadialDonutDashboard
import com.justtrack.app.ui.ledger.GlobalSearchSheet
import com.justtrack.app.ui.ledger.TransactionsLedgerList
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import com.justtrack.app.ui.theme.LocalHapticsEnabled
import com.justtrack.app.ui.theme.LocalTrackerColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    uiState: TrackerUiState,
    monthlyPace: MonthlyPaceState?,
    globalSearchQuery: String,
    globalSearchResults: List<TransactionDetailRow>,
    onGlobalSearchQueryChange: (String) -> Unit,
    onSelectAccount: (Long?) -> Unit,
    onSelectPeriodFilter: (PeriodFilter) -> Unit,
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
    onOpenSettleUp: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val animationsEnabled = LocalAnimationsEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var showLedgerView by remember { mutableStateOf(false) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var swipeDirection by remember { mutableIntStateOf(1) }
    var rawDragX by remember { mutableFloatStateOf(0f) }
    var crossedThresholdHaptic by remember { mutableStateOf(false) }
    val smoothDragX by animateFloatAsState(
        targetValue = rawDragX,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
        } else {
            snap()
        },
        label = "swipeDragX",
    )

    val selectedAccount = uiState.accounts.firstOrNull { it.accountId == uiState.selectedAccountId }
    val activeCurrency = selectedAccount?.currency ?: uiState.preferences.defaultCurrency

    val activeFilterCategory = uiState.allCategories.firstOrNull { it.id == uiState.selectedCategoryFilterId }
    val categoriesForRing = remember(uiState.activeCategories, uiState.breakdownMode) {
        uiState.activeCategories.filter { it.type == uiState.breakdownMode }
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

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(292.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .statusBarsPadding()
                        .navigationBarsPadding(),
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
                            text = "Local • Private • Effortless",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))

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
                    )
                    intervalItems.forEach { (filter, icon) ->
                        NavigationDrawerItem(
                            label = { Text(filter.label) },
                            selected = uiState.period.filter == filter,
                            onClick = {
                                onSelectPeriodFilter(filter)
                                scope.launch { drawerState.close() }
                            },
                            icon = { Icon(icon, contentDescription = null) },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Text(
                        text = "TRACKERS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                    )
                    NavigationDrawerItem(
                        label = { Text("Spend Analysis") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenAnalytics()
                        },
                        icon = { Icon(Icons.Rounded.BarChart, contentDescription = null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                    NavigationDrawerItem(
                        label = {
                            val activeTrip = uiState.preferences.activeTripTag
                            Text(if (activeTrip != null) "Trips ($activeTrip)" else "Trips")
                        },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenTrips()
                        },
                        icon = { Icon(Icons.Rounded.FlightTakeoff, contentDescription = null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                    NavigationDrawerItem(
                        label = { Text("Investments (MF & Stocks)") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenInvestments()
                        },
                        icon = { Icon(Icons.AutoMirrored.Rounded.TrendingUp, contentDescription = null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                    NavigationDrawerItem(
                        label = { Text("Friend Settle-Up") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenSettleUp()
                        },
                        icon = { Icon(Icons.Rounded.Handshake, contentDescription = null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Text(
                        text = "ACCOUNTS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                    )
                    NavigationDrawerItem(
                        label = { Text("All accounts") },
                        selected = uiState.selectedAccountId == null,
                        onClick = {
                            onSelectAccount(null)
                            scope.launch { drawerState.close() }
                        },
                        icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                    uiState.accounts.forEach { acc ->
                        NavigationDrawerItem(
                            label = { Text(acc.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            selected = uiState.selectedAccountId == acc.accountId,
                            onClick = {
                                onSelectAccount(acc.accountId)
                                scope.launch { drawerState.close() }
                            },
                            icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    NavigationDrawerItem(
                        label = { Text("Themes, Categories & Backup") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenSettings()
                        },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                }
            }
        },
    ) {
        Scaffold(
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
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
                                .clickable(onClick = onResetPeriodToday)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = uiState.period.formattedTitle(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val activeTrip = uiState.preferences.activeTripTag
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
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                        }
                    }

                    // Monthly Pace ("Safe to Spend Today") Strip
                    if (monthlyPace != null) {
                        val isOver = monthlyPace.remainingMinor < 0L
                        val barColor = if (isOver) trackerColors.expense else MaterialTheme.colorScheme.primary
                        Surface(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 2.dp),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = if (isOver) {
                                            "Over monthly pace by ${MoneyFormat.formatCompact(-monthlyPace.remainingMinor, activeCurrency)}"
                                        } else {
                                            "Pace: ${MoneyFormat.formatCompact(monthlyPace.safePerDayMinor, activeCurrency)}/day left (${monthlyPace.daysRemaining}d)"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isOver) trackerColors.expense else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${MoneyFormat.formatCompact(monthlyPace.spentMinor, activeCurrency)} / ${MoneyFormat.formatCompact(monthlyPace.budgetMinor, activeCurrency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { monthlyPace.progress.coerceIn(0f, 1f) },
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp)),
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Surface(
                            onClick = {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                            onClick = { showLedgerView = !showLedgerView },
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "Spent ${MoneyFormat.formatCompact(uiState.periodExpenseMinor, activeCurrency)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = if (showLedgerView) {
                                        "Chart View"
                                    } else {
                                        "${uiState.transactions.size} records"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f),
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                }
            },
        ) { innerPadding ->
            val swipeModifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .pointerInput(uiState.period.filter) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            rawDragX = 0f
                            crossedThresholdHaptic = false
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            if (uiState.period.filter != PeriodFilter.ALL) {
                                rawDragX = (rawDragX + dragAmount).coerceIn(-340f, 340f)
                                if (!crossedThresholdHaptic && abs(rawDragX) > 95f) {
                                    crossedThresholdHaptic = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onDragEnd = {
                            if (uiState.period.filter != PeriodFilter.ALL) {
                                val threshold = 95f
                                if (rawDragX > threshold) {
                                    swipeDirection = -1
                                    onShiftPeriod(-1L)
                                } else if (rawDragX < -threshold) {
                                    swipeDirection = 1
                                    onShiftPeriod(1L)
                                }
                            }
                            rawDragX = 0f
                            crossedThresholdHaptic = false
                        },
                        onDragCancel = {
                            rawDragX = 0f
                            crossedThresholdHaptic = false
                        },
                    )
                }

            Box(
                modifier = swipeModifier.graphicsLayer {
                    if (animationsEnabled && smoothDragX != 0f) {
                        translationX = smoothDragX * 0.45f
                        val p = (abs(smoothDragX) / 340f).coerceIn(0f, 1f)
                        scaleX = 1f - 0.045f * p
                        scaleY = 1f - 0.045f * p
                        alpha = 1f - 0.25f * p
                    }
                },
            ) {
                AnimatedContent(
                    targetState = uiState.period,
                    transitionSpec = {
                        if (animationsEnabled) {
                            val dir = swipeDirection
                            (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { width -> dir * (width / 2) } +
                                scaleIn(tween(260), initialScale = 0.94f) +
                                fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { width -> -dir * (width / 2) } +
                                    scaleOut(tween(200), targetScale = 0.94f) +
                                    fadeOut(tween(160)))
                        } else {
                            EnterTransition.None togetherWith ExitTransition.None
                        }
                    },
                    label = "periodSwipeTransition",
                ) { _ ->
                    if (showLedgerView) {
                        TransactionsLedgerList(
                            transactions = uiState.transactions,
                            dayGroups = uiState.dayGroups,
                            allCategories = uiState.allCategories,
                            activeFilterCategory = activeFilterCategory,
                            currency = activeCurrency,
                            defaultByDay = uiState.preferences.defaultLedgerByDay,
                            onClearCategoryFilter = onClearCategoryFilter,
                            onTransactionClick = onEditTransaction,
                            onOpenCategoryInsights = onOpenCategoryInsights,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                        ) {
                            RadialDonutDashboard(
                                slices = uiState.chartSlices,
                                allCategoriesForMode = categoriesForRing,
                                breakdownMode = uiState.breakdownMode,
                                periodIncomeMinor = uiState.periodIncomeMinor,
                                periodExpenseMinor = uiState.periodExpenseMinor,
                                currency = activeCurrency,
                                activeFilterCategoryId = uiState.selectedCategoryFilterId,
                                ringSlotCount = uiState.preferences.chartRingSlots,
                                showRingPercentages = uiState.preferences.showRingPercentages,
                                onCenterClick = onToggleBreakdownMode,
                                onCategoryTap = onCategoryTap,
                                onOpenCategoryTransactions = { cat ->
                                    onCategoryFilterToggle(cat.id)
                                    showLedgerView = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            )

                            if (uiState.preferences.showBottomCategoryStrip && uiState.chartSlices.isNotEmpty()) {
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
                                            onClick = { onOpenCategoryInsights(slice.category) },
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
                }
            }
        }
    }
}
