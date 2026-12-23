package com.justtrack.app.ui.trips

import com.justtrack.app.ui.components.ViaMark
import com.justtrack.app.ui.components.SpendVia
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.TripSplitCodec
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.domain.needsSharers
import com.justtrack.app.domain.tripBillMinor
import com.justtrack.app.domain.tripShareMinor
import com.justtrack.app.ui.components.ViaBadge
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private enum class TripExpenseSort(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    HIGHEST("Highest"),
    LOWEST("Lowest"),
}

private enum class TripGroupMode(val label: String) {
    DAY("By day"),
    CATEGORY("By category"),
}

private enum class TripDateFilter(val label: String) {
    ALL("Any day"),
    TODAY("Today"),
    LAST_7("Last 7 days"),
    CUSTOM("Pick days"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TripExpensesTab(
    trip: TripSummary,
    currency: String,
    privacyBlur: Boolean,
    selectedCategory: String?,
    selectedMember: String?,
    onSelectCategory: (String?) -> Unit,
    onSelectMember: (String?) -> Unit,
    onTagPastPayments: () -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    var sortOrder by remember { mutableStateOf(TripExpenseSort.NEWEST) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var dateFilter by remember { mutableStateOf(TripDateFilter.ALL) }
    var customStartEpoch by remember { mutableStateOf<Long?>(null) }
    var customEndEpoch by remember { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var groupMode by remember { mutableStateOf(TripGroupMode.DAY) }

    val hasActiveFilter = selectedCategory != null || selectedMember != null || dateFilter != TripDateFilter.ALL

    if (showFilterDialog) {
        com.justtrack.app.ui.sections.EditorSheet("Sort and filter", { showFilterDialog = false }) {
            Text("Order", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                TripExpenseSort.entries.forEach { option -> FilterChip(selected = sortOrder == option, onClick = { sortOrder = option }, label = { Text(option.label) }) }
            }
            Text("Category", style = MaterialTheme.typography.titleSmall)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All") },
                )
                trip.categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory.equals(cat.categoryName, ignoreCase = true),
                        onClick = {
                            onSelectCategory(
                                if (selectedCategory.equals(cat.categoryName, ignoreCase = true)) null else cat.categoryName,
                            )
                        },
                        label = { Text(cat.categoryName) },
                    )
                }
            }

            Text("When", style = MaterialTheme.typography.titleSmall)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                TripDateFilter.entries.forEach { df ->
                    FilterChip(
                        selected = dateFilter == df,
                        onClick = {
                            if (df == TripDateFilter.CUSTOM) {
                                showFilterDialog = false
                                showDatePicker = true
                            } else {
                                dateFilter = df
                            }
                        },
                        label = { Text(df.label) },
                    )
                }
            }

            if (trip.members.isNotEmpty()) {
                Text("Who", style = MaterialTheme.typography.titleSmall)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    FilterChip(
                        selected = selectedMember == null,
                        onClick = { onSelectMember(null) },
                        label = { Text("Everyone") },
                    )
                    FilterChip(
                        selected = selectedMember == "__PERSONAL__",
                        onClick = {
                            onSelectMember(if (selectedMember == "__PERSONAL__") null else "__PERSONAL__")
                        },
                        label = { Text("Personal only") },
                    )
                    trip.members.forEach { member ->
                        FilterChip(
                            selected = selectedMember.equals(member, ignoreCase = true),
                            onClick = {
                                onSelectMember(
                                    if (selectedMember.equals(member, ignoreCase = true)) null else member,
                                )
                            },
                            label = { Text(member) },
                        )
                    }
                }
            }

