package com.justtrack.app.data.local

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class UndoKind {
    FRIEND_SETTLEMENT,
    TRIP_SETTLEMENT,
    BILL_PAYMENT,
    BILL_SKIP,
    REFUND,
}

/** The settlement-related fields of one transaction, captured before or after a settle. */
@Serializable
data class SettledTxState(
    val txId: Long,
    val amountMinor: Long,
    val tripOwedMinor: Long,
    val tripSettledMinor: Long,
    val tripSettledShares: String? = null,
    val tripSplitShares: String? = null,
    /** The note, when the action changed it. */
    val description: String? = null,
) {
    fun matches(tx: TransactionEntity): Boolean =
        tx.id == txId &&
            tx.amountMinor == amountMinor &&
            tx.tripOwedMinor == tripOwedMinor &&
            tx.tripSettledMinor == tripSettledMinor &&
            tx.tripSettledShares.orEmpty() == tripSettledShares.orEmpty() &&
            tx.tripSplitShares.orEmpty() == tripSplitShares.orEmpty()

    fun applyTo(tx: TransactionEntity): TransactionEntity = tx.copy(
        amountMinor = amountMinor,
        tripOwedMinor = tripOwedMinor,
        tripSettledMinor = tripSettledMinor,
        tripSettledShares = tripSettledShares,
        tripSplitShares = tripSplitShares,
        description = description ?: tx.description,
    )

    companion object {
        fun of(tx: TransactionEntity) = SettledTxState(
            txId = tx.id,
            amountMinor = tx.amountMinor,
            tripOwedMinor = tx.tripOwedMinor,
            tripSettledMinor = tx.tripSettledMinor,
            tripSettledShares = tx.tripSettledShares,
            tripSplitShares = tx.tripSplitShares,
        )

        fun withNote(tx: TransactionEntity) = of(tx).copy(description = tx.description)
    }
}

@Serializable
data class BillState(
    val billId: Long,
    val nextDueEpochDay: Long,
    val lastPaidEpochDay: Long? = null,
    val isTrial: Boolean = false,
)

/**
 * One undoable action. Kept flat (rather than a sealed hierarchy) so the stored JSON stays simple
 * and forward-compatible: unknown fields are ignored when reading.
 */
@Serializable
data class UndoEntry(
    val id: Long,
    val kind: UndoKind,
    val createdAtMillis: Long,
    val title: String,
    val amountMinor: Long = 0L,
    val currency: String = "INR",
    val personName: String? = null,
    val tripName: String? = null,
    val txBefore: List<SettledTxState> = emptyList(),
    val txAfter: List<SettledTxState> = emptyList(),
    val billBefore: BillState? = null,
    val billAfter: BillState? = null,
    val loggedTransactionId: Long? = null,
    val refundId: Long? = null,
    /** A trip payment recorded along with the settle. */
    val tripPaymentKey: Long? = null,
    /** Entries the action added, removed on undo. */
    val createdTxIds: List<Long> = emptyList(),
) {
    fun expiresAtMillis(): Long = createdAtMillis + UndoJournalCodec.WINDOW_MILLIS
}

/** Pure helpers, split out so they can be unit-tested without Android. */
object UndoJournalCodec {
    const val WINDOW_MILLIS: Long = 24L * 60L * 60L * 1000L

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(list: List<UndoEntry>): String = json.encodeToString(list)

    fun decode(raw: String?): List<UndoEntry> =
        if (raw.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString<List<UndoEntry>>(raw) }.getOrDefault(emptyList())

    fun live(list: List<UndoEntry>, nowMillis: Long): List<UndoEntry> =
        list.filter { nowMillis < it.expiresAtMillis() && it.createdAtMillis <= nowMillis + 60_000L }
}
