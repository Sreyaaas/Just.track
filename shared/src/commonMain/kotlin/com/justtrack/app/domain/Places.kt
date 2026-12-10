package com.justtrack.app.domain

import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceVisitEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType

/** How often you've been somewhere and what it cost. */
data class PlaceStats(
    val visits: Int,
    val lastEpochDay: Long?,
    val spentMinor: Long,
    /** Over the days that have a spend. */
    val perVisitMinor: Long,
)

object Places {
    /** An expense counts for a place when its note names it. Several on one day are one visit. */
    fun stats(place: PlaceEntity, visits: List<PlaceVisitEntity>, rows: List<TransactionDetailRow>, currency: String): PlaceStats {
        val spends = if (place.name.trim().length < 3) emptyList() else rows.filter {
            it.type == TransactionType.EXPENSE && it.currency.equals(currency, ignoreCase = true) && WordMatch.mentions(it.description, place.name)
        }
        val spendDays = spends.map { it.dateEpochDay }.toSet()
        val days = spendDays + visits.filter { it.placeId == place.id }.map { it.dateEpochDay }
        val total = spends.sumOf { it.mySpendMinor }
        return PlaceStats(days.size, days.maxOrNull(), total, if (spendDays.isEmpty()) 0L else total / spendDays.size)
    }

    /** Saved places in the cities a trip's name or notes mention. */
    fun forTrip(places: List<PlaceEntity>, tripName: String, tripNotes: String): List<PlaceEntity> =
        places.filter { it.city.isNotBlank() && (WordMatch.mentions(tripName, it.city) || WordMatch.mentions(tripNotes, it.city)) }
}
