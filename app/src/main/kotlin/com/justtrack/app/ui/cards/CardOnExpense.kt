package com.justtrack.app.ui.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.domain.Cards
import com.justtrack.app.domain.CreditDesign
import com.justtrack.app.domain.MetroDesign
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors

/** Everything the expense sheet needs to know about cards. */
data class CardsForExpense(
    val cards: List<Cards.WithBalance> = emptyList(),
    val coupons: List<CouponEntity> = emptyList(),
    /** Whether the last expense like this came off the card. */
    val usedLastTime: (CardEntity) -> Boolean = { false },
    val onTopUp: (CardEntity, Long) -> Unit = { _, _ -> },
)

/** "Deduct from metro card", with what's on it and what will be left. */
@Composable
internal fun DeductFromCard(
    held: Cards.WithBalance,
    amountMinor: Long,
    /** What this expense already took off the card, when it's being edited. */
    alreadyTakenMinor: Long,
    ticked: Boolean,
    onTick: (Boolean) -> Unit,
    onTopUp: (Long) -> Unit,
) {
    val card = held.card
    val masked = LocalPrivacyBlur.current
    var toppingUp by remember(card.id) { mutableStateOf(false) }
    var other by remember(card.id) { mutableStateOf(false) }
    val before = held.balanceMinor + alreadyTakenMinor
    val after = before - amountMinor
    val short = ticked && after < 0L
    fun money(minor: Long) = MoneyFormat.format(minor, card.currency, masked = masked)

    if (other) TopUpDialog(card, { other = false }) { onTopUp(it); other = false; toppingUp = false }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (ticked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .toggleable(value = ticked, role = Role.Checkbox, onValueChange = onTick)
                        .padding(vertical = 10.dp),
                ) {
                    Checkbox(checked = ticked, onCheckedChange = null, modifier = Modifier.padding(horizontal = 12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Deduct from ${card.name}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(Modifier.width(6.dp))
                            TinyCard(card)
                        }
                        Text(
                            when {
                                short -> "${money(before)} on it, ${money(-after)} short"
                                ticked && amountMinor > 0L -> "${money(before)} on it, ${money(after)} after this"
                                else -> "${money(before)} on it"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (short || held.isLow) LocalTrackerColors.current.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(onClick = { toppingUp = !toppingUp }) { Text("Top up") }
            }
            AnimatedVisibility(visible = toppingUp) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 12.dp, bottom = 4.dp),
                ) {
                    TOP_UPS.forEach { amount ->
                        AssistChip(onClick = { onTopUp(amount); toppingUp = false }, label = { Text("+${MoneyFormat.format(amount, card.currency)}") })
                    }
                    AssistChip(onClick = { other = true }, label = { Text("Other") })
                }
            }
        }
    }
}

/** A little card with its picture on it. */
@Composable
private fun TinyCard(card: CardEntity) {
    val design = MetroDesign.of(card)
    if (design != null) {
        MetroPicture(design, Modifier.size(width = 33.dp, height = 21.dp).clip(RoundedCornerShape(4.dp)))
        return
    }
    if (card.kind == CardKind.CREDIT) {
        CreditPicture(CreditDesign.of(card) ?: CreditDesign.PLAIN, Modifier.size(width = 33.dp, height = 21.dp).clip(RoundedCornerShape(4.dp)))
        return
    }
    val icon = card.kind.icon
    Surface(shape = RoundedCornerShape(5.dp), color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp).size(13.dp))
    }
}

/** A bank card or coupons worth using for this. */
@Composable
internal fun WorthUsing(card: CardEntity?, coupons: List<CouponEntity>, onPick: (CardEntity) -> Unit = {}) {
    val lines = listOfNotNull(card?.let { it.kind.icon to (if (it.tip.isEmpty()) "Pay with ${it.name}" else "Pay with ${it.name}: ${it.tip}") }) +
        coupons.take(2).map { coupon ->
            Icons.Rounded.ConfirmationNumber to ("You have: ${coupon.title}" + if (coupon.code.isEmpty()) "" else " (${coupon.code})")
        }
    if (lines.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
        lines.forEachIndexed { i, (icon, text) ->
            val credit = card?.takeIf { i == 0 && it.accountId != null }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = if (credit != null) Modifier.clickable { onPick(credit) }.padding(vertical = 8.dp) else Modifier) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
