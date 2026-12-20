package com.justtrack.app.ui.insights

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
import androidx.compose.material3.ModalBottomSheet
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
    onRecordFriendEntry: (personName: String, amountMinor: Long, currency: String, iPaidForThem: Boolean, iOweThem: Boolean, note: String) -> Unit = { _, _, _, _, _, _ -> },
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
    /** Trips are settled inside each trip, so they're shown apart from everyday money, even with the same friend. */
    trips: List<com.justtrack.app.domain.TripSummary> = emptyList(),
    onOpenTrip: (String) -> Unit = {},
    /** Accounts to pay from when you cover a friend; the first is picked unless [defaultAccountId] says otherwise. */
    accounts: List<com.justtrack.app.data.local.AccountBalanceRow> = emptyList(),
    defaultAccountId: Long? = null,
    onPaidForFriend: (personName: String, amountMinor: Long, currency: String, note: String, accountId: Long) -> Unit = { _, _, _, _, _ -> },
    /** Friends put away from Settle up; their entries stay in the records. */
    archived: List<SettleUpPerson> = emptyList(),
    onArchive: (List<String>) -> Unit = {},
    onUnarchive: (String) -> Unit = {},
) {
    var tripsTab by remember { mutableStateOf(false) }
    val tripsOwed = trips.filter { trip -> trip.memberBalances.any { it.netOwedToYouMinor != 0L } }
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    var settleTarget by remember { mutableStateOf<SettleUpPerson?>(null) }
    var showAddIouDialog by remember { mutableStateOf(false) }
    var showSettled by remember { mutableStateOf(false) }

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
    LaunchedEffect(people, reminders) {
        val settled = people.filter { it.netOwedToYouMinor == 0L }.map { it.personName }
        val stale = reminders.keys.filter { key -> settled.any { it.equals(key, ignoreCase = true) } }
        if (stale.isNotEmpty()) {
            stale.forEach { SettleUpReminders.cancel(context, it) }
            reminderVersion++
        }
    }

    var asking by remember { mutableStateOf<SettleUpPerson?>(null) }
    var askingFor by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(openFor, askNow, people) {
        if (openFor == null || people.isEmpty()) return@LaunchedEffect
        val person = people.firstOrNull { it.personName.equals(openFor, ignoreCase = true) }
        if (person != null) {
            if (askNow && person.netOwedToYouMinor != 0L) asking = person else expanded[person.personName] = true
        }
        onOpened()
    }
    asking?.let { person ->
        PaymentFlow(
            friend = person.personName,
            amountMinor = kotlin.math.abs(person.netOwedToYouMinor),
            currency = currency,
            friendOwesYou = person.netOwedToYouMinor > 0L,
            note = owedParts(person.recentEntries, person.personName, currency).said(),
            parts = owedParts(person.recentEntries, person.personName, currency),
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
            onDismiss = { peek = null },
        )
    }
    // A search looks through everyone, settled too: names, what each entry was for, and amounts.
    val displayedPeople = remember(people, showSettled, search) {
        val q = search.trim()
        if (q.isNotEmpty()) people.filter { settleMatches(it, q) }
        else if (showSettled) people else people.filter { it.netOwedToYouMinor != 0L }
    }

    val totalOwedToYou = remember(people) { people.filter { it.netOwedToYouMinor > 0L }.sumOf { it.netOwedToYouMinor } }
    val totalYouOwe = remember(people) { people.filter { it.netOwedToYouMinor < 0L }.sumOf { -it.netOwedToYouMinor } }

    settleTarget?.let { target ->
        val net = target.netOwedToYouMinor
        val receiving = net >= 0L
        var amountDraft by remember(target.personName) {
            mutableStateOf(MoneyFormat.formatPlainNumber(kotlin.math.abs(net)))
        }
        var noteDraft by remember(target.personName) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { settleTarget = null },
            title = { Text("Settle with ${target.personName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (receiving) {
                            "${target.personName} owes you ${MoneyFormat.format(net, currency, masked = privacyBlur)}."
                        } else {
                            "You owe ${target.personName} ${MoneyFormat.format(-net, currency, masked = privacyBlur)}."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    val upiAmount = amountDraft.trim().replace(",", "").toBigDecimalOrNull()
                        ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong() ?: 0L
                    PaymentRequestAction(
                        friend = target.personName,
                        amountMinor = upiAmount,
                        currency = currency,
                        friendOwesYou = receiving,
                        note = noteDraft,
                    )
                    Text(
                        text = if (receiving) "Record what you received" else "Record what you paid",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = amountDraft,
                        onValueChange = { amountDraft = it },
                        label = { Text("Amount (${MoneyFormat.symbolFor(currency)})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                val minor = amountDraft.trim().replace(",", "").toBigDecimalOrNull()
                    ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong() ?: 0L
                Button(
                    enabled = minor > 0L,
                    onClick = {
                        if (receiving) {
                            onSettlePersonExpense(target.personName, minor, currency, null)
                        } else if (com.justtrack.app.Experiments.ON && target.netOwedToYouMinor < 0L) {
                            onPayFriendBack(target.personName, minor, currency, noteDraft)
                        } else {
                            onRecordFriendEntry(target.personName, minor, currency, true, false, noteDraft)
                        }
                        settleTarget = null
                    },
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { settleTarget = null }) { Text("Cancel") }
            },
        )
    }

    if (showAddIouDialog) {
        var nameDraft by remember { mutableStateOf("") }
        var amountDraft by remember { mutableStateOf("") }
        var noteDraft by remember { mutableStateOf("") }
        var entryMode by remember { mutableStateOf(0) } // 0 = I paid for them, 1 = I owe them, 2 = Settle a balance
        var repeatMonthly by remember { mutableStateOf(false) }
        var payFrom by remember { mutableStateOf(defaultAccountId?.takeIf { id -> accounts.any { it.accountId == id } } ?: accounts.firstOrNull()?.accountId) }
        val todayDay = remember { java.time.LocalDate.now().dayOfMonth }
        fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = privacyBlur)
        val minor = amountDraft.trim().replace(",", "").toBigDecimalOrNull()
            ?.takeIf { it.signum() > 0 && it < BigDecimal(100_000_000) }
            ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong() ?: 0L
        // Repaid only makes sense against someone with a balance, so it's picked from them rather than typed.
        val open = remember(people) { people.filter { it.netOwedToYouMinor != 0L }.sortedByDescending { kotlin.math.abs(it.netOwedToYouMinor) } }
        val settling = open.firstOrNull { it.personName.equals(nameDraft.trim(), ignoreCase = true) }
        val owed = settling?.let { kotlin.math.abs(it.netOwedToYouMinor) } ?: 0L
        val tooMuch = entryMode == 2 && settling != null && minor > owed
        val known = remember(people) { people.map { it.personName }.distinctBy { it.lowercase() } }

        AlertDialog(
            onDismissRequest = { showAddIouDialog = false },
            title = { Text(if (entryMode == 2) "Settle a balance" else "Add an entry") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
                        listOf("I paid for them", "I owe them", "Repaid").forEachIndexed { index, label ->
                            FilterChip(
                                selected = entryMode == index,
                                onClick = {
                                    entryMode = index
                                    if (index == 2) {
                                        // Start from someone who actually has a balance.
                                        val pick = open.firstOrNull { it.personName.equals(nameDraft.trim(), ignoreCase = true) } ?: open.firstOrNull()
                                        nameDraft = pick?.personName.orEmpty()
                                        amountDraft = pick?.let { MoneyFormat.formatPlainNumber(kotlin.math.abs(it.netOwedToYouMinor)) }.orEmpty()
                                    }
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                    if (entryMode == 2) {
                        if (open.isEmpty()) {
                            Text("Everyone's square. Nothing to settle.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text("Who", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            open.forEach { person ->
                                val net = person.netOwedToYouMinor
                                val picked = person.personName.equals(nameDraft.trim(), ignoreCase = true)
                                androidx.compose.material3.Surface(
                                    onClick = { nameDraft = person.personName; amountDraft = MoneyFormat.formatPlainNumber(kotlin.math.abs(net)) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (picked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                        androidx.compose.material3.RadioButton(selected = picked, onClick = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(person.personName, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1)
                                        Text(
                                            if (net > 0L) "owes you ${money(net)}" else "you owe ${money(-net)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (net > 0L) trackerColors.income else trackerColors.expense,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it.take(40) },
                            label = { Text("Friend") },
                            placeholder = { Text("Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val suggestions = known.filter { name -> nameDraft.isBlank() || (name.contains(nameDraft.trim(), ignoreCase = true) && !name.equals(nameDraft.trim(), ignoreCase = true)) }.take(8)
                        if (suggestions.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
                                suggestions.forEach { name ->
                                    androidx.compose.material3.AssistChip(onClick = { nameDraft = name }, label = { Text(name) })
                                }
                            }
                        }
                    }
                    if (entryMode != 2 || open.isNotEmpty()) {
                        OutlinedTextField(
                            value = amountDraft,
                            onValueChange = { amountDraft = it.take(12) },
                            label = { Text("Amount (${MoneyFormat.symbolFor(currency)})") },
                            isError = tooMuch,
                            supportingText = if (entryMode == 2 && settling != null) {
                                {
                                    Text(
                                        when {
                                            minor <= 0L -> "Enter what was paid"
                                            tooMuch -> "That's more than the ${money(owed)} on the books"
                                            minor == owed -> "All square with ${settling.personName} after this"
                                            settling.netOwedToYouMinor > 0L -> "${settling.personName} will still owe ${money(owed - minor)}"
                                            else -> "You'll still owe ${settling.personName} ${money(owed - minor)}"
                                        },
                                    )
                                }
                            } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (entryMode != 2 || (settling != null && settling.netOwedToYouMinor < 0L)) {
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it.take(80) },
                            label = { Text("Note (optional)") },
                            placeholder = { Text(if (repeatMonthly) "Wi-Fi, rent, Netflix" else "") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (entryMode == 0 && accounts.isNotEmpty()) {
                        Text(
                            "Paid from · goes in Friends, not your spend",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                        ) {
                            accounts.forEach { acc ->
                                FilterChip(
                                    selected = payFrom == acc.accountId,
                                    onClick = { payFrom = acc.accountId },
                                    label = { Text(acc.name) },
                                )
                            }
                        }
                    }
                    if (entryMode != 2) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { repeatMonthly = !repeatMonthly },
                        ) {
                            androidx.compose.material3.Checkbox(checked = repeatMonthly, onCheckedChange = { repeatMonthly = it })
                            Text(
                                "Repeat every month on the ${com.justtrack.app.domain.RecurringIous.ordinal(todayDay)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = minor > 0L && !tooMuch && if (entryMode == 2) settling != null else nameDraft.trim().isNotEmpty(),
                    onClick = {
                        val name = nameDraft.trim()
                        when {
                            entryMode == 2 && settling != null && settling.netOwedToYouMinor > 0L ->
                                onSettlePersonExpense(settling.personName, minor, currency, null)
                            entryMode == 2 && settling != null ->
                                onPayFriendBack(settling.personName, minor, currency, noteDraft)
                            entryMode == 0 && !repeatMonthly && payFrom != null ->
                                onPaidForFriend(name, minor, currency, noteDraft, payFrom!!)
                            repeatMonthly ->
                                onAddRecurringIou(name, minor, currency, entryMode == 0, noteDraft)
                            else ->
                                onRecordFriendEntry(name, minor, currency, entryMode == 0, entryMode == 1, noteDraft)
                        }
                        showAddIouDialog = false
                    },
                ) {
                    Text(
                        when {
                            entryMode != 2 -> "Save"
                            settling != null && settling.netOwedToYouMinor > 0L -> "They paid me"
                            settling != null && settling.heldMinor > 0L -> "I gave it back"
                            settling != null -> "I paid them"
                            else -> "Save"
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddIouDialog = false }) { Text("Cancel") }
            },
        )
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
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !tripsTab, onClick = { tripsTab = false }, label = { Text("Everyday") })
                FilterChip(selected = tripsTab, onClick = { tripsTab = true }, label = { Text(if (tripsOwed.isEmpty()) "Trips" else "Trips · ${tripsOwed.size}") })
            }
        } },
        floatingActionButton = {
            if (!tripsTab) FloatingActionButton(onClick = { showAddIouDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Friend Entry")
            }
        },
    ) { innerPadding ->
        if (tripsTab) {
            TripsOwed(tripsOwed, currency, privacyBlur, innerPadding, onOpenTrip)
        } else if (people.isEmpty()) {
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
                        text = "Add what a friend owes you, or what you owe them. Trip splits stay in each trip.",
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { OwedTotals(totalOwedToYou, totalYouOwe, currency, privacyBlur, people.count { it.netOwedToYouMinor > 0L }, people.count { it.netOwedToYouMinor < 0L }) }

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
                        GiftPoolCard(
                            pool = pool,
                            onMarkPaid = { member -> onSettlePersonExpense(member.name, member.leftMinor, pool.currency, pool.transactionId) },
                        )
                    }
                }

                // A slim, quiet search: a pill the height of a chip, no outline.
                if (people.size > 3) item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, end = 4.dp)) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (search.isEmpty()) Text("Search", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                androidx.compose.foundation.text.BasicTextField(
                                    value = search,
                                    onValueChange = { search = it.take(40); expanded.clear() },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (search.isNotEmpty()) IconButton(onClick = { search = ""; expanded.clear() }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                if (search.isNotBlank() && displayedPeople.isEmpty()) item {
                    Text("No one matches \"${search.trim()}\".", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                }
                if (search.isBlank()) item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = !showSettled,
                            onClick = { showSettled = false },
                            label = { Text("Unsettled (${people.count { it.netOwedToYouMinor != 0L }})") },
                        )
                        FilterChip(
                            selected = showSettled,
                            onClick = { showSettled = true },
                            label = { Text("All (${people.size})") },
                        )
                    }
                }

                // Grouped: who owes you, who you owe, then the settled ones, each under its own heading.
                val grouped = if (search.isBlank()) listOf(
                    "Owe you" to displayedPeople.filter { it.netOwedToYouMinor > 0L },
                    "You owe" to displayedPeople.filter { it.netOwedToYouMinor < 0L },
                    "Settled" to displayedPeople.filter { it.netOwedToYouMinor == 0L },
                ).filter { it.second.isNotEmpty() } else listOf("" to displayedPeople)
                grouped.forEach { (heading, group) ->
                if (heading.isNotEmpty()) item(key = "h-$heading") {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Text(heading, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Spacer(Modifier.width(8.dp))
                        Text("${group.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(group, key = { it.personName }) { person ->
                    // A search that found an entry (not just the name) opens the person, with that entry lit up.
                    val hits = remember(person, search) { settleHits(person, search) }
                    val isExpanded = expanded[person.personName] ?: hits.isNotEmpty()
                    val net = person.netOwedToYouMinor
                    val netColor = when {
                        net > 0L -> trackerColors.income
                        net < 0L -> trackerColors.expense
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val parts = remember(person, currency) { owedParts(person.recentEntries, person.personName, currency) }
                    // All of what you owe them is their own money from a refunded order: say so, and what happens to it.
                    val holding = net < 0L && person.heldMinor >= -net
                    val subline = if (holding) "From a refunded order · goes to the next thing you buy for ${person.personName}"
                    else parts.said().ifEmpty { "${person.recentEntries.size} ${if (person.recentEntries.size == 1) "entry" else "entries"}" }
                    val reminderAt = reminderFor(person.personName)

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expanded[person.personName] = !isExpanded }
                                    .padding(14.dp),
                            ) {
                                FriendBadge(person.personName)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = person.personName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = subline,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    // How long it's been waiting: the oldest entry still open.
                                    if (net != 0L && !holding) {
                                        val oldest = person.recentEntries.minOfOrNull { it.dateEpochDay }
                                        val days = oldest?.let { LocalDate.now().toEpochDay() - it } ?: 0L
                                        if (days >= 7L) Text(
                                            if (days >= 60L) "Waiting ${days / 30} months" else "Waiting ${days / 7} ${if (days / 7 == 1L) "week" else "weeks"}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (days >= 30L) trackerColors.expense else MaterialTheme.colorScheme.tertiary,
                                        )
                                    }
                                    if (reminderAt != null && net != 0L) {
                                        Text(
                                            text = "Reminder " + SettleReminderTimes.describe(
                                                LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(reminderAt), ZoneId.systemDefault()).toKotlinLocalDateTime(),
                                                LocalDateTime.now().toKotlinLocalDateTime(),
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                                    if (net != 0L) {
                                        Text(
                                            MoneyFormat.format(kotlin.math.abs(net), currency, masked = privacyBlur),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (net > 0L) trackerColors.onIncomeContainer else trackerColors.onExpenseContainer,
                                            maxLines = 1,
                                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (net > 0L) trackerColors.incomeContainer else trackerColors.expenseContainer).padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                    Text(
                                        if (net > 0L) "owes you" else if (holding) "theirs, with you" else if (net < 0L) "you owe" else "Settled",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (net == 0L) trackerColors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                                Icon(
                                    if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (isExpanded) "Hide payments" else "Show payments",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp),
                                )
                            }

                            if (net != 0L) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                                ) {
                                    PaymentRequestAction(
                                        friend = person.personName,
                                        amountMinor = kotlin.math.abs(net),
                                        currency = currency,
                                        friendOwesYou = net > 0L,
                                        note = parts.said(),
                                        parts = parts,
                                        label = if (net > 0L) PayMessages.ask(person.personName, LocalDate.now().toEpochDay()) else "Pay",
                                        modifier = Modifier.weight(1f).height(38.dp),
                                    )
                                    androidx.compose.material3.FilledTonalButton(
                                        onClick = { settleTarget = person },
                                        shape = RoundedCornerShape(50),
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        modifier = Modifier.height(38.dp),
                                    ) {
                                        Text("Settle", maxLines = 1)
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

                            AnimatedVisibility(visible = isExpanded) {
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
                                                month.format(java.time.format.DateTimeFormatter.ofPattern(if (month.year == LocalDate.now().year) "MMMM" else "MMMM yyyy")).uppercase(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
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
                                                .padding(vertical = 6.dp, horizontal = if (hit) 8.dp else 0.dp),
                                        ) {
                                            val catColor = tx.categoryColorHex?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(end = 10.dp).size(32.dp).clip(CircleShape).background(catColor.copy(alpha = 0.16f))) {
                                                Icon(com.justtrack.app.data.local.CategoryIconCatalog.iconFor(tx.categoryIconKey), null, tint = catColor, modifier = Modifier.size(17.dp))
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = litUp(tx.description.ifBlank { tx.categoryName ?: person.personName }, if (hit) search else "", MaterialTheme.colorScheme.primary),
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val day = d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                                                val statusText = when {
                                                    held && tx.amountMinor > 0L -> "$day • Theirs, with you"
                                                    held -> "$day • Used for the next order, or given back"
                                                    refunded -> "$day • Refunded · nothing owed on it now"
                                                    remainingShare > 0L && settledForPerson > 0L ->
                                                        "${d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))} • ${MoneyFormat.formatCompact(remainingShare, tx.currency, masked = privacyBlur)} left"
                                                    settledForPerson > 0L ->
                                                        "${d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))} • Settled ${MoneyFormat.formatCompact(settledForPerson, tx.currency, masked = privacyBlur)}"
                                                    else -> d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                                                }
                                                Text(
                                                    text = statusText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (settledForPerson > 0L && remainingShare == 0L) trackerColors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                if (remainingShare > 0L) {
                                                    if (net > 0L && PaymentStore.enabled(context) && parts.any { it.id == tx.id }) {
                                                        TextButton(
                                                            onClick = { askingFor = tx.id; asking = person },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                            modifier = Modifier.semantics { contentDescription = "Ask for only ${tx.description.ifBlank { "this" }}" },
                                                        ) {
                                                            Text("Ask", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                                        }
                                                    }
                                                    TextButton(
                                                        onClick = {
                                                            onSettlePersonExpense(person.personName, remainingShare, tx.currency, tx.id)
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    ) {
                                                        Text(
                                                            text = "Settle ${MoneyFormat.formatCompact(remainingShare, tx.currency, masked = privacyBlur)}",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        )
                                                    }
                                                } else if (settledForPerson > 0L) {
                                                    TextButton(
                                                        onClick = {
                                                            onUndoPersonExpenseSettlement(person.personName, tx.id)
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    ) {
                                                        Text(
                                                            text = "Undo",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.primary,
                                                        )
                                                    }
                                                } else if (held || refunded) {
                                                    Text(
                                                        text = if (held && tx.amountMinor > 0L) MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur) else if (held) "Done" else "Refunded",
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                        color = if (held && tx.amountMinor > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                } else {
                                                    Text(
                                                        text = if (isLegacyBack) {
                                                            "+${MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur)}"
                                                        } else {
                                                            MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur)
                                                        },
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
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
            }
        }
    }
}

/**
 * Where you stand overall: the net as one big number (up or down), then each side as a tile with how many
 * people it is, and a bar showing which is bigger.
 */
@Composable
private fun OwedTotals(toYou: Long, byYou: Long, currency: String, masked: Boolean, owingCount: Int = 0, owedCount: Int = 0) {
    val colors = LocalTrackerColors.current
    val net = toYou - byYou
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (toYou == 0L && byYou == 0L) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp).clip(CircleShape).background(colors.incomeContainer)) {
                        Icon(Icons.Rounded.Handshake, null, tint = colors.onIncomeContainer, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("All settled", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                        Text("Nobody owes anybody.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                return@Column
            }
            Column {
                Text(
                    when { net > 0L -> "You're owed, all told"; net < 0L -> "You owe, all told"; else -> "It evens out" },
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    MoneyFormat.format(kotlin.math.abs(net), currency, masked = masked),
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = when { net > 0L -> colors.income; net < 0L -> colors.expense; else -> MaterialTheme.colorScheme.onSurface },
                    maxLines = 1,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                @Composable
                fun tile(label: String, amount: Long, people: Int, back: Color, ink: Color, modifier: Modifier) =
                    Surface(shape = RoundedCornerShape(18.dp), color = back, modifier = modifier) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = ink)
                            Text(MoneyFormat.format(amount, currency, masked = masked), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = ink, maxLines = 1)
                            if (people > 0) Text(if (people == 1) "1 person" else "$people people", style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.75f))
                        }
                    }
                tile("Coming to you", toYou, owingCount, colors.incomeContainer, colors.onIncomeContainer, Modifier.weight(1f))
                tile("You're to pay", byYou, owedCount, colors.expenseContainer, colors.onExpenseContainer, Modifier.weight(1f))
            }
            if (toYou > 0L && byYou > 0L) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().height(6.dp)) {
                    val part = (toYou.toFloat() / (toYou + byYou)).coerceIn(0.04f, 0.96f)
                    Box(Modifier.weight(part).height(6.dp).clip(CircleShape).background(colors.income))
                    Box(Modifier.weight(1f - part).height(6.dp).clip(CircleShape).background(colors.expense))
                }
            }
        }
    }
}

/** A friend's first letter on a colour of their own, so they're easy to tell apart. */
@Composable
private fun FriendBadge(name: String) {
    // A hue of their own from their name, so the same friend is always the same colour.
    val hue = (name.trim().lowercase().hashCode().mod(360)).toFloat()
    val back = Color.hsl(hue, 0.55f, 0.52f)
    val initials = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(46.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(back, Color.hsl((hue + 30f) % 360f, 0.6f, 0.42f))))) {
        Text(initials, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
    }
}

/** Each trip with friends still to settle, kept apart from everyday money. Tapping opens the trip to settle there. */
@Composable
private fun TripsOwed(trips: List<com.justtrack.app.domain.TripSummary>, currency: String, masked: Boolean, padding: PaddingValues, onOpen: (String) -> Unit) {
    val colors = LocalTrackerColors.current
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    if (trips.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(padding).padding(32.dp)) {
            Text("All trips are settled", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(trips, key = { it.tripName }) { trip ->
            Surface(onClick = { onOpen(trip.tripName) }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(trip.tripName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Settle in trip", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    trip.memberBalances.filter { it.netOwedToYouMinor != 0L }.forEach { m ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FriendBadge(m.memberName)
                            Text(m.memberName, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 10.dp))
                            val owes = m.netOwedToYouMinor > 0L
                            Text(
                                (if (owes) "owes you " else "you owe ") + money(kotlin.math.abs(m.netOwedToYouMinor)),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (owes) colors.income else colors.expense,
                            )
                        }
                    }
                }
            }
        }
    }
}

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
                    tx.categoryName, tx.accountName, tx.tripTag?.let { "Trip: $it" },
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
