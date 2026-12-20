package com.justtrack.app.shared

import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RecurringBillKind
import com.justtrack.app.data.local.SavedItemPresetEntity
import com.justtrack.app.data.local.SettledTxState
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.TripPaymentEntity
import com.justtrack.app.data.local.UndoEntry
import com.justtrack.app.data.local.UndoKind
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.WishlistStatus
import com.justtrack.app.data.local.nowMillis
import com.justtrack.app.domain.BackupCrypto
import com.justtrack.app.domain.BillingCycleHelper
import com.justtrack.app.domain.GiftPool
import com.justtrack.app.domain.ImportItem
import com.justtrack.app.domain.CategoryBudgetCodec
import com.justtrack.app.domain.RecurringIou
import com.justtrack.app.domain.RecurringIous
import com.justtrack.app.domain.SettleUp
import com.justtrack.app.domain.SettleUpPerson
import com.justtrack.app.domain.TripShare
import com.justtrack.app.domain.TripSplitCodec
import com.justtrack.app.domain.TripSummaries
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.domain.isoText
import com.justtrack.app.domain.toEpochDay
import com.justtrack.app.domain.todayLocal
import com.justtrack.app.domain.yearMonthOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext

/** Everything the screens show, read together so they never disagree. */
data class LedgerSnapshot(
    val accounts: List<AccountEntity>,
    val balances: List<AccountBalanceRow>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionDetailRow>,
    val trips: List<TripSummary>,
    val wishlist: List<WishlistItemEntity>,
    val investments: List<InvestmentEntity>,
    val bills: List<RecurringBillEntity>,
    val savedNotes: List<SavedItemPresetEntity>,
    val settleUp: List<SettleUpPerson>,
) {
    fun account(id: Long): AccountEntity? = accounts.firstOrNull { it.id == id }

    fun category(id: Long): CategoryEntity? = categories.firstOrNull { it.id == id }

    fun activeCategories(income: Boolean): List<CategoryEntity> = categories.filter {
        !it.isArchived && it.type == (if (income) CategoryType.INCOME else CategoryType.EXPENSE)
    }

    fun trip(name: String): TripSummary? = trips.firstOrNull { it.tripName.equals(name, ignoreCase = true) }

    fun transaction(id: Long): TransactionDetailRow? = transactions.firstOrNull { it.id == id }

    val defaultCurrency: String get() = accounts.firstOrNull()?.currency ?: "INR"

    companion object {
        val EMPTY = LedgerSnapshot(
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
        )
    }
}

/** Stops a [Tracker.watch] subscription. */
class Watcher internal constructor(private val scope: CoroutineScope) {
    fun close() = scope.cancel()
}

/** What a settle-up or bill action did, for the message under the screen. */
data class ActionResult(val message: String, val undoId: Long)

/**
 * The iPhone app's way into the shared database and rules. Every write is a suspend function,
 * which Swift sees as `async throws`. Arguments are plain values: an id of 0 means a new row, an
 * empty string means none.
 */
