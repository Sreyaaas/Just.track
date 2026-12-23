package com.justtrack.app.ui.trips

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import com.justtrack.app.ui.tickets.toSend
import com.justtrack.app.data.TripExtras
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.domain.SimplifiedTransfer
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.domain.TripSummaryFormatter
import com.justtrack.app.domain.needsSharers
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import com.justtrack.app.ui.theme.rememberJustTrackHaptics
import java.time.format.DateTimeFormatter
import kotlinx.datetime.toJavaLocalDate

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
    onSaveTrip: (TripEntity, previousName: String?, activateTripMode: Boolean, cover: String?) -> Unit,
    onArchiveTrip: (TripEntity) -> Unit,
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
    syncedFrom: String? = null,
    onUndoSync: () -> Unit = {},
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
    var showBetween by remember { mutableStateOf(false) }
    var showChat by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    if (showGuide) TripGuide { showGuide = false }
    val cashPots = remember(trip, extras, currency) {
        com.justtrack.app.domain.TripCash.pots(trip.transactions, trip.group.payments, extras.cashBillsIn(trip.tripName), currency)
    }
    if (showBetween) TripBetweenSheet(
        members = trip.members, left = extras.leftEarly(trip.tripName), currency = currency, accounts = settleActions.accounts,
        onDismiss = { showBetween = false }, onChat = { showBetween = false; showChat = true },
        onSave = { bills, gave, people, account -> haptics.confirm(); settleActions.onBetween(bills, gave, people, account) },
    )
    if (showChat) TripChatSheet(
        members = trip.members, me = com.justtrack.app.data.local.PaymentStore.run { tripSelf(context, trip.tripName) ?: selfName(context) }.orEmpty(), currency = currency,
        onDismiss = { showChat = false }, onSave = { bills, gave, people, account -> haptics.confirm(); settleActions.onBetween(bills, gave, people, account) },
    )
    var showTapSyncSheet by remember { mutableStateOf(false) }
    val canTap = remember(context) { NearbyTap.canTap(context) }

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
            currency = currency,
            known = remember(allTransactions) { peopleFromTrips(allTransactions) },
            onDismiss = { showEditTripDialog = false },
            onSave = { entity, prevName, activate, cover ->
                onSaveTrip(entity, prevName, activate, cover)
                showEditTripDialog = false
            },
            onArchive = { entity ->
                onArchiveTrip(entity)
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

    // The trip's tickets, to send along when asked. Only while Tickets is on.
    val wallet by com.justtrack.app.ui.tickets.TicketStore.flow(context).collectAsState()
    val tripTickets = if (ticketsCard == null) emptyList() else wallet.orEmpty().filter { it.tripId == trip.tripEntity.id }
    var ticketsToo by remember(trip.tripEntity.id) { mutableStateOf(emptySet<Long>()) }
    val sendWithTickets: (String, String, (String, String) -> Unit) -> Unit = { name, sender, ready ->
        val going = tripTickets.filter { it.id in ticketsToo }.map { it.toSend() }
        onSendTrip(name, sender) { fileName, contents -> ready(fileName, com.justtrack.app.domain.TripShare.withTickets(contents, going)) }
    }
    if (showSendTripDialog) {
        SendTripDialog(
            tripName = trip.tripName,
            initialName = remember { com.justtrack.app.data.local.PaymentStore.selfName(context).orEmpty() },
            onDismiss = { showSendTripDialog = false; ticketsToo = emptySet() },
            extra = { com.justtrack.app.ui.tickets.TripTicketsToo(tripTickets, ticketsToo) { ticketsToo = it } },
            onSend = { name ->
                showSendTripDialog = false
                com.justtrack.app.data.local.PaymentStore.setSelfName(context, name)
                sendWithTickets(trip.tripName, name) { fileName, contents ->
                    ticketsToo = emptySet()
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
            onBuildShare = sendWithTickets,
            extraKey = ticketsToo,
            extra = if (tripTickets.isEmpty()) null else ({ com.justtrack.app.ui.tickets.TripTicketsToo(tripTickets, ticketsToo) { ticketsToo = it } }),
            onReceivedJson = onReceiveTripJson,
            onDismiss = { showTapSyncSheet = false; if (!showSendTripDialog) ticketsToo = emptySet() },
            // Same trip as a file, for a friend without NFC. No name yet: the usual Send dialog asks for it.
            onSendFile = { name ->
                if (name.isBlank()) showSendTripDialog = true
                else {
                    com.justtrack.app.data.local.PaymentStore.setSelfName(context, name)
                    sendWithTickets(trip.tripName, name) { fileName, contents ->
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

    if (showShareMenu) TripMenu(
        trip = trip,
        canTap = canTap,
        undoable = tripUndo.size,
        onDismiss = { showShareMenu = false },
        onSummary = {
            val summaryText = TripSummaryFormatter.buildWhatsAppSummary(
                trip,
                currency,
                masked = privacyBlur,
                throughYou = extras.settlesThroughYou(trip.tripName),
                payTo = { payIdFor(context, it) },
                myName = com.justtrack.app.data.local.PaymentStore.run { tripSelf(context, trip.tripName) ?: selfName(context) },
                cash = cashPots,
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, summaryText)
            }
            com.justtrack.app.ui.theme.Buzz.sending(context)
            context.startActivity(Intent.createChooser(sendIntent, "Share ${trip.tripName}"))
        },
        onSend = { showSendTripDialog = true },
        onTap = { showTapSyncSheet = true },
        onEdit = { showEditTripDialog = true },
        onPastPayments = { showPastPaymentsPicker = true },
        onSavings = { showSavingsGoalDialog = true },
        onUndo = { showTripUndo = true },
        syncedFrom = syncedFrom,
        onUndoSync = onUndoSync,
        onGuide = { showGuide = true },
    )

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
                    IconButton(onClick = { haptics.tick(); showShareMenu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "More") }
                },
            )
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (trip.members.isNotEmpty()) androidx.compose.material3.SmallFloatingActionButton(
                    onClick = { haptics.click(); showBetween = true },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ) { Icon(Icons.Rounded.Group, contentDescription = "Someone else paid, or gave money") }
                FloatingActionButton(
                    onClick = {
                        haptics.click()
                        onAddTripExpense(trip.tripName)
                    },
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Trip Expense")
                }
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
                    cashCard = if (trip.members.isEmpty()) null else ({ TripCashCard(trip, cashPots, currency, privacyBlur, settleActions) { showGuide = true } }),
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
                        onSettleMember(trip.tripName, memberName, amountMinor, allTransactions.firstOrNull { it.id == txId }?.currency ?: currency, txId)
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
    cashCard: (@Composable () -> Unit)? = null,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 156.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "hero") { TripHero(trip) }
        item(key = "money") { TripMoneyCard(trip, currency, privacyBlur, onOpenMembers) }
        if (cashCard != null) item(key = "cash") { cashCard() }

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

        item(key = "where") {
            Column {
                TripPartTitle("Where your share went", "Add past payments", onTagPastPayments)
                if (trip.categories.isEmpty()) Text("Nothing spent yet. Tap + to add the first one.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else TripCategoryTiles(trip.categories, currency, privacyBlur, onCategoryTap)
            }
        }
        if (trip.dailySpendBars.isNotEmpty()) item(key = "days") {
            Column {
                TripPartTitle("Your share, day by day")
                TripDayTrail(trip, currency, privacyBlur, onEditTransaction)
            }
        }
        val awards = com.justtrack.app.domain.TripAwards.of(trip, currency)
        if (awards.isNotEmpty()) item(key = "awards") { TripAwardsCard(awards, currency, privacyBlur) { trip.biggestExpense?.let(onEditTransaction) } }
        else trip.biggestExpense?.let { big -> item(key = "biggest") { BiggestCard(big, privacyBlur) { onEditTransaction(big) } } }
        if (boughtFor.isNotEmpty()) item(key = "bought-for") { TripBag(boughtFor, currency, privacyBlur, onEditTransaction) }
    }
}
