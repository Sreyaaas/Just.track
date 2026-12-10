package com.justtrack.app.ui.insights

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import com.justtrack.app.domain.SettleReminderTimes
import com.justtrack.app.notifications.SettleUpReminders
import java.time.LocalDateTime
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toKotlinDayOfWeek
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toKotlinLocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Person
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
) {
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

    reminderTarget?.let { name ->
        SettleReminderDialog(
            name = name,
            current = reminderFor(name),
            onPick = { at ->
                setReminder(name, at)
                reminderTarget = null
            },
            onRemove = {
                SettleUpReminders.cancel(context, name)
                reminderVersion++
                reminderTarget = null
            },
            onDismiss = { reminderTarget = null },
        )
    }

    val displayedPeople = remember(people, showSettled) {
        if (showSettled) people else people.filter { it.netOwedToYouMinor != 0L }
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
        var entryMode by remember { mutableStateOf(0) } // 0 = They owe me, 1 = I owe them, 2 = Received back
        var repeatMonthly by remember { mutableStateOf(false) }
        val todayDay = remember { java.time.LocalDate.now().dayOfMonth }

        AlertDialog(
            onDismissRequest = { showAddIouDialog = false },
            title = { Text("Add an entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = entryMode == 0,
                            onClick = { entryMode = 0 },
                            label = { Text("They owe") },
                        )
                        FilterChip(
                            selected = entryMode == 1,
                            onClick = { entryMode = 1 },
                            label = { Text("I owe") },
                        )
                        FilterChip(
                            selected = entryMode == 2,
                            onClick = { entryMode = 2 },
                            label = { Text("Repaid") },
                        )
                    }
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text("Friend") },
                        placeholder = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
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
                        placeholder = { Text(if (repeatMonthly) "Wi-Fi, rent, Netflix" else "") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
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
                val minor = amountDraft.trim().replace(",", "").toBigDecimalOrNull()
                    ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong() ?: 0L
                Button(
                    enabled = nameDraft.trim().isNotEmpty() && minor > 0L,
                    onClick = {
                        if (repeatMonthly && entryMode != 2) {
                            onAddRecurringIou(nameDraft.trim(), minor, currency, entryMode == 0, noteDraft)
                        } else {
                            onRecordFriendEntry(
                                nameDraft.trim(),
                                minor,
                                currency,
                                entryMode == 0,
                                entryMode == 1,
                                noteDraft,
                            )
                        }
                        showAddIouDialog = false
                    },
                ) { Text("Save") }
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
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Settle up")
                        Text(
                            text = "Money between you and friends, outside trips",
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
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddIouDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Friend Entry")
            }
        },
    ) { innerPadding ->
        if (people.isEmpty()) {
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
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = trackerColors.incomeContainer,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Owed to you", style = MaterialTheme.typography.labelSmall, color = trackerColors.onIncomeContainer)
                                Text(
                                    text = MoneyFormat.format(totalOwedToYou, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = trackerColors.income,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = trackerColors.expenseContainer,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("You owe", style = MaterialTheme.typography.labelSmall, color = trackerColors.onExpenseContainer)
                                Text(
                                    text = MoneyFormat.format(totalYouOwe, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = trackerColors.expense,
                                )
                            }
                        }
                    }
                }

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

                item {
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

                items(displayedPeople, key = { it.personName }) { person ->
                    val isExpanded = expanded[person.personName] == true
                    val net = person.netOwedToYouMinor
                    val netLabel = when {
                        net > 0L -> "Owes you ${MoneyFormat.format(net, currency, masked = privacyBlur)}"
                        net < 0L -> "You owe ${MoneyFormat.format(-net, currency, masked = privacyBlur)}"
                        else -> "Settled"
                    }
                    val netColor = when {
                        net > 0L -> trackerColors.income
                        net < 0L -> trackerColors.expense
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val pendingCount = person.recentEntries.count { tx ->
                        val rem = TripSettlementEngine.remainingMemberShares(
                            type = tx.type,
                            tripOwedMinor = tx.tripOwedMinor,
                            tripSettledMinor = tx.tripSettledMinor,
                            tripSplitWith = tx.tripSplitWith,
                            tripSplitShares = tx.tripSplitShares,
                            tripPaidBy = tx.tripPaidBy,
                            tripSettledShares = tx.tripSettledShares,
                        ).entries.firstOrNull { it.key.equals(person.personName, ignoreCase = true) }?.value ?: 0L
                        rem > 0L
                    }
                    val subline = buildString {
                        if (pendingCount > 0) {
                            append("$pendingCount pending")
                        } else {
                            append("${person.recentEntries.size} ${if (person.recentEntries.size == 1) "entry" else "entries"}")
                        }
                        if (person.receivedMinor > 0L) {
                            append(" • Settled ${MoneyFormat.formatCompact(person.receivedMinor, currency, masked = privacyBlur)}")
                        }
                    }
                    val reminderAt = reminderFor(person.personName)

                    Surface(
                        shape = RoundedCornerShape(18.dp),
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
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(netColor.copy(alpha = 0.14f)),
                                ) {
                                    Text(
                                        text = person.personName.firstOrNull()?.uppercase() ?: "?",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = netColor,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = person.personName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = netLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = netColor,
                                    )
                                    Text(
                                        text = subline,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (reminderAt != null && net != 0L) {
                                        Text(
                                            text = "Reminder · " + SettleReminderTimes.describe(
                                                LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(reminderAt), ZoneId.systemDefault()).toKotlinLocalDateTime(),
                                                LocalDateTime.now().toKotlinLocalDateTime(),
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                if (net != 0L) {
                                    IconButton(onClick = { reminderTarget = person.personName }) {
                                        Icon(
                                            if (reminderAt != null) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                            contentDescription = if (reminderAt != null) "Change reminder" else "Remind me",
                                            tint = if (reminderAt != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Icon(
                                    if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                )
                            }

                            if (net != 0L) {
                                Row(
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
                                        note = owedFor(person.recentEntries, person.personName),
                                        label = if (net > 0L) "Ask to pay" else "Pay",
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedButton(
                                        onClick = { settleTarget = person },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text("Settle", maxLines = 1, modifier = Modifier.padding(start = 8.dp))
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
                                    person.recentEntries.forEach { tx ->
                                        val d = LocalDate.ofEpochDay(tx.dateEpochDay)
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
                                                    text = tx.description.ifBlank { tx.categoryName ?: person.personName },
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val statusText = when {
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
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettleReminderDialog(
    name: String,
    current: Long?,
    onPick: (LocalDateTime) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var pickingDate by remember { mutableStateOf(false) }
    val now = remember { LocalDateTime.now() }

    if (pickingDate) {
        val today = LocalDate.now()
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis >= today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(
                    enabled = dateState.selectedDateMillis != null,
                    onClick = {
                        dateState.selectedDateMillis?.let { millis ->
                            onPick(SettleReminderTimes.onDay(LocalDate.ofEpochDay(millis / 86_400_000L).toKotlinLocalDate()).toJavaLocalDateTime())
                        }
                        pickingDate = false
                    },
                ) { Text("Set reminder") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = dateState)
        }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remind me to settle with $name") },
        text = {
            Column {
                if (current != null) {
                    Text(
                        text = "Set for " + SettleReminderTimes.describe(
                            LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(current), ZoneId.systemDefault()).toKotlinLocalDateTime(),
                            now.toKotlinLocalDateTime(),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                SettleReminderTimes.choices(now.toKotlinLocalDateTime()).forEach { choice ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(choice.at.toJavaLocalDateTime()) }
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                    ) {
                        Text(
                            choice.label,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            choice.at.toJavaLocalDateTime().format(DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.US)),
                            maxLines = 1,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { pickingDate = true }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                ) {
                    Text("Pick a date", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = if (current != null) {
            { TextButton(onClick = onRemove) { Text("Remove reminder") } }
        } else {
            null
        },
    )
}
