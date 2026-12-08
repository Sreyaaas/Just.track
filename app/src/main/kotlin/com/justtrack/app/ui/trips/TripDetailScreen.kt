package com.justtrack.app.ui.trips

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.lazy.rememberLazyListState
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.TripDebtSimplifier
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.domain.TripSummaryFormatter
import com.justtrack.app.ui.TripCategoryBreakdown
import com.justtrack.app.ui.TripMemberBalance
import com.justtrack.app.ui.TripSummary
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import com.justtrack.app.ui.theme.rememberJustTrackHaptics
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(
    trip: TripSummary?,
    allTransactions: List<TransactionDetailRow>,
    activeTripTag: String?,
    currency: String,
    initialCategory: String? = null,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onSetActiveTrip: (String?) -> Unit,
    onSaveTrip: (TripEntity, previousName: String?, activateTripMode: Boolean) -> Unit,
    onDeleteTrip: (TripEntity) -> Unit,
    onUpdateMembers: (TripEntity, List<String>) -> Unit,
    onSettleMember: (tripName: String, memberName: String, amountMinor: Long, currency: String, targetTransactionId: Long?) -> Unit,
    onUndoMemberExpense: (tripName: String, memberName: String, transactionId: Long) -> Unit = { _, _, _ -> },
    onAssignPastPayments: (List<Long>, String) -> Unit,
    onAddTripExpense: (String) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
    recentSettlements: List<com.justtrack.app.data.local.UndoEntry> = emptyList(),
    onUndoRecent: (Long) -> Unit = {},
    onAddSavings: (TripEntity, Long) -> Unit = { _, _ -> },
    onSetSavingsGoal: (TripEntity, Long?, Long, Long?) -> Unit = { _, _, _, _ -> },
    onSendTrip: (tripName: String, senderName: String, onReady: (String, String) -> Unit) -> Unit = { _, _, _ -> },
) {
    if (trip == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Trip") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                )
            },
        ) { innerPadding ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                Text("Trip not found", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    val haptics = rememberJustTrackHaptics()
    val context = LocalContext.current

    var selectedTab by remember(trip.tripName, initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var selectedCategoryFilter by remember(trip.tripName, initialCategory) { mutableStateOf(initialCategory) }
    var selectedMemberFilter by remember(trip.tripName) { mutableStateOf<String?>(null) }

    var showEditTripDialog by remember { mutableStateOf(false) }
    var showSavingsGoalDialog by remember { mutableStateOf(false) }
    var showAddSavingsDialog by remember { mutableStateOf(false) }

    if (showSavingsGoalDialog) {
        SavingsGoalDialog(
            trip = trip.tripEntity,
            currency = currency,
            onDismiss = { showSavingsGoalDialog = false },
            onSave = { goal, saved, by ->
                onSetSavingsGoal(trip.tripEntity, goal, saved, by)
                showSavingsGoalDialog = false
            },
        )
    }
    if (showAddSavingsDialog) {
        AddSavingsDialog(
            tripName = trip.tripName,
            currency = currency,
            maxTakeOutMinor = trip.tripEntity.savedMinor,
            onDismiss = { showAddSavingsDialog = false },
            onConfirm = { delta ->
                onAddSavings(trip.tripEntity, delta)
                showAddSavingsDialog = false
            },
        )
    }
    var showPastPaymentsPicker by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var settleTarget by remember { mutableStateOf<TripMemberBalance?>(null) }
    var showShareMenu by remember { mutableStateOf(false) }
    var showSendTripDialog by remember { mutableStateOf(false) }

    val isActive = trip.tripName.equals(activeTripTag, ignoreCase = true)
    val dateFmt = DateTimeFormatter.ofPattern("dd MMM yy")
    val dateRangeText = when {
        trip.startDate != null && trip.endDate != null -> "${trip.startDate.format(dateFmt)} – ${trip.endDate.format(dateFmt)}"
        trip.startDate != null -> "From ${trip.startDate.format(dateFmt)}"
        else -> "${trip.entryCount} ${if (trip.entryCount == 1) "entry" else "entries"}"
    }

    if (showEditTripDialog) {
        TripEditorDialog(
            initial = trip.tripEntity,
            onDismiss = { showEditTripDialog = false },
            onSave = { entity, prevName, activate ->
                onSaveTrip(entity, prevName, activate)
                showEditTripDialog = false
            },
            onDelete = { entity ->
                onDeleteTrip(entity)
                showEditTripDialog = false
                onBack()
            },
        )
    }

    if (showPastPaymentsPicker) {
        PastPaymentsPickerSheet(
            trip = trip,
            allTransactions = allTransactions,
            currency = currency,
            onDismiss = { showPastPaymentsPicker = false },
            onAssign = { ids ->
                onAssignPastPayments(ids, trip.tripName)
                showPastPaymentsPicker = false
            },
        )
    }

    if (showAddMemberDialog) {
        var nameDraft by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("Add Trip Member") },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("Friend's name (e.g. Rahul)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    enabled = nameDraft.trim().isNotEmpty(),
                    onClick = {
                        val updated = (trip.members + nameDraft.trim()).distinctBy { it.lowercase() }
                        onUpdateMembers(trip.tripEntity, updated)
                        showAddMemberDialog = false
                    },
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddMemberDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showSendTripDialog) {
        SendTripDialog(
            tripName = trip.tripName,
            initialName = remember { com.justtrack.app.data.local.PaymentStore.selfName(context).orEmpty() },
            onDismiss = { showSendTripDialog = false },
            onSend = { name ->
                showSendTripDialog = false
                onSendTrip(trip.tripName, name) { fileName, contents ->
                    shareTripFile(context, fileName, contents, trip.tripName)
                }
            },
        )
    }

    settleTarget?.let { member ->
        var amountInput by remember(member.memberName) {
            mutableStateOf(
                if (member.netOwedToYouMinor > 0L) MoneyFormat.formatPlainNumber(member.netOwedToYouMinor)
                else "",
            )
        }
        AlertDialog(
            onDismissRequest = { settleTarget = null },
            title = { Text("Settle with ${member.memberName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val upiAmount = runCatching {
                        BigDecimal(amountInput.trim()).multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()
                    }.getOrNull() ?: 0L
                    if (member.netOwedToYouMinor > 0L) {
                        com.justtrack.app.ui.insights.PaymentRequestAction(
                            friend = member.memberName,
                            amountMinor = upiAmount,
                            currency = currency,
                            friendOwesYou = true,
                            note = trip.tripName,
                        )
                    }
                    Text(
                        text = "Record what ${member.memberName} paid you back. It comes off their share of ${trip.tripName}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Amount (${MoneyFormat.symbolFor(currency)})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                val minor = runCatching {
                    BigDecimal(amountInput.trim())
                        .multiply(BigDecimal(100))
                        .setScale(0, RoundingMode.HALF_UP)
                        .longValueExact()
                }.getOrNull() ?: 0L
                Button(
                    enabled = minor > 0L,
                    onClick = {
                        haptics.confirm()
                        onSettleMember(trip.tripName, member.memberName, minor, currency, null)
                        settleTarget = null
                    },
                ) { Text("Record") }
            },
            dismissButton = {
                TextButton(onClick = { settleTarget = null }) { Text("Cancel") }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(trip.tripName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = dateRangeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            onSetActiveTrip(if (isActive) null else trip.tripName)
                        },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Icon(
                            imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.FlightTakeoff,
                            contentDescription = null,
                            tint = if (isActive) trackerColors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isActive) "Active" else "Activate",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isActive) trackerColors.income else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Box {
                        IconButton(
                            onClick = {
                                haptics.tick()
                                showShareMenu = true
                            },
                        ) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = showShareMenu, onDismissRequest = { showShareMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Send to trip members") },
                                onClick = {
                                    showShareMenu = false
                                    showSendTripDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Share summary as text") },
                                onClick = {
                                    showShareMenu = false
                                    val summaryText = TripSummaryFormatter.buildWhatsAppSummary(trip, currency, masked = privacyBlur)
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, summaryText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share ${trip.tripName}"))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if ((trip.tripEntity.savingsGoalMinor ?: 0L) > 0L) "Edit savings goal" else "Save up for this trip") },
                                onClick = {
                                    showShareMenu = false
                                    showSavingsGoalDialog = true
                                },
                            )
                        }
                    }
                    IconButton(onClick = { showEditTripDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit trip")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    haptics.click()
                    onAddTripExpense(trip.tripName)
                },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Trip Expense")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Overview") },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Expenses (${trip.transactions.size})") },
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Members (${trip.members.size})") },
                )
            }

            when (selectedTab) {
                0 -> TripOverviewTab(
                    trip = trip,
                    currency = currency,
                    privacyBlur = privacyBlur,
                    onCategoryTap = { categoryName ->
                        haptics.tick()
                        selectedCategoryFilter = categoryName
                        selectedTab = 1
                    },
                    onTagPastPayments = { showPastPaymentsPicker = true },
                    onOpenMembers = { selectedTab = 2 },
                    onEditTransaction = onEditTransaction,
                    onEditSavingsGoal = { showSavingsGoalDialog = true },
                    onAddSavings = { showAddSavingsDialog = true },
                )
                1 -> TripExpensesTab(
                    trip = trip,
                    currency = currency,
                    privacyBlur = privacyBlur,
                    selectedCategory = selectedCategoryFilter,
                    selectedMember = selectedMemberFilter,
                    onSelectCategory = { selectedCategoryFilter = it },
                    onSelectMember = { selectedMemberFilter = it },
                    onTagPastPayments = { showPastPaymentsPicker = true },
                    onEditTransaction = onEditTransaction,
                )
                2 -> Column {
                    val tripUndo = recentSettlements.filter { it.tripName.equals(trip.tripName, ignoreCase = true) }
                    if (tripUndo.isNotEmpty()) {
                        com.justtrack.app.ui.components.RecentUndoStrip(
                            title = "Settled in the last 24 hours",
                            entries = tripUndo,
                            onUndo = onUndoRecent,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                        )
                    }
                    TripMembersTab(
                    trip = trip,
                    currency = currency,
                    privacyBlur = privacyBlur,
                    onAddMember = { showAddMemberDialog = true },
                    onRemoveMember = { memberName ->
                        val updated = trip.members.filterNot { it.equals(memberName, ignoreCase = true) }
                        onUpdateMembers(trip.tripEntity, updated)
                    },
                    onSettleMember = { settleTarget = it },
                    onSettleExpenseForMember = { memberName, txId, amountMinor ->
                        haptics.confirm()
                        onSettleMember(trip.tripName, memberName, amountMinor, currency, txId)
                    },
                    onUndoExpenseForMember = { memberName, txId ->
                        haptics.tick()
                        onUndoMemberExpense(trip.tripName, memberName, txId)
                    },
                    onEditTransaction = onEditTransaction,
                )
                }
            }
        }
    }
}

