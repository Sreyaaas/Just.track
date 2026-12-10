package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripPaymentEntity

/** Where one person stands on a trip. [name] is empty for you. A positive [netMinor] is money they get back. */
data class TripStand(
    val name: String,
    val paidMinor: Long,
    val shareMinor: Long,
    val netMinor: Long,
)

/**
 * Everyone's balance on a trip, from its expenses, what was paid back on them, and the payments
 * made since. The nets always add up to zero. A bill whose sharers aren't known only counts
 * between its payer and you.
 */
data class TripGroup(
    val people: List<TripStand>,
    val payments: List<TripPaymentEntity> = emptyList(),
    /** Paid back to you on bills you paid, by person. */
    val settledWithYou: Map<String, Long> = emptyMap(),
    val billsWithoutSharers: Int = 0,
) {
    val you: TripStand get() = people.firstOrNull { it.name == YOU } ?: TripStand(YOU, 0L, 0L, 0L)

    val friends: List<TripStand> get() = people.filter { it.name != YOU }

    fun stand(name: String): TripStand? = people.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

    /** Who should pay whom to settle the trip, yours first. With [throughYou], everyone pays you or is paid by you. */
    fun transfers(throughYou: Boolean = false): List<SimplifiedTransfer> {
        val nets = people.filter { it.netMinor != 0L }
        val transfers = if (throughYou) {
            nets.filter { it.name != YOU }.map {
                if (it.netMinor < 0L) SimplifiedTransfer(it.name, YOU, -it.netMinor) else SimplifiedTransfer(YOU, it.name, it.netMinor)
            }
        } else {
            TripDebtSimplifier.settle(nets.map { it.name to it.netMinor })
        }
        return transfers.sortedWith(
            compareByDescending<SimplifiedTransfer> { it.from == YOU || it.to == YOU }.thenByDescending { it.amountMinor },
        )
    }

    companion object {
        const val YOU = ""
        val EMPTY = TripGroup(emptyList())

        /** [entries] and [payments] are the trip's own. */
        fun of(members: List<String>, entries: List<TransactionDetailRow>, payments: List<TripPaymentEntity>): TripGroup {
            val names = linkedMapOf(YOU to YOU)
            fun person(raw: String): String {
                val clean = raw.trim()
                return names.getOrPut(clean.lowercase()) { clean }
            }
            members.forEach { person(it) }
            val paid = mutableMapOf<String, Long>()
            val share = mutableMapOf<String, Long>()
            val net = mutableMapOf<String, Long>()
            val settled = linkedMapOf<String, Long>()
            fun MutableMap<String, Long>.add(name: String, minor: Long) {
                this[name] = (this[name] ?: 0L) + minor
            }
            fun owes(debtor: String, creditor: String, minor: Long) {
                net.add(debtor, -minor)
                net.add(creditor, minor)
            }
            var unknown = 0

            entries.forEach { tx ->
                val payer = tx.tripPaidBy?.trim().orEmpty()
                when {
                    tx.type == TransactionType.EXPENSE && payer.isNotEmpty() -> {
                        val by = person(payer)
                        val mine = tx.tripOwedMinor.coerceIn(0L, tx.amountMinor)
                        paid.add(by, tx.amountMinor)
                        share.add(YOU, mine)
                        owes(YOU, by, mine)
                        if (FriendPaidSplit.isComplete(tx.amountMinor, tx.tripOwedMinor, tx.tripSplitShares)) {
                            TripSplitCodec.decodeShares(tx.tripSplitShares).forEach { (name, minor) ->
                                share.add(person(name), minor)
                                owes(person(name), by, minor)
                            }
                        } else {
                            unknown++
                        }
                    }
                    tx.type == TransactionType.EXPENSE -> {
                        val total = tx.amountMinor + tx.tripSettledMinor
                        val shares = TripSettlementEngine.initialMemberShares(
                            tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, tx.tripPaidBy,
                        )
                        paid.add(YOU, total)
                        share.add(YOU, total - shares.values.sum())
                        shares.forEach { (name, minor) ->
                            share.add(person(name), minor)
                            owes(person(name), YOU, minor)
                        }
                        TripSettlementEngine.settledMemberShares(tx.tripSettledShares).forEach { (name, minor) ->
                            settled.add(person(name), minor)
                            owes(YOU, person(name), minor)
                        }
                    }
                    // Older paybacks were logged as income instead of reducing the expense.
                    tx.type == TransactionType.INCOME -> {
                        val from = TripShare.members(tx.tripSplitWith.orEmpty())
                        if (from.isEmpty()) return@forEach
                        val back = if (tx.tripOwedMinor > 0L) tx.tripOwedMinor else tx.amountMinor
                        from.forEachIndexed { i, name ->
                            owes(YOU, person(name), back / from.size + if (i == 0) back % from.size else 0L)
                        }
                    }
                }
            }
            payments.forEach { owes(person(it.toName), person(it.fromName), it.amountMinor) }

            return TripGroup(
                people = names.values.map { TripStand(it, paid[it] ?: 0L, share[it] ?: 0L, net[it] ?: 0L) },
                payments = payments.sortedWith(compareByDescending<TripPaymentEntity> { it.dateEpochDay }.thenByDescending { it.createdAtMillis }),
                settledWithYou = settled,
                billsWithoutSharers = unknown,
            )
        }
    }
}
