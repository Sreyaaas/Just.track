package com.justtrack.app.ui.returns

import com.justtrack.app.ui.components.sheetScroll
import com.justtrack.app.ui.components.ModalBottomSheet
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Block
import com.justtrack.app.domain.ReturnKind
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AssistChip
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.RefundWay
import com.justtrack.app.domain.ReturnItem
import com.justtrack.app.domain.ReturnStage
import com.justtrack.app.domain.Returns
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors

/** Which return sheet is open, from anywhere (Bills, Scan a bill). */
/** Each expense's order tag ("Cancelled · refund due 22 Dec"), for the rows that show expenses. */
val LocalOrderTags = androidx.compose.runtime.compositionLocalOf<Map<Long, String>> { emptyMap() }

fun orderTags(items: List<ReturnItem>, today: Long): Map<Long, String> =
    items.filter { it.sourceTxId != null }.sortedBy { it.id }.associate { it.sourceTxId!! to it.tag(today, ::dayText) }

/** The small tag under an expense whose order went wrong. Nothing when it didn't. */
@Composable
fun OrderTag(txId: Long) {
    val tag = LocalOrderTags.current[txId] ?: return
    val done = tag.contains("refunded") || tag == "Replaced"
    val late = tag.contains("late")
    Text(
        tag,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = when { late -> MaterialTheme.colorScheme.onErrorContainer; done -> LocalTrackerColors.current.income; else -> MaterialTheme.colorScheme.onSecondaryContainer },
        modifier = Modifier.padding(top = 2.dp).clip(RoundedCornerShape(6.dp))
            .background(when { late -> MaterialTheme.colorScheme.errorContainer; done -> colorsDone(); else -> MaterialTheme.colorScheme.secondaryContainer })
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** On Home: refunds on their way and replacements coming, one tap from each. Nothing when there are none. */
@Composable
fun HomeOrdersStrip(items: List<ReturnItem>) {
    val today = today()
    val open = items.filter { it.isOpen && it.stage != ReturnStage.DECIDING }.sortedBy { it.refundDueEpoch ?: Long.MAX_VALUE }
    if (open.isEmpty()) return
    val coming = open.filter { it.kind != ReturnKind.REPLACEMENT }.sumOf { it.amountMinor }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            buildString {
                append(if (coming > 0) "Refunds coming · ${MoneyFormat.formatCompact(coming, open.first().currency)}" else "Orders")
                val swaps = open.count { it.kind == ReturnKind.REPLACEMENT }
                if (swaps > 0) append(" · $swaps ${if (swaps == 1) "replacement" else "replacements"}")
            },
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            open.forEach { r ->
                val late = r.refundLate(today) > 0
                val tag = r.tag(today, ::dayText)
                val (icon, tint, _) = kindLook(r.kind)
                Surface(
                    onClick = { ReturnsTarget.openId = r.id }, shape = RoundedCornerShape(16.dp),
                    color = if (late) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.widthIn(min = 180.dp, max = 260.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(34.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f))) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f, fill = false)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(r.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                if (r.kind != ReturnKind.REPLACEMENT) Text("  " + money(r.amountMinor, r.currency), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                            }
                            Text(
                                tag.substringAfter(" · ", tag).replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = if (late) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun colorsDone(): Color = LocalTrackerColors.current.income.copy(alpha = 0.16f)

/** How each kind looks: icon, colour pair, the one-line "what it does". */
@Composable
private fun kindLook(kind: ReturnKind): Triple<ImageVector, Color, String> = when (kind) {
    ReturnKind.CANCELLED -> Triple(Icons.Rounded.Block, MaterialTheme.colorScheme.error, "Refund to account")
    ReturnKind.RETURN -> Triple(Icons.Rounded.AssignmentReturn, MaterialTheme.colorScheme.primary, "Pickup, then refund")
    ReturnKind.REPLACEMENT -> Triple(Icons.Rounded.SwapHoriz, MaterialTheme.colorScheme.tertiary, "A new one instead")
}

/**
 * In an expense's sheet: the order went wrong. Folded to one quiet line so it doesn't crowd the sheet; open,
 * it offers Cancelled (asks if the money is already back), Return and Replacement. Once tracked, it's a status
 * card that opens the order.
 */
@Composable
fun OrderIssueRow(amountMinor: Long, currency: String, tag: String?, onPick: (ReturnKind, Long?) -> Unit) {
    var cancelling by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    if (tag != null) {
        val done = tag.contains("refunded") || tag == "Replaced"
        val late = tag.contains("late")
        val bg = when { late -> MaterialTheme.colorScheme.errorContainer; done -> colorsDone(); else -> MaterialTheme.colorScheme.secondaryContainer }
        val fg = when { late -> MaterialTheme.colorScheme.onErrorContainer; done -> MaterialTheme.colorScheme.onSurface; else -> MaterialTheme.colorScheme.onSecondaryContainer }
        Surface(onClick = { onPick(ReturnKind.RETURN, null) }, shape = RoundedCornerShape(16.dp), color = bg, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.AssignmentReturn, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tag, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = fg)
                    Text(if (done) "Tap to see or undo" else "Tap to update it", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.75f))
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = fg)
            }
        }
    } else {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().animateContentSize()) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Rounded.AssignmentReturn, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Text("Cancelled, returned or replaced?", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = if (open) "Hide" else "Show", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (open) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) {
                        listOf(ReturnKind.CANCELLED, ReturnKind.RETURN, ReturnKind.REPLACEMENT).forEach { kind ->
                            val (icon, tint, line) = kindLook(kind)
                            Surface(
                                onClick = { if (kind == ReturnKind.CANCELLED) cancelling = true else onPick(kind, null) },
                                shape = RoundedCornerShape(14.dp),
                                color = tint.copy(alpha = 0.10f),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp).clip(CircleShape).background(tint.copy(alpha = 0.18f))) {
                                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(kind.label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                    Text(line, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (cancelling) {
        var amount by remember { mutableStateOf(MoneyFormat.formatPlainNumber(amountMinor)) }
        val minor = parseMinor(amount)
        AlertDialog(
            onDismissRequest = { cancelling = false },
            icon = { Icon(Icons.Rounded.Block, contentDescription = null) },
            title = { Text("Order cancelled") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Is the refund already in your account?", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    Text("Yes: it goes back into the account now, and the order stays in your list marked cancelled. Not yet: it's on Home until the refund comes.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(amount, { amount = it.take(12) }, label = { Text("Refund") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    if (minor != null && minor < amountMinor) Text("${money(amountMinor - minor, currency)} less than paid: that part stays spent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { Button(enabled = minor != null && minor > 0L, onClick = { cancelling = false; onPick(ReturnKind.CANCELLED, minor) }) { Text("Yes, it's back") } },
            dismissButton = { TextButton(onClick = { cancelling = false; onPick(ReturnKind.CANCELLED, null) }) { Text("Not yet, follow it") } },
        )
    }
}

object ReturnsTarget {
    var openId by mutableStateOf<Long?>(null)
    var adding by mutableStateOf(false)
}

/** Everything the return sheets can do. */
class ReturnsActions(
    val start: (name: String, store: String, amountMinor: Long, currency: String, bought: Long, sourceTx: Long?, account: Long?) -> Long,
    val update: (ReturnItem) -> Unit,
    val move: (ReturnItem, ReturnStage) -> Unit,
    val delete: (ReturnItem) -> Unit,
    val refundCame: (ReturnItem, Long, Long?, Boolean) -> Unit,
    val undoRefund: (ReturnItem) -> Unit,
    val replaced: (ReturnItem) -> Unit = {},
)

private val reasons = listOf("Size", "Defective", "Not as shown", "Changed my mind", "Arrived late", "Better price")

@Composable
private fun money(minor: Long, currency: String): String = MoneyFormat.format(minor, currency, masked = LocalPrivacyBlur.current)

/** The deadline or the wait, in a few words, and whether it's urgent. */
private fun status(item: ReturnItem, today: Long): Pair<String, Boolean> =
    if (item.kind != ReturnKind.RETURN && (item.stage == ReturnStage.REQUESTED || item.stage == ReturnStage.SENT)) item.tag(today, ::dayText) to (item.refundLate(today) > 0)
    else when (item.stage) {
    ReturnStage.DECIDING -> {
        val left = item.daysLeft(today)
        when {
            left < 0 -> "Return window closed ${-left}d ago" to true
            left == 0L -> "Last day to return" to true
            else -> "Return by ${dayText(item.lastDayEpoch)} · $left ${if (left == 1L) "day" else "days"} left" to (left <= 3)
        }
    }
    ReturnStage.REQUESTED -> (item.pickupEpochDay?.let { "Pickup ${dayText(it)}" } ?: "Waiting to send it back") to (item.pickupEpochDay == today)
    ReturnStage.SENT -> {
        val late = item.refundLate(today)
        if (late > 0) "Refund $late ${if (late == 1L) "day" else "days"} late" to true
        else "Refund due by ${item.refundDueEpoch?.let(::dayText) ?: "soon"}" to false
    }
    ReturnStage.REFUNDED -> "Refunded ${item.reached(ReturnStage.REFUNDED)?.let(::dayText).orEmpty()}" + (if (item.shortMinor > 0) " · short" else "") to false
    ReturnStage.KEPT -> "Kept" to false
    ReturnStage.REJECTED -> "Refused by the shop" to false
    ReturnStage.REPLACED -> "Replacement came ${item.reached(ReturnStage.REPLACED)?.let(::dayText).orEmpty()}" to false
}

/** The Returns block inside Bills & subscriptions: what's waiting, what needs doing, and the finished ones folded away. */
@Composable
fun ReturnsSection(items: List<ReturnItem>, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalTrackerColors.current
    val today = today()
    var showDone by remember { mutableStateOf(false) }
    val open = items.filter { it.isOpen }.sortedBy { r ->
        when (r.stage) { ReturnStage.DECIDING -> r.lastDayEpoch; ReturnStage.SENT -> r.refundDueEpoch ?: Long.MAX_VALUE; else -> r.pickupEpochDay ?: Long.MAX_VALUE }
    }
    val done = items.filter { !it.isOpen }
    val summary = remember(items) { Returns.summary(items, java.time.LocalDate.now().withDayOfYear(1).toEpochDay()) }
    val nudges = remember(items, today) { Returns.nudges(items, today) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (open.isEmpty()) "Returns" else "Returns · ${open.size} open",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onAdd) { Text("+ Return something") }
        }
        if (summary.waitingMinor > 0L || summary.refundedThisYearMinor > 0L) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Tile("Coming back", money(summary.waitingMinor, "INR"), Modifier.weight(1f))
                Tile("Refunded this year", money(summary.refundedThisYearMinor, "INR"), Modifier.weight(1f))
                if (summary.lostMinor > 0L) Tile("Kept by shops", money(summary.lostMinor, "INR"), Modifier.weight(1f), MaterialTheme.colorScheme.error)
            }
        }
        nudges.take(2).forEach { n ->
            Text(
                "⚠ ${n.text}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.errorContainer)
                    .clickable { ReturnsTarget.openId = n.item.id }.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
        if (open.isEmpty() && done.isEmpty()) {
            Text(
                "Bought something that's going back? Add it here: it counts down the return window, follows the pickup, " +
                    "tells you when the refund is late and logs it when the money lands.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        open.forEach { ReturnCard(it, today) }
        if (done.isNotEmpty()) {
            TextButton(onClick = { showDone = !showDone }) { Text(if (showDone) "Hide finished" else "Finished · ${done.size}" + if (summary.keptCount > 0) " (${summary.keptCount} kept)" else "") }
            androidx.compose.animation.AnimatedVisibility(showDone, enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    done.sortedByDescending { it.history.lastOrNull()?.epochDay ?: 0L }.take(20).forEach { ReturnCard(it, today) }
                }
            }
        }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier, tint: Color = MaterialTheme.colorScheme.onSurface) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(10.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = tint, maxLines = 1)
    }
}

/** A return as a card: what, where, a progress bar along its path, and the deadline or the wait. */
@Composable
private fun ReturnCard(item: ReturnItem, today: Long) {
    val colors = LocalTrackerColors.current
    val (line, urgent) = status(item, today)
    val step = ReturnStage.path.indexOf(item.stage).takeIf { it >= 0 } ?: if (item.stage == ReturnStage.KEPT) 0 else 3
    Surface(onClick = { ReturnsTarget.openId = item.id }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer)) {
                    Icon(Icons.Rounded.AssignmentReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOf(item.store.ifBlank { "Shop" }, item.stage.label).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(money(if (item.stage == ReturnStage.REFUNDED) item.refundedMinor else item.amountMinor, item.currency), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
            if (item.isOpen) {
                LinearProgressIndicator(progress = { (step + 1) / 4f }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
            }
            Text(
                line,
                style = MaterialTheme.typography.labelMedium,
                color = when { urgent -> MaterialTheme.colorScheme.error; item.stage == ReturnStage.REFUNDED -> colors.income; else -> MaterialTheme.colorScheme.onSurfaceVariant },
            )
        }
    }
}

/** The sheets: a return's detail, a new return, the refund. Put once where returns can be opened. */
@Composable
fun ReturnsHost(items: List<ReturnItem>, accounts: List<AccountEntity>, recentBuys: List<TransactionDetailRow>, actions: ReturnsActions) {
    if (ReturnsTarget.adding) {
        NewReturnSheet(items, accounts, recentBuys, actions, onDismiss = { ReturnsTarget.adding = false })
    }
    items.firstOrNull { it.id == ReturnsTarget.openId }?.let { item ->
        ReturnDetail(item, accounts, actions, onDismiss = { ReturnsTarget.openId = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NewReturnSheet(past: List<ReturnItem>, accounts: List<AccountEntity>, recentBuys: List<TransactionDetailRow>, actions: ReturnsActions, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var store by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var bought by remember { mutableLongStateOf(today()) }
    var source by remember { mutableStateOf<TransactionDetailRow?>(null) }
    var search by remember { mutableStateOf("") }
    val policy = remember(store, past) { Returns.policyFor(store, past) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.sheetScroll().padding(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
            Text("Return something", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            Text("From what you bought", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            com.justtrack.app.ui.components.SlimSearch(search, { search = it }, "Find it: Decathlon, shoes…")
            val shown = recentBuys.filter { search.isBlank() || it.description.contains(search.trim(), true) || (it.categoryName ?: "").contains(search.trim(), true) }.take(6)
            shown.forEach { tx ->
                val on = source?.id == tx.id
                Surface(
                    onClick = {
                        source = tx
                        val parts = tx.description.split(" · ", ": ")
                        name = parts.firstOrNull().orEmpty().ifBlank { tx.categoryName ?: "Item" }
                        store = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: store
                        amount = MoneyFormat.formatPlainNumber(tx.amountMinor)
                        bought = tx.dateEpochDay
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tx.description.ifBlank { tx.categoryName ?: "Expense" }, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${dayText(tx.dateEpochDay)} · ${tx.accountName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(money(tx.amountMinor, tx.currency), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
            }
            HorizontalDivider()
            OutlinedTextField(name, { name = it.take(80) }, label = { Text("What") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(store, { store = it.take(60) }, label = { Text("Shop") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(amount, { amount = it.take(12) }, label = { Text("Paid") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
            DayField("Bought or delivered", bought.takeIf { it != today() }, quick = listOf("Yesterday" to -1L), none = "Today") { bought = (it ?: today()).coerceAtMost(today()) }
            Text(
                (if (store.isNotBlank() && Returns.knows(store)) "${store.trim()} usually: " else "Starting with: ") +
                    "${policy.windowDays} days to return, refund in about ${policy.refundDays} days. Check your receipt; you can change these after.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                enabled = name.isNotBlank() && (parseMinor(amount) ?: 0L) > 0L,
                onClick = {
                    val id = actions.start(name, store, parseMinor(amount) ?: 0L, source?.currency ?: accounts.firstOrNull()?.currency ?: "INR", bought, source?.id, source?.accountId)
                    onDismiss()
                    ReturnsTarget.openId = id
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Start the return") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReturnDetail(item: ReturnItem, accounts: List<AccountEntity>, actions: ReturnsActions, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalTrackerColors.current
    val today = today()
    var refunding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var editingTimes by remember { mutableStateOf(false) }
    val (line, urgent) = status(item, today)

    if (refunding) RefundDialog(item, accounts, onDismiss = { refunding = false }) { amount, account, log -> actions.refundCame(item, amount, account, log); refunding = false }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete this return?") },
            text = { Text(if (item.refundTxId != null) "The refund entry it logged stays in your spending." else "It's only removed from Returns.") },
            confirmButton = { TextButton(onClick = { actions.delete(item); deleting = false; onDismiss() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Keep") } },
        )
    }
    if (editingTimes) {
        var window by remember { mutableStateOf(item.windowDays.toString()) }
        var refund by remember { mutableStateOf(item.refundDays.toString()) }
        AlertDialog(
            onDismissRequest = { editingTimes = false },
            title = { Text("Shop's rules") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(window, { window = it.filter(Char::isDigit).take(3) }, label = { Text("Days to return") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(refund, { refund = it.filter(Char::isDigit).take(3) }, label = { Text("Days the refund takes") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    actions.update(item.copy(windowDays = window.toIntOrNull()?.coerceIn(0, 365) ?: item.windowDays, refundDays = refund.toIntOrNull()?.coerceIn(0, 120) ?: item.refundDays))
                    editingTimes = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingTimes = false }) { Text("Cancel") } },
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.sheetScroll().padding(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    Text("${if (item.kind == ReturnKind.RETURN) "" else item.kind.label + " · "}${item.store.ifBlank { "Shop" }} · bought ${dayText(item.boughtEpochDay)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(money(item.amountMinor, item.currency), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                IconButton(onClick = { deleting = true }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete") }
            }

            // The path, with the day each step happened.
            Row(Modifier.fillMaxWidth()) {
                val path = when (item.kind) {
                    ReturnKind.CANCELLED -> listOf(ReturnStage.REQUESTED, ReturnStage.REFUNDED)
                    ReturnKind.REPLACEMENT -> listOf(ReturnStage.REQUESTED, ReturnStage.SENT, ReturnStage.REPLACED)
                    ReturnKind.RETURN -> ReturnStage.path
                }
                path.forEach { stage ->
                    val day = item.reached(stage)
                    val reached = day != null && (item.stage == stage || path.indexOf(item.stage) > path.indexOf(stage) || item.stage == ReturnStage.REFUNDED || item.stage == ReturnStage.REPLACED)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(26.dp).clip(CircleShape).background(if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) { if (reached) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp)) }
                        Text(
                            when (stage) {
                                ReturnStage.DECIDING -> "Deciding"
                                ReturnStage.REQUESTED -> if (item.kind == ReturnKind.CANCELLED) "Cancelled" else "Asked"
                                ReturnStage.SENT -> if (item.kind == ReturnKind.REPLACEMENT) "Picked up" else "Sent back"
                                ReturnStage.REPLACED -> "New one came"
                                else -> "Refunded"
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Text(if (reached && day != null) dayText(day) else " ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text(line, style = MaterialTheme.typography.titleSmall, color = if (urgent) MaterialTheme.colorScheme.error else if (item.stage == ReturnStage.REFUNDED) colors.income else MaterialTheme.colorScheme.onSurface)

            // What to do next.
            when {
                item.kind == ReturnKind.CANCELLED && item.stage == ReturnStage.REQUESTED -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { refunding = true }, modifier = Modifier.weight(1f)) { Text("Refund came") }
                    OutlinedButton(onClick = { chase(context, item, today) }, modifier = Modifier.weight(1f)) { Text("Chase") }
                }
                item.kind == ReturnKind.REPLACEMENT && item.stage == ReturnStage.REQUESTED -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { actions.move(item, ReturnStage.SENT) }, modifier = Modifier.weight(1f)) { Text("Old one picked up") }
                    OutlinedButton(onClick = { actions.replaced(item) }, modifier = Modifier.weight(1f)) { Text("New one came") }
                }
                item.kind == ReturnKind.REPLACEMENT && item.stage == ReturnStage.SENT -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { actions.replaced(item) }, modifier = Modifier.weight(1f)) { Text("New one came") }
                    OutlinedButton(onClick = { refunding = true }, modifier = Modifier.weight(1f)) { Text("Refunded instead") }
                }
                item.stage == ReturnStage.REPLACED -> OutlinedButton(onClick = { actions.move(item, ReturnStage.REQUESTED) }) { Text("Reopen") }
                else -> when (item.stage) {
                ReturnStage.DECIDING -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { actions.move(item, ReturnStage.REQUESTED) }, modifier = Modifier.weight(1f)) { Text("Return it") }
                    OutlinedButton(onClick = { actions.move(item, ReturnStage.KEPT) }, modifier = Modifier.weight(1f)) { Text("Keep it") }
                }
                ReturnStage.REQUESTED -> {
                    DayField("Pickup or drop-off day", item.pickupEpochDay, quick = listOf("Tomorrow" to 1L), none = "Not set") { actions.update(item.copy(pickupEpochDay = it)) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { actions.move(item, ReturnStage.SENT) }, modifier = Modifier.weight(1f)) { Text("It's gone back") }
                        OutlinedButton(onClick = { refunding = true }, modifier = Modifier.weight(1f)) { Text("Refund came") }
                    }
                }
                ReturnStage.SENT -> {
                    Button(onClick = { refunding = true }, modifier = Modifier.fillMaxWidth()) { Text("Refund came") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { chase(context, item, today) }, modifier = Modifier.weight(1f)) { Text("Chase the shop") }
                        OutlinedButton(onClick = { actions.move(item, ReturnStage.REJECTED) }, modifier = Modifier.weight(1f)) { Text("Refused") }
                    }
                }
                ReturnStage.REFUNDED -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${money(item.refundedMinor, item.currency)} back" + (if (item.shortMinor > 0) " · ${money(item.shortMinor, item.currency)} kept by the shop" else "") +
                            (if (item.sourceAmountBefore != null) " · put back in the account" else if (item.refundTxId != null) " · logged" else ""),
                        style = MaterialTheme.typography.bodyMedium, color = colors.income, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { actions.undoRefund(item) }) { Text("Undo") }
                }
                ReturnStage.KEPT, ReturnStage.REJECTED -> OutlinedButton(onClick = { actions.move(item, ReturnStage.DECIDING) }) { Text("Reopen") }
                else -> {}
            }
            }

            if (com.justtrack.app.Experiments.ON && (item.stage == ReturnStage.REJECTED || item.refundLate(today) > 0)) {
                var asking by remember(item.id) { mutableStateOf(false) }
                if (!asking) TextButton(onClick = { asking = true }) { Text("Help me complain") }
                else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("An AI app checks the shop's rules and writes the message, then the email if they don't answer.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    com.justtrack.app.ui.sections.AskAi(prompt = { com.justtrack.app.domain.HelpAi.complaintPrompt(item, today, ::dayText) }, toast = "The facts are in. Send it, and read the messages there")
                }
            }
            HorizontalDivider()
            Text("Why", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                reasons.forEach { r -> FilterChip(selected = item.reason == r, onClick = { actions.update(item.copy(reason = if (item.reason == r) "" else r)) }, label = { Text(r) }) }
            }
            Text("Money comes back", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RefundWay.entries.forEach { w -> FilterChip(selected = item.way == w, onClick = { actions.update(item.copy(way = w)) }, label = { Text(w.label) }) }
            }
            var order by remember(item.id) { mutableStateOf(item.orderId) }
            OutlinedTextField(order, { order = it.take(40); actions.update(item.copy(orderId = order)) }, label = { Text("Order / return number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            var notes by remember(item.id) { mutableStateOf(item.notes) }
            OutlinedTextField(notes, { notes = it.take(300); actions.update(item.copy(notes = notes)) }, label = { Text("Notes (agent's name, ticket…)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${item.windowDays} days to return · refund in ~${item.refundDays} days", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                TextButton(onClick = { editingTimes = true }) { Text("Change") }
            }
        }
    }
}

/** A message for the shop's support, shared to WhatsApp, mail or their chat; copied too. */
private fun chase(context: Context, item: ReturnItem, today: Long) {
    val text = Returns.chaser(item, today, ::dayText)
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Refund", text))
    runCatching {
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send to the shop").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { Toast.makeText(context, "Message copied", Toast.LENGTH_SHORT).show() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RefundDialog(item: ReturnItem, accounts: List<AccountEntity>, onDismiss: () -> Unit, onDone: (Long, Long?, Boolean) -> Unit) {
    var amount by remember { mutableStateOf(MoneyFormat.formatPlainNumber(item.amountMinor)) }
    val banks = accounts.filter { it.currency.equals(item.currency, true) }
    var account by remember { mutableStateOf(item.accountId?.takeIf { id -> banks.any { it.id == id } } ?: banks.firstOrNull()?.id) }
    var log by remember { mutableStateOf(item.way != RefundWay.STORE_CREDIT) }
    val minor = parseMinor(amount)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Refund came") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(amount, { amount = it.take(12) }, label = { Text("Amount back") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                if (minor != null && minor < item.amountMinor) Text("${money(item.amountMinor - minor, item.currency)} less than paid: noted as kept by the shop", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (item.way == RefundWay.STORE_CREDIT) "Log it (it's store credit)" else "Log it as a refund", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = log, onCheckedChange = { log = it })
                }
                if (log && banks.size > 1) {
                    Text("Into", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        banks.forEach { a -> FilterChip(selected = a.id == account, onClick = { account = a.id }, label = { Text(a.name) }) }
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = minor != null && minor >= 0L, onClick = { onDone(minor ?: 0L, account, log) }) { Text("Done") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
