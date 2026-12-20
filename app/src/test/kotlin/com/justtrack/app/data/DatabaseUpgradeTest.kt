package com.justtrack.app.data

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CardMoveEntity
import com.justtrack.app.data.local.CardMoveKind
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceVisitEntity
import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.RefundEntity
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripPaymentEntity
import com.justtrack.app.data.local.getInstance
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Updating the app must keep everything that was saved before. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [26, 35])
class DatabaseUpgradeTest {
    @get:Rule
    val fresh = FreshDatabase()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** The tables of version 13 (app v1.2.0), as Room created them. */
    private fun version13(file: File) {
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            V13.forEach(db::execSQL)
            db.execSQL("INSERT INTO accounts VALUES (1,'Cash',5000,'INR','cash',0,0)")
            db.execSQL("INSERT INTO trips (id,name,notes,membersCsv,createdAtMillis,savedMinor) VALUES (1,'Spiti','','Asha,Ravi',1,0)")
            // A bill a friend paid, from before the app asked who else shared it.
            db.execSQL(
                "INSERT INTO transactions (id,accountId,type,amountMinor,currency,dateEpochDay,createdAtMillis,description,tripTag,tripSplitWith,tripOwedMinor,tripPaidBy) " +
                    "VALUES (1,1,'EXPENSE',90000,'INR',20700,7,'Dinner','Spiti','Ravi',30000,'Ravi')",
            )
            db.execSQL("INSERT INTO wishlist_items VALUES (1,'Headphones','Amazon','',799900,'INR','WAITING',2,20700,NULL,'')")
            db.execSQL("INSERT INTO recurring_bills VALUES (1,'Netflix','SUBSCRIPTION',64900,'INR',NULL,1,'MONTHLY',20800,NULL,2,1,'',5,12)")
            db.execSQL("PRAGMA user_version = 13")
        }
    }

    @Test
    fun `version 13 opens with everything still there`() = runBlocking {
        version13(context.getDatabasePath("just_track.db"))
        val db = JustTrackDatabase.getInstance(context)
        assertEquals("Cash", db.accountDao().getAll().single().name)
        assertEquals("Spiti", db.tripDao().getAll().single().name)
        assertEquals(799_900L, db.wishlistDao().getAll().single().priceMinor)
        db.savedChatDao().upsert(SavedChatEntity(title = "A", url = "https://claude.ai/share/1"))
        assertEquals(1, db.savedChatDao().getAll().size)
        val bill = db.recurringBillDao().getAll().single()
        assertEquals("Netflix", bill.name)
        assertEquals(false, bill.isTrial)
        db.refundDao().upsert(RefundEntity(title = "Shoes", amountMinor = 100, expectedEpochDay = 20_800))
        assertEquals(1, db.refundDao().getWaiting().size)
        val card = db.cardDao().upsert(CardEntity(name = "Metro", kind = CardKind.METRO))
        db.cardDao().addMove(CardMoveEntity(cardId = card, kind = CardMoveKind.TOP_UP, amountMinor = 20_000, dateEpochDay = 20_800))
        assertEquals(20_000L, db.cardDao().getBalances().single().balanceMinor)
        // A metro ride's stations, added at version 36.
        db.transactionDao().setStops(1, "bengaluru:majestic", "bengaluru:mg-road")
        assertEquals("bengaluru:mg-road", db.transactionDao().findById(1)?.toStop)
        db.transactionDao().setStops(1, null, null)
        assertEquals("", db.cardDao().getAll().single().design)
        val place = db.placeDao().upsert(PlaceEntity(name = "Hampi", isBucket = true))
        db.placeDao().addVisit(PlaceVisitEntity(placeId = place, dateEpochDay = 20_800))
        assertEquals(-1L, db.placeDao().addVisit(PlaceVisitEntity(placeId = place, dateEpochDay = 20_800)))
        db.watchDao().upsert(WatchItemEntity(title = "Dune"))
        db.sideJobDao().upsert(SideJobEntity(client = "Asha", amountMinor = 100))
        db.cardDao().upsertCoupon(CouponEntity(title = "10% off"))
        assertEquals("Asha", db.sideJobDao().getAll().single().client)
        assertEquals(
            TransactionEntity(
                id = 1, accountId = 1, type = TransactionType.EXPENSE, amountMinor = 90_000, dateEpochDay = 20_700, createdAtMillis = 7,
                description = "Dinner", tripTag = "Spiti", tripSplitWith = "Ravi", tripOwedMinor = 30_000, tripPaidBy = "Ravi",
            ),
            db.transactionDao().getAll().single(),
        )
        db.tripPaymentDao().insert(TripPaymentEntity(tripName = "Spiti", fromName = "", toName = "Ravi", amountMinor = 30_000, dateEpochDay = 20_800))
        assertEquals(1, db.tripPaymentDao().getForTrip("spiti").size)
    }

    /** Set UPGRADE_DB to a copy of a real database to rehearse the update on it. */
    @Test
    fun `a real database copy opens with the same rows`() = runBlocking {
        val source = System.getenv("UPGRADE_DB")?.let(::File)
        assumeTrue(source != null && source.exists())
        val target = context.getDatabasePath("just_track.db")
        target.parentFile?.mkdirs()
        source!!.parentFile!!.listFiles { f -> f.name.startsWith(source.name) }!!.forEach {
            it.copyTo(File(target.parentFile, target.name + it.name.removePrefix(source.name)), overwrite = true)
        }
        val (count, sum) = SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.rawQuery("SELECT COUNT(*), SUM(amountMinor) FROM transactions", null).use { it.moveToFirst(); it.getInt(0) to it.getLong(1) }
        }
        val rows = JustTrackDatabase.getInstance(context).transactionDao().getAll()
        assertEquals(count, rows.size)
        assertEquals(sum, rows.sumOf { it.amountMinor })
        assertEquals(0, JustTrackDatabase.getInstance(context).refundDao().getAll().size)
        assertEquals(0, JustTrackDatabase.getInstance(context).tripPaymentDao().getAll().size)
        println("Upgraded a real copy: $count rows kept")
    }
}

