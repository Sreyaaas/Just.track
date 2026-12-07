package com.justtrack.app.ui.insights

import androidx.compose.animation.AnimatedVisibility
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
                        text = "6-Month Avg: ${MoneyFormat.format(avg, currency, masked = privacyBlur)}",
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
                        text = "6-Month Trend (Tap a month)",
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
    onEditTransaction: (TransactionDetailRow) -> Unit = {},
) {
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    var settleTarget by remember { mutableStateOf<SettleUpPerson?>(null) }
    var showAddIouDialog by remember { mutableStateOf(false) }
    var showSettled by remember { mutableStateOf(false) }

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
                            "${target.personName} owes you ${MoneyFormat.format(net, currency, masked = privacyBlur)}. Record payment received:"
                        } else {
                            "You owe ${target.personName} ${MoneyFormat.format(-net, currency, masked = privacyBlur)}. Record payment sent:"
                        },
                        style = MaterialTheme.typography.bodySmall,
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
                        onRecordFriendEntry(target.personName, minor, currency, !receiving, false, noteDraft)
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

        AlertDialog(
            onDismissRequest = { showAddIouDialog = false },
            title = { Text("Add Friend Entry") },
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
                            label = { Text("Received") },
                        )
                    }
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text("Friend Name") },
                        placeholder = { Text("e.g., Rahul, Priya") },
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
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                val minor = amountDraft.trim().replace(",", "").toBigDecimalOrNull()
                    ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong() ?: 0L
                Button(
                    enabled = nameDraft.trim().isNotEmpty() && minor > 0L,
                    onClick = {
                        onRecordFriendEntry(
                            nameDraft.trim(),
                            minor,
                            currency,
                            entryMode == 0,
                            entryMode == 1,
                            noteDraft,
                        )
                        showAddIouDialog = false
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddIouDialog = false }) { Text("Cancel") }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Friend Settle-Up")
                        Text(
                            text = "Personal friend IOUs (separate from Trips)",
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
                        text = "Tap + to track what friends owe you or what you owe them. Trip splits stay inside each Trip.",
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
                                Text("Owed to You", style = MaterialTheme.typography.labelSmall, color = trackerColors.onIncomeContainer)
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
                                Text("You Owe", style = MaterialTheme.typography.labelSmall, color = trackerColors.onExpenseContainer)
                                Text(
                                    text = MoneyFormat.format(totalYouOwe, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = trackerColors.expense,
                                )
                            }
                        }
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
                        else -> "All settled"
                    }
                    val netColor = when {
                        net > 0L -> trackerColors.income
                        net < 0L -> trackerColors.expense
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
                                    .clickable { expanded[person.personName] = !isExpanded }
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
                                        text = person.personName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Paid ${MoneyFormat.formatCompact(person.givenMinor, currency, masked = privacyBlur)} • Back ${MoneyFormat.formatCompact(person.receivedMinor, currency, masked = privacyBlur)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = netLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = netColor,
                                    )
                                }
                                if (net != 0L) {
                                    OutlinedButton(
                                        onClick = { settleTarget = person },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Settle", maxLines = 1)
                                    }
                                    Spacer(Modifier.width(4.dp))
                                }
                                Icon(
                                    if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                ) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    person.recentEntries.forEach { tx ->
                                        val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                                        val isBack = tx.type == TransactionType.INCOME
                                        val tripBadge = tx.tripTag?.let { " • $it" } ?: ""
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
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))}$tripBadge",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Text(
                                                text = if (isBack) {
                                                    "+${MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur)}"
                                                } else {
                                                    MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur)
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
}
