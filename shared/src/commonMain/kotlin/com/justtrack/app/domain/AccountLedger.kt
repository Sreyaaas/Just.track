package com.justtrack.app.domain

import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.InvestmentMoveEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType

/**
 * Anything logged from 23 Dec 2026 on and paid with a prepaid card comes off that card alone, never the bank too.
 * Older ones keep the rule they were logged under (only once the bank had paid for a top-up), so nobody's balance jumps.
 */
const val CARD_ONLY_SINCE_MILLIS = 1_797_964_200_000L

/**
 * One account's money, line by line. It follows the same rules as the balances query in Daos.kt, so the lines always
 * add up to the balance shown everywhere else. Change one and the other has to follow: AccountLedgerTest compares them.
 */
object AccountLedger {
    enum class Kind { IN, OUT, MOVED, PAYBACK, INVESTED }

    data class Line(
        val key: String,
        val kind: Kind,
        /** What it did to the account: below zero went out. */
        val amountMinor: Long,
        val dateEpochDay: Long,
        val createdAtMillis: Long,
        /** The entry behind it; null for money put into or taken out of an investment. */
        val entry: TransactionDetailRow? = null,
        val investmentId: Long? = null,
    )

    /** When the bank first paid for a top-up of each card. */
    private fun bankFundedSince(entries: List<TransactionDetailRow>): Map<Long, Long> =
        entries.filter(::isCardTopUp).groupBy { it.cardId!! }.mapValues { (_, tops) -> tops.minOf { it.dateEpochDay } }

    /** Money the bank put on a prepaid card: it leaves the account and goes to the card, not to another account. */
    fun isCardTopUp(tx: TransactionDetailRow): Boolean = tx.type == TransactionType.TRANSFER && tx.cardId != null && tx.transferAccountId == null

    fun lines(accountId: Long, accounts: List<AccountBalanceRow>, entries: List<TransactionDetailRow>, moves: List<InvestmentMoveEntity>): List<Line> {
        val funded = bankFundedSince(entries)
        val credit = accounts.filter { it.cardId != null }.map { it.accountId }.toSet()
        val firstOrdinary = accounts.firstOrNull { it.accountId !in credit }?.accountId
        val out = ArrayList<Line>()
        fun add(tx: TransactionDetailRow, kind: Kind, amount: Long) {
            out += Line("${kind.name}${tx.id}", kind, amount, tx.dateEpochDay, tx.createdAtMillis, tx)
        }
        for (tx in entries) when (tx.type) {
            TransactionType.INCOME -> if (tx.accountId == accountId) add(tx, Kind.IN, tx.amountMinor)
            TransactionType.TRANSFER -> when (accountId) {
                tx.accountId -> add(tx, Kind.MOVED, -tx.amountMinor)
                tx.transferAccountId -> add(tx, Kind.MOVED, tx.amountMinor)
            }
            // What someone else paid never touched any account of yours.
            TransactionType.EXPENSE -> if (tx.tripPaidBy == null) {
                val onCard = tx.cardId != null && (tx.createdAtMillis >= CARD_ONLY_SINCE_MILLIS || funded[tx.cardId]?.let { tx.dateEpochDay >= it } == true)
                val paid = if (tx.accountId == accountId && !onCard) tx.amountMinor + tx.tripSettledMinor else 0L
                val backTo = tx.paybackAccountId ?: if (tx.accountId in credit) firstOrdinary else tx.accountId
                val back = if (backTo == accountId) tx.tripSettledMinor else 0L
                when {
                    // Friends paid back into the account it was paid from: one line, for what it cost in the end.
                    paid > 0L && back > 0L -> add(tx, Kind.OUT, back - paid)
                    paid > 0L -> add(tx, Kind.OUT, -paid)
                    back > 0L -> add(tx, Kind.PAYBACK, back)
                }
            }
        }
        for (m in moves) if (m.accountId == accountId && m.amountMinor != 0L) {
            out += Line("M${m.id}", Kind.INVESTED, -m.amountMinor, m.dateEpochDay, m.createdAtMillis, investmentId = m.investmentId)
        }
        return out.sortedWith(compareBy<Line> { it.dateEpochDay }.thenBy { it.createdAtMillis }.thenBy { it.key })
    }
}
