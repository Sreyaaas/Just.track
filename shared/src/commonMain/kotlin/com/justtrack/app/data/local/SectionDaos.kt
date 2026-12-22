package com.justtrack.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** An expense someone else paid for doesn't touch the card, and one settled by friends still cost it the full amount. */
private const val BALANCES = """
    SELECT c.id AS cardId,
        (SELECT COALESCE(SUM(m.amountMinor), 0) FROM card_moves m WHERE m.cardId = c.id) -
        (SELECT COALESCE(SUM(t.amountMinor + t.tripSettledMinor), 0) FROM transactions t
            WHERE t.cardId = c.id AND t.type = 'EXPENSE' AND t.tripPaidBy IS NULL) AS balanceMinor
    FROM cards c
"""

@Dao
interface CardDao {
    @Query("SELECT * FROM cards ORDER BY createdAtMillis ASC, id ASC")
    fun observeAll(): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards ORDER BY createdAtMillis ASC, id ASC")
    suspend fun getAll(): List<CardEntity>

    @Query("SELECT * FROM cards WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): CardEntity?

    @Query(BALANCES)
    fun observeBalances(): Flow<List<CardBalanceRow>>

    @Query(BALANCES)
    suspend fun getBalances(): List<CardBalanceRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(card: CardEntity): Long

    @Query("DELETE FROM cards WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM cards")
    suspend fun deleteAll()

    @Query("SELECT * FROM card_moves ORDER BY dateEpochDay DESC, createdAtMillis DESC, id DESC")
    fun observeMoves(): Flow<List<CardMoveEntity>>

    @Query("SELECT * FROM card_moves ORDER BY id ASC")
    suspend fun getMoves(): List<CardMoveEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addMove(move: CardMoveEntity): Long

    @Query("DELETE FROM card_moves WHERE id = :id")
    suspend fun deleteMove(id: Long)

    @Query("DELETE FROM card_moves WHERE cardId = :cardId")
    suspend fun deleteMovesOf(cardId: Long)

    @Query("DELETE FROM card_moves")
    suspend fun deleteAllMoves()

    @Query("UPDATE transactions SET cardId = :cardId WHERE id = :transactionId")
    suspend fun payWith(transactionId: Long, cardId: Long?)

    /** The entries paid with a card that came off a bank account too. */
    @Query("SELECT t.id FROM transactions t WHERE t.cardId = :cardId AND NOT $CARD_FUNDED")
    suspend fun alsoFromBank(cardId: Long): List<Long>

    @Query("SELECT * FROM coupons ORDER BY usedEpochDay IS NOT NULL, expiryEpochDay IS NULL, expiryEpochDay ASC, id ASC")
    fun observeCoupons(): Flow<List<CouponEntity>>

    @Query("SELECT * FROM coupons ORDER BY id ASC")
    suspend fun getCoupons(): List<CouponEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCoupon(coupon: CouponEntity): Long

    @Query("DELETE FROM coupons WHERE id = :id")
    suspend fun deleteCoupon(id: Long)

    @Query("DELETE FROM coupons")
    suspend fun deleteAllCoupons()
}

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places ORDER BY createdAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<PlaceEntity>>

    @Query("SELECT * FROM places ORDER BY id ASC")
    suspend fun getAll(): List<PlaceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(place: PlaceEntity): Long

    @Query("DELETE FROM places WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM places")
    suspend fun deleteAll()

    @Query("SELECT * FROM place_visits ORDER BY dateEpochDay DESC")
    fun observeVisits(): Flow<List<PlaceVisitEntity>>

    @Query("SELECT * FROM place_visits ORDER BY id ASC")
    suspend fun getVisits(): List<PlaceVisitEntity>

