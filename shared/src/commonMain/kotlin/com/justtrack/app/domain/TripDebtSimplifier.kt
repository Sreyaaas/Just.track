package com.justtrack.app.domain

data class SimplifiedTransfer(
    val from: String,
    val to: String,
    val amountMinor: Long,
)

object TripDebtSimplifier {
    /** Up to this many people the fewest payments are found exactly; above it, by matching the biggest amounts. */
    private const val EXACT_PEOPLE = 14

    /** [balances] are relative to "You" (`netOwedToYouMinor > 0` means member owes You). */
    fun simplify(balances: List<TripMemberBalance>): List<SimplifiedTransfer> =
        settle(balances.map { it.memberName to -it.netOwedToYouMinor } + ("You" to balances.sumOf { it.netOwedToYouMinor }))

    /**
     * The fewest payments that bring every balance to zero. [nets] must add up to zero; a positive
     * one is owed money. People who can settle among themselves are found first: n people who
     * cancel out need at most n - 1 payments, so more such groups means fewer payments.
     */
    fun settle(nets: List<Pair<String, Long>>): List<SimplifiedTransfer> {
        val open = nets.filter { it.second != 0L }
        return cancellingGroups(open).flatMap(::matchBiggest)
    }

    private fun cancellingGroups(nets: List<Pair<String, Long>>): List<List<Pair<String, Long>>> {
        val n = nets.size
        if (n <= 3 || n > EXACT_PEOPLE) return listOf(nets)
        val full = (1 shl n) - 1
        val sum = LongArray(full + 1)
        val groups = IntArray(full + 1)
        for (mask in 1..full) {
            val low = mask and -mask
            sum[mask] = sum[mask xor low] + nets[low.countTrailingZeroBits()].second
            var best = 0
            for (i in 0 until n) if (mask and (1 shl i) != 0) best = maxOf(best, groups[mask xor (1 shl i)])
            groups[mask] = best + if (sum[mask] == 0L) 1 else 0
        }
        if (sum[full] != 0L) return listOf(nets)
        // Taking people out one at a time without losing a group; each time the rest adds up to zero, a group is done.
        val result = mutableListOf<List<Pair<String, Long>>>()
        var group = mutableListOf<Pair<String, Long>>()
        var mask = full
        while (mask != 0) {
            val left = groups[mask] - if (sum[mask] == 0L) 1 else 0
            val out = (0 until n).first { mask and (1 shl it) != 0 && groups[mask xor (1 shl it)] == left }
            group.add(nets[out])
            mask = mask xor (1 shl out)
            if (sum[mask] == 0L) {
                result.add(group)
                group = mutableListOf()
            }
        }
        return result
    }

    private fun matchBiggest(nets: List<Pair<String, Long>>): List<SimplifiedTransfer> {
        val debtors = nets.filter { it.second < 0L }
            .map { it.first to -it.second }
            .sortedByDescending { it.second }
            .toMutableList()
        val creditors = nets.filter { it.second > 0L }
            .sortedByDescending { it.second }
            .toMutableList()

        val result = mutableListOf<SimplifiedTransfer>()
        var dIdx = 0
        var cIdx = 0
        while (dIdx < debtors.size && cIdx < creditors.size) {
            val (debtorName, debtAmt) = debtors[dIdx]
            val (creditorName, creditAmt) = creditors[cIdx]
            val transfer = minOf(debtAmt, creditAmt)
            if (transfer > 0L) {
                result.add(SimplifiedTransfer(from = debtorName, to = creditorName, amountMinor = transfer))
            }
            val remDebt = debtAmt - transfer
            val remCredit = creditAmt - transfer
            if (remDebt == 0L) dIdx++ else debtors[dIdx] = debtorName to remDebt
            if (remCredit == 0L) cIdx++ else creditors[cIdx] = creditorName to remCredit
        }
        return result
    }
}
