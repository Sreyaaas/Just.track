package com.justtrack.app.ui.subscriptions

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.ui.components.sheetScroll
import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.UndoKind
import com.justtrack.app.ui.components.BrandLogoImage
import com.justtrack.app.ui.components.brandLogoFor
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.Checkbox
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RecurringBillKind
import com.justtrack.app.data.local.RefundEntity
import com.justtrack.app.data.local.UndoEntry
import com.justtrack.app.domain.BillingCycleHelper
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.components.RecentUndoStrip
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private enum class BillFilterTab(val label: String) {
    ALL("All"),
    SUBSCRIPTIONS("Subscriptions"),
    BILLS("Bills"),
    RECHARGES("Recharges"),
    REFUNDS("Refunds"),
    RETURNS("Returns"),
}

private enum class DueGroup(val title: String) {
    OVERDUE("Overdue"),
    TRIALS("Free trials"),
    THIS_WEEK("Due this week"),
    THIS_MONTH("Later this month"),
    PAID("Paid"),
    UPCOMING("Upcoming"),
    PAUSED("Paused"),
}

/** Whether the bill was paid for the cycle it's in now (and isn't due yet). */
internal fun isPaidThisCycle(bill: RecurringBillEntity, todayEpoch: Long): Boolean {
    val paid = bill.lastPaidEpochDay ?: return false
    if (bill.nextDueEpochDay <= todayEpoch) return false
    return paid >= BillingCycleHelper.cycleStart(bill)
}

internal fun paidLabel(bill: RecurringBillEntity): String =
    if (bill.kind == RecurringBillKind.RECHARGE) "Recharged" else paidLabel(bill.billingCycle)

/** The real logo for a bill: its operator for a recharge, otherwise the brand named in it. */
internal fun billLogo(bill: RecurringBillEntity): com.justtrack.app.ui.components.BrandLogo? =
    com.justtrack.app.domain.RechargeOperator.of(bill.rechargeOperator)?.let { com.justtrack.app.ui.components.operatorLogo(it) }
        ?: brandLogoFor(bill.name, bill.notes)

/** How often it comes round, said the way the bill says it: "28 days" for a recharge. */
internal fun cycleText(bill: RecurringBillEntity): String =
    bill.validityDays?.let { com.justtrack.app.domain.Recharges.validityText(it) } ?: bill.billingCycle.label

internal fun paidLabel(cycle: BillingCycle): String = when (cycle) {
    BillingCycle.WEEKLY -> "Paid this week"
    BillingCycle.MONTHLY -> "Paid this month"
    BillingCycle.QUARTERLY -> "Paid this quarter"
    BillingCycle.YEARLY -> "Paid this year"
}

private fun dueGroupOf(bill: RecurringBillEntity, today: LocalDate): DueGroup {
    if (!bill.isActive) return DueGroup.PAUSED
    if (bill.isTrial) return DueGroup.TRIALS
    val days = bill.nextDueEpochDay - today.toEpochDay()
    val due = LocalDate.ofEpochDay(bill.nextDueEpochDay)
    return when {
        days < 0L -> DueGroup.OVERDUE
        days <= 7L -> DueGroup.THIS_WEEK
        isPaidThisCycle(bill, today.toEpochDay()) -> DueGroup.PAID
        due.year == today.year && due.month == today.month -> DueGroup.THIS_MONTH
        else -> DueGroup.UPCOMING
    }
}

