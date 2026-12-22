package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow

/** What's between you and a friend on one trip. More than zero is what they owe you. */
data class TripPart(val tripName: String, val netMinor: Long, val entries: List<TransactionDetailRow>)

/** One friend and everything between you: everyday money and every trip, added up. */
data class FriendBalance(val name: String, val everyday: SettleUpPerson?, val trips: List<TripPart>) {
    val everydayMinor: Long get() = everyday?.netOwedToYouMinor ?: 0L
    val netMinor: Long get() = everydayMinor + trips.sumOf { it.netMinor }

    /** Nothing left anywhere. Two parts that cancel out are still two things to settle. */
    val settled: Boolean get() = everydayMinor == 0L && trips.all { it.netMinor == 0L }

    companion object {
        /** [people] with what [trips] still have between you. Friends you only know from a trip are in it too. */
        fun build(people: List<SettleUpPerson>, trips: List<TripSummary>): List<FriendBalance> {
            val parts = LinkedHashMap<String, Pair<String, MutableList<TripPart>>>()
            trips.forEach { trip ->
                trip.memberBalances.filter { it.netOwedToYouMinor != 0L }.forEach { m ->
                    parts.getOrPut(m.memberName.trim().lowercase()) { m.memberName.trim() to mutableListOf() }
                        .second.add(TripPart(trip.tripName, m.netOwedToYouMinor, m.entries))
                }
            }
            val known = people.map { p -> FriendBalance(p.personName, p, parts.remove(p.personName.trim().lowercase())?.second.orEmpty()) }
            return known + parts.values.map { (name, on) -> FriendBalance(name, null, on) }
        }
    }
}