private val V13 = listOf(
    """CREATE TABLE `accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `initialBalanceMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `colorHex` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL)""",
    """CREATE UNIQUE INDEX `index_accounts_name` ON `accounts` (`name`)""",
    """CREATE TABLE `categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `colorHex` INTEGER NOT NULL, `isCustom` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `pinnedForWidget` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL)""",
    """CREATE UNIQUE INDEX `index_categories_name_type` ON `categories` (`name`, `type`)""",
    """CREATE TABLE `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `accountId` INTEGER NOT NULL, `categoryId` INTEGER, `type` TEXT NOT NULL, `transferAccountId` INTEGER, `amountMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, `dateEpochDay` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, `description` TEXT NOT NULL, `tripTag` TEXT, `excludeFromBudget` INTEGER NOT NULL DEFAULT 0, `tripSplitWith` TEXT, `tripOwedMinor` INTEGER NOT NULL DEFAULT 0, `tripSplitShares` TEXT, `tripPaidBy` TEXT, `tripSettledMinor` INTEGER NOT NULL DEFAULT 0, `tripSettledShares` TEXT, FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )""",
    """CREATE INDEX `index_transactions_accountId` ON `transactions` (`accountId`)""",
    """CREATE INDEX `index_transactions_categoryId` ON `transactions` (`categoryId`)""",
    """CREATE INDEX `index_transactions_dateEpochDay` ON `transactions` (`dateEpochDay`)""",
    """CREATE TABLE `investments` (     `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,     `name` TEXT NOT NULL,     `kind` TEXT NOT NULL,     `investedMinor` INTEGER NOT NULL,     `currentValueMinor` INTEGER NOT NULL,     `currency` TEXT NOT NULL,     `dateEpochDay` INTEGER NOT NULL,     `notes` TEXT NOT NULL,     `updatedAtMillis` INTEGER NOT NULL )""",
    """CREATE TABLE `trips` (     `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,     `name` TEXT NOT NULL,     `startDateEpochDay` INTEGER,     `endDateEpochDay` INTEGER,     `notes` TEXT NOT NULL,     `createdAtMillis` INTEGER NOT NULL , `membersCsv` TEXT NOT NULL DEFAULT '', `budgetMinor` INTEGER, `savingsGoalMinor` INTEGER, `savedMinor` INTEGER NOT NULL DEFAULT 0, `savingsByEpochDay` INTEGER)""",
    """CREATE UNIQUE INDEX `index_trips_name` ON `trips` (`name`)""",
    """CREATE TABLE `wishlist_items` (     `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,     `title` TEXT NOT NULL,     `storeName` TEXT NOT NULL,     `url` TEXT NOT NULL,     `priceMinor` INTEGER NOT NULL,     `currency` TEXT NOT NULL,     `status` TEXT NOT NULL,     `coolDownDays` INTEGER NOT NULL,     `createdAtEpochDay` INTEGER NOT NULL,     `resolvedAtEpochDay` INTEGER,     `notes` TEXT NOT NULL )""",
    """CREATE TABLE `saved_item_presets` (     `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,     `title` TEXT NOT NULL,     `normalizedKey` TEXT NOT NULL,     `categoryId` INTEGER,     `txType` TEXT NOT NULL,     `defaultAmountMinor` INTEGER NOT NULL,     `currency` TEXT NOT NULL,     `useCount` INTEGER NOT NULL,     `isPinned` INTEGER NOT NULL,     `lastUsedMillis` INTEGER NOT NULL )""",
    """CREATE UNIQUE INDEX `index_saved_item_presets_normalizedKey` ON `saved_item_presets` (`normalizedKey`)""",
    """CREATE TABLE `recurring_bills` (     `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,     `name` TEXT NOT NULL,     `kind` TEXT NOT NULL,     `amountMinor` INTEGER NOT NULL,     `currency` TEXT NOT NULL,     `categoryId` INTEGER,     `accountId` INTEGER NOT NULL,     `billingCycle` TEXT NOT NULL,     `nextDueEpochDay` INTEGER NOT NULL,     `lastPaidEpochDay` INTEGER,     `reminderDaysBefore` INTEGER NOT NULL,     `isActive` INTEGER NOT NULL,     `notes` TEXT NOT NULL,     `createdAtMillis` INTEGER NOT NULL , `anchorDayOfMonth` INTEGER)""",
)
