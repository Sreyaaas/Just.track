package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.TripPaymentEntity

/** A friend's running balance with you, outside trips. */
data class SettleUpPerson(
    val personName: String,
    val givenMinor: Long,
    val receivedMinor: Long,
    val recentEntries: List<TransactionDetailRow>,
    /** Their money you're holding, from an order of theirs that was refunded. Part of what you owe them. */
    val heldMinor: Long = 0L,
) {
    val netOwedToYouMinor: Long get() = givenMinor - receivedMinor
}

/** Trip totals, member balances and daily spend, built from the trip rows and their expenses. */
object TripSummaries {
    fun build(
        tripEntities: List<TripEntity>,
        allTxs: List<TransactionDetailRow>,
        allPayments: List<TripPaymentEntity> = emptyList(),
        /** What the totals and balances are in. Bills paid in another currency are converted for them. */
        currency: String? = null,
    ): List<TripSummary> {
        val paymentsByTrip = allPayments.groupBy { it.tripName.trim().lowercase() }
        val txsByTripLower = allTxs
            .filter { !it.tripTag.isNullOrBlank() }
            .groupBy { it.tripTag!!.trim().lowercase() }

        val mergedEntities = tripEntities.toMutableList()
        val knownNames = tripEntities.map { it.name.lowercase() }.toMutableSet()
        txsByTripLower.keys.forEach { lowerName ->
            if (lowerName !in knownNames) {
                val sampleName = txsByTripLower[lowerName]?.firstOrNull()?.tripTag?.trim() ?: lowerName
                mergedEntities.add(TripEntity(name = sampleName))
                knownNames.add(lowerName)
            }
        }

        return mergedEntities.map { entity ->
            val list = txsByTripLower[entity.name.lowercase()].orEmpty()
            val payments = TripBills.counted(paymentsByTrip[entity.name.lowercase()].orEmpty(), currency)
            val counted = list.map { TripBills.counted(it, currency) }
            val asPaid = list.associateBy { it.id }
            fun real(tx: TransactionDetailRow) = asPaid[tx.id] ?: tx
            val expenses = counted.filter { it.type == TransactionType.EXPENSE }
            // Whole bills, so the trip's total stays the same when friends pay you back.
            val total = expenses.sumOf { it.tripBillMinor }
            val catBreakdown = expenses
                .groupBy { it.categoryName ?: "Uncategorized" }
                .map { (catName, catList) ->
                    val first = catList.first()
                    val catSum = catList.sumOf { it.tripBillMinor }
                    val pct = if (total > 0L) (catSum.toFloat() / total.toFloat()) else 0f
                    TripCategoryBreakdown(
                        categoryName = catName,
                        iconKey = first.categoryIconKey,
                        colorHex = first.categoryColorHex ?: 0xFF03A9F4L,
                        amountMinor = catSum,
                        percentage = pct,
                        yourMinor = catList.sumOf { it.tripShareMinor },
                    )
                }
                .sortedByDescending { it.amountMinor }

            val startDate = entity.startDateEpochDay?.let { dateOfEpochDay(it) }
                ?: list.minOfOrNull { dateOfEpochDay(it.dateEpochDay) }
            val endDate = entity.endDateEpochDay?.let { dateOfEpochDay(it) }
                ?: list.maxOfOrNull { dateOfEpochDay(it.dateEpochDay) }

            val configuredMembers = entity.membersCsv
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val txMembers = list
                .flatMap { tx ->
                    tx.tripSplitWith?.split(",").orEmpty() + listOfNotNull(tx.tripPaidBy)
                }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val allMembers = (configuredMembers + txMembers + payments.flatMap { listOf(it.fromName, it.toName) }.filter { it.isNotEmpty() })
                .distinctBy { it.lowercase() }

            val owedByMember = mutableMapOf<String, Long>()
            val paidBackByMember = mutableMapOf<String, Long>()
            val entriesByMember = mutableMapOf<String, MutableList<TransactionDetailRow>>()

            fun canonicalMember(raw: String): String =
                allMembers.firstOrNull { it.equals(raw, ignoreCase = true) } ?: raw

            counted.forEach { tx ->
                val payerRaw = tx.tripPaidBy?.trim()?.takeIf { it.isNotEmpty() }
                if (tx.type == TransactionType.EXPENSE && payerRaw != null) {
                    val payer = canonicalMember(payerRaw)
                    val yourShare = tx.tripOwedMinor.coerceIn(0L, tx.amountMinor)
                    if (yourShare > 0L) {
                        paidBackByMember[payer] = (paidBackByMember[payer] ?: 0L) + yourShare
                    }
                    entriesByMember.getOrPut(payer) { mutableListOf() }.add(real(tx))
                    return@forEach
                }

                if (tx.type == TransactionType.EXPENSE) {
                    val initialShares = TripSettlementEngine.initialMemberShares(
                        type = tx.type,
                        tripOwedMinor = tx.tripOwedMinor,
                        tripSettledMinor = tx.tripSettledMinor,
                        tripSplitWith = tx.tripSplitWith,
                        tripSplitShares = tx.tripSplitShares,
                        tripPaidBy = tx.tripPaidBy,
                    )
                    if (initialShares.isNotEmpty()) {
                        val settledShares = TripSettlementEngine.settledMemberShares(tx.tripSettledShares)
                        initialShares.forEach { (rawName, initialShare) ->
                            val member = canonicalMember(rawName)
                            owedByMember[member] = (owedByMember[member] ?: 0L) + initialShare
                            val settledAmt = settledShares.entries
                                .firstOrNull { it.key.equals(rawName, ignoreCase = true) }
                                ?.value ?: 0L
                            if (settledAmt > 0L) {
                                paidBackByMember[member] = (paidBackByMember[member] ?: 0L) + settledAmt
                            }
                            entriesByMember.getOrPut(member) { mutableListOf() }.add(real(tx))
                        }
                    }
                } else if (tx.type == TransactionType.INCOME) {
                    val splitList = tx.tripSplitWith
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        .orEmpty()
                    if (splitList.isNotEmpty()) {
                        val backMinor = if (tx.tripOwedMinor > 0L) tx.tripOwedMinor else tx.amountMinor
                        val perPerson = backMinor / splitList.size
                        val rem = backMinor % splitList.size
                        splitList.forEachIndexed { idx, rawName ->
                            val member = canonicalMember(rawName)
                            val share = perPerson + if (idx == 0) rem else 0L
                            paidBackByMember[member] = (paidBackByMember[member] ?: 0L) + share
                            entriesByMember.getOrPut(member) { mutableListOf() }.add(real(tx))
                        }
                    }
                }
            }

            payments.forEach { p ->
                if (p.fromName.isEmpty()) {
                    canonicalMember(p.toName).let { owedByMember[it] = (owedByMember[it] ?: 0L) + p.amountMinor }
                } else if (p.toName.isEmpty()) {
                    canonicalMember(p.fromName).let { paidBackByMember[it] = (paidBackByMember[it] ?: 0L) + p.amountMinor }
                }
            }

            val memberBalances = allMembers.map { member ->
                TripMemberBalance(
                    memberName = member,
                    owedByMemberMinor = owedByMember[member] ?: 0L,
                    paidBackMinor = paidBackByMember[member] ?: 0L,
                    entries = entriesByMember[member]
                        ?.sortedWith(compareByDescending<TransactionDetailRow> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
                        .orEmpty(),
                )
            }.sortedByDescending { it.netOwedToYouMinor }

            val totalPaidGross = expenses.sumOf { it.amountMinor + it.tripSettledMinor }
            val totalSettledBack = expenses.sumOf { it.tripSettledMinor }
            val totals = TripTotals.of(counted, payments)

            val dayCount = if (startDate != null && endDate != null) {
                (endDate.toEpochDay() - startDate.toEpochDay() + 1L).coerceAtLeast(1L)
            } else {
                expenses.map { it.dateEpochDay }.distinct().size.toLong().coerceAtLeast(1L)
            }
            val dailyAverage = if (total > 0L) total / dayCount else 0L

            val dailySpendBars = expenses
                .groupBy { dateOfEpochDay(it.dateEpochDay) }
                .mapValues { (_, txs) -> txs.sumOf { it.tripBillMinor } }
                .entries
                .sortedBy { it.key }
                .map { it.key to it.value }
            val yourDays = expenses.groupBy { dateOfEpochDay(it.dateEpochDay) }.mapValues { (_, txs) -> txs.sumOf { it.tripShareMinor } }

            val biggestExpense = expenses.maxByOrNull { it.tripBillMinor }?.let(::real)

            TripSummary(
                tripEntity = entity,
                tripName = entity.name,
                totalSpentMinor = total,
                totalPaidGrossMinor = totalPaidGross,
                totalSettledBackMinor = totalSettledBack,
                yourNetSpentMinor = totals.yourShareMinor,
                totalOwedToYouMinor = totals.owedToYouMinor,
                dailyAverageMinor = dailyAverage,
                yourDailyBars = dailySpendBars.map { (day, _) -> day to (yourDays[day] ?: 0L) },
                yourDailyAverageMinor = totals.yourShareMinor / dayCount,
                entryCount = list.size,
                startDate = startDate,
                endDate = endDate,
                members = allMembers,
                group = TripGroup.of(allMembers, counted, payments),
                budgetMinor = entity.budgetMinor,
                memberBalances = memberBalances,
                dailySpendBars = dailySpendBars,
                biggestExpense = biggestExpense,
                categories = catBreakdown,
                transactions = list.sortedWith(
                    compareByDescending<TransactionDetailRow> { it.dateEpochDay }
                        .thenByDescending { it.createdAtMillis },
                ),
            )
        }.sortedByDescending { it.endDate ?: dateOfEpochDay(it.tripEntity.createdAtMillis / 86_400_000L) }
    }
}

/** Everyone you've split with or lent to outside trips, biggest balance first. */
object SettleUp {
    fun people(allTxs: List<TransactionDetailRow>): List<SettleUpPerson> {
        val normalizeRegex = Regex("""\s*\((?:recieve|receive|owe)\)\s*$""", RegexOption.IGNORE_CASE)
        val givenMap = linkedMapOf<String, Long>()
        val receivedMap = linkedMapOf<String, Long>()
        val entriesMap = linkedMapOf<String, MutableList<TransactionDetailRow>>()

        fun canonicalPerson(raw: String): String {
            val trimmed = raw.trim()
            val existing = (givenMap.keys + receivedMap.keys + entriesMap.keys)
                .firstOrNull { it.equals(trimmed, ignoreCase = true) }
            return existing ?: trimmed
        }

        // Keep Friend Settle-Up strictly separate from Trips
        val heldMap = linkedMapOf<String, Long>()
        allTxs
            .filter { it.tripTag.isNullOrBlank() }
            .forEach { tx ->
            // Held money used up or given back: kept in their list as a log, counting nothing.
            if (HeldMoney.isHeld(tx.type, tx.via) && tx.amountMinor <= 0L) {
                tx.tripSplitWith?.trim()?.takeIf { it.isNotEmpty() }?.let { entriesMap.getOrPut(canonicalPerson(it)) { mutableListOf() }.add(tx) }
                return@forEach
            }
            val payerRaw = tx.tripPaidBy?.trim()?.takeIf { it.isNotEmpty() }
            if (tx.type == TransactionType.EXPENSE && payerRaw != null) {
                val payer = canonicalPerson(payerRaw)
                val yourShare = tx.tripOwedMinor.coerceIn(0L, tx.amountMinor)
                if (yourShare > 0L) {
                    receivedMap[payer] = (receivedMap[payer] ?: 0L) + yourShare
                }
                entriesMap.getOrPut(payer) { mutableListOf() }.add(tx)
                return@forEach
            }

            if (tx.type == TransactionType.EXPENSE) {
                val initialShares = TripSettlementEngine.initialMemberShares(
                    type = tx.type,
                    tripOwedMinor = tx.tripOwedMinor,
                    tripSettledMinor = tx.tripSettledMinor,
                    tripSplitWith = tx.tripSplitWith,
                    tripSplitShares = tx.tripSplitShares,
                    tripPaidBy = tx.tripPaidBy,
                )
                if (initialShares.isNotEmpty()) {
                    val settledShares = TripSettlementEngine.settledMemberShares(tx.tripSettledShares)
                    initialShares.forEach { (rawName, initialShare) ->
                        val person = canonicalPerson(rawName)
                        givenMap[person] = (givenMap[person] ?: 0L) + initialShare
                        val settledAmt = settledShares.entries
                            .firstOrNull { it.key.equals(rawName, ignoreCase = true) }
                            ?.value ?: 0L
                        if (settledAmt > 0L) {
                            receivedMap[person] = (receivedMap[person] ?: 0L) + settledAmt
                        }
                        entriesMap.getOrPut(person) { mutableListOf() }.add(tx)
                    }
                    return@forEach
                }
                // A bill for friends refunded in full owes nothing now; it stays in their list as a log.
                val named = tx.tripSplitWith?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
                if (named.isNotEmpty() && tx.tripPaidBy.isNullOrBlank() && tx.description.contains("refunded", ignoreCase = true)) {
                    named.forEach { entriesMap.getOrPut(canonicalPerson(it)) { mutableListOf() }.add(tx) }
                    return@forEach
                }
            } else if (tx.type == TransactionType.INCOME) {
                val splitList = tx.tripSplitWith
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty()
                if (splitList.isNotEmpty()) {
                    val backMinor = if (tx.tripOwedMinor > 0L) tx.tripOwedMinor else tx.amountMinor
                    val perPerson = backMinor / splitList.size
                    val rem = backMinor % splitList.size
                    splitList.forEachIndexed { idx, rawName ->
                        val person = canonicalPerson(rawName)
                        val share = perPerson + if (idx == 0) rem else 0L
                        receivedMap[person] = (receivedMap[person] ?: 0L) + share
                        if (HeldMoney.isHeld(tx.type, tx.via)) heldMap[person] = (heldMap[person] ?: 0L) + share
                        entriesMap.getOrPut(person) { mutableListOf() }.add(tx)
                    }
                    return@forEach
                }
            }

            // Fallback: legacy category-based friend tracking (e.g. "Friends", "X (receive)")
            val catName = tx.categoryName ?: return@forEach
            val isReceiveCat = normalizeRegex.containsMatchIn(catName)
            val baseName = catName.replace(normalizeRegex, "").trim()
            val isKnownSettleCat = isReceiveCat ||
                baseName.equals("Friends", ignoreCase = true) ||
                baseName.equals("Loan", ignoreCase = true) ||
                baseName.equals("Lend", ignoreCase = true)
            if (isKnownSettleCat && baseName.isNotEmpty()) {
                val person = canonicalPerson(baseName)
                if (tx.type == TransactionType.EXPENSE) {
                    givenMap[person] = (givenMap[person] ?: 0L) + tx.amountMinor
                } else if (tx.type == TransactionType.INCOME) {
                    receivedMap[person] = (receivedMap[person] ?: 0L) + tx.amountMinor
                }
                entriesMap.getOrPut(person) { mutableListOf() }.add(tx)
            }
        }

        return entriesMap.map { (name, list) ->
            SettleUpPerson(
                personName = name,
                givenMinor = givenMap[name] ?: 0L,
                receivedMinor = receivedMap[name] ?: 0L,
                heldMinor = heldMap[name] ?: 0L,
                recentEntries = list
                    .sortedWith(compareByDescending<TransactionDetailRow> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
                    .take(20),
            )
        }.sortedWith(
            compareByDescending<SettleUpPerson> { kotlin.math.abs(it.netOwedToYouMinor) }
                .thenBy { it.personName.lowercase() },
        )
    }
}

/**
 * Friends put away from Settle up without deleting anything. Each archived name keeps the id of the newest entry
 * when it was archived: entries up to it stay in the records but leave Settle up; anything newer shows as usual.
 */
object SettleArchive {
    /** What Settle up shows, given every entry and the archived names (lower case) with their cut-off ids. */
    fun visible(all: List<TransactionDetailRow>, cutoffs: Map<String, Long>): List<SettleUpPerson> {
        val everyone = SettleUp.people(all)
        if (cutoffs.isEmpty()) return everyone
        // People archived at the same moment share one pass over the newer entries.
        val after = cutoffs.values.toSet().associateWith { cut -> SettleUp.people(all.filter { it.id > cut }) }
        return everyone.mapNotNull { person ->
            val cut = cutoffs[person.personName.trim().lowercase()] ?: return@mapNotNull person
            after.getValue(cut).firstOrNull { it.personName.equals(person.personName, ignoreCase = true) }
        }
    }

    /** The archived friends, as they stood when put away, for the Archived list. */
    fun archived(all: List<TransactionDetailRow>, cutoffs: Map<String, Long>): List<SettleUpPerson> {
        if (cutoffs.isEmpty()) return emptyList()
        val before = cutoffs.values.toSet().associateWith { cut -> SettleUp.people(all.filter { it.id <= cut }) }
        return cutoffs.mapNotNull { (name, cut) -> before.getValue(cut).firstOrNull { it.personName.trim().lowercase() == name } }
            .sortedBy { it.personName.lowercase() }
    }
}