@Composable
private fun TripOverviewTab(
    trip: TripSummary,
    currency: String,
    privacyBlur: Boolean,
    onCategoryTap: (String) -> Unit,
    onTagPastPayments: () -> Unit,
    onOpenMembers: () -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
    onEditSavingsGoal: () -> Unit,
    onAddSavings: () -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val expandedCategories = remember(trip.tripName) { mutableStateMapOf<String, Boolean>() }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // Hero Summary Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Text(
                                text = if (trip.totalSettledBackMinor > 0L) "Trip Expense (After Settle)" else "Total Trip Paid",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                            )
                            Text(
                                text = MoneyFormat.format(trip.totalSpentMinor, currency, masked = privacyBlur),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            if (trip.totalSettledBackMinor > 0L) {
                                Text(
                                    text = "Paid ${MoneyFormat.formatCompact(trip.totalPaidGrossMinor, currency, masked = privacyBlur)} • ${MoneyFormat.formatCompact(trip.totalSettledBackMinor, currency, masked = privacyBlur)} settled back",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                )
                            }
                        }
                        if (trip.totalOwedToYouMinor > 0L) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = trackerColors.incomeContainer,
                                modifier = Modifier.clickable { onOpenMembers() },
                            ) {
                                Text(
                                    text = "Owed ${MoneyFormat.formatCompact(trip.totalOwedToYouMinor, currency, masked = privacyBlur)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = trackerColors.onIncomeContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Your Net Share",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = MoneyFormat.format(trip.yourNetSpentMinor, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Daily Burn",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${MoneyFormat.formatCompact(trip.dailyAverageMinor, currency, masked = privacyBlur)}/day",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }

                    val budget = trip.budgetMinor
                    if (budget != null && budget > 0L) {
                        val ratio = (trip.yourNetSpentMinor.toFloat() / budget.toFloat()).coerceIn(0f, 1f)
                        val pct = ((trip.yourNetSpentMinor.toFloat() / budget.toFloat()) * 100f).roundToInt()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Trip Budget: ${MoneyFormat.formatCompact(budget, currency, masked = privacyBlur)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                                Text(
                                    text = "$pct% used",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (pct > 100) trackerColors.expense else MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                color = if (pct > 100) trackerColors.expense else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                            )
                        }
                    }
                }
            }
        }

        item {
            TripSavingsCard(
                trip = trip.tripEntity,
                currency = currency,
                privacyBlur = privacyBlur,
                onEditGoal = onEditSavingsGoal,
                onAddSavings = onAddSavings,
            )
        }

        // Category breakdown; a row opens Expenses filtered to that category.
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Text(
                                text = "Where Your Money Went",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Tap a category to inspect its expenses",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = onTagPastPayments) {
                            Text("Tag Past")
                        }
                    }

                    if (trip.categories.isEmpty()) {
                        Text(
                            text = "No expenses yet. Tap + to log one, or Tag past to add earlier expenses.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        trip.categories.forEach { cat ->
                            val isCatExpanded = expandedCategories[cat.categoryName] == true
                            val categoryTxs = remember(trip.transactions, cat.categoryName) {
                                trip.transactions.filter { tx ->
                                    tx.type == TransactionType.EXPENSE &&
                                        (tx.categoryName ?: "Uncategorized").equals(cat.categoryName, ignoreCase = true)
                                }
                            }
                            TripCategoryBreakdownItem(
                                category = cat,
                                transactions = categoryTxs,
                                currency = currency,
                                privacyBlur = privacyBlur,
                                expanded = isCatExpanded,
                                onToggleExpand = {
                                    expandedCategories[cat.categoryName] = !isCatExpanded
                                },
                                onOpenCategoryPage = { onCategoryTap(cat.categoryName) },
                                onEditTransaction = onEditTransaction,
                            )
                        }
                    }
                }
            }
        }

        // Daily Spend Timeline
        if (trip.dailySpendBars.isNotEmpty()) {
            item {
                val maxDay = (trip.dailySpendBars.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)
                val dayFmt = DateTimeFormatter.ofPattern("dd MMM")
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Text(
                            text = "Daily Spend Timeline",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .height(112.dp),
                        ) {
                            trip.dailySpendBars.forEach { (date, amt) ->
                                val ratio = (amt.toFloat() / maxDay.toFloat()).coerceIn(0.08f, 1f)
                                val isPeak = amt == maxDay && amt > 0L
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = Modifier.width(44.dp),
                                ) {
                                    Text(
                                        text = MoneyFormat.formatCompact(amt, currency, masked = privacyBlur),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = if (isPeak) trackerColors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .height((64f * ratio).dp)
                                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                            .background(
                                                if (isPeak) trackerColors.expense
                                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                            ),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = date.format(dayFmt),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Biggest Single Expense
        trip.biggestExpense?.let { big ->
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onEditTransaction(big) },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Biggest Single Expense",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = big.description.ifBlank { big.categoryName ?: "Expense" },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${LocalDate.ofEpochDay(big.dateEpochDay).format(DateTimeFormatter.ofPattern("dd MMM yy"))} • ${big.categoryName ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = MoneyFormat.format(big.amountMinor, big.currency, masked = privacyBlur),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = trackerColors.expense,
                        )
                    }
                }
            }
        }
    }
}

