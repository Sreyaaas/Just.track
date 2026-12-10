package com.justtrack.app.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Settle-ups and bill payments from the last 24 hours, so an accidental tap can be reverted even
 * after the app was closed. Stored in its own SharedPreferences file (no database schema change).
 * The entry types and codec are in the shared module (UndoModels.kt).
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
        @Volatile
        private var shared: UndoJournal? = null

        /** One for the whole app, so a settle from a notification shows up in the open app too. */
        fun get(context: Context): UndoJournal = shared ?: synchronized(this) { shared ?: UndoJournal(context).also { shared = it } }

        const val WINDOW_MILLIS: Long = UndoJournalCodec.WINDOW_MILLIS
        private const val MAX_ENTRIES = 50
        private const val KEY = "entries_v1"
    }
}
