package com.justtrack.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.justtrack.app.domain.CARD_ONLY_SINCE_MILLIS
import kotlinx.coroutines.flow.Flow

/** The same rule as mySpendMinor in the domain package: only your share of a bill a friend paid. */
internal const val MY_SPEND_SQL =
    "CASE WHEN TRIM(COALESCE(tripPaidBy, '')) = '' THEN amountMinor ELSE MAX(0, MIN(tripOwedMinor, amountMinor)) END"

data class TransactionDetailRow(
    val id: Long,
    val accountId: Long,
    val accountName: String,
    val categoryId: Long?,
    val categoryName: String?,
    val categoryIconKey: String?,
    val categoryColorHex: Long?,
    val type: TransactionType,
    val transferAccountId: Long?,
    val transferAccountName: String?,
    val amountMinor: Long,
    val currency: String,
    val dateEpochDay: Long,
    val createdAtMillis: Long,
    val description: String,
    val tripTag: String? = null,
    val excludeFromBudget: Boolean = false,
    val tripSplitWith: String? = null,
    val tripOwedMinor: Long = 0L,
    val tripSplitShares: String? = null,
    val tripPaidBy: String? = null,
    val tripSettledMinor: Long = 0L,
    val tripSettledShares: String? = null,
    val cardId: Long? = null,
    val jobId: Long? = null,
    val via: String? = null,
    val paybackAccountId: Long? = null,
    val boughtForTrip: String? = null,
    val fromStop: String? = null,
    val toStop: String? = null,
)

data class NoteCategoryCount(val note: String, val categoryId: Long, val n: Int)

data class AccountBalanceRow(
    val accountId: Long,
    val name: String,
    val currency: String,
    val iconKey: String,
    val colorHex: Long,
    val initialBalanceMinor: Long,
    val netChangeMinor: Long,
    /** Set when this account is a credit card in Cards & coupons. */
    val cardId: Long? = null,
) {
    val currentBalanceMinor: Long get() = initialBalanceMinor + netChangeMinor
}

private const val CREDIT_ACCOUNTS = "SELECT accountId FROM cards WHERE kind = 'CREDIT' AND accountId IS NOT NULL"

/**
 * When friends pay back part of something bought on a credit card, the bank still wants all of it, and the money lands
 * in your own account. So the card keeps the whole price and the first ordinary account gets what came back.
 */
/**
 * The account friends' paybacks on an expense land in: the one picked when settling, or else the
 * account it was paid from, or for a credit card the first ordinary account.
 */
private const val PAYBACK_TO = """COALESCE(t.paybackAccountId, CASE WHEN t.accountId IN ($CREDIT_ACCOUNTS)
    THEN (SELECT b.id FROM accounts b WHERE b.id NOT IN ($CREDIT_ACCOUNTS) ORDER BY b.sortOrder ASC, b.id ASC LIMIT 1)
    ELSE t.accountId END)"""

/**
 * A ride paid with a prepaid card: the money left the bank when it went on the card, so the ride doesn't come off the
 * bank again. Rides from before [CARD_ONLY_SINCE_MILLIS] only count from the first top-up the bank paid for, as they
 * did when they were logged. Those top-ups are transfers out of the bank tagged with the card and going to no account.
 * AccountLedger follows the same rules for the lines in Account history.
 */
internal const val CARD_FUNDED = """(t.cardId IS NOT NULL AND (t.createdAtMillis >= $CARD_ONLY_SINCE_MILLIS OR
    t.dateEpochDay >= COALESCE((SELECT MIN(f.dateEpochDay) FROM transactions f
    WHERE f.type = 'TRANSFER' AND f.cardId = t.cardId AND f.transferAccountId IS NULL), 9999999)))"""

