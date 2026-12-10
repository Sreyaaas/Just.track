package com.justtrack.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.UndoEntry
import com.justtrack.app.data.local.UndoKind
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import kotlinx.coroutines.delay

/**
 * "Last 24 hours" card listing actions that can still be reverted. Renders nothing when empty.
 */
@Composable
fun RecentUndoStrip(
    title: String,
    entries: List<UndoEntry>,
    onUndo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return
    val privacyBlur = LocalPrivacyBlur.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            now = System.currentTimeMillis()
        }
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
            entries.forEachIndexed { index, entry ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                }
                val minutesLeft = ((entry.expiresAtMillis() - now) / 60_000L).coerceAtLeast(0L)
                val timeLeft = if (minutesLeft >= 60L) "${minutesLeft / 60L}h left" else "${minutesLeft}m left"
                val action = when (entry.kind) {
                    UndoKind.FRIEND_SETTLEMENT, UndoKind.TRIP_SETTLEMENT -> "Settled"
                    UndoKind.BILL_PAYMENT -> "Paid"
                    UndoKind.BILL_SKIP -> "Skipped"
                    UndoKind.REFUND -> "Got back"
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$action ${MoneyFormat.formatCompact(entry.amountMinor, entry.currency, masked = privacyBlur)} · $timeLeft",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onUndo(entry.id) }) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Undo", modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }
    }
}
