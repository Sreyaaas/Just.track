package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripPaymentEntity

/**
 * Cash one person on a trip carries for everyone. Putting in and handing back are ordinary trip payments told apart by
 * their note, so settling up counts them as it always has and phones on older versions still understand them. What the
 * carrier puts in themself is a payment to themself, which moves no balance.
 */
object TripCash {
    const val PUT_IN = "Trip cash"
    const val HANDED_BACK = "Trip cash back"

    fun isPutIn(note: String) = note.trim().equals(PUT_IN, ignoreCase = true)

    fun isBack(note: String) = note.trim().equals(HANDED_BACK, ignoreCase = true)

    fun isCash(note: String) = isPutIn(note) || isBack(note)

    /** One of the carrier's bills, with what it cost and whether it came out of the cash. */
    data class Spent(val tx: TransactionDetailRow, val minor: Long, val fromCash: Boolean, val shares: Map<String, Long>)

    /** The cash [holder] carries; an empty name is you. */
    data class Pot(
        val holder: String,
        val putIn: List<TripPaymentEntity>,
        val handedBack: List<TripPaymentEntity>,
        /** Every bill the carrier paid, newest first. */
        val bills: List<Spent>,
    ) {
        val inMinor: Long get() = putIn.sumOf { it.amountMinor }
        val backMinor: Long get() = handedBack.sumOf { it.amountMinor }
        val spentMinor: Long get() = bills.filter { it.fromCash }.sumOf { it.minor }
        val leftMinor: Long get() = inMinor - backMinor - spentMinor
    }

    /**
     * Who carries cash, and what's left of it. The carrier's bills count from the day the first cash came in, unless
     * [marks] says otherwise for one, so flights they booked before aren't taken for cash.
     */
    fun pots(entries: List<TransactionDetailRow>, payments: List<TripPaymentEntity>, marks: Map<Long, Boolean>, currency: String): List<Pot> {
        val cash = TripBills.counted(payments.filter { isCash(it.note) }, currency)
        return cash.filter { isPutIn(it.note) }.groupBy { it.toName.trim().lowercase() }.map { (key, putIn) ->
            val since = putIn.minOf { it.dateEpochDay }
            val bills = entries
                .filter { it.type == TransactionType.EXPENSE && it.tripPaidBy?.trim().orEmpty().lowercase() == key }
                .sortedWith(compareByDescending<TransactionDetailRow> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
                .map { tx ->
                    val counted = TripBills.counted(tx, currency)
                    Spent(tx, counted.amountMinor + if (key.isEmpty()) counted.tripSettledMinor else 0L, marks[tx.createdAtMillis] ?: (tx.dateEpochDay >= since), shares(counted))
                }
            Pot(putIn.first().toName.trim(), putIn, cash.filter { isBack(it.note) && it.fromName.trim().lowercase() == key }, bills)
        }.sortedByDescending { pot -> pot.putIn.maxOf { it.createdAtMillis } }
    }

    /** Everyone's part of a bill as the trip counts it; an empty name is you. */
    private fun shares(tx: TransactionDetailRow): Map<String, Long> =
        if (tx.tripPaidBy.isNullOrBlank()) {
            val others = TripSettlementEngine.initialMemberShares(tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, null)
            others + ("" to tx.amountMinor + tx.tripSettledMinor - others.values.sum())
        } else {
            TripSplitCodec.decodeShares(tx.tripSplitShares) + ("" to tx.tripOwedMinor)
        }

    /**
     * How to hand back what's left: what each person put in, less their part of the bills it paid. Other money owed on
     * the trip stays for settling up. When someone's part was more than they put in, the carrier takes the gap first,
     * then whoever has the most left. Adds up to what's left.
     */
    fun handBack(pot: Pot): Map<String, Long> {
        if (pot.leftMinor <= 0L) return emptyMap()
        val names = linkedMapOf<String, String>()
        val due = linkedMapOf<String, Long>()
        fun add(raw: String, minor: Long) {
            val key = raw.trim().lowercase()
            names.getOrPut(key) { raw.trim() }
            due[key] = (due[key] ?: 0L) + minor
        }
        pot.putIn.forEach { add(it.fromName, it.amountMinor) }
        pot.handedBack.forEach { add(it.toName, -it.amountMinor) }
        pot.bills.filter { it.fromCash }.forEach { bill ->
            bill.shares.forEach { (name, minor) -> add(name, -minor) }
            // Nobody knows who shared the rest, so it stays with the carrier.
            add(pot.holder, -(bill.minor - bill.shares.values.sum()))
        }
        val out = due.filterValues { it > 0L }.toMutableMap()
        var over = out.values.sum() - pot.leftMinor
        val order = out.keys.sortedWith(compareByDescending<String> { it == pot.holder.lowercase() }.thenByDescending { out.getValue(it) })
        for (key in order) {
            val less = minOf(over, out.getValue(key))
            out[key] = out.getValue(key) - less
            over -= less
        }
        return out.filterValues { it > 0L }.mapKeys { names.getValue(it.key) }
    }
}
