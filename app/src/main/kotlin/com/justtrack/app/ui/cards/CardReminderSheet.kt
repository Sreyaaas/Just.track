package com.justtrack.app.ui.cards

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardReminderStore
import com.justtrack.app.data.local.NudgeStore
import com.justtrack.app.domain.CardReminders
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.FieldLabel

/** Picks what to be reminded of about credit cards. Every change is kept right away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CardReminderSheet(cards: List<CardEntity>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(NudgeStore.enabled(context, NudgeStore.Extra.CARD_DUE)) }
    var choices by remember { mutableStateOf(CardReminderStore.load(context)) }
    fun change(to: CardReminders.Choices) {
        choices = to
        CardReminderStore.save(context, to)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(on) {
        if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    EditorSheet("Card reminders", onDismiss) {
        Toggle("Remind me about my credit cards", "In the evening, as a notification", on) {
            on = it
            NudgeStore.setEnabled(context, NudgeStore.Extra.CARD_DUE, it)
        }
        if (!on) return@EditorSheet
        Column {
            FieldLabel("Before a bill is due")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 7, 5, 3, 1, 0).forEach { day ->
                    val picked = day in choices.daysBefore
                    FilterChip(
                        selected = picked,
                        onClick = { change(choices.copy(daysBefore = if (picked) choices.daysBefore - day else choices.daysBefore + day)) },
                        label = { Text(if (day == 0) "On the day" else if (day == 1) "1 day" else "$day days") },
                    )
                }
            }
        }
        Column {
            FieldLabel("When this much of a limit is used")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null, 30, 50, 80, 90).forEach { percent ->
                    FilterChip(selected = choices.limitPercent == percent, onClick = { change(choices.copy(limitPercent = percent)) }, label = { Text(if (percent == null) "Never" else "$percent%") })
                }
            }
        }
        Column {
            Toggle("Bill is ready", "The day after the bill day", choices.billReady) { change(choices.copy(billReady = it)) }
            Toggle("Still not paid", "One day and three days after it was due", choices.ifUnpaid) { change(choices.copy(ifUnpaid = it)) }
            Toggle("Yearly fee", "A month and a week before, with what's left to spend to skip it", choices.fee) { change(choices.copy(fee = it)) }
        }
        if (cards.size > 1) {
            Column {
                FieldLabel("For these cards")
                cards.forEach { card ->
                    var quiet by remember(card.id) { mutableStateOf(CardReminderStore.isQuiet(context, card)) }
                    Toggle(card.name, null, !quiet) { quiet = !it; CardReminderStore.setQuiet(context, card, !it) }
                }
            }
        }
    }
}

@Composable
private fun Toggle(title: String, note: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 8.dp)) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = on, onCheckedChange = null)
    }
}
