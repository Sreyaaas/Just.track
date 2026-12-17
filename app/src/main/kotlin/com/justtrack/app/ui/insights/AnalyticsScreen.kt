package com.justtrack.app.ui.insights

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.SpendAnalysis
import com.justtrack.app.domain.mySpendMinor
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
import kotlinx.datetime.toJavaDayOfWeek
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaYearMonth
import kotlinx.datetime.toKotlinDayOfWeek
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toKotlinYearMonth

private enum class AnalysisRange(val label: String) {
    MONTH("Month"),
    THREE_MONTHS("3 months"),
    SIX_MONTHS("6 months"),
    YEAR("Year"),
    CUSTOM("Custom"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    allTransactions: List<TransactionDetailRow>,
    allCategories: List<CategoryEntity>,
    currency: String,
    monthlyIncomeMinor: Long = 0L,
    bills: List<RecurringBillEntity> = emptyList(),
    weekStart: DayOfWeek = DayOfWeek.MONDAY,
    onBack: () -> Unit,
    onOpenCategoryInsights: (CategoryEntity) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    val today = remember { LocalDate.now() }
    val kToday = remember(today) { today.toKotlinLocalDate() }
    var range by remember { mutableStateOf(AnalysisRange.MONTH) }
    var pickedMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var pickedYear by remember { mutableStateOf(today.year) }
    var customStart by remember { mutableStateOf<LocalDate?>(null) }
    var customEnd by remember { mutableStateOf<LocalDate?>(null) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var showYearPicker by remember { mutableStateOf(false) }
    var showCustomDatePicker by remember { mutableStateOf(false) }
    var selectedMonthDrill by remember { mutableStateOf<YearMonth?>(null) }
    var selectedChange by remember { mutableStateOf<String?>(null) }
    var selectedDay by remember { mutableStateOf<LocalDate?>(null) }

    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = privacyBlur)
    fun compact(minor: Long) = MoneyFormat.formatCompact(minor, currency, masked = privacyBlur)
    fun monthName(ym: YearMonth): String {
        val name = ym.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
        return if (ym.year == today.year) name else "$name ${ym.year}"
    }
    val shortDate = remember { DateTimeFormatter.ofPattern("d MMM") }

    val expenses = remember(allTransactions) { SpendAnalysis.expenses(allTransactions) }

    val availableYears = remember(expenses) {
        (expenses.map { LocalDate.ofEpochDay(it.dateEpochDay).year } + today.year).toSortedSet().sortedDescending()
    }

    val period = remember(range, pickedMonth, pickedYear, customStart, customEnd) {
        when (range) {
            AnalysisRange.MONTH -> SpendAnalysis.Period.month(pickedMonth.toKotlinYearMonth())
            AnalysisRange.THREE_MONTHS -> SpendAnalysis.Period.lastMonths(3, kToday)
            AnalysisRange.SIX_MONTHS -> SpendAnalysis.Period.lastMonths(6, kToday)
            AnalysisRange.YEAR -> SpendAnalysis.Period.year(pickedYear)
            AnalysisRange.CUSTOM -> SpendAnalysis.Period((customStart ?: today.withDayOfMonth(1)).toKotlinLocalDate(), (customEnd ?: today).toKotlinLocalDate())
        }
    }

    val current = remember(expenses, period) { SpendAnalysis.counted(expenses, period, kToday) }
    val headline = remember(expenses, period, monthlyIncomeMinor) {
        SpendAnalysis.headline(expenses, period, kToday, monthlyIncomeMinor)
    }
    val pace = remember(expenses, period, range) {
        if (range == AnalysisRange.MONTH) SpendAnalysis.monthPace(expenses, pickedMonth.toKotlinYearMonth(), kToday) else null
    }
    val monthTotals = remember(expenses, period, range) {
        if (range == AnalysisRange.MONTH) emptyList() else SpendAnalysis.monthlyTotals(expenses, period, kToday)
    }
    val monthAverage = remember(monthTotals) { SpendAnalysis.monthlyAverage(monthTotals, kToday) }
    val changes = remember(expenses, period) { SpendAnalysis.categoryChanges(expenses, period, kToday) }
    val shares = remember(expenses, period) { SpendAnalysis.categoryShares(expenses, period, kToday) }
    // Spend per app it went through (Swiggy, Rapido...), biggest first.
    val byApp = remember(current) {
        current.filter { it.via != null }
            .groupBy { it.via!! }
            .mapNotNull { (key, rows) -> com.justtrack.app.ui.components.SpendVia.of(key)?.let { Triple(it, rows.sumOf { r -> r.mySpendMinor }, rows.size) } }
            .filter { it.second > 0L }
            .sortedByDescending { it.second }
    }
    val split = remember(current, bills) { SpendAnalysis.fixedSplit(current, bills) }
    val small = remember(current) { SpendAnalysis.smallSpends(current) }
    val calendar = remember(current, range, pickedMonth) {
        if (range == AnalysisRange.MONTH) SpendAnalysis.calendar(current, pickedMonth.toKotlinYearMonth()) else emptyList()
    }
    val weekendSplit = remember(current, period) { SpendAnalysis.weekendVsWeekday(current, period, kToday) }
    val weekdays = remember(current, period, weekStart) {
        SpendAnalysis.weekdayAverages(current, period, kToday, weekStart.toKotlinDayOfWeek())
    }
    val biggest = remember(current) { SpendAnalysis.biggest(current) }
    val categoriesById = remember(allCategories) { allCategories.associateBy { it.id } }

    val spentIn = when (range) {
        AnalysisRange.MONTH -> "in ${monthName(pickedMonth)}"
        AnalysisRange.THREE_MONTHS -> "in the last 3 months"
        AnalysisRange.SIX_MONTHS -> "in the last 6 months"
        AnalysisRange.YEAR -> "in $pickedYear"
        AnalysisRange.CUSTOM -> "from ${period.start.toJavaLocalDate().format(shortDate)} to ${period.end.toJavaLocalDate().format(shortDate)}"
    }
    val previousName = when (range) {
        AnalysisRange.MONTH -> monthName(pickedMonth.minusMonths(1))
        AnalysisRange.THREE_MONTHS -> "the 3 months before"
        AnalysisRange.SIX_MONTHS -> "the 6 months before"
        AnalysisRange.YEAR -> (pickedYear - 1).toString()
        AnalysisRange.CUSTOM -> "the ${period.days} days before"
    }

    if (showMonthPicker) {
        var tempYear by remember { mutableStateOf(pickedMonth.year) }
        var tempMonth by remember { mutableStateOf(pickedMonth.monthValue) }
        AlertDialog(
            onDismissRequest = { showMonthPicker = false },
            title = { Text("Choose a month") },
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
                                            Text(m.getDisplayName(TextStyle.SHORT, Locale.getDefault()), maxLines = 1)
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
                        range = AnalysisRange.MONTH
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
            title = { Text("Choose a year") },
            text = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    availableYears.forEach { y ->
                        FilterChip(
                            selected = pickedYear == y && range == AnalysisRange.YEAR,
                            onClick = {
                                pickedYear = y
                                range = AnalysisRange.YEAR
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
                        val s = Instant.ofEpochMilli(sMillis).atZone(ZoneOffset.UTC).toLocalDate()
                        val e = Instant.ofEpochMilli(eMillis).atZone(ZoneOffset.UTC).toLocalDate()
                        customStart = minOf(s, e)
                        customEnd = maxOf(s, e)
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
                title = { Text("Spend analysis") },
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
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    AnalysisRange.entries.forEach { r ->
                        val selected = range == r
                        val label = when {
                            !selected -> r.label
                            r == AnalysisRange.MONTH -> pickedMonth.format(DateTimeFormatter.ofPattern("MMM yyyy"))
                            r == AnalysisRange.YEAR -> pickedYear.toString()
                            r == AnalysisRange.CUSTOM -> "${period.start.toJavaLocalDate().format(shortDate)} – ${period.end.toJavaLocalDate().format(shortDate)}"
                            else -> r.label
                        }
                        FilterChip(
                            selected = selected,
                            onClick = {
                                when {
                                    r == AnalysisRange.CUSTOM -> showCustomDatePicker = true
                                    r == AnalysisRange.MONTH && selected -> showMonthPicker = true
                                    r == AnalysisRange.YEAR && selected -> showYearPicker = true
                                    else -> range = r
                                }
                                selectedMonthDrill = null
                                selectedChange = null
                                selectedDay = null
                            },
                            leadingIcon = if (r == AnalysisRange.CUSTOM) {
                                { Icon(Icons.Rounded.DateRange, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null,
                            label = { Text(label, maxLines = 1) },
                        )
                    }
                }
            }

            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (headline.totalMinor > 0L) "${money(headline.totalMinor)} spent $spentIn" else "Nothing spent $spentIn",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    val change = headline.changeMinor
                    val versus = if (headline.comparedSoFar) "at this point in $previousName" else previousName
                    when {
                        !headline.hasPrevious -> Text(
                            text = "Nothing recorded in $previousName to compare with",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        change == 0L -> Text(
                            text = "Same as $versus",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        else -> Text(
                            text = "${money(kotlin.math.abs(change))} ${if (change < 0L) "less" else "more"} than $versus",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (change < 0L) trackerColors.income else trackerColors.expense,
                        )
                    }
                    if (headline.totalMinor > 0L) {
                        Text(
                            text = buildString {
                                append("${money(headline.dailyAvgMinor)} a day on average")
                                if (headline.everydayDailyAvgMinor in 1 until headline.dailyAvgMinor * 9 / 10) {
                                    append(" · ${money(headline.everydayDailyAvgMinor)} without rent, bills and one-offs")
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    headline.savedPercent?.let { pct ->
                        Text(
                            text = if (pct >= 0) "Saved $pct% of income" else "Spent ${-pct}% more than income",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (pct >= 0) trackerColors.income else trackerColors.expense,
                        )
                    }
                }
            }

            if (pace != null && (pace.current.isNotEmpty() || pace.previous.any { it > 0L })) {
                item {
                    Section(title = "Pace") {
                        PaceChart(
                            pace = pace,
                            currentColor = trackerColors.expense,
                            previousColor = MaterialTheme.colorScheme.outline,
                            averageColor = MaterialTheme.colorScheme.primary,
                            markerColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val day = pace.todayIndex ?: (pace.current.size - 1)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LegendRow(trackerColors.expense, monthName(pace.month.toJavaYearMonth()), compact(pace.current.lastOrNull() ?: 0L), dashed = false)
                            LegendRow(
                                MaterialTheme.colorScheme.outline,
                                if (pace.todayIndex != null) "${monthName(pace.month.toJavaYearMonth().minusMonths(1))} by this day" else monthName(pace.month.toJavaYearMonth().minusMonths(1)),
                                compact(pace.previous.getOrNull(day.coerceAtLeast(0)) ?: pace.previous.lastOrNull() ?: 0L),
                                dashed = false,
                            )
                            pace.average?.let { avg ->
                                LegendRow(
                                    MaterialTheme.colorScheme.primary,
                                    "3-month average",
                                    compact(avg.getOrNull(day.coerceAtLeast(0)) ?: 0L),
                                    dashed = true,
                                )
                            }
                        }
                    }
                }
            }

            if (monthTotals.isNotEmpty()) {
                item {
                    Section(
                        title = "By month",
                        subtitle = "Dashed line is the average, ${compact(monthAverage)} a month. Tap a bar to see that month.",
                    ) {
                        MonthBars(
                            totals = monthTotals,
                            average = monthAverage,
                            selected = selectedMonthDrill,
                            onSelect = { ym -> selectedMonthDrill = if (selectedMonthDrill == ym) null else ym },
                        )
                        AnimatedVisibility(visible = selectedMonthDrill != null) {
                            selectedMonthDrill?.let { ym ->
                                val monthTxs = SpendAnalysis.between(current, ym.atDay(1).toKotlinLocalDate(), ym.atEndOfMonth().toKotlinLocalDate())
                                    .sortedByDescending { it.mySpendMinor }
                                DrillDownTransactionList(
                                    title = "${ym.format(DateTimeFormatter.ofPattern("MMMM yyyy"))}, ${monthTxs.size} expenses",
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

            if (headline.hasPrevious && (changes.rose.isNotEmpty() || changes.fell.isNotEmpty())) {
                item {
                    Section(title = "What changed", subtitle = if (headline.comparedSoFar) "Against the same days of $previousName" else "Against $previousName") {
                        (changes.rose + changes.fell).forEach { c ->
                            val key = "c:${c.categoryId}"
                            val isSelected = selectedChange == key
                            val pct = when {
                                c.previousMinor == 0L -> " (new)"
                                c.currentMinor == 0L -> if (headline.comparedSoFar) " (none yet)" else " (none)"
                                else -> c.percent?.let { if (it > 0) " (+$it%)" else " ($it%)" } ?: ""
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedChange = if (isSelected) null else key }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = c.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${MoneyFormat.format(c.changeMinor, currency, showPlus = true, masked = privacyBlur)}$pct",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (c.changeMinor > 0L) trackerColors.expense else trackerColors.income,
                                )
                            }
                            AnimatedVisibility(visible = isSelected) {
                                val catTxs = current.filter { it.categoryId == c.categoryId }.sortedByDescending { it.mySpendMinor }
                                DrillDownTransactionList(
                                    title = "${c.name}: ${money(c.currentMinor)} now, ${money(c.previousMinor)} before",
                                    transactions = catTxs.take(6),
                                    currency = currency,
                                    privacyBlur = privacyBlur,
                                    onEditTransaction = onEditTransaction,
                                )
                            }
                        }
                    }
                }
            }

            if (shares.isNotEmpty()) {
                item {
                    Section(title = "Where it went") {
                        shares.forEach { share ->
                            val category = share.categoryId?.let { categoriesById[it] }
                            CategoryShareRow(
                                share = share,
                                amount = money(share.totalMinor),
                                onClick = category?.let { { onOpenCategoryInsights(it) } },
                            )
                        }
                    }
                }
            }

            if (byApp.isNotEmpty()) {
                item {
                    Section(title = "Through apps", subtitle = "Food, rides, groceries and shopping, by the app you used") {
                        val top = byApp.first().second.toFloat()
                        byApp.forEach { (via, total, count) ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
                                com.justtrack.app.ui.components.ViaMark(via, 30.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(via.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Box(
                                        Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    ) {
                                        Box(Modifier.fillMaxWidth((total / top).coerceIn(0.02f, 1f)).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(money(total), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                                    Text("$count ${if (count == 1) "time" else "times"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            if (split.totalMinor > 0L) {
                item {
                    Section(
                        title = "Fixed and everyday",
                        subtitle = if (bills.isEmpty()) {
                            "Add recurring bills to see what is fixed."
                        } else {
                            "Fixed is what matches a recurring bill's category and name."
                        },
                    ) {
                        val fixedPct = SpendAnalysis.percentOf(split.fixedMinor, split.totalMinor)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        ) {
                            if (split.fixedMinor > 0L) {
                                Box(
                                    Modifier
                                        .weight(split.fixedMinor.toFloat())
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                            }
                            if (split.everydayMinor > 0L) {
                                Box(
                                    Modifier
                                        .weight(split.everydayMinor.toFloat())
                                        .fillMaxHeight()
                                        .background(trackerColors.expense.copy(alpha = 0.7f)),
                                )
                            }
                        }
                        LegendRow(MaterialTheme.colorScheme.primary, "Fixed, $fixedPct%", money(split.fixedMinor), dashed = false)
                        LegendRow(trackerColors.expense.copy(alpha = 0.7f), "Everyday, ${100 - fixedPct}%", money(split.everydayMinor), dashed = false)
                    }
                }
            }

            if (small.count > 0) {
                item {
                    Section(title = "Small spends") {
                        Text(
                            text = "${small.count} ${if (small.count == 1) "spend" else "spends"} of ${money(small.thresholdMinor)} or less, ${money(small.totalMinor)} in total",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (small.repeated.isNotEmpty()) {
                            Text(
                                text = "Most repeated",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            small.repeated.forEach { note ->
                                Text(
                                    text = "${note.note} · ${note.count}× · ${money(note.totalMinor)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (current.isNotEmpty()) {
                item {
                    Section(
                        title = if (calendar.isNotEmpty()) "Calendar" else "By weekday",
                        subtitle = if (calendar.isNotEmpty()) "Darker days had more spending. Tap a day to see it." else null,
                    ) {
                        if (calendar.isNotEmpty()) {
                            CalendarHeatmap(
                                cells = calendar,
                                weekStart = weekStart,
                                selected = selectedDay,
                                onSelect = { d -> selectedDay = if (selectedDay == d) null else d },
                            )
                            AnimatedVisibility(visible = selectedDay != null) {
                                selectedDay?.let { d ->
                                    val dayTxs = current.filter { it.dateEpochDay == d.toEpochDay() }
                                        .sortedByDescending { it.mySpendMinor }
                                    DrillDownTransactionList(
                                        title = d.format(DateTimeFormatter.ofPattern("EEEE d MMMM")),
                                        transactions = dayTxs,
                                        currency = currency,
                                        privacyBlur = privacyBlur,
                                        onEditTransaction = onEditTransaction,
                                    )
                                }
                            }
                            Text(
                                text = "Average by weekday",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        WeekdayBars(weekdays = weekdays, format = ::compact)
                    }
                }
            }

            if (weekendSplit.weekendDays > 0 && weekendSplit.weekdayDays > 0 && weekendSplit.weekendMinor + weekendSplit.weekdayMinor > 0L) {
                item {
                    val w = weekendSplit
                    val ratio = w.ratio
                    Section(
                        title = "Weekend vs weekday",
                        subtitle = when {
                            ratio == null -> "Per day, so it's fair to both"
                            ratio >= 1.15 -> "A weekend day costs ${"%.1f".format(ratio)}× a weekday"
                            ratio <= 0.87 -> "Weekdays cost more: a weekend day is ${"%.1f".format(ratio)}× a weekday"
                            else -> "About the same every day"
                        },
                    ) {
                        val top = maxOf(w.weekendPerDayMinor, w.weekdayPerDayMinor).coerceAtLeast(1L)
                        listOf(
                            Triple("Weekend", w.weekendPerDayMinor, "${w.weekendDays} days · ${compact(w.weekendMinor)}"),
                            Triple("Weekday", w.weekdayPerDayMinor, "${w.weekdayDays} days · ${compact(w.weekdayMinor)}"),
                        ).forEachIndexed { i, (label, perDay, detail) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                    Text("${compact(perDay)} a day", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                                }
                                Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                                    Box(
                                        Modifier.fillMaxWidth((perDay.toFloat() / top).coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(6.dp))
                                            .background(if (i == 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary),
                                    )
                                }
                                Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (w.jumps.isNotEmpty()) {
                            Text("What goes up on weekends", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                            w.jumps.forEach { j ->
                                Row {
                                    Text(j.category, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Text("${compact(j.weekdayPerDayMinor)} → ${compact(j.weekendPerDayMinor)} a day", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium))
                                }
                            }
                        }
                    }
                }
            }

            if (biggest.isNotEmpty()) {
                item {
                    Section(title = "Biggest expenses") {
                        DrillDownTransactionList(
                            title = null,
                            transactions = biggest,
                            currency = currency,
                            privacyBlur = privacyBlur,
                            onEditTransaction = onEditTransaction,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String, value: String, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Canvas(Modifier.size(width = 16.dp, height = 10.dp)) {
            drawLine(
                color = color,
                start = Offset(0f, size.height / 2),
                end = Offset(size.width, size.height / 2),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
private fun PaceChart(
    pace: SpendAnalysis.MonthPace,
    currentColor: Color,
    previousColor: Color,
    averageColor: Color,
    markerColor: Color,
) {
    val length = maxOf(pace.month.numberOfDays, pace.previous.size)
    val maxValue = listOfNotNull(
        pace.current.maxOrNull(),
        pace.previous.maxOrNull(),
        pace.average?.maxOrNull(),
    ).maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .padding(vertical = 6.dp),
    ) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
        fun x(i: Int) = if (length <= 1) 0f else size.width * i / (length - 1)
        fun y(v: Long) = size.height - size.height * (v.toFloat() / maxValue.toFloat())
        fun line(values: List<Long>, color: Color, width: Float, effect: PathEffect?) {
            if (values.isEmpty()) return
            if (values.size == 1) {
                drawCircle(color, width, Offset(x(0), y(values[0])))
                return
            }
            val path = Path()
            values.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
            drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
        }
        line(pace.previous, previousColor, 2.dp.toPx(), null)
        pace.average?.let { line(it, averageColor, 2.dp.toPx(), dash) }
        line(pace.current, currentColor, 3.dp.toPx(), null)
        pace.todayIndex?.let { i ->
            drawLine(markerColor, Offset(x(i), 0f), Offset(x(i), size.height), strokeWidth = 1.dp.toPx(), pathEffect = dash)
            pace.current.getOrNull(i)?.let { drawCircle(currentColor, 4.5.dp.toPx(), Offset(x(i), y(it))) }
        }
    }
}

@Composable
private fun MonthBars(
    totals: List<SpendAnalysis.MonthTotal>,
    average: Long,
    selected: YearMonth?,
    onSelect: (YearMonth) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val maxValue = maxOf(totals.maxOf { it.totalMinor }, average).coerceAtLeast(1L)
    val averageColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(110.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxSize(),
            ) {
                totals.forEach { t ->
                    val ratio = if (t.totalMinor > 0L) (t.totalMinor.toFloat() / maxValue).coerceIn(0.02f, 1f) else 0f
                    val isSelected = selected == t.month
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSelect(t.month.toJavaYearMonth()) },
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(0.7f)
                                .fillMaxHeight(ratio)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(
                                    if (isSelected) trackerColors.expense else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                ),
                        )
                    }
                }
            }
            if (average > 0L) {
                Canvas(Modifier.matchParentSize()) {
                    val y = size.height * (1f - average.toFloat() / maxValue)
                    drawLine(
                        color = averageColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            totals.forEach { t ->
                Text(
                    text = t.month.toJavaYearMonth().month.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = if (selected == t.month) FontWeight.Bold else FontWeight.Normal,
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CategoryShareRow(
    share: SpendAnalysis.CategoryShare,
    amount: String,
    onClick: (() -> Unit)?,
) {
    val color = share.colorHex?.let { Color(it) } ?: MaterialTheme.colorScheme.outline
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.18f)),
            ) {
                Icon(
                    CategoryIconCatalog.iconFor(share.iconKey),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = share.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${share.count} ${if (share.count == 1) "entry" else "entries"} · ${(share.share * 100f).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Sparkline(values = share.trend, color = color)
            Spacer(Modifier.width(10.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(share.share.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(color),
            )
        }
    }
}

@Composable
private fun Sparkline(values: List<Long>, color: Color) {
    val maxValue = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Canvas(Modifier.size(width = 52.dp, height = 20.dp)) {
        if (values.size < 2) return@Canvas
        val path = Path()
        values.forEachIndexed { i, v ->
            val px = size.width * i / (values.size - 1)
            val py = size.height - size.height * (v.toFloat() / maxValue)
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, color, style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun CalendarHeatmap(
    cells: List<SpendAnalysis.DayCell>,
    weekStart: DayOfWeek,
    selected: LocalDate?,
    onSelect: (LocalDate) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val levels = listOf(0.18f, 0.38f, 0.62f, 0.9f)
    val lead = (cells.first().date.toJavaLocalDate().dayOfWeek.value - weekStart.value + 7) % 7
    val slots: List<SpendAnalysis.DayCell?> = List(lead) { null } + cells
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            (0 until 7).forEach { i ->
                Text(
                    text = weekStart.plus(i.toLong()).getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        slots.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                (0 until 7).forEach { i ->
                    val cell = week.getOrNull(i)
                    if (cell == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val background = if (cell.level == 0) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            trackerColors.expense.copy(alpha = levels[cell.level - 1])
                        }
                        val isSelected = selected == cell.date
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else background)
                                .clickable(enabled = cell.totalMinor > 0L) { onSelect(cell.date.toJavaLocalDate()) },
                        ) {
                            Text(
                                text = cell.date.day.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                    cell.level >= 3 -> Color.White
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekdayBars(weekdays: List<SpendAnalysis.WeekdayAverage>, format: (Long) -> String) {
    val maxValue = (weekdays.maxOfOrNull { it.averageMinor } ?: 0L).coerceAtLeast(1L)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp),
    ) {
        weekdays.forEach { w ->
            val ratio = if (w.averageMinor > 0L) (w.averageMinor.toFloat() / maxValue).coerceIn(0.04f, 1f) else 0f
            val isPeak = w.averageMinor == maxValue && w.averageMinor > 0L
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                if (w.averageMinor > 0L) {
                    Text(
                        text = format(w.averageMinor),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.6f)
                        .height((56f * ratio).dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(
                            if (isPeak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
                        ),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = w.day.toJavaDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun DrillDownTransactionList(
    title: String?,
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
            .padding(top = if (title != null) 6.dp else 0.dp),
    ) {
        if (title != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
            )
        }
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
                            text = "${d.format(dayFmt)} · ${tx.categoryName ?: tx.accountName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    com.justtrack.app.ui.components.ViaBadge(tx.via)
                    Text(
                        text = MoneyFormat.format(tx.mySpendMinor, tx.currency, masked = privacyBlur),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = trackerColors.expense,
                    )
                }
            }
        }
    }
}
