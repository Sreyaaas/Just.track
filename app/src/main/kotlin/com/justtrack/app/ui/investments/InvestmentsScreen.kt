package com.justtrack.app.ui.investments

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
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvestmentsScreen(
    investments: List<InvestmentEntity>,
    currency: String,
    onBack: () -> Unit,
    onSaveInvestment: (
        id: Long,
        name: String,
        kind: InvestmentKind,
        investedMinor: Long,
        currentValueMinor: Long,
        currency: String,
        dateEpochDay: Long,
        notes: String,
    ) -> Unit,
    onDeleteInvestment: (Long) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    var selectedKindFilter by remember { mutableStateOf<InvestmentKind?>(null) }
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }
    var showAllMonths by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<InvestmentEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val monthStart = selectedMonth.atDay(1).toEpochDay()
    val monthEnd = selectedMonth.atEndOfMonth().toEpochDay()
    val monthFmt = remember { DateTimeFormatter.ofPattern("MMMM yyyy") }

    val periodInvestments = remember(investments, showAllMonths, monthStart, monthEnd) {
        if (showAllMonths) investments
        else investments.filter { it.dateEpochDay in monthStart..monthEnd }
    }

    val filtered = remember(periodInvestments, selectedKindFilter) {
        val base = if (selectedKindFilter == null) periodInvestments
        else periodInvestments.filter { it.kind == selectedKindFilter }
        base.sortedByDescending { it.dateEpochDay }
    }

    val periodTotal = remember(periodInvestments) { periodInvestments.sumOf { it.investedMinor } }
    val mfTotal = remember(periodInvestments) {
        periodInvestments.filter { it.kind == InvestmentKind.MUTUAL_FUND }.sumOf { it.investedMinor }
    }
    val stockTotal = remember(periodInvestments) {
        periodInvestments.filter { it.kind == InvestmentKind.STOCK }.sumOf { it.investedMinor }
    }
    val otherTotal = remember(periodInvestments) {
        periodInvestments.filter { it.kind == InvestmentKind.OTHER }.sumOf { it.investedMinor }
    }
    val allTimeTotal = remember(investments) { investments.sumOf { it.investedMinor } }

    if (showEditor) {
        val defaultDateForNew = if (!showAllMonths && selectedMonth != YearMonth.now()) {
            selectedMonth.atDay(1).toEpochDay()
        } else {
            LocalDate.now().toEpochDay()
        }
        InvestmentEditorDialog(
            initial = editingItem,
            defaultEpochDay = defaultDateForNew,
            currency = currency,
            onDismiss = { showEditor = false },
            onSave = { id, name, kind, invested, dateEpochDay, notes ->
                onSaveInvestment(
                    id,
                    name,
                    kind,
                    invested,
                    invested,
                    currency,
                    dateEpochDay,
                    notes,
                )
                showEditor = false
            },
            onDelete = { id ->
                onDeleteInvestment(id)
                showEditor = false
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Investments")
                        Text(
                            text = "Monthly savings • Separate from expenses",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
            FloatingActionButton(
                onClick = {
                    editingItem = null
                    showEditor = true
                },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Investment")
            }
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Month Selector Row
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        IconButton(
                            onClick = {
                                showAllMonths = false
                                selectedMonth = selectedMonth.minusMonths(1)
                            },
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                        }
                        Text(
                            text = if (showAllMonths) "All Months" else selectedMonth.format(monthFmt),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    showAllMonths = false
                                    selectedMonth = selectedMonth.plusMonths(1)
                                },
                            ) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                            }
                            FilterChip(
                                selected = showAllMonths,
                                onClick = { showAllMonths = !showAllMonths },
                                label = { Text("All", maxLines = 1) },
                            )
                        }
                    }
                }
            }

            // Monthly Summary Card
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (showAllMonths) "Total Invested" else "Saved in ${selectedMonth.format(DateTimeFormatter.ofPattern("MMM yyyy"))}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                                Text(
                                    text = MoneyFormat.format(periodTotal, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!showAllMonths && allTimeTotal > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                ) {
                                    Text(
                                        text = "All: ${MoneyFormat.formatCompact(allTimeTotal, currency, masked = privacyBlur)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }

                        if (periodTotal > 0L) {
                            val mfRatio = (mfTotal.toFloat() / periodTotal.toFloat()).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { mfRatio },
                                color = trackerColors.income,
                                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mutual Funds",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                )
                                Text(
                                    text = MoneyFormat.formatCompact(mfTotal, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Stocks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                )
                                Text(
                                    text = MoneyFormat.formatCompact(stockTotal, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            if (otherTotal > 0L) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Other",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                    )
                                    Text(
                                        text = MoneyFormat.formatCompact(otherTotal, currency, masked = privacyBlur),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Kind Filter Chips
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    FilterChip(
                        selected = selectedKindFilter == null,
                        onClick = { selectedKindFilter = null },
                        label = { Text("All (${periodInvestments.size})") },
                    )
                    InvestmentKind.entries.forEach { kind ->
                        val count = periodInvestments.count { it.kind == kind }
                        FilterChip(
                            selected = selectedKindFilter == kind,
                            onClick = { selectedKindFilter = kind },
                            label = { Text("${kind.label} ($count)") },
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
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
                            Icon(
                                Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp),
                            )
                            Text(
                                text = if (showAllMonths) {
                                    "Tap + to log Mutual Funds or Stocks separately from your monthly spending."
                                } else {
                                    "No investments logged for ${selectedMonth.format(monthFmt)}. Tap + to add."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val icon = when (item.kind) {
                        InvestmentKind.MUTUAL_FUND -> Icons.Rounded.Savings
                        InvestmentKind.STOCK -> Icons.Rounded.ShowChart
                        InvestmentKind.OTHER -> Icons.AutoMirrored.Rounded.TrendingUp
                    }
                    val d = LocalDate.ofEpochDay(item.dateEpochDay).format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                    val sub = if (item.notes.isNotBlank()) "${item.kind.label} • $d • ${item.notes}" else "${item.kind.label} • $d"

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                editingItem = item
                                showEditor = true
                            },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = MoneyFormat.format(item.investedMinor, item.currency, masked = privacyBlur),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = trackerColors.income,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InvestmentEditorDialog(
    initial: InvestmentEntity?,
    defaultEpochDay: Long,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (Long, String, InvestmentKind, Long, Long, String) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var kind by remember { mutableStateOf(initial?.kind ?: InvestmentKind.MUTUAL_FUND) }
    var investedText by remember {
        mutableStateOf(initial?.let { MoneyFormat.formatPlainNumber(it.investedMinor) } ?: "")
    }
    var dateEpochDay by remember { mutableStateOf(initial?.dateEpochDay ?: defaultEpochDay) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(dateEpochDay)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            dateEpochDay = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        }
                        showDatePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (initial == null) "Log Monthly Saving" else "Edit Investment")
                if (initial != null) {
                    IconButton(onClick = { onDelete(initial.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = Color(0xFFE05252))
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    InvestmentKind.entries.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(k.label, maxLines = 1) },
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = {
                        Text(
                            if (kind == InvestmentKind.STOCK) "Stock Name (optional)" else "Fund / Name (optional)",
                        )
                    },
                    placeholder = {
                        Text(
                            when (kind) {
                                InvestmentKind.MUTUAL_FUND -> "e.g., Nifty 50 Index, Parag Parikh"
                                InvestmentKind.STOCK -> "e.g., Tata Motors, HDFC Bank"
                                InvestmentKind.OTHER -> "e.g., Gold, PPF, SGB"
                            },
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = investedText,
                    onValueChange = { investedText = it },
                    label = { Text("Amount (${MoneyFormat.symbolFor(currency)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val d = LocalDate.ofEpochDay(dateEpochDay).format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                    Text("Month / Date: $d")
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            val invMinor = investedText.trim().replace(",", "").toBigDecimalOrNull()
                ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong()
            Button(
                enabled = invMinor != null && invMinor > 0L,
                onClick = {
                    val finalName = name.trim().ifEmpty { kind.label }
                    onSave(
                        initial?.id ?: 0L,
                        finalName,
                        kind,
                        invMinor ?: 0L,
                        dateEpochDay,
                        notes.trim(),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
