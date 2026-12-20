package com.justtrack.app.ui.ledger

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.mySpendMinor
import com.justtrack.app.ui.DayTransactionGroup
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class LedgerSortOrder(val label: String) {
    MOST_SPEND("Most Spend"),
    LEAST_SPEND("Least Spend"),
    NEWEST_DATE("Newest First"),
    OLDEST_DATE("Oldest First"),
}

private data class CategoryLedgerGroup(
    val key: String,
    val categoryId: Long?,
    val categoryName: String,
    val iconKey: String?,
    val colorHex: Long,
    val type: TransactionType,
    val totalMinor: Long,
    val transactions: List<TransactionDetailRow>,
)

@Composable
fun TransactionsLedgerList(
    transactions: List<TransactionDetailRow>,
    dayGroups: List<DayTransactionGroup>,
    allCategories: List<CategoryEntity>,
    activeFilterCategory: CategoryEntity?,
    currency: String,
    defaultByDay: Boolean = false,
    /** Current period label; with [onShiftPeriod] it adds a previous/next row above the list. */
    periodTitle: String? = null,
    canShiftPeriod: Boolean = false,
    canShiftForward: Boolean = false,
    onShiftPeriod: ((Long) -> Unit)? = null,
    onBackToChart: (() -> Unit)? = null,
    onClearCategoryFilter: () -> Unit,
    onTransactionClick: (TransactionDetailRow) -> Unit,
    onOpenCategoryInsights: (CategoryEntity) -> Unit,
    /** The "Trend & Heatmap" link, which can be turned off in Features. */
    showTrends: Boolean = true,
    modifier: Modifier = Modifier,
    /** Which side of the money is listed, or null for both. */
    mode: CategoryType? = null,
    onMode: ((CategoryType?) -> Unit)? = null,
) {
    val trackerColors = LocalTrackerColors.current
    val animationsEnabled = LocalAnimationsEnabled.current
    val privacyBlur = LocalPrivacyBlur.current
    var groupByDay by remember(defaultByDay) { mutableStateOf(defaultByDay) }
    var sortOrder by remember { mutableStateOf(LedgerSortOrder.MOST_SPEND) }
    var showSortMenu by remember { mutableStateOf(false) }
    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

    val sortedTxComparator = remember(sortOrder) {
        when (sortOrder) {
            LedgerSortOrder.MOST_SPEND -> compareByDescending<TransactionDetailRow> { it.mySpendMinor }
                .thenByDescending { it.dateEpochDay }
            LedgerSortOrder.LEAST_SPEND -> compareBy<TransactionDetailRow> { it.mySpendMinor }
                .thenByDescending { it.dateEpochDay }
            LedgerSortOrder.NEWEST_DATE -> compareByDescending<TransactionDetailRow> { it.dateEpochDay }
                .thenByDescending { it.createdAtMillis }
            LedgerSortOrder.OLDEST_DATE -> compareBy<TransactionDetailRow> { it.dateEpochDay }
                .thenBy { it.createdAtMillis }
        }
    }

    // Auto-expand if filtered to a single category
    val categoryGroups = remember(transactions, sortOrder) {
        val base = transactions
            .groupBy { tx ->
                "${tx.type.name}::${tx.categoryId ?: -1L}::${tx.categoryName ?: "Other"}"
            }
            .map { (key, list) ->
                val first = list.first()
                CategoryLedgerGroup(
                    key = key,
                    categoryId = first.categoryId,
                    categoryName = when (first.type) {
                        TransactionType.TRANSFER -> "Transfers"
                        else -> first.categoryName ?: "Uncategorized"
                    },
                    iconKey = first.categoryIconKey,
                    colorHex = first.categoryColorHex ?: 0xFF607D8BL,
                    type = first.type,
                    totalMinor = list.sumOf { it.mySpendMinor },
                    transactions = list.sortedWith(sortedTxComparator),
                )
            }
        when (sortOrder) {
            LedgerSortOrder.MOST_SPEND -> base.sortedByDescending { it.totalMinor }
            LedgerSortOrder.LEAST_SPEND -> base.sortedBy { it.totalMinor }
            LedgerSortOrder.NEWEST_DATE -> base.sortedByDescending { grp -> grp.transactions.maxOfOrNull { it.dateEpochDay } ?: 0L }
            LedgerSortOrder.OLDEST_DATE -> base.sortedBy { grp -> grp.transactions.minOfOrNull { it.dateEpochDay } ?: 0L }
        }
    }

    val sortedDayGroups = remember(dayGroups, sortOrder) {
        val base = when (sortOrder) {
            LedgerSortOrder.OLDEST_DATE -> dayGroups.sortedBy { it.date }
            else -> dayGroups.sortedByDescending { it.date }
        }
        base.map { grp ->
            grp.copy(transactions = grp.transactions.sortedWith(sortedTxComparator))
        }
    }

    Column(modifier = modifier) {
        if (onMode != null) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                val modes = listOf(CategoryType.EXPENSE to "Spent", CategoryType.INCOME to "Received", null to "Both")
                modes.forEachIndexed { i, (which, label) ->
                    SegmentedButton(
                        selected = mode == which,
                        onClick = { if (mode != which) onMode(which) },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                        icon = {},
                    ) { Text(label, maxLines = 1) }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBackToChart != null) {
                    FilterChip(
                        selected = false,
                        onClick = onBackToChart,
                        label = { Text("Chart", maxLines = 1) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Close, contentDescription = "Back to Chart", modifier = Modifier.size(15.dp))
                        },
                    )
                }
                FilterChip(
                    selected = !groupByDay,
                    onClick = { groupByDay = false },
                    label = { Text("By Category", maxLines = 1) },
                )
                FilterChip(
                    selected = groupByDay,
                    onClick = { groupByDay = true },
                    label = { Text("By Day", maxLines = 1) },
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (activeFilterCategory != null) {
                    FilterChip(
                        selected = true,
                        onClick = onClearCategoryFilter,
                        label = { Text(activeFilterCategory.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingIcon = {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        },
                    )
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort transactions",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                    ) {
                        LedgerSortOrder.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                trailingIcon = {
                                    if (sortOrder == option) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                onClick = {
                                    sortOrder = option
                                    showSortMenu = false
                                },
                            )
                        }
                    }
                }
            }
        }

        if (periodTitle != null && onShiftPeriod != null && canShiftPeriod) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            ) {
                IconButton(onClick = { onShiftPeriod(-1L) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous period")
                }
                Text(
                    text = periodTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onShiftPeriod(1L) }, enabled = canShiftForward) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next period")
                }
            }
        }

        if (transactions.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
            ) {
                Text(
                    text = "No records in this period.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (!groupByDay) {
            // Clean Expandable Category Rows
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(categoryGroups, key = { it.key }) { group ->
                    // Tapping an app logo shows only what went through it; tapping again shows everything.
                    var onlyApp by remember(group.categoryId, group.transactions) { mutableStateOf<String?>(null) }
                    val shownTxs = onlyApp?.let { key -> group.transactions.filter { it.via == key } } ?: group.transactions
                    val isExpanded = (activeFilterCategory != null && activeFilterCategory.id == group.categoryId) ||
                        (expandedCategories[group.key] == true)
                    val catColor = Color(group.colorHex)
                    val amountColor = when (group.type) {
                        TransactionType.INCOME -> trackerColors.income
                        TransactionType.EXPENSE -> trackerColors.expense
                        TransactionType.TRANSFER -> trackerColors.transfer
                    }
                    val matchingCategory = group.categoryId?.let { id ->
                        allCategories.firstOrNull { it.id == id }
                    }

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
                                    .clickable {
                                        expandedCategories[group.key] = !isExpanded
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(catColor.copy(alpha = 0.18f)),
                                ) {
                                    Icon(
                                        imageVector = if (group.type == TransactionType.TRANSFER) {
                                            Icons.Rounded.SwapHoriz
                                        } else {
                                            CategoryIconCatalog.iconFor(group.iconKey)
                                        },
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = group.categoryName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${group.transactions.size} ${if (group.transactions.size == 1) "entry" else "entries"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = MoneyFormat.format(group.totalMinor, currency, masked = privacyBlur),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = amountColor,
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (animationsEnabled) {
                                AnimatedVisibility(visible = isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                    ) {
                                        if (matchingCategory != null) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                // What went through each app (Swiggy, Zomato...), beside the trend link.
                                                com.justtrack.app.ui.components.ViaPills(group.transactions, currency, privacyBlur, Modifier.weight(1f), picked = onlyApp, onPick = { onlyApp = it })
                                                if (showTrends) TextButton(
                                                    onClick = { onOpenCategoryInsights(matchingCategory) },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.BarChart,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Trend & Heatmap", style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                        shownTxs.forEachIndexed { idx, tx ->
                                            val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { onTransactionClick(tx) }
                                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = tx.description.ifBlank { tx.accountName },
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    com.justtrack.app.ui.returns.OrderTag(tx.id)
                                                    Text(
                                                        text = "${d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))} • ${tx.accountName}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                com.justtrack.app.ui.components.SpendVia.of(tx.via)?.let { via ->
                                                    com.justtrack.app.ui.components.ViaMark(via, 20.dp)
                                                    Spacer(Modifier.width(6.dp))
                                                }
                                                Text(
                                                    text = MoneyFormat.format(tx.mySpendMinor, tx.currency, masked = privacyBlur),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = amountColor,
                                                )
                                            }
                                            if (idx < shownTxs.lastIndex) {
                                                HorizontalDivider(
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                ) {
                                    if (matchingCategory != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            // What went through each app (Swiggy, Zomato...), beside the trend link.
                                            com.justtrack.app.ui.components.ViaPills(group.transactions, currency, privacyBlur, Modifier.weight(1f), picked = onlyApp, onPick = { onlyApp = it })
                                            if (showTrends) TextButton(
                                                onClick = { onOpenCategoryInsights(matchingCategory) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.BarChart,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("Trend & Heatmap", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    shownTxs.forEachIndexed { idx, tx ->
                                        val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onTransactionClick(tx) }
                                                .padding(horizontal = 6.dp, vertical = 8.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = tx.description.ifBlank { tx.accountName },
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                com.justtrack.app.ui.returns.OrderTag(tx.id)
                                                Text(
                                                    text = "${d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))} • ${tx.accountName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            com.justtrack.app.ui.components.SpendVia.of(tx.via)?.let { via ->
                                                com.justtrack.app.ui.components.ViaMark(via, 20.dp)
                                                Spacer(Modifier.width(6.dp))
                                            }
                                            Text(
                                                text = MoneyFormat.format(tx.mySpendMinor, tx.currency, masked = privacyBlur),
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = amountColor,
                                            )
                                        }
                                        if (idx < shownTxs.lastIndex) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Day-by-Day Chronological View
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                sortedDayGroups.forEach { group ->
                    item(key = "header_${group.date}") {
                        DayGroupHeader(
                            date = group.date,
                            netMinor = group.netMinor,
                            currency = currency,
                        )
                    }
                    items(group.transactions, key = { it.id }) { tx ->
                        TransactionRowCard(
                            tx = tx,
                            incomeColor = trackerColors.income,
                            expenseColor = trackerColors.expense,
                            transferColor = trackerColors.transfer,
                            onClick = { onTransactionClick(tx) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayGroupHeader(
    date: LocalDate,
    netMinor: Long,
    currency: String,
) {
    val today = LocalDate.now()
    val label = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy"))
    }
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current

    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = MoneyFormat.format(kotlin.math.abs(netMinor), currency, masked = privacyBlur),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (netMinor >= 0L) trackerColors.income else trackerColors.expense,
        )
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionDetailRow,
    incomeColor: Color,
    expenseColor: Color,
    transferColor: Color,
    onClick: () -> Unit,
) {
    val privacyBlur = LocalPrivacyBlur.current
    val catColor = tx.categoryColorHex?.let { Color(it) } ?: transferColor
    val amountColor = when (tx.type) {
        TransactionType.INCOME -> incomeColor
        TransactionType.EXPENSE -> expenseColor
        TransactionType.TRANSFER -> transferColor
    }
    val formattedAmount = MoneyFormat.format(tx.mySpendMinor, tx.currency, masked = privacyBlur)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.16f)),
            ) {
                Icon(
                    imageVector = if (tx.type == TransactionType.TRANSFER) {
                        Icons.Rounded.SwapHoriz
                    } else {
                        CategoryIconCatalog.iconFor(tx.categoryIconKey)
                    },
                    contentDescription = null,
                    tint = catColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                val title = when (tx.type) {
                    TransactionType.TRANSFER -> "${tx.accountName} → ${tx.transferAccountName ?: tx.description.ifBlank { "card" }}"
                    else -> tx.categoryName ?: "Uncategorized"
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                com.justtrack.app.ui.returns.OrderTag(tx.id)
                val payer = tx.tripPaidBy?.takeIf { it.isNotBlank() }
                val tripInfo = tx.tripTag?.takeIf { it.isNotBlank() }?.let { tag ->
                    val splitPart = tx.tripSplitWith?.takeIf { it.isNotBlank() && payer == null }?.let { " • For $it" }.orEmpty()
                    "Trip: $tag$splitPart"
                }
                val paidInfo = payer?.takeIf { tx.amountMinor != tx.mySpendMinor }
                    ?.let { "$it paid ${MoneyFormat.formatCompact(tx.amountMinor, tx.currency, masked = privacyBlur)}" }
                // A metro ride shows its route instead of just "Metro".
                // Its note already names the route once saved ("Metro · A → B · with Ravi"): show that as it is.
                val ride = com.justtrack.app.ui.metro.metroRideLabel(tx.fromStop, tx.toStop)
                    ?.takeUnless { tx.description.startsWith("Metro · ") }
                val subtitle = listOfNotNull(
                    ride ?: tx.description.takeIf { it.isNotBlank() },
                    paidInfo,
                    tripInfo,
                ).joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            // The app it went through (Swiggy, Rapido...), beside what it cost.
            com.justtrack.app.ui.components.SpendVia.of(tx.via)?.let { via ->
                com.justtrack.app.ui.components.ViaMark(via, 20.dp)
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = formattedAmount,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = amountColor,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchSheet(
    query: String,
    results: List<TransactionDetailRow>,
    currency: String,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onTransactionClick: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val privacyBlur = LocalPrivacyBlur.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val matchedSpent = results.filter { it.type == TransactionType.EXPENSE }.sumOf { it.mySpendMinor }
    val matchedIncome = results.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = "Search All Transactions",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(bottom = 8.dp),
            )
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Item, place, category, or amount...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            val expenseMatches = remember(results) { results.filter { it.type == TransactionType.EXPENSE } }
            val topFrequentNotes = remember(results, query) {
                if (query.isNotBlank()) emptyList()
                else results.asSequence()
                    .filter { it.type == TransactionType.EXPENSE && it.description.isNotBlank() }
                    .groupingBy { it.description.trim() }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .take(5)
                    .map { it.key }
            }
            if (topFrequentNotes.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                ) {
                    topFrequentNotes.forEach { note ->
                        FilterChip(
                            selected = false,
                            onClick = { onQueryChange(note) },
                            label = { Text(note, maxLines = 1) },
                        )
                    }
                }
            }
            if (query.isNotBlank() && expenseMatches.isNotEmpty()) {
                val avgSpent = matchedSpent / expenseMatches.size
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "${expenseMatches.size} ${if (expenseMatches.size == 1) "order" else "orders"}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = "Total ${MoneyFormat.format(matchedSpent, currency, masked = privacyBlur)} • Avg ${MoneyFormat.format(avgSpent, currency, masked = privacyBlur)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = trackerColors.expense,
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp, horizontal = 4.dp),
            ) {
                Text(
                    text = if (query.isBlank()) "Recent ${results.size} records" else "${results.size} matches",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (matchedSpent > 0L) {
                        Text(
                            text = "Spent ${MoneyFormat.format(matchedSpent, currency, masked = privacyBlur)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = trackerColors.expense,
                        )
                    }
                    if (matchedIncome > 0L) {
                        Text(
                            text = "Received ${MoneyFormat.format(matchedIncome, currency, masked = privacyBlur)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = trackerColors.income,
                        )
                    }
                }
            }

            if (results.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                ) {
                    Text(
                        text = "No matching records found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                ) {
                    items(results, key = { it.id }) { tx ->
                        val d = LocalDate.ofEpochDay(tx.dateEpochDay)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = d.format(DateTimeFormatter.ofPattern("dd MMM yyyy")),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                            TransactionRowCard(
                                tx = tx,
                                incomeColor = trackerColors.income,
                                expenseColor = trackerColors.expense,
                                transferColor = trackerColors.transfer,
                                onClick = {
                                    onDismiss()
                                    onTransactionClick(tx)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
