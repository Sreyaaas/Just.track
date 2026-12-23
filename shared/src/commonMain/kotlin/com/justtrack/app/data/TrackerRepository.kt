package com.justtrack.app.data

import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.BillState
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.PresetCatalog
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RefundEntity
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CardMoveEntity
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceVisitEntity
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.data.local.CardMoveKind
import com.justtrack.app.data.local.SavedItemPresetEntity
import com.justtrack.app.data.local.SettledTxState
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.TripPaymentEntity
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.inTransaction
import com.justtrack.app.data.local.nowMillis
import com.justtrack.app.data.transfer.JsonBackupManager
import com.justtrack.app.domain.NoteKinds
import com.justtrack.app.domain.BillingCycleHelper
import com.justtrack.app.domain.ImportItem
import com.justtrack.app.domain.ImportStatus
import com.justtrack.app.domain.ItemPresetMatcher
import com.justtrack.app.domain.PeriodWindow
import com.justtrack.app.domain.RecurringIou
import com.justtrack.app.domain.RecurringIous
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.domain.TripShare
import com.justtrack.app.domain.TripShareFile
import com.justtrack.app.domain.isoText
import com.justtrack.app.domain.toEpochDay
import com.justtrack.app.domain.todayLocal
import com.justtrack.app.domain.yearMonthOf
import kotlin.concurrent.Volatile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate

/** Where the monthly settle-up rules are kept: SharedPreferences on Android, UserDefaults on iPhone. */
interface RecurringIouStorage {
    fun load(): List<RecurringIou>

    fun save(rules: List<RecurringIou>)
}

private val recurringIouMutex = Mutex()
private val tripExtrasMutex = Mutex()

/** Counts up whenever trip extras are saved, for every repository in the app. */
private val tripExtrasChanges = MutableStateFlow(0)

