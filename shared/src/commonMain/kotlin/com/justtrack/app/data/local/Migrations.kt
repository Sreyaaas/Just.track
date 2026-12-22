package com.justtrack.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Upgrades used by both the Android and the iPhone app. Older, Android-only ones are in JustTrackDatabaseBuilder. */
val SHARED_MIGRATIONS: Array<Migration> get() = arrayOf(MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39, MIGRATION_39_40, MIGRATION_40_41)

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

/** Cards & coupons, Places, Watchlist and Side income. Adds two columns and seven tables. */
internal val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `cardId` INTEGER")
        connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `jobId` INTEGER")
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `cards` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `currency` TEXT NOT NULL,
                `lowMinor` INTEGER,
                `words` TEXT NOT NULL,
                `categoryId` INTEGER,
                `tip` TEXT NOT NULL,
                `expiryEpochDay` INTEGER,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `card_moves` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `cardId` INTEGER NOT NULL,
                `kind` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `dateEpochDay` INTEGER NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_card_moves_cardId` ON `card_moves` (`cardId`)")
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `coupons` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `store` TEXT NOT NULL,
                `code` TEXT NOT NULL,
                `valueMinor` INTEGER,
                `currency` TEXT NOT NULL,
                `expiryEpochDay` INTEGER,
                `usedEpochDay` INTEGER,
                `notes` TEXT NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `places` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `city` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `recommendedBy` TEXT NOT NULL,
                `url` TEXT NOT NULL,
                `isBucket` INTEGER NOT NULL,
                `isFavourite` INTEGER NOT NULL,
                `isDone` INTEGER NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `place_visits` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `placeId` INTEGER NOT NULL,
                `dateEpochDay` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_place_visits_placeId_dateEpochDay` ON `place_visits` (`placeId`, `dateEpochDay`)")
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `watch_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `season` INTEGER NOT NULL,
                `episode` INTEGER NOT NULL,
                `rating` INTEGER NOT NULL,
                `recommendedBy` TEXT NOT NULL,
                `whereTo` TEXT NOT NULL,
                `url` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `finishedEpochDay` INTEGER,
                `touchedEpochDay` INTEGER,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `side_jobs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `client` TEXT NOT NULL,
                `work` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `dueEpochDay` INTEGER,
                `doneEpochDay` INTEGER,
                `notes` TEXT NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }
}

