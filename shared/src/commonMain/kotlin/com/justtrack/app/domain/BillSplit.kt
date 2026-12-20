package com.justtrack.app.domain

/**
 * Splits a scanned bill by who had what.
 *
 * Each item, with its fair part of tax, service charge, packing, discount and round-off (by its size, as
 * [BillDrafts.spread] does), goes to the people who had it, by portions. A tip goes on top, by what each
 * person's food cost. Every step hands out exact paise with the largest-remainder rule, so the shares always
 * add up to the bill plus tip, to the paisa.
 */
object BillSplit {
    /** One person's part of one item, extras included. */
    data class Line(val itemId: Long, val name: String, val portions: Int, val ofPortions: Int, val amountMinor: Long)

    data class Share(
        val person: String,
        /** Food before tax and charges. */
        val itemsMinor: Long,
        /** Tax, charges, discount and round-off. */
        val extrasMinor: Long,
        val tipMinor: Long,
        /** What they pay, after any rounding. */
        val totalMinor: Long,
        /** What rounding to whole rupees moved; the payer takes the opposite. */
        val roundedByMinor: Long,
        val lines: List<Line>,
    )

    data class Result(
        val shares: List<Share>,
        /** Items nobody has claimed yet: shared by everyone until someone does. */
        val unclaimed: List<DraftItem>,
        val billMinor: Long,
        val tipMinor: Long,
    ) {
        val totalMinor: Long get() = billMinor + tipMinor
        fun of(person: String): Share? = shares.firstOrNull { it.person == person }
        /** What everyone else owes whoever paid. */
        fun owedTo(payer: String): Map<String, Long> = shares.filter { it.person != payer && it.totalMinor > 0L }.associate { it.person to it.totalMinor }
    }

    fun tipFor(draft: BillDraft, plan: SplitPlan): Long {
        val food = draft.items.filter { !it.skipped }.sumOf { it.amountMinor }.coerceAtLeast(0L)
        return plan.tipPercent?.let { pct -> (food * pct.coerceIn(0, 100) + 50) / 100 } ?: plan.tipMinor.coerceAtLeast(0L)
    }

    fun split(draft: BillDraft, plan: SplitPlan): Result {
        val people = plan.people.distinct().ifEmpty { listOf(DraftItem.ME) }
        val withExtras = BillDrafts.spread(draft)
        val items = draft.items.zip(withExtras).filter { !it.first.skipped }
        val unclaimed = mutableListOf<DraftItem>()

        val food = HashMap<String, Long>()
        val extras = HashMap<String, Long>()
        val lines = HashMap<String, MutableList<Line>>()
        items.forEach { (item, amount) ->
            val claims = plan.claims[item.id].orEmpty().filter { (who, n) -> who in people && n > 0 }
            val who: List<Pair<String, Int>> = if (claims.isEmpty()) {
                unclaimed += item
                people.map { it to 1 }
            } else {
                people.filter { it in claims }.map { it to claims.getValue(it) }
            }
            val weights = who.map { it.second.toLong() }
            val total = weights.sum().toInt()
            val foodParts = allocate(item.amountMinor, weights)
            val allParts = allocate(amount, weights)
            who.forEachIndexed { i, (person, n) ->
                food[person] = (food[person] ?: 0L) + foodParts[i]
                extras[person] = (extras[person] ?: 0L) + (allParts[i] - foodParts[i])
                lines.getOrPut(person) { mutableListOf() } += Line(item.id, item.name, n, total, allParts[i])
            }
        }
        val billMinor = items.sumOf { it.second }

        // The tip follows what each person ate.
        val tip = tipFor(draft, plan)
        val tipParts = allocate(tip, people.map { (food[it] ?: 0L).coerceAtLeast(0L) })
        val raw = people.mapIndexed { i, p -> (food[p] ?: 0L) + (extras[p] ?: 0L) + tipParts[i] }

        // Round everyone but the payer to whole rupees; the payer absorbs the difference so the total stays exact.
        val payer = plan.paidBy.takeIf { it in people } ?: people.first()
        val rounded = raw.toMutableList()
        if (plan.roundRupees) {
            people.forEachIndexed { i, p -> if (p != payer) rounded[i] = roundRupee(raw[i]) }
            val payerIndex = people.indexOf(payer)
            rounded[payerIndex] = billMinor + tip - rounded.filterIndexed { i, _ -> i != payerIndex }.sum()
        }
        val shares = people.mapIndexed { i, p ->
            Share(p, food[p] ?: 0L, extras[p] ?: 0L, tipParts[i], rounded[i], rounded[i] - raw[i], lines[p].orEmpty())
        }
        return Result(shares, unclaimed, billMinor, tip)
    }

    private fun roundRupee(minor: Long): Long = if (minor >= 0) (minor + 50) / 100 * 100 else -((-minor + 50) / 100 * 100)

    /**
     * [total] in parts as near [weights] as whole paise allow, adding up exactly. Leftover paise go to the
     * biggest remainders, earlier people first on a tie. With no weight at all, it's split equally.
     */
    fun allocate(total: Long, weights: List<Long>): List<Long> {
        if (weights.isEmpty()) return emptyList()
        if (total < 0L) return allocate(-total, weights).map { -it }
        val w = if (weights.sum() <= 0L) weights.map { 1L } else weights.map { it.coerceAtLeast(0L) }
        val sum = w.sum()
        val base = w.map { mulDiv(total, it, sum) }
        var left = total - base.sum()
        val order = w.indices.sortedWith(compareByDescending<Int> { remainderOf(total, w[it], sum) }.thenBy { it })
        val out = base.toMutableList()
        var k = 0
        while (left > 0L) { out[order[k % order.size]] += 1L; left--; k++ }
        return out
    }

    // Exact for bills up to ₹1 crore: total × weight stays inside a Long.
    private fun mulDiv(a: Long, b: Long, c: Long): Long = a * b / c
    private fun remainderOf(a: Long, b: Long, c: Long): Long = a * b % c

    /** A message for the group: each person's share, and how to pay. */
    fun message(draft: BillDraft, result: Result, payerName: String, currency: String, names: (String) -> String): String = buildString {
        append(draft.merchant.ifBlank { "The bill" })
        append(" · ").append(MoneyFormat.format(result.totalMinor, currency))
        if (result.tipMinor > 0L) append(" with ").append(MoneyFormat.format(result.tipMinor, currency)).append(" tip")
        append("\n\n")
        result.shares.filter { it.totalMinor > 0L }.forEach { s ->
            append(names(s.person)).append(": ").append(MoneyFormat.format(s.totalMinor, currency))
            val what = s.lines.joinToString(", ") { l -> if (l.ofPortions > 1 && l.portions < l.ofPortions) "${l.name} (${l.portions}/${l.ofPortions})" else l.name }
            if (what.isNotEmpty()) append(" · ").append(what)
            append('\n')
        }
        append("\nPay ").append(payerName).append(". Split with just.track")
    }
}