private const val ACCOUNT_BALANCES = """
    SELECT 
        a.id AS accountId,
        a.name AS name,
        a.currency AS currency,
        a.iconKey AS iconKey,
        a.colorHex AS colorHex,
        a.initialBalanceMinor AS initialBalanceMinor,
        COALESCE((
            SELECT SUM(
                CASE
                    WHEN t.accountId = a.id AND t.type = 'INCOME' THEN t.amountMinor
                    WHEN t.accountId = a.id AND t.type = 'EXPENSE' AND t.tripPaidBy IS NULL AND NOT $CARD_FUNDED THEN -t.amountMinor
                    WHEN t.accountId = a.id AND t.type = 'TRANSFER' THEN -t.amountMinor
                    WHEN t.transferAccountId = a.id AND t.type = 'TRANSFER' THEN t.amountMinor
                    ELSE 0
                END
            )
            FROM transactions t
            WHERE (t.accountId = a.id OR t.transferAccountId = a.id)
              AND t.dateEpochDay <= :maxEpochDay
        ), 0) + COALESCE((
            SELECT SUM(
                (CASE WHEN t.accountId = a.id AND NOT $CARD_FUNDED THEN -t.tripSettledMinor ELSE 0 END) +
                (CASE WHEN $PAYBACK_TO = a.id THEN t.tripSettledMinor ELSE 0 END)
            )
            FROM transactions t
            WHERE t.tripSettledMinor > 0 AND t.type = 'EXPENSE' AND t.tripPaidBy IS NULL
              AND t.dateEpochDay <= :maxEpochDay
              AND (t.accountId = a.id OR $PAYBACK_TO = a.id)
        ), 0) - COALESCE((
            SELECT SUM(m.amountMinor) FROM investment_moves m WHERE m.accountId = a.id AND m.dateEpochDay <= :maxEpochDay
        ), 0) AS netChangeMinor,
        (SELECT c.id FROM cards c WHERE c.kind = 'CREDIT' AND c.accountId = a.id LIMIT 1) AS cardId
    FROM accounts a
    ORDER BY a.sortOrder ASC, a.id ASC
"""

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findByNameIgnoreCase(name: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: AccountEntity): Long

    @Update
    suspend fun update(account: AccountEntity)

    @Delete
    suspend fun delete(account: AccountEntity)

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()

    @Query(ACCOUNT_BALANCES)
    fun observeAccountBalances(maxEpochDay: Long): Flow<List<AccountBalanceRow>>

    @Query(ACCOUNT_BALANCES)
    suspend fun getAccountBalancesOnce(maxEpochDay: Long): List<AccountBalanceRow>
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE isArchived = 0 ORDER BY type ASC, sortOrder ASC, id ASC")
    fun observeActive(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY type ASC, sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY type ASC, sortOrder ASC, id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE LOWER(name) = LOWER(:name) AND type = :type LIMIT 1")
    suspend fun findByNameAndType(name: String, type: CategoryType): CategoryEntity?

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE isArchived = 0 AND type = 'EXPENSE' ORDER BY pinnedForWidget DESC, sortOrder ASC, id ASC LIMIT :limit")
    suspend fun getWidgetCategories(limit: Int = 5): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query(
        """
        SELECT 
            t.id AS id,
            t.accountId AS accountId,
            a.name AS accountName,
            t.categoryId AS categoryId,
            c.name AS categoryName,
            c.iconKey AS categoryIconKey,
            c.colorHex AS categoryColorHex,
            t.type AS type,
            t.transferAccountId AS transferAccountId,
            ta.name AS transferAccountName,
            t.amountMinor AS amountMinor,
            t.currency AS currency,
            t.dateEpochDay AS dateEpochDay,
            t.createdAtMillis AS createdAtMillis,
            t.description AS description,
            t.tripTag AS tripTag,
            t.excludeFromBudget AS excludeFromBudget,
            t.tripSplitWith AS tripSplitWith,
            t.tripOwedMinor AS tripOwedMinor,
            t.tripSplitShares AS tripSplitShares,
            t.tripPaidBy AS tripPaidBy,
            t.tripSettledMinor AS tripSettledMinor,
            t.tripSettledShares AS tripSettledShares,
            t.cardId AS cardId,
            t.jobId AS jobId,
            t.via AS via,
            t.paybackAccountId AS paybackAccountId,
            t.boughtForTrip AS boughtForTrip,
            t.fromStop AS fromStop,
            t.toStop AS toStop
        FROM transactions t
        INNER JOIN accounts a ON t.accountId = a.id
        LEFT JOIN categories c ON t.categoryId = c.id
        LEFT JOIN accounts ta ON t.transferAccountId = ta.id
        WHERE t.dateEpochDay BETWEEN :startEpochDay AND :endEpochDay
          AND (:accountId IS NULL OR t.accountId = :accountId OR t.transferAccountId = :accountId)
        ORDER BY t.dateEpochDay DESC, t.createdAtMillis DESC, t.id DESC
        """,
    )
    fun observeInPeriod(
        startEpochDay: Long,
        endEpochDay: Long,
        accountId: Long?,
    ): Flow<List<TransactionDetailRow>>

    @Query(
        """
        SELECT 
            t.id AS id,
            t.accountId AS accountId,
            a.name AS accountName,
            t.categoryId AS categoryId,
            c.name AS categoryName,
            c.iconKey AS categoryIconKey,
            c.colorHex AS categoryColorHex,
            t.type AS type,
            t.transferAccountId AS transferAccountId,
            ta.name AS transferAccountName,
            t.amountMinor AS amountMinor,
            t.currency AS currency,
            t.dateEpochDay AS dateEpochDay,
            t.createdAtMillis AS createdAtMillis,
            t.description AS description,
            t.tripTag AS tripTag,
            t.excludeFromBudget AS excludeFromBudget,
            t.tripSplitWith AS tripSplitWith,
            t.tripOwedMinor AS tripOwedMinor,
            t.tripSplitShares AS tripSplitShares,
            t.tripPaidBy AS tripPaidBy,
            t.tripSettledMinor AS tripSettledMinor,
            t.tripSettledShares AS tripSettledShares,
            t.cardId AS cardId,
            t.jobId AS jobId,
            t.via AS via,
            t.paybackAccountId AS paybackAccountId,
            t.boughtForTrip AS boughtForTrip,
            t.fromStop AS fromStop,
            t.toStop AS toStop
        FROM transactions t
        INNER JOIN accounts a ON t.accountId = a.id
        LEFT JOIN categories c ON t.categoryId = c.id
        LEFT JOIN accounts ta ON t.transferAccountId = ta.id
        WHERE (:accountId IS NULL OR t.accountId = :accountId OR t.transferAccountId = :accountId)
        ORDER BY t.dateEpochDay DESC, t.createdAtMillis DESC, t.id DESC
        """,
    )
    fun observeAllDetails(accountId: Long?): Flow<List<TransactionDetailRow>>

    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, createdAtMillis DESC, id DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE id IN (:ids)")
    fun observeByIds(ids: List<Long>): kotlinx.coroutines.flow.Flow<List<TransactionEntity>>

    @Query("UPDATE transactions SET paybackAccountId = :accountId WHERE id IN (:ids)")
    suspend fun setPaybackAccount(ids: List<Long>, accountId: Long?)

    @Query("UPDATE transactions SET via = :via WHERE id = :id")
    suspend fun setVia(id: Long, via: String?)

    /** Metro rides with both stations, newest first, for the routes and fares you usually take. */
    @Query("SELECT * FROM transactions WHERE fromStop IS NOT NULL AND toStop IS NOT NULL ORDER BY dateEpochDay DESC, id DESC LIMIT 400")
    fun observeMetroRides(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE fromStop IS NOT NULL AND toStop IS NOT NULL")
    suspend fun metroRidesWithStops(): List<TransactionEntity>

    @Query("UPDATE transactions SET description = :description WHERE id = :id")
    suspend fun setDescription(id: Long, description: String)

    @Query("UPDATE transactions SET fromStop = :fromStop, toStop = :toStop WHERE id = :id")
    suspend fun setStops(id: Long, fromStop: String?, toStop: String?)

    @Query("UPDATE transactions SET boughtForTrip = :trip WHERE id = :id")
    suspend fun setBoughtForTrip(id: Long, trip: String?)

    /** The app last picked for a category, to pick it again. */
    @Query("SELECT via FROM transactions WHERE categoryId = :categoryId AND via IS NOT NULL ORDER BY dateEpochDay DESC, id DESC LIMIT 1")
    suspend fun lastViaFor(categoryId: Long): String?

    /** When the most recent entry was logged, or null when there are none. */
    @Query("SELECT MAX(createdAtMillis) FROM transactions")
    suspend fun latestCreatedAtMillis(): Long?

    @Query(
        """
        SELECT 
            COALESCE(SUM(CASE WHEN type = 'INCOME' AND COALESCE(via, '') != 'held' THEN amountMinor ELSE 0 END), 0) AS incomeMinor,
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN $MY_SPEND_SQL ELSE 0 END), 0) AS expenseMinor
        FROM transactions
        WHERE dateEpochDay BETWEEN :startEpochDay AND :endEpochDay
          AND (:accountId IS NULL OR accountId = :accountId)
        """,
    )
    suspend fun getPeriodTotalsOnce(
        startEpochDay: Long,
        endEpochDay: Long,
        accountId: Long? = null,
    ): PeriodTotalsTuple

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query("UPDATE transactions SET tripTag = :tripName, excludeFromBudget = :excludeFromBudget WHERE id IN (:transactionIds)")
    suspend fun assignTripToTransactions(
        transactionIds: List<Long>,
        tripName: String?,
        excludeFromBudget: Boolean,
    )

    @Query("UPDATE transactions SET tripTag = :newName WHERE LOWER(tripTag) = LOWER(:oldName)")
    suspend fun renameTripTag(oldName: String, newName: String)

    @Query("UPDATE transactions SET tripTag = NULL, excludeFromBudget = 0 WHERE LOWER(tripTag) = LOWER(:tripName)")
    suspend fun clearTripTag(tripName: String)

    @Query("SELECT * FROM transactions WHERE LOWER(tripTag) = LOWER(:tripName) ORDER BY dateEpochDay ASC, createdAtMillis ASC, id ASC")
    suspend fun getForTripOrdered(tripName: String): List<TransactionEntity>

    @Query("UPDATE transactions SET accountId = :fallbackId WHERE accountId = :oldId")
    suspend fun reassignAccount(oldId: Long, fallbackId: Long)

    @Query("UPDATE transactions SET transferAccountId = :fallbackId WHERE transferAccountId = :oldId")
    suspend fun reassignTransferAccount(oldId: Long, fallbackId: Long)

    @Query(
        """
        SELECT categoryId
        FROM transactions
        WHERE type = :type
          AND categoryId IS NOT NULL
          AND LOWER(description) LIKE '%' || LOWER(:keyword) || '%'
        GROUP BY categoryId
        ORDER BY COUNT(*) DESC
        LIMIT 1
        """,
    )
    suspend fun findBestCategoryIdForNote(type: TransactionType, keyword: String): Long?

    /** Each note and the category it was filed in, with how often: what the note guesser learns from. */
    @Query(
        """
        SELECT LOWER(TRIM(description)) AS note, categoryId AS categoryId, COUNT(*) AS n
        FROM transactions
        WHERE type = :type AND categoryId IS NOT NULL AND description IS NOT NULL AND TRIM(description) != ''
        GROUP BY LOWER(TRIM(description)), categoryId
        """,
    )
    suspend fun noteCategoryCounts(type: TransactionType): List<NoteCategoryCount>

    @Query(
        """
        SELECT * FROM transactions
        WHERE categoryId = :categoryId
          AND dateEpochDay >= :sinceEpochDay
        ORDER BY dateEpochDay ASC
        """,
    )
    suspend fun getForCategorySince(categoryId: Long, sinceEpochDay: Long): List<TransactionEntity>

    @Query(
        """
        SELECT * FROM transactions
        WHERE (tripTag IS NULL OR TRIM(tripTag) = '')
          AND type = 'EXPENSE'
          AND tripPaidBy IS NULL
        ORDER BY dateEpochDay ASC, createdAtMillis ASC, id ASC
        """,
    )
    suspend fun getFriendExpenseCandidatesOrdered(): List<TransactionEntity>
}

@Dao
interface InvestmentDao {
    @Query("SELECT * FROM investments ORDER BY updatedAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<InvestmentEntity>>

    @Query("SELECT * FROM investments ORDER BY updatedAtMillis DESC, id DESC")
    suspend fun getAll(): List<InvestmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: InvestmentEntity): Long

    @Query("DELETE FROM investments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM investments")
    suspend fun deleteAll()

    @Query("SELECT * FROM investment_moves ORDER BY dateEpochDay DESC, id DESC")
    fun observeMoves(): Flow<List<InvestmentMoveEntity>>

    @Query("SELECT * FROM investment_moves")
    suspend fun getMoves(): List<InvestmentMoveEntity>

    @Insert
    suspend fun addMove(move: InvestmentMoveEntity): Long

    @Query("DELETE FROM investment_moves WHERE id = :id")
    suspend fun deleteMove(id: Long)

    @Query("DELETE FROM investment_moves WHERE investmentId = :investmentId")
    suspend fun deleteMovesOf(investmentId: Long)

    @Query("DELETE FROM investment_moves")
    suspend fun deleteAllMoves()

    @Query("UPDATE investment_moves SET accountId = :toId WHERE accountId = :fromId")
    suspend fun reassignAccount(fromId: Long, toId: Long)
}

@Dao
interface TripDao {
    @Query("SELECT * FROM trips ORDER BY COALESCE(endDateEpochDay, createdAtMillis) DESC, id DESC")
    fun observeAll(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips ORDER BY id ASC")
    suspend fun getAll(): List<TripEntity>

    @Query("SELECT * FROM trips WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findByNameIgnoreCase(name: String): TripEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(trip: TripEntity): Long

    @Update
    suspend fun update(trip: TripEntity)

    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM trips")
    suspend fun deleteAll()

    /** Adds to (or with a negative amount, takes from) a trip's savings, never below zero. */
    @Query("UPDATE trips SET savedMinor = MAX(0, savedMinor + :deltaMinor) WHERE id = :tripId")
    suspend fun addSavings(tripId: Long, deltaMinor: Long)

    @Query("UPDATE trips SET savingsGoalMinor = :goalMinor, savedMinor = :savedMinor, savingsByEpochDay = :byEpochDay WHERE id = :tripId")
    suspend fun setSavingsGoal(tripId: Long, goalMinor: Long?, savedMinor: Long, byEpochDay: Long?)
}

@Dao
interface WishlistDao {
    @Query("SELECT * FROM wishlist_items ORDER BY CASE status WHEN 'WAITING' THEN 0 WHEN 'BOUGHT' THEN 1 ELSE 2 END, createdAtEpochDay DESC, id DESC")
    fun observeAll(): Flow<List<WishlistItemEntity>>

    @Query("SELECT * FROM wishlist_items ORDER BY id ASC")
    suspend fun getAll(): List<WishlistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WishlistItemEntity): Long

    @Query("DELETE FROM wishlist_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM wishlist_items")
    suspend fun deleteAll()
}

@Dao
interface SavedChatDao {
    @Query("SELECT * FROM saved_chats ORDER BY isPinned DESC, createdAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<SavedChatEntity>>

    @Query("SELECT * FROM saved_chats ORDER BY id ASC")
    suspend fun getAll(): List<SavedChatEntity>

    @Query("SELECT * FROM saved_chats WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): SavedChatEntity?

    @Query("SELECT * FROM saved_chats WHERE remindAtMillis IS NOT NULL AND remindedAtMillis IS NULL")
    suspend fun waitingForReminder(): List<SavedChatEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SavedChatEntity): Long

    @Query("UPDATE saved_chats SET remindedAtMillis = :atMillis WHERE id = :id")
    suspend fun markReminded(id: Long, atMillis: Long)

    /** Opening a chat ends a reminder that has already come up, but not one still ahead. */
    @Query(
        "UPDATE saved_chats SET lastOpenedAtMillis = :atMillis, " +
            "remindedAtMillis = CASE WHEN remindAtMillis <= :atMillis THEN NULL ELSE remindedAtMillis END, " +
            "remindAtMillis = CASE WHEN remindAtMillis <= :atMillis THEN NULL ELSE remindAtMillis END WHERE id = :id",
    )
    suspend fun markOpened(id: Long, atMillis: Long)

    @Query("DELETE FROM saved_chats WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_chats")
    suspend fun deleteAll()
}

@Dao
interface SavedItemPresetDao {
    @Query("SELECT * FROM saved_item_presets ORDER BY isPinned DESC, useCount DESC, lastUsedMillis DESC")
    fun observeAll(): Flow<List<SavedItemPresetEntity>>

    @Query("SELECT * FROM saved_item_presets ORDER BY isPinned DESC, useCount DESC, lastUsedMillis DESC")
    suspend fun getAll(): List<SavedItemPresetEntity>

    @Query("SELECT * FROM saved_item_presets WHERE normalizedKey = :normalizedKey LIMIT 1")
    suspend fun findByNormalizedKey(normalizedKey: String): SavedItemPresetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SavedItemPresetEntity): Long

    @Query("DELETE FROM saved_item_presets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_item_presets")
    suspend fun deleteAll()
}

@Dao
interface RecurringBillDao {
    @Query("SELECT * FROM recurring_bills ORDER BY isActive DESC, nextDueEpochDay ASC, id ASC")
    fun observeAll(): Flow<List<RecurringBillEntity>>

    @Query("SELECT * FROM recurring_bills WHERE isActive = 1 ORDER BY nextDueEpochDay ASC, id ASC")
    suspend fun getActive(): List<RecurringBillEntity>

    @Query("SELECT * FROM recurring_bills ORDER BY id ASC")
    suspend fun getAll(): List<RecurringBillEntity>

    @Query("SELECT * FROM recurring_bills WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): RecurringBillEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: RecurringBillEntity): Long

    @Query("DELETE FROM recurring_bills WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_bills")
    suspend fun deleteAll()

    @Query("UPDATE transactions SET billId = :billId WHERE id = :transactionId")
    suspend fun linkPayment(transactionId: Long, billId: Long?)

    /** Every expense logged as a bill's payment, newest first. */
    @Query("SELECT * FROM transactions WHERE billId IS NOT NULL ORDER BY dateEpochDay DESC, id DESC")
    fun observePayments(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE billId = :billId ORDER BY dateEpochDay DESC, id DESC")
    suspend fun paymentsOf(billId: Long): List<TransactionEntity>

    @Query("DELETE FROM transactions WHERE billId = :billId")
    suspend fun deletePayments(billId: Long)

    @Query("UPDATE transactions SET billId = NULL WHERE billId = :billId")
    suspend fun forgetPayments(billId: Long)
}

@Dao
interface RefundDao {
    @Query("SELECT * FROM refunds ORDER BY expectedEpochDay ASC, id ASC")
    fun observeAll(): Flow<List<RefundEntity>>

    @Query("SELECT * FROM refunds ORDER BY id ASC")
    suspend fun getAll(): List<RefundEntity>

    @Query("SELECT * FROM refunds WHERE receivedEpochDay IS NULL ORDER BY expectedEpochDay ASC, id ASC")
    suspend fun getWaiting(): List<RefundEntity>

    @Query("SELECT * FROM refunds WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): RefundEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: RefundEntity): Long

    @Query("DELETE FROM refunds WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM refunds")
    suspend fun deleteAll()
}

data class PeriodTotalsTuple(
    val incomeMinor: Long,
    val expenseMinor: Long,
)

@Dao
interface TripPaymentDao {
    @Query("SELECT * FROM trip_payments ORDER BY dateEpochDay DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<TripPaymentEntity>>

    @Query("SELECT * FROM trip_payments ORDER BY dateEpochDay DESC, createdAtMillis DESC")
    suspend fun getAll(): List<TripPaymentEntity>

    @Query("SELECT * FROM trip_payments WHERE LOWER(tripName) = LOWER(:tripName) ORDER BY dateEpochDay, createdAtMillis")
    suspend fun getForTrip(tripName: String): List<TripPaymentEntity>

    @Query("SELECT * FROM trip_payments WHERE createdAtMillis = :key LIMIT 1")
    suspend fun findByKey(key: Long): TripPaymentEntity?

    @Insert
    suspend fun insert(payment: TripPaymentEntity): Long

    @Update
    suspend fun update(payment: TripPaymentEntity)

    @Query("UPDATE trip_payments SET tripName = :newName WHERE LOWER(tripName) = LOWER(:oldName)")
    suspend fun renameTrip(oldName: String, newName: String)

    @Query("DELETE FROM trip_payments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM trip_payments WHERE LOWER(tripName) = LOWER(:tripName)")
    suspend fun deleteForTrip(tripName: String)

    @Query("DELETE FROM trip_payments")
    suspend fun deleteAll()
}
