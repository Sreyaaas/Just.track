package com.justtrack.app.data.local

import androidx.room.withTransaction

actual suspend fun <R> JustTrackDatabase.inTransaction(block: suspend () -> R): R = withTransaction { block() }
