package com.justtrack.app.ui.trips

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Send $tripName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Friends with just.track open the file to add these expenses to their copy of the trip. " +
                        "Send it again later and only new or changed expenses come through.",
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
        putExtra(Intent.EXTRA_TEXT, "$tripName expenses. Open this file with just.track to add them to your trip.")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Send $tripName"))
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TripImportSheet(
    state: TripImportState,
    onChooseMe: (String) -> Unit,
    onImport: (Set<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    val privacyBlur = LocalPrivacyBlur.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val file = state.file
    val shown = state.items.filter { it.status != ImportStatus.ALREADY_HERE && it.status != ImportStatus.NOT_YOURS }
    var picked by remember(state.me, state.items) {
        mutableStateOf(state.items.filter { it.suggested }.map { it.expense.key }.toSet())
    }
    val alreadyHere = state.items.count { it.status == ImportStatus.ALREADY_HERE }
    val notYours = state.items.count { it.status == ImportStatus.NOT_YOURS }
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
            Text(
                file.trip.name,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                "From ${file.senderName} · ${file.expenses.size} ${if (file.expenses.size == 1) "expense" else "expenses"}",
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

            if (state.me != null) {
                HorizontalDivider()
                if (shown.isEmpty()) {
                    Text(
                        "You already have everything in this file.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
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
                val footnote = buildList {
                    if (alreadyHere > 0) add("$alreadyHere already on this phone")
                    if (notYours > 0) add("$notYours between others, left out")
                    add("Deleted expenses aren't removed here")
                }.joinToString(" · ")
                Text(
                    footnote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    enabled = state.me != null && picked.isNotEmpty(),
                    onClick = { onImport(picked) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (picked.isEmpty()) "Add" else "Add ${picked.size}")
                }
            }
        }
    }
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
    val paidByMe = exp.paidBy.equals(me, ignoreCase = true)
    val myShare = exp.shares.entries.firstOrNull { it.key.equals(me, ignoreCase = true) }?.value
    val detail = buildString {
        append(dateLabel)
        append(" · ")
        if (paidByMe) {
            append("you paid")
        } else {
            append("${exp.paidBy} paid")
            if (myShare != null) append(", your share ${MoneyFormat.format(myShare, exp.currency, masked = masked)}")
        }
        when (item.status) {
            ImportStatus.UPDATED -> append(" · changed")
            ImportStatus.MAYBE_DUPLICATE -> append(" · you may have this already")
            else -> Unit
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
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
                color = if (item.status == ImportStatus.MAYBE_DUPLICATE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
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