private fun countdownLabel(daysLeft: Long): String = when {
    daysLeft < -1L -> "${-daysLeft} days late"
    daysLeft == -1L -> "1 day late"
    daysLeft == 0L -> "Due today"
    daysLeft == 1L -> "Due tomorrow"
    else -> "In $daysLeft days"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SubscriptionsScreen(
    bills: List<RecurringBillEntity>,
    categories: List<CategoryEntity>,
    currency: String,
    defaultAccountId: Long,
    onBack: () -> Unit,
    onSaveBill: (RecurringBillEntity, Long?) -> Unit,
    onDeleteBill: (Long, Boolean) -> Unit,
    onMarkPaid: (RecurringBillEntity) -> Unit,
    onSkipCycle: (RecurringBillEntity) -> Unit = {},
    onSetActive: (RecurringBillEntity, Boolean) -> Unit = { _, _ -> },
    onCancelTrial: (RecurringBillEntity) -> Unit = {},
    onKeepTrial: (RecurringBillEntity) -> Unit = {},
    refunds: List<RefundEntity> = emptyList(),
    onSaveRefund: (RefundEntity) -> Unit = {},
    onDeleteRefund: (RefundEntity) -> Unit = {},
    onRefundCame: (RefundEntity) -> Unit = {},
    onRefundCameDontLog: (RefundEntity) -> Unit = {},
    recentActions: List<UndoEntry> = emptyList(),
    onUndo: (Long) -> Unit = {},
    payments: List<TransactionEntity> = emptyList(),
    /** Returns (personal build): the block shown under All and Returns, and how to add one. */
    returnsSection: (@Composable () -> Unit)? = null,
    onAddReturn: (() -> Unit)? = null,
) {
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    var filterTab by remember { mutableStateOf(BillFilterTab.ALL) }
    var editingBill by remember { mutableStateOf<RecurringBillEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<RecurringBillEntity?>(null) }
    var detailsBill by remember { mutableStateOf<RecurringBillEntity?>(null) }
    var showPaused by remember { mutableStateOf(false) }
    var showReceived by remember { mutableStateOf(false) }
    var newTrial by remember { mutableStateOf(false) }
    var addMenu by remember { mutableStateOf(false) }
    var topMenu by remember { mutableStateOf(false) }
    var editingRefund by remember { mutableStateOf<RefundEntity?>(null) }
    var showRefundEditor by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val todayEpoch = today.toEpochDay()
    val activeBills = remember(bills) { bills.filter { it.isActive } }
    // A trial costs nothing until it's kept.
    val (trials, paying) = remember(activeBills) { activeBills.partition { it.isTrial } }
    val monthlyTotal = remember(paying) { paying.sumOf { BillingCycleHelper.monthlyEquivalentMinor(it) } }
    val yearlyTotal = remember(paying) { paying.sumOf { BillingCycleHelper.yearlyEquivalentMinor(it) } }
    val (waitingRefunds, receivedRefunds) = remember(refunds) { refunds.partition { it.receivedEpochDay == null } }
    val showRefunds = filterTab == BillFilterTab.ALL || filterTab == BillFilterTab.REFUNDS
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    val paymentsByBill = remember(payments) { payments.groupBy { it.billId } }

    val filteredBills = remember(bills, filterTab) {
        when (filterTab) {
            BillFilterTab.ALL -> bills
            BillFilterTab.SUBSCRIPTIONS -> bills.filter { it.kind == RecurringBillKind.SUBSCRIPTION }
            BillFilterTab.BILLS -> bills.filter { it.kind == RecurringBillKind.RECURRING_BILL }
            BillFilterTab.RECHARGES -> bills.filter { it.kind == RecurringBillKind.RECHARGE }
            BillFilterTab.REFUNDS, BillFilterTab.RETURNS -> emptyList()
        }
    }
    val grouped = remember(filteredBills, today) {
        filteredBills
            .sortedBy { it.nextDueEpochDay }
            .groupBy { dueGroupOf(it, today) }
            .toSortedMap(compareBy { it.ordinal })
    }

    fun openRefund(refund: RefundEntity?) {
        editingRefund = refund
        showRefundEditor = true
    }

    fun openEditor(bill: RecurringBillEntity?, trial: Boolean = false) {
        editingBill = bill
        newTrial = trial
        showEditor = true
    }

    if (showEditor) {
        RecurringBillEditorSheet(
            initial = editingBill,
            startAsTrial = newTrial,
            categories = categories.filter { it.type == CategoryType.EXPENSE },
            currency = currency,
            defaultAccountId = defaultAccountId,
            onDismiss = { showEditor = false },
            onSave = { bill, paidOn ->
                onSaveBill(bill, paidOn)
                showEditor = false
            },
            onDelete = { bill ->
                showEditor = false
                confirmDelete = bill
            },
        )
    }

    if (showRefundEditor) {
        RefundEditorSheet(
            initial = editingRefund,
            currency = currency,
            onDismiss = { showRefundEditor = false },
            onSave = { onSaveRefund(it); showRefundEditor = false },
            onDelete = { onDeleteRefund(it); showRefundEditor = false },
            onNotReceived = { onSaveRefund(it.copy(receivedEpochDay = null)); showRefundEditor = false },
        )
    }

    // A recharge is done in the operator's or a payment app: open it, then offer to log it on coming back.
    var rechargeFor by remember { mutableStateOf<RecurringBillEntity?>(null) }
    var waitingBack by remember { mutableStateOf<RecurringBillEntity?>(null) }
    var askLog by remember { mutableStateOf<RecurringBillEntity?>(null) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val watcher = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && waitingBack != null) { askLog = waitingBack; waitingBack = null }
        }
        lifecycle.addObserver(watcher)
        onDispose { lifecycle.removeObserver(watcher) }
    }
    fun payOrRecharge(bill: RecurringBillEntity) {
        if (bill.kind == RecurringBillKind.RECHARGE) rechargeFor = bill else onMarkPaid(bill)
    }
    rechargeFor?.let { bill ->
        RechargeAppSheet(
            bill = bill,
            onDismiss = { rechargeFor = null },
            onOpened = { waitingBack = bill; rechargeFor = null },
            onJustLog = { rechargeFor = null; onMarkPaid(bill) },
        )
    }
    askLog?.let { bill ->
        AlertDialog(
            onDismissRequest = { askLog = null },
            title = { Text("Recharged ${bill.name}?") },
            text = { Text("Log ${MoneyFormat.format(bill.amountMinor, bill.currency)} and move the run-out day on by ${cycleText(bill)}. You can change the amount before saving.") },
            confirmButton = { TextButton(onClick = { askLog = null; onMarkPaid(bill) }) { Text("Log it") } },
            dismissButton = { TextButton(onClick = { askLog = null }) { Text("Not yet") } },
        )
    }

    detailsBill?.let { shown ->
        // Follow the live bill, so paying from the sheet updates it.
        val bill = bills.firstOrNull { it.id == shown.id }
        if (bill == null) {
            detailsBill = null
        } else {
            BillDetailsSheet(
                bill = bill,
                category = bill.categoryId?.let { categoryById[it] },
                payments = paymentsByBill[bill.id].orEmpty(),
                todayEpoch = todayEpoch,
                masked = privacyBlur,
                onDismiss = { detailsBill = null },
                onPay = { detailsBill = null; payOrRecharge(bill) },
                onSkip = { onSkipCycle(bill) },
                onEdit = { detailsBill = null; openEditor(bill) },
                onToggleActive = { onSetActive(bill, !bill.isActive) },
                onDelete = { detailsBill = null; confirmDelete = bill },
            )
        }
    }

    confirmDelete?.let { bill ->
        val paidCount = paymentsByBill[bill.id].orEmpty().size
        var removePayments by remember(bill.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete ${bill.name}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (paidCount == 0) {
                            "Only the reminder and schedule are removed."
                        } else if (removePayments) {
                            "The bill and its logged payments are removed from your expenses."
                        } else {
                            "Its payments stay in your expenses. Only the reminder and schedule are removed."
                        },
                    )
                    if (paidCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { removePayments = !removePayments },
                        ) {
                            Checkbox(checked = removePayments, onCheckedChange = { removePayments = it })
                            Text(if (paidCount == 1) "Also delete its 1 payment" else "Also delete its $paidCount payments")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteBill(bill.id, removePayments)
                    confirmDelete = null
                }) { Text("Delete", color = trackerColors.expense) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bills & subscriptions") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { topMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = topMenu, onDismissRequest = { topMenu = false }) {
                            if (recentActions.isEmpty()) {
                                DropdownMenuItem(text = { Text("Nothing to undo") }, enabled = false, onClick = {})
                            } else {
                                Text(
                                    "Undo · last 24 hours",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                                recentActions.forEach { action ->
                                    DropdownMenuItem(
                                        text = { Text(undoLabel(action), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                                        onClick = { topMenu = false; onUndo(action.id) },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            Box {
                ExtendedFloatingActionButton(
                    onClick = { addMenu = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = "Add") },
                    text = { Text("Add") },
                )
                DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Subscription or bill") },
                        leadingIcon = { Icon(Icons.Rounded.EventRepeat, contentDescription = null) },
                        onClick = { addMenu = false; openEditor(null) },
                    )
                    DropdownMenuItem(
                        text = { Text("Free trial") },
                        leadingIcon = { Icon(Icons.Rounded.HourglassTop, contentDescription = null) },
                        onClick = { addMenu = false; openEditor(null, trial = true) },
                    )
                    DropdownMenuItem(
                        text = { Text("Refund I'm waiting for") },
                        leadingIcon = { Icon(Icons.Rounded.SettingsBackupRestore, contentDescription = null) },
                        onClick = { addMenu = false; openRefund(null) },
                    )
                    if (onAddReturn != null) DropdownMenuItem(
                        text = { Text("Something I'm returning") },
                        leadingIcon = { Icon(Icons.Rounded.SettingsBackupRestore, contentDescription = null) },
                        onClick = { addMenu = false; onAddReturn() },
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = innerPadding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "summary") {
                SummaryCard(
                    monthlyMinor = monthlyTotal,
                    yearlyMinor = yearlyTotal,
                    activeCount = paying.size,
                    trialMinor = trials.sumOf { BillingCycleHelper.monthlyEquivalentMinor(it) },
                    refundMinor = waitingRefunds.filter { it.currency.equals(currency, ignoreCase = true) }.sumOf { it.amountMinor },
                    currency = currency,
                    masked = privacyBlur,
                    dueDots = activeBills.mapNotNull { bill ->
                        val d = bill.nextDueEpochDay - todayEpoch
                        if (d in 0L..29L) d.toInt() to (bill.categoryId?.let { categoryById[it] }?.let { Color(it.colorHex) })
                        else null
                    },
                    overdueCount = paying.count { it.nextDueEpochDay < todayEpoch },
                )
            }

            if (bills.isNotEmpty() || refunds.isNotEmpty() || returnsSection != null) {
                item(key = "filters") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        BillFilterTab.entries.filter { it != BillFilterTab.RETURNS || returnsSection != null }.forEach { tab ->
                            FilterChip(
                                selected = filterTab == tab,
                                onClick = { filterTab = tab },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            }

            if (filteredBills.isEmpty() && filterTab != BillFilterTab.RETURNS && !(showRefunds && refunds.isNotEmpty())) {
                item(key = "empty") {
                    EmptyState(onAdd = { openEditor(null) }, hasAny = bills.isNotEmpty() || refunds.isNotEmpty())
                }
            }

            grouped.forEach { (group, groupBills) ->
                val collapsible = group == DueGroup.PAUSED
                stickyHeader(key = "header_${group.name}") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .then(if (collapsible) Modifier.clickable { showPaused = !showPaused } else Modifier)
                            .padding(top = 8.dp, bottom = 4.dp),
                    ) {
                        Text(
                            text = "${group.title} · ${groupBills.size}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (group == DueGroup.OVERDUE) trackerColors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (collapsible) {
                            Icon(
                                if (showPaused) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showPaused) "Hide paused" else "Show paused",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (!collapsible || showPaused) {
                    items(groupBills, key = { it.id }) { bill ->
                        if (group == DueGroup.TRIALS) {
                            TrialRow(
                                bill = bill,
                                todayEpoch = todayEpoch,
                                onOpen = { openEditor(bill) },
                                onCancelled = { onCancelTrial(bill) },
                                onKeep = { onKeepTrial(bill) },
                                onCharged = { onMarkPaid(bill) },
                                modifier = Modifier.animateItem(),
                            )
                            return@items
                        }
                        BillRow(
                            bill = bill,
                            paid = isPaidThisCycle(bill, todayEpoch),
                            category = bill.categoryId?.let { categoryById[it] },
                            todayEpoch = todayEpoch,
                            masked = privacyBlur,
                            onOpen = { openEditor(bill) },
                            onDetails = { detailsBill = bill },
                            onPay = { payOrRecharge(bill) },
                            onSkip = { onSkipCycle(bill) },
                            onToggleActive = { onSetActive(bill, !bill.isActive) },
                            onDelete = { confirmDelete = bill },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }

            if (returnsSection != null && (filterTab == BillFilterTab.ALL || filterTab == BillFilterTab.RETURNS)) {
                item(key = "returns") { returnsSection() }
            }
            if (showRefunds && waitingRefunds.isNotEmpty()) {
                item(key = "refunds") {
                    GroupTitle("Refunds to come · ${waitingRefunds.size}")
                }
                items(waitingRefunds, key = { "refund_${it.id}" }) { refund ->
                    RefundRow(refund, todayEpoch, { openRefund(refund) }, { onRefundCame(refund) }, { onRefundCameDontLog(refund) }, Modifier.animateItem())
                }
            }
            if (showRefunds && receivedRefunds.isNotEmpty()) {
                item(key = "received") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { showReceived = !showReceived },
                    ) {
                        GroupTitle("Refunds received · ${receivedRefunds.size}", Modifier.weight(1f))
                        Icon(
                            if (showReceived) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showReceived) "Hide received refunds" else "Show received refunds",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (showReceived) {
                    items(receivedRefunds.sortedByDescending { it.receivedEpochDay }, key = { "refund_${it.id}" }) { refund ->
                        RefundRow(refund, todayEpoch, { openRefund(refund) }, {}, {}, Modifier.animateItem())
                    }
                }
            }

        }
    }
}

@Composable
private fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 8.dp, bottom = 4.dp),
    )
}

@Composable
private fun SummaryCard(
    monthlyMinor: Long,
    yearlyMinor: Long,
    activeCount: Int,
    trialMinor: Long,
    refundMinor: Long,
    currency: String,
    masked: Boolean,
    dueDots: List<Pair<Int, Color?>>,
    overdueCount: Int,
) {
    val trackerColors = LocalTrackerColors.current
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("Per month", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = MoneyFormat.format(monthlyMinor, currency, masked = masked),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = buildString {
                    append("${MoneyFormat.formatCompact(yearlyMinor, currency, masked = masked)} a year · $activeCount active")
                    if (overdueCount > 0) append(" · $overdueCount overdue")
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (overdueCount > 0) trackerColors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val extras = listOfNotNull(
                "+ ${MoneyFormat.format(trialMinor, currency, masked = masked)} a month if you keep your trials".takeIf { trialMinor > 0L },
                "${MoneyFormat.format(refundMinor, currency, masked = masked)} in refunds to come".takeIf { refundMinor > 0L },
            )
            extras.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(14.dp))
            // Next 30 days: one tick per renewal, so a busy week stands out.
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp),
            ) {
                val y = size.height / 2f
                drawLine(track, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
                val step = size.width / 29f
                dueDots.forEach { (day, color) ->
                    drawCircle(color ?: primary, radius = 4.5.dp.toPx(), center = Offset(day * step, y))
                }
                drawCircle(primary, radius = 2.5.dp.toPx(), center = Offset(0f, y))
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Today", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text("30 days", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EmptyState(onAdd: () -> Unit, hasAny: Boolean) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(28.dp),
        ) {
            Icon(Icons.Rounded.EventRepeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
            Text(
                text = if (hasAny) "Nothing in this filter" else "No subscriptions or bills yet",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            if (!hasAny) {
                Text(
                    text = "Add rent, Wi-Fi or a streaming plan to get a reminder before it renews.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = onAdd, shape = RoundedCornerShape(12.dp)) { Text("Add one") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BillRow(
    bill: RecurringBillEntity,
    paid: Boolean,
    category: CategoryEntity?,
    todayEpoch: Long,
    masked: Boolean,
    onOpen: () -> Unit,
    onDetails: () -> Unit,
    onPay: () -> Unit,
    onSkip: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackerColors = LocalTrackerColors.current
    val accent = category?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary
    val daysLeft = bill.nextDueEpochDay - todayEpoch
    val overdue = bill.isActive && daysLeft < 0L
    val dueSoon = bill.isActive && daysLeft in 0L..bill.reminderDaysBefore.toLong()
    var menuOpen by remember { mutableStateOf(false) }

    // Swipe right = pay, swipe left = skip this cycle. The card always springs back; the action runs.
    val swipeState = rememberSwipeToDismissBoxState()
    LaunchedEffect(swipeState.currentValue) {
        when (swipeState.currentValue) {
            SwipeToDismissBoxValue.StartToEnd -> onPay()
            SwipeToDismissBoxValue.EndToStart -> onSkip()
            SwipeToDismissBoxValue.Settled -> return@LaunchedEffect
        }
        swipeState.reset()
    }

    SwipeToDismissBox(
        state = swipeState,
        enableDismissFromStartToEnd = bill.isActive,
        enableDismissFromEndToStart = bill.isActive,
        backgroundContent = {
            val toPay = swipeState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                contentAlignment = if (toPay) Alignment.CenterStart else Alignment.CenterEnd,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (toPay) trackerColors.incomeContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 20.dp),
            ) {
                Text(
                    text = if (toPay) "Pay" else "Skip cycle",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (toPay) trackerColors.onIncomeContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (overdue) trackerColors.expenseContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow,
            onClick = onDetails,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val logo = remember(bill) { billLogo(bill) }
                    if (logo != null) {
                        BrandLogoImage(logo, 40.dp, Modifier.alpha(if (bill.isActive) 1f else 0.45f))
                    } else Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = if (bill.isActive) 0.18f else 0.08f)),
                    ) {
                        Icon(
                            imageVector = CategoryIconCatalog.iconFor(category?.iconKey),
                            contentDescription = null,
                            tint = if (bill.isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bill.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (bill.isActive && paid) {
                                val date = LocalDate.ofEpochDay(bill.nextDueEpochDay)
                                    .format(DateTimeFormatter.ofPattern(if (daysLeft > 60L) "d MMM yyyy" else "d MMM"))
                                if (bill.kind == RecurringBillKind.RECHARGE) "Recharged ✓ · runs out $date" else "${paidLabel(bill.billingCycle)} ✓ · renews $date"
                            } else if (bill.isActive) {
                                val date = LocalDate.ofEpochDay(bill.nextDueEpochDay).format(DateTimeFormatter.ofPattern("d MMM"))
                                if (bill.kind == RecurringBillKind.RECHARGE) {
                                    listOfNotNull(if (daysLeft < 0L) countdownLabel(daysLeft) else if (daysLeft == 0L) "Runs out today" else "Runs out in $daysLeft ${if (daysLeft == 1L) "day" else "days"}", bill.dataPerDay).joinToString(" · ")
                                } else "${countdownLabel(daysLeft)} · $date · ${bill.billingCycle.label}"
                            } else {
                                if (bill.isTrial) "Cancelled before it charged" else "Paused · ${cycleText(bill)}"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (overdue || dueSoon) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = when {
                                overdue -> trackerColors.expense
                                dueSoon -> MaterialTheme.colorScheme.primary
                                paid && bill.isActive -> trackerColors.income
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = MoneyFormat.format(bill.amountMinor, bill.currency, masked = masked),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (bill.isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More for ${bill.name}")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Edit") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = { menuOpen = false; onOpen() },
                            )
                            if (bill.isActive) {
                                DropdownMenuItem(
                                    text = { Text("Skip this cycle") },
                                    leadingIcon = { Icon(Icons.Rounded.SkipNext, contentDescription = null) },
                                    onClick = { menuOpen = false; onSkip() },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(if (bill.isActive) "Pause" else "Resume") },
                                leadingIcon = {
                                    Icon(if (bill.isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                                },
                                onClick = { menuOpen = false; onToggleActive() },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Delete", color = trackerColors.expense) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = trackerColors.expense) },
                                onClick = { menuOpen = false; onDelete() },
                            )
                        }
                    }
                }
                if (bill.isActive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, end = 8.dp),
                    ) {
                        LinearProgressIndicator(
                            progress = { BillingCycleHelper.cycleProgress(bill, todayEpoch) },
                            color = if (overdue) trackerColors.expense else accent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            drawStopIndicator = {},
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        FilledTonalButton(
                            onClick = onPay,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text(if (bill.kind == RecurringBillKind.RECHARGE) "Recharge" else "Pay", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

private data class QuickFill(val name: String, val kind: RecurringBillKind, val categoryHint: List<String>)

private val quickFills = listOf(
    QuickFill("Netflix", RecurringBillKind.SUBSCRIPTION, listOf("Entertainment", "Subscription", "Fun")),
    QuickFill("Spotify", RecurringBillKind.SUBSCRIPTION, listOf("Entertainment", "Subscription", "Music")),
    QuickFill("YouTube Premium", RecurringBillKind.SUBSCRIPTION, listOf("Entertainment", "Subscription")),
    QuickFill("Rent", RecurringBillKind.RECURRING_BILL, listOf("House", "Rent", "Home")),
    QuickFill("Wi-Fi", RecurringBillKind.RECURRING_BILL, listOf("Bills", "Utilities", "Internet", "House")),
    QuickFill("Phone", RecurringBillKind.RECURRING_BILL, listOf("Bills", "Phone", "Communication")),
    QuickFill("Electricity", RecurringBillKind.RECURRING_BILL, listOf("Bills", "Utilities", "House")),
    QuickFill("Gym", RecurringBillKind.SUBSCRIPTION, listOf("Sports", "Health", "Fitness")),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecurringBillEditorSheet(
    initial: RecurringBillEntity?,
    startAsTrial: Boolean,
    categories: List<CategoryEntity>,
    currency: String,
    defaultAccountId: Long,
    onDismiss: () -> Unit,
    onSave: (RecurringBillEntity, Long?) -> Unit,
    onDelete: (RecurringBillEntity) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var kind by remember { mutableStateOf(initial?.kind ?: RecurringBillKind.SUBSCRIPTION) }
    var amountDraft by remember {
        mutableStateOf(initial?.let { MoneyFormat.formatPlainNumber(it.amountMinor) } ?: "")
    }
    var cycle by remember { mutableStateOf(initial?.billingCycle ?: BillingCycle.MONTHLY) }
    var nextDueEpoch by remember {
        mutableLongStateOf(initial?.nextDueEpochDay ?: LocalDate.now().let { if (startAsTrial) it.plusDays(7) else it.plusMonths(1) }.toEpochDay())
    }
    var trial by remember { mutableStateOf(initial?.isTrial ?: startAsTrial) }
    // Only asked when adding: was this cycle already paid? Then the date is the day it was paid.
    var alreadyPaid by remember { mutableStateOf(false) }
    val askPaid = initial == null && !trial
    var selectedCategoryId by remember {
        mutableStateOf(
            initial?.categoryId
                ?: categories.firstOrNull { it.name.contains("Bill", ignoreCase = true) }?.id
                ?: categories.firstOrNull()?.id,
        )
    }
    var reminderDays by remember { mutableIntStateOf(initial?.reminderDaysBefore ?: 2) }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    // A recharge: who with, for which number, how long it lasts and what it gives.
    var operator by remember { mutableStateOf(com.justtrack.app.domain.RechargeOperator.of(initial?.rechargeOperator)) }
    var number by remember { mutableStateOf(initial?.rechargeNumber.orEmpty()) }
    var validityText by remember { mutableStateOf(initial?.validityDays?.toString() ?: "28") }
    var data by remember { mutableStateOf(initial?.dataPerDay.orEmpty()) }
    // When adding, the day it was recharged (most people add it right after); its run-out day follows from validity.
    var rechargedOn by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var logIt by remember { mutableStateOf(true) }
    val recharge = kind == RecurringBillKind.RECHARGE
    val validity = validityText.toIntOrNull()?.takeIf { it in 1..1100 }

    val amountMinor = amountDraft.trim().replace(",", "").toBigDecimalOrNull()
        ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong() ?: 0L
    val canSave = if (recharge) operator != null && validity != null && amountMinor > 0L else name.trim().isNotEmpty() && amountMinor > 0L

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(if (recharge && initial == null) rechargedOn else nextDueEpoch).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        if (recharge && initial == null) rechargedOn = picked else nextDueEpoch = picked
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = pickerState)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .sheetScroll()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding()
                .imePadding()
                .animateContentSize(),
        ) {
            Text(
                text = if (initial == null) (if (startAsTrial) "New free trial" else if (recharge) "New recharge" else "New subscription or bill") else "Edit ${initial.name}",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            )

            if (!trial) SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                RecurringBillKind.entries.forEachIndexed { index, k ->
                    SegmentedButton(
                        selected = kind == k,
                        onClick = { kind = k },
                        shape = SegmentedButtonDefaults.itemShape(index, RecurringBillKind.entries.size),
                    ) { Text(when (k) { RecurringBillKind.SUBSCRIPTION -> "Subscription"; RecurringBillKind.RECHARGE -> "Recharge"; else -> "Bill" }) }
                }
            }

            if (recharge) {
                RechargeFields(
                    operator = operator, onOperator = { op ->
                        operator = op
                        if (validity == null || validity !in op.validities) validityText = op.validities.first().toString()
                        if (op.dth) data = ""
                        categories.firstOrNull { c -> listOf("Phone", "Recharge", "Mobile", "Bills", "Utilities").any { c.name.contains(it, ignoreCase = true) } }?.let { selectedCategoryId = it.id }
                    },
                    number = number, onNumber = { number = it },
                    validityText = validityText, onValidity = { validityText = it },
                    data = data, onData = { data = it },
                    amountDraft = amountDraft, onAmount = { amountDraft = it },
                    currency = currency,
                )
                if (initial == null) {
                    SectionLabel("Recharged on")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val today = LocalDate.now().toEpochDay()
                        listOf(today to "Today", today - 1 to "Yesterday").forEach { (d, label) ->
                            FilterChip(selected = rechargedOn == d, onClick = { rechargedOn = d }, label = { Text(label) })
                        }
                        FilterChip(selected = rechargedOn < today - 1, onClick = { showDatePicker = true }, label = { Text(if (rechargedOn < today - 1) LocalDate.ofEpochDay(rechargedOn).format(DateTimeFormatter.ofPattern("d MMM")) else "Earlier…") })
                    }
                    validity?.let { v ->
                        val runsOut = LocalDate.ofEpochDay(rechargedOn + v).format(DateTimeFormatter.ofPattern("d MMM yyyy"))
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text("Runs out on $runsOut", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onPrimaryContainer)
                                if (amountMinor > 0L) Text(
                                    "About ${MoneyFormat.format((amountMinor * 365L) / (12L * v), currency)} a month. You'll be reminded before it ends.",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("Log it as spent", style = MaterialTheme.typography.bodyLarge)
                            Text("Adds this recharge to your spending on that day", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = logIt, onCheckedChange = { logIt = it })
                    }
                } else {
                    OutlinedButton(onClick = { showDatePicker = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Runs out " + LocalDate.ofEpochDay(nextDueEpoch).format(DateTimeFormatter.ofPattern("d MMM yyyy")))
                    }
                }
            }

            if (initial == null && !recharge) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickFills.filter { it.kind == kind }.forEach { fill ->
                        AssistChip(
                            onClick = {
                                name = fill.name
                                fill.categoryHint.firstNotNullOfOrNull { hint ->
                                    categories.firstOrNull { it.name.contains(hint, ignoreCase = true) }
                                }?.let { selectedCategoryId = it.id }
                            },
                            label = { Text(fill.name) },
                        )
                    }
                }
            }

            if (!recharge) OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (askPaid && !recharge) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(false to "Not paid yet", true to "Already paid").forEachIndexed { index, (value, label) ->
                        SegmentedButton(
                            selected = alreadyPaid == value,
                            onClick = {
                                if (alreadyPaid != value) {
                                    alreadyPaid = value
                                    val today = LocalDate.now().toEpochDay()
                                    nextDueEpoch = if (value) today else BillingCycleHelper.advanceDueDate(today, cycle)
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, 2),
                        ) { Text(label) }
                    }
                }
            }

            if (!recharge) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = amountDraft,
                    onValueChange = { amountDraft = it },
                    label = { Text(if (trial) "Price after the trial" else "Amount (${MoneyFormat.symbolFor(currency).trim()})", maxLines = 1) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(LocalDate.ofEpochDay(nextDueEpoch).format(DateTimeFormatter.ofPattern("d MMM yyyy")))
                }
            }
            if (!trial && !recharge) {
                val fmt = DateTimeFormatter.ofPattern("d MMM yyyy")
                Text(
                    text = if (askPaid && alreadyPaid) {
                        val next = BillingCycleHelper.advanceDueDate(nextDueEpoch, cycle, BillingCycleHelper.anchorForNewDueDate(cycle, nextDueEpoch))
                        "Paid on ${LocalDate.ofEpochDay(nextDueEpoch).format(fmt)} · logged as an expense · next renewal ${LocalDate.ofEpochDay(next).format(fmt)}"
                    } else {
                        "Next due ${LocalDate.ofEpochDay(nextDueEpoch).format(fmt)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (askPaid && alreadyPaid) LocalTrackerColors.current.income else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (trial) {
                SectionLabel("It starts charging in")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val today = LocalDate.now().toEpochDay()
                    listOf(7L, 14L, 30L).forEach { days ->
                        FilterChip(selected = nextDueEpoch == today + days, onClick = { nextDueEpoch = today + days }, label = { Text("$days days") })
                    }
                }
            }

            if (!recharge) SectionLabel("Repeats")
            if (!recharge) SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                BillingCycle.entries.forEachIndexed { index, c ->
                    SegmentedButton(
                        selected = cycle == c,
                        onClick = { cycle = c },
                        shape = SegmentedButtonDefaults.itemShape(index, BillingCycle.entries.size),
                        icon = {},
                    ) { Text(c.label, maxLines = 1) }
                }
            }

            SectionLabel("Remind me")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "On the day", 1 to "1 day before", 2 to "2 days before", 3 to "3 days before", 7 to "1 week before")
                    .forEach { (days, label) ->
                        FilterChip(selected = reminderDays == days, onClick = { reminderDays = days }, label = { Text(label) })
                    }
            }

            if (categories.isNotEmpty()) {
                SectionLabel("Category")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    categories.forEach { cat ->
                        val catColor = Color(cat.colorHex)
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            leadingIcon = {
                                Icon(CategoryIconCatalog.iconFor(cat.iconKey), contentDescription = null, tint = catColor, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(cat.name, maxLines = 1) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if ((initial != null || startAsTrial) && !recharge) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Free trial", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Warns you every day from the reminder until you cancel or keep it",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = trial, onCheckedChange = { trial = it })
                }
            }

            if (initial != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Active", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Paused items get no reminders and don't count in totals",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }

            Button(
                enabled = canSave,
                onClick = {
                    if (recharge) {
                        val v = validity ?: return@Button
                        val paidOn = rechargedOn.takeIf { initial == null && logIt }
                        onSave(
                            RecurringBillEntity(
                                id = initial?.id ?: 0L,
                                name = com.justtrack.app.domain.Recharges.defaultName(operator, number),
                                kind = kind,
                                amountMinor = amountMinor,
                                currency = initial?.currency ?: currency,
                                categoryId = selectedCategoryId,
                                accountId = initial?.accountId ?: defaultAccountId,
                                billingCycle = BillingCycle.MONTHLY,
                                // Logged: the repository moves it on by the validity from the paid day.
                                nextDueEpochDay = when { initial != null -> nextDueEpoch; paidOn != null -> paidOn; else -> rechargedOn + v },
                                lastPaidEpochDay = initial?.lastPaidEpochDay ?: rechargedOn.takeIf { paidOn == null },
                                reminderDaysBefore = reminderDays,
                                isActive = isActive,
                                notes = notes.trim(),
                                createdAtMillis = initial?.createdAtMillis ?: System.currentTimeMillis(),
                                anchorDayOfMonth = null,
                                rechargeOperator = operator?.name,
                                rechargeNumber = number.trim().ifBlank { null },
                                validityDays = v,
                                dataPerDay = data.trim().ifBlank { null },
                            ),
                            paidOn,
                        )
                        return@Button
                    }
                    val paidOn = nextDueEpoch.takeIf { askPaid && alreadyPaid }
                    onSave(
                        RecurringBillEntity(
                            id = initial?.id ?: 0L,
                            name = name.trim(),
                            kind = kind,
                            amountMinor = amountMinor,
                            currency = initial?.currency ?: currency,
                            categoryId = selectedCategoryId,
                            accountId = initial?.accountId ?: defaultAccountId,
                            billingCycle = cycle,
                            nextDueEpochDay = nextDueEpoch,
                            lastPaidEpochDay = initial?.lastPaidEpochDay,
                            reminderDaysBefore = reminderDays,
                            isActive = isActive,
                            notes = notes.trim(),
                            isTrial = trial,
                            createdAtMillis = initial?.createdAtMillis ?: System.currentTimeMillis(),
                            // Keep the bill's day when only other fields changed; a new date sets it.
                            anchorDayOfMonth = if (initial != null && initial.nextDueEpochDay == nextDueEpoch && initial.billingCycle == cycle) {
                                BillingCycleHelper.anchorDayFor(initial)
                            } else {
                                BillingCycleHelper.anchorForNewDueDate(cycle, nextDueEpoch)
                            },
                        ),
                        paidOn,
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) { Text(if (recharge) (if (initial == null && logIt) "Save and log recharge" else "Save") else if (askPaid && alreadyPaid) "Save and log payment" else "Save") }

            if (initial != null) {
                TextButton(
                    onClick = { onDelete(initial) },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete")
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BillDetailsSheet(
    bill: RecurringBillEntity,
    category: CategoryEntity?,
    payments: List<TransactionEntity>,
    todayEpoch: Long,
    masked: Boolean,
    onDismiss: () -> Unit,
    onPay: () -> Unit,
    onSkip: () -> Unit,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val accent = category?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary
    val fmt = DateTimeFormatter.ofPattern("d MMM yyyy")
    val daysLeft = bill.nextDueEpochDay - todayEpoch
    val paid = isPaidThisCycle(bill, todayEpoch)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .sheetScroll()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val logo = billLogo(bill)
                if (logo != null) {
                    BrandLogoImage(logo, 48.dp)
                } else Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)),
                ) {
                    Icon(CategoryIconCatalog.iconFor(category?.iconKey), contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(bill.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(
                            when (bill.kind) { RecurringBillKind.SUBSCRIPTION -> "Subscription"; RecurringBillKind.RECHARGE -> "Recharge"; else -> "Bill" },
                            cycleText(bill),
                            bill.dataPerDay,
                            category?.name,
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(MoneyFormat.format(bill.amountMinor, bill.currency, masked = masked), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            }

            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = when {
                            !bill.isActive -> "Paused"
                            paid -> "${paidLabel(bill)} ✓"
                            else -> countdownLabel(daysLeft)
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = when {
                            !bill.isActive -> MaterialTheme.colorScheme.onSurfaceVariant
                            paid -> trackerColors.income
                            daysLeft < 0L -> trackerColors.expense
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                    )
                    Text(
                        if (bill.kind == RecurringBillKind.RECHARGE) "Runs out ${LocalDate.ofEpochDay(bill.nextDueEpochDay).format(fmt)}" + (bill.rechargeNumber?.takeIf { it.isNotBlank() }?.let { " · for $it" } ?: "")
                        else "${if (paid) "Renews" else "Due"} ${LocalDate.ofEpochDay(bill.nextDueEpochDay).format(fmt)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    bill.lastPaidEpochDay?.let {
                        Text("Last paid ${LocalDate.ofEpochDay(it).format(fmt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (bill.notes.isNotBlank()) {
                        Text(bill.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (bill.isActive) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onPay, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Text(if (bill.kind == RecurringBillKind.RECHARGE) (if (paid) "Recharge early" else "Recharge now") else if (paid) "Pay next early" else "Pay now")
                    }
                    OutlinedButton(onClick = onSkip, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("Skip cycle") }
                }
            }

            SectionLabel(
                if (payments.isEmpty()) {
                    "Payments"
                } else {
                    "Payments · ${payments.size} · ${MoneyFormat.format(payments.sumOf { it.amountMinor }, payments.first().currency, masked = masked)}"
                },
            )
            if (payments.isEmpty()) {
                Text("No payments logged yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    payments.take(12).forEach { p ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(LocalDate.ofEpochDay(p.dateEpochDay).format(fmt), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(MoneyFormat.format(p.amountMinor, p.currency, masked = masked), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (payments.size > 12) {
                        Text("and ${payments.size - 12} earlier", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
                TextButton(onClick = onToggleActive) { Text(if (bill.isActive) "Pause" else "Resume") }
                TextButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = trackerColors.expense)
                    Spacer(Modifier.width(4.dp))
                    Text("Delete", color = trackerColors.expense)
                }
            }
        }
    }
}

private fun undoLabel(entry: UndoEntry): String = when (entry.kind) {
    UndoKind.BILL_PAYMENT -> "Paid ${entry.title}"
    UndoKind.BILL_SKIP -> "Skipped ${entry.title}"
    UndoKind.REFUND -> "Refund for ${entry.title}"
    else -> entry.title
}


/** A recharge's own fields: the operator by its logo, the number, the plan price, how long it lasts and its data. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RechargeFields(
    operator: com.justtrack.app.domain.RechargeOperator?,
    onOperator: (com.justtrack.app.domain.RechargeOperator) -> Unit,
    number: String,
    onNumber: (String) -> Unit,
    validityText: String,
    onValidity: (String) -> Unit,
    data: String,
    onData: (String) -> Unit,
    amountDraft: String,
    onAmount: (String) -> Unit,
    currency: String,
) {
    val ops = com.justtrack.app.domain.RechargeOperator.entries
    listOf(false to "Mobile", true to "DTH").forEach { (dth, title) ->
        SectionLabel(title)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ops.filter { it.dth == dth }.forEach { op ->
                val on = op == operator
                Surface(
                    onClick = { onOperator(op) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = if (on) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier.weight(1f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 10.dp)) {
                        BrandLogoImage(com.justtrack.app.ui.components.operatorLogo(op), 34.dp)
                        Spacer(Modifier.height(4.dp))
                        Text(op.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    val dth = operator?.dth == true
    OutlinedTextField(
        value = number,
        onValueChange = { v -> onNumber(v.filter { it.isDigit() || it == ' ' || it == '+' }.take(16)) },
        label = { Text(if (dth) "Subscriber ID" else "Mobile number") },
        placeholder = { Text(if (dth) "From the TV screen or SMS" else "98765 43210") },
        keyboardOptions = KeyboardOptions(keyboardType = if (dth) KeyboardType.Number else KeyboardType.Phone),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = amountDraft,
        onValueChange = onAmount,
        label = { Text("Plan price (${MoneyFormat.symbolFor(currency).trim()})") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    SectionLabel("Validity")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (operator?.validities ?: listOf(28, 56, 84, 365)).forEach { d ->
            FilterChip(selected = validityText == d.toString(), onClick = { onValidity(d.toString()) }, label = { Text(com.justtrack.app.domain.Recharges.validityText(d)) })
        }
        OutlinedTextField(
            value = validityText,
            onValueChange = { v -> onValidity(v.filter { it.isDigit() }.take(4)) },
            label = { Text("Days") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.width(96.dp),
        )
    }
    if (!dth) {
        SectionLabel("Data")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            com.justtrack.app.domain.Recharges.dataOptions.forEach { d ->
                FilterChip(selected = data == d, onClick = { onData(if (data == d) "" else d) }, label = { Text(d) })
            }
        }
    }
}


private data class RechargeApp(val pkg: String, val name: String)

/** Payment apps people recharge from, in the order they're shown after the operator's own app. */
private val payApps = listOf(
    RechargeApp("com.phonepe.app", "PhonePe"),
    RechargeApp("com.google.android.apps.nbu.paisa.user", "Google Pay"),
    RechargeApp("net.one97.paytm", "Paytm"),
    RechargeApp("in.amazon.mShop.android.shopping", "Amazon"),
    RechargeApp("com.dreamplug.androidapp", "CRED"),
    RechargeApp("money.super.payments", "super.money"),
)

/**
 * Where to recharge: the operator's own app first, then payment apps on this phone. With only one on the
 * phone it opens straight away. The number is copied so it can be pasted there.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RechargeAppSheet(bill: RecurringBillEntity, onDismiss: () -> Unit, onOpened: () -> Unit, onJustLog: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val op = com.justtrack.app.domain.RechargeOperator.of(bill.rechargeOperator)
    val apps = remember(bill.rechargeOperator) {
        val pm = context.packageManager
        (listOfNotNull(op?.appPackage?.let { RechargeApp(it, op.appName) }) + payApps)
            .distinctBy { it.pkg }
            .filter { pm.getLaunchIntentForPackage(it.pkg) != null }
    }
    fun copyNumber() {
        bill.rechargeNumber?.takeIf { it.isNotBlank() }?.let { n ->
            (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                .setPrimaryClip(android.content.ClipData.newPlainText("Number", n.filter { it.isDigit() }))
            android.widget.Toast.makeText(context, "Number copied", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    // Opens in the browser; just.track itself never goes online.
    fun openWeb(url: String) {
        copyNumber()
        onOpened()
        runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
    }
    fun open(app: RechargeApp) {
        val intent = context.packageManager.getLaunchIntentForPackage(app.pkg) ?: return
        copyNumber()
        onOpened()
        runCatching { context.startActivity(intent) }
    }
    // Only one place to go: no need to ask.
    val opApp = apps.firstOrNull { it.pkg == op?.appPackage }
    if (apps.size == 1 && op == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { open(apps.first()) }
        return
    }
    if (apps.isEmpty() && op != null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { openWeb(op.web) }
        return
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding(),
        ) {
            Text("Recharge ${bill.name}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(
                listOfNotNull(MoneyFormat.format(bill.amountMinor, bill.currency), bill.validityDays?.let { com.justtrack.app.domain.Recharges.validityText(it) }, bill.dataPerDay).joinToString(" · ") +
                    if (bill.rechargeNumber.isNullOrBlank()) "" else ". The number is copied when the app opens.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (apps.isEmpty()) {
                Text("None of the operator or payment apps are on this phone.", style = MaterialTheme.typography.bodyMedium)
            }
            // The operator's own app isn't here: its recharge page is the next best thing.
            if (op != null && opApp == null) {
                Surface(onClick = { openWeb(op.web) }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                        BrandLogoImage(com.justtrack.app.ui.components.operatorLogo(op), 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${op.label} recharge page", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text("Opens in your browser · ${android.net.Uri.parse(op.web).host?.removePrefix("www.")}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }
            apps.forEachIndexed { i, app ->
                Surface(onClick = { open(app) }, shape = RoundedCornerShape(16.dp), color = if (i == 0 && app.pkg == op?.appPackage) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                        com.justtrack.app.ui.components.InstalledAppIcon(app.pkg, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            if (app.pkg == op?.appPackage) Text("${op.label}'s own app", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }
            TextButton(onClick = onJustLog, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Already recharged? Just log it") }
        }
    }
}
