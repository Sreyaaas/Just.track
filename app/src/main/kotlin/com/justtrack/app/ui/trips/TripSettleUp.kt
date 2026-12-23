package com.justtrack.app.ui.trips

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.PaymentStore
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PayService
import com.justtrack.app.domain.SimplifiedTransfer
import com.justtrack.app.domain.TripGroup
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.ui.insights.PaymentRequestAction
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** What the trip screen can do to settle up. An empty name is you. */
class TripSettleActions(
    val onPaid: (from: String, to: String, amountMinor: Long) -> Unit = { _, _, _ -> },
    val onRemovePayment: (key: Long) -> Unit = {},
    val onRemoveSettled: (member: String) -> Unit = {},
    val onThroughYou: (Boolean) -> Unit = {},
    val onLeftEarly: (member: String, gone: Boolean) -> Unit = { _, _ -> },
    val onRename: (from: String, to: String) -> Unit = { _, _ -> },
    val onBetween: SaveTripBills = { _, _, _, _ -> },
    val accounts: List<PayFrom> = emptyList(),
    val onCashBill: (key: Long, fromCash: Boolean) -> Unit = { _, _ -> },
)

internal fun pays(from: String, to: String): String = when {
    from == TripGroup.YOU -> "You pay $to"
    to == TripGroup.YOU -> "$from pays you"
    else -> "$from pays $to"
}

private fun paid(from: String, to: String): String =
    "${from.ifEmpty { "You" }} paid ${if (to == TripGroup.YOU) "you" else to}"

/** Where to pay someone, for the shared summary. An empty name is you. */
internal fun payIdFor(context: Context, name: String): String? =
    if (name == TripGroup.YOU) {
        PaymentStore.handle(context)?.takeIf { PaymentStore.service(context) == PayService.UPI }
    } else {
        PaymentStore.friendPayTo(context, name)
    }

/** Who should pay whom, and what has been paid so far. */
@Composable
internal fun TripSettleUpCard(
    trip: TripSummary,
    currency: String,
    privacyBlur: Boolean,
    throughYou: Boolean,
    actions: TripSettleActions,
) {
    val group = trip.group
    val transfers = remember(group, throughYou) { group.transfers(throughYou) }
    var marking by remember { mutableStateOf<SimplifiedTransfer?>(null) }
    var removing by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val dayFmt = remember { DateTimeFormatter.ofPattern("d MMM") }
    var sharing by remember { mutableStateOf(false) }
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = privacyBlur)

    if (sharing && transfers.isNotEmpty()) ShareSettleUpSheet(trip.tripName, transfers, currency) { sharing = false }

    marking?.let { transfer ->
        MarkPaidDialog(
            transfer = transfer,
            tripName = trip.tripName,
            currency = currency,
            onDismiss = { marking = null },
            onConfirm = { minor ->
                actions.onPaid(transfer.from, transfer.to, minor)
                marking = null
            },
        )
    }
    removing?.let { (label, remove) ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove this payment?") },
            text = { Text(label) },
            confirmButton = {
                TextButton(onClick = {
                    remove()
                    removing = null
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Settle up", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                if (transfers.isNotEmpty()) TextButton(onClick = { sharing = true }) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Share", modifier = Modifier.padding(start = 8.dp))
                }
            }
            if (transfers.isEmpty()) {
                Text(
                    "Everyone is settled up",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            transfers.forEach { transfer -> TransferRow(transfer, money(transfer.amountMinor)) { marking = transfer } }
            if (group.friends.size >= 2) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Settle through you", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = throughYou, onCheckedChange = actions.onThroughYou)
                }
            }
            val settled = group.settledWithYou.filterValues { it > 0L }
            // Someone's own part of the trip cash is on its card; nobody was paid.
            val made = group.payments.filterNot { it.fromName.equals(it.toName, ignoreCase = true) }
            if (made.isNotEmpty() || settled.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Text("Paid", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                made.forEach { payment ->
                    val who = paid(payment.fromName, payment.toName)
                    PaidRow(
                        who = who,
                        detail = LocalDate.ofEpochDay(payment.dateEpochDay).format(dayFmt) + if (com.justtrack.app.domain.TripCash.isCash(payment.note)) " · ${payment.note}" else "",
                        amount = money(payment.amountMinor),
                        onRemove = { removing = "$who ${money(payment.amountMinor)}" to { actions.onRemovePayment(payment.createdAtMillis) } },
                    )
                }
                settled.forEach { (name, minor) ->
                    val who = paid(name, TripGroup.YOU)
                    PaidRow(
                        who = who,
                        detail = "On bills you paid",
                        amount = money(minor),
                        onRemove = { removing = "$who ${money(minor)}" to { actions.onRemoveSettled(name) } },
                    )
                }
            }
        }
    }
}

/** One payment that would settle things: a face, the money on its way, and the other face. */
@Composable
private fun TransferRow(transfer: SimplifiedTransfer, amount: String, onPaid: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(20.dp), color = cs.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Face(transfer.from, 44.dp)
                Box(Modifier.weight(1f).padding(horizontal = 8.dp).height(44.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                        val y = size.height / 2; val s = 2.5.dp.toPx(); val tip = 7.dp.toPx(); val end = size.width - s
                        drawLine(cs.outline, androidx.compose.ui.geometry.Offset(s, y), androidx.compose.ui.geometry.Offset(end, y), s, androidx.compose.ui.graphics.StrokeCap.Round, androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(1f, 3.2f * s)))
                        drawLine(cs.outline, androidx.compose.ui.geometry.Offset(end - tip, y - tip), androidx.compose.ui.geometry.Offset(end, y), s, androidx.compose.ui.graphics.StrokeCap.Round)
                        drawLine(cs.outline, androidx.compose.ui.geometry.Offset(end - tip, y + tip), androidx.compose.ui.geometry.Offset(end, y), s, androidx.compose.ui.graphics.StrokeCap.Round)
                    }
                    Text(
                        amount, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = cs.onPrimary, maxLines = 1,
                        modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape).background(cs.primary).padding(horizontal = 14.dp, vertical = 5.dp),
                    )
                }
                Face(transfer.to, 44.dp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(pays(transfer.from, transfer.to), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onPaid) { Text("Mark paid") }
            }
        }
    }
}

@Composable
private fun PaidRow(who: String, detail: String, amount: String, onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(who, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(amount, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
        IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Remove payment",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun MarkPaidDialog(
    transfer: SimplifiedTransfer,
    tripName: String,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    var input by remember(transfer) { mutableStateOf(MoneyFormat.formatPlainNumber(transfer.amountMinor)) }
    val minor = runCatching {
        BigDecimal(input.trim().replace(",", "")).multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }.getOrNull() ?: 0L
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pays(transfer.from, transfer.to)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (transfer.from == TripGroup.YOU || transfer.to == TripGroup.YOU) {
                    PaymentRequestAction(
                        friend = transfer.from.ifEmpty { transfer.to },
                        amountMinor = minor,
                        currency = currency,
                        friendOwesYou = transfer.to == TripGroup.YOU,
                        note = tripName,
                    )
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Amount paid (${MoneyFormat.symbolFor(currency)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { Button(enabled = minor > 0L, onClick = { onConfirm(minor) }) { Text("Mark paid") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
