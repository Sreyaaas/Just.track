package com.justtrack.app.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.mySpendMinor
import java.time.LocalDate
import java.time.ZoneId
import java.time.Instant
import java.time.format.DateTimeFormatter

private enum class Range(val label: String) {
    TODAY("Today"), WEEK("This week"), MONTH("This month"), PICK_MONTH("Pick month"), DAY("Pick day"),
    M3("3 months"), M6("6 months"), YEAR("1 year"), ALL("All time"), CUSTOM("Custom"),
}

private enum class Kind(val label: String) { ALL("All"), IN("In"), OUT("Out"), MOVED("Moved") }

/** How an entry changes [accountId]'s balance. Spends count only your share when a friend paid. */
private fun effect(tx: TransactionDetailRow, accountId: Long): Long = when (tx.type) {
    TransactionType.INCOME -> if (tx.accountId == accountId) tx.amountMinor else 0L
    TransactionType.EXPENSE -> if (tx.accountId == accountId) -tx.amountMinor else 0L
    TransactionType.TRANSFER -> when (accountId) {
        tx.accountId -> -tx.amountMinor
        tx.transferAccountId -> tx.amountMinor
        else -> 0L
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountHistoryScreen(
    accounts: List<AccountBalanceRow>,
    transactions: List<TransactionDetailRow>,
    startAccountId: Long?,
    onBack: () -> Unit,
    onOpen: (TransactionDetailRow) -> Unit,
) {
    var accountId by remember { mutableStateOf(startAccountId ?: accounts.firstOrNull()?.accountId) }
    val account = accounts.firstOrNull { it.accountId == accountId }
    var range by remember { mutableStateOf(Range.MONTH) }
    var kind by remember { mutableStateOf(Kind.ALL) }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    var pickedMonth by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var pickedDay by remember { mutableStateOf(LocalDate.now()) }
    var customFrom by remember { mutableStateOf(LocalDate.now().minusMonths(1)) }
    var customTo by remember { mutableStateOf(LocalDate.now()) }
    var picking by remember { mutableStateOf<String?>(null) }

    val today = LocalDate.now()
    val (from, to) = when (range) {
        Range.TODAY -> today to today
        Range.WEEK -> today.minusDays((today.dayOfWeek.value - 1).toLong()) to today
        Range.MONTH -> today.withDayOfMonth(1) to today
        Range.PICK_MONTH -> pickedMonth to pickedMonth.plusMonths(1).minusDays(1)
        Range.DAY -> pickedDay to pickedDay
        Range.M3 -> today.minusMonths(3) to today
        Range.M6 -> today.minusMonths(6) to today
        Range.YEAR -> today.minusYears(1) to today
        Range.ALL -> LocalDate.of(1970, 1, 1) to today.plusYears(50)
        Range.CUSTOM -> customFrom to customTo
    }

    val id = accountId ?: return
    val mine = remember(transactions, id) {
        transactions.filter { it.accountId == id || it.transferAccountId == id }
            .sortedWith(compareBy<TransactionDetailRow> { it.dateEpochDay }.thenBy { it.createdAtMillis })
    }
    // Running balance after each entry, from the account's opening balance.
    val after = remember(mine, account) {
        var bal = account?.initialBalanceMinor ?: 0L
        mine.associate { tx -> bal += effect(tx, id); tx.id to bal }
    }
    val inRange = mine.filter { it.dateEpochDay in from.toEpochDay()..to.toEpochDay() }
    val opening = mine.lastOrNull { it.dateEpochDay < from.toEpochDay() }?.let { after[it.id] } ?: (account?.initialBalanceMinor ?: 0L)
    val closing = inRange.lastOrNull()?.let { after[it.id] } ?: opening
    val moneyIn = inRange.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
    val spent = inRange.filter { it.type == TransactionType.EXPENSE }.sumOf { it.mySpendMinor }
    val movedIn = inRange.filter { it.type == TransactionType.TRANSFER && it.transferAccountId == id }.sumOf { it.amountMinor }
    val movedOut = inRange.filter { it.type == TransactionType.TRANSFER && it.accountId == id }.sumOf { it.amountMinor }
    val categories = inRange.mapNotNull { it.categoryName }.distinct().sorted()

    val shown = inRange.filter { tx ->
        val k = when (kind) {
            Kind.ALL -> true
            Kind.IN -> tx.type == TransactionType.INCOME
            Kind.OUT -> tx.type == TransactionType.EXPENSE
            Kind.MOVED -> tx.type == TransactionType.TRANSFER
        }
        val q = query.trim()
        val matches = q.isEmpty() || tx.description.contains(q, true) || (tx.categoryName?.contains(q, true) == true) ||
            (tx.via?.contains(q, true) == true) || MoneyFormat.format(tx.amountMinor, tx.currency).contains(q) ||
            (tx.amountMinor / 100).toString().contains(q)
        k && matches && (category == null || tx.categoryName == category)
    }.reversed()
    val days = shown.groupBy { it.dateEpochDay }
    val cur = account?.currency ?: "INR"
    fun money(m: Long, plus: Boolean = false) = MoneyFormat.format(m, cur, showPlus = plus)

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Account history") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
        )
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(accounts, key = { it.accountId }) { a ->
                        FilterChip(selected = a.accountId == id, onClick = { accountId = a.accountId }, label = { Text(a.name) })
                    }
                }
            }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Range.entries) { r ->
                        FilterChip(
                            selected = r == range,
                            onClick = {
                                range = r
                                picking = when (r) { Range.PICK_MONTH -> "month"; Range.DAY -> "day"; Range.CUSTOM -> "from"; else -> null }
                            },
                            label = {
                                Text(
                                    when {
                                        r == Range.PICK_MONTH && range == r -> pickedMonth.format(DateTimeFormatter.ofPattern("MMM yyyy"))
                                        r == Range.DAY && range == r -> pickedDay.format(DateTimeFormatter.ofPattern("d MMM yyyy"))
                                        r == Range.CUSTOM && range == r -> "${customFrom.format(DateTimeFormatter.ofPattern("d MMM"))} – ${customTo.format(DateTimeFormatter.ofPattern("d MMM yy"))}"
                                        else -> r.label
                                    },
                                )
                            },
                        )
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth().padding(16.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(account?.name.orEmpty(), style = MaterialTheme.typography.titleMedium)
                        val isCard = account?.cardId != null || closing < 0L
                        Text(
                            if (isCard && closing < 0L) "Outstanding ${money(-closing)}" else "Balance ${money(closing)}",
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Stat("Came in", money(moneyIn)); Stat("Spent", money(spent)); Stat("Net", money(moneyIn + movedIn - spent - movedOut, true))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Stat("Moved in", money(movedIn)); Stat("Moved out", money(movedOut)); Stat("Opening", money(opening))
                        }
                        Text("Moved = between your own accounts, like paying a card. Not counted as spend.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null) }, placeholder = { Text("Search notes, amounts, apps") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
                LazyRow(contentPadding = PaddingValues(16.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Kind.entries) { k -> FilterChip(selected = k == kind, onClick = { kind = k }, label = { Text(k.label) }) }
                    items(categories) { c -> FilterChip(selected = c == category, onClick = { category = if (category == c) null else c }, label = { Text(c) }) }
                }
            }
            if (days.isEmpty()) item { Text("Nothing here for these dates.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            days.forEach { (day, rows) ->
                item(key = "d$day") {
                    val dIn = rows.sumOf { effect(it, id).coerceAtLeast(0L) }
                    val dOut = rows.sumOf { (-effect(it, id)).coerceAtLeast(0L) }
                    Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp, 16.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy")), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        if (dIn > 0) Text("+${money(dIn)}  ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (dOut > 0) Text("−${money(dOut)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                    }
                }
                items(rows, key = { it.id }) { tx ->
                    val e = effect(tx, id)
                    val title = when (tx.type) {
                        TransactionType.TRANSFER -> if (tx.accountId == id) "To ${tx.transferAccountName}" else "From ${tx.accountName}"
                        else -> tx.description.ifBlank { tx.categoryName ?: tx.type.name.lowercase() }
                    }
                    val sub = listOfNotNull(
                        tx.categoryName.takeIf { tx.type != TransactionType.TRANSFER && tx.description.isNotBlank() },
                        tx.via, tx.tripTag?.takeIf { it.isNotBlank() },
                        Instant.ofEpochMilli(tx.createdAtMillis).atZone(ZoneId.systemDefault()).toLocalTime().format(DateTimeFormatter.ofPattern("h:mm a")),
                    ).joinToString(" · ")
                    ListItem(
                        modifier = Modifier.clickable { onOpen(tx) },
                        headlineContent = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    money(e, true),
                                    color = when { tx.type == TransactionType.TRANSFER -> MaterialTheme.colorScheme.tertiary; e >= 0 -> MaterialTheme.colorScheme.primary; else -> MaterialTheme.colorScheme.error },
                                    fontWeight = FontWeight.Medium,
                                )
                                Text("Bal ${money(after[tx.id] ?: 0L)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                    )
                }
            }
        }
    }

    when (picking) {
        "month", "day", "from", "to" -> {
            val start = when (picking) { "month" -> pickedMonth; "day" -> pickedDay; "from" -> customFrom; else -> customTo }
            val state = rememberDatePickerState(initialSelectedDateMillis = start.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli())
            DatePickerDialog(
                onDismissRequest = { picking = null },
                confirmButton = {
                    TextButton(onClick = {
                        val d = state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneId.of("UTC")).toLocalDate() } ?: start
                        picking = when (picking) {
                            "month" -> { pickedMonth = d.withDayOfMonth(1); null }
                            "day" -> { pickedDay = d; null }
                            "from" -> { customFrom = d; if (customTo < d) customTo = d; "to" }
                            else -> { customTo = maxOf(d, customFrom); null }
                        }
                    }) { Text(if (picking == "from") "Next: end date" else "OK") }
                },
                dismissButton = { TextButton(onClick = { picking = null }) { Text("Cancel") } },
            ) {
                DatePicker(state, title = { Text(when (picking) { "month" -> "Any day in the month"; "from" -> "From"; "to" -> "To"; else -> "Day" }, Modifier.padding(16.dp)) })
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