/** The only class that writes to the database, on both Android and iPhone. */
class TrackerRepository(
    val db: JustTrackDatabase,
    private val recurringIouStorage: RecurringIouStorage,
    private val tripExtrasStorage: TripExtrasStorage = TripExtrasStorage.InMemory(),
    /** Runs after a backup has replaced everything, to set its reminders again. */
    private val onRestored: suspend () -> Unit = {},
    /** Guess categories with the built-in note model. */
    private val noteModel: Boolean = false,
) {
    private val accountDao = db.accountDao()
    private val categoryDao = db.categoryDao()
    private val transactionDao = db.transactionDao()
    private val investmentDao = db.investmentDao()
    private val tripDao = db.tripDao()
    private val tripPaymentDao = db.tripPaymentDao()
    private val wishlistDao = db.wishlistDao()
    private val savedChatDao = db.savedChatDao()
    private val savedItemPresetDao = db.savedItemPresetDao()
    private val recurringBillDao = db.recurringBillDao()
    private val refundDao = db.refundDao()
    private val cardDao = db.cardDao()
    private val placeDao = db.placeDao()
    private val watchDao = db.watchDao()
    private val sideJobDao = db.sideJobDao()
    private val seedMutex = Mutex()
    @Volatile
    private var seeded = false

    var onDataChanged: (suspend () -> Unit)? = null

    suspend fun ensureSeeded() {
        if (seeded) return
        seedMutex.withLock {
            if (seeded) return
            db.inTransaction {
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

    /**
     * Counts entries up to today, and moves on at midnight: with the day fixed when the screen
     * opened, a card bill paid after midnight stayed out of what's owed until the app restarted.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeAccountBalances(): Flow<List<AccountBalanceRow>> =
        kotlinx.coroutines.flow.flow {
            while (true) {
                emit(todayLocal().toEpochDay())
                kotlinx.coroutines.delay(30_000)
            }
        }.distinctUntilChanged().flatMapLatest { day -> accountDao.observeAccountBalances(day) }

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
        ).also { id -> if (theyOweMe) useHeldMoney(id) }
    }

    /** Adds any monthly settle-up entries that have come due. Returns how many were added. */
    suspend fun applyRecurringIous(today: LocalDate = todayLocal()): Int = recurringIouMutex.withLock {
        val rules = recurringIouStorage.load()
        var added = 0
        val updated = rules.map { rule ->
            val due = RecurringIous.dueDates(rule, today)
            if (due.isEmpty()) return@map rule
            due.forEach { date ->
                addFriendEntry(rule.friend, rule.amountMinor, rule.currency, rule.theyOweMe, rule.note, date.toEpochDay())
                added++
            }
            rule.copy(lastAddedMonth = yearMonthOf(due.last()).isoText())
        }
        if (added > 0) {
            // Re-read so a rule added or stopped meanwhile isn't lost.
            val progress = updated.associate { it.id to it.lastAddedMonth }
            val current = recurringIouStorage.load()
            recurringIouStorage.save(
                current.map { rule -> progress[rule.id]?.let { rule.copy(lastAddedMonth = it) } ?: rule },
            )
        }
        added
    }

    fun observeInvestments(): Flow<List<InvestmentEntity>> = investmentDao.observeAll()

    fun observeInvestmentMoves() = investmentDao.observeMoves()

    fun observeTrips(): Flow<List<TripEntity>> = tripDao.observeAll()

    fun observeTripPayments(): Flow<List<TripPaymentEntity>> = tripPaymentDao.observeAll()

    fun observeTripExtras(): Flow<TripExtras> = tripExtrasChanges.map { tripExtrasStorage.load() }

    suspend fun updateTripExtras(change: (TripExtras) -> TripExtras) = tripExtrasMutex.withLock {
        val now = tripExtrasStorage.load()
        val next = change(now)
        if (next != now) {
            tripExtrasStorage.save(next)
            tripExtrasChanges.value++
        }
    }

    fun observeWishlist(): Flow<List<WishlistItemEntity>> = wishlistDao.observeAll()

    fun observeSavedChats(): Flow<List<SavedChatEntity>> = savedChatDao.observeAll()

    /** [onSaved] gets the chat with its id before the widgets are refreshed, which can take a while. */
    suspend fun saveChat(chat: SavedChatEntity, onSaved: (SavedChatEntity) -> Unit = {}): Long {
        val written = savedChatDao.upsert(chat)
        val id = if (chat.id != 0L) chat.id else written
        onSaved(chat.copy(id = id))
        notifyChanged()
        return id
    }

    suspend fun markChatOpened(id: Long) {
        savedChatDao.markOpened(id, nowMillis())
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
        return TripShare.export(
            senderName, trip, transactionDao.getForTripOrdered(trip.name), categoryNamer(),
            tripPaymentDao.getForTrip(trip.name), tripExtrasStorage.load(),
        )
    }

    /** The trip on this phone that [file] is about: the one with its name, or the one its expenses are in if you renamed it. */
    private suspend fun tripFor(file: TripShareFile): TripEntity? {
        val keys = file.expenses.map { it.key }.toSet()
        val holding = transactionDao.getAll().filter { it.createdAtMillis in keys }.mapNotNull { it.tripTag?.trim()?.lowercase() }
        val named = tripDao.findByNameIgnoreCase(file.trip.name)
        if (named != null && (holding.isEmpty() || named.name.lowercase() in holding)) return named
        val name = holding.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: return named
        return tripDao.findByNameIgnoreCase(name) ?: named
    }

    private suspend fun planFor(file: TripShareFile, me: String, trip: TripEntity?): List<ImportItem> {
        val name = trip?.name ?: file.trip.name
        return TripShare.plan(
            file, me, transactionDao.getForTripOrdered(name), categoryNamer(), trip ?: TripEntity(name = name, createdAtMillis = 0L),
            tripPaymentDao.getForTrip(name), tripExtrasStorage.load(),
        )
    }

    /**
     * Takes out second copies of trip bills. Before 2.0, deleting a trip and receiving it again left the first copies
     * outside the trip, where they counted twice and looked like money still owed. Only a bill a friend paid that is the
     * same in every way as one in a trip, down to when it was made, is a copy. Gives back how many went.
     */
    suspend fun removeTripDoubles(): Int {
        fun same(tx: TransactionEntity) = listOf(
            tx.createdAtMillis, tx.type, tx.amountMinor, tx.currency, tx.dateEpochDay, tx.description.trim(), tx.tripPaidBy?.trim()?.lowercase(),
            tx.tripOwedMinor, tx.tripSettledMinor, com.justtrack.app.domain.TripSplitCodec.decodeShares(tx.tripSplitShares),
        )
        var gone = 0
        db.inTransaction {
            val bills = transactionDao.getAll().filter { it.type == TransactionType.EXPENSE && !it.tripPaidBy.isNullOrBlank() }
            val onTrips = bills.filter { !it.tripTag.isNullOrBlank() }.map(::same).toSet()
            bills.filter { it.tripTag.isNullOrBlank() && same(it) in onTrips }.forEach { transactionDao.deleteById(it.id); gone++ }
        }
        if (gone > 0) notifyChanged()
        return gone
    }

    suspend fun tripIdFor(file: TripShareFile): Long? = tripFor(file)?.id

    internal suspend fun tripOnThisPhone(file: TripShareFile): TripEntity? = tripFor(file)

    internal fun tripExtrasNow(): TripExtras = tripExtrasStorage.load()

    internal suspend fun refreshAfterSync() = notifyChanged()

    /** A trip here with the same name whose bills are all different: maybe the same trip logged twice, maybe another one. */
    suspend fun sameNameOtherTrip(file: TripShareFile): String? {
        val trip = tripFor(file) ?: return null
        val here = transactionDao.getForTripOrdered(trip.name).filter { it.type == TransactionType.EXPENSE }.map { it.createdAtMillis }.toSet()
        val known = here + tripExtrasStorage.load().deletedExpensesIn(trip.name).keys
        val theirs = file.expenses.map { it.key } + file.deletedExpenses.map { it.key }
        return trip.name.takeIf { here.isNotEmpty() && file.expenses.isNotEmpty() && theirs.none { it in known } }
    }

    /** The trip is here, but whoever sent it isn't in it: most likely their name is spelled another way. */
    suspend fun unknownSender(file: TripShareFile): Boolean {
        val trip = tripFor(file) ?: return false
        val people = TripShare.members(trip.membersCsv)
        return people.isNotEmpty() && people.none { it.equals(file.senderName.trim(), ignoreCase = true) }
    }

    suspend fun planTripImport(file: TripShareFile, me: String): List<ImportItem> = planFor(file, me, tripFor(file))

    /**
     * Makes the chosen changes from a shared trip, all in one transaction. Expenses you paid go to
     * the account you used most for this trip (or your first account); expenses someone else paid
     * don't touch any balance.
     */
    suspend fun importTripShare(file: TripShareFile, me: String, keys: Set<Long>): Int {
        ensureSeeded()
        var count = 0
        var extras = { before: TripExtras -> before }
        db.inTransaction {
            val existingTrip = tripFor(file)
            val tripName = existingTrip?.name ?: file.trip.name.trim()
            val chosen = planFor(file, me, existingTrip).filter { it.expense.key in keys && it.selectable }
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
            val accountId = local.filter { it.tripPaidBy == null }.groupingBy { it.accountId }.eachCount()
                .maxByOrNull { it.value }?.key
                ?: accountDao.getAll().minByOrNull { it.sortOrder }?.id
                ?: return@inTransaction
            val excludeFromBudget = local.any { it.excludeFromBudget }
            val categoryId = categoryFinder()
            val deletedAt = file.deletedExpenses.associate { it.key to it.atMillis }
            val paymentDeletedAt = file.deletedPayments.associate { it.key to it.atMillis }
            fun remember(change: (TripExtras) -> TripExtras) {
                val before = extras
                extras = { change(before(it)) }
            }

            val wanted = chosen.map { it.expense.key }.toSet()
            val loose = transactionDao.getAll().filter { it.createdAtMillis in wanted && it.tripTag.isNullOrBlank() && it.type == TransactionType.EXPENSE }.associateBy { it.createdAtMillis }
            chosen.forEach { item ->
                val exp = item.expense
                val payment = item.payment
                if (payment != null) {
                    if (item.status == ImportStatus.DELETED) {
                        tripPaymentDao.deleteById(item.localId ?: return@forEach)
                        remember { it.paymentDeleted(tripName, payment.key, paymentDeletedAt[payment.key]?.coerceAtMost(nowMillis()) ?: nowMillis()) }
                    } else {
                        val row = TripPaymentEntity(
                            id = item.localId ?: 0L,
                            tripName = tripName,
                            fromName = payment.from.trim().takeUnless { it.equals(me.trim(), ignoreCase = true) }.orEmpty(),
                            toName = payment.to.trim().takeUnless { it.equals(me.trim(), ignoreCase = true) }.orEmpty(),
                            amountMinor = payment.amountMinor,
                            currency = payment.currency,
                            dateEpochDay = payment.dateEpochDay,
                            createdAtMillis = payment.key,
                            note = payment.note,
                        )
                        if (item.localId != null) tripPaymentDao.update(row) else tripPaymentDao.insert(row)
                        remember { it.paymentSaved(tripName, payment.key) }
                    }
                    count++
                    return@forEach
                }
                if (item.status == ImportStatus.DELETED) {
                    transactionDao.deleteById(item.localId ?: return@forEach)
                    remember { it.expenseDeleted(tripName, exp.key, deletedAt[exp.key]?.coerceAtMost(nowMillis()) ?: nowMillis()) }
                    count++
                    return@forEach
                }
                // The same bill can be on this phone outside the trip, when it was taken off it. It goes back in, never in twice.
                val row = item.localId?.let { transactionDao.findById(it) } ?: loose[exp.key]?.copy(tripTag = tripName)
                val split = TripShare.splitFor(exp, item.was, row, me) ?: return@forEach
                val entity = (row ?: TransactionEntity(
                    accountId = accountId,
                    type = TransactionType.EXPENSE,
                    amountMinor = split.amountMinor,
                    currency = exp.currency,
                    dateEpochDay = exp.dateEpochDay,
                    createdAtMillis = exp.key,
                    tripTag = tripName,
                    excludeFromBudget = excludeFromBudget,
                )).copy(
                    categoryId = categoryId(exp.category) ?: row?.categoryId,
                    amountMinor = split.amountMinor,
                    dateEpochDay = exp.dateEpochDay,
                    description = exp.note.trim(),
                    tripSplitWith = split.tripSplitWith,
                    tripOwedMinor = split.tripOwedMinor,
                    tripSplitShares = split.tripSplitShares,
                    tripPaidBy = split.tripPaidBy,
                )
                if (row != null) transactionDao.update(entity) else transactionDao.insert(entity)
                remember { it.expenseSaved(tripName, exp.key, exp.editedAtMillis?.coerceAtMost(nowMillis()) ?: nowMillis().takeIf { row != null }) }
                exp.cash?.let { cash -> remember { it.withCashBill(tripName, exp.key, cash) } }
                count++
            }
        }
        updateTripExtras(extras)
        // Their cover, unless this phone already picked its own.
        file.trip.cover?.let { cover ->
            val name = tripFor(file)?.name ?: file.trip.name
            updateTripExtras { if (it.coverOf(name) == null) it.withCover(name, cover) else it }
        }
        notifyChanged()
        return count
    }

    /** Finds the category meant by a name: the same one, or one meaning the same ("Stay" for "Accommodation"); else it's added, so nothing lands uncategorised. */
    private suspend fun categoryFinder(): suspend (String?) -> Long? {
        val categories = categoryDao.getAll().filter { it.type == CategoryType.EXPENSE && !it.isArchived }.toMutableList()
        return find@{ name ->
            val n = name?.trim()?.takeIf { it.isNotEmpty() } ?: return@find null
            com.justtrack.app.domain.CategoryMatch.match(n, categories.map { it.name })?.let { m -> return@find categories.first { it.name == m }.id }
            val made = CategoryEntity(
                name = n, type = CategoryType.EXPENSE,
                iconKey = com.justtrack.app.data.local.PresetCatalog.guessIconKey(n, CategoryType.EXPENSE),
                colorHex = com.justtrack.app.data.local.PresetCatalog.colorForName(n), isCustom = true,
                sortOrder = (categories.maxOfOrNull { it.sortOrder } ?: 0) + 1,
            )
            val id = categoryDao.insert(made)
            categories += made.copy(id = id)
            id
        }
    }

    /** What [saveTripBills] made, to take it back. */
    class SavedBills(val tripName: String, val entryIds: List<Long>, val paymentKeys: List<Long>, internal val entryKeys: List<Long>, internal val before: List<TransactionEntity>) {
        val isEmpty: Boolean get() = entryIds.isEmpty() && paymentKeys.isEmpty() && before.isEmpty()
    }

    /**
     * Saves bills whoever paid them, and money handed over, all or nothing. A bill several people paid is one entry
     * for each of them. Every entry gets its own creation time, which is what other phones know it by.
     */
    suspend fun saveTripBills(
        tripName: String,
        bills: List<com.justtrack.app.domain.TripBills.Bill>,
        gave: List<com.justtrack.app.domain.TripBills.Gave>,
        newPeople: List<String> = emptyList(),
        accountId: Long? = null,
    ): SavedBills {
        ensureSeeded()
        val ids = mutableListOf<Long>()
        val entryKeys = mutableListOf<Long>()
        val keys = mutableListOf<Long>()
        val before = linkedMapOf<Long, TransactionEntity>()
        db.inTransaction {
            val trip = tripDao.findByNameIgnoreCase(tripName) ?: TripEntity(name = tripName.trim()).let { it.copy(id = tripDao.insert(it)) }
            val people = (TripShare.members(trip.membersCsv) + newPeople.map { it.trim() }.filter { it.isNotEmpty() }).distinctBy { it.lowercase() }.joinToString(",")
            if (people != trip.membersCsv) tripDao.update(trip.copy(membersCsv = people))
            val local = transactionDao.getForTripOrdered(trip.name)
            val account = accountId ?: local.filter { it.tripPaidBy == null }.groupingBy { it.accountId }.eachCount().maxByOrNull { it.value }?.key
                ?: accountDao.getAll().minByOrNull { it.sortOrder }?.id ?: return@inTransaction
            val outside = local.any { it.excludeFromBudget }
            val categoryId = categoryFinder()
            var key = maxOf(nowMillis(), (transactionDao.getAll().maxOfOrNull { it.createdAtMillis }?.takeIf { it < nowMillis() + 60_000L } ?: 0L) + 1L)
            bills.filter { it.isComplete }.forEach { bill ->
                com.justtrack.app.domain.TripBills.perPayer(bill).forEach { (payer, shares) ->
                    val split = TripShare.toLocal(com.justtrack.app.domain.SharedExpense(key, bill.dateEpochDay, bill.paid.getValue(payer), bill.currency, paidBy = payer, shares = shares), com.justtrack.app.domain.TripBills.ME)
                    entryKeys += key
                    ids += transactionDao.insert(
                        TransactionEntity(
                            accountId = account, categoryId = categoryId(bill.category), type = TransactionType.EXPENSE, amountMinor = split.amountMinor,
                            currency = bill.currency, dateEpochDay = bill.dateEpochDay, createdAtMillis = key++, description = bill.note.trim(), tripTag = trip.name,
                            excludeFromBudget = outside, tripSplitWith = split.tripSplitWith, tripOwedMinor = split.tripOwedMinor,
                            tripSplitShares = split.tripSplitShares, tripPaidBy = split.tripPaidBy,
                        ),
                    )
                }
            }
            gave.filter { it.amountMinor > 0L && (com.justtrack.app.domain.TripCash.isCash(it.note) || !it.from.trim().equals(it.to.trim(), ignoreCase = true)) }.forEach { g ->
                val done = payOnTrip(trip.name, g.from, g.to, g.amountMinor, g.currency, g.dateEpochDay, g.note)
                done.paymentKey?.let { keys += it }
                done.preSettlementSnapshots.forEach { if (it.id !in before) before[it.id] = it }
            }
        }
        notifyChanged()
        return SavedBills(tripName, ids, keys, entryKeys, before.values.filter { it.id !in ids })
    }

    suspend fun removeTripBills(saved: SavedBills) {
        db.inTransaction {
            saved.entryIds.forEach { transactionDao.deleteById(it) }
            saved.paymentKeys.forEach { key -> tripPaymentDao.findByKey(key)?.let { tripPaymentDao.deleteById(it.id) } }
            saved.before.forEach { transactionDao.update(it) }
        }
        // In case the trip was sent on in between, the next update says they're gone.
        val now = nowMillis()
        updateTripExtras { extras ->
            val less = saved.entryKeys.fold(extras) { e, key -> e.expenseDeleted(saved.tripName, key, now) }
            saved.paymentKeys.fold(less) { e, key -> e.paymentDeleted(saved.tripName, key, now) }
        }
        notifyChanged()
    }

    /**
     * Calls someone something else on one trip, everywhere on it. When [to] is already on the trip the two become
     * one person: for "Rayan K" from a friend's phone who is your "Rayan". Totals never change.
     */
    suspend fun renameTripMember(tripName: String, from: String, to: String) {
        val old = from.trim()
        val new = to.trim()
        if (old.isEmpty() || new.isEmpty()) return
        val changed = mutableListOf<Long>()
        val gone = mutableListOf<Long>()
        db.inTransaction {
            val trip = tripDao.findByNameIgnoreCase(tripName) ?: return@inTransaction
            tripDao.update(trip.copy(membersCsv = com.justtrack.app.domain.TripBills.renamedCsv(trip.membersCsv, old, new).orEmpty()))
            transactionDao.getForTripOrdered(trip.name).forEach { tx ->
                // Everyone's part is written down first, or an equal split between fewer names would come out different.
                val shares = if (tx.type == TransactionType.EXPENSE && tx.tripPaidBy.isNullOrBlank()) {
                    com.justtrack.app.domain.TripSplitCodec.encodeShares(
                        com.justtrack.app.domain.TripSettlementEngine.initialMemberShares(tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, null),
                    ) ?: tx.tripSplitShares
                } else tx.tripSplitShares
                val named = tx.copy(
                    tripPaidBy = if (tx.tripPaidBy?.trim().equals(old, ignoreCase = true)) new else tx.tripPaidBy,
                    tripSplitWith = com.justtrack.app.domain.TripBills.renamedCsv(tx.tripSplitWith, old, new),
                    tripSplitShares = com.justtrack.app.domain.TripBills.renamedShares(shares, old, new),
                    tripSettledShares = com.justtrack.app.domain.TripBills.renamedShares(tx.tripSettledShares, old, new),
                )
                if (named.tripPaidBy == tx.tripPaidBy && named.tripSplitWith == tx.tripSplitWith && named.tripSettledShares == tx.tripSettledShares) return@forEach
                transactionDao.update(named)
                if (tx.type == TransactionType.EXPENSE) changed += tx.createdAtMillis
            }
            tripPaymentDao.getForTrip(trip.name).forEach { p ->
                val next = p.copy(
                    fromName = if (p.fromName.trim().equals(old, ignoreCase = true)) new else p.fromName,
                    toName = if (p.toName.trim().equals(old, ignoreCase = true)) new else p.toName,
                )
                // Money someone gave themself, once two names turn out to be one person.
                if (next.fromName.equals(next.toName, ignoreCase = true) && !com.justtrack.app.domain.TripCash.isCash(p.note)) { tripPaymentDao.deleteById(p.id); gone += p.createdAtMillis } else if (next != p) tripPaymentDao.update(next)
            }
        }
        val now = nowMillis()
        updateTripExtras { before ->
            var next = before
            changed.forEach { next = next.expenseSaved(tripName, it, now) }
            gone.forEach { next = next.paymentDeleted(tripName, it, now) }
            if (next.hasLeft(tripName, old)) next.withLeft(tripName, old, false).withLeft(tripName, new, true) else next
        }
        notifyChanged()
    }

    suspend fun upsertTrip(trip: TripEntity, previousName: String? = null) {
        ensureSeeded()
        val cleanedName = trip.name.trim()
        if (cleanedName.isEmpty()) return
        db.inTransaction {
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
                    db.todoDao().renameTrip(previousName, cleanedName)
                    tripPaymentDao.renameTrip(previousName, cleanedName)
                }
            }
        }
        if (trip.id != 0L && previousName != null) updateTripExtras { it.renamed(previousName, cleanedName) }
        notifyChanged()
    }

    suspend fun deleteTrip(trip: TripEntity) {
        db.inTransaction {
            transactionDao.clearTripTag(trip.name)
            tripPaymentDao.deleteForTrip(trip.name)
            tripDao.deleteById(trip.id)
        }
        updateTripExtras { it.without(trip.name) }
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
        var moved = emptyList<TransactionEntity>()
        db.inTransaction {
            if (tripDao.findByNameIgnoreCase(cleaned) == null) {
                tripDao.insert(TripEntity(name = cleaned))
            }
            moved = transactionIds.mapNotNull { transactionDao.findById(it) }
            transactionDao.assignTripToTransactions(transactionIds, cleaned, excludeFromBudget)
        }
        moved.forEach { rememberTripEdit(it, it.copy(tripTag = cleaned)) }
        notifyChanged()
    }

    suspend fun upsertInvestment(item: InvestmentEntity) {
        investmentDao.upsert(item.copy(updatedAtMillis = nowMillis()))
    }

    suspend fun deleteInvestment(id: Long) {
        db.inTransaction {
            investmentDao.deleteMovesOf(id)
            investmentDao.deleteById(id)
        }
        notifyChanged()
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
        val now = nowMillis()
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

    /** Deletes a bill. Its logged payments go too when [removePayments], or else stay as plain expenses. */
    suspend fun deleteRecurringBill(id: Long, removePayments: Boolean = false) {
        db.inTransaction {
            if (removePayments) recurringBillDao.deletePayments(id) else recurringBillDao.forgetPayments(id)
            recurringBillDao.deleteById(id)
        }
        notifyChanged()
    }

    fun observeBillPayments(): Flow<List<TransactionEntity>> = recurringBillDao.observePayments()

    suspend fun linkBillPayment(transactionId: Long, billId: Long?) = recurringBillDao.linkPayment(transactionId, billId)

    /**
     * Adds a bill already paid on [paidOnEpochDay]: logs that payment as an expense linked to it and
     * sets the bill due one cycle later. Returns the bill's id.
     */
    suspend fun addPaidRecurringBill(bill: RecurringBillEntity, paidOnEpochDay: Long): Long {
        val anchor = BillingCycleHelper.anchorForNewDueDate(bill.billingCycle, paidOnEpochDay)
        val nextDue = bill.validityDays?.takeIf { it > 0 }?.let { paidOnEpochDay + it }
            ?: BillingCycleHelper.advanceDueDate(paidOnEpochDay, bill.billingCycle, anchor)
        val billId = recurringBillDao.upsert(
            bill.copy(nextDueEpochDay = nextDue, anchorDayOfMonth = anchor, lastPaidEpochDay = paidOnEpochDay, isTrial = false),
        )
        val txId = saveTransaction(
            existingId = null, accountId = bill.accountId, categoryId = bill.categoryId, type = TransactionType.EXPENSE,
            transferAccountId = null, amountMinor = bill.amountMinor, currency = bill.currency,
            dateEpochDay = paidOnEpochDay, description = bill.name,
        )
        recurringBillDao.linkPayment(txId, billId)
        notifyChanged()
        return billId
    }

    /**
     * After a bill's payment is deleted: if it was the latest one, the bill goes back to unpaid for
     * that cycle, due again where it was before the payment moved it on.
     */
    private suspend fun unpayBill(payment: TransactionEntity) {
        val billId = payment.billId ?: return
        val bill = recurringBillDao.findById(billId) ?: return
        if (bill.lastPaidEpochDay != payment.dateEpochDay) return
        val earlier = recurringBillDao.paymentsOf(billId).firstOrNull { it.id != payment.id }
        recurringBillDao.upsert(
            bill.copy(
                // A recharge goes back by its validity, everything else by one cycle.
                nextDueEpochDay = BillingCycleHelper.cycleStart(bill),
                lastPaidEpochDay = earlier?.dateEpochDay,
            ),
        )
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
        db.inTransaction {
            val bill = recurringBillDao.findById(billId) ?: return@inTransaction
            val nextDue = if (markPaid) BillingCycleHelper.dueAfterPaying(bill, paidOnEpochDay) else BillingCycleHelper.advance(bill)
            val updated = bill.copy(
                nextDueEpochDay = nextDue,
                anchorDayOfMonth = BillingCycleHelper.anchorDayFor(bill),
                lastPaidEpochDay = if (markPaid) paidOnEpochDay else bill.lastPaidEpochDay,
                // Once it has charged, it isn't a trial any more.
                isTrial = bill.isTrial && !markPaid,
            )
            recurringBillDao.upsert(updated)
            result = BillState(bill.id, bill.nextDueEpochDay, bill.lastPaidEpochDay, bill.isTrial) to
                BillState(updated.id, updated.nextDueEpochDay, updated.lastPaidEpochDay, updated.isTrial)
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
        db.inTransaction {
            val bill = recurringBillDao.findById(before.billId)
            if (bill != null && bill.nextDueEpochDay == after.nextDueEpochDay && bill.lastPaidEpochDay == after.lastPaidEpochDay) {
                recurringBillDao.upsert(
                    bill.copy(nextDueEpochDay = before.nextDueEpochDay, lastPaidEpochDay = before.lastPaidEpochDay, isTrial = before.isTrial),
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

    fun observeRefunds(): Flow<List<RefundEntity>> = refundDao.observeAll()

    suspend fun upsertRefund(refund: RefundEntity): Long = refundDao.upsert(refund)

    suspend fun deleteRefund(id: Long) = refundDao.deleteById(id)

    /** False when it's gone or was already marked, so two taps can't log it twice. */
    suspend fun markRefundReceived(id: Long, onEpochDay: Long): Boolean {
        var marked = false
        db.inTransaction {
            val refund = refundDao.findById(id)?.takeIf { it.receivedEpochDay == null } ?: return@inTransaction
            refundDao.upsert(refund.copy(receivedEpochDay = onEpochDay))
            marked = true
        }
        return marked
    }

    /** Back to waiting, without the income entry that was logged for it. */
    suspend fun undoRefund(id: Long, loggedTransactionId: Long?): Boolean {
        var changed = false
        db.inTransaction {
            refundDao.findById(id)?.takeIf { it.receivedEpochDay != null }?.let {
                refundDao.upsert(it.copy(receivedEpochDay = null))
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
        db.inTransaction {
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
        db.inTransaction {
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

        // 2. The built-in model, mapped onto this user's categories.
        if (noteModel && type == TransactionType.EXPENSE) noteModelCategory(cleaned)?.let { return it }

        // Check longest token if multi-word note
        val tokens = cleaned.split(Regex("\\s+")).filter { it.length >= 3 }.sortedByDescending { it.length }
        for (token in tokens) {
            transactionDao.findBestCategoryIdForNote(type, token)?.let { return it }
        }

        // 2. Fallback keyword rules tailored to common items & user's custom categories
        val catType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        val categories = categoryDao.getAll().filter { it.type == catType && !it.isArchived }
        // Snacks first, used only when you have a Snacks category.
        val snackWords = listOf(
            "snack", "lays", "chips", "kurkure", "bingo", "murukku", "chocolate", "biscuit", "cookie",
            "chaat", "chat", "samosa", "pani puri", "dahi puri", "bhel", "vada pav", "vadapav", "pori", "bhajji",
            "puffs", "ice cream", "icecream", "kulfi", "softie", "mcflurry", "coke", "sprite", "fizz", "soda",
        )
        if (snackWords.any { saysWord(cleaned, it) }) {
            categories.firstOrNull { it.name.equals("Snacks", ignoreCase = true) }?.let { return it.id }
        }
        // "A|B" is B when there's no A: older installs started with other names.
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
            "egg" to "Eggs|Groceries|Food",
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
            "friend" to "Friends|Friends(recieve)",
            "book" to "Books|Ts.Books|Education",
            "college" to "College works|Education",
            "print" to "College works|Education",
            "football" to "Sports",
            "cricket" to "Sports",
            "gym" to "Sports",
            "haircut" to "Health",
            "doctor" to "Health",
            "med" to "Health",
            "medicine" to "Health",
            "medical" to "Health",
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
            .firstOrNull { (kw, _) -> saysWord(cleaned, kw) }
            ?.value
        if (matchedName != null) {
            matchedName.split('|').firstNotNullOfOrNull { name -> categories.firstOrNull { it.name.equals(name, ignoreCase = true) } }?.let { return it.id }
        }
        return categories.firstOrNull { cleaned.contains(it.name.lowercase()) }?.id
    }

    /** Whether [note] has [word] as a word: "tea" isn't in "steam". Longer ones may go on: "print" is in "printout". */
    private fun saysWord(note: String, word: String): Boolean {
        var at = note.indexOf(word)
        while (at >= 0) {
            val after = note.substring(at + word.length).takeWhile { it.isLetter() }
            if ((at == 0 || !note[at - 1].isLetter()) && (word.length > 4 || after.isEmpty() || after == "s")) return true
            at = note.indexOf(word, at + 1)
        }
        return false
    }

    private var learnedKinds: Map<String, Long>? = null
    private var learnedAt: kotlin.time.TimeMark? = null

    private suspend fun noteModelCategory(note: String): Long? {
        val guess = NoteKinds.guess(note)?.takeIf { it.confidence >= NoteKinds.SURE } ?: return null
        val fresh = learnedAt?.let { it.elapsedNow().inWholeSeconds < 60 } == true
        val learned = learnedKinds?.takeIf { fresh } ?: NoteKinds.learn(
            transactionDao.noteCategoryCounts(TransactionType.EXPENSE).map { Triple(it.note, it.categoryId, it.n) },
        ).also { learnedKinds = it; learnedAt = kotlin.time.TimeSource.Monotonic.markNow() }
        val categories = categoryDao.getAll().filter { it.type == CategoryType.EXPENSE && !it.isArchived }
        return NoteKinds.categoryFor(guess.kind, learned, categories.map { it.id to it.name })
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
        // Paybacks belong to a bill you paid, so they go when a friend becomes the payer.
        val becameFriends = existingRow != null && cleanedPaidBy != null && existingRow.tripPaidBy.isNullOrBlank()
        val effectiveSettledMinor = when {
            cleanedSplit == null && cleanedPaidBy == null -> 0L
            becameFriends -> 0L
            tripSettledMinor != null -> tripSettledMinor.coerceAtLeast(0L)
            else -> existingRow?.tripSettledMinor ?: 0L
        }
        val effectiveSettledShares = when {
            cleanedSplit == null || becameFriends -> null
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
                ?: nowMillis(),
            description = description.trim(),
            tripTag = cleanedTrip,
            excludeFromBudget = if (cleanedTrip != null) excludeFromBudget else false,
            tripSplitWith = cleanedSplit,
            tripOwedMinor = if (cleanedSplit != null || cleanedPaidBy != null) tripOwedMinor.coerceAtLeast(0L) else 0L,
            tripSplitShares = cleanedShares,
            tripPaidBy = cleanedPaidBy,
            tripSettledMinor = effectiveSettledMinor,
            tripSettledShares = effectiveSettledShares,
            cardId = existingRow?.cardId,
            jobId = existingRow?.jobId,
            billId = existingRow?.billId,
            via = existingRow?.via,
            paybackAccountId = existingRow?.paybackAccountId,
            boughtForTrip = existingRow?.boughtForTrip,
            fromStop = existingRow?.fromStop,
            toStop = existingRow?.toStop,
        )
        val savedId: Long
        if (existingId != null && existingId > 0L) {
            transactionDao.update(entity)
            savedId = existingId
            if (existingRow != null) rememberTripEdit(existingRow, entity)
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

    /** Notes what changed on a trip, so the next update sent to the others says so. */
    private suspend fun rememberTripEdit(before: TransactionEntity, after: TransactionEntity) {
        val key = before.createdAtMillis
        val now = nowMillis()
        val from = before.tripTag?.takeIf { before.type == TransactionType.EXPENSE }
        val to = after.tripTag?.takeIf { after.type == TransactionType.EXPENSE }
        val moved = !from.equals(to, ignoreCase = true)
        if (!moved && (to == null || TripShare.shared(before, "") == TripShare.shared(after, ""))) return
        updateTripExtras { extras ->
            val left = if (moved && from != null) extras.expenseDeleted(from, key, now) else extras
            if (to != null) left.expenseSaved(to, key, now) else left
        }
    }

    /**
     * Deletes an entry and hands back what puts it back exactly: the same entry, the bill it paid as it was,
     * and the trip's record of it, so a shared trip sees it again. Null when there was nothing to delete.
     */
    suspend fun deleteTransactionUndoable(id: Long): (suspend () -> Unit)? {
        val row = transactionDao.findById(id) ?: return null
        val bill = row.billId?.let { recurringBillDao.findById(it) }
        val topUp = topUpBehind(row)
        deleteTransaction(id)
        return {
            transactionDao.insert(row)
            if (topUp != null) cardDao.addMove(topUp)
            if (bill != null) recurringBillDao.upsert(bill)
            val trip = row.tripTag
            if (trip != null) {
                updateTripExtras { extras ->
                    if (row.type == TransactionType.EXPENSE) {
                        extras.expenseSaved(trip, row.createdAtMillis, null)
                    } else {
                        TripShare.paybackKeys(row).fold(extras) { e, key -> e.paymentSaved(trip, key) }
                    }
                }
            }
            notifyChanged()
        }
    }

    /** Deletes an investment with its history, and hands back what restores both. */
    suspend fun deleteInvestmentUndoable(id: Long): (suspend () -> Unit)? {
        val item = investmentDao.getAll().firstOrNull { it.id == id } ?: return null
        val moves = investmentDao.getMoves().filter { it.investmentId == id }
        deleteInvestment(id)
        return {
            db.inTransaction {
                investmentDao.upsert(item)
                moves.forEach { investmentDao.addMove(it) }
            }
            notifyChanged()
        }
    }

    /** The money a card got when [row] is the bank paying for its top-up. */
    private suspend fun topUpBehind(row: TransactionEntity): CardMoveEntity? {
        if (row.type != TransactionType.TRANSFER || row.cardId == null || row.transferAccountId != null) return null
        return cardDao.getMoves().filter {
            it.cardId == row.cardId && it.kind == CardMoveKind.TOP_UP && it.amountMinor == row.amountMinor && it.dateEpochDay == row.dateEpochDay
        }.minByOrNull { kotlin.math.abs(it.createdAtMillis - row.createdAtMillis) }
    }

    suspend fun deleteTransaction(id: Long) {
        val row = transactionDao.findById(id)
        // A top-up taken back comes off the card as well.
        row?.let { topUpBehind(it) }?.let { cardDao.deleteMove(it.id) }
        transactionDao.deleteById(id)
        if (row != null) unpayBill(row)
        val trip = row?.tripTag
        if (trip != null) {
            val now = nowMillis()
            updateTripExtras { extras ->
                if (row.type == TransactionType.EXPENSE) {
                    extras.expenseDeleted(trip, row.createdAtMillis, now)
                } else {
                    TripShare.paybackKeys(row).fold(extras) { e, key -> e.paymentDeleted(trip, key, now) }
                }
            }
        }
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
        db.inTransaction {
            transactionDao.reassignAccount(account.id, fallbackAccountId)
            transactionDao.reassignTransferAccount(account.id, fallbackAccountId)
            investmentDao.reassignAccount(account.id, fallbackAccountId)
            // Without its account a credit card has nowhere to keep what's owed.
            cardDao.getAll().filter { it.kind == CardKind.CREDIT && it.accountId == account.id }.forEach { deleteCard(it.id) }
            accountDao.delete(account)
        }
        notifyChanged()
    }

    data class TripSettlementOutcome(
        val appliedMinor: Long,
        val preSettlementSnapshots: List<TransactionEntity>,
        val postSettlementSnapshots: List<TransactionEntity> = emptyList(),
        /** The trip payment recorded for what no bill covered. */
        val paymentKey: Long? = null,
    )

    suspend fun settleTripMemberExpenseReduction(
        tripName: String,
        memberName: String,
        amountMinor: Long,
        targetTransactionId: Long? = null,
        currency: String? = null,
    ): TripSettlementOutcome {
        if (amountMinor <= 0L) return TripSettlementOutcome(0L, emptyList())
        var outcome = TripSettlementOutcome(0L, emptyList())
        db.inTransaction { outcome = settleOnBills(tripName, memberName, amountMinor, targetTransactionId, currency) }
        if (outcome.appliedMinor > 0L) {
            notifyChanged()
        }
        return outcome
    }

    /** Takes [amountMinor] off what [memberName] owes on the bills you paid. Call inside a transaction. */
    private suspend fun settleOnBills(
        tripName: String,
        memberName: String,
        amountMinor: Long,
        targetTransactionId: Long? = null,
        currency: String? = null,
    ): TripSettlementOutcome {
        // Rupees never come off a dollar bill: what's left over stays a payment, which is converted when it's counted.
        val bills = transactionDao.getForTripOrdered(tripName).filter {
            if (targetTransactionId != null) it.id == targetTransactionId else currency == null || it.currency.isBlank() || it.currency.equals(currency, ignoreCase = true)
        }
        val result = TripSettlementEngine.applySettlementAllocation(
            tripExpenses = bills,
            memberName = memberName,
            settleAmountMinor = amountMinor,
        )
        result.updatedTransactions.forEach { transactionDao.update(it) }
        val changed = result.updatedTransactions.map { it.id }
        return TripSettlementOutcome(
            appliedMinor = result.appliedMinor,
            preSettlementSnapshots = changed.mapNotNull { id -> bills.firstOrNull { it.id == id } },
            postSettlementSnapshots = result.updatedTransactions,
        )
    }

    /**
     * Records that one person on a trip paid another; an empty name is you. What a friend pays you
     * first comes off the bills you paid for them, and only what's left becomes a payment, so it is
     * never counted twice.
     */
    suspend fun recordTripPayment(
        tripName: String,
        from: String,
        to: String,
        amountMinor: Long,
        currency: String,
        dateEpochDay: Long = todayLocal().toEpochDay(),
        note: String = "",
    ): TripSettlementOutcome {
        if (amountMinor <= 0L || from.trim().equals(to.trim(), ignoreCase = true)) return TripSettlementOutcome(0L, emptyList())
        var outcome = TripSettlementOutcome(0L, emptyList())
        db.inTransaction { outcome = payOnTrip(tripName, from, to, amountMinor, currency, dateEpochDay, note) }
        notifyChanged()
        return outcome
    }

    /** Call inside a transaction. */
    private suspend fun payOnTrip(tripName: String, from: String, to: String, amountMinor: Long, currency: String, dateEpochDay: Long, note: String): TripSettlementOutcome {
        val payer = from.trim()
        val payee = to.trim()
        var outcome = TripSettlementOutcome(0L, emptyList())
        // Cash to carry isn't a payback: it stays whole, so what's left of it can be counted.
        if (payee.isEmpty() && !com.justtrack.app.domain.TripCash.isCash(note)) outcome = settleOnBills(tripName, payer, amountMinor, currency = currency)
        val rest = amountMinor - outcome.appliedMinor
        if (rest <= 0L) return outcome
        var key = nowMillis()
        while (tripPaymentDao.findByKey(key) != null) key++
        tripPaymentDao.insert(
            TripPaymentEntity(
                tripName = tripDao.findByNameIgnoreCase(tripName)?.name ?: tripName.trim(),
                fromName = payer,
                toName = payee,
                amountMinor = rest,
                currency = currency,
                dateEpochDay = dateEpochDay,
                createdAtMillis = key,
                note = note.trim(),
            ),
        )
        return outcome.copy(appliedMinor = amountMinor, paymentKey = key)
    }

    /** Says whether a bill came out of the trip's cash. Goes to the other phones with the next sync. */
    suspend fun setTripBillCash(tripName: String, key: Long, fromCash: Boolean) =
        updateTripExtras { it.withCashBill(tripName, key, fromCash).expenseSaved(tripName, key, nowMillis()) }

    suspend fun deleteTripPayment(key: Long): Boolean {
        val payment = tripPaymentDao.findByKey(key) ?: return false
        tripPaymentDao.deleteById(payment.id)
        updateTripExtras { it.paymentDeleted(payment.tripName, payment.createdAtMillis, nowMillis()) }
        notifyChanged()
        return true
    }

    /** Puts back everything [memberName] has paid back on the bills you paid for a trip. */
    suspend fun revertTripMemberSettlements(tripName: String, memberName: String): Boolean {
        var reverted = false
        db.inTransaction {
            transactionDao.getForTripOrdered(tripName).forEach { tx ->
                TripSettlementEngine.revertMemberSettlement(tx, memberName)?.let {
                    transactionDao.update(it)
                    reverted = true
                }
            }
        }
        if (reverted) notifyChanged()
        return reverted
    }

    suspend fun restoreTransactionSnapshots(snapshots: List<TransactionEntity>) {
        if (snapshots.isEmpty()) return
        db.inTransaction {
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
        db.inTransaction {
            val tx = transactionDao.getForTripOrdered(tripName).firstOrNull { it.id == transactionId }
                ?: return@inTransaction
            val updated = TripSettlementEngine.revertMemberSettlement(tx, memberName)
                ?: return@inTransaction
            transactionDao.update(updated)
            reverted = true
        }
        if (reverted) {
            notifyChanged()
        }
        return reverted
    }

    /**
     * Takes a refund off an expense; it can't go below nothing. The note says how much came back.
     * Returns what was taken off and its currency.
     */
    suspend fun refundExpense(expenseId: Long, amountMinor: Long): EntryChange? {
        val result = db.inTransaction {
            val tx = transactionDao.findById(expenseId) ?: return@inTransaction null
            val plan = com.justtrack.app.domain.HeldMoney.refund(tx, amountMinor) ?: return@inTransaction null
            val note = tx.description.trim().let { if (it.isEmpty()) it else "$it · " } +
                "refunded " + com.justtrack.app.domain.MoneyFormat.format(plan.appliedMinor, tx.currency)
            val updated = plan.tx.copy(description = note)
            transactionDao.update(updated)
            // What friends had paid you for it stays theirs, in the account their payback went to.
            val into = paybackAccountOf(tx)
            val what = tx.description.substringBefore(" · ").trim().ifEmpty { "an order" }
            val held = plan.held.map { (name, minor) ->
                transactionDao.insert(
                    com.justtrack.app.data.local.TransactionEntity(
                        accountId = into, categoryId = null, type = TransactionType.INCOME, amountMinor = minor, currency = tx.currency,
                        dateEpochDay = todayLocal().toEpochDay(), description = "$name's money: $what was refunded",
                        excludeFromBudget = true, tripSplitWith = name, via = com.justtrack.app.domain.HeldMoney.VIA,
                    ),
                )
            }
            EntryChange(plan.appliedMinor, listOf(SettledTxState.withNote(tx)), listOf(SettledTxState.withNote(updated)), held, tx.currency, plan.held)
        }
        if (result != null) notifyChanged()
        return result
    }

    /** Where friends' paybacks for [tx] land: the account picked, or for a credit card the first ordinary account. */
    private suspend fun paybackAccountOf(tx: com.justtrack.app.data.local.TransactionEntity): Long {
        tx.paybackAccountId?.let { return it }
        val credit = cardDao.getAll().filter { it.kind == com.justtrack.app.data.local.CardKind.CREDIT }.mapNotNull { it.accountId }.toSet()
        if (tx.accountId !in credit) return tx.accountId
        return accountDao.getAll().filter { it.id !in credit }.minWithOrNull(compareBy({ it.sortOrder }, { it.id }))?.id ?: tx.accountId
    }

    /**
     * Puts money you're holding for friends towards [txId], a bill you paid for them. Returns how much of whose was
     * used, and what to put back on undo; null when there was none to use.
     */
    suspend fun useHeldMoney(txId: Long): EntryChange? {
        val result = db.inTransaction {
            val tx = transactionDao.findById(txId) ?: return@inTransaction null
            if (tx.tripSplitWith.isNullOrBlank()) return@inTransaction null
            val held = transactionDao.getAll().filter { com.justtrack.app.domain.HeldMoney.isHeld(it.type, it.via) && it.amountMinor > 0L }
            if (held.isEmpty()) return@inTransaction null
            val plan = com.justtrack.app.domain.HeldMoney.use(tx, held) ?: return@inTransaction null
            transactionDao.update(plan.tx)
            plan.heldAfter.forEach { transactionDao.update(it) }
            val before = listOf(SettledTxState.of(tx)) + held.filter { h -> plan.heldAfter.any { it.id == h.id } }.map { SettledTxState.of(it) }
            val after = listOf(SettledTxState.of(plan.tx)) + plan.heldAfter.map { SettledTxState.of(it) }
            EntryChange(plan.used.values.sum(), before, after, emptyList(), tx.currency, plan.used)
        }
        if (result != null) notifyChanged()
        return result
    }

    /** [part] times [whole] over [of], rounded down, for amounts of zero or more. Works on every platform. */
    private fun scaled(part: Long, whole: Long, of: Long): Long = com.justtrack.app.domain.MulDiv.of(part, whole, of)

    /** The amount and note of an expense, read back, to put a refund off it back on undo. */
    suspend fun amountAndNote(txId: Long): Pair<Long, String>? = transactionDao.findById(txId)?.let { it.amountMinor to it.description }

    /** What a refund changes on an expense, to put back on undo: amount, note, and what friends owe. */
    suspend fun splitState(txId: Long): Pair<Long, String?>? = transactionDao.findById(txId)?.let { it.tripOwedMinor to it.tripSplitShares }

    /** Puts an expense back as it was before a refund was taken off it. */
    suspend fun restoreAmountAndNote(txId: Long, amountMinor: Long, note: String, owedMinor: Long? = null, shares: String? = null, settledMinor: Long? = null, settledShares: String? = null) {
        val tx = transactionDao.findById(txId) ?: return
        transactionDao.update(
            tx.copy(
                amountMinor = amountMinor, description = note, tripOwedMinor = owedMinor ?: tx.tripOwedMinor, tripSplitShares = if (owedMinor != null) shares else tx.tripSplitShares,
                tripSettledMinor = settledMinor ?: tx.tripSettledMinor, tripSettledShares = if (settledMinor != null) settledShares else tx.tripSettledShares,
            ),
        )
        notifyChanged()
    }

    /** What [payFriendBack] or [refundExpense] changed, to undo it. */
    data class EntryChange(
        val appliedMinor: Long,
        val before: List<SettledTxState>,
        val after: List<SettledTxState>,
        val createdIds: List<Long>,
        val currency: String = "INR",
        /** Friends' money this kept for them (a refund) or used (a new bill for them). */
        val held: Map<String, Long> = emptyMap(),
    )

    /**
     * You pay [person] back for bills they paid (outside trips), from [accountId], oldest first. Your
     * share of each becomes your own expense from that account: your spend stays the same, the
     * account goes down and the debt clears. Anything past what you owe is lent to them.
     */
    suspend fun payFriendBack(person: String, amountMinor: Long, accountId: Long, dateEpochDay: Long, note: String): EntryChange {
        if (amountMinor <= 0L) return EntryChange(0L, emptyList(), emptyList(), emptyList())
        val name = person.trim()
        var left = amountMinor
        val before = mutableListOf<SettledTxState>()
        val after = mutableListOf<SettledTxState>()
        val created = mutableListOf<Long>()
        db.inTransaction {
            // Their own money you were holding goes back first: it leaves the account it was in. Paid from another
            // account, it moves there first, so each account shows what really left it.
            val heldRows = transactionDao.getAll()
                .filter { com.justtrack.app.domain.HeldMoney.isHeld(it.type, it.via) && it.amountMinor > 0L && it.tripTag.isNullOrBlank() && it.tripSplitWith?.trim().equals(name, ignoreCase = true) }
                .sortedWith(compareBy({ it.dateEpochDay }, { it.id }))
            for (h in heldRows) {
                if (left <= 0L) break
                val take = minOf(left, h.amountMinor)
                val updated = h.copy(amountMinor = h.amountMinor - take)
                transactionDao.update(updated)
                before.add(SettledTxState.of(h))
                after.add(SettledTxState.of(updated))
                if (h.accountId != accountId) {
                    created += transactionDao.insert(
                        com.justtrack.app.data.local.TransactionEntity(
                            accountId = accountId, transferAccountId = h.accountId, categoryId = null, type = TransactionType.TRANSFER,
                            amountMinor = take, currency = h.currency, dateEpochDay = dateEpochDay, description = "Gave $name's money back",
                        ),
                    )
                }
                left -= take
            }
            val owedBills = transactionDao.getAll()
                .filter { it.type == TransactionType.EXPENSE && it.tripTag.isNullOrBlank() && it.tripPaidBy?.trim().equals(name, ignoreCase = true) && it.tripOwedMinor > 0L }
                .sortedWith(compareBy({ it.dateEpochDay }, { it.id }))
            for (bill in owedBills) {
                if (left <= 0L) break
                val take = minOf(left, bill.tripOwedMinor)
                // Kept, not deleted, so undo can bring it back; at nothing owed it's out of your lists.
                val updated = bill.copy(amountMinor = (bill.amountMinor - take).coerceAtLeast(0L), tripOwedMinor = bill.tripOwedMinor - take)
                transactionDao.update(updated)
                before.add(SettledTxState.of(bill))
                after.add(SettledTxState.of(updated))
                created += transactionDao.insert(
                    bill.copy(
                        id = 0L,
                        accountId = accountId,
                        amountMinor = take,
                        tripPaidBy = null,
                        tripOwedMinor = 0L,
                        tripSplitWith = null,
                        tripSplitShares = null,
                        tripSettledMinor = 0L,
                        tripSettledShares = null,
                        excludeFromBudget = false,
                        description = bill.description.ifBlank { "Paid back $name" },
                        createdAtMillis = com.justtrack.app.data.local.nowMillis(),
                    ),
                )
                left -= take
            }
        }
        val currency = accountDao.findById(accountId)?.currency ?: "INR"
        if (left > 0L) {
            created += addFriendEntry(name, left, currency = currency, theyOweMe = true, note = note, dateEpochDay = dateEpochDay, accountId = accountId)
        }
        notifyChanged()
        return EntryChange(amountMinor - left, before, after, created, currency)
    }

    /** Removes entries an action added, unless they're gone already. */
    suspend fun deleteCreated(ids: List<Long>): Boolean {
        var any = false
        ids.forEach { id -> if (transactionDao.findById(id) != null) { transactionDao.deleteById(id); any = true } }
        if (any) notifyChanged()
        return any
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
        db.inTransaction {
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
        db.inTransaction {
            val tx = transactionDao.getFriendExpenseCandidatesOrdered().firstOrNull { it.id == transactionId }
                ?: return@inTransaction
            val updated = TripSettlementEngine.revertMemberSettlement(tx, personName)
                ?: return@inTransaction
            transactionDao.update(updated)
            reverted = true
        }
        if (reverted) {
            notifyChanged()
        }
        return reverted
    }

    /** Call before replacing all entries with ones that don't know about cards: writes down what was spent on each. */
    suspend fun keepCardBalances() {
        val moves = cardDao.getMoves().groupBy { it.cardId }
        cardDao.getBalances().forEach { row ->
            val spent = moves[row.cardId].orEmpty().sumOf { it.amountMinor } - row.balanceMinor
            if (spent != 0L) {
                cardDao.addMove(CardMoveEntity(cardId = row.cardId, kind = CardMoveKind.CORRECTION, amountMinor = -spent, dateEpochDay = todayLocal().toEpochDay()))
            }
        }
    }

    /** [extras] is what's kept outside the database, gathered by the app. */
    suspend fun exportJsonBackup(extras: com.justtrack.app.data.transfer.BackupExtras? = null): String {
        ensureSeeded()
        return JsonBackupManager.encodeBackup(
            accounts = accountDao.getAll(),
            categories = categoryDao.getAll(),
            transactions = transactionDao.getAll(),
            investments = investmentDao.getAll(),
            investmentMoves = investmentDao.getMoves(),
            trips = tripDao.getAll(),
            recurringBills = recurringBillDao.getAll(),
            wishlist = wishlistDao.getAll(),
            savedNotes = savedItemPresetDao.getAll(),
            savedChats = savedChatDao.getAll(),
            refunds = refundDao.getAll(),
            cards = cardDao.getAll(),
            cardMoves = cardDao.getMoves(),
            coupons = cardDao.getCoupons(),
            places = placeDao.getAll(),
            placeVisits = placeDao.getVisits(),
            watchlist = watchDao.getAll(),
            sideJobs = sideJobDao.getAll(),
            tripPayments = tripPaymentDao.getAll(),
            tripExtras = tripExtrasStorage.load(),
            todoLists = db.todoDao().getLists(),
            todoItems = db.todoDao().getItems(),
            extras = extras,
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

    /** [onExtras] gets what was kept outside the database, already pointing at the new numbers, once the rest is in. */
    suspend fun restoreJsonBackup(rawJson: String, onExtras: suspend (com.justtrack.app.data.transfer.BackupExtras) -> Unit = {}): Int {
        val payload = JsonBackupManager.decodeBackup(rawJson)
        // A backup always has at least one account; an empty one would wipe the phone for nothing.
        require(payload.accounts.isNotEmpty()) { "This backup has no accounts in it" }
        var restoredTx = 0
        var ids = com.justtrack.app.data.transfer.RestoredIds()
        db.inTransaction {
            if (payload.cards == null) {
                keepCardBalances()
                // Categories are about to get new ids.
                cardDao.getAll().filter { it.categoryId != null }.forEach { cardDao.upsert(it.copy(categoryId = null)) }
            }
            // Credit cards the backup doesn't know about keep what's owed, on an account of their own again.
            val owedNow = if (payload.cards != null) emptyMap() else {
                accountDao.getAccountBalancesOnce(todayLocal().toEpochDay()).associate { it.accountId to -it.currentBalanceMinor }
            }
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
                dto.id to TransactionEntity(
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
                    cardId = dto.cardId,
                    jobId = dto.jobId,
                    billId = dto.billId,
                    via = dto.via,
                    // Accounts get new numbers on restore, so the paid-back-from account is mapped too.
                    paybackAccountId = dto.paybackAccountId?.let { accIdMap[it] },
                    boughtForTrip = dto.boughtForTrip,
                    fromStop = dto.fromStop,
                    toStop = dto.toStop,
                )
            }
            // One by one for their new numbers: returns and scanned bills point at the entries.
            val txIdMap = txEntities.associate { (oldId, entry) -> oldId to transactionDao.insert(entry) }
            val tripIdMap = mutableMapOf<Long, Long>()
            ids = com.justtrack.app.data.transfer.RestoredIds(accIdMap, catIdMap, txIdMap, tripIdMap)

            investmentDao.deleteAll()
            investmentDao.deleteAllMoves()
            val investmentIds = mutableMapOf<Long, Long>()
            payload.investments.forEach { dto ->
                val newId = investmentDao.upsert(
                    InvestmentEntity(
                        name = dto.name,
                        kind = JsonBackupManager.parseInvestmentKind(dto.kind),
                        investedMinor = dto.investedMinor,
                        currentValueMinor = dto.currentValueMinor,
                        currency = dto.currency,
                        dateEpochDay = dto.dateEpochDay,
                        notes = dto.notes,
                        updatedAtMillis = dto.updatedAtMillis,
                        ipoStatus = dto.ipoStatus?.let { s -> com.justtrack.app.data.local.IpoStatus.entries.firstOrNull { it.name == s } },
                        ipoListingEpochDay = dto.ipoListingEpochDay,
                        ipoAppliedMinor = dto.ipoAppliedMinor,
                        sipAmountMinor = dto.sipAmountMinor,
                        sipDay = dto.sipDay,
                        sipAccountId = dto.sipAccountId?.let { accIdMap[it] },
                        sipLastEpochDay = dto.sipLastEpochDay,
                        platform = dto.platform,
                        ratePercent = dto.ratePercent,
                        maturityEpochDay = dto.maturityEpochDay,
                    ),
                )
                investmentIds[dto.id] = newId
            }
            payload.investmentMoves.orEmpty().forEach { move ->
                val investmentId = investmentIds[move.investmentId] ?: return@forEach
                investmentDao.addMove(move.copy(id = 0L, investmentId = investmentId, accountId = move.accountId?.let(accIdMap::get)))
            }

            tripDao.deleteAll()
            payload.trips.forEach { dto ->
                tripIdMap[dto.id] = tripDao.insert(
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
            tripPaymentDao.deleteAll()
            payload.tripPayments.orEmpty().forEach { tripPaymentDao.insert(it) }
            payload.recurringBills?.let { bills ->
                recurringBillDao.deleteAll()
                bills.forEach { dto ->
                    recurringBillDao.upsert(
                        RecurringBillEntity(
                            // Kept at its own number: restored entries point to their bill by it.
                            id = dto.id,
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
                            isTrial = dto.isTrial,
                            rechargeOperator = dto.rechargeOperator,
                            rechargeNumber = dto.rechargeNumber,
                            validityDays = dto.validityDays,
                            dataPerDay = dto.dataPerDay,
                        ),
                    )
                }
            }
            payload.refunds?.let { refunds ->
                refundDao.deleteAll()
                refunds.forEach { dto ->
                    refundDao.upsert(
                        RefundEntity(
                            title = dto.title,
                            amountMinor = dto.amountMinor,
                            currency = dto.currency,
                            expectedEpochDay = dto.expectedEpochDay,
                            receivedEpochDay = dto.receivedEpochDay,
                            notes = dto.notes,
                            createdAtMillis = dto.createdAtMillis,
                        ),
                    )
                }
            }
            // These keep their ids, which the entries above point at.
            payload.cards?.let { cards ->
                cardDao.deleteAll()
                cards.forEach { cardDao.upsert(it.copy(categoryId = it.categoryId?.let(catIdMap::get), accountId = it.accountId?.let(accIdMap::get))) }
                cardDao.deleteAllMoves()
                payload.cardMoves.orEmpty().forEach { cardDao.addMove(it) }
            }
            if (payload.cards == null) {
                cardDao.getAll().filter { it.kind == CardKind.CREDIT }.forEach {
                    cardDao.upsert(withAccount(it, owedNow[it.accountId] ?: 0L))
                }
            }
            payload.coupons?.let { coupons ->
                cardDao.deleteAllCoupons()
                coupons.forEach { cardDao.upsertCoupon(it) }
            }
            payload.places?.let { places ->
                placeDao.deleteAll()
                places.forEach { placeDao.upsert(it) }
                placeDao.deleteAllVisits()
                payload.placeVisits.orEmpty().forEach { placeDao.addVisit(it) }
            }
            payload.todoLists?.let { lists ->
                db.todoDao().deleteAllLists()
                db.todoDao().deleteAllItems()
                lists.forEach { db.todoDao().upsertList(it) }
                payload.todoItems.orEmpty().forEach { db.todoDao().upsertItem(it) }
            }
            payload.watchlist?.let { items ->
                watchDao.deleteAll()
                items.forEach { watchDao.upsert(it) }
            }
            payload.sideJobs?.let { jobs ->
                sideJobDao.deleteAll()
                jobs.forEach { sideJobDao.upsert(it) }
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
        updateTripExtras { payload.tripExtras ?: TripExtras() }
        payload.extras?.let { onExtras(it.remapped(ids)) }
        onRestored()
        notifyChanged()
        return restoredTx
    }

    suspend fun notifyChanged() {
        onDataChanged?.invoke()
    }
}
