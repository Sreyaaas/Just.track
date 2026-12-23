package com.justtrack.app.ui.trips

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.TripExtras
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.SimplifiedTransfer
import com.justtrack.app.domain.TripGroup
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.domain.TripStand
import com.justtrack.app.domain.tripBillMinor
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.domain.needsSharers
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun TripMembersTab(
    trip: TripSummary,
    currency: String,
    privacyBlur: Boolean,
    onAddMember: () -> Unit,
    onRemoveMember: (String) -> Unit,
    onSettleMember: (SimplifiedTransfer) -> Unit,
    extras: TripExtras,
    settleActions: TripSettleActions,
    onSettleExpenseForMember: (memberName: String, txId: Long, amountMinor: Long) -> Unit,
    onUndoExpenseForMember: (memberName: String, txId: Long) -> Unit,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val trackerColors = LocalTrackerColors.current
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    var actionTarget by remember { mutableStateOf<Triple<String, TransactionDetailRow, Long>?>(null) }

    var renaming by remember { mutableStateOf<String?>(null) }
    renaming?.let { old ->
        var text by remember(old) { mutableStateOf(old) }
        val same = trip.members.firstOrNull { it.equals(text.trim(), true) && !it.equals(old, true) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename $old") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedTextField(text, { text = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text(
                        if (same != null) "$same is already on this trip. Saving makes them one person, with everything added together. This can't be undone."
                        else "Changes it on every bill and payment of this trip. For two spellings of one person, type the other one to join them.",
                        style = MaterialTheme.typography.bodySmall, color = if (same != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { Button(enabled = text.isNotBlank() && text.trim() != old, onClick = { settleActions.onRename(old, same ?: text.trim()); renaming = null }) { Text(if (same != null) "Join" else "Save") } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        )
    }

    actionTarget?.let { (memberName, tx, remainingShare) ->
        val label = tx.description.ifBlank { tx.categoryName ?: "Expense" }
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text(label) },
            text = {
                Text(
                    text = "$memberName owes ${MoneyFormat.format(remainingShare, tx.currency, masked = privacyBlur)} on this entry. Settle just this expense or edit it?",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSettleExpenseForMember(memberName, tx.id, remainingShare)
                        actionTarget = null
                    },
                ) {
                    Text("Settle ${MoneyFormat.formatCompact(remainingShare, tx.currency, masked = privacyBlur)}")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            actionTarget = null
                            onEditTransaction(tx)
                        },
                    ) { Text("Edit") }
                    TextButton(onClick = { actionTarget = null }) { Text("Cancel") }
                }
            },
        )
    }

    val cs = MaterialTheme.colorScheme
    val look = tripLook(trip.tripName, trip.tripEntity.notes)
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = privacyBlur)
    fun short(minor: Long) = MoneyFormat.formatCompact(minor, currency, masked = privacyBlur)

    LazyColumn(
        contentPadding = PaddingValues(top = 16.dp, bottom = 156.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "people") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                (listOf(TripGroup.YOU) + trip.memberBalances.map { it.memberName }).forEach { name ->
                    val net = trip.group.stand(name)?.netMinor ?: 0L
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp)) {
                        Face(name, 56.dp)
                        Text(if (name.isEmpty()) "You" else name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        Text(
                            if (net == 0L) "even" else (if (net > 0L) "+" else "−") + short(kotlin.math.abs(net)),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1,
                            color = if (net > 0L) trackerColors.income else if (net < 0L) trackerColors.expense else cs.onSurfaceVariant,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp)) {
                    FilledTonalIconButton(onClick = onAddMember, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.PersonAdd, contentDescription = "Add someone") }
                    Text("Add", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        if (trip.memberBalances.isEmpty()) {
            item(key = "alone") {
                Text(
                    "Just you so far. Add who's coming, then you can split what anyone pays.",
                    style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            return@LazyColumn
        }
        item(key = "you") {
            val you = trip.group.you
            Surface(shape = RoundedCornerShape(20.dp), color = look.deep, contentColor = Color.White, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (you.netMinor == 0L) Text("You're all square", style = MaterialTheme.typography.titleLarge)
                    else Column {
                        Text(if (you.netMinor < 0L) "You owe" else "You get back", style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.85f))
                        Text(money(kotlin.math.abs(you.netMinor)), style = MaterialTheme.typography.headlineMedium, color = look.pop, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row {
                        listOf("You paid" to you.paidMinor, "Your share" to you.shareMinor).forEach { (label, minor) ->
                            Column(Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                                Text(money(minor), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }
            }
        }
        item(key = "settle") {
            Box(Modifier.padding(horizontal = 16.dp)) {
                TripSettleUpCard(trip = trip, currency = currency, privacyBlur = privacyBlur, throughYou = extras.settlesThroughYou(trip.tripName), actions = settleActions)
            }
        }
        if (trip.transactions.any { it.needsSharers }) {
            item(key = "sharers") { Box(Modifier.padding(horizontal = 16.dp)) { NeedsSharersLine(trip.transactions, privacyBlur, onEditTransaction) } }
        }
        item(key = "each") { Text("Who spent what", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp)) }

        val most = trip.group.people.maxOfOrNull { maxOf(it.paidMinor, it.shareMinor) }?.coerceAtLeast(1L) ?: 1L
        items(trip.memberBalances, key = { it.memberName }) { person ->
            val open = expanded[person.memberName] == true
            val stand = trip.group.stand(person.memberName) ?: TripStand(person.memberName, 0L, 0L, 0L)
            val net = stand.netMinor
            // What they can pay you directly without paying more than they owe the group.
            val toYou = minOf(person.netOwedToYouMinor, -net)
            val hasLeft = extras.hasLeft(trip.tripName, person.memberName)
            val uninvolved = person.entries.isEmpty() && stand.paidMinor == 0L && stand.shareMinor == 0L && net == 0L &&
                trip.group.payments.none { it.fromName.equals(person.memberName, true) || it.toName.equals(person.memberName, true) }

            Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(Modifier.clickable(enabled = person.entries.isNotEmpty(), onClickLabel = if (open) "Close" else "Show their expenses") { expanded[person.memberName] = !open }) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, top = 10.dp, end = 4.dp)) {
                        Face(person.memberName, 36.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(person.memberName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                (if (hasLeft) "Left early · " else "") + when {
                                    net < 0L -> "owes ${money(-net)}"
                                    net > 0L -> "gets back ${money(net)}"
                                    else -> "all settled"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (net < 0L) trackerColors.expense else if (net > 0L) trackerColors.income else cs.onSurfaceVariant,
                            )
                        }
                        Box {
                            var menuOpen by remember { mutableStateOf(false) }
                            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "More for ${person.memberName}", tint = cs.onSurfaceVariant) }
                            val ctx = LocalContext.current
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                if (toYou > 0L) DropdownMenuItem(
                                    text = { Text("They paid you back") },
                                    onClick = { menuOpen = false; onSettleMember(SimplifiedTransfer(person.memberName, TripGroup.YOU, toYou)) },
                                )
                                DropdownMenuItem(text = { Text("Send them their share") }, onClick = {
                                    menuOpen = false
                                    val me = com.justtrack.app.data.local.PaymentStore.selfName(ctx) ?: "me"
                                    fun who(n: String) = if (n == TripGroup.YOU) me else n
                                    fun m(v: Long) = MoneyFormat.format(v, currency)
                                    val lines = trip.group.transfers().filter { it.from.equals(person.memberName, true) || it.to.equals(person.memberName, true) }
                                        .map { t -> if (t.from.equals(person.memberName, true)) "• You pay ${who(t.to)} ${m(t.amountMinor)}" else "• ${who(t.from)} pays you ${m(t.amountMinor)}" }
                                    val text = buildString {
                                        appendLine("${trip.tripName}: your part, ${person.memberName}")
                                        appendLine("You paid ${m(stand.paidMinor)}. Your share ${m(stand.shareMinor)}.")
                                        appendLine(if (net < 0L) "You owe ${m(-net)} in all:" else if (net > 0L) "You get back ${m(net)}:" else "You're all settled.")
                                        lines.forEach { appendLine(it) }
                                        val upi = com.justtrack.app.data.local.PaymentStore.handle(ctx)
                                        if (upi != null && lines.any { it.contains("You pay $me") }) appendLine("Pay me on UPI: $upi")
                                    }.trim()
                                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
                                    ctx.startActivity(Intent.createChooser(send, "Send to ${person.memberName}"))
                                })
                                DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; renaming = person.memberName })
                                DropdownMenuItem(text = { Text(if (hasLeft) "Back on the trip" else "Left early") }, onClick = { menuOpen = false; settleActions.onLeftEarly(person.memberName, !hasLeft) })
                                if (uninvolved) DropdownMenuItem(text = { Text("Remove") }, onClick = { menuOpen = false; onRemoveMember(person.memberName) })
                            }
                        }
                    }
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AmountBar("Paid", stand.paidMinor, most, money(stand.paidMinor), faceColor(person.memberName))
                        AmountBar("Share", stand.shareMinor, most, money(stand.shareMinor), cs.outline)
                    }
                    AnimatedVisibility(open) {
                        Column(Modifier.padding(bottom = 8.dp)) {
                            person.entries.forEach { tx ->
                            val isBack = tx.type == TransactionType.INCOME
                            val initialShares = TripSettlementEngine.initialMemberShares(
                                type = tx.type,
                                tripOwedMinor = tx.tripOwedMinor,
                                tripSettledMinor = tx.tripSettledMinor,
                                tripSplitWith = tx.tripSplitWith,
                                tripSplitShares = tx.tripSplitShares,
                                tripPaidBy = tx.tripPaidBy,
                            )
                            val remainingShares = TripSettlementEngine.remainingMemberShares(
                                type = tx.type,
                                tripOwedMinor = tx.tripOwedMinor,
                                tripSettledMinor = tx.tripSettledMinor,
                                tripSplitWith = tx.tripSplitWith,
                                tripSplitShares = tx.tripSplitShares,
                                tripPaidBy = tx.tripPaidBy,
                                tripSettledShares = tx.tripSettledShares,
                            )
                            val splitCount = tx.tripSplitWith?.split(",")?.count { it.isNotBlank() }?.coerceAtLeast(1) ?: 1
                            val initialShare = if (isBack) {
                                (if (tx.tripOwedMinor > 0L) tx.tripOwedMinor else tx.amountMinor) / splitCount
                            } else {
                                initialShares.entries.firstOrNull { it.key.equals(person.memberName, ignoreCase = true) }?.value
                                    ?: tx.tripOwedMinor.coerceIn(0L, tx.amountMinor)
                            }
                            val remainingShare = if (isBack || !tx.tripPaidBy.isNullOrBlank()) {
                                0L
                            } else {
                                remainingShares.entries.firstOrNull { it.key.equals(person.memberName, ignoreCase = true) }?.value ?: 0L
                            }
                            val settledShare = if (isBack || !tx.tripPaidBy.isNullOrBlank()) {
                                0L
                            } else {
                                TripSettlementEngine.settledMemberShares(tx.tripSettledShares)
                                    .entries
                                    .firstOrNull { it.key.equals(person.memberName, ignoreCase = true) }
                                    ?.value ?: 0L
                            }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable { if (remainingShare > 0L) actionTarget = Triple(person.memberName, tx, remainingShare) else onEditTransaction(tx) }
                                        .heightIn(min = 56.dp).padding(start = 16.dp, end = 8.dp),
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(tx.description.ifBlank { tx.categoryName ?: person.memberName }, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${LocalDate.ofEpochDay(tx.dateEpochDay).format(DateTimeFormatter.ofPattern("d MMM"))} · of ${MoneyFormat.formatCompact(tx.tripBillMinor, tx.currency, masked = privacyBlur)}",
                                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1,
                                        )
                                    }
                                    Text(
                                        (if (isBack) "+" else "") + MoneyFormat.format(initialShare, tx.currency, masked = privacyBlur),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                                        color = if (isBack) trackerColors.income else cs.onSurface, modifier = Modifier.padding(horizontal = 8.dp),
                                    )
                                    // The same width in every row, so the amounts line up.
                                    Box(Modifier.width(76.dp), contentAlignment = Alignment.CenterEnd) {
                                        if (remainingShare > 0L) TextButton(onClick = { onSettleExpenseForMember(person.memberName, tx.id, remainingShare) }) { Text("Settle", maxLines = 1) }
                                        else if (!isBack && tx.tripPaidBy.isNullOrBlank() && settledShare > 0L) TextButton(onClick = { onUndoExpenseForMember(person.memberName, tx.id) }) { Text("Undo", maxLines = 1) }
                                    }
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
private fun AmountBar(label: String, minor: Long, most: Long, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(50.dp))
        Box(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth((minor.toFloat() / most).coerceIn(0.03f, 1f)).height(7.dp).clip(CircleShape).background(color))
        }
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.width(92.dp))
    }
}
