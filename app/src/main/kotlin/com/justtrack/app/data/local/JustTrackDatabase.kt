package com.justtrack.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        InvestmentEntity::class,
        TripEntity::class,
        WishlistItemEntity::class,
        SavedItemPresetEntity::class,
        RecurringBillEntity::class,
    ],
    version = 13,
    exportSchema = false,
)
@TypeConverters(RoomConverters::class)
abstract class JustTrackDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun investmentDao(): InvestmentDao
    abstract fun tripDao(): TripDao
    abstract fun wishlistDao(): WishlistDao
    abstract fun savedItemPresetDao(): SavedItemPresetDao
    abstract fun recurringBillDao(): RecurringBillDao

    companion object {
        @Volatile
        private var instance: JustTrackDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `investments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `investedMinor` INTEGER NOT NULL,
                        `currentValueMinor` INTEGER NOT NULL,
                        `currency` TEXT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `tripTag` TEXT")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `excludeFromBudget` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trips` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `startDateEpochDay` INTEGER,
                        `endDateEpochDay` INTEGER,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_trips_name` ON `trips` (`name`)")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `trips` ADD COLUMN `membersCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `trips` ADD COLUMN `budgetMinor` INTEGER")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `tripSplitWith` TEXT")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `tripOwedMinor` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `tripSplitShares` TEXT")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `tripPaidBy` TEXT")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wishlist_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `storeName` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `priceMinor` INTEGER NOT NULL,
                        `currency` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `coolDownDays` INTEGER NOT NULL,
                        `createdAtEpochDay` INTEGER NOT NULL,
                        `resolvedAtEpochDay` INTEGER,
                        `notes` TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `tripSettledMinor` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `tripSettledShares` TEXT")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DELETE FROM `categories` WHERE LOWER(`name`) IN ('sourav', 'sourav(recieve)')")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_item_presets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `normalizedKey` TEXT NOT NULL,
                        `categoryId` INTEGER,
                        `txType` TEXT NOT NULL,
                        `defaultAmountMinor` INTEGER NOT NULL,
                        `currency` TEXT NOT NULL,
                        `useCount` INTEGER NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `lastUsedMillis` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_saved_item_presets_normalizedKey` ON `saved_item_presets` (`normalizedKey`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recurring_bills` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `currency` TEXT NOT NULL,
                        `categoryId` INTEGER,
                        `accountId` INTEGER NOT NULL,
                        `billingCycle` TEXT NOT NULL,
                        `nextDueEpochDay` INTEGER NOT NULL,
                        `lastPaidEpochDay` INTEGER,
                        `reminderDaysBefore` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        /** Bills remember their day of the month, filled in from each bill's current due date. */
        internal val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `recurring_bills` ADD COLUMN `anchorDayOfMonth` INTEGER")
                db.execSQL(
                    "UPDATE `recurring_bills` SET `anchorDayOfMonth` = " +
                        "CAST(strftime('%d', `nextDueEpochDay` * 86400, 'unixepoch') AS INTEGER) " +
                        "WHERE `billingCycle` != 'WEEKLY'",
                )
            }
        }

        /** Trips can carry a savings goal. */
        internal val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `trips` ADD COLUMN `savingsGoalMinor` INTEGER")
                db.execSQL("ALTER TABLE `trips` ADD COLUMN `savedMinor` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `trips` ADD COLUMN `savingsByEpochDay` INTEGER")
            }
        }

        fun getInstance(context: Context): JustTrackDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    JustTrackDatabase::class.java,
                    "just_track.db",
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                    )
                    .build()
                    .also { instance = it }
            }
        }
    }
}
