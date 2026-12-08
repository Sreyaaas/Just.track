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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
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
import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RecurringBillKind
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
}

private enum class DueGroup(val title: String) {
    OVERDUE("Overdue"),
    THIS_WEEK("Due this week"),
    THIS_MONTH("Later this month"),
    UPCOMING("Upcoming"),
    PAUSED("Paused"),
}

private fun dueGroupOf(bill: RecurringBillEntity, today: LocalDate): DueGroup {
    if (!bill.isActive) return DueGroup.PAUSED
    val days = bill.nextDueEpochDay - today.toEpochDay()
    val due = LocalDate.ofEpochDay(bill.nextDueEpochDay)
    return when {
        days < 0L -> DueGroup.OVERDUE
        days <= 7L -> DueGroup.THIS_WEEK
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
    onSaveBill: (RecurringBillEntity) -> Unit,
    onDeleteBill: (Long) -> Unit,
    onMarkPaid: (RecurringBillEntity) -> Unit,
    onSkipCycle: (RecurringBillEntity) -> Unit = {},
    onSetActive: (RecurringBillEntity, Boolean) -> Unit = { _, _ -> },
    recentActions: List<UndoEntry> = emptyList(),
    onUndo: (Long) -> Unit = {},
) {
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    var filterTab by remember { mutableStateOf(BillFilterTab.ALL) }
    var editingBill by remember { mutableStateOf<RecurringBillEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<RecurringBillEntity?>(null) }
    var showPaused by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val todayEpoch = today.toEpochDay()
    val activeBills = remember(bills) { bills.filter { it.isActive } }
    val monthlyTotal = remember(activeBills) { activeBills.sumOf { BillingCycleHelper.monthlyEquivalentMinor(it) } }
    val yearlyTotal = remember(activeBills) { activeBills.sumOf { BillingCycleHelper.yearlyEquivalentMinor(it) } }
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    val filteredBills = remember(bills, filterTab) {
        when (filterTab) {
            BillFilterTab.ALL -> bills
            BillFilterTab.SUBSCRIPTIONS -> bills.filter { it.kind == RecurringBillKind.SUBSCRIPTION }
            BillFilterTab.BILLS -> bills.filter { it.kind == RecurringBillKind.RECURRING_BILL }
        }
    }
    val grouped = remember(filteredBills, today) {
        filteredBills
            .sortedBy { it.nextDueEpochDay }
            .groupBy { dueGroupOf(it, today) }
            .toSortedMap(compareBy { it.ordinal })
    }

    fun openEditor(bill: RecurringBillEntity?) {
        editingBill = bill
        showEditor = true
    }

    if (showEditor) {
        RecurringBillEditorSheet(
            initial = editingBill,
            categories = categories.filter { it.type == CategoryType.EXPENSE },
            currency = currency,
            defaultAccountId = defaultAccountId,
            onDismiss = { showEditor = false },
            onSave = { bill ->
                onSaveBill(bill)
                showEditor = false
            },
            onDelete = { bill ->
                showEditor = false
                confirmDelete = bill
            },
        )
    }

    confirmDelete?.let { bill ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete ${bill.name}?") },
            text = { Text("Past payments stay in your history. Only the reminder and schedule are removed.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteBill(bill.id)
                    confirmDelete = null
                }) { Text("Delete", color = trackerColors.expense) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Subscriptions & Bills") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { openEditor(null) },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Add") },
            )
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
                    activeCount = activeBills.size,
                    currency = currency,
                    masked = privacyBlur,
                    dueDots = activeBills.mapNotNull { bill ->
                        val d = bill.nextDueEpochDay - todayEpoch
                        if (d in 0L..29L) d.toInt() to (bill.categoryId?.let { categoryById[it] }?.let { Color(it.colorHex) })
                        else null
                    },
                    overdueCount = activeBills.count { it.nextDueEpochDay < todayEpoch },
                )
            }

            if (bills.isNotEmpty()) {
                item(key = "filters") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        BillFilterTab.entries.forEach { tab ->
                            FilterChip(
                                selected = filterTab == tab,
                                onClick = { filterTab = tab },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            }

            if (filteredBills.isEmpty()) {
                item(key = "empty") {
                    EmptyState(onAdd = { openEditor(null) }, hasAny = bills.isNotEmpty())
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
                        BillRow(
                            bill = bill,
                            category = bill.categoryId?.let { categoryById[it] },
                            todayEpoch = todayEpoch,
                            masked = privacyBlur,
                            onOpen = { openEditor(bill) },
                            onPay = { onMarkPaid(bill) },
                            onSkip = { onSkipCycle(bill) },
                            onToggleActive = { onSetActive(bill, !bill.isActive) },
                            onDelete = { confirmDelete = bill },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }

            if (recentActions.isNotEmpty()) {
                item(key = "recent") {
                    RecentUndoStrip(
                        title = "Last 24 hours",
                        entries = recentActions,
                        onUndo = onUndo,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(
    monthlyMinor: Long,
    yearlyMinor: Long,
    activeCount: Int,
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
    category: CategoryEntity?,
    todayEpoch: Long,
    masked: Boolean,
    onOpen: () -> Unit,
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
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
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
                            text = if (bill.isActive) {
                                val date = LocalDate.ofEpochDay(bill.nextDueEpochDay).format(DateTimeFormatter.ofPattern("d MMM"))
                                "${countdownLabel(daysLeft)} · $date · ${bill.billingCycle.label}"
                            } else {
                                "Paused · ${bill.billingCycle.label}"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (overdue || dueSoon) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = when {
                                overdue -> trackerColors.expense
                                dueSoon -> MaterialTheme.colorScheme.primary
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
                            progress = { BillingCycleHelper.cycleProgress(bill.nextDueEpochDay, bill.billingCycle, todayEpoch, BillingCycleHelper.anchorDayFor(bill)) },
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
                            Text("Pay", style = MaterialTheme.typography.labelLarge)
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
    categories: List<CategoryEntity>,
    currency: String,
    defaultAccountId: Long,
    onDismiss: () -> Unit,
    onSave: (RecurringBillEntity) -> Unit,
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
        mutableLongStateOf(initial?.nextDueEpochDay ?: LocalDate.now().plusMonths(1).toEpochDay())
    }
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

    val amountMinor = amountDraft.trim().replace(",", "").toBigDecimalOrNull()
        ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong() ?: 0L
    val canSave = name.trim().isNotEmpty() && amountMinor > 0L

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(nextDueEpoch).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        nextDueEpoch = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding()
                .imePadding()
                .animateContentSize(),
        ) {
            Text(
                text = if (initial == null) "New subscription or bill" else "Edit ${initial.name}",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                RecurringBillKind.entries.forEachIndexed { index, k ->
                    SegmentedButton(
                        selected = kind == k,
                        onClick = { kind = k },
                        shape = SegmentedButtonDefaults.itemShape(index, RecurringBillKind.entries.size),
                    ) { Text(if (k == RecurringBillKind.SUBSCRIPTION) "Subscription" else "Bill") }
                }
            }

            if (initial == null) {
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

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = amountDraft,
                    onValueChange = { amountDraft = it },
                    label = { Text("Amount (${MoneyFormat.symbolFor(currency).trim()})") },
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

            SectionLabel("Repeats")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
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
                            createdAtMillis = initial?.createdAtMillis ?: System.currentTimeMillis(),
                            // Keep the bill's day when only other fields changed; a new date sets it.
                            anchorDayOfMonth = if (initial != null && initial.nextDueEpochDay == nextDueEpoch && initial.billingCycle == cycle) {
                                BillingCycleHelper.anchorDayFor(initial)
                            } else {
                                BillingCycleHelper.anchorForNewDueDate(cycle, nextDueEpoch)
                            },
                        ),
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) { Text("Save") }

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
