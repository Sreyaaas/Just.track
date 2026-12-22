package com.justtrack.app.ui.wishlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.WishPayments
import com.justtrack.app.ui.components.BrandLogoImage
import com.justtrack.app.ui.components.SlimSearch
import com.justtrack.app.ui.components.brandLogoFor
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors

/** "₹500 less than the tag said", or nothing when it's the same or can't be compared. */
@Composable
internal fun priceMoved(tagMinor: Long, paidMinor: Long, currency: String): String? {
    val by = paidMinor - tagMinor
    if (tagMinor <= 0L || by == 0L) return null
    return MoneyFormat.format(kotlin.math.abs(by), currency, masked = LocalPrivacyBlur.current) + if (by < 0L) " less than your list said" else " more than your list said"
}

/** A payment you logged, on one line. */
@Composable
internal fun PaymentRow(tx: TransactionDetailRow, note: String? = null, cheaper: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 9.dp)) {
        val brand = brandLogoFor(tx.description)
        val color = tx.categoryColorHex?.let { Color(it) } ?: cs.primary
        if (brand != null) BrandLogoImage(brand, 38.dp)
        else Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp).clip(CircleShape).background(color.copy(alpha = 0.16f))) {
            Icon(CategoryIconCatalog.iconFor(tx.categoryIconKey), contentDescription = null, tint = color, modifier = Modifier.size(19.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(tx.description.ifBlank { tx.categoryName ?: "Payment" }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${dayText(tx.dateEpochDay)}, ${tx.accountName}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = if (cheaper) LocalTrackerColors.current.income else cs.onSurfaceVariant)
        }
        Text(MoneyFormat.format(tx.amountMinor, tx.currency, masked = LocalPrivacyBlur.current), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
    }
}

/** Pick the payment that bought it. The likeliest ones are on top; search reaches everything you've logged. */
@Composable
internal fun PickPayment(item: WishlistItemEntity, rows: List<TransactionDetailRow>, onDismiss: () -> Unit, onPick: (TransactionDetailRow) -> Unit) {
    var query by remember { mutableStateOf("") }
    val found = remember(item, rows, query) { WishPayments.find(item, rows, today(), query).take(if (query.isBlank()) 12 else 30) }
    EditorSheet("Which payment was it?", onDismiss) {
        Text(
            "${item.title} takes the day and the price you really paid. Nothing is added twice.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SlimSearch(query, { query = it.take(40) }, "Search your payments")
        if (found.isEmpty()) Text(if (query.isBlank()) "No payments in the last few months." else "No payment matches that.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            found.forEach { tx ->
                val moved = if (tx.currency.equals(item.currency, ignoreCase = true) && WishPayments.score(item, tx, today()) >= 25) priceMoved(item.priceMinor, tx.amountMinor, tx.currency) else null
                PaymentRow(tx, moved, cheaper = tx.amountMinor < item.priceMinor) { onPick(tx) }
            }
        }
    }
}
