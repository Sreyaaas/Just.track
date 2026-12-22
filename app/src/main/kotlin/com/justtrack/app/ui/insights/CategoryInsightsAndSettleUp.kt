package com.justtrack.app.ui.insights

import com.justtrack.app.ui.components.sheetScroll
import com.justtrack.app.ui.components.ModalBottomSheet
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import com.justtrack.app.domain.SettleReminderTimes
import com.justtrack.app.ui.components.ReminderPicker
import com.justtrack.app.notifications.SettleUpReminders
import java.time.LocalDateTime
import kotlinx.datetime.toKotlinLocalDateTime
import java.time.ZoneId
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.justtrack.app.data.local.PaymentStore
import com.justtrack.app.domain.PayMessages
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.ui.CategoryInsightsData
import com.justtrack.app.ui.SettleUpPerson
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryInsightsSheet(
    insights: CategoryInsightsData,
    currency: String,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val privacyBlur = LocalPrivacyBlur.current
    val catColor = Color(insights.category.colorHex)
    val maxMonthAmt = (insights.monthPoints.maxOfOrNull { it.amountMinor } ?: 1L).coerceAtLeast(1L)
    val avg = insights.sixMonthAverageMinor
    var selectedMonth by remember(insights) { mutableStateOf(insights.targetMonth) }
    var selectedDay by remember(selectedMonth) { mutableStateOf<Int?>(null) }
    val selectedMonthAmt = insights.monthPoints.firstOrNull { it.month == selectedMonth }?.amountMinor ?: 0L
    val selectedMonthEntries = insights.entryCountByMonth[selectedMonth] ?: 0
    val selectedDayTotals = insights.dayTotalsByMonth[selectedMonth].orEmpty()
    val deltaPct = if (avg > 0L) (((selectedMonthAmt - avg).toDouble() / avg.toDouble()) * 100.0).roundToInt() else 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(catColor.copy(alpha = 0.18f)),
                ) {
                    Icon(
                        CategoryIconCatalog.iconFor(insights.category.iconKey),
                        contentDescription = null,
                        tint = catColor,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = insights.category.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "6-month average: ${MoneyFormat.format(avg, currency, masked = privacyBlur)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (avg > 0L) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = catColor.copy(alpha = 0.16f),
                    ) {
                        val sign = if (deltaPct >= 0) "+" else ""
                        Text(
                            text = "$sign$deltaPct% vs avg",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = catColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // 6-Month Bar Sparkline
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    Text(
                        text = "Last 6 months",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp),
                    ) {
                        insights.monthPoints.forEach { pt ->
                            val ratio = (pt.amountMinor.toFloat() / maxMonthAmt.toFloat()).coerceIn(0.06f, 1f)
                            val isSelected = pt.month == selectedMonth
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedMonth = pt.month
                                        selectedDay = null
                                    }
                                    .padding(vertical = 2.dp),
                            ) {
                                if (pt.amountMinor > 0L) {
                                    Text(
                                        text = MoneyFormat.formatCompact(pt.amountMinor, currency, masked = privacyBlur),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                        color = if (isSelected) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.66f)
                                        .height((76f * ratio).dp)
                                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                        .background(if (isSelected) catColor else catColor.copy(alpha = 0.36f))
                                        .border(
                                            width = if (isSelected) 1.5.dp else 0.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                                        ),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = pt.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    ),
                                    color = if (isSelected) catColor else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Monthly Daily Spend Heatmap for selectedMonth
            val daysInMonth = selectedMonth.lengthOfMonth()
            val firstDayOfWeekOffset = selectedMonth.atDay(1).dayOfWeek.value - 1 // Mon = 0..Sun = 6
            val maxDayAmt = (selectedDayTotals.values.maxOrNull() ?: 1L).coerceAtLeast(1L)

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Text(
                                text = "${selectedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy"))}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "${MoneyFormat.format(selectedMonthAmt, currency, masked = privacyBlur)} • $selectedMonthEntries ${if (selectedMonthEntries == 1) "entry" else "entries"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        selectedDay?.let { day ->
                            val amt = selectedDayTotals[day] ?: 0L
                            Text(
                                text = "Day $day: ${MoneyFormat.format(amt, currency, masked = privacyBlur)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = catColor,
                            )
                        }
                    }

                    val totalCells = firstDayOfWeekOffset + daysInMonth
                    val rows = (totalCells + 6) / 7
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (r in 0 until rows) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                for (c in 0 until 7) {
                                    val cellIndex = r * 7 + c
                                    val dayNum = cellIndex - firstDayOfWeekOffset + 1
                                    if (dayNum in 1..daysInMonth) {
                                        val amt = selectedDayTotals[dayNum] ?: 0L
                                        val intensity = if (amt > 0L) {
                                            0.22f + 0.78f * (amt.toFloat() / maxDayAmt.toFloat())
                                        } else {
                                            0f
                                        }
                                        val isPicked = selectedDay == dayNum
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1.25f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (amt > 0L) catColor.copy(alpha = intensity)
                                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                )
                                                .border(
                                                    width = if (isPicked) 1.5.dp else 0.dp,
                                                    color = if (isPicked) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                                    shape = RoundedCornerShape(6.dp),
                                                )
                                                .clickable { selectedDay = dayNum },
                                        ) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = if (amt > 0L) FontWeight.Bold else FontWeight.Normal,
                                                ),
                                                color = if (intensity > 0.55f) Color.White else MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettleUpScreen(
    people: List<SettleUpPerson>,
    currency: String,
    onBack: () -> Unit,
    onRecordFriendEntry: (personName: String, amountMinor: Long, currency: String, iPaidForThem: Boolean, iOweThem: Boolean, note: String, day: Long?, via: String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    /** You pay back a friend you owe: clears the debt, adds no spend. */
    onPayFriendBack: (personName: String, amountMinor: Long, currency: String, note: String) -> Unit = { _, _, _, _ -> },
    onSettlePersonExpense: (personName: String, amountMinor: Long, currency: String, transactionId: Long?) -> Unit = { _, _, _, _ -> },
    onUndoPersonExpenseSettlement: (personName: String, transactionId: Long) -> Unit = { _, _ -> },
    onEditTransaction: (TransactionDetailRow) -> Unit = {},
    recentSettlements: List<com.justtrack.app.data.local.UndoEntry> = emptyList(),
    onUndoRecent: (Long) -> Unit = {},
    recurringIous: List<com.justtrack.app.domain.RecurringIou> = emptyList(),
    onAddRecurringIou: (personName: String, amountMinor: Long, currency: String, theyOweMe: Boolean, note: String) -> Unit = { _, _, _, _, _ -> },
    onStopRecurringIou: (Long) -> Unit = {},
    giftPools: List<com.justtrack.app.domain.GiftPool> = emptyList(),
    onCreateGiftPool: (name: String, totalMinor: Long, currency: String, friends: List<String>, includeMe: Boolean) -> Unit = { _, _, _, _, _ -> },
    openFor: String? = null,
    askNow: Boolean = false,
    onOpened: () -> Unit = {},
    /** What a trip left between you counts in the same balance, and is still recorded on that trip. */
    trips: List<com.justtrack.app.domain.TripSummary> = emptyList(),
    onOpenTrip: (String) -> Unit = {},
    /** Accounts to pay from when you cover a friend; the first is picked unless [defaultAccountId] says otherwise. */
    accounts: List<com.justtrack.app.data.local.AccountBalanceRow> = emptyList(),
    defaultAccountId: Long? = null,
    onPaidForFriend: (personName: String, amountMinor: Long, currency: String, note: String, accountId: Long, day: Long?, via: String?) -> Unit = { _, _, _, _, _, _, _ -> },
    /** Money that changed hands for a trip; an empty name is you. */
    onTripPayment: (tripName: String, from: String, to: String, amountMinor: Long, currency: String) -> Unit = { _, _, _, _, _ -> },
    /** Friends put away from Settle up; their entries stay in the records. */
    archived: List<SettleUpPerson> = emptyList(),
    onArchive: (List<String>) -> Unit = {},
    onUnarchive: (String) -> Unit = {},
) {
    val tripsOwed = trips.filter { trip -> trip.memberBalances.any { it.netOwedToYouMinor != 0L } }
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    // The + sheet: who it starts with, and whether it's to add something or to mark it paid.
    var adding by remember { mutableStateOf<Pair<String?, AddKind>?>(null) }
    var view by rememberSaveable { mutableStateOf(SettleView.ALL) }
    val friends = remember(people, trips) { com.justtrack.app.domain.FriendBalance.build(people, trips) }
    fun partsOf(f: com.justtrack.app.domain.FriendBalance) = (f.everyday?.recentEntries.orEmpty() + f.trips.filter { it.netMinor > 0L }.flatMap { it.entries }).distinctBy { it.id }.let { owedParts(it, f.name, currency) }

    val context = androidx.compose.ui.platform.LocalContext.current
    var reminderVersion by remember { mutableStateOf(0) }
    val reminders = remember(reminderVersion) { SettleUpReminders.all(context) }
    fun reminderFor(name: String): Long? = reminders.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
    var reminderTarget by remember { mutableStateOf<String?>(null) }
    var pendingReminder by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pendingReminder?.let { (name, millis) -> SettleUpReminders.set(context, name, millis) }
        pendingReminder = null
        reminderVersion++
    }
    fun setReminder(name: String, at: LocalDateTime) {
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingReminder = name to millis
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            SettleUpReminders.set(context, name, millis)
            reminderVersion++
        }
    }
    // A reminder has nothing left to do once that friend is settled.
    LaunchedEffect(friends, reminders) {
        val settled = friends.filter { it.settled }.map { it.name }
        val stale = reminders.keys.filter { key -> settled.any { it.equals(key, ignoreCase = true) } }
        if (stale.isNotEmpty()) {
            stale.forEach { SettleUpReminders.cancel(context, it) }
            reminderVersion++
        }
    }

    var openPerson by rememberSaveable { mutableStateOf<String?>(null) }
    var asking by remember { mutableStateOf<com.justtrack.app.domain.FriendBalance?>(null) }
    var askingFor by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(openFor, askNow, friends) {
        if (openFor == null || friends.isEmpty()) return@LaunchedEffect
        val person = friends.firstOrNull { it.name.equals(openFor, ignoreCase = true) }
        if (person != null) {
            if (askNow && person.netMinor != 0L) asking = person else openPerson = person.name
        }
        onOpened()
    }
    asking?.let { person ->
        val parts = partsOf(person)
        PaymentFlow(
            friend = person.name,
            amountMinor = kotlin.math.abs(person.netMinor),
            currency = currency,
            friendOwesYou = person.netMinor > 0L,
            note = parts.said(),
            parts = parts,
            only = askingFor,
            onDone = { asking = null; askingFor = null },
        )
    }

    reminderTarget?.let { name ->
        ReminderPicker(
            title = "Remind me about $name",
            current = reminderFor(name)?.let { LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), ZoneId.systemDefault()) },
            onPick = { at ->
                setReminder(name, at)
                reminderTarget = null
            },
            onRemove = {
                SettleUpReminders.cancel(context, name)
                reminderVersion++
                reminderTarget = null
            }.takeIf { reminderFor(name) != null },
            onDismiss = { reminderTarget = null },
        )
    }

    var search by rememberSaveable { mutableStateOf("") }
    // Tapping an entry shows what it is and where it stands first; editing is one more tap, so nothing changes by accident.
    var peek by remember { mutableStateOf<Pair<TransactionDetailRow, String>?>(null) }
    peek?.let { (tx, who) ->
        // The latest copy of the entry, so Mark paid and Undo show straight away.
        val live = people.firstNotNullOfOrNull { p -> p.recentEntries.firstOrNull { it.id == tx.id } } ?: tx
        EntryPeek(
            tx = live, person = who, masked = privacyBlur,
            onSettle = { amount -> onSettlePersonExpense(who, amount, live.currency, live.id) },
            onUndo = { onUndoPersonExpenseSettlement(who, live.id) },
            onEdit = { peek = null; onEditTransaction(live) },
            onAsk = friends.firstOrNull { it.name == who }?.takeIf { f -> f.netMinor > 0L && PaymentStore.enabled(context) && partsOf(f).any { it.id == live.id } }
                ?.let { p -> { peek = null; askingFor = live.id; asking = p } },
            onDismiss = { peek = null },
        )
    }
    // A search looks through everyone, settled too: names, what each entry was for, and amounts.
    val q = search.trim()
    val shown = remember(friends, view, q) {
        friends.filter { f ->
            if (q.isNotEmpty()) f.name.contains(q, ignoreCase = true) || f.trips.any { it.tripName.contains(q, ignoreCase = true) } || f.everyday?.let { settleMatches(it, q) } == true
            else when (view) {
                SettleView.OWE_YOU -> f.netMinor > 0L
                SettleView.YOU_OWE -> f.netMinor < 0L
                SettleView.SETTLED -> f.settled
                else -> !f.settled
            }
        }.sortedByDescending { kotlin.math.abs(it.netMinor) }
    }

    adding?.let { (startWith, kind) ->
        FriendEntrySheet(friends, currency, accounts, defaultAccountId, startWith, kind, onDismiss = { adding = null }) { e ->
            when {
                e.kind == AddKind.PAID_BACK && e.trip != null -> onTripPayment(e.trip, if (e.theyPay) e.friend else "", if (e.theyPay) "" else e.friend, e.amountMinor, currency)
                e.kind == AddKind.PAID_BACK && e.theyPay -> onSettlePersonExpense(e.friend, e.amountMinor, currency, null)
                e.kind == AddKind.PAID_BACK && com.justtrack.app.Experiments.ON -> onPayFriendBack(e.friend, e.amountMinor, currency, e.note)
                e.kind == AddKind.PAID_BACK -> onRecordFriendEntry(e.friend, e.amountMinor, currency, true, false, e.note, null, null)
                e.monthly -> onAddRecurringIou(e.friend, e.amountMinor, currency, e.kind == AddKind.I_PAID, e.note)
                e.kind == AddKind.I_PAID && e.accountId != null -> onPaidForFriend(e.friend, e.amountMinor, currency, e.note, e.accountId, e.day, e.via)
                else -> onRecordFriendEntry(e.friend, e.amountMinor, currency, e.kind == AddKind.I_PAID, e.kind == AddKind.THEY_PAID, e.note, e.day, e.via)
            }
            adding = null
        }
    }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showRecentUndo by remember { mutableStateOf(false) }
    var showRecurring by remember { mutableStateOf(false) }
    var showGiftPool by remember { mutableStateOf(false) }
    var showFinishedPools by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    var archiveAsk by remember { mutableStateOf<List<String>?>(null) }
    archiveAsk?.let { names ->
        AlertDialog(
            onDismissRequest = { archiveAsk = null },
            title = { Text(if (names.size == 1) "Archive ${names[0]}?" else "Archive all ${names.size} friends?") },
            text = {
                Text(
                    "Their entries stay in your records and your spending doesn't change. They just leave Settle up. " +
                        "Anything you add with them from now on shows here as usual. You can bring them back from Archived.",
                )
            },
            confirmButton = { Button(onClick = { onArchive(names); archiveAsk = null }) { Text("Archive") } },
            dismissButton = { TextButton(onClick = { archiveAsk = null }) { Text("Cancel") } },
        )
    }
    if (showArchived) {
        AlertDialog(
            onDismissRequest = { showArchived = false },
            title = { Text("Archived") },
            text = {
                if (archived.isEmpty()) {
                    Text("Nobody's archived.")
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    ) {
                        archived.forEach { person ->
                            val net = person.netOwedToYouMinor
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(person.personName, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        when {
                                            net > 0L -> "Owed you ${MoneyFormat.format(net, currency, masked = privacyBlur)} then"
                                            net < 0L -> "You owed ${MoneyFormat.format(-net, currency, masked = privacyBlur)} then"
                                            else -> "Square"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = { onUnarchive(person.personName) }) { Text("Bring back") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showArchived = false }) { Text("Done") } },
        )
    }
    if (showGiftPool) {
        GiftPoolDialog(
            currency = currency,
            knownFriends = people.map { it.personName },
            onDismiss = { showGiftPool = false },
            onCreate = { name, totalMinor, friends, includeMe ->
                onCreateGiftPool(name, totalMinor, currency, friends, includeMe)
                showGiftPool = false
            },
        )
    }
    if (showRecurring) {
        AlertDialog(
            onDismissRequest = { showRecurring = false },
            title = { Text("Monthly entries") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (recurringIous.isEmpty()) {
                        Text(
                            "None yet. When adding an entry, tick Repeat every month.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    recurringIous.forEach { rule ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    rule.note.ifBlank { rule.friend },
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                )
                                val amount = MoneyFormat.format(rule.amountMinor, rule.currency, masked = privacyBlur)
                                Text(
                                    (if (rule.theyOweMe) "${rule.friend} owes you $amount" else "You owe ${rule.friend} $amount") +
                                        " · on the ${com.justtrack.app.domain.RecurringIous.ordinal(rule.dayOfMonth)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onStopRecurringIou(rule.id) }) { Text("Stop") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showRecurring = false }) { Text("Done") } },
        )
    }
    if (showRecentUndo) {
        AlertDialog(
            onDismissRequest = { showRecentUndo = false },
            title = { Text("Settled in the last 24 hours") },
            text = {
                if (recentSettlements.isEmpty()) {
                    Text("Nothing to undo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    com.justtrack.app.ui.components.RecentUndoStrip(
                        title = "Tap Undo to put the amount back as owed.",
                        entries = recentSettlements,
                        onUndo = onUndoRecent,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showRecentUndo = false }) { Text("Done") } },
        )
    }

    Scaffold(
        topBar = { Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
            TopAppBar(
                title = {
                    Column {
                        Text("Settle up")
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (recentSettlements.isEmpty()) "Undo a settle" else "Undo a settle (${recentSettlements.size})",
                                    )
                                },
                                enabled = recentSettlements.isNotEmpty(),
                                onClick = {
                                    showMoreMenu = false
                                    showRecentUndo = true
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (recurringIous.isEmpty()) "Monthly entries" else "Monthly entries (${recurringIous.size})")
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showRecurring = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Start a gift pool") },
                                onClick = {
                                    showMoreMenu = false
                                    showGiftPool = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Archive everyone") },
                                enabled = people.isNotEmpty(),
                                onClick = {
                                    showMoreMenu = false
                                    archiveAsk = people.map { it.personName }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (archived.isEmpty()) "Archived" else "Archived (${archived.size})") },
                                onClick = {
                                    showMoreMenu = false
                                    showArchived = true
                                },
                            )
                        }
                    }
                },
            )
        } },
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = null to AddKind.I_PAID }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Friend Entry")
            }
        },
    ) { innerPadding ->
        if (friends.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(innerPadding)
                    .padding(32.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.Handshake,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Add what a friend owes you, or what you owe them. What a trip leaves between you shows here too.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 88.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item(key = "total") { SettleTotal(friends, currency) }

                val openPools = giftPools.filter { !it.complete }
                val finishedPools = giftPools.filter { it.complete }
                if (openPools.isNotEmpty() || finishedPools.isNotEmpty()) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Gift pools", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                            if (finishedPools.isNotEmpty()) {
                                TextButton(onClick = { showFinishedPools = !showFinishedPools }) {
                                    Text(if (showFinishedPools) "Hide done" else "Done (${finishedPools.size})")
                                }
                            }
                        }
                    }
                    val shownPools = if (showFinishedPools) openPools + finishedPools else openPools
                    items(shownPools.size, key = { "pool-" + shownPools[it].transactionId }) { index ->
                        val pool = shownPools[index]
                        if (index > 0) Spacer(Modifier.height(8.dp))
                        GiftPoolCard(
                            pool = pool,
                            onMarkPaid = { member -> onSettlePersonExpense(member.name, member.leftMinor, pool.currency, pool.transactionId) },
                        )
                    }
                }

                if (friends.size > 3) item(key = "search") { Box(Modifier.padding(top = 14.dp)) { com.justtrack.app.ui.components.SlimSearch(search, { search = it.take(40); expanded.clear() }, "Find a friend, a bill or an amount") } }
                val views = SettleView.entries.filter { v ->
                    when (v) {
                        SettleView.ALL -> true
                        SettleView.OWE_YOU, SettleView.YOU_OWE -> friends.any { it.netMinor > 0L } && friends.any { it.netMinor < 0L }
                        SettleView.TRIPS -> tripsOwed.isNotEmpty()
                        SettleView.SETTLED -> friends.any { it.settled }
                    }
                }
                val now = view.takeIf { it in views } ?: SettleView.ALL
                if (q.isEmpty() && views.size > 1) item(key = "views") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
                        views.forEach { v -> FilterChip(selected = now == v, onClick = { view = v }, label = { Text(v.label) }) }
                    }
                }
                if (q.isEmpty() && now == SettleView.TRIPS) {
                    items(tripsOwed, key = { "trip-" + it.tripName }) { trip -> TripOwedRows(trip, currency) { onOpenTrip(trip.tripName) } }
                    return@LazyColumn
                }
                if (shown.isEmpty()) item(key = "none") {
                    Text(if (q.isNotEmpty()) "No one matches \"$q\"." else "Nobody here. Tap + to add something.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp, vertical = 20.dp))
                }
                listOf<Pair<String, (com.justtrack.app.domain.FriendBalance) -> Boolean>>(
                    "They owe you" to { it.netMinor > 0L }, "You owe them" to { it.netMinor < 0L }, "Evens out" to { it.netMinor == 0L && !it.settled }, "Settled" to { it.settled },
                ).forEach { (title, fits) ->
                    val rows = shown.filter(fits)
                    if (rows.isEmpty()) return@forEach
                    item(key = "head-$title") { SettleHeading(title, rows.sumOf { it.netMinor }.takeIf { it != 0L }?.let { MoneyFormat.format(kotlin.math.abs(it), currency, masked = privacyBlur) }.orEmpty()) }
                    items(rows, key = { "friend-" + it.name }) { friend ->
                        val net = friend.netMinor
                        val parts = remember(friend, currency) { partsOf(friend) }
                        val hits = remember(friend, q) { friend.everyday?.let { settleHits(it, q) }.orEmpty() }
                        // All of what you owe them is their own money from a refunded order: say so, and what happens to it.
                        val holding = net < 0L && (friend.everyday?.heldMinor ?: 0L) >= -net
                        val what = when {
                            hits.isNotEmpty() -> friend.everyday?.recentEntries.orEmpty().filter { it.id in hits }.joinToString(", ") { it.description.ifBlank { it.categoryName ?: "" } }
                            holding -> "From a refunded order, goes to the next thing you buy for them"
                            else -> {
                                val on = friend.trips.joinToString(" and ") { it.tripName }
                                val day = friend.everyday?.recentEntries.orEmpty().let { owedParts(it, friend.name, currency) }.said()
                                    .ifEmpty { friend.everyday?.takeIf { it.netOwedToYouMinor != 0L }?.recentEntries?.firstOrNull { !it.tripPaidBy.isNullOrBlank() }?.description.orEmpty() }
                                listOf(day, if (on.isEmpty()) "" else "$on trip").filter { it.isNotEmpty() }.joinToString(", ")
                            }
                        }
                        // How long the oldest of it has been open, once that's worth saying.
                        val waiting = if (net > 0L) parts.minOfOrNull { it.epochDay }?.let { LocalDate.now().toEpochDay() - it }?.takeIf { it >= 7L } else null
                        val reminderAt = reminderFor(friend.name)?.takeIf { !friend.settled }
                        val notes = listOfNotNull(
                            waiting?.let { if (it >= 60L) "Waiting ${it / 30} months" else "Waiting $it days" },
                            reminderAt?.let { "Reminder " + SettleReminderTimes.describe(LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), ZoneId.systemDefault()).toKotlinLocalDateTime(), LocalDateTime.now().toKotlinLocalDateTime()) },
                        ).joinToString(", ")
                        val canAsk = net != 0L && !holding && PaymentStore.enabled(context)
                        FriendRow(
                            friend, currency, what, notes, late = (waiting ?: 0L) >= 30L,
                            action = if (friend.settled || net == 0L) null else if (canAsk) (if (net > 0L) "Ask" else "Pay") else "Paid",
                            actionLabel = if (!canAsk) "Mark paid with ${friend.name}" else if (net > 0L) "Ask ${friend.name} to pay" else "Pay ${friend.name}",
                            onAction = { if (canAsk) asking = friend else adding = friend.name to AddKind.PAID_BACK },
                            onOpen = { openPerson = friend.name },
                        )
                    }
                }
            }
        }
    }

    // One friend, opened: what's between you, the ways to settle it, and every entry by month.
    val opened = openPerson?.let { name -> friends.firstOrNull { it.name == name } }
    if (opened != null) {
        val person = opened.everyday ?: SettleUpPerson(opened.name, 0L, 0L, emptyList())
        ModalBottomSheet(onDismissRequest = { openPerson = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            // A search that found an entry (not just the name) opens the person, with that entry lit up.
            val hits = remember(person, search) { settleHits(person, search) }
            val net = opened.netMinor
            val netColor = when {
                net > 0L -> trackerColors.income
                net < 0L -> trackerColors.expense
                else -> MaterialTheme.colorScheme.primary
            }
            val parts = remember(opened, currency) { partsOf(opened) }
            // All of what you owe them is their own money from a refunded order: say so, and what happens to it.
            val holding = net < 0L && person.heldMinor >= -net
            val subline = if (holding) "From a refunded order · goes to the next thing you buy for ${person.personName}"
            else parts.said().ifEmpty { "${person.recentEntries.size} ${if (person.recentEntries.size == 1) "entry" else "entries"}" }
            val reminderAt = reminderFor(person.personName)

            Column(Modifier.sheetScroll().padding(bottom = 24.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                    FriendBadge(person.personName, 64.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(person.personName, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (opened.settled) "All settled" else MoneyFormat.format(kotlin.math.abs(net), currency, masked = privacyBlur),
                        style = MaterialTheme.typography.displaySmall,
                        color = if (net == 0L) MaterialTheme.colorScheme.onSurface else netColor,
                    )
                    Text(
                        if (net > 0L) "${person.personName} owes you" else if (holding) "Theirs, with you" else if (net < 0L) "You owe ${person.personName}" else if (opened.settled) "Nothing between you now" else "It evens out across trips and everyday",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (holding) Text(subline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                    if (reminderAt != null && net != 0L) Text(
                        "Reminder " + SettleReminderTimes.describe(
                            LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(reminderAt), ZoneId.systemDefault()).toKotlinLocalDateTime(),
                            LocalDateTime.now().toKotlinLocalDateTime(),
                        ),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                if (!opened.settled) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, bottom = 12.dp),
                    ) {
                        if (net != 0L && !holding) PaymentRequestAction(
                            friend = person.personName,
                            amountMinor = kotlin.math.abs(net),
                            currency = currency,
                            friendOwesYou = net > 0L,
                            note = parts.said(),
                            parts = parts,
                            label = if (net > 0L) PayMessages.ask(person.personName, LocalDate.now().toEpochDay()) else "Pay",
                            modifier = Modifier.weight(1f).height(48.dp),
                        )
                        OutlinedButton(
                            onClick = { adding = person.personName to AddKind.PAID_BACK },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text(if (net > 0L) "They paid" else if (net < 0L) "I paid" else "Mark paid", maxLines = 1)
                        }
                        IconButton(onClick = { reminderTarget = person.personName }) {
                            Icon(
                                if (reminderAt != null) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                contentDescription = if (reminderAt != null) "Change reminder" else "Remind me",
                                tint = if (reminderAt != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                    }
                }

                opened.trips.filter { it.netMinor != 0L }.forEach { part ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Open the trip") { openPerson = null; onOpenTrip(part.tripName) }.heightIn(min = 56.dp).padding(horizontal = 20.dp, vertical = 6.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(part.tripName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Trip, open it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            (if (part.netMinor > 0L) "owes you " else "you owe ") + MoneyFormat.format(kotlin.math.abs(part.netMinor), currency, masked = privacyBlur),
                            style = MaterialTheme.typography.bodyMedium, color = if (part.netMinor > 0L) trackerColors.income else trackerColors.expense,
                        )
                    }
                }
                if (opened.everyday != null) Box(Modifier.padding(horizontal = 6.dp)) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                                ) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Spacer(Modifier.height(6.dp))
                                    var lastMonth: java.time.YearMonth? = null
                                    person.recentEntries.forEach { tx ->
                                        val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                                        // Entries under a heading per month, so older ones are easy to tell apart.
                                        val month = java.time.YearMonth.from(d)
                                        if (month != lastMonth) {
                                            lastMonth = month
                                            Text(
                                                month.format(java.time.format.DateTimeFormatter.ofPattern(if (month.year == LocalDate.now().year) "MMMM" else "MMMM yyyy")),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                                            )
                                        }
                                        val isLegacyBack = tx.type == TransactionType.INCOME
                                        val remainingShare = TripSettlementEngine.remainingMemberShares(
                                            type = tx.type,
                                            tripOwedMinor = tx.tripOwedMinor,
                                            tripSettledMinor = tx.tripSettledMinor,
                                            tripSplitWith = tx.tripSplitWith,
                                            tripSplitShares = tx.tripSplitShares,
                                            tripPaidBy = tx.tripPaidBy,
                                            tripSettledShares = tx.tripSettledShares,
                                        ).entries.firstOrNull { it.key.equals(person.personName, ignoreCase = true) }?.value ?: 0L
                                        val settledForPerson = TripSettlementEngine.settledMemberShares(tx.tripSettledShares)
                                            .entries.firstOrNull { it.key.equals(person.personName, ignoreCase = true) }?.value ?: 0L
                                        val held = com.justtrack.app.domain.HeldMoney.isHeld(tx.type, tx.via)
                                        val refunded = !held && tx.type == TransactionType.EXPENSE && remainingShare == 0L && settledForPerson == 0L && tx.description.contains("refunded", ignoreCase = true)

                                        val hit = tx.id in hits
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .then(if (hit) Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) else Modifier)
                                                .clickable { peek = tx to person.personName }
                                                .heightIn(min = 56.dp)
                                                .padding(vertical = 6.dp, horizontal = if (hit) 8.dp else 0.dp),
                                        ) {
                                            com.justtrack.app.ui.components.SpendVia.of(tx.via)?.let {
                                                com.justtrack.app.ui.components.ViaMark(it, 32.dp)
                                                Spacer(Modifier.width(12.dp))
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = litUp(tx.description.ifBlank { tx.categoryName ?: person.personName }, if (hit) search else "", MaterialTheme.colorScheme.primary),
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val day = d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                                                val statusText = when {
                                                    held && tx.amountMinor > 0L -> "$day, Theirs, with you"
                                                    held -> "$day, Used for the next order, or given back"
                                                    refunded -> "$day, Refunded, nothing owed on it now"
                                                    remainingShare > 0L && settledForPerson > 0L ->
                                                        "${d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))}, ${MoneyFormat.formatCompact(remainingShare, tx.currency, masked = privacyBlur)} left"
                                                    settledForPerson > 0L ->
                                                        "${d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))}, Settled ${MoneyFormat.formatCompact(settledForPerson, tx.currency, masked = privacyBlur)}"
                                                    else -> d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                                                }
                                                Text(
                                                    text = statusText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (settledForPerson > 0L && remainingShare == 0L) trackerColors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            // Tap a line for what can be done with it; the list itself stays easy to read.
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (remainingShare > 0L) {
                                                    Text(MoneyFormat.format(remainingShare, tx.currency, masked = privacyBlur), style = MaterialTheme.typography.bodyLarge, color = netColor, maxLines = 1)
                                                } else if (settledForPerson > 0L) {
                                                    Text("Paid", style = MaterialTheme.typography.labelLarge, color = trackerColors.income)
                                                } else if (held || refunded) {
                                                    Text(
                                                        text = if (held && tx.amountMinor > 0L) MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur) else if (held) "Done" else "Refunded",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = if (held && tx.amountMinor > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                } else if (!tx.tripPaidBy.isNullOrBlank() && tx.type == TransactionType.EXPENSE) {
                                                    // They paid: what you owe is your part, not the whole bill.
                                                    val yours = tx.tripOwedMinor.coerceIn(0L, tx.amountMinor)
                                                    Text(
                                                        if (yours > 0L) MoneyFormat.format(yours, tx.currency, masked = privacyBlur) else "Not yours",
                                                        style = MaterialTheme.typography.labelLarge, color = if (yours > 0L) trackerColors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                } else {
                                                    Text(
                                                        text = if (isLegacyBack) {
                                                            "+${MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur)}"
                                                        } else {
                                                            MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur)
                                                        },
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = if (isLegacyBack) trackerColors.income else trackerColors.expense,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    // Kept out of the way: only there once a friend is opened.
                                    TextButton(
                                        onClick = { archiveAsk = listOf(person.personName) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.align(Alignment.End),
                                    ) {
                                        Text("Archive", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                }
            }
        }
    }
}

/** The same face a friend has on trips. */
@Composable
private fun FriendBadge(name: String, size: androidx.compose.ui.unit.Dp = 44.dp) = com.justtrack.app.ui.trips.Face(name.ifBlank { "?" }, size)

private fun amountFits(minor: Long, q: String): Boolean {
    val plain = q.removePrefix("₹").replace(",", "")
    val number = plain.toBigDecimalOrNull() ?: return false
    val whole = kotlin.math.abs(minor) / 100
    return java.math.BigDecimal(kotlin.math.abs(minor)).movePointLeft(2).compareTo(number) == 0 || whole.toString().startsWith(plain)
}

private fun entryFits(e: com.justtrack.app.data.local.TransactionDetailRow, q: String) =
    e.description.lowercase().contains(q) || e.categoryName?.lowercase()?.contains(q) == true || amountFits(e.amountMinor, q)

/** Whether [person] fits a search: their name, what an entry was for, its category, or an amount. */
internal fun settleMatches(person: SettleUpPerson, query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    if (person.personName.lowercase().contains(q)) return true
    if (amountFits(person.netOwedToYouMinor, q)) return true
    return person.recentEntries.any { entryFits(it, q) }
}

/** The entries of [person] a search found, by id: none when the search is blank or only names them. */
internal fun settleHits(person: SettleUpPerson, query: String): Set<Long> {
    val q = query.trim().lowercase()
    if (q.isEmpty() || person.personName.lowercase().contains(q)) return emptySet()
    return person.recentEntries.filter { entryFits(it, q) }.map { it.id }.toSet()
}

/** [text] with every place [query] appears in bold and [color]. */
private fun litUp(text: String, query: String, color: androidx.compose.ui.graphics.Color): androidx.compose.ui.text.AnnotatedString {
    val q = query.trim()
    if (q.isEmpty()) return androidx.compose.ui.text.AnnotatedString(text)
    return androidx.compose.ui.text.buildAnnotatedString {
        var at = 0
        while (true) {
            val i = text.indexOf(q, at, ignoreCase = true)
            if (i < 0) { append(text.substring(at)); break }
            append(text.substring(at, i))
            pushStyle(androidx.compose.ui.text.SpanStyle(color = color, fontWeight = FontWeight.Bold))
            append(text.substring(i, i + q.length)); pop()
            at = i + q.length
        }
    }
}

/** One entry with a friend, before anything changes: what it was, the whole bill, their part and where it stands. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryPeek(
    tx: TransactionDetailRow,
    person: String,
    masked: Boolean,
    onSettle: (Long) -> Unit,
    onUndo: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    onAsk: (() -> Unit)? = null,
) {
    val colors = LocalTrackerColors.current
    fun money(m: Long) = MoneyFormat.format(m, tx.currency, masked = masked)
    val share = TripSettlementEngine.initialMemberShares(tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, tx.tripPaidBy)
        .entries.firstOrNull { it.key.equals(person, ignoreCase = true) }?.value ?: 0L
    val left = TripSettlementEngine.remainingMemberShares(tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, tx.tripPaidBy, tx.tripSettledShares)
        .entries.firstOrNull { it.key.equals(person, ignoreCase = true) }?.value ?: 0L
    val paid = TripSettlementEngine.settledMemberShares(tx.tripSettledShares).entries.firstOrNull { it.key.equals(person, ignoreCase = true) }?.value ?: 0L
    val theyPaid = !tx.tripPaidBy.isNullOrBlank()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tx.description.ifBlank { tx.categoryName ?: "Entry" }, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    LocalDate.ofEpochDay(tx.dateEpochDay).format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy")),
                    com.justtrack.app.ui.components.SpendVia.of(tx.via)?.label, tx.categoryName, tx.accountName, tx.tripTag?.let { "Trip: $it" },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (theyPaid) PeekLine("Paid by", person) else PeekLine("You paid", money(tx.amountMinor + tx.tripSettledMinor))
                    if (share > 0L) PeekLine("$person's part", money(share))
                    if (theyPaid) PeekLine("Your part", money(tx.tripOwedMinor))
                    if (paid > 0L) PeekLine("Paid back", money(paid), colors.income)
                    HorizontalDivider(Modifier.padding(vertical = 2.dp))
                    when {
                        theyPaid -> PeekLine("You owe $person", money(tx.tripOwedMinor), colors.expense, bold = true)
                        left > 0L -> PeekLine("$person still owes", money(left), colors.expense, bold = true)
                        share > 0L -> PeekLine("All paid back", "✓", colors.income, bold = true)
                        else -> PeekLine("Nothing owed on it", "", bold = true)
                    }
                }
            }
            // One button per line, so a big amount never squeezes or wraps.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                when {
                    !theyPaid && left > 0L -> Button(onClick = { onSettle(left) }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                        Text("Mark paid · ${money(left)}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    !theyPaid && paid > 0L -> OutlinedButton(onClick = onUndo, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Undo paid back") }
                    else -> {}
                }
                if (onAsk != null) OutlinedButton(onClick = onAsk, modifier = Modifier.fillMaxWidth().height(50.dp).semantics { contentDescription = "Ask for only ${tx.description.ifBlank { "this" }}" }) { Text("Ask for only this") }
                OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Edit entry") }
            }
        }
    }
}

@Composable
private fun PeekLine(label: String, value: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = if (bold) MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold) else MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium), color = color)
    }
}
