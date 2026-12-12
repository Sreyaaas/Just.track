package com.justtrack.app.ui.trips

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.needsSharers
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** A quiet line for bills a friend paid that don't say who shared them. Nothing when there are none. */
@Composable
internal fun NeedsSharersLine(
    transactions: List<TransactionDetailRow>,
    privacyBlur: Boolean,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    val rows = remember(transactions) { transactions.filter { it.needsSharers } }
    var listOpen by remember { mutableStateOf(false) }
    if (rows.isEmpty()) return

    if (listOpen) {
        val dayFmt = remember { DateTimeFormatter.ofPattern("d MMM") }
        AlertDialog(
            onDismissRequest = { listOpen = false },
            title = { Text("Who shared these?") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(rows, key = { it.id }) { tx ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onEditTransaction(tx) }
                                .padding(vertical = 8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    tx.description.ifBlank { tx.categoryName ?: "Expense" },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${LocalDate.ofEpochDay(tx.dateEpochDay).format(dayFmt)} · ${tx.tripPaidBy} paid",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            com.justtrack.app.ui.components.ViaBadge(tx.via)
                            Text(
                                MoneyFormat.format(tx.amountMinor, tx.currency, masked = privacyBlur),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { listOpen = false }) { Text("Done") } },
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { if (rows.size == 1) onEditTransaction(rows.single()) else listOpen = true }
            .padding(horizontal = 6.dp, vertical = 8.dp),
    ) {
        Text(
            text = if (rows.size == 1) "1 expense needs who shared it" else "${rows.size} expenses need who shared them",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}
