package com.justtrack.app.shared

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.justtrack.app.data.local.JustTrackDatabase
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

private var store: JustTrackStore? = null

/** The app's one store, with the database kept in the app's Documents folder. */
@OptIn(ExperimentalForeignApi::class)
fun sharedStore(): JustTrackStore = store ?: run {
    val documents = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )?.path ?: error("No Documents folder")
    val db = Room.databaseBuilder<JustTrackDatabase>(name = "$documents/just_track.db")
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
    JustTrackStore(db).also { store = it }
}
