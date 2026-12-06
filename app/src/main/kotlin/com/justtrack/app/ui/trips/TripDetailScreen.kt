package com.justtrack.app.ui.trips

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.justtrack.app.ui.TripMemberBalance
import com.justtrack.app.ui.TripSummary
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import com.justtrack.app.ui.theme.rememberJustTrackHaptics
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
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
    onSettleMember: (tripName: String, memberName: String, amountMinor: Long, currency: String) -> Unit,
    onAssignPastPayments: (List<Long>, String) -> Unit,
    onAddTripExpense: (String) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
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

    var selectedTab by remember(trip.tripName, initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var selectedCategoryFilter by remember(trip.tripName, initialCategory) { mutableStateOf(initialCategory) }
    var selectedMemberFilter by remember(trip.tripName) { mutableStateOf<String?>(null) }

    var showEditTripDialog by remember { mutableStateOf(false) }
    var showPastPaymentsPicker by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var settleTarget by remember { mutableStateOf<TripMemberBalance?>(null) }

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
                    label = { Text("Friend's name (e.g. Sourav)") },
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
                    Text(
                        text = "Record how much ${member.memberName} paid you back for ${trip.tripName}.",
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
                        onSettleMember(trip.tripName, member.memberName, minor, currency)
                        settleTarget = null
                    },
                ) { Text("Record Payment") }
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
                    FilterChip(
                        selected = isActive,
                        onClick = {
                            haptics.tick()
                            onSetActiveTrip(if (isActive) null else trip.tripName)
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.FlightTakeoff, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(if (isActive) "Active" else "Activate") },
                    )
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
                2 -> TripMembersTab(
                    trip = trip,
                    currency = currency,
                    privacyBlur = privacyBlur,
                    onAddMember = { showAddMemberDialog = true },
                    onRemoveMember = { memberName ->
                        val updated = trip.members.filterNot { it.equals(memberName, ignoreCase = true) }
                        onUpdateMembers(trip.tripEntity, updated)
                    },
                    onSettleMember = { settleTarget = it },
                    onEditTransaction = onEditTransaction,
                )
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
) {
    val trackerColors = LocalTrackerColors.current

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
                                text = "Total Trip Paid",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                            )
                            Text(
                                text = MoneyFormat.format(trip.totalSpentMinor, currency, masked = privacyBlur),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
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

        // Category Breakdown (Tap any row -> opens Expenses filtered to that category!)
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
                            text = "No expenses tagged yet. Tap + below to log a trip expense or tap 'Tag Past'.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        trip.categories.forEach { cat ->
                            val c = Color(cat.colorHex)
                            Column(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onCategoryTap(cat.categoryName) }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(c.copy(alpha = 0.18f)),
                                    ) {
                                        Icon(
                                            CategoryIconCatalog.iconFor(cat.iconKey),
                                            contentDescription = null,
                                            tint = c,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "${cat.categoryName} (${(cat.percentage * 100f).roundToInt()}%)",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = MoneyFormat.format(cat.amountMinor, currency, masked = privacyBlur),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = trackerColors.expense,
                                    )
                                    Icon(
                                        Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { cat.percentage.coerceIn(0f, 1f) },
                                    color = c,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                )
                            }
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
    val filteredTxs = remember(trip.transactions, selectedCategory, selectedMember) {
        trip.transactions.filter { tx ->
            val catOk = selectedCategory == null ||
                (tx.categoryName ?: "Uncategorized").equals(selectedCategory, ignoreCase = true)
            val memOk = when (selectedMember) {
                null -> true
                "__PERSONAL__" -> tx.tripSplitWith.isNullOrBlank()
                else -> tx.tripSplitWith?.split(",")?.any { it.trim().equals(selectedMember, ignoreCase = true) } == true
            }
            catOk && memOk
        }
    }
    val filteredTotal = filteredTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // Category filter chips
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All Categories") },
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
        }

        // Member filter chips (if members exist)
        if (trip.members.isNotEmpty()) {
            item {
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
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text(member) },
                        )
                    }
                }
            }
        }

        // Summary + Tag Past button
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
                )
                TextButton(onClick = onTagPastPayments) {
                    Text("+ Tag Past")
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
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val expanded = remember { mutableStateMapOf<String, Boolean>() }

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
                        text = "Traveling with friends? Tap 'Add' above to add trip members, then use the 'Trip Split' toggle when logging expenses.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        } else {
            items(trip.memberBalances, key = { it.memberName }) { person ->
                val isExpanded = expanded[person.memberName] == true
                val net = person.netOwedToYouMinor
                val netLabel = when {
                    net > 0L -> "Owes you ${MoneyFormat.format(net, currency, masked = privacyBlur)}"
                    net < 0L -> "Paid ${MoneyFormat.format(-net, currency, masked = privacyBlur)} extra"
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
                                    val splitCount = tx.tripSplitWith?.split(",")?.count { it.isNotBlank() }?.coerceAtLeast(1) ?: 1
                                    val memberShare = if (isBack) {
                                        (if (tx.tripOwedMinor > 0L) tx.tripOwedMinor else tx.amountMinor) / splitCount
                                    } else {
                                        tx.tripOwedMinor / splitCount
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onEditTransaction(tx) }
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
                                        Text(
                                            text = if (isBack) {
                                                "+${MoneyFormat.format(memberShare, tx.currency, masked = privacyBlur)}"
                                            } else {
                                                MoneyFormat.format(memberShare, tx.currency, masked = privacyBlur)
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
