package com.justtrack.app.shared

import com.justtrack.app.data.RecurringIouStorage
import com.justtrack.app.data.TripExtras
import com.justtrack.app.data.TripExtrasStorage
import com.justtrack.app.data.local.UndoEntry
import com.justtrack.app.data.local.UndoJournalCodec
import com.justtrack.app.data.local.nowMillis
import com.justtrack.app.domain.RecurringIou
import com.justtrack.app.domain.RecurringIous

/** Small text settings kept outside the database. The iPhone app backs this with UserDefaults. */
interface KeyValueStore {
    fun getString(key: String): String?

    fun putString(key: String, value: String?)
}

/** Keeps values in memory only; for tests and previews. */
class MemoryKeyValueStore : KeyValueStore {
    private val values = mutableMapOf<String, String>()

    override fun getString(key: String): String? = values[key]

    override fun putString(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = value
    }
}

internal class KeyValueIouStorage(private val store: KeyValueStore) : RecurringIouStorage {
    override fun load(): List<RecurringIou> = RecurringIous.decode(store.getString(KEY))

    override fun save(rules: List<RecurringIou>) = store.putString(KEY, RecurringIous.encode(rules))

    companion object {
        const val KEY = "recurring_ious"
    }
}

internal class KeyValueTripExtras(private val store: KeyValueStore) : TripExtrasStorage {
    override fun load(): TripExtras = TripExtras.decode(store.getString("trip_extras"))

    override fun save(extras: TripExtras) = store.putString("trip_extras", extras.encode())
}

/** Settle-ups and bill payments from the last 24 hours, the same as Android's undo journal. */
class UndoBook(private val store: KeyValueStore, private val clock: () -> Long = { nowMillis() }) {

    fun entries(): List<UndoEntry> = UndoJournalCodec.live(UndoJournalCodec.decode(store.getString(KEY)), clock())

    fun add(entry: UndoEntry) = save(listOf(entry) + entries())

    fun remove(id: Long) = save(entries().filterNot { it.id == id })

    fun find(id: Long): UndoEntry? = entries().firstOrNull { it.id == id }

    fun newId(): Long = clock() * 1000 + (0..999).random()

    private fun save(list: List<UndoEntry>) {
        store.putString(KEY, UndoJournalCodec.encode(UndoJournalCodec.live(list, clock()).take(MAX_ENTRIES)))
    }

    private companion object {
        const val KEY = "undo_entries_v1"
        const val MAX_ENTRIES = 50
    }
}
