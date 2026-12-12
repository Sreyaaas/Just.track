package com.justtrack.app.ui.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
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

/**
 * "Pay with the metro card", as a small card-shaped chip: its picture, what's on it, and a tick
 * when it's used. Topping up is in its little + menu.
 */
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
    var topUpMenu by remember(card.id) { mutableStateOf(false) }
    var other by remember(card.id) { mutableStateOf(false) }
    val before = held.balanceMinor + alreadyTakenMinor
    val after = before - amountMinor
    val short = ticked && after < 0L
    fun money(minor: Long) = MoneyFormat.format(minor, card.currency, masked = masked)
    val colors = LocalTrackerColors.current

    if (other) TopUpDialog(card, { other = false }) { onTopUp(it); other = false }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (ticked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (ticked) 1.5.dp else 1.dp, if (ticked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .toggleable(value = ticked, role = Role.Checkbox, onValueChange = onTick)
                    .padding(start = 6.dp, top = 5.dp, bottom = 5.dp, end = 2.dp),
            ) {
                Box {
                    TinyCard(card)
                    if (ticked) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "Paying with ${card.name}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp).size(13.dp)
                                .background(MaterialTheme.colorScheme.surface, CircleShape),
                        )
                    }
                }
                Column {
                    Text(
                        card.name,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 110.dp),
                    )
                    Text(
                        when {
                            short -> "${money(-after)} short"
                            ticked && amountMinor > 0L -> "${money(after)} left"
                            else -> money(before)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (short || held.isLow) colors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box {
                IconButton(onClick = { topUpMenu = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "Top up ${card.name}", modifier = Modifier.size(16.dp))
                }
                DropdownMenu(expanded = topUpMenu, onDismissRequest = { topUpMenu = false }) {
                    TOP_UPS.forEach { amount ->
                        DropdownMenuItem(text = { Text("Top up +${MoneyFormat.format(amount, card.currency)}") }, onClick = { onTopUp(amount); topUpMenu = false })
                    }
                    DropdownMenuItem(text = { Text("Other amount") }, onClick = { other = true; topUpMenu = false })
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