            if (hasActiveFilter || sortOrder != TripExpenseSort.NEWEST) TextButton(onClick = {
                onSelectCategory(null)
                onSelectMember(null)
                dateFilter = TripDateFilter.ALL
                sortOrder = TripExpenseSort.NEWEST
            }) { Text("Reset") }
        }
    }

    if (showDatePicker) {
        val rangeState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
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
                        dateFilter = TripDateFilter.CUSTOM
                        showDatePicker = false
                    },
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.heightIn(max = 460.dp))
        }
    }

    val filteredTxs = remember(
        trip.transactions,
        selectedCategory,
        selectedMember,
        sortOrder,
        dateFilter,
        customStartEpoch,
        customEndEpoch,
    ) {
        val todayEpoch = LocalDate.now().toEpochDay()
        val base = trip.transactions.filter { tx ->
            val catOk = selectedCategory == null ||
                (tx.categoryName ?: "Uncategorized").equals(selectedCategory, ignoreCase = true)
            val memOk = when (selectedMember) {
                null -> true
                "__PERSONAL__" -> tx.tripSplitWith.isNullOrBlank()
                else -> tx.tripPaidBy.equals(selectedMember, ignoreCase = true) ||
                    tx.tripSplitWith?.split(",")?.any { it.trim().equals(selectedMember, ignoreCase = true) } == true
            }
            val dateOk = when (dateFilter) {
                TripDateFilter.ALL -> true
                TripDateFilter.TODAY -> tx.dateEpochDay == todayEpoch
                TripDateFilter.LAST_7 -> tx.dateEpochDay in (todayEpoch - 6L)..todayEpoch
                TripDateFilter.CUSTOM -> {
                    val s = customStartEpoch ?: Long.MIN_VALUE
                    val e = customEndEpoch ?: Long.MAX_VALUE
                    tx.dateEpochDay in s..e
                }
            }
            catOk && memOk && dateOk
        }
        when (sortOrder) {
            TripExpenseSort.NEWEST -> base.sortedWith(compareByDescending<TransactionDetailRow> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
            TripExpenseSort.OLDEST -> base.sortedWith(compareBy<TransactionDetailRow> { it.dateEpochDay }.thenBy { it.createdAtMillis })
            TripExpenseSort.HIGHEST -> base.sortedByDescending { com.justtrack.app.domain.moneyIn(it.tripShareMinor, it.currency, currency) }
            TripExpenseSort.LOWEST -> base.sortedBy { com.justtrack.app.domain.moneyIn(it.tripShareMinor, it.currency, currency) }
        }
    }
    val filteredTotal = filteredTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { com.justtrack.app.domain.moneyIn(it.tripShareMinor, it.currency, currency) }

    // Everyone's part too, for beside yours.
    fun inAll(rows: List<TransactionDetailRow>) = rows.filter { it.type == TransactionType.EXPENSE }.sumOf { com.justtrack.app.domain.moneyIn(it.tripBillMinor, it.currency, currency) }

    val groupedByCategory = remember(filteredTxs, selectedCategory, sortOrder) {
        if (selectedCategory != null) emptyList()
        else {
            filteredTxs
                .groupBy { tx ->
                    if (tx.type == TransactionType.INCOME) "Settlements"
                    else tx.categoryName ?: "Uncategorized"
                }
                .entries
                .map { (catName, list) ->
                    Triple(catName, list.sumOf { com.justtrack.app.domain.moneyIn(it.tripShareMinor, it.currency, currency) }, list)
                }
                .let { groups ->
                    when (sortOrder) {
                        TripExpenseSort.HIGHEST -> groups.sortedByDescending { it.second }
                        TripExpenseSort.LOWEST -> groups.sortedBy { it.second }
                        TripExpenseSort.NEWEST -> groups.sortedByDescending { it.second }
                        TripExpenseSort.OLDEST -> groups.sortedBy { it.third.minOfOrNull { tx -> tx.dateEpochDay } ?: 0L }
                    }
                }
        }
    }

    // One card per day, newest or oldest first. Sorting by amount is one list, biggest or smallest first.
    val byAmount = sortOrder == TripExpenseSort.HIGHEST || sortOrder == TripExpenseSort.LOWEST
    val dayGroups = remember(filteredTxs, sortOrder) {
        val byDay = filteredTxs.groupBy { it.dateEpochDay }
        val days = if (sortOrder == TripExpenseSort.OLDEST) byDay.keys.sorted() else byDay.keys.sortedDescending()
        days.map { day -> day to byDay.getValue(day) }
    }
    val startDay = trip.startDate?.toEpochDays()?.toLong()
    val endDay = trip.endDate?.toEpochDays()?.toLong()
    val cs = MaterialTheme.colorScheme

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 156.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "total") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        MoneyFormat.format(filteredTotal, currency, masked = privacyBlur),
                        style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${filteredTxs.size} ${if (filteredTxs.size == 1) "entry" else "entries"}" + if (hasActiveFilter) " of ${trip.transactions.size}" else "",
                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                    )
                    val all = inAll(filteredTxs)
                    Text(
                        if (all == filteredTotal) "Your share" else "Your share of ${MoneyFormat.format(all, currency, masked = privacyBlur)}",
                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                    )
                }
                FilledTonalIconButton(onClick = { showFilterDialog = true }) { Icon(Icons.Rounded.Tune, contentDescription = "Sort and filter") }
            }
        }
        item(key = "view") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                if (selectedCategory == null && !byAmount) TripGroupMode.entries.forEach { mode ->
                    FilterChip(selected = groupMode == mode, onClick = { groupMode = mode }, label = { Text(mode.label) })
                }
                @Composable
                fun Clear(label: String, onClear: () -> Unit) = FilterChip(
                    selected = true, onClick = onClear, label = { Text(label) },
                    trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp)) },
                )
                if (byAmount) Clear("${sortOrder.label} first") { sortOrder = TripExpenseSort.NEWEST }
                if (selectedCategory != null) Clear(selectedCategory) { onSelectCategory(null) }
                if (dateFilter != TripDateFilter.ALL) Clear(dateFilter.label) { dateFilter = TripDateFilter.ALL }
                if (selectedMember != null) Clear(if (selectedMember == "__PERSONAL__") "Personal only" else selectedMember) { onSelectMember(null) }
            }
        }

        when {
            filteredTxs.isEmpty() -> item(key = "none") {
                Text(
                    if (hasActiveFilter) "Nothing matches. Clear a filter to see more." else "Nothing spent yet. Tap + to add the first one.",
                    style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp),
                )
            }
            byAmount -> items(filteredTxs, key = { "a_${it.id}" }) { tx ->
                ExpenseGroup { TripExpenseRow(tx, privacyBlur, showDate = true) { onEditTransaction(tx) } }
            }
            groupMode == TripGroupMode.DAY || selectedCategory != null -> items(dayGroups, key = { "day_${it.first}" }) { (day, rows) ->
                val name = when {
                    startDay == null -> null
                    day < startDay -> "Before"
                    endDay != null && day > endDay -> "After"
                    else -> "Day ${day - startDay + 1}"
                }
                // A long day shows its first few. A search for something shows all of it.
                var all by rememberSaveable(day) { mutableStateOf(false) }
                val shown = if (all || hasActiveFilter || rows.size <= 5) rows else rows.take(4)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
                        val date = LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEE d MMM"))
                        Text(name ?: date, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text(if (name != null) date else "", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 8.dp))
                        Text(
                            MoneyFormat.format(rows.filter { it.type == TransactionType.EXPENSE }.sumOf { com.justtrack.app.domain.moneyIn(it.tripShareMinor, it.currency, currency) }, currency, masked = privacyBlur),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), maxLines = 1,
                        )
                    }
                    ExpenseGroup {
                        shown.forEach { tx -> TripExpenseRow(tx, privacyBlur) { onEditTransaction(tx) } }
                        if (rows.size > 5 && !hasActiveFilter) TextButton(onClick = { all = !all }, modifier = Modifier.fillMaxWidth()) { Text(if (all) "Show fewer" else "${rows.size - shown.size} more") }
                    }
                }
            }
            else -> items(groupedByCategory, key = { "c_${it.first}" }) { (name, total, rows) ->
                var open by remember(name) { mutableStateOf(false) }
                val first = rows.first()
                ExpenseGroup {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = if (open) "Close" else "Show expenses") { open = !open }.heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        CategoryDisc(first, 36)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val apps = remember(rows) { rows.filter { it.type == TransactionType.EXPENSE }.mapNotNull { SpendVia.of(it.via) }.distinctBy { it.key }.take(4) }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                val all = inAll(rows)
                                Text("${rows.size} ${if (rows.size == 1) "entry" else "entries"}" + if (all > total) ", ${MoneyFormat.formatCompact(all, currency, masked = privacyBlur)} in all" else "", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                if (!open) apps.forEach { ViaMark(it, 16.dp) }
                            }
                        }
                        Text(MoneyFormat.format(total, currency, masked = privacyBlur), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                        Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp).size(20.dp))
                    }
                    AnimatedVisibility(open) { Column { rows.forEach { tx -> TripExpenseRow(tx, privacyBlur, showDate = true) { onEditTransaction(tx) } } } }
                }
            }
        }
        item(key = "tag") { TextButton(onClick = onTagPastPayments) { Text("Add payments you already logged") } }
    }
}

