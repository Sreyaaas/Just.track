package com.justtrack.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.TrackerViewModel

/** "₹500 from Rahul came into…": pick the account, or that they paid the card. */
@Composable
fun PaybackDialog(
    prompt: TrackerViewModel.PaybackPrompt,
    accounts: List<AccountBalanceRow>,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val ordinary = accounts.filter { it.cardId == null }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${MoneyFormat.format(prompt.amountMinor, prompt.currency)} from ${prompt.person} came into") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "It goes into that account's balance. It isn't counted as income, since your spend already went down.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ordinary.forEach { account ->
                    Choice(account.name, Icons.Rounded.AccountBalance, selected = account.accountId == prompt.currentAccountId) { onPick(account.accountId) }
                }
                prompt.cardAccountId?.let { card ->
                    val name = accounts.firstOrNull { it.accountId == card }?.name ?: "my card"
                    Choice("Paid $name directly", Icons.Rounded.CreditCard, selected = prompt.currentAccountId == card) { onPick(card) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Keep as is") } },
    )
}

@Composable
private fun Choice(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal), modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = "Now", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
    }
}
