package com.justtrack.app.ui.insights

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.LifeHoursHelper
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.SpendAnalysisHelper
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private enum class AnalysisRange(val label: String, val monthsBack: Int?) {
    THIS_MONTH("This Month", 0),
    THREE_MONTHS("3M", 2),
    SIX_MONTHS("6M", 5),
    ONE_YEAR("1Y", 11),
    ALL_TIME("All", null),
    PICK_MONTH("Month", null),
    PICK_YEAR("Year", null),
    CUSTOM("Custom", null),
}

private enum class AnalyticsMetricTile {
    TOTAL_SPENT,
    CORE_DAILY_AVG,
    PEAK_DAY,
    TOP_CATEGORY,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    allTransactions: List<TransactionDetailRow>,
    allCategories: List<CategoryEntity>,
    currency: String,
    monthlyIncomeMinor: Long = 0L,
    monthlyWorkHours: Int = 160,
    onBack: () -> Unit,
    onOpenCategoryInsights: (CategoryEntity) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    var range by remember { mutableStateOf(AnalysisRange.SIX_MONTHS) }
    var pickedMonth by remember { mutableStateOf(YearMonth.now()) }
    var pickedYear by remember { mutableStateOf(LocalDate.now().year) }
    var customStartEpoch by remember { mutableStateOf<Long?>(null) }
    var customEndEpoch by remember { mutableStateOf<Long?>(null) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var showYearPicker by remember { mutableStateOf(false) }
    var showCustomDatePicker by remember { mutableStateOf(false) }
    var selectedTile by remember { mutableStateOf<AnalyticsMetricTile?>(null) }
    var selectedMonthDrill by remember { mutableStateOf<YearMonth?>(null) }
    var selectedWeekdayDrill by remember { mutableStateOf<DayOfWeek?>(null) }
    val expandedCategories = remember { mutableStateMapOf<Long, Boolean>() }

    val latestDate = remember(allTransactions) {
        allTransactions.maxOfOrNull { LocalDate.ofEpochDay(it.dateEpochDay) } ?: LocalDate.now()
    }

    val availableYears = remember(allTransactions, latestDate) {
        val years = allTransactions.map { LocalDate.ofEpochDay(it.dateEpochDay).year }.toMutableSet()
        years.add(latestDate.year)
        years.add(LocalDate.now().year)
        years.sortedDescending()
    }

    val windowedTxs = remember(allTransactions, range, latestDate, pickedMonth, pickedYear, customStartEpoch, customEndEpoch) {
        when (range) {
            AnalysisRange.ALL_TIME -> allTransactions
            AnalysisRange.PICK_MONTH -> {
                val s = pickedMonth.atDay(1).toEpochDay()
                val e = pickedMonth.atEndOfMonth().toEpochDay()
                allTransactions.filter { it.dateEpochDay in s..e }
            }
            AnalysisRange.PICK_YEAR -> {
                val s = LocalDate.of(pickedYear, 1, 1).toEpochDay()
                val e = LocalDate.of(pickedYear, 12, 31).toEpochDay()
                allTransactions.filter { it.dateEpochDay in s..e }
            }
            AnalysisRange.CUSTOM -> {
                val s = customStartEpoch ?: Long.MIN_VALUE
                val e = customEndEpoch ?: Long.MAX_VALUE
                allTransactions.filter { it.dateEpochDay in s..e }
            }
            else -> {
                val monthsBack = range.monthsBack ?: 5
                val startEpoch = YearMonth.from(latestDate).minusMonths(monthsBack.toLong()).atDay(1).toEpochDay()
                allTransactions.filter { it.dateEpochDay >= startEpoch }
            }
        }
    }

    val activeRangeSubtitle = remember(range, pickedMonth, pickedYear, customStartEpoch, customEndEpoch) {
        when (range) {
            AnalysisRange.THIS_MONTH -> "This Month"
            AnalysisRange.THREE_MONTHS -> "Last 3 Months"
            AnalysisRange.SIX_MONTHS -> "Last 6 Months"
            AnalysisRange.ONE_YEAR -> "Last 12 Months"
            AnalysisRange.ALL_TIME -> "All Time"
            AnalysisRange.PICK_MONTH -> pickedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
            AnalysisRange.PICK_YEAR -> "Year $pickedYear"
            AnalysisRange.CUSTOM -> {
                val fmt = DateTimeFormatter.ofPattern("dd MMM yy")
                val s = customStartEpoch?.let { LocalDate.ofEpochDay(it).format(fmt) } ?: "..."
                val e = customEndEpoch?.let { LocalDate.ofEpochDay(it).format(fmt) } ?: "..."
                "$s – $e"
            }
        }
    }

    val expenses = remember(windowedTxs) {
        windowedTxs.filter { it.type == TransactionType.EXPENSE }
    }
    val incomes = remember(windowedTxs) {
        windowedTxs.filter { it.type == TransactionType.INCOME }
    }

    val totalSpent = remember(expenses) { expenses.sumOf { it.amountMinor } }
    val totalReceived = remember(incomes) { incomes.sumOf { it.amountMinor } }

    val daySpan = remember(expenses, latestDate, range) {
        if (expenses.isEmpty()) 1L
        else {
            val minEpoch = expenses.minOf { it.dateEpochDay }
            val maxEpoch = expenses.maxOf { it.dateEpochDay }
            (maxEpoch - minEpoch + 1L).coerceAtLeast(1L)
        }
    }
    val dailyAvgSummary = remember(expenses, daySpan) {
        SpendAnalysisHelper.computeDailyAverage(expenses, daySpan, excludeOutliers = true)
    }
    val dailyAvg = dailyAvgSummary.coreDailyAvgMinor
    val avgTxSize = if (expenses.isNotEmpty()) totalSpent / expenses.size else 0L

    val peakDay = remember(expenses) {
        expenses.groupBy { it.dateEpochDay }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
            .maxByOrNull { it.value }
    }

    val monthlyBars = remember(expenses, latestDate, range, pickedMonth, pickedYear) {
        val anchorYm = when (range) {
            AnalysisRange.PICK_MONTH -> pickedMonth
            AnalysisRange.PICK_YEAR -> YearMonth.of(pickedYear, 12)
            else -> YearMonth.from(latestDate)
        }
        val count = when (range) {
            AnalysisRange.THIS_MONTH, AnalysisRange.PICK_MONTH -> 6
            AnalysisRange.THREE_MONTHS -> 3
            AnalysisRange.SIX_MONTHS, AnalysisRange.CUSTOM -> 6
            AnalysisRange.ONE_YEAR, AnalysisRange.ALL_TIME, AnalysisRange.PICK_YEAR -> 12
        }
        val fmt = DateTimeFormatter.ofPattern("MMM")
        (0 until count).map { idx ->
            val ym = anchorYm.minusMonths((count - 1 - idx).toLong())
            val start = ym.atDay(1).toEpochDay()
            val end = ym.atEndOfMonth().toEpochDay()
            val sum = expenses.filter { it.dateEpochDay in start..end }.sumOf { it.amountMinor }
            Triple(ym, ym.format(fmt), sum)
        }
    }

    val weekdayBars = remember(expenses) {
        val totals = DayOfWeek.entries.associateWith { dow ->
            expenses.filter { LocalDate.ofEpochDay(it.dateEpochDay).dayOfWeek == dow }
                .sumOf { it.amountMinor }
        }
        DayOfWeek.entries.map { dow ->
            Triple(dow, dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3), totals[dow] ?: 0L)
        }
    }

