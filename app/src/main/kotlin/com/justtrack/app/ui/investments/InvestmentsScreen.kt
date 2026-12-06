package com.justtrack.app.ui.investments

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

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
    var editingItem by remember { mutableStateOf<InvestmentEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val filtered = remember(investments, selectedKindFilter) {
        if (selectedKindFilter == null) investments
        else investments.filter { it.kind == selectedKindFilter }
    }

    val totalInvested = investments.sumOf { it.investedMinor }
    val totalCurrent = investments.sumOf { it.currentValueMinor }
    val totalGain = totalCurrent - totalInvested
    val gainPct = if (totalInvested > 0L) {
        ((totalGain.toDouble() / totalInvested.toDouble()) * 100.0).roundToInt()
    } else {
        0
    }

    if (showEditor) {
        InvestmentEditorDialog(
            initial = editingItem,
            currency = currency,
            onDismiss = { showEditor = false },
            onSave = { id, name, kind, invested, current, notes ->
                onSaveInvestment(
                    id,
                    name,
                    kind,
                    invested,
                    current,
                    currency,
                    editingItem?.dateEpochDay ?: LocalDate.now().toEpochDay(),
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
                            text = "Mutual Funds & Stocks (Separate from spending)",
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
            // Portfolio Summary Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(18.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Text(
                                    text = "Total Invested",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                )
                                Text(
                                    text = MoneyFormat.format(totalInvested, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            if (totalInvested > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (totalGain >= 0L) trackerColors.incomeContainer else trackerColors.expenseContainer,
                                ) {
                                    val sign = if (totalGain >= 0L) "+" else ""
                                    Text(
                                        text = "$sign${MoneyFormat.format(totalGain, currency, masked = privacyBlur)} ($sign$gainPct%)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (totalGain >= 0L) trackerColors.onIncomeContainer else trackerColors.onExpenseContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val mfTotal = investments.filter { it.kind == InvestmentKind.MUTUAL_FUND }.sumOf { it.investedMinor }
                            val stockTotal = investments.filter { it.kind == InvestmentKind.STOCK }.sumOf { it.investedMinor }
                            Text(
                                text = "Current: ${MoneyFormat.format(totalCurrent, currency, masked = privacyBlur)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "MF ${MoneyFormat.formatCompact(mfTotal, currency, masked = privacyBlur)} • Stocks ${MoneyFormat.formatCompact(stockTotal, currency, masked = privacyBlur)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }

            // Kind Filter Chips
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedKindFilter == null,
                        onClick = { selectedKindFilter = null },
                        label = { Text("All") },
                    )
                    InvestmentKind.entries.forEach { kind ->
                        FilterChip(
                            selected = selectedKindFilter == kind,
                            onClick = { selectedKindFilter = kind },
                            label = { Text(kind.label) },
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
                            modifier = Modifier.padding(28.dp),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Tap + to note down your Mutual Funds, SIPs, or Stocks separately from daily expenses.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val gain = item.currentValueMinor - item.investedMinor
                    val pct = if (item.investedMinor > 0L) {
                        ((gain.toDouble() / item.investedMinor.toDouble()) * 100.0).roundToInt()
                    } else 0
                    val icon = when (item.kind) {
                        InvestmentKind.MUTUAL_FUND -> Icons.Rounded.Savings
                        InvestmentKind.STOCK -> Icons.Rounded.ShowChart
                        InvestmentKind.OTHER -> Icons.AutoMirrored.Rounded.TrendingUp
                    }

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
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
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
                                val d = LocalDate.ofEpochDay(item.dateEpochDay).format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                                val sub = if (item.notes.isNotBlank()) "${item.kind.label} • ${item.notes}" else "${item.kind.label} • $d"
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = MoneyFormat.format(item.investedMinor, item.currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                                if (gain != 0L) {
                                    val sign = if (gain > 0L) "+" else ""
                                    Text(
                                        text = "$sign$pct% (${MoneyFormat.format(item.currentValueMinor, item.currency, masked = privacyBlur)})",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (gain >= 0L) trackerColors.income else trackerColors.expense,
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

@Composable
private fun InvestmentEditorDialog(
    initial: InvestmentEntity?,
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
    var currentText by remember {
        mutableStateOf(initial?.let { MoneyFormat.formatPlainNumber(it.currentValueMinor) } ?: "")
    }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (initial == null) "Add Investment" else "Edit Investment")
                if (initial != null) {
                    IconButton(onClick = { onDelete(initial.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = Color(0xFFE05252))
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InvestmentKind.entries.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(k.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Fund / Stock Name") },
                    placeholder = { Text("e.g., Nifty 50 Index, Tata Motors") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = investedText,
                    onValueChange = { investedText = it },
                    label = { Text("Invested Amount (${MoneyFormat.symbolFor(currency)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = currentText,
                    onValueChange = { currentText = it },
                    label = { Text("Current Value (optional)") },
                    placeholder = { Text("Defaults to invested amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / SIP info") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            val invMinor = investedText.trim().replace(",", "").toBigDecimalOrNull()
                ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong()
            val curMinor = currentText.trim().replace(",", "").toBigDecimalOrNull()
                ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong()
                ?: invMinor
            Button(
                enabled = name.trim().isNotEmpty() && invMinor != null && invMinor > 0L,
                onClick = {
                    onSave(
                        initial?.id ?: 0L,
                        name.trim(),
                        kind,
                        invMinor ?: 0L,
                        curMinor ?: 0L,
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