private enum class TripExpenseSort(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    HIGHEST("Highest"),
    LOWEST("Lowest"),
}

private enum class TripGroupMode(val label: String) {
    CATEGORY("By category"),
    DAY("By day"),
}

private enum class TripDateFilter(val label: String) {
    ALL("All Dates"),
    TODAY("Today"),
    LAST_7("Last 7d"),
    CUSTOM("Custom"),
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TripExpensesTab(
    trip: TripSummary,
    currency: String,
    privacyBlur: Boolean,
    selectedCategory: String?,
    selectedMember: String?,
    onSelectCategory: (String?) -> Unit,
    onSelectMember: (String?) -> Unit,
    onTagPastPayments: () -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    var sortOrder by remember { mutableStateOf(TripExpenseSort.NEWEST) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var dateFilter by remember { mutableStateOf(TripDateFilter.ALL) }
    var customStartEpoch by remember { mutableStateOf<Long?>(null) }
    var customEndEpoch by remember { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    val collapsedGroups = remember(trip.tripName) { mutableStateMapOf<String, Boolean>() }
    var groupMode by remember { mutableStateOf(TripGroupMode.CATEGORY) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val hasActiveFilter = selectedCategory != null || selectedMember != null || dateFilter != TripDateFilter.ALL

    if (showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Filter Expenses")
                    if (hasActiveFilter) {
                        TextButton(
                            onClick = {
                                onSelectCategory(null)
                                onSelectMember(null)
                                dateFilter = TripDateFilter.ALL
                            },
                        ) { Text("Reset") }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text("All") },
                        )
                        trip.categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory.equals(cat.categoryName, ignoreCase = true),
                                onClick = {
                                    onSelectCategory(
                                        if (selectedCategory.equals(cat.categoryName, ignoreCase = true)) null else cat.categoryName,
                                    )
                                },
                                label = { Text(cat.categoryName) },
                            )
                        }
                    }

                    Text("Date Range", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        TripDateFilter.entries.forEach { df ->
                            FilterChip(
                                selected = dateFilter == df,
                                onClick = {
                                    if (df == TripDateFilter.CUSTOM) {
                                        showFilterDialog = false
                                        showDatePicker = true
                                    } else {
                                        dateFilter = df
                                    }
                                },
                                label = { Text(df.label) },
                            )
                        }
                    }

                    if (trip.members.isNotEmpty()) {
                        Text("Member", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            FilterChip(
                                selected = selectedMember == null,
                                onClick = { onSelectMember(null) },
                                label = { Text("Everyone") },
                            )
                            FilterChip(
                                selected = selectedMember == "__PERSONAL__",
                                onClick = {
                                    onSelectMember(if (selectedMember == "__PERSONAL__") null else "__PERSONAL__")
                                },
                                label = { Text("Personal only") },
                            )
                            trip.members.forEach { member ->
                                FilterChip(
                                    selected = selectedMember.equals(member, ignoreCase = true),
                                    onClick = {
                                        onSelectMember(
                                            if (selectedMember.equals(member, ignoreCase = true)) null else member,
                                        )
                                    },
                                    label = { Text(member) },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFilterDialog = false }) { Text("Done") }
            },
        )
    }

