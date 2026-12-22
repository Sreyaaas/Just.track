package com.justtrack.app.ui.home

import com.justtrack.app.ui.components.ModalBottomSheet
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.CatchUp
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.CatchUpState
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Fills in quiet days with the things you usually log, one tap each. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CatchUpSheet(
    state: CatchUpState,
    onAdd: (CatchUp.Regular, LocalDate) -> Unit,
    onUndoLast: () -> Unit,
    onSomethingElse: () -> Unit,
    onDismiss: () -> Unit,
) {
    val privacyBlur = LocalPrivacyBlur.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now() }
    val dayFmt = remember { DateTimeFormatter.ofPattern("EEE d") }
    var day by remember(state.days) { mutableStateOf(state.days.first()) }

    fun label(d: LocalDate) = when (d) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> d.format(dayFmt)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
        ) {
            Text("Catch up", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(
                text = if (state.days.size > 1) {
                    "Nothing logged since ${state.days.first().minusDays(1).format(dayFmt)}. Pick a day, then tap what you spent on."
                } else {
                    "Tap what you spent on."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.days.forEach { d ->
                    val count = state.added.count { it.day == d }
                    FilterChip(
                        selected = d == day,
                        onClick = { day = d },
                        label = { Text(if (count > 0) "${label(d)} · $count" else label(d)) },
                    )
                }
            }

            if (state.regulars.isEmpty()) {
                Text(
                    "Nothing you log often yet. Use Something else to add an entry.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column {
                state.regulars.forEach { regular ->
                    val addedHere = state.added.count { it.day == day && it.name == regular.name }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onAdd(regular, day) }
                            .padding(vertical = 6.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                regular.name.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                listOfNotNull(
                                    MoneyFormat.format(regular.amountMinor, regular.currency, masked = privacyBlur),
                                    regular.categoryName,
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (addedHere > 0) {
                            Text(
                                if (addedHere == 1) "Added" else "Added ×$addedHere",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }
                        FilledTonalIconButton(onClick = { onAdd(regular, day) }) {
                            Icon(
                                if (addedHere > 0) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = "Add ${regular.name} on ${label(day)}",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onSomethingElse) { Text("Something else") }
                if (state.added.isNotEmpty()) {
                    TextButton(onClick = onUndoLast) { Text("Undo last") }
                }
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(if (state.added.isEmpty()) "Nothing spent" else "Done")
                }
            }
        }
    }
}
