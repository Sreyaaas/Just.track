package com.justtrack.app.ui.trips

import com.justtrack.app.ui.components.ModalBottomSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.domain.tripShareMinor
import com.justtrack.app.ui.components.SpendVia
import com.justtrack.app.ui.components.ViaMark
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** A trip entry, to look at: who paid, everyone's share and who still owes. Edit is at the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TripEntryCard(
    tx: TransactionDetailRow,
    masked: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onSettle: (member: String, owedMinor: Long) -> Unit,
    onUndo: (member: String) -> Unit,
) {
    val colors = LocalTrackerColors.current
    fun money(minor: Long) = MoneyFormat.format(minor, tx.currency, masked = masked)
    val catColor = tx.categoryColorHex?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    val via = SpendVia.of(tx.via)
    val shares = TripSettlementEngine.initialMemberShares(tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, tx.tripPaidBy)
    val left = TripSettlementEngine.remainingMemberShares(tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, tx.tripPaidBy, tx.tripSettledShares)
    val total = if (tx.type == TransactionType.EXPENSE && tx.tripPaidBy.isNullOrBlank()) tx.amountMinor + tx.tripSettledMinor else tx.amountMinor

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(46.dp).clip(CircleShape).background(catColor.copy(alpha = 0.18f))) {
                    Icon(CategoryIconCatalog.iconFor(tx.categoryIconKey), contentDescription = null, tint = catColor, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tx.description.ifBlank { tx.categoryName ?: "Entry" }, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(
                            LocalDate.ofEpochDay(tx.dateEpochDay).format(DateTimeFormatter.ofPattern("d MMM yyyy")),
                            tx.categoryName,
                            tx.accountName.takeIf { tx.tripPaidBy.isNullOrBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (via != null) {
                    ViaMark(via, 26.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(money(total), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            }

            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val payer = tx.tripPaidBy?.takeIf { it.isNotBlank() }
                    Text(if (payer == null) "You paid" else "$payer paid", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    if (tx.type == TransactionType.EXPENSE) {
                        Text("Your share ${money(tx.tripShareMinor)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (shares.isNotEmpty()) {
                Text("Split", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        shares.entries.forEachIndexed { i, (member, share) ->
                            val owes = left.entries.firstOrNull { it.key.equals(member, ignoreCase = true) }?.value ?: 0L
                            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(member, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                    Text(
                                        if (owes > 0L) "Owes ${money(owes)} of ${money(share)}" else "Paid back ${money(share)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (owes > 0L) colors.expense else colors.income,
                                    )
                                }
                                if (owes > 0L) {
                                    FilledTonalButton(onClick = { onSettle(member, owes) }) { Text("Settle") }
                                } else {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Paid back", tint = colors.income, modifier = Modifier.size(20.dp))
                                    TextButton(onClick = { onUndo(member) }) { Text("Undo") }
                                }
                            }
                        }
                    }
                }
            }

            // A friend's bill: who it was for. Nothing to settle here, since it isn't owed to you.
            val friend = tx.tripPaidBy?.trim()?.takeIf { it.isNotEmpty() && tx.type == TransactionType.EXPENSE }
            if (friend != null) {
                val known = com.justtrack.app.domain.FriendPaidSplit.isComplete(tx.amountMinor, tx.tripOwedMinor, tx.tripSplitShares)
                val all = buildMap {
                    if (tx.tripOwedMinor > 0L) put("", tx.tripOwedMinor)
                    if (known) putAll(com.justtrack.app.domain.TripSplitCodec.decodeShares(tx.tripSplitShares))
                }
                Text(if (known) "Who it was for" else "Who else shared it isn't known. Tap Edit to say.", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (known) Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        all.forEach { (name, minor) ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Face(name, 30.dp)
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(name.ifEmpty { "You" }, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                    Text(
                                        if (name.equals(friend, true)) "Their own part" else if (name.isEmpty()) "You owe $friend this" else "Owes $friend this",
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(money(minor), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }
            }

            OutlinedButton(onClick = onEdit, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Edit")
            }
        }
    }
}
