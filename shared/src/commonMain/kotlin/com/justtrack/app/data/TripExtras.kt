package com.justtrack.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Small things about a trip that don't need a table. Trips are keyed by their lowercase name. */
@Serializable
data class TripExtras(
    /** People who went home early, so new expenses leave them out. */
    val left: Map<String, List<String>> = emptyMap(),
    /** Trips where everyone pays you or is paid by you. */
    val throughYou: Set<String> = emptySet(),
    /** Expenses and payments deleted here, by creation time, with when. Sent along with the trip. */
    val deletedExpenses: Map<String, Map<Long, Long>> = emptyMap(),
    val deletedPayments: Map<String, Map<Long, Long>> = emptyMap(),
    /** When an expense was last changed, to tell which phone has the newer one. */
    val edited: Map<String, Map<Long, Long>> = emptyMap(),
    /** The cover picked for a trip, by its [com.justtrack.app.domain.TripPlace] name. Without one the trip's name decides. */
    val covers: Map<String, String> = emptyMap(),
    /** Trips put away: kept whole, but out of the lists until they're brought back or deleted. */
    val archived: Set<String> = emptySet(),
    /** Bills said to be from the trip's cash, or not, by creation time. Others go by [com.justtrack.app.domain.TripCash]'s rule. */
    val cashBills: Map<String, Map<Long, Boolean>> = emptyMap(),
) {
    fun isArchived(trip: String): Boolean = key(trip) in archived

    fun withArchived(trip: String, on: Boolean): TripExtras = copy(archived = if (on) archived + key(trip) else archived - key(trip))

    fun cashBillsIn(trip: String): Map<Long, Boolean> = cashBills[key(trip)].orEmpty()

    fun withCashBill(trip: String, item: Long, fromCash: Boolean?): TripExtras {
        val next = if (fromCash == null) cashBillsIn(trip) - item else cashBillsIn(trip) + (item to fromCash)
        return copy(cashBills = if (next.isEmpty()) cashBills - key(trip) else cashBills + (key(trip) to next))
    }

    fun coverOf(trip: String): String? = covers[key(trip)]

    fun withCover(trip: String, cover: String?): TripExtras =
        copy(covers = if (cover == null) covers - key(trip) else covers + (key(trip) to cover))

    fun deletedExpensesIn(trip: String): Map<Long, Long> = deletedExpenses[key(trip)].orEmpty()

    fun deletedPaymentsIn(trip: String): Map<Long, Long> = deletedPayments[key(trip)].orEmpty()

    fun editedIn(trip: String): Map<Long, Long> = edited[key(trip)].orEmpty()

    private fun Map<String, Map<Long, Long>>.set(trip: String, item: Long, at: Long?): Map<String, Map<Long, Long>> {
        val now = this[key(trip)].orEmpty()
        val next = if (at == null) now - item else now + (item to at)
        return if (next.isEmpty()) this - key(trip) else this + (key(trip) to next)
    }

    fun expenseDeleted(trip: String, item: Long, at: Long): TripExtras =
        copy(deletedExpenses = deletedExpenses.set(trip, item, at), edited = edited.set(trip, item, null))

    fun paymentDeleted(trip: String, item: Long, at: Long): TripExtras = copy(deletedPayments = deletedPayments.set(trip, item, at))

    /** [at] is null when it isn't known to have changed since it was made. */
    fun expenseSaved(trip: String, item: Long, at: Long?): TripExtras = copy(
        deletedExpenses = deletedExpenses.set(trip, item, null),
        edited = if (at == null) edited else edited.set(trip, item, at),
    )

    fun paymentSaved(trip: String, item: Long): TripExtras = copy(deletedPayments = deletedPayments.set(trip, item, null))

    /** The times kept for these bills and payments as they were in [before], the rest as it is now. */
    fun takingBack(trip: String, before: TripExtras, bills: Set<Long>, payments: Set<Long>): TripExtras {
        var next = this
        bills.forEach {
            next = next.copy(
                deletedExpenses = next.deletedExpenses.set(trip, it, before.deletedExpensesIn(trip)[it]),
                edited = next.edited.set(trip, it, before.editedIn(trip)[it]),
            ).withCashBill(trip, it, before.cashBillsIn(trip)[it])
        }
        payments.forEach { next = next.copy(deletedPayments = next.deletedPayments.set(trip, it, before.deletedPaymentsIn(trip)[it])) }
        return next
    }

    fun leftEarly(trip: String): List<String> = left[key(trip)].orEmpty()

    fun hasLeft(trip: String, member: String): Boolean = leftEarly(trip).any { it.equals(member.trim(), ignoreCase = true) }

    fun settlesThroughYou(trip: String): Boolean = key(trip) in throughYou

    fun withLeft(trip: String, member: String, gone: Boolean): TripExtras {
        val others = leftEarly(trip).filterNot { it.equals(member.trim(), ignoreCase = true) }
        val now = if (gone) others + member.trim() else others
        return copy(left = if (now.isEmpty()) left - key(trip) else left + (key(trip) to now))
    }

    fun withThroughYou(trip: String, on: Boolean): TripExtras =
        copy(throughYou = if (on) throughYou + key(trip) else throughYou - key(trip))

    fun renamed(from: String, to: String): TripExtras {
        if (key(from) == key(to)) return this
        fun <V> Map<String, V>.moved(): Map<String, V> = this[key(from)]?.let { this - key(from) + (key(to) to it) } ?: this
        return copy(
            left = left.moved(),
            deletedExpenses = deletedExpenses.moved(),
            deletedPayments = deletedPayments.moved(),
            edited = edited.moved(),
            covers = covers.moved(),
            cashBills = cashBills.moved(),
            archived = if (key(from) in archived) archived - key(from) + key(to) else archived,
            throughYou = if (key(from) in throughYou) throughYou - key(from) + key(to) else throughYou,
        )
    }

    fun without(trip: String): TripExtras = copy(
        left = left - key(trip),
        throughYou = throughYou - key(trip),
        deletedExpenses = deletedExpenses - key(trip),
        deletedPayments = deletedPayments - key(trip),
        edited = edited - key(trip),
        covers = covers - key(trip),
        cashBills = cashBills - key(trip),
        archived = archived - key(trip),
    )

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        private fun key(trip: String) = trip.trim().lowercase()

        fun decode(raw: String?): TripExtras =
            raw?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() } ?: TripExtras()
    }
}

interface TripExtrasStorage {
    fun load(): TripExtras

    fun save(extras: TripExtras)

    /** Forgets everything when the app closes. */
    class InMemory : TripExtrasStorage {
        private var extras = TripExtras()
        override fun load() = extras
        override fun save(extras: TripExtras) {
            this.extras = extras
        }
    }
}
