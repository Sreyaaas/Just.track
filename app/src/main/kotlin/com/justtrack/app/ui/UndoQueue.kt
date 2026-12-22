package com.justtrack.app.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * What Undo can put back right now. Deletes that come one after another are offered together ("3 entries deleted"),
 * so a second one never takes the first one's Undo away.
 */
class UndoQueue {
    class Offer(val kind: String, val message: String, val restores: List<suspend () -> Unit>)

    private val _offer = MutableStateFlow<Offer?>(null)
    val offer: StateFlow<Offer?> = _offer

    /** [message] says it for that many: 1 for a single one. */
    fun add(kind: String, restore: suspend () -> Unit, message: (Int) -> String) = _offer.update { now ->
        val restores = if (now?.kind == kind) now.restores + restore else listOf(restore)
        Offer(kind, message(restores.size), restores)
    }

    /** Takes [offer] off the screen. False when a newer one has replaced it or it was already taken. */
    fun take(offer: Offer): Boolean = _offer.compareAndSet(offer, null)

    /** Newest first, so each goes back to how things were just before it. */
    suspend fun run(offer: Offer) = offer.restores.asReversed().forEach { it() }
}
