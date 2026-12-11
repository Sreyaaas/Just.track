package com.justtrack.app.ui.investments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.local.InvestmentMoveEntity
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.sections.AmountDialog
import com.justtrack.app.ui.sections.Choices
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.EmptyNote
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.SectionPage
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.LocalDate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ChevronLeft
import kotlin.math.abs

private val InvestmentKind.icon: ImageVector
    get() = when (this) {
        InvestmentKind.MUTUAL_FUND -> Icons.Rounded.Savings
        InvestmentKind.STOCK -> Icons.Rounded.ShowChart
        InvestmentKind.OTHER -> Icons.AutoMirrored.Rounded.TrendingUp
    }

/** More can come out than went in after a gain, and then there's nothing of yours left in it. */
private val InvestmentEntity.putInMinor: Long get() = investedMinor.coerceAtLeast(0L)

private enum class Way { IN, OUT }

@Composable
fun InvestmentsScreen(
    investments: List<InvestmentEntity>,
    moves: List<InvestmentMoveEntity>,
    accounts: List<AccountBalanceRow>,
    currency: String,
    onBack: () -> Unit,
    /** The investment, and the account a new one was paid from. */
    onSave: (InvestmentEntity, Long?) -> Unit,
    /** The investment, how much (below zero to take out), the account and the day. */
    onMove: (InvestmentEntity, Long, Long?, Long) -> Unit,
    onUndoMove: (InvestmentMoveEntity) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val masked = LocalPrivacyBlur.current
    var openId by remember { mutableStateOf<Long?>(null) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<InvestmentEntity?>(null) }
    var moving by remember { mutableStateOf<Pair<Long, Way>?>(null) }
    // A credit card is money you owe, so it can't be where an investment comes from.
    val banks = accounts.filter { it.cardId == null }

    val mine = investments.filter { it.currency == currency }
    val ids = mine.map { it.id }.toSet()
    // Ones from before the app asked about accounts have no moves, so their own date says when.
    val moved = moves.map { it.investmentId }.toSet()
    val byId = mine.associateBy { it.id }
    // Each time money went in: when, into what, how much.
    val putIns = moves.filter { it.investmentId in ids && it.amountMinor > 0L }.map { PutIn(it.dateEpochDay, byId.getValue(it.investmentId), it.amountMinor) } +
        mine.filter { it.id !in moved && it.putInMinor > 0L }.map { PutIn(it.dateEpochDay, it, it.putInMinor) }

    SectionPage("Investments", onBack, "Add", { adding = true }) {
        if (investments.isEmpty()) {
            item { EmptyNote(Icons.Rounded.Savings, "Nothing invested yet", "Add a fund or a stock and pick the account you paid from. It leaves that account but isn't counted as spending.") }
        } else {
            item { MonthView(putIns, currency, masked, onOpen = { openId = it }) }
        }
    }

    if (adding) Editor(null, banks, currency, { adding = false }, { item, from -> onSave(item, from); adding = false }, null)
    editing?.let { item ->
        Editor(item, banks, item.currency, { editing = null }, { changed, _ -> onSave(changed, null); editing = null }, { onDelete(item.id); editing = null; openId = null })
    }
    if (editing == null) {
        investments.firstOrNull { it.id == openId }?.let { item ->
            Details(
                item, moves.filter { it.investmentId == item.id }, accounts,
                onDismiss = { openId = null },
                onEdit = { editing = item },
                onMove = { moving = item.id to it },
                onUndoMove = onUndoMove,
            )
        }
    }
    moving?.let { (id, way) ->
        investments.firstOrNull { it.id == id }?.let { item ->
            MoveDialog(item, way, banks, { moving = null }) { amount, account, day -> onMove(item, if (way == Way.IN) amount else -amount, account, day); moving = null }
        }
    }
}

