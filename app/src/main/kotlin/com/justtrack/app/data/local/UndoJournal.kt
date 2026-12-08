package com.justtrack.app.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class UndoKind {
    FRIEND_SETTLEMENT,
    TRIP_SETTLEMENT,
    BILL_PAYMENT,
    BILL_SKIP,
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
    }
}

@Serializable
data class BillState(
    val billId: Long,
    val nextDueEpochDay: Long,
    val lastPaidEpochDay: Long? = null,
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
) {
    fun expiresAtMillis(): Long = createdAtMillis + UndoJournal.WINDOW_MILLIS
}

/**
 * Settle-ups and bill payments from the last 24 hours, so an accidental tap can be reverted even
 * after the app was closed. Stored in its own SharedPreferences file (no database schema change).
 */
class UndoJournal(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("just_track_undo", Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<UndoEntry>> = _entries.asStateFlow()

    @Synchronized
    fun add(entry: UndoEntry) {
        save(listOf(entry) + current())
    }

    @Synchronized
    fun remove(id: Long) {
        save(current().filterNot { it.id == id })
    }

    fun find(id: Long): UndoEntry? = current().firstOrNull { it.id == id }

    /** Drops expired entries; call when a screen that shows them opens. */
    @Synchronized
    fun prune() {
        save(current())
    }

    fun newId(): Long = clock() * 1000 + (0..999).random()

    private fun current(): List<UndoEntry> = UndoJournalCodec.live(_entries.value, clock())

    private fun load(): List<UndoEntry> =
        UndoJournalCodec.live(UndoJournalCodec.decode(prefs.getString(KEY, null)), clock())

    private fun save(list: List<UndoEntry>) {
        val trimmed = UndoJournalCodec.live(list, clock()).take(MAX_ENTRIES)
        _entries.value = trimmed
        prefs.edit().putString(KEY, UndoJournalCodec.encode(trimmed)).apply()
    }

    companion object {
        const val WINDOW_MILLIS: Long = 24L * 60L * 60L * 1000L
        private const val MAX_ENTRIES = 50
        private const val KEY = "entries_v1"
    }
}

/** Pure helpers, split out so they can be unit-tested without Android. */
object UndoJournalCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(list: List<UndoEntry>): String = json.encodeToString(list)

    fun decode(raw: String?): List<UndoEntry> =
        if (raw.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString<List<UndoEntry>>(raw) }.getOrDefault(emptyList())

    fun live(list: List<UndoEntry>, nowMillis: Long): List<UndoEntry> =
        list.filter { nowMillis < it.expiresAtMillis() && it.createdAtMillis <= nowMillis + 60_000L }
}
