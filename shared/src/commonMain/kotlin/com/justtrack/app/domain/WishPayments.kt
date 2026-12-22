package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.WishlistStatus

/** Finds the payment that bought something on the wishlist, when it was logged before the item was ticked off. */
object WishPayments {
    private const val LOOK_BACK = 120L
    private val dull = setOf("the", "and", "for", "with", "from", "new", "buy", "online", "order", "pro", "max", "mini")

    private fun words(text: String) = text.lowercase().split(Regex("[^\\p{L}\\d]+")).filter { it.length > 2 && it !in dull }.toSet()

    /** How sure it is that [tx] bought [item]; the price may well have changed, so it only helps. */
    fun score(item: WishlistItemEntity, tx: TransactionDetailRow, today: Long): Int {
        val said = words(tx.description)
        val name = words(item.title).count { it in said } * 40
        val shop = if (words(item.storeName).any { it in said }) 25 else 0
        val off = if (item.priceMinor > 0L && item.currency.equals(tx.currency, ignoreCase = true)) kotlin.math.abs(tx.amountMinor - item.priceMinor).toDouble() / item.priceMinor else 9.0
        val price = when { off < 0.005 -> 45; off <= 0.1 -> 30; off <= 0.3 -> 15; off <= 0.5 -> 5; else -> 0 }
        // Paid long before it was even wished for is rarely it.
        val when_ = if (tx.dateEpochDay < item.createdAtEpochDay - 7) -20 else if (today - tx.dateEpochDay <= 14) 10 else 0
        return name + shop + price + when_
    }

    /** Your payments, the likeliest first, then the newest. [query] looks through what they were for, the shop and the amount. */
    fun find(item: WishlistItemEntity, rows: List<TransactionDetailRow>, today: Long, query: String = ""): List<TransactionDetailRow> {
        val q = query.trim().lowercase()
        val plain = q.removePrefix("₹").replace(",", "")
        return rows.filter { it.type == TransactionType.EXPENSE && it.dateEpochDay <= today && it.amountMinor > 0L }
            .filter { tx ->
                if (q.isEmpty()) today - tx.dateEpochDay <= LOOK_BACK
                else tx.description.lowercase().contains(q) || tx.categoryName?.lowercase()?.contains(q) == true || (plain.isNotEmpty() && (tx.amountMinor / 100).toString().startsWith(plain))
            }
            .sortedWith(compareByDescending<TransactionDetailRow> { score(item, it, today) }.thenByDescending { it.dateEpochDay }.thenByDescending { it.id })
    }

    /** The one payment worth offering without being asked, if any stands out. */
    fun likely(item: WishlistItemEntity, rows: List<TransactionDetailRow>, today: Long): TransactionDetailRow? =
        find(item, rows, today).firstOrNull()?.takeIf { score(item, it, today) >= 50 }

    /** [item] as it was really bought: the day and the price of [tx]. */
    fun bought(item: WishlistItemEntity, tx: TransactionDetailRow): WishlistItemEntity =
        item.copy(status = WishlistStatus.BOUGHT, resolvedAtEpochDay = tx.dateEpochDay, priceMinor = tx.amountMinor, currency = tx.currency)
}
