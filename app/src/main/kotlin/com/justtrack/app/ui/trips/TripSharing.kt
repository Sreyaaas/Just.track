package com.justtrack.app.ui.trips

import com.justtrack.app.ui.components.ModalBottomSheet
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.justtrack.app.domain.ImportItem
import com.justtrack.app.domain.ImportStatus
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.SharedExpense
import com.justtrack.app.ui.TripImportState
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Asks for your name as the others know you, then sends the trip file. */
@Composable
fun SendTripDialog(
    tripName: String,
    initialName: String,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit,
    /** More that can go along: the trip's tickets. */
    extra: @Composable () -> Unit = {},
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Send $tripName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Friends open the file in just.track and pick what to add. It isn't live, so send it again after changes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Your name in this trip") },
                    supportingText = { Text("As the others have you in their trip") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                extra()
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = { onSend(name.trim()) }) { Text("Send") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

fun shareTripFile(context: Context, fileName: String, contents: String, tripName: String) {
    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    val file = File(dir, fileName)
    file.writeText(contents, Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "$tripName update. Open this file with just.track.")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    com.justtrack.app.ui.theme.Buzz.sending(context)
    context.startActivity(Intent.createChooser(send, "Send $tripName"))
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TripImportSheet(
    state: TripImportState,
    onChooseMe: (String) -> Unit,
    onImport: (Set<Long>, Set<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    val privacyBlur = LocalPrivacyBlur.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val file = state.file
    val shown = state.items.filter { it.status != ImportStatus.ALREADY_HERE }.sortedBy { it.status.ordinal }
    var picked by remember(state.me, state.items) {
        mutableStateOf(state.items.filter { it.suggested }.map { it.expense.key }.toSet())
    }
    // They picked these to send you, so they come in unless you say no.
    var ticketsPicked by remember(state.tickets) { mutableStateOf(state.tickets.map { it.id }.toSet()) }
    val alreadyHere = state.items.count { it.status == ImportStatus.ALREADY_HERE }
    val dayFmt = remember { DateTimeFormatter.ofPattern("d MMM") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
        ) {
            // Scrolls on its own, so the buttons are always in reach.
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Text(
                file.trip.name,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                "From ${file.senderName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text("Which one is you?", style = MaterialTheme.typography.labelLarge)
            if (state.choices.isEmpty()) {
                Text(
                    "This trip has no one else in it, so there's nothing to add.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.choices.forEach { name ->
                    FilterChip(
                        selected = state.me.equals(name, ignoreCase = true),
                        onClick = { onChooseMe(name) },
                        label = { Text(name) },
                    )
                }
            }

            state.hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            if (state.me != null) {
                HorizontalDivider()
                if (shown.isEmpty()) {
                    Text(
                        if (state.tickets.isEmpty()) "You already have everything in this file." else "You already have all the bills in this file.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    val bills = shown.filter { it.payment == null && it.status == ImportStatus.NEW }
                    val myTotal = bills.sumOf { b -> b.expense.shareOf(state.me) ?: 0L }
                    val cur = shown.first().expense.currency
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(changeCount(shown), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            if (bills.isNotEmpty()) {
                                Text(
                                    "Your share of the new bills: ${MoneyFormat.format(myTotal, cur, masked = privacyBlur)}. Bills others paid add only your share to your spending and don't touch your accounts.",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            bills.take(4).forEach { b ->
                                val e = b.expense
                                val share = e.shareOf(state.me)
                                Text(
                                    "${e.note.ifBlank { e.category ?: "Expense" }} ${MoneyFormat.format(e.totalMinor, e.currency, masked = privacyBlur)} (${if (e.paidBy.equals(state.me, true)) "you paid" else "${e.paidBy} paid"})" +
                                        (share?.let { ", yours ${MoneyFormat.format(it, e.currency, masked = privacyBlur)}" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (bills.size > 4) Text("and ${bills.size - 4} more", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    // What would be lost here is said up front, never only inside the list.
                    val held = shown.filter { it.held }
                    val overwrites = shown.filter { it.status == ImportStatus.DELETED || it.status == ImportStatus.UPDATED }
                    val gone = overwrites.count { it.status == ImportStatus.DELETED && it.expense.key in picked }
                    val changed = overwrites.count { it.status == ImportStatus.UPDATED && it.expense.key in picked }
                    state.sameNameOnly?.let {
                        Text(
                            "You already have a trip called $it, and none of its bills are in this one. If they're different trips, cancel and rename yours first.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (state.unknownSender) Text(
                        "Nobody in your trip is called ${file.senderName}. If you have them under another name, ask them to send it again with that name.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                    )
                    if (held.isNotEmpty()) {
                        val dels = held.count { it.status == ImportStatus.DELETED }
                        val edits = held.size - dels
                        val what = listOfNotNull("delete $dels".takeIf { dels > 0 }, "change $edits".takeIf { edits > 0 }).joinToString(" and ")
                        Text(
                            "${file.senderName}'s copy would $what of the bills you have. That's a lot at once, so none of those are ticked. Check with them, then tick what's right.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                        )
                    }
                    // Always there once something could be lost, so ticking a row never moves the others under your finger.
                    if (overwrites.isNotEmpty()) Text(
                        "Ticked: $gone to delete, $changed to change",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    var details by remember(state.me, state.items) { mutableStateOf(overwrites.isNotEmpty()) }
                    TextButton(onClick = { details = !details }) { Text(if (details) "Hide details" else "Review one by one") }
                    if (details) LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(shown, key = { it.expense.key }) { item ->
                            ImportRow(
                                item = item,
                                me = state.me,
                                checked = item.expense.key in picked,
                                dateLabel = LocalDate.ofEpochDay(item.expense.dateEpochDay).format(dayFmt),
                                masked = privacyBlur,
                                onToggle = {
                                    picked = if (item.expense.key in picked) picked - item.expense.key else picked + item.expense.key
                                },
                            )
                        }
                    }
                }
                if (state.tickets.isNotEmpty()) {
                    Text(if (state.tickets.size == 1) "1 ticket for your wallet" else "${state.tickets.size} tickets for your wallet", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    com.justtrack.app.ui.tickets.TicketTicks(state.tickets, ticketsPicked) { ticketsPicked = it }
                }
                val footnote = buildList {
                    if (alreadyHere > 0) add("$alreadyHere already on this phone")
                    if (shown.isNotEmpty()) add("You can undo this for a week from the trip's menu")
                    add("Not live: this is the trip as it was when ${file.senderName} sent it")
                }.joinToString(" · ")
                Text(
                    footnote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    enabled = state.me != null && (picked.isNotEmpty() || ticketsPicked.isNotEmpty()),
                    onClick = { onImport(picked, ticketsPicked) },
                    modifier = Modifier.weight(1f),
                ) {
                    val onlyNew = shown.none { it.expense.key in picked && it.status != ImportStatus.NEW }
                    val word = if (onlyNew) "Add" else "Update"
                    val total = picked.size + ticketsPicked.size
                    Text(if (total == 0) word else if (total == shown.size + state.tickets.size) "$word all $total" else "$word $total")
                }
            }
        }
    }
}

private fun changeCount(items: List<ImportItem>): String {
    fun count(vararg statuses: ImportStatus) = items.count { it.status in statuses }
    return listOf(
        count(ImportStatus.NEW) to "new",
        count(ImportStatus.UPDATED, ImportStatus.KEPT) to "changed",
        count(ImportStatus.DELETED) to "deleted",
        count(ImportStatus.DELETED_HERE) to "you deleted",
        count(ImportStatus.MAYBE_DUPLICATE) to "maybe already here",
    ).filter { it.first > 0 }.joinToString(", ") { "${it.first} ${it.second}" }
}

/** What this phone has now, for the parts that are different. */
private fun changedFrom(was: SharedExpense, now: SharedExpense, masked: Boolean): String {
    val parts = buildList {
        if (was.totalMinor != now.totalMinor) add(MoneyFormat.format(was.totalMinor, was.currency, masked = masked))
        if (was.dateEpochDay != now.dateEpochDay) add(LocalDate.ofEpochDay(was.dateEpochDay).format(DateTimeFormatter.ofPattern("d MMM")))
        if (was.note.trim() != now.note.trim()) add(was.note.ifBlank { "no note" })
        if (!was.paidBy.equals(now.paidBy, ignoreCase = true)) add("${was.paidBy} paid")
    }
    return if (parts.isEmpty() && now.cash != null && now.cash != was.cash) (if (now.cash == true) " to paid from trip cash" else " to not from trip cash")
    else if (parts.isEmpty()) " who shared it" else " from ${parts.joinToString(", ")}"
}

@Composable
private fun ImportRow(
    item: ImportItem,
    me: String,
    checked: Boolean,
    dateLabel: String,
    masked: Boolean,
    onToggle: () -> Unit,
) {
    val exp = item.expense
    val was = item.was
    val paidByMe = exp.paidBy.equals(me, ignoreCase = true)
    val myShare = exp.shares.entries.firstOrNull { it.key.equals(me, ignoreCase = true) }?.value
    val detail = buildString {
        append(dateLabel)
        append(" · ")
        if (item.payment != null) {
            append("payment")
        } else if (paidByMe) {
            append("you paid")
        } else {
            append("${exp.paidBy} paid")
            if (myShare != null) append(", your share ${MoneyFormat.format(myShare, exp.currency, masked = masked)}")
        }
        when (item.status) {
            ImportStatus.UPDATED -> append(" · changed${was?.let { changedFrom(it, exp, masked) }.orEmpty()}")
            ImportStatus.DELETED -> append(" · deleted by them")
            ImportStatus.DELETED_HERE -> append(" · you deleted this")
            ImportStatus.KEPT -> append(" · changed, but already paid back here")
            ImportStatus.MAYBE_DUPLICATE -> append(" · you may have this already")
            else -> Unit
        }
    }
    val warn = item.status == ImportStatus.MAYBE_DUPLICATE || item.status == ImportStatus.DELETED
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = item.selectable, onClick = onToggle)
            .padding(vertical = 4.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() }, enabled = item.selectable)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                exp.note.ifBlank { exp.category ?: "Expense" },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
        Text(
            MoneyFormat.format(exp.totalMinor, exp.currency, masked = masked),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
