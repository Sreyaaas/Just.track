package com.justtrack.app.data.local

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection

// DAO calls made inside the block reuse this connection, so they join the transaction.
actual suspend fun <R> JustTrackDatabase.inTransaction(block: suspend () -> R): R =
    useWriterConnection { transactor -> transactor.immediateTransaction { block() } }