    if (showDatePicker) {
        val rangeState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    enabled = rangeState.selectedStartDateMillis != null,
                    onClick = {
                        val sMillis = rangeState.selectedStartDateMillis ?: return@TextButton
                        val eMillis = rangeState.selectedEndDateMillis ?: sMillis
                        val s = Instant.ofEpochMilli(sMillis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        val e = Instant.ofEpochMilli(eMillis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        customStartEpoch = minOf(s, e)
                        customEndEpoch = maxOf(s, e)
                        dateFilter = TripDateFilter.CUSTOM
                        showDatePicker = false
                    },
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.heightIn(max = 460.dp))
        }
    }

    val filteredTxs = remember(
        trip.transactions,
        selectedCategory,
        selectedMember,
        sortOrder,
        dateFilter,
        customStartEpoch,
        customEndEpoch,
    ) {
        val todayEpoch = LocalDate.now().toEpochDay()
        val base = trip.transactions.filter { tx ->
            val catOk = selectedCategory == null ||
                (tx.categoryName ?: "Uncategorized").equals(selectedCategory, ignoreCase = true)
            val memOk = when (selectedMember) {
                null -> true
                "__PERSONAL__" -> tx.tripSplitWith.isNullOrBlank()
                else -> tx.tripSplitWith?.split(",")?.any { it.trim().equals(selectedMember, ignoreCase = true) } == true
            }
            val dateOk = when (dateFilter) {
                TripDateFilter.ALL -> true
                TripDateFilter.TODAY -> tx.dateEpochDay == todayEpoch
                TripDateFilter.LAST_7 -> tx.dateEpochDay in (todayEpoch - 6L)..todayEpoch
                TripDateFilter.CUSTOM -> {
                    val s = customStartEpoch ?: Long.MIN_VALUE
                    val e = customEndEpoch ?: Long.MAX_VALUE
                    tx.dateEpochDay in s..e
                }
            }
            catOk && memOk && dateOk
        }
        when (sortOrder) {
            TripExpenseSort.NEWEST -> base.sortedWith(compareByDescending<TransactionDetailRow> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
            TripExpenseSort.OLDEST -> base.sortedWith(compareBy<TransactionDetailRow> { it.dateEpochDay }.thenBy { it.createdAtMillis })
            TripExpenseSort.HIGHEST -> base.sortedByDescending { it.amountMinor }
            TripExpenseSort.LOWEST -> base.sortedBy { it.amountMinor }
        }
    }
    val filteredTotal = filteredTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }

