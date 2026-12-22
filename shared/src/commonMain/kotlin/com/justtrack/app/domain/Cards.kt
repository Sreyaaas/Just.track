package com.justtrack.app.domain

import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType

/** Whether a note is about something: matched on whole words, so "ev" doesn't turn up in "seven". */
internal object WordMatch {
    // Made once: this runs for every letter typed, and over every entry.
    private val between = Regex("""[^\p{L}\p{M}\p{N}]+""")

    private fun words(text: String): List<String> = text.lowercase().split(between).filter { it.isNotEmpty() }

    fun mentions(note: String, phrase: String): Boolean {
        val wanted = words(phrase)
        if (wanted.isEmpty()) return false
        return words(note).windowed(wanted.size).any { it == wanted }
    }

    fun mentionsAny(note: String, csv: String): Boolean = csv.split(',').any { mentions(note, it) }
}

/** Which cards and coupons go with an expense as it's being typed. */
object Cards {
    data class WithBalance(val card: CardEntity, val balanceMinor: Long) {
        /** Below its own limit; a metro card with none set warns under ₹100, about a few rides. */
        val lowAtMinor: Long? get() = card.lowMinor ?: if (card.kind == com.justtrack.app.data.local.CardKind.METRO) 100_00L else null
        val isLow: Boolean get() = card.kind.hasBalance && lowAtMinor?.let { balanceMinor < it } == true
    }

    /** Words a new card starts with; they can be changed. */
    fun wordsFor(kind: CardKind, name: String): String = when (kind) {
        CardKind.METRO -> MetroDesign.fromName(name).noteWords
        CardKind.FASTAG -> "toll, fastag"
        CardKind.EV -> "ev, charging"
        CardKind.CREDIT -> CreditDesign.fromName(name).noteWords
        CardKind.WALLET, CardKind.GIFT, CardKind.BANK -> name.lowercase().split(' ').firstOrNull { it.length > 2 && it !in plain }.orEmpty()
    }

    private val plain = setOf("gift", "card", "pay", "wallet", "bank", "credit", "debit", "the", "my", "visa", "rupay", "mastercard", "amex", "diners")

    /** The card an expense would come out of. Its words say more than its category, so they go first. */
    fun toPayWith(cards: List<WithBalance>, note: String, categoryId: Long?, currency: String): WithBalance? {
        val usable = cards.filter { it.card.kind.hasBalance && it.card.currency.equals(currency, ignoreCase = true) }
        return usable.firstOrNull { WordMatch.mentionsAny(note, it.card.words) }
            ?: usable.firstOrNull { categoryId != null && it.card.categoryId == categoryId }
    }

    /** A bank card that's worth using here. */
    fun toRemember(cards: List<WithBalance>, note: String, categoryId: Long?): CardEntity? =
        cards.map { it.card }.filter { !it.kind.hasBalance }.let { bank ->
            bank.firstOrNull { WordMatch.mentionsAny(note, it.words) } ?: bank.firstOrNull { categoryId != null && it.categoryId == categoryId }
        }

    fun couponsFor(coupons: List<CouponEntity>, note: String, today: Long): List<CouponEntity> =
        coupons.filter { isUsable(it, today) && it.store.isNotBlank() && WordMatch.mentions(note, it.store) }

    fun isUsable(coupon: CouponEntity, today: Long): Boolean =
        coupon.usedEpochDay == null && (coupon.expiryEpochDay == null || coupon.expiryEpochDay >= today)

    /** Whether the last expense like this one was paid with [card], to leave the box the way it was. */
    fun usedLastTime(card: CardEntity, rows: List<TransactionDetailRow>): Boolean =
        rows.filter { it.type == TransactionType.EXPENSE && (it.cardId == card.id || WordMatch.mentionsAny(it.description, card.words)) }
            .maxByOrNull { it.createdAtMillis }?.cardId == card.id

    /** What an entry takes off its card: the whole price, even after friends have paid their share back. */
    fun takenBy(row: TransactionDetailRow): Long =
        if (row.type == TransactionType.EXPENSE && row.tripPaidBy == null) row.amountMinor + row.tripSettledMinor else 0L
}
