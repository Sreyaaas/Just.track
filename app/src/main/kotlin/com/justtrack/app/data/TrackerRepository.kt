package com.justtrack.app.data

import com.justtrack.app.data.local.getInstance
import android.content.Context
import androidx.room.withTransaction
import com.justtrack.app.data.local.BillState
import com.justtrack.app.data.local.SettledTxState
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.PresetCatalog
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.SavedItemPresetEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.transfer.JsonBackupManager
import com.justtrack.app.data.transfer.MonefyCsvParseResult
import com.justtrack.app.data.transfer.MonefyCsvParser
import com.justtrack.app.domain.BillingCycleHelper
import com.justtrack.app.domain.ItemPresetMatcher
import com.justtrack.app.domain.PeriodWindow
import com.justtrack.app.domain.ImportItem
import com.justtrack.app.domain.ImportStatus
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.domain.TripShare
import com.justtrack.app.domain.TripShareFile
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class CsvImportSummary(
    val importedCount: Int,
    val skippedCount: Int,
    val createdAccounts: List<String>,
    val createdCategories: List<String>,
)

private val recurringIouMutex = Mutex()

class TrackerRepository(
    private val context: Context,
    private val db: JustTrackDatabase = JustTrackDatabase.getInstance(context),
) {
    private val accountDao = db.accountDao()
    private val categoryDao = db.categoryDao()
    private val transactionDao = db.transactionDao()
    private val investmentDao = db.investmentDao()
    private val tripDao = db.tripDao()
    private val wishlistDao = db.wishlistDao()
    private val savedChatDao = db.savedChatDao()
    private val savedItemPresetDao = db.savedItemPresetDao()
    private val recurringBillDao = db.recurringBillDao()
    private val seedMutex = Mutex()
    @Volatile
    private var seeded = false

    var onDataChanged: (suspend () -> Unit)? = null

    suspend fun ensureSeeded() {
        if (seeded) return
        seedMutex.withLock {
            if (seeded) return
            db.withTransaction {
                if (accountDao.getAll().isEmpty()) {
                    PresetCatalog.defaultAccounts.forEach { accountDao.insert(it) }
                }
                if (categoryDao.getAll().isEmpty()) {
                    categoryDao.insertAll(PresetCatalog.defaultCategories)
                }
                // Sync any pre-existing trip tags from transactions into trips table
                val existingTripNames = tripDao.getAll().map { it.name.lowercase() }.toMutableSet()
                transactionDao.getAll()
                    .mapNotNull { it.tripTag?.trim()?.takeIf { t -> t.isNotEmpty() } }
                    .distinct()
                    .forEach { tag ->
                        if (tag.lowercase() !in existingTripNames) {
                            tripDao.insert(TripEntity(name = tag))
                            existingTripNames.add(tag.lowercase())
                        }
                    }
            }
            seeded = true
        }
    }

    fun observeAccounts(): Flow<List<AccountEntity>> = accountDao.observeAll()

    fun observeAccountBalances(): Flow<List<AccountBalanceRow>> =
        accountDao.observeAccountBalances(LocalDate.now().toEpochDay())

    fun observeActiveCategories(): Flow<List<CategoryEntity>> = categoryDao.observeActive()

    fun observeAllCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    fun observeTransactions(period: PeriodWindow, accountId: Long?): Flow<List<TransactionDetailRow>> =
        transactionDao.observeInPeriod(period.startEpochDay, period.endEpochDay, accountId)

    fun observeAllTransactions(accountId: Long?): Flow<List<TransactionDetailRow>> =
        transactionDao.observeAllDetails(accountId)

    suspend fun latestLoggedMillis(): Long? = transactionDao.latestCreatedAtMillis()

    /**
     * A settle-up entry outside trips. When [theyOweMe], you paid [amountMinor] for [personName];
     * otherwise they paid and you owe them, which leaves your balance and budget alone.
     */
    suspend fun addFriendEntry(
        personName: String,
        amountMinor: Long,
        currency: String,
        theyOweMe: Boolean,
        note: String,
        dateEpochDay: Long,
        accountId: Long? = null,
    ): Long {
        ensureSeeded()
        val name = personName.trim()
        val accId = accountId ?: accountDao.getAll().firstOrNull()?.id ?: 1L
        val categories = categoryDao.getAll()
        val catId = categories.firstOrNull { it.type == CategoryType.EXPENSE && it.name.equals("Friends", ignoreCase = true) }?.id
            ?: categories.firstOrNull { it.type == CategoryType.EXPENSE }?.id
        return saveTransaction(
            accountId = accId,
            categoryId = catId,
            type = TransactionType.EXPENSE,
            amountMinor = amountMinor,
            currency = currency,
            dateEpochDay = dateEpochDay,
            description = note.trim().ifEmpty { if (theyOweMe) "Paid for $name" else "Owed to $name" },
            tripTag = null,
            excludeFromBudget = !theyOweMe,
            tripSplitWith = if (theyOweMe) name else null,
            tripPaidBy = if (theyOweMe) null else name,
            tripOwedMinor = amountMinor,
            tripSplitShares = if (theyOweMe) com.justtrack.app.domain.TripSplitCodec.encodeShares(mapOf(name to amountMinor)) else null,
        )
    }

    /** Adds any monthly settle-up entries that have come due. Returns how many were added. */
    suspend fun applyRecurringIous(today: java.time.LocalDate = java.time.LocalDate.now()): Int = recurringIouMutex.withLock {
        val rules = com.justtrack.app.data.local.RecurringIouStore.all(context)
        var added = 0
        val updated = rules.map { rule ->
            val due = com.justtrack.app.domain.RecurringIous.dueDates(rule, today)
            if (due.isEmpty()) return@map rule
            due.forEach { date ->
                addFriendEntry(rule.friend, rule.amountMinor, rule.currency, rule.theyOweMe, rule.note, date.toEpochDay())
                added++
            }
            rule.copy(lastAddedMonth = java.time.YearMonth.from(due.last()).toString())
        }
        if (added > 0) {
            // Re-read so a rule added or stopped meanwhile isn't lost.
            val progress = updated.associate { it.id to it.lastAddedMonth }
            val current = com.justtrack.app.data.local.RecurringIouStore.all(context)
            com.justtrack.app.data.local.RecurringIouStore.save(
                context,
                current.map { rule -> progress[rule.id]?.let { rule.copy(lastAddedMonth = it) } ?: rule },
            )
        }
        added
    }

    fun observeInvestments(): Flow<List<InvestmentEntity>> = investmentDao.observeAll()

    fun observeTrips(): Flow<List<TripEntity>> = tripDao.observeAll()

    fun observeWishlist(): Flow<List<WishlistItemEntity>> = wishlistDao.observeAll()

    fun observeSavedChats(): Flow<List<SavedChatEntity>> = savedChatDao.observeAll()

    suspend fun saveChat(chat: SavedChatEntity): Long = savedChatDao.upsert(chat).let { if (chat.id != 0L) chat.id else it }.also { notifyChanged() }

    suspend fun markChatOpened(id: Long) {
        savedChatDao.markOpened(id, System.currentTimeMillis())
        notifyChanged()
    }

    suspend fun deleteSavedChat(id: Long) {
        savedChatDao.deleteById(id)
        notifyChanged()
    }

    suspend fun addTripSavings(tripId: Long, deltaMinor: Long) {
        tripDao.addSavings(tripId, deltaMinor)
        notifyChanged()
    }

    suspend fun setTripSavingsGoal(tripId: Long, goalMinor: Long?, savedMinor: Long, byEpochDay: Long?) {
        tripDao.setSavingsGoal(tripId, goalMinor, savedMinor.coerceAtLeast(0L), byEpochDay)
        notifyChanged()
    }

    private suspend fun categoryNamer(): (Long?) -> String? {
        val names = categoryDao.getAll().associate { it.id to it.name }
        return { id -> id?.let { names[it] } }
    }

    suspend fun exportTripShare(tripName: String, senderName: String): TripShareFile? {
        val trip = tripDao.findByNameIgnoreCase(tripName) ?: return null
        return TripShare.export(senderName, trip, transactionDao.getForTripOrdered(trip.name), categoryNamer())
    }

    suspend fun planTripImport(file: TripShareFile, me: String): List<ImportItem> {
        val localName = tripDao.findByNameIgnoreCase(file.trip.name)?.name ?: file.trip.name
        return TripShare.plan(file, me, transactionDao.getForTripOrdered(localName), categoryNamer())
    }

    /**
     * Adds or updates the chosen expenses of a shared trip, all in one transaction. Expenses you
     * paid go to the account you used most for this trip (or your first account); expenses
     * someone else paid don't touch any balance.
     */
    suspend fun importTripShare(file: TripShareFile, me: String, keys: Set<Long>): Int {
        ensureSeeded()
        var count = 0
        db.withTransaction {
            val existingTrip = tripDao.findByNameIgnoreCase(file.trip.name)
            val tripName = existingTrip?.name ?: file.trip.name.trim()
            val members = TripShare.membersFor(file, me, existingTrip?.membersCsv.orEmpty())
            if (existingTrip == null) {
                tripDao.insert(
                    TripEntity(
                        name = tripName,
                        startDateEpochDay = file.trip.startEpochDay,
                        endDateEpochDay = file.trip.endEpochDay,
                        membersCsv = members,
                    ),
                )
            } else {
                tripDao.update(
                    existingTrip.copy(
                        membersCsv = members,
                        startDateEpochDay = existingTrip.startDateEpochDay ?: file.trip.startEpochDay,
                        endDateEpochDay = existingTrip.endDateEpochDay ?: file.trip.endEpochDay,
                    ),
                )
            }

            val local = transactionDao.getForTripOrdered(tripName)
            val plan = TripShare.plan(file, me, local, categoryNamer())
            val accountId = local.filter { it.tripPaidBy == null }.groupingBy { it.accountId }.eachCount()
                .maxByOrNull { it.value }?.key
                ?: accountDao.getAll().minByOrNull { it.sortOrder }?.id
                ?: return@withTransaction
            val excludeFromBudget = local.any { it.excludeFromBudget }
            val categories = categoryDao.getAll().filter { it.type == CategoryType.EXPENSE }
            fun categoryId(name: String?): Long? =
                name?.let { n -> categories.firstOrNull { it.name.equals(n.trim(), ignoreCase = true) }?.id }

            plan.filter { it.expense.key in keys && it.selectable }.forEach { item ->
                val exp = item.expense
                val split = TripShare.toLocal(exp, me) ?: return@forEach
                if (item.status == ImportStatus.UPDATED && item.localId != null) {
                    val row = transactionDao.findById(item.localId!!) ?: return@forEach
                    transactionDao.update(
                        row.copy(
                            amountMinor = split.amountMinor,
                            dateEpochDay = exp.dateEpochDay,
                            description = exp.note.trim(),
                            categoryId = categoryId(exp.category) ?: row.categoryId,
                            tripOwedMinor = split.tripOwedMinor,
                        ),
                    )
                } else {
                    transactionDao.insert(
                        TransactionEntity(
                            accountId = accountId,
                            categoryId = categoryId(exp.category),
                            type = TransactionType.EXPENSE,
                            amountMinor = split.amountMinor,
                            currency = exp.currency,
                            dateEpochDay = exp.dateEpochDay,
                            createdAtMillis = exp.key,
                            description = exp.note.trim(),
                            tripTag = tripName,
                            excludeFromBudget = excludeFromBudget,
                            tripSplitWith = split.tripSplitWith,
                            tripOwedMinor = split.tripOwedMinor,
                            tripSplitShares = split.tripSplitShares,
                            tripPaidBy = split.tripPaidBy,
                        ),
                    )
                }
                count++
            }
        }
        notifyChanged()
        return count
    }

    suspend fun upsertTrip(trip: TripEntity, previousName: String? = null) {
        ensureSeeded()
        val cleanedName = trip.name.trim()
        if (cleanedName.isEmpty()) return
        db.withTransaction {
            if (trip.id == 0L) {
                val existing = tripDao.findByNameIgnoreCase(cleanedName)
                if (existing == null) {
                    tripDao.insert(trip.copy(name = cleanedName))
                } else {
                    tripDao.update(
                        existing.copy(
                            startDateEpochDay = trip.startDateEpochDay ?: existing.startDateEpochDay,
                            endDateEpochDay = trip.endDateEpochDay ?: existing.endDateEpochDay,
                            notes = trip.notes.ifBlank { existing.notes },
                            membersCsv = trip.membersCsv.ifBlank { existing.membersCsv },
                            budgetMinor = trip.budgetMinor ?: existing.budgetMinor,
                            savingsGoalMinor = trip.savingsGoalMinor ?: existing.savingsGoalMinor,
                            savedMinor = maxOf(trip.savedMinor, existing.savedMinor),
                            savingsByEpochDay = trip.savingsByEpochDay ?: existing.savingsByEpochDay,
                        ),
                    )
                }
            } else {
                tripDao.update(trip.copy(name = cleanedName))
                if (previousName != null && !previousName.equals(cleanedName, ignoreCase = true)) {
                    transactionDao.renameTripTag(previousName, cleanedName)
                }
            }
        }
        notifyChanged()
    }

    suspend fun deleteTrip(trip: TripEntity) {
        db.withTransaction {
            transactionDao.clearTripTag(trip.name)
            tripDao.deleteById(trip.id)
        }
        notifyChanged()
    }

    suspend fun assignTransactionsToTrip(
        transactionIds: List<Long>,
        tripName: String,
        excludeFromBudget: Boolean = true,
    ) {
        if (transactionIds.isEmpty()) return
        val cleaned = tripName.trim()
        if (cleaned.isEmpty()) return
        db.withTransaction {
            if (tripDao.findByNameIgnoreCase(cleaned) == null) {
                tripDao.insert(TripEntity(name = cleaned))
            }
            transactionDao.assignTripToTransactions(transactionIds, cleaned, excludeFromBudget)
        }
        notifyChanged()
    }

    suspend fun upsertInvestment(item: InvestmentEntity) {
        investmentDao.upsert(item.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun deleteInvestment(id: Long) {
        investmentDao.deleteById(id)
    }

    suspend fun upsertWishlistItem(item: WishlistItemEntity) {
        wishlistDao.upsert(item)
    }

    suspend fun deleteWishlistItem(id: Long) {
        wishlistDao.deleteById(id)
    }

    fun observeSavedItemPresets(): Flow<List<SavedItemPresetEntity>> = savedItemPresetDao.observeAll()

    suspend fun upsertSavedItemPreset(
        title: String,
        categoryId: Long?,
        txType: TransactionType,
        amountMinor: Long,
        currency: String,
        pin: Boolean? = null,
    ) {
        val trimmed = title.trim()
        val key = ItemPresetMatcher.normalizeKey(trimmed)
        if (key.length < 2) return
        val existing = savedItemPresetDao.findByNormalizedKey(key)
        val now = System.currentTimeMillis()
        if (existing != null) {
            savedItemPresetDao.upsert(
                existing.copy(
                    title = if (pin == true) trimmed else existing.title,
                    categoryId = categoryId ?: existing.categoryId,
                    defaultAmountMinor = if (amountMinor > 0L) amountMinor else existing.defaultAmountMinor,
                    currency = currency,
                    useCount = existing.useCount + 1,
                    isPinned = pin ?: existing.isPinned,
                    lastUsedMillis = now,
                ),
            )
        } else {
            savedItemPresetDao.upsert(
                SavedItemPresetEntity(
                    title = trimmed,
                    normalizedKey = key,
                    categoryId = categoryId,
                    txType = txType,
                    defaultAmountMinor = amountMinor.coerceAtLeast(0L),
                    currency = currency,
                    useCount = 1,
                    isPinned = pin ?: false,
                    lastUsedMillis = now,
                ),
            )
        }
    }

    /** Pins or unpins a saved item without counting it as a use. Returns false if it doesn't exist. */
    suspend fun setSavedItemPinned(title: String, pinned: Boolean): Boolean {
        val existing = savedItemPresetDao.findByNormalizedKey(ItemPresetMatcher.normalizeKey(title.trim())) ?: return false
        if (existing.isPinned != pinned) savedItemPresetDao.upsert(existing.copy(isPinned = pinned))
        return true
    }

    suspend fun deleteSavedItemPreset(id: Long) {
        savedItemPresetDao.deleteById(id)
    }

    fun observeRecurringBills(): Flow<List<RecurringBillEntity>> = recurringBillDao.observeAll()

    suspend fun upsertRecurringBill(bill: RecurringBillEntity): Long =
        recurringBillDao.upsert(bill)

    suspend fun deleteRecurringBill(id: Long) {
        recurringBillDao.deleteById(id)
    }

    /**
     * Moves a bill to its next cycle after it was paid on [paidOnEpochDay] (or skipped, when
     * [markPaid] is false). Returns the bill's state before and after, for undo.
     */
    suspend fun advanceRecurringBill(
        billId: Long,
        paidOnEpochDay: Long,
        markPaid: Boolean = true,
    ): Pair<BillState, BillState>? {
        var result: Pair<BillState, BillState>? = null
        db.withTransaction {
            val bill = recurringBillDao.findById(billId) ?: return@withTransaction
            val nextDue = BillingCycleHelper.advance(bill)
            val updated = bill.copy(
                nextDueEpochDay = nextDue,
                anchorDayOfMonth = BillingCycleHelper.anchorDayFor(bill),
                lastPaidEpochDay = if (markPaid) paidOnEpochDay else bill.lastPaidEpochDay,
            )
            recurringBillDao.upsert(updated)
            result = BillState(bill.id, bill.nextDueEpochDay, bill.lastPaidEpochDay) to
                BillState(updated.id, updated.nextDueEpochDay, updated.lastPaidEpochDay)
        }
        return result
    }

    /**
     * Reverts a bill payment/skip: puts the due dates back (only if nobody changed them since) and
     * deletes the logged expense if it still exists.
     */
    suspend fun undoRecurringBillAdvance(
        before: BillState,
        after: BillState,
        loggedTransactionId: Long?,
    ): Boolean {
        var changed = false
        db.withTransaction {
            val bill = recurringBillDao.findById(before.billId)
            if (bill != null && bill.nextDueEpochDay == after.nextDueEpochDay && bill.lastPaidEpochDay == after.lastPaidEpochDay) {
                recurringBillDao.upsert(
                    bill.copy(nextDueEpochDay = before.nextDueEpochDay, lastPaidEpochDay = before.lastPaidEpochDay),
                )
                changed = true
            }
            if (loggedTransactionId != null && transactionDao.findById(loggedTransactionId) != null) {
                transactionDao.deleteById(loggedTransactionId)
                changed = true
            }
        }
        if (changed) notifyChanged()
        return changed
    }

    /**
     * Restores settlement fields captured before a settle. A transaction is only touched if its
     * settlement fields still equal what the settle wrote, so later edits are never overwritten.
     * Returns how many transactions were restored.
     */
    suspend fun undoSettlement(before: List<SettledTxState>, after: List<SettledTxState>): Int {
        if (before.isEmpty()) return 0
        val afterById = after.associateBy { it.txId }
        var restored = 0
        db.withTransaction {
            before.forEach { prev ->
                val tx = transactionDao.findById(prev.txId) ?: return@forEach
                val expected = afterById[prev.txId]
                if (expected == null || expected.matches(tx)) {
                    transactionDao.update(prev.applyTo(tx))
                    restored++
                }
            }
        }
        if (restored > 0) notifyChanged()
        return restored
    }

    suspend fun updateCategoryOrders(orderedCategories: List<CategoryEntity>) {
        db.withTransaction {
            orderedCategories.forEachIndexed { index, category ->
                categoryDao.update(category.copy(sortOrder = index))
            }
        }
        notifyChanged()
    }

    suspend fun setAccountCurrentBalance(row: AccountBalanceRow, targetBalanceMinor: Long) {
        val existing = accountDao.findById(row.accountId) ?: return
        val newInitial = targetBalanceMinor - row.netChangeMinor
        accountDao.update(existing.copy(initialBalanceMinor = newInitial))
        notifyChanged()
    }

    suspend fun suggestCategoryIdForNote(type: TransactionType, rawNote: String): Long? {
        val cleaned = rawNote.trim().lowercase()
        if (cleaned.length < 2) return null

        // 1. Check user's own historical transactions first
        transactionDao.findBestCategoryIdForNote(type, cleaned)?.let { return it }

        // Check longest token if multi-word note
        val tokens = cleaned.split(Regex("\\s+")).filter { it.length >= 3 }.sortedByDescending { it.length }
        for (token in tokens) {
            transactionDao.findBestCategoryIdForNote(type, token)?.let { return it }
        }

        // 2. Fallback keyword rules tailored to common items & user's custom categories
        val catType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        val categories = categoryDao.getAll().filter { it.type == catType && !it.isArchived }
        val keywordToCategoryName = mapOf(
            "biriyani" to "Food",
            "dinner" to "Food",
            "lunch" to "Food",
            "breakfast" to "Food",
            "meals" to "Food",
            "vada" to "Food",
            "puttu" to "Food",
            "shake" to "Food",
            "tea" to "Food",
            "coffee" to "Food",
            "lime" to "Food",
            "egg" to "Eggs",
            "petrol" to "Petrol",
            "fuel" to "Petrol",
            "diesel" to "Petrol",
            "rapido" to "Transport",
            "metro" to "Transport",
            "auto" to "Transport",
            "bus" to "Transport",
            "uber" to "Transport",
            "ola" to "Transport",
            "train" to "Transport",
            "friend" to if (type == TransactionType.INCOME) "Friends(recieve)" else "Friends",
            "book" to "Ts.Books",
            "college" to "College works",
            "print" to "College works",
            "football" to "Sports",
            "cricket" to "Sports",
            "gym" to "Sports",
            "haircut" to "Health",
            "doctor" to "Health",
            "med" to "Health",
            "trip" to "Trip",
            "flight" to "Trip",
            "hotel" to "Trip",
            "gift" to "Gifts",
            "soap" to "Toiletry",
            "shampoo" to "Toiletry",
            "screen" to "Tech related",
            "cable" to "Tech related",
            "recharge" to "Tech related",
        )
        val matchedName = keywordToCategoryName.entries
            .firstOrNull { (kw, _) -> cleaned.contains(kw) }
            ?.value
        if (matchedName != null) {
            return categories.firstOrNull { it.name.equals(matchedName, ignoreCase = true) }?.id
        }
        return categories.firstOrNull { cleaned.contains(it.name.lowercase()) }?.id
    }

    suspend fun getCategoryHistorySince(categoryId: Long, sinceEpochDay: Long): List<TransactionEntity> =
        transactionDao.getForCategorySince(categoryId, sinceEpochDay)

    suspend fun saveTransaction(
        existingId: Long? = null,
        accountId: Long,
        categoryId: Long?,
        type: TransactionType,
        transferAccountId: Long? = null,
        amountMinor: Long,
        currency: String = "INR",
        dateEpochDay: Long,
        description: String,
        tripTag: String? = null,
        excludeFromBudget: Boolean = false,
        tripSplitWith: String? = null,
        tripOwedMinor: Long = 0L,
        tripSplitShares: String? = null,
        tripPaidBy: String? = null,
        tripSettledMinor: Long? = null,
        tripSettledShares: String? = null,
    ): Long {
        ensureSeeded()
        val existingRow = existingId?.takeIf { it > 0L }?.let { transactionDao.findById(it) }
        val cleanedTrip = tripTag?.trim()?.takeIf { it.isNotEmpty() }
        val cleanedPaidBy = tripPaidBy?.trim()?.takeIf { it.isNotEmpty() }
        val cleanedSplit = tripSplitWith?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.distinct()?.joinToString(",")?.takeIf { it.isNotEmpty() }
        val cleanedShares = if (cleanedSplit != null) {
            tripSplitShares?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            null
        }
        val effectiveSettledMinor = when {
            cleanedSplit == null && cleanedPaidBy == null -> 0L
            tripSettledMinor != null -> tripSettledMinor.coerceAtLeast(0L)
            else -> existingRow?.tripSettledMinor ?: 0L
        }
        val effectiveSettledShares = when {
            cleanedSplit == null -> null
            tripSettledShares != null -> tripSettledShares.trim().takeIf { it.isNotEmpty() }
            else -> existingRow?.tripSettledShares
        }
        if (cleanedTrip != null && tripDao.findByNameIgnoreCase(cleanedTrip) == null) {
            tripDao.insert(TripEntity(name = cleanedTrip))
        }
        val entity = TransactionEntity(
            id = existingId ?: 0L,
            accountId = accountId,
            categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
            type = type,
            transferAccountId = if (type == TransactionType.TRANSFER) transferAccountId else null,
            amountMinor = amountMinor,
            currency = currency,
            dateEpochDay = dateEpochDay,
            createdAtMillis = existingRow?.createdAtMillis
                ?: System.currentTimeMillis(),
            description = description.trim(),
            tripTag = cleanedTrip,
            excludeFromBudget = if (cleanedTrip != null) excludeFromBudget else false,
            tripSplitWith = cleanedSplit,
            tripOwedMinor = if (cleanedSplit != null || cleanedPaidBy != null) tripOwedMinor.coerceAtLeast(0L) else 0L,
            tripSplitShares = cleanedShares,
            tripPaidBy = cleanedPaidBy,
            tripSettledMinor = effectiveSettledMinor,
            tripSettledShares = effectiveSettledShares,
        )
        val savedId: Long
        if (existingId != null && existingId > 0L) {
            transactionDao.update(entity)
            savedId = existingId
        } else {
            savedId = transactionDao.insert(entity)
            if (type != TransactionType.TRANSFER && description.trim().length >= 2 && amountMinor > 0L) {
                upsertSavedItemPreset(
                    title = description.trim(),
                    categoryId = categoryId,
                    txType = type,
                    amountMinor = amountMinor,
                    currency = currency,
                    pin = null,
                )
            }
        }
        notifyChanged()
        return savedId
    }

    suspend fun deleteTransaction(id: Long) {
        transactionDao.deleteById(id)
        notifyChanged()
    }

    suspend fun upsertCategory(category: CategoryEntity) {
        ensureSeeded()
        if (category.id == 0L) {
            categoryDao.insert(category)
        } else {
            categoryDao.update(category)
        }
        notifyChanged()
    }

    suspend fun deleteCategory(category: CategoryEntity) {
        categoryDao.delete(category)
        notifyChanged()
    }

    suspend fun upsertAccount(account: AccountEntity) {
        ensureSeeded()
        if (account.id == 0L) {
            accountDao.insert(account)
        } else {
            accountDao.update(account)
        }
        notifyChanged()
    }

    suspend fun deleteAccountReassigning(account: AccountEntity, fallbackAccountId: Long) {
        if (account.id == fallbackAccountId) return
        db.withTransaction {
            transactionDao.reassignAccount(account.id, fallbackAccountId)
            transactionDao.reassignTransferAccount(account.id, fallbackAccountId)
            accountDao.delete(account)
        }
        notifyChanged()
    }

    data class TripSettlementOutcome(
        val appliedMinor: Long,
        val preSettlementSnapshots: List<TransactionEntity>,
        val postSettlementSnapshots: List<TransactionEntity> = emptyList(),
    )

    suspend fun settleTripMemberExpenseReduction(
        tripName: String,
        memberName: String,
        amountMinor: Long,
        targetTransactionId: Long? = null,
    ): TripSettlementOutcome {
        if (amountMinor <= 0L) return TripSettlementOutcome(0L, emptyList())
        var applied = 0L
        val snapshots = mutableListOf<TransactionEntity>()
        val postSnapshots = mutableListOf<TransactionEntity>()
        db.withTransaction {
            val allTripTxs = transactionDao.getForTripOrdered(tripName)
            val candidateTxs = if (targetTransactionId != null) {
                allTripTxs.filter { it.id == targetTransactionId }
            } else {
                allTripTxs
            }
            val result = TripSettlementEngine.applySettlementAllocation(
                tripExpenses = candidateTxs,
                memberName = memberName,
                settleAmountMinor = amountMinor,
            )
            val beforeById = candidateTxs.associateBy { it.id }
            result.updatedTransactions.forEach { updatedTx ->
                beforeById[updatedTx.id]?.let { snapshots.add(it) }
                postSnapshots.add(updatedTx)
                transactionDao.update(updatedTx)
            }
            applied = result.appliedMinor
        }
        if (applied > 0L) {
            notifyChanged()
        }
        return TripSettlementOutcome(appliedMinor = applied, preSettlementSnapshots = snapshots, postSettlementSnapshots = postSnapshots)
    }

    suspend fun restoreTransactionSnapshots(snapshots: List<TransactionEntity>) {
        if (snapshots.isEmpty()) return
        db.withTransaction {
            snapshots.forEach { tx ->
                transactionDao.update(tx)
            }
        }
        notifyChanged()
    }

    suspend fun revertTripMemberExpenseSettlement(
        tripName: String,
        memberName: String,
        transactionId: Long,
    ): Boolean {
        var reverted = false
        db.withTransaction {
            val tx = transactionDao.getForTripOrdered(tripName).firstOrNull { it.id == transactionId }
                ?: return@withTransaction
            val updated = TripSettlementEngine.revertMemberSettlement(tx, memberName)
                ?: return@withTransaction
            transactionDao.update(updated)
            reverted = true
        }
        if (reverted) {
            notifyChanged()
        }
        return reverted
    }

    suspend fun settleFriendExpenseReduction(
        personName: String,
        amountMinor: Long,
        targetTransactionId: Long? = null,
    ): TripSettlementOutcome {
        if (amountMinor <= 0L) return TripSettlementOutcome(0L, emptyList())
        var applied = 0L
        val snapshots = mutableListOf<TransactionEntity>()
        val postSnapshots = mutableListOf<TransactionEntity>()
        db.withTransaction {
            val allFriendTxs = transactionDao.getFriendExpenseCandidatesOrdered()
            val candidateTxs = if (targetTransactionId != null) {
                allFriendTxs.filter { it.id == targetTransactionId }
            } else {
                allFriendTxs
            }
            val result = TripSettlementEngine.applySettlementAllocation(
                tripExpenses = candidateTxs,
                memberName = personName,
                settleAmountMinor = amountMinor,
                requireTripTag = false,
            )
            val beforeById = candidateTxs.associateBy { it.id }
            result.updatedTransactions.forEach { updatedTx ->
                beforeById[updatedTx.id]?.let { snapshots.add(it) }
                postSnapshots.add(updatedTx)
                transactionDao.update(updatedTx)
            }
            applied = result.appliedMinor
        }
        if (applied > 0L) {
            notifyChanged()
        }
        return TripSettlementOutcome(appliedMinor = applied, preSettlementSnapshots = snapshots, postSettlementSnapshots = postSnapshots)
    }

    suspend fun revertFriendExpenseSettlement(
        personName: String,
        transactionId: Long,
    ): Boolean {
        var reverted = false
        db.withTransaction {
            val tx = transactionDao.getFriendExpenseCandidatesOrdered().firstOrNull { it.id == transactionId }
                ?: return@withTransaction
            val updated = TripSettlementEngine.revertMemberSettlement(tx, personName)
                ?: return@withTransaction
            transactionDao.update(updated)
            reverted = true
        }
        if (reverted) {
            notifyChanged()
        }
        return reverted
    }

    suspend fun importMonefyCsv(
        parseResult: MonefyCsvParseResult,
        replaceExisting: Boolean,
    ): CsvImportSummary {
        ensureSeeded()
        val createdAccounts = mutableListOf<String>()
        val createdCategories = mutableListOf<String>()

        db.withTransaction {
            if (replaceExisting) {
                transactionDao.deleteAll()
            }

            val accountCache = accountDao.getAll().associateBy { it.name.lowercase() }.toMutableMap()
            val categoryCache = categoryDao.getAll()
                .associateBy { "${it.name.lowercase()}::${it.type.name}" }
                .toMutableMap()

            var nextAccOrder = (accountCache.values.maxOfOrNull { it.sortOrder } ?: 0) + 1
            var nextCatOrder = (categoryCache.values.maxOfOrNull { it.sortOrder } ?: 0) + 1

            suspend fun getOrCreateAccount(name: String, currency: String): AccountEntity {
                val key = name.trim().lowercase()
                accountCache[key]?.let { return it }
                val insertedId = accountDao.insert(
                    AccountEntity(
                        name = name.trim(),
                        initialBalanceMinor = 0L,
                        currency = currency,
                        iconKey = if ("cash" in key) "wallet" else "bank",
                        colorHex = PresetCatalog.colorForName(name),
                        sortOrder = nextAccOrder++,
                    ),
                )
                val created = accountDao.findById(insertedId)!!
                accountCache[key] = created
                createdAccounts.add(created.name)
                return created
            }

            suspend fun getOrCreateCategory(name: String, type: CategoryType): CategoryEntity {
                val key = "${name.trim().lowercase()}::${type.name}"
                categoryCache[key]?.let { return it }
                val insertedId = categoryDao.insert(
                    CategoryEntity(
                        name = name.trim(),
                        type = type,
                        iconKey = PresetCatalog.guessIconKey(name, type),
                        colorHex = PresetCatalog.colorForName(name),
                        isCustom = true,
                        isArchived = false,
                        pinnedForWidget = false,
                        sortOrder = nextCatOrder++,
                    ),
                )
                val created = categoryDao.findById(insertedId)!!
                categoryCache[key] = created
                createdCategories.add(created.name)
                return created
            }

            // Detect Monefy transfer row pairs ("To 'Account'" paired with "From 'Account'")
            val consumedIndices = BooleanArray(parseResult.rows.size)
            val transferToRegex = Regex("""^To\s+'(.+)'$""", RegexOption.IGNORE_CASE)
            val transferFromRegex = Regex("""^From\s+'(.+)'$""", RegexOption.IGNORE_CASE)

            val toInsert = ArrayList<TransactionEntity>(parseResult.rows.size)
            val baseMillis = System.currentTimeMillis() - parseResult.rows.size.toLong()

            for (i in parseResult.rows.indices) {
                if (consumedIndices[i]) continue
                val row = parseResult.rows[i]
                val toMatch = transferToRegex.matchEntire(row.categoryName)
                if (toMatch != null && row.type == TransactionType.EXPENSE) {
                    val targetAccName = toMatch.groupValues[1].trim()
                    val pairIndex = ((i + 1) until parseResult.rows.size).firstOrNull { j ->
                        !consumedIndices[j] &&
                            parseResult.rows[j].date == row.date &&
                            parseResult.rows[j].amountMinor == row.amountMinor &&
                            parseResult.rows[j].type == TransactionType.INCOME &&
                            parseResult.rows[j].accountName.equals(targetAccName, ignoreCase = true) &&
                            transferFromRegex.matches(parseResult.rows[j].categoryName)
                    }
                    if (pairIndex != null) {
                        consumedIndices[i] = true
                        consumedIndices[pairIndex] = true
                        val fromAcc = getOrCreateAccount(row.accountName, row.currency)
                        val toAcc = getOrCreateAccount(targetAccName, row.currency)
                        toInsert.add(
                            TransactionEntity(
                                accountId = fromAcc.id,
                                categoryId = null,
                                type = TransactionType.TRANSFER,
                                transferAccountId = toAcc.id,
                                amountMinor = row.amountMinor,
                                currency = row.currency,
                                dateEpochDay = row.date.toEpochDay(),
                                createdAtMillis = baseMillis + i,
                                description = row.description,
                            ),
                        )
                        continue
                    }
                }

                consumedIndices[i] = true
                if (row.type == TransactionType.TRANSFER && !row.transferToAccountName.isNullOrBlank()) {
                    val fromAcc = getOrCreateAccount(row.accountName, row.currency)
                    val toAcc = getOrCreateAccount(row.transferToAccountName, row.currency)
                    toInsert.add(
                        TransactionEntity(
                            accountId = fromAcc.id,
                            categoryId = null,
                            type = TransactionType.TRANSFER,
                            transferAccountId = toAcc.id,
                            amountMinor = row.amountMinor,
                            currency = row.currency,
                            dateEpochDay = row.date.toEpochDay(),
                            createdAtMillis = row.timestampMillis ?: (baseMillis + i),
                            description = row.description,
                        ),
                    )
                    continue
                }

                val acc = getOrCreateAccount(row.accountName, row.currency)
                val catType = MonefyCsvParser.inferCategoryType(row.type)
                val cat = getOrCreateCategory(row.categoryName, catType)
                toInsert.add(
                    TransactionEntity(
                        accountId = acc.id,
                        categoryId = cat.id,
                        type = row.type,
                        transferAccountId = null,
                        amountMinor = row.amountMinor,
                        currency = row.currency,
                        dateEpochDay = row.date.toEpochDay(),
                        createdAtMillis = row.timestampMillis ?: (baseMillis + i),
                        description = row.description,
                    ),
                )
            }

            transactionDao.insertAll(toInsert)
        }

        notifyChanged()
        return CsvImportSummary(
            importedCount = parseResult.rows.size,
            skippedCount = parseResult.skippedRows,
            createdAccounts = createdAccounts,
            createdCategories = createdCategories,
        )
    }

    suspend fun exportJsonBackup(): String {
        ensureSeeded()
        return JsonBackupManager.encodeBackup(
            accounts = accountDao.getAll(),
            categories = categoryDao.getAll(),
            transactions = transactionDao.getAll(),
            investments = investmentDao.getAll(),
            trips = tripDao.getAll(),
            recurringBills = recurringBillDao.getAll(),
            wishlist = wishlistDao.getAll(),
            savedNotes = savedItemPresetDao.getAll(),
            savedChats = savedChatDao.getAll(),
        )
    }

    suspend fun exportMonefyCsv(): String {
        ensureSeeded()
        return JsonBackupManager.exportMonefyCsv(
            accounts = accountDao.getAll(),
            categories = categoryDao.getAll(),
            transactions = transactionDao.getAll(),
        )
    }

    suspend fun restoreJsonBackup(rawJson: String): Int {
        val payload = JsonBackupManager.decodeBackup(rawJson)
        // A backup always has at least one account; an empty one would wipe the phone for nothing.
        require(payload.accounts.isNotEmpty()) { "This backup has no accounts in it" }
        var restoredTx = 0
        db.withTransaction {
            transactionDao.deleteAll()
            categoryDao.deleteAll()
            accountDao.deleteAll()

            val accIdMap = mutableMapOf<Long, Long>()
            payload.accounts.forEach { dto ->
                val newId = accountDao.insert(
                    AccountEntity(
                        name = dto.name,
                        initialBalanceMinor = dto.initialBalanceMinor,
                        currency = dto.currency,
                        iconKey = dto.iconKey,
                        colorHex = dto.colorHex,
                        sortOrder = dto.sortOrder,
                    ),
                )
                accIdMap[dto.id] = newId
            }

            val catIdMap = mutableMapOf<Long, Long>()
            payload.categories.forEach { dto ->
                val newId = categoryDao.insert(
                    CategoryEntity(
                        name = dto.name,
                        type = JsonBackupManager.parseCategoryType(dto.type),
                        iconKey = dto.iconKey,
                        colorHex = dto.colorHex,
                        isCustom = dto.isCustom,
                        isArchived = dto.isArchived,
                        pinnedForWidget = dto.pinnedForWidget,
                        sortOrder = dto.sortOrder,
                    ),
                )
                catIdMap[dto.id] = newId
            }

            val txEntities = payload.transactions.mapNotNull { dto ->
                val mappedAcc = accIdMap[dto.accountId] ?: return@mapNotNull null
                TransactionEntity(
                    accountId = mappedAcc,
                    categoryId = dto.categoryId?.let { catIdMap[it] },
                    type = JsonBackupManager.parseTransactionType(dto.type),
                    transferAccountId = dto.transferAccountId?.let { accIdMap[it] },
                    amountMinor = dto.amountMinor,
                    currency = dto.currency,
                    dateEpochDay = dto.dateEpochDay,
                    createdAtMillis = dto.createdAtMillis,
                    description = dto.description,
                    tripTag = dto.tripTag,
                    excludeFromBudget = dto.excludeFromBudget,
                    tripSplitWith = dto.tripSplitWith,
                    tripOwedMinor = dto.tripOwedMinor,
                    tripSplitShares = dto.tripSplitShares,
                    tripPaidBy = dto.tripPaidBy,
                    tripSettledMinor = dto.tripSettledMinor,
                    tripSettledShares = dto.tripSettledShares,
                )
            }
            transactionDao.insertAll(txEntities)

            investmentDao.deleteAll()
            payload.investments.forEach { dto ->
                investmentDao.upsert(
                    InvestmentEntity(
                        name = dto.name,
                        kind = JsonBackupManager.parseInvestmentKind(dto.kind),
                        investedMinor = dto.investedMinor,
                        currentValueMinor = dto.currentValueMinor,
                        currency = dto.currency,
                        dateEpochDay = dto.dateEpochDay,
                        notes = dto.notes,
                        updatedAtMillis = dto.updatedAtMillis,
                    ),
                )
            }

            tripDao.deleteAll()
            payload.trips.forEach { dto ->
                tripDao.insert(
                    TripEntity(
                        name = dto.name,
                        startDateEpochDay = dto.startDateEpochDay,
                        endDateEpochDay = dto.endDateEpochDay,
                        notes = dto.notes,
                        membersCsv = dto.membersCsv,
                        budgetMinor = dto.budgetMinor,
                        createdAtMillis = dto.createdAtMillis,
                        savingsGoalMinor = dto.savingsGoalMinor,
                        savedMinor = dto.savedMinor,
                        savingsByEpochDay = dto.savingsByEpochDay,
                    ),
                )
            }
            payload.recurringBills?.let { bills ->
                recurringBillDao.deleteAll()
                bills.forEach { dto ->
                    recurringBillDao.upsert(
                        RecurringBillEntity(
                            name = dto.name,
                            kind = JsonBackupManager.parseBillKind(dto.kind),
                            amountMinor = dto.amountMinor,
                            currency = dto.currency,
                            categoryId = dto.categoryId?.let { catIdMap[it] },
                            accountId = accIdMap[dto.accountId] ?: accIdMap.values.firstOrNull() ?: 1L,
                            billingCycle = JsonBackupManager.parseBillingCycle(dto.billingCycle),
                            nextDueEpochDay = dto.nextDueEpochDay,
                            lastPaidEpochDay = dto.lastPaidEpochDay,
                            reminderDaysBefore = dto.reminderDaysBefore,
                            isActive = dto.isActive,
                            notes = dto.notes,
                            createdAtMillis = dto.createdAtMillis,
                            anchorDayOfMonth = dto.anchorDayOfMonth,
                        ),
                    )
                }
            }
            payload.wishlist?.let { items ->
                wishlistDao.deleteAll()
                items.forEach { dto ->
                    wishlistDao.upsert(
                        WishlistItemEntity(
                            title = dto.title,
                            storeName = dto.storeName,
                            url = dto.url,
                            priceMinor = dto.priceMinor,
                            currency = dto.currency,
                            status = JsonBackupManager.parseWishlistStatus(dto.status),
                            coolDownDays = dto.coolDownDays,
                            createdAtEpochDay = dto.createdAtEpochDay,
                            resolvedAtEpochDay = dto.resolvedAtEpochDay,
                            notes = dto.notes,
                        ),
                    )
                }
            }
            payload.savedNotes?.let { notes ->
                savedItemPresetDao.deleteAll()
                notes.distinctBy { it.normalizedKey }.forEach { dto ->
                    savedItemPresetDao.upsert(
                        SavedItemPresetEntity(
                            title = dto.title,
                            normalizedKey = dto.normalizedKey,
                            categoryId = dto.categoryId?.let { catIdMap[it] },
                            txType = JsonBackupManager.parseTransactionType(dto.txType),
                            defaultAmountMinor = dto.defaultAmountMinor,
                            currency = dto.currency,
                            useCount = dto.useCount,
                            isPinned = dto.isPinned,
                            lastUsedMillis = dto.lastUsedMillis,
                        ),
                    )
                }
            }
            payload.savedChats?.let { chats ->
                savedChatDao.deleteAll()
                chats.forEach { dto ->
                    savedChatDao.upsert(
                        SavedChatEntity(
                            title = dto.title,
                            url = dto.url,
                            notes = dto.notes,
                            isPinned = dto.isPinned,
                            createdAtMillis = dto.createdAtMillis,
                            lastOpenedAtMillis = dto.lastOpenedAtMillis,
                            remindAtMillis = dto.remindAtMillis,
                            remindedAtMillis = dto.remindedAtMillis,
                        ),
                    )
                }
            }
            restoredTx = txEntities.size
        }
        seeded = true
        com.justtrack.app.notifications.ChatReminders.rearmAll(context)
        notifyChanged()
        return restoredTx
    }

    private suspend fun notifyChanged() {
        onDataChanged?.invoke()
    }
}