class Tracker(
    private val db: JustTrackDatabase,
    private val settings: KeyValueStore,
) {
    val repository = TrackerRepository(db, KeyValueIouStorage(settings), KeyValueTripExtras(settings))
    val undoBook = UndoBook(settings)

    private fun String.orNull(): String? = trim().takeIf { it.isNotEmpty() }

    private fun Long.idOrNull(): Long? = takeIf { it > 0L }

    // Reading

    fun watch(onChange: (LedgerSnapshot) -> Unit): Watcher {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        val flows: List<Flow<List<Any?>>> = listOf(
            repository.observeAccounts(),
            repository.observeAccountBalances(),
            repository.observeAllCategories(),
            repository.observeAllTransactions(null),
            repository.observeTrips(),
            repository.observeWishlist(),
            repository.observeInvestments(),
            repository.observeRecurringBills(),
            repository.observeSavedItemPresets(),
            repository.observeTripPayments(),
        )
        combine(flows) { parts ->
            @Suppress("UNCHECKED_CAST")
            val txs = parts[3] as List<TransactionDetailRow>
            @Suppress("UNCHECKED_CAST")
            LedgerSnapshot(
                accounts = parts[0] as List<AccountEntity>,
                balances = parts[1] as List<AccountBalanceRow>,
                categories = parts[2] as List<CategoryEntity>,
                transactions = txs,
                trips = TripSummaries.build(parts[4] as List<TripEntity>, txs, parts[9] as List<TripPaymentEntity>),
                wishlist = parts[5] as List<WishlistItemEntity>,
                investments = parts[6] as List<InvestmentEntity>,
                bills = parts[7] as List<RecurringBillEntity>,
                savedNotes = parts[8] as List<SavedItemPresetEntity>,
                settleUp = SettleUp.people(txs),
            )
        }.flowOn(Dispatchers.Default).onEach { onChange(it) }.launchIn(scope)
        return Watcher(scope)
    }

    /** First launch adds a Cash account and the starter categories; later launches add monthly settle-ups that came due. */
    @Throws(Exception::class)
    suspend fun start(): Int {
        repository.ensureSeeded()
        return repository.applyRecurringIous()
    }

    @Throws(Exception::class)
    suspend fun latestLoggedMillis(): Long = repository.latestLoggedMillis() ?: 0L

    // Entries

    @Throws(Exception::class)
    suspend fun saveEntry(
        existingId: Long,
        accountId: Long,
        categoryId: Long,
        type: TransactionType,
        transferAccountId: Long,
        amountMinor: Long,
        currency: String,
        dateEpochDay: Long,
        note: String,
        tripName: String,
        excludeFromBudget: Boolean,
        splitWith: String,
        owedMinor: Long,
        splitShares: String,
        paidBy: String,
    ): Long {
        require(amountMinor > 0L) { "Enter an amount more than zero" }
        return repository.saveTransaction(
            existingId = existingId.idOrNull(),
            accountId = accountId,
            categoryId = categoryId.idOrNull(),
            type = type,
            transferAccountId = transferAccountId.idOrNull(),
            amountMinor = amountMinor,
            currency = currency,
            dateEpochDay = dateEpochDay,
            description = note,
            tripTag = tripName.orNull(),
            excludeFromBudget = excludeFromBudget,
            tripSplitWith = splitWith.orNull(),
            tripOwedMinor = owedMinor,
            tripSplitShares = splitShares.orNull(),
            tripPaidBy = paidBy.orNull(),
        )
    }

    /** Logs a bill's payment as an expense and moves the bill to its next due date. */
    @Throws(Exception::class)
    suspend fun payBill(billId: Long, accountId: Long, amountMinor: Long, dateEpochDay: Long): ActionResult? {
        val bill = db.recurringBillDao().findById(billId) ?: return null
        val savedId = saveEntry(
            existingId = 0L, accountId = accountId, categoryId = bill.categoryId ?: 0L,
            type = TransactionType.EXPENSE, transferAccountId = 0L, amountMinor = amountMinor,
            currency = bill.currency, dateEpochDay = dateEpochDay, note = bill.name, tripName = "",
            excludeFromBudget = false, splitWith = "", owedMinor = 0L, splitShares = "", paidBy = "",
        )
        repository.linkBillPayment(savedId, billId)
        val states = repository.advanceRecurringBill(billId, dateEpochDay, true) ?: return null
        val entry = UndoEntry(
            id = undoBook.newId(), kind = UndoKind.BILL_PAYMENT, createdAtMillis = nowMillis(),
            title = bill.name, amountMinor = amountMinor, currency = bill.currency,
            billBefore = states.first, billAfter = states.second, loggedTransactionId = savedId,
        )
        undoBook.add(entry)
        return ActionResult("Paid ${bill.name} · next due ${Dates.dayMonth(states.second.nextDueEpochDay)}", entry.id)
    }

    @Throws(Exception::class)
    suspend fun skipBill(billId: Long, todayEpochDay: Long): ActionResult? {
        val bill = db.recurringBillDao().findById(billId) ?: return null
        val states = repository.advanceRecurringBill(billId, todayEpochDay, false) ?: return null
        val entry = UndoEntry(
            id = undoBook.newId(), kind = UndoKind.BILL_SKIP, createdAtMillis = nowMillis(),
            title = bill.name, amountMinor = bill.amountMinor, currency = bill.currency,
            billBefore = states.first, billAfter = states.second,
        )
        undoBook.add(entry)
        return ActionResult("Skipped ${bill.name} · next due ${Dates.dayMonth(states.second.nextDueEpochDay)}", entry.id)
    }

    @Throws(Exception::class)
    suspend fun deleteEntry(id: Long) = repository.deleteTransaction(id)

    @Throws(Exception::class)
    suspend fun suggestCategory(type: TransactionType, note: String): Long =
        repository.suggestCategoryIdForNote(type, note) ?: 0L

    @Throws(Exception::class)
    suspend fun moveEntriesToTrip(ids: List<Long>, tripName: String, excludeFromBudget: Boolean) =
        repository.assignTransactionsToTrip(ids, tripName, excludeFromBudget)

    // Accounts and categories

    @Throws(Exception::class)
    suspend fun saveAccount(id: Long, name: String, initialBalanceMinor: Long, currency: String, iconKey: String, colorHex: Long, sortOrder: Int) {
        require(name.isNotBlank()) { "Give the account a name" }
        repository.upsertAccount(
            AccountEntity(id = id, name = name.trim(), initialBalanceMinor = initialBalanceMinor, currency = currency, iconKey = iconKey, colorHex = colorHex, sortOrder = sortOrder),
        )
    }

    @Throws(Exception::class)
    suspend fun deleteAccount(id: Long, moveEntriesTo: Long) {
        val account = db.accountDao().findById(id) ?: return
        repository.deleteAccountReassigning(account, moveEntriesTo)
    }

    @Throws(Exception::class)
    suspend fun setAccountBalance(accountId: Long, balanceMinor: Long) {
        val row = db.accountDao().getAccountBalancesOnce(todayLocal().toEpochDay()).firstOrNull { it.accountId == accountId } ?: return
        repository.setAccountCurrentBalance(row, balanceMinor)
    }

    @Throws(Exception::class)
    suspend fun saveCategory(id: Long, name: String, income: Boolean, iconKey: String, colorHex: Long, archived: Boolean, pinned: Boolean, sortOrder: Int) {
        require(name.isNotBlank()) { "Give the category a name" }
        val existing = id.idOrNull()?.let { db.categoryDao().findById(it) }
        repository.upsertCategory(
            CategoryEntity(
                id = id, name = name.trim(), type = if (income) CategoryType.INCOME else CategoryType.EXPENSE,
                iconKey = iconKey, colorHex = colorHex, isCustom = existing?.isCustom ?: true, isArchived = archived,
                pinnedForWidget = pinned, sortOrder = sortOrder,
            ),
        )
    }

    @Throws(Exception::class)
    suspend fun deleteCategory(id: Long) {
        val category = db.categoryDao().getAll().firstOrNull { it.id == id } ?: return
        repository.deleteCategory(category)
    }

    @Throws(Exception::class)
    suspend fun reorderCategories(orderedIds: List<Long>) {
        val byId = db.categoryDao().getAll().associateBy { it.id }
        repository.updateCategoryOrders(orderedIds.mapNotNull { byId[it] })
    }

    // Bills and subscriptions

    @Throws(Exception::class)
    suspend fun saveBill(
        id: Long, name: String, subscription: Boolean, amountMinor: Long, currency: String, categoryId: Long,
        accountId: Long, cycle: BillingCycle, nextDueEpochDay: Long, reminderDaysBefore: Int, active: Boolean, notes: String,
    ): Long {
        require(name.isNotBlank()) { "Give the bill a name" }
        require(amountMinor > 0L) { "Enter an amount more than zero" }
        val existing = id.idOrNull()?.let { db.recurringBillDao().findById(it) }
        val anchor = if (existing != null && existing.nextDueEpochDay == nextDueEpochDay && existing.billingCycle == cycle) {
            existing.anchorDayOfMonth
        } else {
            BillingCycleHelper.anchorForNewDueDate(cycle, nextDueEpochDay)
        }
        return repository.upsertRecurringBill(
            RecurringBillEntity(
                id = id, name = name.trim(),
                kind = if (subscription) RecurringBillKind.SUBSCRIPTION else RecurringBillKind.RECURRING_BILL,
                amountMinor = amountMinor, currency = currency, categoryId = categoryId.idOrNull(), accountId = accountId,
                billingCycle = cycle, nextDueEpochDay = nextDueEpochDay, lastPaidEpochDay = existing?.lastPaidEpochDay,
                reminderDaysBefore = reminderDaysBefore, isActive = active, notes = notes.trim(),
                createdAtMillis = existing?.createdAtMillis ?: nowMillis(), anchorDayOfMonth = anchor,
                isTrial = existing?.isTrial ?: false,
            ),
        )
    }

    @Throws(Exception::class)
    suspend fun deleteBill(id: Long) = repository.deleteRecurringBill(id)

    // Settle-up

    @Throws(Exception::class)
    suspend fun addFriendEntry(person: String, amountMinor: Long, currency: String, theyOweMe: Boolean, note: String, dateEpochDay: Long, accountId: Long): Long {
        require(person.isNotBlank()) { "Enter a name" }
        require(amountMinor > 0L) { "Enter an amount more than zero" }
        return repository.addFriendEntry(person, amountMinor, currency, theyOweMe, note, dateEpochDay, accountId.idOrNull())
    }

    /** Marks [amountMinor] as paid back by [person], oldest entries first. Pass an entry id to settle just that one. */
    @Throws(Exception::class)
    suspend fun settleFriend(person: String, amountMinor: Long, currency: String, entryId: Long): ActionResult? {
        val outcome = repository.settleFriendExpenseReduction(person, amountMinor, entryId.idOrNull())
        return recordSettlement(UndoKind.FRIEND_SETTLEMENT, person, null, currency, outcome)
    }

    @Throws(Exception::class)
    suspend fun settleTripMember(tripName: String, member: String, amountMinor: Long, currency: String, entryId: Long): ActionResult? {
        val outcome = repository.settleTripMemberExpenseReduction(tripName, member, amountMinor, entryId.idOrNull())
        return recordSettlement(UndoKind.TRIP_SETTLEMENT, member, tripName, currency, outcome)
    }

    private fun recordSettlement(
        kind: UndoKind,
        person: String,
        tripName: String?,
        currency: String,
        outcome: TrackerRepository.TripSettlementOutcome,
    ): ActionResult? {
        if (outcome.appliedMinor <= 0L) return null
        val entry = UndoEntry(
            id = undoBook.newId(), kind = kind, createdAtMillis = nowMillis(),
            title = if (tripName != null) "$person · $tripName" else person,
            amountMinor = outcome.appliedMinor, currency = currency, personName = person, tripName = tripName,
            txBefore = outcome.preSettlementSnapshots.map { SettledTxState.of(it) },
            txAfter = outcome.postSettlementSnapshots.map { SettledTxState.of(it) },
        )
        undoBook.add(entry)
        return ActionResult("Settled ${Money.format(outcome.appliedMinor, currency, false)} with $person", entry.id)
    }

    @Throws(Exception::class)
    suspend fun revertFriendSettlement(person: String, entryId: Long): Boolean =
        repository.revertFriendExpenseSettlement(person, entryId)

    @Throws(Exception::class)
    suspend fun revertTripSettlement(tripName: String, member: String, entryId: Long): Boolean =
        repository.revertTripMemberExpenseSettlement(tripName, member, entryId)

    fun undoable(): List<UndoEntry> = undoBook.entries()

    /** Reverts a settle-up or bill action from the last 24 hours. Returns the message to show. */
    @Throws(Exception::class)
    suspend fun undo(entryId: Long): String {
        val entry = undoBook.find(entryId) ?: return "That action can no longer be undone"
        undoBook.remove(entryId)
        return when (entry.kind) {
            UndoKind.FRIEND_SETTLEMENT, UndoKind.TRIP_SETTLEMENT -> {
                val unmade = repository.deleteCreated(entry.createdTxIds)
                val restored = repository.undoSettlement(entry.txBefore, entry.txAfter)
                if (restored > 0 || unmade) "Undid settlement with ${entry.personName ?: entry.title}" else "Nothing to undo: those entries were changed since"
            }
            UndoKind.BILL_PAYMENT, UndoKind.BILL_SKIP -> {
                val before = entry.billBefore
                val after = entry.billAfter
                val ok = before != null && after != null && repository.undoRecurringBillAdvance(before, after, entry.loggedTransactionId)
                if (ok) "Undid ${entry.title}" else "Nothing to undo"
            }
            UndoKind.REFUND -> {
                repository.deleteCreated(entry.createdTxIds)
                val expense = repository.undoSettlement(entry.txBefore, entry.txAfter) > 0
                if (entry.refundId?.let { repository.undoRefund(it, entry.loggedTransactionId) } == true || expense) "Undid ${entry.title}" else "Nothing to undo"
            }
        }
    }

    fun recurringIous(): List<RecurringIou> = RecurringIous.decode(settings.getString(KeyValueIouStorage.KEY))

    /** Adds this month's entry now and repeats it on the same day every month, as on Android. */
    @Throws(Exception::class)
    suspend fun addRecurringIou(friend: String, amountMinor: Long, currency: String, theyOweMe: Boolean, note: String, accountId: Long) {
        val today = todayLocal()
        addFriendEntry(friend, amountMinor, currency, theyOweMe, note, today.toEpochDay(), accountId)
        val rule = RecurringIou(
            id = nowMillis(), friend = friend.trim(), amountMinor = amountMinor, currency = currency,
            theyOweMe = theyOweMe, note = note.trim(), dayOfMonth = today.day,
            lastAddedMonth = yearMonthOf(today).isoText(),
        )
        settings.putString(KeyValueIouStorage.KEY, RecurringIous.encode(recurringIous() + rule))
    }

    /** Records the gift as paid by you and splits it between the friends chipping in. */
    @Throws(Exception::class)
    suspend fun createGiftPool(name: String, totalMinor: Long, currency: String, friends: List<String>, includeMe: Boolean, accountId: Long): Long {
        require(name.isNotBlank()) { "Give the gift a name" }
        val shares = GiftPool.split(totalMinor, friends.map { it.replace(Regex("[,;=]"), " ").trim() }, includeMe)
        require(shares.isNotEmpty()) { "Add at least one friend and an amount" }
        val categories = db.categoryDao().getAll().filter { it.type == CategoryType.EXPENSE && !it.isArchived }
        val category = categories.firstOrNull { it.name.equals("Gifts", ignoreCase = true) }
            ?: categories.firstOrNull { it.name.equals("Friends", ignoreCase = true) }
        return repository.saveTransaction(
            accountId = accountId, categoryId = category?.id, type = TransactionType.EXPENSE, amountMinor = totalMinor,
            currency = currency, dateEpochDay = Dates.today(), description = GiftPool.note(name),
            tripSplitWith = shares.keys.joinToString(","), tripOwedMinor = shares.values.sum(),
            tripSplitShares = TripSplitCodec.encodeShares(shares),
        )
    }

    fun deleteRecurringIou(id: Long) {
        settings.putString(KeyValueIouStorage.KEY, RecurringIous.encode(recurringIous().filterNot { it.id == id }))
    }

    // Trips

    @Throws(Exception::class)
    suspend fun saveTrip(id: Long, name: String, previousName: String, startEpochDay: Long?, endEpochDay: Long?, notes: String, membersCsv: String, budgetMinor: Long?) {
        require(name.isNotBlank()) { "Give the trip a name" }
        val existing = id.idOrNull()?.let { tid -> db.tripDao().getAll().firstOrNull { it.id == tid } }
        repository.upsertTrip(
            (existing ?: TripEntity(name = name.trim())).copy(
                name = name.trim(), startDateEpochDay = startEpochDay, endDateEpochDay = endEpochDay,
                notes = notes.trim(), membersCsv = membersCsv, budgetMinor = budgetMinor,
            ),
            previousName.orNull(),
        )
    }

    @Throws(Exception::class)
    suspend fun deleteTrip(id: Long) {
        val trip = db.tripDao().getAll().firstOrNull { it.id == id } ?: return
        repository.deleteTrip(trip)
    }

    @Throws(Exception::class)
    suspend fun addTripSavings(tripId: Long, deltaMinor: Long) = repository.addTripSavings(tripId, deltaMinor)

    @Throws(Exception::class)
    suspend fun setTripSavingsGoal(tripId: Long, goalMinor: Long?, savedMinor: Long, byEpochDay: Long?) =
        repository.setTripSavingsGoal(tripId, goalMinor, savedMinor, byEpochDay)

    /** The trip as a .justtrip file's text, or null when there is no such trip. */
    @Throws(Exception::class)
    suspend fun exportTrip(tripName: String, senderName: String): String? =
        repository.exportTripShare(tripName, senderName)?.let { TripShare.encode(it) }

    /** What importing a shared trip file would do. Null when the text is not a trip file. */
    @Throws(Exception::class)
    suspend fun planTripImport(fileText: String, me: String): TripImportPlan? {
        val file = TripShare.decodeOrNull(fileText) ?: return null
        return TripImportPlan(file.trip.name, file.senderName, TripShare.receiverChoices(file), repository.planTripImport(file, me))
    }

    @Throws(Exception::class)
    suspend fun importTrip(fileText: String, me: String, keys: List<Long>): Int {
        val file = TripShare.decodeOrNull(fileText) ?: error("This is not a just.track trip file")
        return repository.importTripShare(file, me, keys.toSet())
    }

    // Wishlist, investments and saved notes

    @Throws(Exception::class)
    suspend fun saveWish(id: Long, title: String, storeName: String, url: String, priceMinor: Long, currency: String, status: WishlistStatus, coolDownDays: Int, createdAtEpochDay: Long, notes: String) {
        require(title.isNotBlank()) { "Give the item a name" }
        val resolved = if (status == WishlistStatus.WAITING) null else todayLocal().toEpochDay()
        val old = id.idOrNull()?.let { wid -> db.wishlistDao().getAll().firstOrNull { it.id == wid } }
        repository.upsertWishlistItem(
            WishlistItemEntity(
                id = id, title = title.trim(), storeName = storeName.trim(), url = url.trim(), priceMinor = priceMinor,
                currency = currency, status = status, coolDownDays = coolDownDays, createdAtEpochDay = createdAtEpochDay,
                resolvedAtEpochDay = if (old?.status == status) old.resolvedAtEpochDay else resolved, notes = notes.trim(),
            ),
        )
    }

    @Throws(Exception::class)
    suspend fun deleteWish(id: Long) = repository.deleteWishlistItem(id)

    @Throws(Exception::class)
    suspend fun saveInvestment(id: Long, name: String, kind: InvestmentKind, investedMinor: Long, currentValueMinor: Long, currency: String, dateEpochDay: Long, notes: String) {
        require(name.isNotBlank()) { "Give the investment a name" }
        repository.upsertInvestment(
            InvestmentEntity(
                id = id, name = name.trim(), kind = kind, investedMinor = investedMinor, currentValueMinor = currentValueMinor,
                currency = currency, dateEpochDay = dateEpochDay, notes = notes.trim(),
            ),
        )
    }

    @Throws(Exception::class)
    suspend fun deleteInvestment(id: Long) = repository.deleteInvestment(id)

    @Throws(Exception::class)
    suspend fun pinSavedNote(title: String, pinned: Boolean): Boolean = repository.setSavedItemPinned(title, pinned)

    @Throws(Exception::class)
    suspend fun deleteSavedNote(id: Long) = repository.deleteSavedItemPreset(id)

    // Budgets

    fun monthlyBudgets(): CategoryBudgets = CategoryBudgets(CategoryBudgetCodec.decode(settings.getString(BUDGETS_KEY)))

    /** Sets a category's monthly budget; 0 removes it. */
    fun setMonthlyBudget(categoryId: Long, amountMinor: Long) {
        val next = monthlyBudgets().byCategory.toMutableMap()
        if (amountMinor > 0L) next[categoryId] = amountMinor else next.remove(categoryId)
        settings.putString(BUDGETS_KEY, CategoryBudgetCodec.encode(next))
    }

    // Backups

    /** The whole ledger as the Android app's backup file; encrypted when [password] is not empty. */
    @Throws(Exception::class)
    suspend fun exportBackup(password: String): String {
        val plain = repository.exportJsonBackup()
        return if (password.isEmpty()) plain else withContext(Dispatchers.Default) { BackupCrypto.encrypt(plain, password) }
    }

    fun isEncryptedBackup(text: String): Boolean = BackupCrypto.isEncrypted(text)

    /** Replaces everything on this phone with the backup. Returns how many entries came back. */
    @Throws(Exception::class)
    suspend fun restoreBackup(text: String, password: String): Int {
        val plain = if (BackupCrypto.isEncrypted(text)) withContext(Dispatchers.Default) { BackupCrypto.decrypt(text, password) } else text
        // Categories get new ids, so budgets are carried over by name.
        val budgets = monthlyBudgets().byCategory
        val names = db.categoryDao().getAll().associate { it.id to it.name.lowercase() }
        val count = repository.restoreJsonBackup(plain)
        val restored = db.categoryDao().getAll().filter { it.type == CategoryType.EXPENSE }.associate { it.name.lowercase() to it.id }
        val carried = budgets.mapNotNull { (id, amount) -> restored[names[id]]?.let { it to amount } }.toMap()
        settings.putString(BUDGETS_KEY, CategoryBudgetCodec.encode(carried))
        return count
    }

    @Throws(Exception::class)
    suspend fun exportCsv(): String = repository.exportMonefyCsv()

    private companion object {
        const val BUDGETS_KEY = "category_budgets"
    }
}

/** [choices] are the people in the trip who could be you. */
data class TripImportPlan(val tripName: String, val senderName: String, val choices: List<String>, val items: List<ImportItem>)
