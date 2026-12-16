package com.justtrack.app.ui.cards

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.theme.LocalPrivacyBlur

/** The bank each card was last topped up from, so the next top-up starts there. */
private object TopUpMemory {
    private const val FILE = "card_topup"
    private const val CASH = -1L
    fun last(context: Context, cardId: Long): Long? =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getLong(cardId.toString(), 0L).takeIf { it != 0L }
    fun remember(context: Context, cardId: Long, accountId: Long?) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putLong(cardId.toString(), accountId ?: CASH).apply()
    fun isCash(id: Long?) = id == CASH
}

/**
 * Every top-up asks where the money came from: a bank account (its balance drops now, and rides on the card
 * don't take from it again), or cash. [amountMinor] fills the amount when a quick +₹ button was tapped.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopUpFromDialog(
    card: CardEntity,
    amountMinor: Long,
    accounts: List<AccountBalanceRow>,
    onDismiss: () -> Unit,
    onDone: (amountMinor: Long, fromAccountId: Long?) -> Unit,
) {
    val context = LocalContext.current
    val masked = LocalPrivacyBlur.current
    // Banks only: credit cards can't fill a metro card here, and the currency has to match.
    val banks = accounts.filter { it.cardId == null && it.currency.equals(card.currency, ignoreCase = true) }
    val last = remember(card.id) { TopUpMemory.last(context, card.id) }
    var from by remember(card.id) {
        mutableStateOf(if (TopUpMemory.isCash(last)) null else banks.firstOrNull { it.accountId == last }?.accountId ?: banks.firstOrNull()?.accountId)
    }
    var amount by remember(card.id) { mutableStateOf(if (amountMinor > 0L) MoneyFormat.formatPlainNumber(amountMinor) else "") }
    val minor = parseMinor(amount)?.takeIf { it > 0L }
    val bank = banks.firstOrNull { it.accountId == from }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Top up ${card.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.take(10) },
                    label = { Text("Amount (${MoneyFormat.symbolFor(card.currency).trim()})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Paid from", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    banks.forEach { acc ->
                        FilterChip(selected = from == acc.accountId, onClick = { from = acc.accountId }, label = { Text(acc.name) })
                    }
                    FilterChip(selected = from == null, onClick = { from = null }, label = { Text("Cash") })
                }
                Text(
                    when {
                        bank == null -> "Cash: no bank changes."
                        minor != null -> "${bank.name}: ${MoneyFormat.format(bank.currentBalanceMinor, bank.currency, masked = masked)} → " +
                            MoneyFormat.format(bank.currentBalanceMinor - minor, bank.currency, masked = masked)
                        else -> "Comes off ${bank.name} now. Rides on the card won't take from it again."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = minor != null, onClick = {
                TopUpMemory.remember(context, card.id, from)
                onDone(minor ?: return@TextButton, from)
            }) { Text("Top up") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
