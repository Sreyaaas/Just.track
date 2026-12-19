package com.justtrack.app.data

import com.justtrack.app.data.local.UndoEntry
import com.justtrack.app.data.local.UndoKind

/** Puts things back as they were before [entry]. False when they've been changed since. */
suspend fun TrackerRepository.undo(entry: UndoEntry): Boolean = when (entry.kind) {
    UndoKind.FRIEND_SETTLEMENT, UndoKind.TRIP_SETTLEMENT -> {
        val removed = entry.tripPaymentKey?.let { deleteTripPayment(it) } == true
        val unmade = deleteCreated(entry.createdTxIds)
        undoSettlement(entry.txBefore, entry.txAfter) > 0 || removed || unmade
    }
    UndoKind.BILL_PAYMENT, UndoKind.BILL_SKIP -> {
        val before = entry.billBefore
        val after = entry.billAfter
        before != null && after != null && undoRecurringBillAdvance(before, after, entry.loggedTransactionId)
    }
    UndoKind.REFUND -> {
        // A friend's money it kept for them goes with it.
        deleteCreated(entry.createdTxIds)
        val expense = undoSettlement(entry.txBefore, entry.txAfter) > 0
        (entry.refundId?.let { undoRefund(it, entry.loggedTransactionId) } ?: false) || expense
    }
}