    val groupedByCategory = remember(filteredTxs, selectedCategory, sortOrder) {
        if (selectedCategory != null) emptyList()
        else {
            filteredTxs
                .groupBy { tx ->
                    if (tx.type == TransactionType.INCOME) "Settlements"
                    else tx.categoryName ?: "Uncategorized"
                }
                .entries
                .map { (catName, list) ->
                    Triple(catName, list.sumOf { it.amountMinor }, list)
                }
                .let { groups ->
                    when (sortOrder) {
                        TripExpenseSort.HIGHEST -> groups.sortedByDescending { it.second }
                        TripExpenseSort.LOWEST -> groups.sortedBy { it.second }
                        TripExpenseSort.NEWEST -> groups.sortedByDescending { it.third.maxOfOrNull { tx -> tx.dateEpochDay } ?: 0L }
                        TripExpenseSort.OLDEST -> groups.sortedBy { it.third.minOfOrNull { tx -> tx.dateEpochDay } ?: 0L }
                    }
                }
        }
    }

    // Day-by-day timeline: one section per date, newest or oldest first per the sort choice.
    val dayGroups = remember(filteredTxs, sortOrder) {
        val byDay = filteredTxs.groupBy { it.dateEpochDay }
        val days = if (sortOrder == TripExpenseSort.OLDEST) byDay.keys.sorted() else byDay.keys.sortedDescending()
        days.map { day -> day to byDay.getValue(day) }
    }
    val tripStartEpoch = trip.startDate?.toEpochDay()
    val tripEndEpoch = trip.endDate?.toEpochDay()
    val chartBars = remember(trip.dailySpendBars) { trip.dailySpendBars }
    val headerItemCount = 2 + (if (hasActiveFilter) 1 else 0)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "${filteredTxs.size} entries • ${MoneyFormat.format(filteredTotal, currency, masked = privacyBlur)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showFilterDialog = true }) {
                        Icon(
                            Icons.Rounded.FilterList,
                            contentDescription = "Filter expenses",
                            tint = if (hasActiveFilter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort expenses",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                        ) {
                            TripExpenseSort.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    trailingIcon = {
                                        if (sortOrder == option) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        }
                                    },
                                    onClick = {
                                        sortOrder = option
                                        showSortMenu = false
                                    },
                                )
                            }
                        }
                    }
                    TextButton(onClick = onTagPastPayments) {
                        Text("Tag past")
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TripGroupMode.entries.forEach { mode ->
                        FilterChip(
                            selected = groupMode == mode,
                            onClick = { groupMode = mode },
                            label = { Text(mode.label) },
                        )
                    }
                }
                if (groupMode == TripGroupMode.DAY && chartBars.size >= 2 && filteredTxs.isNotEmpty()) {
                    DailySpendSparkBars(
                        bars = chartBars.map { it.second },
                        color = MaterialTheme.colorScheme.primary,
                        onBarClick = { barIndex ->
                            val dayEpoch = chartBars[barIndex].first.toEpochDay()
                            val groupIndex = dayGroups.indexOfFirst { it.first == dayEpoch }
                            if (groupIndex >= 0) {
                                // Each day is a header + its rows.
                                val target = headerItemCount + dayGroups.take(groupIndex).sumOf { 1 + it.second.size }
                                scope.launch { listState.animateScrollToItem(target) }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    )
                }
            }
        }

        if (hasActiveFilter) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    if (selectedCategory != null) {
                        FilterChip(
                            selected = true,
                            onClick = { onSelectCategory(null) },
                            label = { Text(selectedCategory) },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(14.dp)) },
                        )
                    }
                    if (dateFilter != TripDateFilter.ALL) {
                        FilterChip(
                            selected = true,
                            onClick = { dateFilter = TripDateFilter.ALL },
                            label = { Text(dateFilter.label) },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(14.dp)) },
                        )
                    }
                    if (selectedMember != null) {
                        FilterChip(
                            selected = true,
                            onClick = { onSelectMember(null) },
                            label = { Text(if (selectedMember == "__PERSONAL__") "Personal only" else selectedMember) },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(14.dp)) },
                        )
                    }
                }
            }
        }

        if (filteredTxs.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No matching trip expenses yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        } else if (groupMode == TripGroupMode.DAY) {
            dayGroups.forEach { (dayEpoch, dayTxs) ->
                val date = LocalDate.ofEpochDay(dayEpoch)
                val dayTotal = dayTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
                val dayLabel = when {
                    tripStartEpoch != null && dayEpoch < tripStartEpoch -> "Before trip"
                    tripEndEpoch != null && dayEpoch > tripEndEpoch -> "After trip"
                    tripStartEpoch != null -> "Day ${dayEpoch - tripStartEpoch + 1}"
                    else -> null
                }
                stickyHeader(key = "day_$dayEpoch") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(top = 6.dp, bottom = 2.dp),
                    ) {
                        Text(
                            text = listOfNotNull(dayLabel, date.format(DateTimeFormatter.ofPattern("EEE d MMM"))).joinToString(" · "),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = MoneyFormat.format(dayTotal, currency, masked = privacyBlur),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(dayTxs, key = { "d_${it.id}" }) { tx ->
                    TripTimelineRow(
                        tx = tx,
                        privacyBlur = privacyBlur,
                        onClick = { onEditTransaction(tx) },
                    )
                }
            }
        } else if (selectedCategory == null) {
            items(groupedByCategory, key = { it.first }) { (catName, catTotal, catTxs) ->
                val first = catTxs.first()
                val isSettlementGroup = first.type == TransactionType.INCOME
                val catColor = if (isSettlementGroup) trackerColors.income else Color(first.categoryColorHex ?: 0xFF03A9F4L)
                val isCollapsed = collapsedGroups[catName] == true

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { collapsedGroups[catName] = !isCollapsed }
                                .padding(vertical = 2.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.18f)),
                            ) {
                                Icon(
                                    imageVector = if (isSettlementGroup) Icons.Rounded.Group else CategoryIconCatalog.iconFor(first.categoryIconKey),
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = catName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = "${catTxs.size} ${if (catTxs.size == 1) "entry" else "entries"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = MoneyFormat.format(catTotal, currency, masked = privacyBlur),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isSettlementGroup) trackerColors.income else trackerColors.expense,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = if (isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        AnimatedVisibility(visible = !isCollapsed) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(top = 8.dp),
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                catTxs.forEach { tx ->
                                    val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                                    val splitNote = when {
                                        tx.tripSettledMinor > 0L ->
                                            " • Settled ${MoneyFormat.formatCompact(tx.tripSettledMinor, tx.currency, masked = privacyBlur)} of ${MoneyFormat.formatCompact(tx.amountMinor + tx.tripSettledMinor, tx.currency, masked = privacyBlur)}"
                                        !tx.tripPaidBy.isNullOrBlank() -> " • Paid by ${tx.tripPaidBy}"
                                        !tx.tripSplitWith.isNullOrBlank() && tx.type == TransactionType.INCOME -> " • Paid back"
                                        !tx.tripSplitWith.isNullOrBlank() -> " • Split: ${tx.tripSplitWith}"
                                        else -> ""
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onEditTransaction(tx) }
                                            .padding(horizontal = 4.dp, vertical = 7.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tx.description.ifBlank { tx.categoryName ?: "Expense" },
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${d.format(DateTimeFormatter.ofPattern("dd MMM yy"))} • ${tx.accountName}$splitNote",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = if (tx.type == TransactionType.INCOME) {
                                                "+${MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur)}"
                                            } else {
                                                MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur)
                                            },
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = if (tx.type == TransactionType.INCOME) trackerColors.income else trackerColors.expense,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(filteredTxs, key = { it.id }) { tx ->
                val catColor = Color(tx.categoryColorHex ?: 0xFF03A9F4L)
                val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                val isSettlement = tx.type == TransactionType.INCOME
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
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSettlement) trackerColors.incomeContainer
                                    else catColor.copy(alpha = 0.18f),
                                ),
                        ) {
                            Icon(
                                imageVector = if (isSettlement) Icons.Rounded.Group else CategoryIconCatalog.iconFor(tx.categoryIconKey),
                                contentDescription = null,
                                tint = if (isSettlement) trackerColors.income else catColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.description.ifBlank { tx.categoryName ?: "Expense" },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${d.format(DateTimeFormatter.ofPattern("dd MMM yy"))} • ${tx.categoryName ?: if (isSettlement) "Settle-up" else "Uncategorized"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!tx.tripSplitWith.isNullOrBlank()) {
                                val badgeText = if (isSettlement) {
                                    "Paid back by ${tx.tripSplitWith}"
                                } else if (tx.tripSettledMinor > 0L && tx.tripOwedMinor == 0L) {
                                    "Settled (${MoneyFormat.formatCompact(tx.tripSettledMinor, tx.currency, masked = privacyBlur)} back of ${MoneyFormat.formatCompact(tx.amountMinor + tx.tripSettledMinor, tx.currency, masked = privacyBlur)})"
                                } else if (tx.tripSettledMinor > 0L) {
                                    "For ${tx.tripSplitWith} • Settled ${MoneyFormat.formatCompact(tx.tripSettledMinor, tx.currency, masked = privacyBlur)} • Owes ${MoneyFormat.formatCompact(tx.tripOwedMinor, tx.currency, masked = privacyBlur)}"
                                } else if (tx.tripOwedMinor > 0L) {
                                    "For ${tx.tripSplitWith} • Owes ${MoneyFormat.formatCompact(tx.tripOwedMinor, tx.currency, masked = privacyBlur)}"
                                } else {
                                    "With ${tx.tripSplitWith}"
                                }
                                Spacer(Modifier.height(3.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isSettlement) trackerColors.incomeContainer else MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = if (isSettlement) trackerColors.onIncomeContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isSettlement) {
                                "+${MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur)}"
                            } else {
                                MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur)
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isSettlement) trackerColors.income else trackerColors.expense,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TripMembersTab(
    trip: TripSummary,
    currency: String,
    privacyBlur: Boolean,
    onAddMember: () -> Unit,
    onRemoveMember: (String) -> Unit,
    onSettleMember: (TripMemberBalance) -> Unit,
    onSettleExpenseForMember: (memberName: String, txId: Long, amountMinor: Long) -> Unit,
    onUndoExpenseForMember: (memberName: String, txId: Long) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    var actionTarget by remember { mutableStateOf<Triple<String, TransactionDetailRow, Long>?>(null) }
    val simplifiedTransfers = remember(trip.memberBalances) {
        TripDebtSimplifier.simplify(trip.memberBalances)
    }

    actionTarget?.let { (memberName, tx, remainingShare) ->
        val label = tx.description.ifBlank { tx.categoryName ?: "Expense" }
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text(label) },
            text = {
                Text(
                    text = "$memberName owes ${MoneyFormat.format(remainingShare, tx.currency, masked = privacyBlur)} on this entry. Settle just this expense or edit it?",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSettleExpenseForMember(memberName, tx.id, remainingShare)
                        actionTarget = null
                    },
                ) {
                    Text("Settle ${MoneyFormat.formatCompact(remainingShare, tx.currency, masked = privacyBlur)}")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            actionTarget = null
                            onEditTransaction(tx)
                        },
                    ) { Text("Edit") }
                    TextButton(onClick = { actionTarget = null }) { Text("Cancel") }
                }
            },
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Icon(Icons.Rounded.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Group Members",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Track who owes what on ${trip.tripName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = onAddMember,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add")
                    }
                }
            }
        }

        if (trip.memberBalances.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Add the people on this trip, then turn on Trip Split when logging an expense to share it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        } else {
            if (simplifiedTransfers.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Text(
                                text = "Simplified Settlements (${simplifiedTransfers.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            simplifiedTransfers.forEach { tr ->
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "${tr.from} → ${tr.to}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    Text(
                                        text = MoneyFormat.format(tr.amountMinor, currency, masked = privacyBlur),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            items(trip.memberBalances, key = { it.memberName }) { person ->
                val isExpanded = expanded[person.memberName] == true
                val net = person.netOwedToYouMinor
                val netLabel = when {
                    net > 0L -> "Owes you ${MoneyFormat.format(net, currency, masked = privacyBlur)}"
                    net < 0L -> "You owe ${MoneyFormat.format(-net, currency, masked = privacyBlur)}"
                    else -> "All settled"
                }
                val netColor = when {
                    net > 0L -> trackerColors.expense
                    net < 0L -> trackerColors.income
                    else -> MaterialTheme.colorScheme.primary
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expanded[person.memberName] = !isExpanded }
                                .padding(14.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                            ) {
                                Icon(
                                    Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = person.memberName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = "Paid for them ${MoneyFormat.formatCompact(person.owedByMemberMinor, currency, masked = privacyBlur)} • Back ${MoneyFormat.formatCompact(person.paidBackMinor, currency, masked = privacyBlur)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = netLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = netColor,
                                )
                            }
                            if (net > 0L) {
                                OutlinedButton(
                                    onClick = { onSettleMember(person) },
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Settle")
                                }
                            } else if (person.entries.isEmpty()) {
                                IconButton(onClick = { onRemoveMember(person.memberName) }) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove member",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Icon(
                                if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                            )
                        }

                        AnimatedVisibility(visible = isExpanded && person.entries.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                person.entries.forEach { tx ->
                                    val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                                    val isBack = tx.type == TransactionType.INCOME
                                    val initialShares = TripSettlementEngine.initialMemberShares(
                                        type = tx.type,
                                        tripOwedMinor = tx.tripOwedMinor,
                                        tripSettledMinor = tx.tripSettledMinor,
                                        tripSplitWith = tx.tripSplitWith,
                                        tripSplitShares = tx.tripSplitShares,
                                        tripPaidBy = tx.tripPaidBy,
                                    )
                                    val remainingShares = TripSettlementEngine.remainingMemberShares(
                                        type = tx.type,
                                        tripOwedMinor = tx.tripOwedMinor,
                                        tripSettledMinor = tx.tripSettledMinor,
                                        tripSplitWith = tx.tripSplitWith,
                                        tripSplitShares = tx.tripSplitShares,
                                        tripPaidBy = tx.tripPaidBy,
                                        tripSettledShares = tx.tripSettledShares,
                                    )
                                    val splitCount = tx.tripSplitWith?.split(",")?.count { it.isNotBlank() }?.coerceAtLeast(1) ?: 1
                                    val initialShare = if (isBack) {
                                        (if (tx.tripOwedMinor > 0L) tx.tripOwedMinor else tx.amountMinor) / splitCount
                                    } else {
                                        initialShares.entries.firstOrNull { it.key.equals(person.memberName, ignoreCase = true) }?.value
                                            ?: tx.tripOwedMinor.coerceIn(0L, tx.amountMinor)
                                    }
                                    val remainingShare = if (isBack || !tx.tripPaidBy.isNullOrBlank()) {
                                        0L
                                    } else {
                                        remainingShares.entries.firstOrNull { it.key.equals(person.memberName, ignoreCase = true) }?.value ?: 0L
                                    }
                                    val settledShare = if (isBack || !tx.tripPaidBy.isNullOrBlank()) {
                                        0L
                                    } else {
                                        TripSettlementEngine.settledMemberShares(tx.tripSettledShares)
                                            .entries
                                            .firstOrNull { it.key.equals(person.memberName, ignoreCase = true) }
                                            ?.value ?: 0L
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                if (remainingShare > 0L) {
                                                    actionTarget = Triple(person.memberName, tx, remainingShare)
                                                } else {
                                                    onEditTransaction(tx)
                                                }
                                            }
                                            .padding(vertical = 6.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tx.description.ifBlank { tx.categoryName ?: person.memberName },
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))} • Total ${MoneyFormat.formatCompact(tx.amountMinor, tx.currency, masked = privacyBlur)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (remainingShare > 0L) {
                                            OutlinedButton(
                                                onClick = { onSettleExpenseForMember(person.memberName, tx.id, remainingShare) },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(30.dp),
                                            ) {
                                                Text(
                                                    text = "Settle ${MoneyFormat.formatCompact(remainingShare, tx.currency, masked = privacyBlur)}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    maxLines = 1,
                                                )
                                            }
                                        } else if (!isBack && tx.tripPaidBy.isNullOrBlank() && settledShare > 0L) {
                                            OutlinedButton(
                                                onClick = { onUndoExpenseForMember(person.memberName, tx.id) },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(30.dp),
                                            ) {
                                                Text(
                                                    text = "Undo",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (isBack) {
                                                "+${MoneyFormat.format(initialShare, tx.currency, masked = privacyBlur)}"
                                            } else {
                                                MoneyFormat.format(initialShare, tx.currency, masked = privacyBlur)
                                            },
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = if (isBack) trackerColors.income else trackerColors.expense,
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
internal fun TripCategoryBreakdownItem(
    category: TripCategoryBreakdown,
    transactions: List<TransactionDetailRow>,
    currency: String,
    privacyBlur: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenCategoryPage: () -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
    compact: Boolean = false,
) {
    val trackerColors = LocalTrackerColors.current
    val c = Color(category.colorHex)
    val dayFmt = remember { DateTimeFormatter.ofPattern("dd MMM yy") }

    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onOpenCategoryPage() }
            .padding(vertical = if (compact) 3.dp else 4.dp, horizontal = 2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (compact) {
                Icon(
                    CategoryIconCatalog.iconFor(category.iconKey),
                    contentDescription = null,
                    tint = c,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(c.copy(alpha = 0.18f)),
                ) {
                    Icon(
                        CategoryIconCatalog.iconFor(category.iconKey),
                        contentDescription = null,
                        tint = c,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
            }

            Text(
                text = "${category.categoryName} (${(category.percentage * 100f).roundToInt()}%)",
                style = (if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium)
                    .copy(fontWeight = if (compact) FontWeight.Medium else FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = MoneyFormat.format(category.amountMinor, currency, masked = privacyBlur),
                style = (if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium)
                    .copy(fontWeight = FontWeight.Bold),
                color = trackerColors.expense,
            )
            Spacer(Modifier.width(2.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(if (compact) 28.dp else 32.dp)
                    .clip(CircleShape)
                    .clickable { onToggleExpand() },
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse ${category.categoryName}" else "Expand ${category.categoryName}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(if (compact) 18.dp else 20.dp),
                )
            }
        }

        LinearProgressIndicator(
            progress = { category.percentage.coerceIn(0f, 1f) },
            color = c,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 5.dp else 6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )

        AnimatedVisibility(visible = expanded) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    if (transactions.isEmpty()) {
                        Text(
                            text = "No expenses in this category",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    } else {
                        transactions.forEach { tx ->
                            val txDate = LocalDate.ofEpochDay(tx.dateEpochDay)
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onEditTransaction(tx) }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.description.ifBlank { tx.categoryName ?: "Expense" },
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${txDate.format(dayFmt)} • ${tx.accountName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = trackerColors.expense,
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenCategoryPage() }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "Open ${category.categoryName} expenses",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun TripTimelineRow(
    tx: TransactionDetailRow,
    privacyBlur: Boolean,
    onClick: () -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val isSettlement = tx.type == TransactionType.INCOME
    val catColor = if (isSettlement) trackerColors.income else Color(tx.categoryColorHex ?: 0xFF03A9F4L)
    val detail = when {
        isSettlement && !tx.tripSplitWith.isNullOrBlank() -> "Paid back by ${tx.tripSplitWith}"
        !tx.tripPaidBy.isNullOrBlank() -> "Paid by ${tx.tripPaidBy}"
        tx.tripSettledMinor > 0L && tx.tripOwedMinor == 0L -> "Split with ${tx.tripSplitWith} · settled"
        tx.tripOwedMinor > 0L && !tx.tripSplitWith.isNullOrBlank() ->
            "Split with ${tx.tripSplitWith} · ${MoneyFormat.formatCompact(tx.tripOwedMinor, tx.currency, masked = privacyBlur)} owed"
        else -> tx.categoryName ?: "Uncategorized"
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.18f)),
            ) {
                Icon(
                    imageVector = if (isSettlement) Icons.Rounded.Group else CategoryIconCatalog.iconFor(tx.categoryIconKey),
                    contentDescription = null,
                    tint = catColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.description.ifBlank { tx.categoryName ?: "Expense" },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isSettlement) {
                    "+${MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur)}"
                } else {
                    MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur)
                },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isSettlement) trackerColors.income else trackerColors.expense,
            )
        }
    }
}