    /** Once per day and place. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addVisit(visit: PlaceVisitEntity): Long

    @Query("DELETE FROM place_visits WHERE placeId = :placeId AND dateEpochDay = :dateEpochDay")
    suspend fun deleteVisit(placeId: Long, dateEpochDay: Long)

    @Query("DELETE FROM place_visits WHERE placeId = :placeId")
    suspend fun deleteVisitsOf(placeId: Long)

    @Query("DELETE FROM place_visits")
    suspend fun deleteAllVisits()
}

@Dao
interface WatchDao {
    @Query("SELECT * FROM watch_items ORDER BY createdAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<WatchItemEntity>>

    @Query("SELECT * FROM watch_items ORDER BY id ASC")
    suspend fun getAll(): List<WatchItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WatchItemEntity): Long

    @Query("DELETE FROM watch_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM watch_items")
    suspend fun deleteAll()
}

@Dao
interface SideJobDao {
    @Query("SELECT * FROM side_jobs ORDER BY createdAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<SideJobEntity>>

    @Query("SELECT * FROM side_jobs ORDER BY id ASC")
    suspend fun getAll(): List<SideJobEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(job: SideJobEntity): Long

    @Query("DELETE FROM side_jobs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM side_jobs")
    suspend fun deleteAll()

    @Query("UPDATE transactions SET jobId = :jobId WHERE id = :transactionId")
    suspend fun linkTo(transactionId: Long, jobId: Long?)

    @Query("UPDATE transactions SET jobId = NULL WHERE jobId = :jobId")
    suspend fun forgetJob(jobId: Long)
}

@Dao
interface TodoDao {
    @Query("SELECT * FROM todo_lists ORDER BY sortOrder ASC, id ASC")
    fun observeLists(): Flow<List<TodoListEntity>>

    @Query("SELECT * FROM todo_items ORDER BY isDone ASC, sortOrder ASC, id ASC")
    fun observeItems(): Flow<List<TodoItemEntity>>

    @Query("SELECT * FROM todo_lists ORDER BY id ASC")
    suspend fun getLists(): List<TodoListEntity>

    @Query("SELECT * FROM todo_items ORDER BY id ASC")
    suspend fun getItems(): List<TodoItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertList(list: TodoListEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: TodoItemEntity): Long

    @Query("UPDATE todo_items SET isDone = :done, doneAtMillis = :atMillis WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean, atMillis: Long?)

    @Query("UPDATE todo_items SET streak = MAX(0, streak + :by) WHERE id = :id")
    suspend fun addToStreak(id: Long, by: Int)

    @Query("DELETE FROM todo_items WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("SELECT * FROM todo_items WHERE id = :id")
    suspend fun findItem(id: Long): TodoItemEntity?

    @Query("SELECT * FROM todo_lists WHERE id = :id")
    suspend fun findList(id: Long): TodoListEntity?

    @Query("SELECT * FROM todo_items WHERE remindAtMillis IS NOT NULL AND remindedAtMillis IS NULL AND isDone = 0")
    suspend fun waitingForReminder(): List<TodoItemEntity>

    @Query("UPDATE todo_items SET remindedAtMillis = :atMillis WHERE id = :id")
    suspend fun markReminded(id: Long, atMillis: Long)

    @Query("UPDATE todo_lists SET tripName = :to WHERE tripName = :from")
    suspend fun renameTrip(from: String, to: String)

    @Query("DELETE FROM todo_items WHERE listId = :listId AND isDone = 1")
    suspend fun clearDone(listId: Long)

    @Query("DELETE FROM todo_items WHERE listId = :listId")
    suspend fun deleteItemsOf(listId: Long)

    @Query("DELETE FROM todo_lists WHERE id = :id")
    suspend fun deleteList(id: Long)

    @Query("DELETE FROM todo_lists")
    suspend fun deleteAllLists()

    @Query("DELETE FROM todo_items")
    suspend fun deleteAllItems()

    /**
     * Run once, the first time the app opens on a new day: habits untick. Done yesterday keeps the streak;
     * not done since then starts it again. Ticked today stays as it is.
     */
    @Query(
        """
        UPDATE todo_items SET
            streak = CASE WHEN isDone = 1 AND doneAtMillis >= :yesterdayStartMillis THEN streak ELSE 0 END,
            isDone = 0,
            doneAtMillis = NULL
        WHERE repeatDaily = 1 AND (isDone = 0 OR doneAtMillis < :todayStartMillis)
        """,
    )
    suspend fun resetHabits(todayStartMillis: Long, yesterdayStartMillis: Long)
}