/** Payments that settle a trip. Adds a table. */
internal val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `trip_payments` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `tripName` TEXT NOT NULL,
                `fromName` TEXT NOT NULL,
                `toName` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `dateEpochDay` INTEGER NOT NULL,
                `createdAtMillis` INTEGER NOT NULL,
                `note` TEXT NOT NULL
            )
            """.trimIndent(),
        )
    }
}

/** Which metro a card is drawn as. Adds a column. */
internal val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `cards` ADD COLUMN `design` TEXT NOT NULL DEFAULT ''")
    }
}

/** Credit cards. Adds columns. */
internal val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(connection: SQLiteConnection) {
        listOf("accountId", "limitMinor", "billDay", "dueDay").forEach {
            connection.execSQL("ALTER TABLE `cards` ADD COLUMN `$it` INTEGER")
        }
    }
}

/** Which account an investment was paid from. */
internal val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `investment_moves` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `investmentId` INTEGER NOT NULL,
                `accountId` INTEGER,
                `amountMinor` INTEGER NOT NULL,
                `dateEpochDay` INTEGER NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_investment_moves_investmentId` ON `investment_moves` (`investmentId`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_investment_moves_accountId` ON `investment_moves` (`accountId`)")
    }
}

/** A credit card's yearly fee. Adds columns. */
internal val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(connection: SQLiteConnection) {
        listOf("feeMinor", "feeEpochDay", "feeWaivedAtMinor").forEach {
            connection.execSQL("ALTER TABLE `cards` ADD COLUMN `$it` INTEGER")
        }
    }
}

/** Which bill an expense paid. Adds a column. */
internal val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `billId` INTEGER")
    }
}

/** Which app an expense went through (Swiggy, Rapido...). Adds a column. */
internal val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `via` TEXT")
    }
}

/** Where a split's paybacks came in. Adds a column. */
internal val MIGRATION_23_24 = object : Migration(23, 24) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `paybackAccountId` INTEGER")
    }
}

/** To-do lists. Adds two tables. */
internal val MIGRATION_24_25 = object : Migration(24, 25) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `todo_lists` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `emoji` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `todo_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `listId` INTEGER NOT NULL,
                `text` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `url` TEXT NOT NULL,
                `isDone` INTEGER NOT NULL,
                `doneAtMillis` INTEGER,
                `sortOrder` INTEGER NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_todo_items_listId` ON `todo_items` (`listId`)")
    }
}

/** Lists: pin, archive, prices and daily repeats. Adds columns. */
internal val MIGRATION_25_26 = object : Migration(25, 26) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `todo_lists` ADD COLUMN `isPinned` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `todo_lists` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `todo_items` ADD COLUMN `priceMinor` INTEGER")
        connection.execSQL("ALTER TABLE `todo_items` ADD COLUMN `repeatDaily` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `todo_items` ADD COLUMN `streak` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `todo_items` ADD COLUMN `expenseTxId` INTEGER")
    }
}

/** IPO applications. Adds columns. */
internal val MIGRATION_26_27 = object : Migration(26, 27) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `investments` ADD COLUMN `ipoStatus` TEXT")
        connection.execSQL("ALTER TABLE `investments` ADD COLUMN `ipoListingEpochDay` INTEGER")
        connection.execSQL("ALTER TABLE `investments` ADD COLUMN `ipoAppliedMinor` INTEGER")
    }
}

/** SIPs. Adds columns. */
internal val MIGRATION_27_28 = object : Migration(27, 28) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `investments` ADD COLUMN `sipAmountMinor` INTEGER")
        connection.execSQL("ALTER TABLE `investments` ADD COLUMN `sipDay` INTEGER")
        connection.execSQL("ALTER TABLE `investments` ADD COLUMN `sipAccountId` INTEGER")
        connection.execSQL("ALTER TABLE `investments` ADD COLUMN `sipLastEpochDay` INTEGER")
    }
}

/** Which app an investment is in. Adds a column. */
internal val MIGRATION_28_29 = object : Migration(28, 29) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `investments` ADD COLUMN `platform` TEXT")
    }
}

/** Lists: reminders on items, a trip and what to do about logging. Adds columns. */
internal val MIGRATION_29_30 = object : Migration(29, 30) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `todo_lists` ADD COLUMN `tripName` TEXT")
        connection.execSQL("ALTER TABLE `todo_lists` ADD COLUMN `logMode` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `todo_items` ADD COLUMN `remindAtMillis` INTEGER")
        connection.execSQL("ALTER TABLE `todo_items` ADD COLUMN `remindedAtMillis` INTEGER")
    }
}

/** What an expense was bought for: a trip, without being part of it. Adds a column. */
internal val MIGRATION_30_31 = object : Migration(30, 31) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `boughtForTrip` TEXT")
    }
}

/** How many episodes each season of a series has, so +1 episode can go on to the next. Adds a column. */
internal val MIGRATION_32_33 = object : Migration(32, 33) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `seasonLengths` TEXT NOT NULL DEFAULT ''")
    }
}

/**
 * Only for a test build that had one number for the season's length (`seasonEpisodes`) at version 33: it becomes
 * that season's entry in `seasonLengths`. Anywhere else this finds the table already right and does nothing.
 */
internal val MIGRATION_33_34 = object : Migration(33, 34) {
    override fun migrate(connection: SQLiteConnection) {
        val columns = mutableListOf<String>()
        connection.prepare("PRAGMA table_info(`watch_items`)").use { while (it.step()) columns += it.getText(1) }
        if ("seasonEpisodes" !in columns) return
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `seasonLengths` TEXT NOT NULL DEFAULT ''")
        // "10" for a first season of ten; ",,12" for a third of twelve.
        connection.execSQL("UPDATE `watch_items` SET `seasonLengths` = substr(',,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,', 1, `season` - 1) || `seasonEpisodes` WHERE `seasonEpisodes` > 0 AND `season` BETWEEN 1 AND 50")
        connection.execSQL("ALTER TABLE `watch_items` DROP COLUMN `seasonEpisodes`")
    }
}

/** A card's top-up QR. Adds a column. */
internal val MIGRATION_31_32 = object : Migration(31, 32) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `cards` ADD COLUMN `topUpLink` TEXT")
    }
}

/** Archive support for cards and coupons so permanent deletion only happens from Archive. */
internal val MIGRATION_34_35 = object : Migration(34, 35) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `cards` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `coupons` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0")
    }
}

/** A metro ride's stations. Adds two columns. */
internal val MIGRATION_35_36 = object : Migration(35, 36) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `fromStop` TEXT")
        connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `toStop` TEXT")
    }
}

/** Deposits: an interest rate and a maturity day. Adds two columns. */
internal val MIGRATION_36_37 = object : Migration(36, 37) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `investments` ADD COLUMN `ratePercent` REAL")
        connection.execSQL("ALTER TABLE `investments` ADD COLUMN `maturityEpochDay` INTEGER")
    }
}

/** Recharges: operator, number, validity and data, on recurring bills. */
internal val MIGRATION_37_38 = object : Migration(37, 38) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `recurring_bills` ADD COLUMN `rechargeOperator` TEXT")
        connection.execSQL("ALTER TABLE `recurring_bills` ADD COLUMN `rechargeNumber` TEXT")
        connection.execSQL("ALTER TABLE `recurring_bills` ADD COLUMN `validityDays` INTEGER")
        connection.execSQL("ALTER TABLE `recurring_bills` ADD COLUMN `dataPerDay` TEXT")
    }
}

/** Watchlist: who made it, the format, and page or hours progress. */
internal val MIGRATION_38_39 = object : Migration(38, 39) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `creator` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `format` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `progress` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `progressTotal` INTEGER NOT NULL DEFAULT 0")
    }
}

/** Watchlist details an AI can fill in: year, genres, cast, scores and the rest. */
internal val MIGRATION_39_40 = object : Migration(39, 40) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `year` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `genres` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `runtimeMinutes` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `language` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `castNames` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `synopsis` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `scores` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `ageRating` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `vibe` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `similar` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `awards` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `watch_items` ADD COLUMN `trivia` TEXT NOT NULL DEFAULT ''")
    }
}

/** Places and side jobs: the details an AI or you fill in, kept as JSON so more can be added without another change here. */
internal val MIGRATION_40_41 = object : Migration(40, 41) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `places` ADD COLUMN `facts` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `side_jobs` ADD COLUMN `facts` TEXT NOT NULL DEFAULT ''")
    }
}
