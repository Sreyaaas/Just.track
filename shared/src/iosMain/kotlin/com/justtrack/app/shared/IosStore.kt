package com.justtrack.app.shared

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.SHARED_MIGRATIONS
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

private var tracker: Tracker? = null

/**
 * The app's one tracker, with the database in Application Support, out of sight of the Files app, and small
 * settings in [settings] (UserDefaults on the Swift side).
 */
@OptIn(ExperimentalForeignApi::class)
fun sharedTracker(settings: KeyValueStore): Tracker = tracker ?: run {
    val folder = NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )?.path ?: error("No Application Support folder")
    val db = Room.databaseBuilder<JustTrackDatabase>(name = "$folder/just_track.db")
        .setDriver(BundledSQLiteDriver())
        .addMigrations(*SHARED_MIGRATIONS)
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
    Tracker(db, settings).also { tracker = it }
}