@Composable
private fun ExpenseGroup(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) { Column { content() } }
}

@Composable
internal fun CategoryDisc(tx: TransactionDetailRow, size: Int) {
    val back = tx.type == TransactionType.INCOME
    val color = if (back) Color(0xFF2E7D32) else forWhiteText(Color(tx.categoryColorHex ?: 0xFF03A9F4L))
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.34f).dp)).background(color)) {
        Icon(if (back) Icons.Rounded.Group else CategoryIconCatalog.iconFor(tx.categoryIconKey), contentDescription = null, tint = Color.White, modifier = Modifier.size((size * 0.5f).dp))
    }
}

/** One expense, the same everywhere: what it was and what it cost you, and a second line only when other people are in it. */
@Composable
private fun TripExpenseRow(tx: TransactionDetailRow, masked: Boolean, showDate: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalTrackerColors.current
    val back = tx.type == TransactionType.INCOME
    fun short(minor: Long) = MoneyFormat.formatCompact(minor, tx.currency, masked = masked)
    val sharers = tx.tripSplitWith?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
    val payer = tx.tripPaidBy?.takeIf { it.isNotBlank() }
    val with = if (sharers.size == 1) "With ${sharers[0]}" else "With ${sharers.size} friends"
    val people = when {
        back -> if (sharers.isEmpty()) null else "Paid back by ${sharers.joinToString(", ")}"
        payer != null && tx.needsSharers -> "$payer paid ${short(tx.tripBillMinor)}. Who shared it?"
        payer != null && tx.tripOwedMinor > 0L -> "$payer paid ${short(tx.tripBillMinor)}"
        payer != null -> "$payer paid ${short(tx.tripBillMinor)} for ${TripSplitCodec.decodeShares(tx.tripSplitShares).keys.joinToString(", ").ifEmpty { "it" }}"
        sharers.isEmpty() -> null
        tx.tripOwedMinor > 0L -> "You paid ${short(tx.tripBillMinor)}, ${short(tx.tripOwedMinor)} to collect"
        tx.tripSettledMinor > 0L -> "You paid ${short(tx.tripBillMinor)}, paid back"
        else -> with
    }
    val date = if (showDate) LocalDate.ofEpochDay(tx.dateEpochDay).format(DateTimeFormatter.ofPattern("d MMM")) else null
    val line = listOfNotNull(date, people).joinToString(" · ")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        // The app it was bought on, when there is one: that says more than the category does.
        val via = if (back) null else SpendVia.of(tx.via)
        if (via != null) ViaMark(via, 32.dp) else CategoryDisc(tx, 32)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tx.description.ifBlank { tx.categoryName ?: "Expense" }, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            (if (back) "+" else "") + MoneyFormat.format(tx.tripShareMinor, tx.currency, masked = masked), modifier = Modifier.padding(start = 12.dp),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = if (back) colors.income else cs.onSurface, maxLines = 1,
        )
    }
}
