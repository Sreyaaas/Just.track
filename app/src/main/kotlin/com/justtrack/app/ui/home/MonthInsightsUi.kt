package com.justtrack.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.domain.CalculatorEngine
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.CategoryBudgetRow
import com.justtrack.app.ui.CategoryUsualRow
import com.justtrack.app.ui.MonthInsightsState
import com.justtrack.app.ui.MonthlyPaceState
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.format.DateTimeFormatter

/** Forecasts are estimates, so they are shown to the nearest ₹100. */
private fun roughly(amountMinor: Long): Long = ((amountMinor + 5_000L) / 10_000L) * 10_000L

private fun ordinal(day: Int): String {
    val suffix = if (day in 11..13) "th" else when (day % 10) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }
    return "$day$suffix"
}

/** Budget progress colour: theme accent, amber from 85%, expense red when over. */
@Composable
internal fun budgetColor(progress: Float, normal: Color): Color = when {
    progress > 1f -> LocalTrackerColors.current.expense
    progress >= 0.85f -> Color(0xFFF2A33A)
    else -> normal
}

/**
 * Slim strip under the Home top bar: daily pace (when a budget is set), where the month is heading,
 * and the most notable change against the user's usual spend. Tapping opens [MonthInsightsSheet].
 */
@Composable
fun MonthStrip(
    pace: MonthlyPaceState?,
    insights: MonthInsightsState?,
    currency: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val forecast = insights?.forecast
    if (pace == null && forecast == null) return
    val trackerColors = LocalTrackerColors.current
    val masked = LocalPrivacyBlur.current
    fun money(v: Long) = MoneyFormat.formatCompact(v, currency, masked = masked)

    val budget = pace?.budgetMinor ?: 0L
    val isOver = pace != null && pace.remainingMinor < 0L
    val projectedForBudget = insights?.projectedForBudgetMinor

    val headline: String
    val headlineRight: String
    if (pace != null) {
        headline = if (isOver) {
            "Over budget by ${money(-pace.remainingMinor)}"
        } else {
            "${money(pace.safePerDayMinor)}/day left for ${pace.daysRemaining}d"
        }
        headlineRight = "${money(pace.spentMinor)} / ${money(pace.budgetMinor)}"
    } else {
        headline = "Spent ${money(forecast!!.spentSoFarMinor)} so far"
        headlineRight = "Likely ${money(roughly(forecast.projectedMinor))}"
    }

    val detail = buildList {
        if (pace != null && projectedForBudget != null && !isOver) {
            val gap = projectedForBudget - budget
            add(
                if (gap > 0L) {
                    "Heading ${money(roughly(gap))} over"
                } else {
                    "Likely ${money(roughly(projectedForBudget))}, within budget"
                },
            )
        } else if (pace == null && forecast?.usualMonthMinor != null && forecast.usualMonthMinor > 0L) {
            val gap = forecast.projectedMinor - forecast.usualMonthMinor
            if (kotlin.math.abs(gap) * 10L >= forecast.usualMonthMinor) {
                add(if (gap > 0L) "${money(roughly(gap))} above a usual month" else "${money(roughly(-gap))} below a usual month")
            }
        }
        insights?.notable?.firstOrNull()?.let { row ->
            val name = row.category?.name ?: "Uncategorized"
            add(if (row.diffMinor > 0L) "$name ${money(row.diffMinor)} above usual" else "$name ${money(-row.diffMinor)} below usual")
        }
        insights?.budgets?.firstOrNull { it.progress > 1f }?.let { add("${it.category.name} over its budget") }
    }.take(2).joinToString(" · ")

    // Bar: solid = spent, faint = expected by month end; scaled to the budget or the larger estimate.
    val spent = pace?.spentMinor ?: forecast!!.spentSoFarMinor
    val projected = projectedForBudget ?: forecast?.projectedMinor ?: spent
    val scale = maxOf(if (budget > 0L) budget else maxOf(projected, forecast?.usualMonthMinor ?: 0L), spent, 1L)
    val accent = if (isOver || (budget > 0L && projected > budget)) trackerColors.expense else MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val usualMark = if (budget <= 0L) forecast?.usualMonthMinor?.takeIf { it in 1..scale } else null
    val markColor = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isOver) trackerColors.expense else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = headlineRight,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
            ) {
                val r = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(track, cornerRadius = r)
                val projW = (projected.toFloat() / scale).coerceIn(0f, 1f) * size.width
                if (projW > 0f) drawRoundRect(accent.copy(alpha = 0.28f), size = Size(projW, size.height), cornerRadius = r)
                val spentW = (spent.toFloat() / scale).coerceIn(0f, 1f) * size.width
                if (spentW > 0f) drawRoundRect(accent, size = Size(spentW, size.height), cornerRadius = r)
                usualMark?.let {
                    val x = it.toFloat() / scale * size.width
                    drawLine(markColor, Offset(x, -2f), Offset(x, size.height + 2f), strokeWidth = 2f)
                }
            }
            if (detail.isNotEmpty()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthInsightsSheet(
    insights: MonthInsightsState?,
    onShowMonth: (java.time.YearMonth?) -> Unit,
    pace: MonthlyPaceState?,
    expenseCategories: List<CategoryEntity>,
    currency: String,
    onSetCategoryBudget: (Long, Long) -> Unit,
    onOpenCategory: (CategoryEntity) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val masked = LocalPrivacyBlur.current
    val trackerColors = LocalTrackerColors.current
    fun money(v: Long) = MoneyFormat.format(v, currency, masked = masked)

    var editingBudgetFor by remember { mutableStateOf<CategoryEntity?>(null) }
    var pickingCategory by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            val today = insights?.today ?: java.time.LocalDate.now()
            val shownMonth = insights?.month ?: java.time.YearMonth.from(today)
            val isPast = insights?.isPastMonth == true
            val monthName = shownMonth.format(DateTimeFormatter.ofPattern("MMMM"))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPast) "Month review" else "This month",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = shownMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
                val canGoBack = insights != null && shownMonth.isAfter(insights.earliestMonth)
                IconButton(enabled = canGoBack, onClick = { onShowMonth(shownMonth.minusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                }
                IconButton(enabled = isPast, onClick = { onShowMonth(shownMonth.plusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                }
            }

            // Forecast
            val forecast = insights?.forecast
            SectionCard {
                if (isPast && forecast != null) {
                    Text("Spent in $monthName", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = money(forecast.spentSoFarMinor),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    val budget = insights.budgetMinor
                    val forBudget = insights.projectedForBudgetMinor
                    if (budget > 0L && forBudget != null) {
                        val gap = forBudget - budget
                        Text(
                            text = if (gap > 0L) {
                                "${money(gap)} over the ${money(budget)} budget"
                            } else {
                                "${money(-gap)} under the ${money(budget)} budget"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (gap > 0L) trackerColors.expense else trackerColors.income,
                        )
                    }
                    val usual = forecast.usualMonthMinor
                    if (usual != null && usual > 0L) {
                        val diff = forecast.spentSoFarMinor - usual
                        Text(
                            text = when {
                                diff * 20L > usual -> "${money(roughly(diff))} more than a usual month (${money(roughly(usual))})"
                                -diff * 20L > usual -> "${money(roughly(-diff))} less than a usual month (${money(roughly(usual))})"
                                else -> "About the same as a usual month (${money(roughly(usual))})"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "Usual is the middle of the ${forecast.historyMonths} month${if (forecast.historyMonths == 1) "" else "s"} before $monthName.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (forecast == null) {
                    Text(
                        "A month-end estimate appears after a week of entries, or right away once you have a past month logged.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text("Likely month-end spend", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "about ${money(roughly(forecast.projectedMinor))}",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    val budget = insights.budgetMinor
                    val forBudget = insights.projectedForBudgetMinor
                    if (budget > 0L && forBudget != null) {
                        val gap = forBudget - budget
                        Text(
                            text = if (gap > 0L) {
                                "About ${money(roughly(gap))} over your ${money(budget)} budget"
                            } else {
                                "About ${money(roughly(-gap))} left from your ${money(budget)} budget"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (gap > 0L) trackerColors.expense else trackerColors.income,
                        )
                    } else if (forecast.usualMonthMinor != null && forecast.usualMonthMinor > 0L) {
                        Text(
                            text = "A usual month for you is ${money(roughly(forecast.usualMonthMinor))}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    BreakdownLine("Spent so far", money(forecast.spentSoFarMinor))
                    if (forecast.daysLeft > 0) {
                        BreakdownLine("Day-to-day, next ${forecast.daysLeft} days", money(roughly(forecast.expectedDayToDayMinor)))
                    }
                    if (forecast.expectedBillsMinor > 0L) {
                        BreakdownLine("Rent, bills and EMIs still to come", money(roughly(forecast.expectedBillsMinor)))
                    }
                    insights.upcomingBills.take(5).forEach { row ->
                        BreakdownLine(
                            "  ${row.bill.name} · ${row.dueDate.format(DateTimeFormatter.ofPattern("d MMM"))}",
                            money(row.bill.amountMinor),
                            subtle = true,
                        )
                    }
                    Text(
                        text = if (forecast.historyMonths > 0) {
                            "Based on this month so far and your last ${forecast.historyMonths} month${if (forecast.historyMonths == 1) "" else "s"}."
                        } else {
                            "Based on this month so far."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (pace == null && !isPast) {
                    TextButton(onClick = onOpenSettings, modifier = Modifier.padding(top = 2.dp)) {
                        Text("Set a monthly budget")
                    }
                }
            }

            // Compared with usual
            Text("Compared with your usual", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            SectionCard {
                val rows = insights?.notable.orEmpty()
                when {
                    (insights?.historyMonths ?: 0) < 2 -> Text(
                        "Needs two full months of entries to learn what's usual for you.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    rows.isEmpty() -> Text(
                        if (isPast) "Nothing out of the ordinary in $monthName." else "Nothing out of the ordinary so far this month.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> rows.forEachIndexed { index, row ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        UsualRow(row, today.dayOfMonth, currency, wholeMonth = isPast, onClick = { row.category?.let(onOpenCategory) })
                    }
                }
            }

            // Category budgets
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Category budgets",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { pickingCategory = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Add", modifier = Modifier.padding(start = 4.dp))
                }
            }
            SectionCard {
                val budgets = insights?.budgets.orEmpty()
                if (budgets.isEmpty()) {
                    Text(
                        "Give a category a monthly limit and its icon on the chart gets a ring that fills as you spend.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    budgets.forEachIndexed { index, row ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        BudgetRow(row, currency, onClick = { editingBudgetFor = row.category })
                    }
                }
            }
        }
    }

    if (pickingCategory) {
        val budgeted = insights?.budgets.orEmpty().map { it.category.id }.toSet()
        val choices = expenseCategories.filter { it.id !in budgeted }
        AlertDialog(
            onDismissRequest = { pickingCategory = false },
            title = { Text("Budget for which category?") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(choices, key = { it.id }) { cat ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    pickingCategory = false
                                    editingBudgetFor = cat
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            CategoryDot(cat)
                            Text(cat.name, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingCategory = false }) { Text("Cancel") } },
        )
    }

    editingBudgetFor?.let { cat ->
        val current = insights?.budgets?.firstOrNull { it.category.id == cat.id }?.budgetMinor
        var text by remember(cat.id) { mutableStateOf(current?.let { (it / 100L).toString() }.orEmpty()) }
        val parsed = CalculatorEngine.evaluateMinor(text)
        AlertDialog(
            onDismissRequest = { editingBudgetFor = null },
            title = { Text("${cat.name} monthly budget") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    singleLine = true,
                    prefix = { Text(MoneyFormat.symbolFor(currency)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = parsed != null,
                    onClick = {
                        parsed?.let { onSetCategoryBudget(cat.id, it) }
                        editingBudgetFor = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (current != null) {
                        TextButton(onClick = {
                            onSetCategoryBudget(cat.id, 0L)
                            editingBudgetFor = null
                        }) { Text("Remove") }
                    }
                    TextButton(onClick = { editingBudgetFor = null }) { Text("Cancel") }
                }
            },
        )
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(16.dp),
        ) { content() }
    }
}

@Composable
private fun BreakdownLine(label: String, value: String, subtle: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (subtle) 0.75f else 1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (subtle) FontWeight.Normal else FontWeight.SemiBold),
        )
    }
}

@Composable
private fun CategoryDot(category: CategoryEntity?) {
    val color = category?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.outline
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f)),
    ) {
        Icon(
            CategoryIconCatalog.iconFor(category?.iconKey),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun UsualRow(row: CategoryUsualRow, dayOfMonth: Int, currency: String, wholeMonth: Boolean = false, onClick: () -> Unit) {
    val masked = LocalPrivacyBlur.current
    val trackerColors = LocalTrackerColors.current
    val above = row.diffMinor > 0L
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        CategoryDot(row.category)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = row.category?.name ?: "Uncategorized",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (wholeMonth) {
                    val spentText = MoneyFormat.formatCompact(row.spentMinor, currency, masked = masked)
                    if (row.usualMinor == 0L) "$spentText · usually nothing" else "$spentText · usually ${MoneyFormat.formatCompact(row.usualMinor, currency, masked = masked)}"
                } else if (row.usualMinor == 0L) {
                    "${MoneyFormat.formatCompact(row.spentMinor, currency, masked = masked)} so far · usually nothing by the ${ordinal(dayOfMonth)}"
                } else {
                    "${MoneyFormat.formatCompact(row.spentMinor, currency, masked = masked)} so far · usually ${MoneyFormat.formatCompact(row.usualMinor, currency, masked = masked)} by the ${ordinal(dayOfMonth)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val color = if (above) trackerColors.expense else trackerColors.income
        Surface(shape = RoundedCornerShape(10.dp), color = color.copy(alpha = 0.14f)) {
            Text(
                text = (if (above) "+" else "−") + MoneyFormat.formatCompact(kotlin.math.abs(row.diffMinor), currency, masked = masked),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = color,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun BudgetRow(row: CategoryBudgetRow, currency: String, onClick: () -> Unit) {
    val masked = LocalPrivacyBlur.current
    val catColor = Color(row.category.colorHex)
    val barColor = budgetColor(row.progress, catColor)
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        CategoryDot(row.category)
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f).padding(start = 12.dp),
        ) {
            Row {
                Text(
                    text = row.category.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${MoneyFormat.formatCompact(row.spentMinor, currency, masked = masked)} of ${MoneyFormat.formatCompact(row.budgetMinor, currency, masked = masked)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (row.progress > 1f) barColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(5.dp)) {
                val r = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(track, cornerRadius = r)
                val w = row.progress.coerceIn(0f, 1f) * size.width
                if (w > 0f) drawRoundRect(barColor, size = Size(w, size.height), cornerRadius = r)
            }
        }
    }
}