    val topCategories = remember(expenses, allCategories) {
        val catMap = allCategories.associateBy { it.id }
        expenses.filter { it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapNotNull { (catId, list) ->
                val cat = catMap[catId] ?: return@mapNotNull null
                Triple(cat, list.sumOf { it.amountMinor }, list.size)
            }
            .sortedByDescending { it.second }
    }

    val topSingleExpenses = remember(expenses) {
        expenses.sortedByDescending { it.amountMinor }.take(5)
    }

    val frequentNotes = remember(expenses) {
        expenses.filter { it.description.isNotBlank() }
            .groupBy { it.description.trim().lowercase() }
            .map { (_, list) ->
                Triple(list.first().description.trim(), list.size, list.sumOf { it.amountMinor })
            }
            .filter { it.second >= 2 }
            .sortedByDescending { it.third }
            .take(5)
    }

    if (showMonthPicker) {
        var tempYear by remember { mutableStateOf(pickedMonth.year) }
        var tempMonth by remember { mutableStateOf(pickedMonth.monthValue) }
        AlertDialog(
            onDismissRequest = { showMonthPicker = false },
            title = { Text("Choose Month & Year") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        availableYears.forEach { y ->
                            FilterChip(
                                selected = tempYear == y,
                                onClick = { tempYear = y },
                                label = { Text(y.toString()) },
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Month.entries.chunked(4).forEach { rowMonths ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                rowMonths.forEach { m ->
                                    FilterChip(
                                        selected = tempMonth == m.value,
                                        onClick = { tempMonth = m.value },
                                        label = {
                                            Text(
                                                m.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                                                maxLines = 1,
                                            )
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickedMonth = YearMonth.of(tempYear, tempMonth)
                        range = AnalysisRange.PICK_MONTH
                        showMonthPicker = false
                    },
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showMonthPicker = false }) { Text("Cancel") }
            },
        )
    }

    if (showYearPicker) {
        AlertDialog(
            onDismissRequest = { showYearPicker = false },
            title = { Text("Choose Year") },
            text = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    availableYears.forEach { y ->
                        FilterChip(
                            selected = pickedYear == y && range == AnalysisRange.PICK_YEAR,
                            onClick = {
                                pickedYear = y
                                range = AnalysisRange.PICK_YEAR
                                showYearPicker = false
                            },
                            label = { Text(y.toString()) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showYearPicker = false }) { Text("Close") }
            },
        )
    }

    if (showCustomDatePicker) {
        val rangeState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showCustomDatePicker = false },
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
                        range = AnalysisRange.CUSTOM
                        showCustomDatePicker = false
                    },
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.heightIn(max = 460.dp))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Spend Analysis")
                        Text(
                            text = activeRangeSubtitle,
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
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = innerPadding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Range Filter Chips
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    AnalysisRange.entries.forEach { r ->
                        FilterChip(
                            selected = range == r,
                            onClick = {
                                when (r) {
                                    AnalysisRange.PICK_MONTH -> showMonthPicker = true
                                    AnalysisRange.PICK_YEAR -> showYearPicker = true
                                    AnalysisRange.CUSTOM -> showCustomDatePicker = true
                                    else -> range = r
                                }
                            },
                            leadingIcon = if (r == AnalysisRange.CUSTOM) {
                                { Icon(Icons.Rounded.DateRange, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null,
                            label = { Text(r.label, maxLines = 1) },
                        )
                    }
                }
            }

            // Key Metrics 2x2 Grid (Tap any tile for deep breakdown!)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        MetricCard(
                            label = "Total Spent",
                            value = MoneyFormat.format(totalSpent, currency, masked = privacyBlur),
                            sub = if (totalReceived > 0L) "Received ${MoneyFormat.formatCompact(totalReceived, currency, masked = privacyBlur)}" else "${expenses.size} entries",
                            valueColor = trackerColors.expense,
                            selected = selectedTile == AnalyticsMetricTile.TOTAL_SPENT,
                            onClick = {
                                selectedTile = if (selectedTile == AnalyticsMetricTile.TOTAL_SPENT) null else AnalyticsMetricTile.TOTAL_SPENT
                            },
                            modifier = Modifier.weight(1f),
                        )
                        MetricCard(
                            label = if (dailyAvgSummary.excludedCount > 0) "Core Daily Avg" else "Daily Average",
                            value = MoneyFormat.format(dailyAvg, currency, masked = privacyBlur),
                            sub = if (dailyAvgSummary.excludedCount > 0) {
                                "Excl. ${dailyAvgSummary.excludedCount} spike/rent (${MoneyFormat.formatCompact(dailyAvgSummary.excludedMinor, currency, masked = privacyBlur)})"
                            } else {
                                "Avg entry ${MoneyFormat.formatCompact(avgTxSize, currency, masked = privacyBlur)}"
                            },
                            valueColor = MaterialTheme.colorScheme.primary,
                            selected = selectedTile == AnalyticsMetricTile.CORE_DAILY_AVG,
                            onClick = {
                                selectedTile = if (selectedTile == AnalyticsMetricTile.CORE_DAILY_AVG) null else AnalyticsMetricTile.CORE_DAILY_AVG
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val peakDateStr = peakDay?.let {
                            LocalDate.ofEpochDay(it.key).format(DateTimeFormatter.ofPattern("dd MMM yy"))
                        } ?: "—"
                        MetricCard(
                            label = "Peak Spend Day",
                            value = peakDay?.let { MoneyFormat.format(it.value, currency, masked = privacyBlur) } ?: "—",
                            sub = peakDateStr,
                            valueColor = MaterialTheme.colorScheme.onSurface,
                            selected = selectedTile == AnalyticsMetricTile.PEAK_DAY,
                            onClick = {
                                selectedTile = if (selectedTile == AnalyticsMetricTile.PEAK_DAY) null else AnalyticsMetricTile.PEAK_DAY
                            },
                            modifier = Modifier.weight(1f),
                        )
                        val topCat = topCategories.firstOrNull()
                        MetricCard(
                            label = "Top Category",
                            value = topCat?.first?.name ?: "—",
                            sub = topCat?.let {
                                val pct = if (totalSpent > 0L) ((it.second.toFloat() / totalSpent) * 100f).roundToInt() else 0
                                "${MoneyFormat.formatCompact(it.second, currency, masked = privacyBlur)} ($pct%)"
                            } ?: "",
                            valueColor = topCat?.let { Color(it.first.colorHex) } ?: MaterialTheme.colorScheme.onSurface,
                            selected = selectedTile == AnalyticsMetricTile.TOP_CATEGORY,
                            onClick = {
                                selectedTile = if (selectedTile == AnalyticsMetricTile.TOP_CATEGORY) null else AnalyticsMetricTile.TOP_CATEGORY
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Expandable Tile Inspector
                    AnimatedVisibility(visible = selectedTile != null) {
                        selectedTile?.let { tile ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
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
                                        Text(
                                            text = when (tile) {
                                                AnalyticsMetricTile.TOTAL_SPENT -> "Cashflow & Spend Breakdown"
                                                AnalyticsMetricTile.CORE_DAILY_AVG -> "Core Daily Avg • How & What's Excluded"
                                                AnalyticsMetricTile.PEAK_DAY -> "Peak Spend Day Breakdown"
                                                AnalyticsMetricTile.TOP_CATEGORY -> "Top Category Breakdown"
                                            },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        )
                                        IconButton(onClick = { selectedTile = null }, modifier = Modifier.size(26.dp)) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                                        }
                                    }

                                    when (tile) {
                                        AnalyticsMetricTile.TOTAL_SPENT -> {
                                            val net = totalReceived - totalSpent
                                            val totalHours = LifeHoursHelper.formatWorkHours(totalSpent, monthlyIncomeMinor, monthlyWorkHours)
                                            Text(
                                                text = "Spent ${MoneyFormat.format(totalSpent, currency, masked = privacyBlur)} • Received ${MoneyFormat.format(totalReceived, currency, masked = privacyBlur)} • Net ${MoneyFormat.formatCompact(net, currency, masked = privacyBlur)}",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                            if (totalHours != null) {
                                                Text(
                                                    text = "Time cost: $totalHours",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                            Text(
                                                text = "Core regular spend: ${MoneyFormat.format(dailyAvgSummary.coreTotalMinor, currency, masked = privacyBlur)} • Fixed/spikes: ${MoneyFormat.format(dailyAvgSummary.excludedMinor, currency, masked = privacyBlur)} • Avg entry: ${MoneyFormat.format(avgTxSize, currency, masked = privacyBlur)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (topSingleExpenses.isNotEmpty()) {
                                                DrillDownTransactionList(
                                                    title = "Largest Expenses",
                                                    transactions = topSingleExpenses.take(4),
                                                    currency = currency,
                                                    privacyBlur = privacyBlur,
                                                    onEditTransaction = onEditTransaction,
                                                )
                                            }
                                        }
                                        AnalyticsMetricTile.CORE_DAILY_AVG -> {
                                            Text(
                                                text = "${daySpan}d span • Core ${MoneyFormat.formatCompact(dailyAvgSummary.coreTotalMinor, currency, masked = privacyBlur)} ÷ ${daySpan}d = ${MoneyFormat.format(dailyAvgSummary.coreDailyAvgMinor, currency, masked = privacyBlur)}/day",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = "Raw daily avg (including all entries): ${MoneyFormat.format(dailyAvgSummary.rawDailyAvgMinor, currency, masked = privacyBlur)}/day",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (dailyAvgSummary.excludedItems.isNotEmpty()) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                                Text(
                                                    text = "Excluded from Core Avg (${dailyAvgSummary.excludedItems.size}):",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                )
                                                dailyAvgSummary.excludedItems.forEach { tx ->
                                                    val reason = if (SpendAnalysisHelper.isFixedCategoryName(tx.categoryName) || SpendAnalysisHelper.isFixedCategoryName(tx.description)) {
                                                        "Fixed / Rent"
                                                    } else {
                                                        "One-off Spike"
                                                    }
                                                    val d = LocalDate.ofEpochDay(tx.dateEpochDay).format(DateTimeFormatter.ofPattern("dd MMM"))
                                                    Row(
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable { onEditTransaction(tx) }
                                                            .padding(horizontal = 4.dp, vertical = 5.dp),
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = tx.description.ifBlank { tx.categoryName ?: "Expense" },
                                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                            Text(
                                                                text = "$d • $reason (${tx.categoryName ?: "Other"})",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                        Text(
                                                            text = MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur),
                                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                            color = trackerColors.expense,
                                                        )
                                                    }
                                                }
                                            } else {
                                                Text(
                                                    text = "No fixed rent or extreme spikes detected in this period.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        AnalyticsMetricTile.PEAK_DAY -> {
                                            if (peakDay != null) {
                                                val peakTxs = expenses.filter { it.dateEpochDay == peakDay.key }.sortedByDescending { it.amountMinor }
                                                val mult = if (dailyAvg > 0L) String.format(Locale.getDefault(), "%.1fx", peakDay.value.toFloat() / dailyAvg.toFloat()) else ""
                                                Text(
                                                    text = "${LocalDate.ofEpochDay(peakDay.key).format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy"))}${if (mult.isNotEmpty()) " • $mult core daily avg" else ""}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                DrillDownTransactionList(
                                                    title = "${peakTxs.size} expenses on peak day",
                                                    transactions = peakTxs,
                                                    currency = currency,
                                                    privacyBlur = privacyBlur,
                                                    onEditTransaction = onEditTransaction,
                                                )
                                            } else {
                                                Text("No expenses in this period.", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        AnalyticsMetricTile.TOP_CATEGORY -> {
                                            val topCat = topCategories.firstOrNull()
                                            if (topCat != null) {
                                                val catTxs = expenses.filter { it.categoryId == topCat.first.id }.sortedByDescending { it.amountMinor }
                                                DrillDownTransactionList(
                                                    title = "${topCat.first.name} (${topCat.third} entries)",
                                                    transactions = catTxs.take(5),
                                                    currency = currency,
                                                    privacyBlur = privacyBlur,
                                                    onEditTransaction = onEditTransaction,
                                                )
                                                Row(
                                                    horizontalArrangement = Arrangement.End,
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    TextButton(onClick = { onOpenCategoryInsights(topCat.first) }) {
                                                        Text("Open Trend & Heatmap")
                                                    }
                                                }
                                            } else {
                                                Text("No categories in this period.", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Monthly Spending Trend (Tap any bar to drill down!)
            item {
                val maxBar = (monthlyBars.maxOfOrNull { it.third } ?: 1L).coerceAtLeast(1L)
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
                            Text(
                                text = "Monthly Spending Trend",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Tap a bar to drill down",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp),
                        ) {
                            monthlyBars.forEachIndexed { idx, (ym, label, amt) ->
                                val ratio = (amt.toFloat() / maxBar.toFloat()).coerceIn(0.05f, 1f)
                                val isLast = idx == monthlyBars.lastIndex
                                val isSelected = selectedMonthDrill == ym
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedMonthDrill = if (isSelected) null else ym
                                        }
                                        .padding(vertical = 2.dp),
                                ) {
                                    if (amt > 0L) {
                                        Text(
                                            text = MoneyFormat.formatCompact(amt, currency, masked = privacyBlur),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = if (isSelected || isLast) trackerColors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.65f)
                                            .height((80f * ratio).dp)
                                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isLast -> trackerColors.expense
                                                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)
                                                },
                                            ),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected || isLast) FontWeight.Bold else FontWeight.Normal,
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = selectedMonthDrill != null) {
                            selectedMonthDrill?.let { ym ->
                                val mStart = ym.atDay(1).toEpochDay()
                                val mEnd = ym.atEndOfMonth().toEpochDay()
                                val monthTxs = expenses.filter { it.dateEpochDay in mStart..mEnd }
                                    .sortedByDescending { it.amountMinor }
                                DrillDownTransactionList(
                                    title = "${ym.format(DateTimeFormatter.ofPattern("MMMM yyyy"))} • ${monthTxs.size} expenses",
                                    transactions = monthTxs.take(6),
                                    currency = currency,
                                    privacyBlur = privacyBlur,
                                    onEditTransaction = onEditTransaction,
                                )
                            }
                        }
                    }
                }
            }

            // Weekday Pattern (Tap any day to drill down!)
            item {
                val maxDay = (weekdayBars.maxOfOrNull { it.third } ?: 1L).coerceAtLeast(1L)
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
                            Text(
                                text = "Weekday Spend Pattern",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Tap a day to inspect",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp),
                        ) {
                            weekdayBars.forEach { (dow, dayLabel, amt) ->
                                val ratio = (amt.toFloat() / maxDay.toFloat()).coerceIn(0.06f, 1f)
                                val isPeak = amt == maxDay && amt > 0L
                                val isSelected = selectedWeekdayDrill == dow
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedWeekdayDrill = if (isSelected) null else dow
                                        }
                                        .padding(vertical = 2.dp),
                                ) {
                                    if (amt > 0L) {
                                        Text(
                                            text = MoneyFormat.formatCompact(amt, currency, masked = privacyBlur),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.6f)
                                            .height((56f * ratio).dp)
                                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                            .background(
                                                when {
                                                    isSelected -> trackerColors.expense
                                                    isPeak -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                                                },
                                            ),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = dayLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = selectedWeekdayDrill != null) {
                            selectedWeekdayDrill?.let { dow ->
                                val dowTxs = expenses.filter { LocalDate.ofEpochDay(it.dateEpochDay).dayOfWeek == dow }
                                    .sortedByDescending { it.amountMinor }
                                DrillDownTransactionList(
                                    title = "${dow.getDisplayName(TextStyle.FULL, Locale.getDefault())} • ${dowTxs.size} expenses",
                                    transactions = dowTxs.take(6),
                                    currency = currency,
                                    privacyBlur = privacyBlur,
                                    onEditTransaction = onEditTransaction,
                                )
                            }
                        }
                    }
                }
            }

            // Top Categories Ranking (Expandable inline + 6m Trend)
            if (topCategories.isNotEmpty()) {
                item {
                    Text(
                        text = "Category Breakdown (Tap to drill down)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(topCategories.take(10), key = { it.first.id }) { (cat, amt, count) ->
                    val pct = if (totalSpent > 0L) (amt.toFloat() / totalSpent.toFloat()) else 0f
                    val catColor = Color(cat.colorHex)
                    val isExpanded = expandedCategories[cat.id] == true
                    val catTxs = remember(expenses, cat.id) {
                        expenses.filter { it.categoryId == cat.id }.sortedByDescending { it.amountMinor }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { expandedCategories[cat.id] = !isExpanded },
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(catColor.copy(alpha = 0.18f)),
                                ) {
                                    Icon(
                                        CategoryIconCatalog.iconFor(cat.iconKey),
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                    Text(
                                        text = "$count entries • ${(pct * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = MoneyFormat.format(amt, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = trackerColors.expense,
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            LinearProgressIndicator(
                                progress = { pct.coerceIn(0f, 1f) },
                                color = catColor,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                            )
                            AnimatedVisibility(visible = isExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    DrillDownTransactionList(
                                        title = "Top in ${cat.name}",
                                        transactions = catTxs.take(6),
                                        currency = currency,
                                        privacyBlur = privacyBlur,
                                        onEditTransaction = onEditTransaction,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.End,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        TextButton(onClick = { onOpenCategoryInsights(cat) }) {
                                            Text("Trend & Heatmap")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Most Repeated Notes
            if (frequentNotes.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Text(
                                text = "Top Repeated Spends",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            frequentNotes.forEach { (note, count, sum) ->
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "$note (${count}×)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = MoneyFormat.format(sum, currency, masked = privacyBlur),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = trackerColors.expense,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Biggest Single Expenses
            if (topSingleExpenses.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Text(
                                text = "Biggest Single Expenses",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            topSingleExpenses.forEach { tx ->
                                val d = LocalDate.ofEpochDay(tx.dateEpochDay).format(DateTimeFormatter.ofPattern("dd MMM yy"))
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onEditTransaction(tx) }
                                        .padding(vertical = 4.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tx.description.ifBlank { tx.categoryName ?: "Expense" },
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "$d • ${tx.categoryName ?: "Uncategorized"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = trackerColors.expense,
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
private fun MetricCard(
    label: String,
    value: String,
    sub: String,
    valueColor: Color,
    selected: Boolean = false,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (sub.isNotBlank()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DrillDownTransactionList(
    title: String,
    transactions: List<TransactionDetailRow>,
    currency: String,
    privacyBlur: Boolean,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val dayFmt = remember { DateTimeFormatter.ofPattern("dd MMM yy") }
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
        )
        if (transactions.isEmpty()) {
            Text(
                text = "No expenses in this selection.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        } else {
            transactions.forEach { tx ->
                val d = LocalDate.ofEpochDay(tx.dateEpochDay)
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
                            text = "${d.format(dayFmt)} • ${tx.categoryName ?: tx.accountName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = trackerColors.expense,
                    )
                }
            }
        }
    }
}
