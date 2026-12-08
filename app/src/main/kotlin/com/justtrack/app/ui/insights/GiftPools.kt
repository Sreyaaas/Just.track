package com.justtrack.app.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.GiftPool
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.math.BigDecimal
import java.math.RoundingMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GiftPoolDialog(
    currency: String,
    knownFriends: List<String>,
    onDismiss: () -> Unit,
    onCreate: (name: String, totalMinor: Long, friends: List<String>, includeMe: Boolean) -> Unit,
) {
    val privacyBlur = LocalPrivacyBlur.current
    var name by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var friendDraft by remember { mutableStateOf("") }
    var friends by remember { mutableStateOf(listOf<String>()) }
    var includeMe by remember { mutableStateOf(true) }

    val totalMinor = priceText.trim().replace(",", "").toBigDecimalOrNull()
        ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong() ?: 0L
    val shares = GiftPool.split(totalMinor, friends, includeMe)
    val suggestions = knownFriends.filter { known -> friends.none { it.equals(known, ignoreCase = true) } }.take(6)

    fun addDraft() {
        val clean = friendDraft.trim()
        if (clean.isNotEmpty() && friends.none { it.equals(clean, ignoreCase = true) }) friends = friends + clean
        friendDraft = ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gift pool") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(
                    "You buy the gift, friends chip in. Each share shows up in settle-up.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("What for") },
                    placeholder = { Text("Riya's birthday") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Gift price") },
                    prefix = { Text(MoneyFormat.symbolFor(currency)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = friendDraft,
                    onValueChange = { friendDraft = it },
                    label = { Text("Add a friend") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addDraft() }),
                    trailingIcon = {
                        if (friendDraft.isNotBlank()) TextButton(onClick = { addDraft() }) { Text("Add") }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (friends.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        friends.forEach { friend ->
                            InputChip(
                                selected = true,
                                onClick = { friends = friends - friend },
                                label = { Text(friend) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove $friend", modifier = Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
                if (suggestions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestions.forEach { known ->
                            SuggestionChip(onClick = { friends = friends + known }, label = { Text("+ $known") })
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("I'm chipping in too", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = includeMe, onCheckedChange = { includeMe = it })
                }
                if (shares.isNotEmpty()) {
                    val each = shares.values.max()
                    val mine = totalMinor - shares.values.sum()
                    Text(
                        buildString {
                            append("${MoneyFormat.format(each, currency, masked = privacyBlur)} each from ${shares.size} ${if (shares.size == 1) "friend" else "friends"}")
                            if (includeMe) append(" · your part ${MoneyFormat.format(mine, currency, masked = privacyBlur)}")
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && shares.isNotEmpty(),
                onClick = { onCreate(name.trim(), totalMinor, friends, includeMe) },
            ) { Text("Start") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun GiftPoolCard(
    pool: GiftPool,
    onMarkPaid: (member: GiftPool.Member) -> Unit,
) {
    val privacyBlur = LocalPrivacyBlur.current
    val trackerColors = LocalTrackerColors.current
    fun money(minor: Long) = MoneyFormat.format(minor, pool.currency, masked = privacyBlur)
    val paidCount = pool.members.count { it.paid }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(pool.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text(
                        "${money(pool.collectedMinor)} of ${money(pool.owedMinor)} in · $paidCount of ${pool.members.size} paid",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(money(pool.totalMinor), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
            LinearProgressIndicator(
                progress = { if (pool.owedMinor > 0L) pool.collectedMinor.toFloat() / pool.owedMinor else 0f },
                color = trackerColors.income,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
            pool.members.forEach { member ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(member.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            if (member.paid) "Paid ${money(member.shareMinor)}" else "${money(member.leftMinor)} to go",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (member.paid) trackerColors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!member.paid) {
                        PaymentRequestAction(
                            friend = member.name,
                            amountMinor = member.leftMinor,
                            currency = pool.currency,
                            friendOwesYou = true,
                            note = pool.name,
                        )
                        TextButton(onClick = { onMarkPaid(member) }) { Text("Mark paid") }
                    }
                }
            }
        }
    }
}
