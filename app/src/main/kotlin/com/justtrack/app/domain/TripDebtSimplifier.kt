package com.justtrack.app.domain

import com.justtrack.app.ui.TripMemberBalance

data class SimplifiedTransfer(
    val from: String,
    val to: String,
    val amountMinor: Long,
)

object TripDebtSimplifier {
    /**
     * Minimizes the number of transfers needed to settle all trip balances.
     * Given [balances] relative to "You" (`netOwedToYouMinor > 0` means member owes You),
     * computes each participant's net position (including "You") and greedily matches
     * debtors to creditors.
     */
    fun simplify(balances: List<TripMemberBalance>): List<SimplifiedTransfer> {
        if (balances.isEmpty()) return emptyList()

        // Positive = creditor (is owed money), Negative = debtor (owes money)
        val nets = mutableListOf<Pair<String, Long>>()
        var yourNet = 0L
        balances.forEach { b ->
            val net = b.netOwedToYouMinor
            if (net != 0L) {
                nets.add(b.memberName to -net)
                yourNet += net
            }
        }
        if (yourNet != 0L) {
            nets.add("You" to yourNet)
        }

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
