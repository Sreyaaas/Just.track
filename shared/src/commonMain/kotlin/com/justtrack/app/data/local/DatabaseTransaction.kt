package com.justtrack.app.data.local

/** Runs [block] in one write transaction: all of it is saved, or none of it. */
expect suspend fun <R> JustTrackDatabase.inTransaction(block: suspend () -> R): R
