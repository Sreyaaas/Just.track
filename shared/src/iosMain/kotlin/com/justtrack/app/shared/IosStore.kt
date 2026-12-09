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

private var tracker: Tracker? = null

/**
 * The app's one tracker, with the database in the app's Documents folder and small settings in
 * [settings] (UserDefaults on the Swift side).
 */
@OptIn(ExperimentalForeignApi::class)
fun sharedTracker(settings: KeyValueStore): Tracker = tracker ?: run {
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
    Tracker(db, settings).also { tracker = it }
}
