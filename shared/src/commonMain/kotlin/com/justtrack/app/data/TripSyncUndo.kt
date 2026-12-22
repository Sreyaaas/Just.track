package com.justtrack.app.data

import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.TripPaymentEntity
import com.justtrack.app.data.local.inTransaction
import com.justtrack.app.domain.TripShareFile
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * How a trip was before the last sync, and how the sync left it. Kept in a file, as a sync that went wrong is often
 * noticed long after the message about it has gone.
 */
@Serializable
data class TripSyncUndo(
    val tripName: String,
    val senderName: String,
    val atMillis: Long,
    val tripBefore: TripEntity?,
    val billsBefore: List<TransactionEntity>,
    val billsAfter: List<TransactionEntity>,
    val paymentsBefore: List<TripPaymentEntity>,
    val paymentsAfter: List<TripPaymentEntity>,
    val extrasBefore: TripExtras,
    /** Tickets that came with it. They live outside the database, so whoever undoes this takes them out. */
    val tickets: List<com.justtrack.app.domain.Ticket> = emptyList(),
) {
    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fun decode(raw: String?): TripSyncUndo? = raw?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() }
    }
}

/** Every bill a sync of [file] could touch: the trip's own, and ones it knows that are outside the trip here. */
private suspend fun TrackerRepository.billsNear(tripName: String, file: TripShareFile): List<TransactionEntity> {
    val keys = file.expenses.map { it.key }.toSet()
    return db.transactionDao().getAll().filter { it.type == TransactionType.EXPENSE && (it.tripTag.equals(tripName, ignoreCase = true) || it.createdAtMillis in keys) }
}

/** Brings in the chosen changes, and hands back what puts the trip as it was. Null when nothing changed. */
suspend fun TrackerRepository.importTripShareUndoable(file: TripShareFile, me: String, keys: Set<Long>): Pair<Int, TripSyncUndo?> {
    val known = tripOnThisPhone(file)
    val name = known?.name ?: file.trip.name.trim()
    val bills = billsNear(name, file)
    val payments = db.tripPaymentDao().getForTrip(name)
    val extras = tripExtrasNow()
    val count = importTripShare(file, me, keys)
    if (count == 0) return 0 to null
    fun <T> List<T>.changedFrom(other: List<T>): List<T> = other.toSet().let { was -> filter { it !in was } }
    val billsNow = billsNear(name, file)
    val paymentsNow = db.tripPaymentDao().getForTrip(name)
    return count to TripSyncUndo(
        name, file.senderName, com.justtrack.app.data.local.nowMillis(), known,
        bills.changedFrom(billsNow), billsNow.changedFrom(bills), payments.changedFrom(paymentsNow), paymentsNow.changedFrom(payments), extras,
    )
}

/**
 * Puts back what a sync changed. Anything changed again since is left as it is, and counted in what's returned,
 * so this can't throw away later work.
 */
suspend fun TrackerRepository.undoTripSync(undo: TripSyncUndo): Int {
    var left = 0
    val putBack = mutableSetOf<Long>()
    val putBackPayments = mutableSetOf<Long>()
    db.inTransaction {
        val dao = db.transactionDao()
        val before = undo.billsBefore.associateBy { it.id }
        val after = undo.billsAfter.associateBy { it.id }
        (before.keys + after.keys).forEach { id ->
            val was = before[id]
            if (dao.findById(id) != after[id]) { left++; return@forEach }
            when {
                was == null -> dao.deleteById(id)
                after[id] == null -> dao.insert(was)
                else -> dao.update(was)
            }
            putBack += (was ?: after.getValue(id)).createdAtMillis
        }
        val payments = db.tripPaymentDao()
        val beforePaid = undo.paymentsBefore.associateBy { it.id }
        val afterPaid = undo.paymentsAfter.associateBy { it.id }
        (beforePaid.keys + afterPaid.keys).forEach { id ->
            val was = beforePaid[id]
            if (payments.getAll().firstOrNull { it.id == id } != afterPaid[id]) { left++; return@forEach }
            when {
                was == null -> payments.deleteById(id)
                afterPaid[id] == null -> payments.insert(was)
                else -> payments.update(was)
            }
            putBackPayments += (was ?: afterPaid.getValue(id)).createdAtMillis
        }
        val trip = db.tripDao().findByNameIgnoreCase(undo.tripName)
        val tripWas = undo.tripBefore
        if (trip != null && left == 0) {
            if (tripWas != null) {
                db.tripDao().update(trip.copy(membersCsv = tripWas.membersCsv, startDateEpochDay = tripWas.startDateEpochDay, endDateEpochDay = tripWas.endDateEpochDay))
            } else if (dao.getForTripOrdered(trip.name).isEmpty() && payments.getForTrip(trip.name).isEmpty()) {
                db.tripDao().deleteById(trip.id)
            }
        }
    }
    // When each was changed or deleted goes back too, or the next sync would think this phone's copy is the newer one.
    updateTripExtras { it.takingBack(undo.tripName, undo.extrasBefore, putBack, putBackPayments) }
    refreshAfterSync()
    return left
}
