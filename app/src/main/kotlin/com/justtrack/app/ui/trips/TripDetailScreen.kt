package com.justtrack.app.ui.trips

import androidx.compose.animation.animateContentSize
import android.nfc.NfcAdapter
import androidx.compose.material.icons.rounded.Contactless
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
import com.justtrack.app.data.TripExtras
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.SimplifiedTransfer
import com.justtrack.app.domain.TripGroup
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.domain.TripSplitCodec
import com.justtrack.app.domain.TripStand
import com.justtrack.app.domain.TripSummaryFormatter
import com.justtrack.app.domain.TripCategoryBreakdown
import com.justtrack.app.domain.TripMemberBalance
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.domain.needsSharers
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import com.justtrack.app.ui.theme.rememberJustTrackHaptics
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinDayOfWeek
import kotlinx.datetime.toKotlinLocalDate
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
    onReceiveTripJson: (String) -> Boolean = { false },
    extras: TripExtras = TripExtras(),
    settleActions: TripSettleActions = TripSettleActions(),
    savedPlaces: List<com.justtrack.app.data.local.PlaceEntity> = emptyList(),
    onOpenPlaces: () -> Unit = {},
    tripLists: List<com.justtrack.app.ui.todo.PinnedList> = emptyList(),
    onOpenList: (Long) -> Unit = {},
    onMakePacking: (() -> Unit)? = null,
    ticketsCard: (@Composable () -> Unit)? = null,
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

    // Tapping an entry opens its card (split, who still owes); Edit is a tap away from there.
    val editEntry = onEditTransaction
    var cardTxId by remember(trip.tripName) { mutableStateOf<Long?>(null) }
    @Suppress("NAME_SHADOWING")
    val onEditTransaction: (TransactionDetailRow) -> Unit = { cardTxId = it.id }
    cardTxId?.let { id ->
        val tx = allTransactions.firstOrNull { it.id == id }
        if (tx == null) {
            cardTxId = null
        } else {
            TripEntryCard(
                tx = tx,
                masked = privacyBlur,
                onDismiss = { cardTxId = null },
                onEdit = { cardTxId = null; editEntry(tx) },
                onSettle = { member, owed -> haptics.confirm(); onSettleMember(trip.tripName, member, owed, tx.currency, tx.id) },
                onUndo = { member -> haptics.tick(); onUndoMemberExpense(trip.tripName, member, tx.id) },
            )
        }
    }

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
    var settleTarget by remember { mutableStateOf<SimplifiedTransfer?>(null) }
    var showShareMenu by remember { mutableStateOf(false) }
    var showTripUndo by remember { mutableStateOf(false) }
    val tripUndo = recentSettlements.filter { it.tripName.equals(trip.tripName, ignoreCase = true) }
    if (showTripUndo) {
        AlertDialog(
            onDismissRequest = { showTripUndo = false },
            title = { Text("Settled in the last 24 hours") },
            text = {
                if (tripUndo.isEmpty()) {
                    Text("Nothing to undo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    com.justtrack.app.ui.components.RecentUndoStrip(
                        title = "Tap Undo to put the amount back as owed.",
                        entries = tripUndo,
                        onUndo = onUndoRecent,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showTripUndo = false }) { Text("Done") } },
        )
    }
    var showSendTripDialog by remember { mutableStateOf(false) }
    var showTapSyncSheet by remember { mutableStateOf(false) }
    val hasNfc = remember(context) { runCatching { NfcAdapter.getDefaultAdapter(context) != null }.getOrDefault(false) }

    val isActive = trip.tripName.equals(activeTripTag, ignoreCase = true)
    val dateFmt = DateTimeFormatter.ofPattern("dd MMM yy")
    val tripStart = trip.startDate?.toJavaLocalDate()
    val tripEnd = trip.endDate?.toJavaLocalDate()
    val dateRangeText = when {
        tripStart != null && tripEnd != null -> "${tripStart.format(dateFmt)} – ${tripEnd.format(dateFmt)}"
        tripStart != null -> "From ${tripStart.format(dateFmt)}"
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
                com.justtrack.app.data.local.PaymentStore.setSelfName(context, name)
                onSendTrip(trip.tripName, name) { fileName, contents ->
                    if (contents.isBlank()) android.widget.Toast.makeText(context, "Couldn't get the trip ready to send", android.widget.Toast.LENGTH_SHORT).show()
                    else shareTripFile(context, fileName, contents, trip.tripName)
                }
            },
        )
    }

    if (showTapSyncSheet) {
        TripTapSyncSheet(
            tripName = trip.tripName,
            initialSenderName = remember { com.justtrack.app.data.local.PaymentStore.selfName(context).orEmpty() },
            onBuildShare = onSendTrip,
            onReceivedJson = onReceiveTripJson,
            onDismiss = { showTapSyncSheet = false },
            // Same trip as a file, for a friend without NFC. No name yet: the usual Send dialog asks for it.
            onSendFile = { name ->
                if (name.isBlank()) showSendTripDialog = true
                else {
                    com.justtrack.app.data.local.PaymentStore.setSelfName(context, name)
                    onSendTrip(trip.tripName, name) { fileName, contents ->
                        if (contents.isBlank()) android.widget.Toast.makeText(context, "Couldn't get the trip ready to send", android.widget.Toast.LENGTH_SHORT).show()
                        else shareTripFile(context, fileName, contents, trip.tripName)
                    }
                }
            },
        )
    }

    settleTarget?.let { transfer ->
        MarkPaidDialog(
            transfer = transfer,
            tripName = trip.tripName,
            currency = currency,
            onDismiss = { settleTarget = null },
            onConfirm = { minor ->
                haptics.confirm()
                settleActions.onPaid(transfer.from, transfer.to, minor)
                settleTarget = null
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
                                text = { Text("Send update") },
                                onClick = {
                                    showShareMenu = false
                                    showSendTripDialog = true
                                },
                            )
                            if (hasNfc) {
                                DropdownMenuItem(
                                    text = { Text("Tap to sync") },
                                    leadingIcon = { Icon(Icons.Rounded.Contactless, contentDescription = null) },
                                    onClick = {
                                        showShareMenu = false
                                        showTapSyncSheet = true
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Share summary") },
                                onClick = {
                                    showShareMenu = false
                                    val summaryText = TripSummaryFormatter.buildWhatsAppSummary(
                                        trip,
                                        currency,
                                        masked = privacyBlur,
                                        throughYou = extras.settlesThroughYou(trip.tripName),
                                        payTo = { payIdFor(context, it) },
                                    )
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
                            DropdownMenuItem(
                                text = { Text(if (tripUndo.isEmpty()) "Undo a settle" else "Undo a settle (${tripUndo.size})") },
                                onClick = {
                                    showShareMenu = false
                                    showTripUndo = true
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
                    savedPlaces = savedPlaces,
                    onOpenPlaces = onOpenPlaces,
                    tripLists = tripLists,
                    onOpenList = onOpenList,
                    onMakePacking = onMakePacking,
                    ticketsCard = ticketsCard,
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
                    boughtFor = remember(allTransactions, trip.tripName) {
                        allTransactions.filter { it.boughtForTrip.equals(trip.tripName, ignoreCase = true) }.sortedByDescending { it.dateEpochDay }
                    },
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
                    extras = extras,
                    settleActions = settleActions,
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
    savedPlaces: List<com.justtrack.app.data.local.PlaceEntity>,
    onOpenPlaces: () -> Unit,
    tripLists: List<com.justtrack.app.ui.todo.PinnedList> = emptyList(),
    onOpenList: (Long) -> Unit = {},
    onMakePacking: (() -> Unit)? = null,
    boughtFor: List<TransactionDetailRow> = emptyList(),
    ticketsCard: (@Composable () -> Unit)? = null,
) {
    val trackerColors = LocalTrackerColors.current
    val expandedCategories = remember(trip.tripName) { mutableStateMapOf<String, Boolean>() }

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
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Your share",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = MoneyFormat.format(trip.yourNetSpentMinor, currency, masked = privacyBlur),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                        if (trip.group.you.netMinor < 0L) {
                            Text(
                                text = "${MoneyFormat.formatCompact(-trip.group.you.netMinor, currency, masked = privacyBlur)} to pay",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = trackerColors.expense,
                            )
                        }
                        if (trip.totalOwedToYouMinor > 0L) {
                            Text(
                                text = "${MoneyFormat.formatCompact(trip.totalOwedToYouMinor, currency, masked = privacyBlur)} to collect",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = trackerColors.income,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenMembers() }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Text(
                        text = "Trip total ${MoneyFormat.formatCompact(trip.totalSpentMinor, currency, masked = privacyBlur)} · " +
                            "${MoneyFormat.formatCompact(trip.dailyAverageMinor, currency, masked = privacyBlur)} a day",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    val budget = trip.budgetMinor
                    if (budget != null && budget > 0L) {
                        val ratio = (trip.yourNetSpentMinor.toFloat() / budget.toFloat()).coerceIn(0f, 1f)
                        val pct = ((trip.yourNetSpentMinor.toFloat() / budget.toFloat()) * 100f).roundToInt()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "$pct% of ${MoneyFormat.formatCompact(budget, currency, masked = privacyBlur)} budget",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pct > 100) trackerColors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LinearProgressIndicator(
                                progress = { ratio },
                                color = if (pct > 100) trackerColors.expense else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }
            }
        }

        if (trip.transactions.any { it.needsSharers }) {
            item { NeedsSharersLine(trip.transactions, privacyBlur, onEditTransaction) }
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

        if (ticketsCard != null) item { ticketsCard() }
        if (tripLists.isNotEmpty() || onMakePacking != null) {
            item { com.justtrack.app.ui.todo.TripListsCard(tripLists, onOpenList, onMakePacking) }
        }
        if (savedPlaces.isNotEmpty()) {
            item { com.justtrack.app.ui.places.SavedPlacesCard(savedPlaces, onOpenPlaces) }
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
                                text = "Where it went",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                        TextButton(onClick = onTagPastPayments) {
                            Text("Tag past")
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
                            text = "Day by day",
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
                                        text = date.toJavaLocalDate().format(dayFmt),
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
                                text = "Biggest expense",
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
        if (boughtFor.isNotEmpty()) {
            item(key = "bought-for") { BoughtForTripCard(boughtFor, currency, privacyBlur, onEditTransaction) }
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
                else -> tx.tripPaidBy.equals(selectedMember, ignoreCase = true) ||
                    tx.tripSplitWith?.split(",")?.any { it.trim().equals(selectedMember, ignoreCase = true) } == true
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
    val tripStartEpoch = trip.startDate?.toEpochDays()
    val tripEndEpoch = trip.endDate?.toEpochDays()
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
                            val dayEpoch = chartBars[barIndex].first.toEpochDays()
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
                                        !tx.tripPaidBy.isNullOrBlank() -> " • ${payerNote(tx, privacyBlur)}"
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
                                                text = "${d.format(DateTimeFormatter.ofPattern("dd MMM yy"))}${if (tx.tripPaidBy.isNullOrBlank()) " • ${tx.accountName}" else ""}$splitNote",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        com.justtrack.app.ui.components.ViaBadge(tx.via)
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
                                } else if (!tx.tripPaidBy.isNullOrBlank()) {
                                    payerNote(tx, privacyBlur)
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
                        com.justtrack.app.ui.components.ViaBadge(tx.via)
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
    onSettleMember: (SimplifiedTransfer) -> Unit,
    extras: TripExtras,
    settleActions: TripSettleActions,
    onSettleExpenseForMember: (memberName: String, txId: Long, amountMinor: Long) -> Unit,
    onUndoExpenseForMember: (memberName: String, txId: Long) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    var actionTarget by remember { mutableStateOf<Triple<String, TransactionDetailRow, Long>?>(null) }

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
            item {
                TripSettleUpCard(
                    trip = trip,
                    currency = currency,
                    privacyBlur = privacyBlur,
                    throughYou = extras.settlesThroughYou(trip.tripName),
                    actions = settleActions,
                )
            }
            if (trip.transactions.any { it.needsSharers }) {
                item { NeedsSharersLine(trip.transactions, privacyBlur, onEditTransaction) }
            }
            item(key = "you-stand") {
                val y = trip.group.you
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf(
                            "You paid" to MoneyFormat.format(y.paidMinor, currency, masked = privacyBlur),
                            "Your share" to MoneyFormat.format(y.shareMinor, currency, masked = privacyBlur),
                            (if (y.netMinor < 0L) "You owe" else "You get back") to MoneyFormat.format(kotlin.math.abs(y.netMinor), currency, masked = privacyBlur),
                        ).forEach { (l, v) ->
                            Column(Modifier.weight(1f)) {
                                Text(l, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(v, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
            }
            items(trip.memberBalances, key = { it.memberName }) { person ->
                val isExpanded = expanded[person.memberName] == true
                val stand = trip.group.stand(person.memberName) ?: TripStand(person.memberName, 0L, 0L, 0L)
                val net = stand.netMinor
                val netLabel = when {
                    net < 0L -> "Owes ${MoneyFormat.format(-net, currency, masked = privacyBlur)}"
                    net > 0L -> "Gets back ${MoneyFormat.format(net, currency, masked = privacyBlur)}"
                    else -> "All settled"
                }
                val netColor = when {
                    net < 0L -> trackerColors.expense
                    net > 0L -> trackerColors.income
                    else -> MaterialTheme.colorScheme.primary
                }
                // What they can pay you directly without paying more than they owe the group.
                val toYou = minOf(person.netOwedToYouMinor, -net)
                val hasLeft = extras.hasLeft(trip.tripName, person.memberName)
                val uninvolved = person.entries.isEmpty() && stand.paidMinor == 0L && stand.shareMinor == 0L && net == 0L &&
                    trip.group.payments.none { it.fromName.equals(person.memberName, true) || it.toName.equals(person.memberName, true) }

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
                                    text = (if (hasLeft) "Left early • " else "") +
                                        "Paid ${MoneyFormat.formatCompact(stand.paidMinor, currency, masked = privacyBlur)} • Their share ${MoneyFormat.formatCompact(stand.shareMinor, currency, masked = privacyBlur)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = netLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = netColor,
                                )
                            }
                            if (toYou > 0L) {
                                OutlinedButton(
                                    onClick = { onSettleMember(SimplifiedTransfer(person.memberName, TripGroup.YOU, toYou)) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Settle")
                                }
                            }
                            Box {
                                var menuOpen by remember { mutableStateOf(false) }
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(
                                        Icons.Rounded.MoreVert,
                                        contentDescription = "More for ${person.memberName}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                val ctx = androidx.compose.ui.platform.LocalContext.current
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Send them their share") },
                                        onClick = {
                                            menuOpen = false
                                            val me = com.justtrack.app.data.local.PaymentStore.selfName(ctx) ?: "me"
                                            fun who(n: String) = if (n == TripGroup.YOU) me else n
                                            fun m(v: Long) = MoneyFormat.format(v, currency)
                                            val lines = trip.group.transfers().filter { it.from.equals(person.memberName, true) || it.to.equals(person.memberName, true) }
                                                .map { t -> if (t.from.equals(person.memberName, true)) "• You pay ${who(t.to)} ${m(t.amountMinor)}" else "• ${who(t.from)} pays you ${m(t.amountMinor)}" }
                                            val text = buildString {
                                                appendLine("${trip.tripName}: your part, ${person.memberName}")
                                                appendLine("You paid ${m(stand.paidMinor)}. Your share ${m(stand.shareMinor)}.")
                                                appendLine(if (net < 0L) "You owe ${m(-net)} in all:" else if (net > 0L) "You get back ${m(net)}:" else "You're all settled.")
                                                lines.forEach { appendLine(it) }
                                                val upi = com.justtrack.app.data.local.PaymentStore.handle(ctx)
                                                if (upi != null && lines.any { it.contains("You pay $me") }) appendLine("Pay me on UPI: $upi")
                                            }.trim()
                                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
                                            ctx.startActivity(android.content.Intent.createChooser(send, "Send to ${person.memberName}"))
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (hasLeft) "Back on the trip" else "Left early") },
                                        onClick = {
                                            menuOpen = false
                                            settleActions.onLeftEarly(person.memberName, !hasLeft)
                                        },
                                    )
                                    if (uninvolved) {
                                        DropdownMenuItem(
                                            text = { Text("Remove") },
                                            onClick = {
                                                menuOpen = false
                                                onRemoveMember(person.memberName)
                                            },
                                        )
                                    }
                                }
                            }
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
                                com.justtrack.app.ui.components.ViaBadge(tx.via)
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


private fun payerNote(tx: TransactionDetailRow, privacyBlur: Boolean): String = when {
    tx.tripOwedMinor > 0L -> "Paid by ${tx.tripPaidBy} · your share ${MoneyFormat.formatCompact(tx.tripOwedMinor, tx.currency, masked = privacyBlur)}"
    tx.needsSharers -> "Paid by ${tx.tripPaidBy}"
    else -> "Paid by ${tx.tripPaidBy} for ${TripSplitCodec.decodeShares(tx.tripSplitShares).keys.joinToString(", ")}"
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
        !tx.tripPaidBy.isNullOrBlank() -> payerNote(tx, privacyBlur)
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
            com.justtrack.app.ui.components.ViaBadge(tx.via)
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

/**
 * What you bought for the trip, like trekking shoes: your own spending, apart from the trip's
 * total and split. One quiet row at the bottom; tap to see the things.
 */
@Composable
private fun BoughtForTripCard(
    rows: List<TransactionDetailRow>,
    currency: String,
    privacyBlur: Boolean,
    onEdit: (TransactionDetailRow) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.animateContentSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Bought for this trip", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(
                        "${rows.size} thing${if (rows.size == 1) "" else "s"} · not in the trip's total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    MoneyFormat.format(rows.filter { it.currency == currency }.sumOf { it.amountMinor }, currency, masked = privacyBlur),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Icon(
                    if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (open) "Hide" else "Show",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp).size(20.dp),
                )
            }
            if (open) rows.forEach { tx ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEdit(tx) }
                        .padding(start = 16.dp, end = 40.dp, top = 6.dp, bottom = 6.dp),
                ) {
                    Text(
                        tx.description.ifBlank { tx.categoryName ?: "Expense" },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        java.time.LocalDate.ofEpochDay(tx.dateEpochDay).format(java.time.format.DateTimeFormatter.ofPattern("d MMM")),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Text(MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (open) Spacer(Modifier.height(8.dp))
        }
    }
}
