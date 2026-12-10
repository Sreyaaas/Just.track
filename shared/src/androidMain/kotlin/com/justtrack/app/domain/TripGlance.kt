package com.justtrack.app.domain

import com.justtrack.app.data.local.TripEntity
import java.time.LocalDate

object TripGlance {
    /** "In 12 days", "Day 3 of 6", "Ended 4 days ago"; null when the trip has no dates. */
    fun status(start: LocalDate?, end: LocalDate?, today: LocalDate): String? {
        if (start == null) return null
        val untilStart = start.toEpochDay() - today.toEpochDay()
        if (untilStart > 1L) return "In $untilStart days"
        if (untilStart == 1L) return "Tomorrow"
        if (end == null) return "Day ${1 - untilStart}"
        val sinceEnd = today.toEpochDay() - end.toEpochDay()
        return when {
            sinceEnd <= 0L -> "Day ${1 - untilStart} of ${(end.toEpochDay() - start.toEpochDay() + 1L).coerceAtLeast(1L)}"
            sinceEnd == 1L -> "Ended yesterday"
            sinceEnd < 60L -> "Ended $sinceEnd days ago"
            else -> "Ended"
        }
    }

    /**
     * The one trip worth showing: the one switched on in the app, then one happening now, then one within two
     * weeks either way (the next one first; after a trip there's money to settle), then whatever is next or last.
     */
    fun pick(trips: List<TripEntity>, activeName: String?, today: LocalDate): TripEntity? {
        val day = today.toEpochDay()
        val start = { trip: TripEntity -> trip.startDateEpochDay }
        val end = { trip: TripEntity -> trip.endDateEpochDay ?: trip.startDateEpochDay }
        return trips.firstOrNull { activeName != null && it.name.equals(activeName, ignoreCase = true) }
            ?: trips.filter { (start(it) ?: Long.MAX_VALUE) <= day && (end(it) ?: Long.MIN_VALUE) >= day }.maxByOrNull { start(it)!! }
            ?: trips.filter { (start(it) ?: Long.MIN_VALUE) in day + 1..day + 14 }.minByOrNull { start(it)!! }
            ?: trips.filter { (end(it) ?: Long.MIN_VALUE) in day - 14..<day }.maxByOrNull { end(it)!! }
            ?: trips.filter { (start(it) ?: Long.MIN_VALUE) > day }.minByOrNull { start(it)!! }
            ?: trips.maxByOrNull { end(it) ?: (it.createdAtMillis / 86_400_000L) }
    }
}
