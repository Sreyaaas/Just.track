package com.justtrack.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Upgrades used by both the Android and the iPhone app. Older, Android-only ones are in JustTrackDatabaseBuilder. */
val SHARED_MIGRATIONS: Array<Migration> get() = arrayOf(MIGRATION_14_15)

/** Free trials and refunds. Adds a column and a table. */
internal val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `recurring_bills` ADD COLUMN `isTrial` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `refunds` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `expectedEpochDay` INTEGER NOT NULL,
                `receivedEpochDay` INTEGER,
                `notes` TEXT NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }
}
