package com.justtrack.app.data.local

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabaseConstructor
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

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
        SavedChatEntity::class,
        RefundEntity::class,
    ],
    version = 15,
    exportSchema = false,
)
@TypeConverters(RoomConverters::class)
@ConstructedBy(JustTrackDatabaseConstructor::class)
abstract class JustTrackDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun investmentDao(): InvestmentDao
    abstract fun tripDao(): TripDao
    abstract fun wishlistDao(): WishlistDao
    abstract fun savedItemPresetDao(): SavedItemPresetDao
    abstract fun recurringBillDao(): RecurringBillDao
    abstract fun savedChatDao(): SavedChatDao
    abstract fun refundDao(): RefundDao

    companion object
}

@Suppress("KotlinNoActualForExpect")
expect object JustTrackDatabaseConstructor : RoomDatabaseConstructor<JustTrackDatabase> {
    override fun initialize(): JustTrackDatabase
}
