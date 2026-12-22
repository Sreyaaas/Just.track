package com.justtrack.app.ui.history

import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.height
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
import com.justtrack.app.data.local.InvestmentMoveEntity
import com.justtrack.app.domain.AccountLedger
import com.justtrack.app.domain.AccountLedger.Kind.IN
import com.justtrack.app.domain.AccountLedger.Kind.INVESTED
import com.justtrack.app.domain.AccountLedger.Kind.MOVED
import com.justtrack.app.domain.AccountLedger.Kind.OUT
import com.justtrack.app.domain.AccountLedger.Kind.PAYBACK
import com.justtrack.app.domain.MoneyFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.Instant
import java.time.format.DateTimeFormatter

private enum class Range(val label: String) {
    TODAY("Today"), WEEK("This week"), MONTH("This month"), PICK_MONTH("Pick month"), DAY("Pick day"),
    M3("3 months"), M6("6 months"), YEAR("1 year"), ALL("All time"), CUSTOM("Custom"),
}

private enum class Kind(val label: String) { ALL("All"), IN("In"), OUT("Out"), MOVED("Moved") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountHistoryScreen(
    accounts: List<AccountBalanceRow>,
    transactions: List<TransactionDetailRow>,
    moves: List<InvestmentMoveEntity>,
    investmentNames: Map<Long, String>,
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
    // The same rules as the balance itself, so the last line always lands on what Accounts shows.
    val mine = remember(accounts, transactions, moves, id) { AccountLedger.lines(id, accounts, transactions, moves) }
    val start = account?.initialBalanceMinor ?: 0L
    // Running balance after each line, from the account's opening balance.
    val after = remember(mine, start) {
        var bal = start
        mine.associate { line -> bal += line.amountMinor; line.key to bal }
    }
    val now = today.toEpochDay()
    val inRange = mine.filter { it.dateEpochDay in from.toEpochDay()..to.toEpochDay() }
    // Entries dated ahead are listed, but like everywhere else they don't count until their day.
    val counted = inRange.filter { it.dateEpochDay <= now }
    val opening = mine.lastOrNull { it.dateEpochDay < minOf(from.toEpochDay(), now + 1) }?.let { after[it.key] } ?: start
    val closing = counted.lastOrNull()?.let { after[it.key] } ?: opening
    val moneyIn = counted.filter { it.kind == IN || it.kind == PAYBACK }.sumOf { it.amountMinor }
    val spent = -counted.filter { it.kind == OUT }.sumOf { it.amountMinor }
    val shifted = counted.filter { it.kind == MOVED || it.kind == INVESTED }
    val movedIn = shifted.sumOf { it.amountMinor.coerceAtLeast(0L) }
    val movedOut = shifted.sumOf { (-it.amountMinor).coerceAtLeast(0L) }
    val categories = inRange.mapNotNull { it.entry?.categoryName }.distinct().sorted()

    fun titleOf(line: AccountLedger.Line): String {
        val tx = line.entry ?: return (investmentNames[line.investmentId] ?: "Investment").let { if (line.amountMinor < 0) "Into $it" else "Out of $it" }
        val said = tx.description.ifBlank { tx.categoryName ?: tx.type.name.lowercase() }
        return when (line.kind) {
            MOVED -> when {
                AccountLedger.isCardTopUp(tx) -> tx.description.ifBlank { "Card top-up" }
                line.amountMinor < 0 -> tx.transferAccountName?.let { "To $it" } ?: tx.description.ifBlank { "Transfer" }
                else -> "From ${tx.accountName}"
            }
            PAYBACK -> "Paid back for $said"
            else -> said
        }
    }

    val shown = inRange.filter { line ->
        val k = when (kind) {
            Kind.ALL -> true
            Kind.IN -> line.kind == IN || line.kind == PAYBACK
            Kind.OUT -> line.kind == OUT
            Kind.MOVED -> line.kind == MOVED || line.kind == INVESTED
        }
        val q = query.trim()
        val amount = kotlin.math.abs(line.amountMinor)
        val matches = q.isEmpty() || titleOf(line).contains(q, true) || line.entry?.description?.contains(q, true) == true ||
            line.entry?.categoryName?.contains(q, true) == true || line.entry?.via?.contains(q, true) == true ||
            MoneyFormat.format(amount, account?.currency ?: "INR").contains(q) || (amount / 100).toString().contains(q)
        k && matches && (category == null || line.entry?.categoryName == category)
    }.reversed()
    val days = shown.groupBy { it.dateEpochDay }
    val cur = account?.currency ?: "INR"
    fun money(m: Long, plus: Boolean = false) = MoneyFormat.format(m, cur, showPlus = plus)

    // Balance at the end of each day in the range, for the chart.
    val curve = run {
        val byDay = counted.groupBy { it.dateEpochDay }.mapValues { (_, r) -> after[r.last().key] ?: 0L }
        val last = minOf(to.toEpochDay(), LocalDate.now().toEpochDay()).coerceAtLeast(from.toEpochDay())
        val first = if (range == Range.ALL) (mine.firstOrNull()?.dateEpochDay ?: last) else from.toEpochDay()
        var bal = opening
        val pts = ArrayList<Long>()
        val step = ((last - first) / 180).coerceAtLeast(1)
        var d = first
        while (d <= last) { for (x in d until minOf(d + step, last + 1)) byDay[x]?.let { bal = it }; pts += bal; d += step }
        pts
    }
    val outs = counted.filter { it.kind == OUT }
    val byCat = outs.groupBy { it.entry?.categoryName ?: "Other" }.mapValues { (_, r) -> -r.sumOf { it.amountMinor } }.entries.sortedByDescending { it.value }.take(5)
    val biggest = outs.minByOrNull { it.amountMinor }
    val dayCount = (minOf(to.toEpochDay(), LocalDate.now().toEpochDay()) - maxOf(from.toEpochDay(), mine.firstOrNull()?.dateEpochDay ?: from.toEpochDay()) + 1).coerceAtLeast(1)
    val context = androidx.compose.ui.platform.LocalContext.current
    val fmt = DateTimeFormatter.ofPattern("d MMM yyyy")

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Account history") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            actions = {
                IconButton(onClick = {
                    val text = buildString {
                        appendLine("${account?.name} · ${from.format(fmt)} to ${minOf(to, LocalDate.now()).format(fmt)}")
                        appendLine("Opening ${money(opening)} · Closing ${money(closing)}")
                        appendLine("Came in ${money(moneyIn)} · Spent ${money(spent)} · Moved in ${money(movedIn)} · Moved out ${money(movedOut)}")
                        appendLine()
                        shown.reversed().forEach { line ->
                            val sign = if (line.amountMinor >= 0) "+" else "−"
                            appendLine("${LocalDate.ofEpochDay(line.dateEpochDay).format(fmt)}  $sign${money(kotlin.math.abs(line.amountMinor))}  ${line.entry?.categoryName.orEmpty()}  ${titleOf(line)}".trimEnd())
                        }
                    }
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
                    runCatching { context.startActivity(android.content.Intent.createChooser(send, "Share statement")) }
                }) { Icon(Icons.Rounded.Share, "Share statement") }
            },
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
                        if (curve.size >= 2) BalanceChart(curve, Modifier.fillMaxWidth().height(90.dp).padding(vertical = 6.dp))
                        Text("Spent is what left this account, so a bill you paid for friends counts in full until they pay back. Moved is between your own accounts, cards and investments.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (byCat.isNotEmpty()) item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Where it went", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        val top = byCat.first().value.coerceAtLeast(1)
                        byCat.forEach { (name, amt) ->
                            Column(Modifier.fillMaxWidth().clickable { category = if (category == name) null else name }) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = if (category == name) FontWeight.Bold else null)
                                    Text("${money(amt)} · ${if (spent > 0) amt * 100 / spent else 0}%", style = MaterialTheme.typography.labelMedium)
                                }
                                LinearProgressIndicator(progress = { amt.toFloat() / top }, modifier = Modifier.fillMaxWidth().height(6.dp).padding(top = 2.dp))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Stat("Per day", money(spent / dayCount)); Stat("Entries", inRange.size.toString()); Stat("Biggest", biggest?.let { money(-it.amountMinor) } ?: "—")
                        }
                        biggest?.let { b -> Text("Biggest: ${titleOf(b)} on ${LocalDate.ofEpochDay(b.dateEpochDay).format(fmt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
            item {
                com.justtrack.app.ui.components.SlimSearch(query, { query = it }, "Search notes, amounts, apps", Modifier.padding(horizontal = 16.dp))
                LazyRow(contentPadding = PaddingValues(16.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Kind.entries) { k -> FilterChip(selected = k == kind, onClick = { kind = k }, label = { Text(k.label) }) }
                    items(categories) { c -> FilterChip(selected = c == category, onClick = { category = if (category == c) null else c }, label = { Text(c) }) }
                }
            }
            if (days.isEmpty()) item { Text("Nothing here for these dates.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            days.forEach { (day, rows) ->
                item(key = "d$day") {
                    val dIn = rows.sumOf { it.amountMinor.coerceAtLeast(0L) }
                    val dOut = rows.sumOf { (-it.amountMinor).coerceAtLeast(0L) }
                    Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp, 16.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy")), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        if (dIn > 0) Text("+${money(dIn)}  ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (dOut > 0) Text("−${money(dOut)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                    }
                }
                items(rows, key = { it.key }) { line ->
                    val tx = line.entry
                    val e = line.amountMinor
                    val sub = listOfNotNull(
                        "Not yet".takeIf { day > now },
                        tx?.categoryName.takeIf { line.kind != MOVED && tx?.description?.isNotBlank() == true },
                        tx?.via, tx?.tripTag?.takeIf { it.isNotBlank() },
                        Instant.ofEpochMilli(line.createdAtMillis).atZone(ZoneId.systemDefault()).toLocalTime().format(DateTimeFormatter.ofPattern("h:mm a")),
                    ).joinToString(" · ")
                    ListItem(
                        modifier = if (tx != null) Modifier.clickable { onOpen(tx) } else Modifier,
                        headlineContent = { Text(titleOf(line), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    money(e, true),
                                    color = when { line.kind == MOVED || line.kind == INVESTED -> MaterialTheme.colorScheme.tertiary; e >= 0 -> MaterialTheme.colorScheme.primary; else -> MaterialTheme.colorScheme.error },
                                    fontWeight = FontWeight.Medium,
                                )
                                Text("Bal ${money(after[line.key] ?: 0L)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

/** The balance over the chosen dates: a line, filled below, with zero marked when it crosses. */
@Composable
private fun BalanceChart(points: List<Long>, modifier: Modifier) {
    val line = MaterialTheme.colorScheme.primary
    val zero = MaterialTheme.colorScheme.outlineVariant
    androidx.compose.foundation.Canvas(modifier) {
        val lo = minOf(points.min(), 0L).toFloat(); val hi = maxOf(points.max(), 0L).toFloat()
        val span = (hi - lo).takeIf { it > 0f } ?: 1f
        fun y(v: Long) = size.height - (v - lo) / span * size.height
        val dx = size.width / (points.size - 1)
        val path = androidx.compose.ui.graphics.Path().apply { points.forEachIndexed { i, v -> if (i == 0) moveTo(0f, y(v)) else lineTo(i * dx, y(v)) } }
        val fill = androidx.compose.ui.graphics.Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
        drawPath(fill, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(line.copy(alpha = 0.25f), line.copy(alpha = 0f))))
        if (lo < 0f) drawLine(zero, androidx.compose.ui.geometry.Offset(0f, y(0)), androidx.compose.ui.geometry.Offset(size.width, y(0)), 2f)
        drawPath(path, line, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
}