@Composable
private fun Total(items: List<InvestmentEntity>, thisMonth: Long, currency: String, masked: Boolean) {
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    val worth = items.sumOf { it.putInMinor }
    val shades = listOf(MaterialTheme.colorScheme.primary, LocalTrackerColors.current.transfer, MaterialTheme.colorScheme.tertiary)
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text("Put in so far", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(money(worth), style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1)
            val kinds = InvestmentKind.entries.map { kind -> kind to items.filter { it.kind == kind }.sumOf { it.putInMinor } }.filter { it.second > 0L }
            if (kinds.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 16.dp).fillMaxWidth().height(10.dp).clip(CircleShape)) {
                    kinds.forEach { (kind, value) -> Box(Modifier.weight(value.toFloat()).height(10.dp).background(shades[kind.ordinal])) }
                }
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    kinds.forEach { (kind, value) -> Share(kind.label, money(value), shades[kind.ordinal]) }
                }
            }
            if (thisMonth > 0L) Text("${money(thisMonth)} put in this month · ${items.size} investments", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

private class PutIn(val epochDay: Long, val item: InvestmentEntity, val amountMinor: Long) {
    val month: LocalDate get() = LocalDate.ofEpochDay(epochDay).withDayOfMonth(1)
}

/** Only the month picked with the arrows: how much went in, split by kind, and into what. */
@Composable
private fun MonthView(putIns: List<PutIn>, currency: String, masked: Boolean, onOpen: (Long) -> Unit) {
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    val now = LocalDate.now().withDayOfMonth(1)
    val first = remember(putIns) { putIns.minOfOrNull { it.month } ?: now }
    var month by remember { mutableStateOf(now) }
    val fmt = remember { java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy") }
    val rows = putIns.filter { it.month == month }
    val total = rows.sumOf { it.amountMinor }
    val before = putIns.filter { it.month == month.minusMonths(1) }.sumOf { it.amountMinor }
    val shades = listOf(MaterialTheme.colorScheme.primary, LocalTrackerColors.current.transfer, MaterialTheme.colorScheme.tertiary)
    val kinds = InvestmentKind.entries.map { kind -> kind to rows.filter { it.item.kind == kind }.sumOf { it.amountMinor } }.filter { it.second > 0L }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { month = month.minusMonths(1) }, enabled = month > first) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month") }
                Text(month.format(fmt), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                IconButton(onClick = { month = month.plusMonths(1) }, enabled = month < now) { Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month") }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                Text("Put in", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(money(total), style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                Text(
                    when {
                        total == 0L -> "Nothing put in this month"
                        before == 0L -> "Nothing the month before"
                        total == before -> "Same as last month"
                        total >= before -> "${money(total - before)} more than last month"
                        else -> "${money(before - total)} less than last month"
                    },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (kinds.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 16.dp).fillMaxWidth().height(10.dp).clip(CircleShape)) {
                        kinds.forEach { (kind, value) -> Box(Modifier.weight(value.toFloat()).height(10.dp).background(shades[kind.ordinal])) }
                    }
                    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        kinds.forEach { (kind, value) -> Share(kind.label, money(value), shades[kind.ordinal]) }
                    }
                }
            }
        }
    }
    if (rows.isNotEmpty()) Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.groupBy { it.item.id }.values.sortedByDescending { list -> list.sumOf { it.amountMinor } }.forEach { list ->
            val item = list.first().item
            Surface(onClick = { onOpen(item.id) }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(item.kind.icon, contentDescription = null, tint = shades[item.kind.ordinal], modifier = Modifier.size(24.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(item.name.ifBlank { item.kind.label }, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.kind.label + if (list.size > 1) " · ${list.size} times" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(money(list.sumOf { it.amountMinor }), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
private fun Share(label: String, amount: String, shade: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(shade))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(start = 8.dp))
        Text(amount, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
    }
}

private fun percent(change: Long, of: Long) = "%.1f%%".format(abs(change) * 100.0 / of)

/** "₹3,200 up (6.4%) on ₹50,000 put in". */
@Composable
private fun Gain(worth: Long, putIn: Long, currency: String, masked: Boolean) {
    val colors = LocalTrackerColors.current
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    val up = worth - putIn
    val share = if (putIn > 0L) " (${percent(up, putIn)})" else ""
    Text(
        when {
            up > 0L -> "${money(up)} up$share on ${money(putIn)} put in"
            up < 0L -> "${money(-up)} down$share on ${money(putIn)} put in"
            else -> "${money(putIn)} put in"
        },
        style = MaterialTheme.typography.bodyMedium,
        color = when { up > 0L -> colors.income; up < 0L -> colors.expense; else -> MaterialTheme.colorScheme.onSurfaceVariant },
    )
}

@Composable
private fun InvestmentCard(item: InvestmentEntity, onOpen: () -> Unit, onAddMoney: () -> Unit) {
    val masked = LocalPrivacyBlur.current
    val colors = LocalTrackerColors.current
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(item.kind.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(item.name.ifBlank { item.kind.label }, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.kind.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(MoneyFormat.format(item.putInMinor, item.currency, masked = masked), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
            Box(Modifier.padding(start = 20.dp)) { SmallButton("Add money", filled = false, onClick = onAddMoney) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Details(
    item: InvestmentEntity,
    moves: List<InvestmentMoveEntity>,
    accounts: List<AccountBalanceRow>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onMove: (Way) -> Unit,
    onUndoMove: (InvestmentMoveEntity) -> Unit,
) {
    val masked = LocalPrivacyBlur.current
    fun money(minor: Long) = MoneyFormat.format(minor, item.currency, masked = masked)
    fun nameOf(move: InvestmentMoveEntity) = accounts.firstOrNull { it.accountId == move.accountId }?.name
    var removing by remember { mutableStateOf<InvestmentMoveEntity?>(null) }
    removing?.let { move ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove this entry?") },
            text = { Text(nameOf(move)?.let { "$it and the investment go back to what they were before it." } ?: "The investment goes back to what it was before it.") },
            confirmButton = { TextButton(onClick = { onUndoMove(move); removing = null }) { Text("Remove", color = LocalTrackerColors.current.expense) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
    EditorSheet(item.name.ifBlank { item.kind.label }, onDismiss) {
        Column {
            Text(money(item.putInMinor), style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold))
            Text("Put in so far", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (item.notes.isNotBlank()) Text(item.notes, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("Add money") { onMove(Way.IN) }
            SmallButton("Take out") { onMove(Way.OUT) }
            SmallButton("Edit", filled = false, onClick = onEdit)
        }
        Column {
            moves.forEach { move ->
                val account = nameOf(move)
                HistoryRow(
                    title = when {
                        move.amountMinor > 0L -> account?.let { "From $it" } ?: "Put in"
                        else -> account?.let { "To $it" } ?: "Taken out"
                    },
                    day = dayText(move.dateEpochDay),
                    amount = (if (move.amountMinor > 0L) "" else "−") + money(abs(move.amountMinor)),
                    onRemove = { removing = move },
                )
            }
            val before = item.investedMinor - moves.sumOf { it.amountMinor }
            if (before > 0L) HistoryRow("Put in", dayText(item.dateEpochDay), money(before), null)
        }
    }
}

@Composable
private fun HistoryRow(title: String, day: String, amount: String, onRemove: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = if (onRemove == null) 8.dp else 0.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(amount, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
        if (onRemove != null) IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, contentDescription = "Remove $amount, $day", modifier = Modifier.size(18.dp)) }
    }
}

/** An account, or that no account here was used. Nothing is picked to begin with, so the money can't come out of the wrong one. */
private data class Source(val accountId: Long?, val label: String)

@Composable
private fun SourcePicker(title: String, none: String, banks: List<AccountBalanceRow>, currency: String, picked: Source?, onPick: (Source) -> Unit) {
    val masked = LocalPrivacyBlur.current
    val options = banks.filter { it.currency.equals(currency, ignoreCase = true) }.map { Source(it.accountId, it.name) } + Source(null, none)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FieldLabel(title)
        Choices(options, picked, { it.label }, onPick = onPick)
        banks.firstOrNull { picked?.accountId != null && it.accountId == picked.accountId }?.let {
            Text("${MoneyFormat.format(it.currentBalanceMinor, it.currency, masked = masked)} in ${it.name} now", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MoveDialog(item: InvestmentEntity, way: Way, banks: List<AccountBalanceRow>, onDismiss: () -> Unit, onDone: (Long, Long?, Long) -> Unit) {
    var text by remember { mutableStateOf("") }
    var source by remember { mutableStateOf<Source?>(null) }
    var day by remember { mutableStateOf(today()) }
    val amount = parseMinor(text)?.takeIf { it > 0L }
    val tooMuch = way == Way.OUT && amount != null && amount > item.currentValueMinor
    val name = item.name.ifBlank { item.kind.label }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (way == Way.IN) "Add to $name" else "Take out of $name") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Field(text, { text = it }, "Amount (${MoneyFormat.symbolFor(item.currency).trim()})", number = true, hint = if (tooMuch) "That's more than it's worth" else null)
                SourcePicker(if (way == Way.IN) "From which account?" else "To which account?", if (way == Way.IN) "Already paid" else "Somewhere else", banks, item.currency, source) { source = it }
                DayField("When", day.takeIf { it != today() }, none = "Today") { day = it ?: today() }
            }
        },
        confirmButton = {
            Button(enabled = amount != null && !tooMuch && source != null, onClick = { onDone(amount!!, source!!.accountId, day) }) { Text(if (way == Way.IN) "Add" else "Take out") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Editor(
    initial: InvestmentEntity?,
    banks: List<AccountBalanceRow>,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (InvestmentEntity, Long?) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var kind by remember { mutableStateOf(initial?.kind ?: InvestmentKind.MUTUAL_FUND) }
    var text by remember { mutableStateOf("") }
    var worth by remember { mutableStateOf("") }
    var source by remember { mutableStateOf<Source?>(null) }
    var day by remember { mutableStateOf(today()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    val amount = parseMinor(text)?.takeIf { it > 0L }
    val symbol = MoneyFormat.symbolFor(currency).trim()
    EditorSheet(
        if (initial == null) "Add an investment" else "Edit",
        onDismiss,
        canSave = initial != null || (amount != null && source != null && (worth.isBlank() || parseMinor(worth) != null)),
        onSave = {
            val named = name.trim().ifEmpty { kind.label }
            if (initial != null) {
                onSave(initial.copy(name = named, kind = kind, notes = notes.trim()), null)
            } else {
                onSave(
                    InvestmentEntity(
                        name = named, kind = kind, investedMinor = amount!!, currentValueMinor = parseMinor(worth) ?: amount,
                        currency = currency, dateEpochDay = day, notes = notes.trim(),
                    ),
                    source?.accountId,
                )
            }
        },
        deleteNote = "Money it took from your accounts goes back to them, as if you never added it.",
        onDelete = onDelete,
    ) {
        Choices(InvestmentKind.entries, kind, { it.label }) { kind = it }
        Field(
            name, { name = it }, "Name",
            placeholder = when (kind) {
                InvestmentKind.MUTUAL_FUND -> "Nifty 50 index"
                InvestmentKind.STOCK -> "Tata Motors"
                InvestmentKind.OTHER -> "Gold, PPF"
            },
        )
        if (initial == null) {
            Field(text, { text = it }, "Amount put in ($symbol)", number = true)
            SourcePicker("From which account?", "Already paid", banks, currency, source) { source = it }
            Text("It comes off that account and isn't counted as an expense.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            DayField("When", day.takeIf { it != today() }, none = "Today") { day = it ?: today() }
        }
        Field(notes, { notes = it }, "Note (optional)", singleLine = false)
    }
}
