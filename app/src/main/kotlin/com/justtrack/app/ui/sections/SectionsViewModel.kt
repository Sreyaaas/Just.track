package com.justtrack.app.ui.sections

import com.justtrack.app.ui.returns.ReturnsTarget
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.addCard
import com.justtrack.app.data.cardBalance
import com.justtrack.app.data.deleteCard
import com.justtrack.app.data.deletePlace
import com.justtrack.app.data.deleteSideJob
import com.justtrack.app.data.deleteCreditCard
import com.justtrack.app.data.payCreditCard
import com.justtrack.app.data.removeCardMove
import com.justtrack.app.data.saveCreditCard
import com.justtrack.app.data.setCreditOwed
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CardMoveEntity
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceVisitEntity
import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.data.local.TodoItemEntity
import com.justtrack.app.data.local.TodoListEntity
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.setCardBalance
import com.justtrack.app.data.topUpCard
import com.justtrack.app.domain.Cards
import com.justtrack.app.domain.MoneyFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.justtrack.app.domain.about
import com.justtrack.app.domain.with

/** Cards & coupons, Places, Watchlist and Side income. */
class SectionsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TrackerRepository(application)
    private val db = repository.db

    private fun <T> Flow<List<T>>.held(): StateFlow<List<T>> = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Shown once at the bottom of the screen. */
    val message = MutableStateFlow<String?>(null)

    val undo = com.justtrack.app.ui.UndoQueue()

    fun runUndo(offer: com.justtrack.app.ui.UndoQueue.Offer) = act { undo.run(offer) }

    private fun act(said: String? = null, work: suspend () -> Unit) {
        viewModelScope.launch {
            // A failed write says so instead of taking the app down; nothing half-saved is reported as done.
            runCatching { work() }
                .onSuccess { if (said != null) message.value = said }
                .onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    android.util.Log.w("Sections", "Couldn't save", error)
                    message.value = "Couldn't save that. Try again"
                }
        }
    }

    val cards: StateFlow<List<Cards.WithBalance>> = combine(db.cardDao().observeAll(), db.cardDao().observeBalances(), repository.observeAccountBalances()) { cards, balances, accounts ->
        val left = balances.associate { it.cardId to it.balanceMinor }
        // What's owed on a credit card is its account's balance, below zero.
        val owed = accounts.associate { it.accountId to it.currentBalanceMinor }
        cards.map { Cards.WithBalance(it, (if (it.kind == CardKind.CREDIT) owed[it.accountId] else left[it.id]) ?: 0L) }
    }.held()
    val cardMoves: StateFlow<List<CardMoveEntity>> = db.cardDao().observeMoves().held()
    val coupons: StateFlow<List<CouponEntity>> = db.cardDao().observeCoupons().held()

    fun addCard(card: CardEntity, balanceMinor: Long) = act("${card.name} added") { repository.addCard(card, balanceMinor) }

    fun saveCredit(card: CardEntity, owedMinor: Long) = act(if (card.id == 0L) "${card.name} added" else "Saved") { repository.saveCreditCard(card, owedMinor) }

    fun setCreditOwed(card: CardEntity, owedMinor: Long) = act("Outstanding corrected") { repository.setCreditOwed(card, owedMinor) }

    fun payCredit(card: CardEntity, fromAccountId: Long, amountMinor: Long) =
        act("Bill payment noted") { repository.payCreditCard(card, fromAccountId, amountMinor, today()) }

    fun deleteCredit(card: CardEntity) = act("${card.name} removed") { repository.deleteCreditCard(card) }

    fun updateCard(card: CardEntity) = act("Saved") { db.cardDao().upsert(card) }

    fun deleteCard(card: CardEntity) = act("${card.name} removed") { repository.deleteCard(card.id) }

    fun topUp(card: CardEntity, amountMinor: Long, fromAccountId: Long?) = act {
        repository.topUpCard(card.id, amountMinor, fromAccountId)
        val left = MoneyFormat.format(repository.cardBalance(card.id) ?: 0L, card.currency)
        val bank = fromAccountId?.let { id -> db.accountDao().findById(id)?.name }
        runCatching { com.justtrack.app.notifications.SectionNotices.cardsNow(getApplication()) }
        message.value = if (bank != null) "${card.name} topped up from $bank, $left on it now" else "${card.name} topped up, $left on it now"
    }

    fun correctBalance(card: CardEntity, balanceMinor: Long) = act("Balance corrected") { repository.setCardBalance(card.id, balanceMinor) }

    fun removeMove(move: CardMoveEntity) = act { repository.removeCardMove(move) }

    fun saveCoupon(coupon: CouponEntity) = act("Saved") { db.cardDao().upsertCoupon(coupon) }

    fun useCoupon(coupon: CouponEntity, used: Boolean) =
        act { db.cardDao().upsertCoupon(coupon.copy(usedEpochDay = if (used) today() else null)) }

    private val everyPlace = db.placeDao().observeAll()
    val places: StateFlow<List<PlaceEntity>> = everyPlace.map { all -> all.filterNot { it.about.archived } }.held()
    val archivedPlaces: StateFlow<List<PlaceEntity>> = everyPlace.map { all -> all.filter { it.about.archived } }.held()

    fun archivePlace(place: PlaceEntity, on: Boolean) = act(if (on) null else "${place.name} is back") {
        db.placeDao().upsert(place.with(place.about.copy(archived = on)))
        if (on) undo.add("place", { db.placeDao().upsert(place) }) { n -> if (n == 1) "${place.name} moved to the archive" else "$n places moved to the archive" }
    }
    val placeVisits: StateFlow<List<PlaceVisitEntity>> = db.placeDao().observeVisits().held()

    fun savePlace(place: PlaceEntity) = act(if (place.id != 0L) "Saved" else if (place.isBucket) "Added to your bucket list" else "Saved to Places") { db.placeDao().upsert(place) }

    fun savePlaces(places: List<PlaceEntity>) = act(if (places.size == 1) "${places.first().name} saved" else "${places.size} places saved") {
        places.forEach { db.placeDao().upsert(it) }
    }

    fun deletePlace(place: PlaceEntity) = act("${place.name} removed") { repository.deletePlace(place.id) }

    fun visitPlace(place: PlaceEntity) = act {
        db.placeDao().addVisit(PlaceVisitEntity(placeId = place.id, dateEpochDay = today()))
        db.placeDao().upsert(place.copy(isDone = true))
    }

    fun removeVisit(place: PlaceEntity, day: Long) = act { db.placeDao().deleteVisit(place.id, day) }

    val watchlist: StateFlow<List<WatchItemEntity>> = db.watchDao().observeAll().held()

    fun saveTitle(item: WatchItemEntity) = act(if (item.id == 0L) "Added to your watchlist" else null) { db.watchDao().upsert(item) }

    val accounts: StateFlow<List<com.justtrack.app.data.local.AccountEntity>> = repository.observeAccounts().held()

    private val outingLinks = MutableStateFlow(com.justtrack.app.data.local.OutingLinks.all(application))

    /** Cinema outings per title (keyed as posters are), newest first. Deleted entries just drop out. */
    val outings: StateFlow<Map<Long, List<com.justtrack.app.data.local.TransactionDetailRow>>> =
        combine(repository.observeAllTransactions(null), outingLinks) { rows, links ->
            val byId = rows.associateBy { it.id }
            links.mapValues { (_, ids) -> ids.mapNotNull(byId::get).sortedByDescending { it.dateEpochDay } }.filterValues { it.isNotEmpty() }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Everyone you've split with, for picking who came. */
    val friendNames: StateFlow<List<String>> = repository.observeAllTransactions(null)
        .let { flow -> combine(flow, db.watchDao().observeAll()) { rows, titles ->
            (com.justtrack.app.domain.SettleUp.people(rows).map { it.personName } + titles.map { it.recommendedBy.trim() })
                .filter { it.isNotBlank() }.distinctBy { it.lowercase() }
        } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Records a cinema outing as one expense you paid, split with the friends who came, so their shares are in
     * Settle up. Marks the title watched if asked.
     */
    fun recordOuting(
        item: WatchItemEntity,
        plan: com.justtrack.app.domain.MovieOuting.Plan,
        platform: com.justtrack.app.domain.MovieOuting.Platform?,
        theatre: String,
        seats: Int,
        dayEpoch: Long,
        accountId: Long?,
        markWatched: Boolean,
        rating: Int,
    ) {
        val split = com.justtrack.app.domain.MovieOuting.split(plan)
        if (plan.totalMinor <= 0L) return
        act(
            if (split.shares.isEmpty()) "Saved, all on you"
            else "Split ${MoneyFormat.formatCompact(plan.totalMinor, "INR")} · ${split.shares.size} in Settle up",
        ) {
            val accounts = db.accountDao().getAll()
            val account = accounts.firstOrNull { it.id == accountId } ?: accounts.firstOrNull()
            val categories = db.categoryDao().getAll().filter { it.type == com.justtrack.app.data.local.CategoryType.EXPENSE }
            val category = listOf("Movies", "Entertainment", "Fun", "Leisure", "Friends")
                .firstNotNullOfOrNull { name -> categories.firstOrNull { it.name.equals(name, ignoreCase = true) } }
            val where = listOfNotNull(theatre.trim().ifBlank { null }, platform?.takeIf { it != com.justtrack.app.domain.MovieOuting.Platform.COUNTER }?.let { "via ${it.label}" }).joinToString(" ")
            val id = repository.saveTransaction(
                accountId = account?.id ?: 1L,
                categoryId = category?.id,
                type = com.justtrack.app.data.local.TransactionType.EXPENSE,
                amountMinor = plan.totalMinor,
                currency = account?.currency ?: "INR",
                dateEpochDay = dayEpoch,
                description = com.justtrack.app.domain.MovieOuting.note(item.title, where, seats),
                tripSplitWith = split.shares.keys.joinToString(",").ifEmpty { null },
                tripOwedMinor = split.owedMinor,
                tripSplitShares = split.shares.takeIf { it.isNotEmpty() }?.let { com.justtrack.app.domain.TripSplitCodec.encodeShares(it) },
            )
            com.justtrack.app.data.local.OutingLinks.add(getApplication(), item.createdAtMillis, id)
            outingLinks.value = com.justtrack.app.data.local.OutingLinks.all(getApplication())
            if (markWatched && item.status != com.justtrack.app.data.local.WatchStatus.FINISHED) {
                db.watchDao().upsert(com.justtrack.app.domain.Watchlist.finish(item, rating, dayEpoch))
            }
        }
    }

    val expenseCategories: StateFlow<List<com.justtrack.app.data.local.CategoryEntity>> =
        repository.observeActiveCategories().map { cats -> cats.filter { it.type == com.justtrack.app.data.local.CategoryType.EXPENSE } }.held()

    /** A new list with [things] on it, to tick off. */
    fun newList(name: String, things: List<String>) = act {
        val list = db.todoDao().upsertList(TodoListEntity(name = name.take(60), emoji = "💬", sortOrder = (todoLists.value.maxOfOrNull { it.sortOrder } ?: 0) + 1))
        things.forEachIndexed { i, t -> db.todoDao().upsertItem(TodoItemEntity(listId = list, text = t, sortOrder = i)) }
        listsChanged()
    }

    suspend fun everythingLogged(): List<com.justtrack.app.data.local.TransactionEntity> = db.transactionDao().getAll()

    /** What was read from a picture or message, each put where it belongs. Undo takes all of it back out. */
    fun fileSnap(found: List<com.justtrack.app.domain.Snap.Found>, accountId: Long?, category: (String) -> Long?) = act {
        val app = getApplication<Application>()
        repository.ensureSeeded()
        val account = db.accountDao().getAll().let { all -> all.firstOrNull { it.id == accountId } ?: all.first() }
        val cur = account.currency
        val income = db.categoryDao().getAll().filter { it.type == com.justtrack.app.data.local.CategoryType.INCOME && !it.isArchived }
        val back = mutableListOf<suspend () -> Unit>()
        val now = System.currentTimeMillis()
        val todo = found.filter { it.kind == com.justtrack.app.domain.Snap.Kind.TODO }
        found.forEachIndexed { i, f ->
            when (f.kind) {
                com.justtrack.app.domain.Snap.Kind.PAID, com.justtrack.app.domain.Snap.Kind.RECEIVED -> {
                    val spent = f.kind == com.justtrack.app.domain.Snap.Kind.PAID
                    val id = repository.saveTransaction(
                        accountId = account.id,
                        categoryId = if (spent) learnedCategory(f.name) ?: category(f.category) else (income.firstOrNull { it.name.equals(f.category, ignoreCase = true) } ?: income.firstOrNull())?.id,
                        type = if (spent) com.justtrack.app.data.local.TransactionType.EXPENSE else com.justtrack.app.data.local.TransactionType.INCOME,
                        amountMinor = f.amountMinor ?: return@forEachIndexed, currency = cur, dateEpochDay = f.day ?: today(), description = f.name,
                    )
                    back += { repository.deleteTransaction(id) }
                }
                com.justtrack.app.domain.Snap.Kind.BILL -> {
                    val cycle = when { "week" in f.every -> com.justtrack.app.data.local.BillingCycle.WEEKLY; "3" in f.every || "quarter" in f.every -> com.justtrack.app.data.local.BillingCycle.QUARTERLY; "year" in f.every -> com.justtrack.app.data.local.BillingCycle.YEARLY; else -> com.justtrack.app.data.local.BillingCycle.MONTHLY }
                    val due = f.day ?: today()
                    // Without On me there's nowhere to keep a one-time reminder, so it's a monthly bill, as the sheet said.
                    if (f.every.isBlank() && com.justtrack.app.data.local.AppPreferences(app).state.value.shows(com.justtrack.app.data.local.Feature.ON_ME)) {
                        // Once only: a reminder to pay it, not something that comes back every month.
                        val item = com.justtrack.app.domain.OnMeItem(id = now + i, what = "Pay ${f.name}, ${MoneyFormat.format(f.amountMinor ?: 0L, cur)}", dueDay = due, note = f.note, createdAtMillis = now)
                        com.justtrack.app.ui.onme.OnMeStore.put(app, item)
                        back += { com.justtrack.app.ui.onme.OnMeStore.save(app, com.justtrack.app.ui.onme.OnMeStore.all(app).filterNot { it.id == item.id }) }
                    } else {
                        val id = db.recurringBillDao().upsert(
                            com.justtrack.app.data.local.RecurringBillEntity(
                                name = f.name, kind = com.justtrack.app.data.local.RecurringBillKind.RECURRING_BILL, amountMinor = f.amountMinor ?: 0L, currency = cur, accountId = account.id,
                                categoryId = category("Bills"), billingCycle = cycle, nextDueEpochDay = due, notes = f.note, anchorDayOfMonth = com.justtrack.app.domain.BillingCycleHelper.anchorForNewDueDate(cycle, due),
                            ),
                        )
                        back += { repository.deleteRecurringBill(id, false) }
                    }
                }
                com.justtrack.app.domain.Snap.Kind.REFUND -> {
                    val id = db.refundDao().upsert(com.justtrack.app.data.local.RefundEntity(title = f.name, amountMinor = f.amountMinor ?: 0L, currency = cur, expectedEpochDay = f.day ?: (today() + 7), notes = f.note))
                    back += { repository.deleteRefund(id) }
                }
                com.justtrack.app.domain.Snap.Kind.PROMISE, com.justtrack.app.domain.Snap.Kind.THEIRS -> {
                    val item = com.justtrack.app.domain.OnMeItem(
                        id = now + i, what = f.name, who = f.who, dueDay = f.day, dueMinute = f.minute.takeIf { f.day != null }, note = f.note, createdAtMillis = now,
                        way = if (f.kind == com.justtrack.app.domain.Snap.Kind.PROMISE) com.justtrack.app.domain.OnMeWay.ON_ME else com.justtrack.app.domain.OnMeWay.ON_THEM,
                    )
                    com.justtrack.app.ui.onme.OnMeStore.put(app, item)
                    back += { com.justtrack.app.ui.onme.OnMeStore.save(app, com.justtrack.app.ui.onme.OnMeStore.all(app).filterNot { it.id == item.id }) }
                }
                com.justtrack.app.domain.Snap.Kind.COUPON -> {
                    val id = db.cardDao().upsertCoupon(CouponEntity(title = f.name, store = f.who, code = f.code, valueMinor = f.amountMinor, currency = cur, expiryEpochDay = f.day, notes = f.note))
                    back += { db.cardDao().deleteCoupon(id) }
                }
                com.justtrack.app.domain.Snap.Kind.PLACE -> {
                    val id = db.placeDao().upsert(PlaceEntity(name = f.name, note = f.note, recommendedBy = f.who, isBucket = true))
                    back += { repository.deletePlace(id) }
                }
                com.justtrack.app.domain.Snap.Kind.TODO -> Unit
            }
        }
        if (todo.isNotEmpty()) {
            val list = db.todoDao().upsertList(TodoListEntity(name = "From a picture", emoji = "📷", sortOrder = (todoLists.value.maxOfOrNull { it.sortOrder } ?: 0) + 1))
            todo.forEachIndexed { i, f -> db.todoDao().upsertItem(TodoItemEntity(listId = list, text = f.name, note = f.note, priceMinor = f.amountMinor, sortOrder = i)) }
            back += { db.todoDao().deleteItemsOf(list); db.todoDao().deleteList(list) }
            listsChanged()
        }
        undo.add("snap", { back.asReversed().forEach { it() }; listsChanged() }) { if (found.size == 1) "Saved ${found.single().name}" else "${found.size} things saved" }
    }

    // ---- Scan a bill: drafts wait here until approved. ----
    private val draftsFile get() = java.io.File(java.io.File(getApplication<Application>().filesDir, "bills").apply { mkdirs() }, "drafts.json")
    private val learnPrefs get() = getApplication<Application>().getSharedPreferences("bill_learn", android.content.Context.MODE_PRIVATE)
    private val _billDrafts = MutableStateFlow(readDrafts())
    private fun readDrafts() = com.justtrack.app.data.local.SafeFile.read(draftsFile, emptyList()) { com.justtrack.app.domain.BillDrafts.decodeOrNull(it) }
    val billDrafts: StateFlow<List<com.justtrack.app.domain.BillDraft>> = _billDrafts

    private fun storeDrafts(list: List<com.justtrack.app.domain.BillDraft>) {
        // Logged ones are kept for a while to spot a bill scanned twice; drafts are kept until you decide.
        val kept = list.filter { !it.isLogged } + list.filter { it.isLogged }.sortedByDescending { it.loggedAtMillis ?: 0L }.take(40)
        _billDrafts.value = kept.sortedByDescending { it.createdAtMillis }
        com.justtrack.app.data.local.SafeFile.write(draftsFile, com.justtrack.app.domain.BillDrafts.encode(_billDrafts.value))
    }

    /** The category you picked last time for an item with this name. */
    fun learnedCategory(itemName: String): Long? = learnPrefs.getLong("item:" + itemName.trim().lowercase(), 0L).takeIf { it != 0L }
    private fun learnedAccount(merchant: String): Long? = learnPrefs.getLong("shop:" + merchant.trim().lowercase(), 0L).takeIf { it != 0L }

    /** Reads an AI answer into a new draft; returns its id, or what went wrong. */
    fun addBillDraft(answer: String, guess: (name: String, ai: String) -> Long?): Result<Long> {
        val today = today()
        return when (val read = com.justtrack.app.domain.BillScan.read(answer, today)) {
            is com.justtrack.app.domain.BillScan.Result.Problem -> {
                // The last answer it couldn't read, kept on the phone only, to see what went wrong.
                runCatching { java.io.File(draftsFile.parentFile, "last-rejected.txt").writeText(answer) }
                Result.failure(IllegalArgumentException(read.why))
            }
            is com.justtrack.app.domain.BillScan.Result.Read -> {
                val id = System.currentTimeMillis()
                val draft = com.justtrack.app.domain.BillDrafts.from(read.bill, id, id, today, answer, learnedAccount(read.bill.merchant) ?: accounts.value.firstOrNull()?.id) { name, ai ->
                    learnedCategory(name) ?: guess(name, ai)
                }
                storeDrafts(_billDrafts.value + draft)
                Result.success(id)
            }
        }
    }

    init {
        // A bill's entries deleted from Home: it forgets them, and goes back to waiting when none are left.
        viewModelScope.launch {
            repository.observeAllTransactions(null).collect { rows ->
                val existing = rows.mapTo(HashSet()) { it.id }
                val now = _billDrafts.value
                val next = now.map { com.justtrack.app.domain.BillDrafts.follow(it, existing) }
                if (next != now) storeDrafts(next)
            }
        }
    }

    // ---- Returns: things going back to the shop, inside Bills & subscriptions. ----
    private val _returns = MutableStateFlow(com.justtrack.app.data.local.ReturnsStore.read(application))
    val returns: StateFlow<List<com.justtrack.app.domain.ReturnItem>> = _returns

    init {
        // A restore replaced the files: show those, or the next save would write the old ones back over them.
        viewModelScope.launch {
            var seen = com.justtrack.app.data.transfer.AppExtras.restored.value
            com.justtrack.app.data.transfer.AppExtras.restored.collect { n ->
                if (n == seen) return@collect
                seen = n
                _returns.value = com.justtrack.app.data.local.ReturnsStore.read(getApplication())
                _billDrafts.value = readDrafts()
            }
        }
    }

    /** Spending from the last 90 days, to start a return from what you bought. */
    val recentBuys: StateFlow<List<com.justtrack.app.data.local.TransactionDetailRow>> = repository.observeAllTransactions(null)
        .map { rows -> val since = today() - 90; rows.filter { it.type == com.justtrack.app.data.local.TransactionType.EXPENSE && it.dateEpochDay >= since && it.tripPaidBy == null }.sortedByDescending { it.dateEpochDay }.take(80) }
        .held()

    private fun storeReturns(list: List<com.justtrack.app.domain.ReturnItem>) {
        _returns.value = list.sortedByDescending { it.id }
        com.justtrack.app.data.local.ReturnsStore.write(getApplication(), _returns.value)
    }

    fun startReturn(name: String, store: String, amountMinor: Long, currency: String, boughtEpochDay: Long, sourceTxId: Long?, accountId: Long?): Long {
        val id = System.currentTimeMillis()
        storeReturns(_returns.value + com.justtrack.app.domain.Returns.start(id, name, store, amountMinor, currency, boughtEpochDay, today(), _returns.value, sourceTxId, accountId))
        message.value = "Added to Returns"
        return id
    }

    /**
     * An order from an expense went wrong. A cancelled one whose money is already back has it taken off the
     * expense at once, so the account gets it back and the expense stays, marked, at what it really cost.
     */
    fun orderIssue(tx: com.justtrack.app.data.local.TransactionDetailRow, kind: com.justtrack.app.domain.ReturnKind, refundedNowMinor: Long?) = act {
        _returns.value.filter { it.sourceTxId == tx.id }.maxByOrNull { it.id }?.let { ReturnsTarget.openId = it.id; return@act }
        val id = System.currentTimeMillis()
        val name = tx.description.substringBefore(" · ").ifBlank { tx.categoryName ?: "Order" }
        val store = tx.via?.let { com.justtrack.app.ui.components.SpendVia.of(it)?.label } ?: name
        // What was paid for it, even when friends have paid you back their part.
        val paid = tx.amountMinor + if (tx.tripPaidBy.isNullOrBlank()) tx.tripSettledMinor else 0L
        val item = com.justtrack.app.domain.Returns.fromOrder(kind, id, name, store, paid, tx.currency, tx.dateEpochDay, today(), _returns.value, tx.id, tx.accountId)
        storeReturns(_returns.value + item)
        if (refundedNowMinor != null && refundedNowMinor > 0L) {
            val held = refundOnExpense(item, refundedNowMinor)
            message.value = "Cancelled. ${MoneyFormat.formatCompact(refundedNowMinor, tx.currency)} back in ${tx.accountName}" + heldSaid(held, tx.currency)
        } else {
            message.value = when (kind) {
                com.justtrack.app.domain.ReturnKind.CANCELLED -> "Marked cancelled. Refund due by ${dayText(today() + item.refundDays)}"
                com.justtrack.app.domain.ReturnKind.RETURN -> "Return started. Tap it on Home to follow the pickup and refund"
                com.justtrack.app.domain.ReturnKind.REPLACEMENT -> "Replacement asked for"
            }
        }
    }

    /** Takes the refund off the expense it was bought with; the account gets it back and spend drops. */
    private suspend fun refundOnExpense(item: com.justtrack.app.domain.ReturnItem, amountMinor: Long): Map<String, Long> {
        val src = item.sourceTxId ?: return emptyMap()
        val (amountBefore, noteBefore) = repository.amountAndNote(src) ?: return emptyMap()
        val (owedBefore, sharesBefore) = repository.splitState(src) ?: return emptyMap()
        val settledBefore = repository.db.transactionDao().findById(src)
        val change = repository.refundExpense(src, amountMinor) ?: return emptyMap()
        val now = _returns.value.firstOrNull { it.id == item.id } ?: item
        updateReturn(com.justtrack.app.domain.Returns.move(now, com.justtrack.app.domain.ReturnStage.REFUNDED, today()).copy(
            refundedMinor = change.appliedMinor, refundTxId = null, sourceAmountBefore = amountBefore, sourceNoteBefore = noteBefore,
            sourceOwedBefore = owedBefore, sourceSharesBefore = sharesBefore,
            sourceSettledBefore = settledBefore?.tripSettledMinor, sourceSettledSharesBefore = settledBefore?.tripSettledShares, heldTxIds = change.createdIds,
        ))
        return change.held
    }

    private fun heldSaid(held: Map<String, Long>, currency: String): String =
        if (held.isEmpty()) "" else ". " + held.entries.joinToString(" and ") { (who, minor) -> "$who's ${MoneyFormat.formatCompact(minor, currency)}" } +
            " stays theirs: it goes to the next thing you buy for them, or give it back in Settle up"

    fun replacementCame(item: com.justtrack.app.domain.ReturnItem) {
        updateReturn(com.justtrack.app.domain.Returns.move(item, com.justtrack.app.domain.ReturnStage.REPLACED, today()))
        message.value = "Replacement came"
    }

    fun updateReturn(item: com.justtrack.app.domain.ReturnItem) = storeReturns(_returns.value.map { if (it.id == item.id) item else it })

    fun moveReturn(item: com.justtrack.app.domain.ReturnItem, stage: com.justtrack.app.domain.ReturnStage) {
        updateReturn(com.justtrack.app.domain.Returns.move(item, stage, today()))
        message.value = when (stage) {
            com.justtrack.app.domain.ReturnStage.REQUESTED -> "Return asked for. Pick a pickup day if there is one"
            com.justtrack.app.domain.ReturnStage.SENT -> "Sent back. Refund due by ${dayText(today() + item.refundDays)}"
            com.justtrack.app.domain.ReturnStage.KEPT -> "Keeping ${item.name}"
            com.justtrack.app.domain.ReturnStage.REJECTED -> "Marked as refused"
            else -> "Updated"
        }
    }

    fun deleteReturn(item: com.justtrack.app.domain.ReturnItem) = storeReturns(_returns.value.filterNot { it.id == item.id })

    /**
     * The money came back: [amountMinor] (less than paid if a fee was kept). Logged as income in a refund category
     * to [accountId], unless it was store credit or [log] is off.
     */
    fun refundCame(item: com.justtrack.app.domain.ReturnItem, amountMinor: Long, accountId: Long?, log: Boolean) = act {
        // Bought with an expense here: the refund comes off that expense, so the money is back in its account
        // and the order shows what it really cost, instead of the spend staying and an income being added.
        val source = item.sourceTxId
        if (log && amountMinor > 0L && source != null && repository.amountAndNote(source) != null) {
            val held = refundOnExpense(item, amountMinor)
            message.value = "Refund of ${MoneyFormat.formatCompact(amountMinor, item.currency)} put back" + (if (amountMinor < item.amountMinor) " (${MoneyFormat.formatCompact(item.amountMinor - amountMinor, item.currency)} kept by the shop)" else "") + heldSaid(held, item.currency)
            return@act
        }
        var txId: Long? = null
        if (log && amountMinor > 0L) {
            val accounts = db.accountDao().getAll()
            val account = accounts.firstOrNull { it.id == accountId } ?: accounts.firstOrNull { it.id == item.accountId } ?: accounts.first()
            val refundCategory = db.categoryDao().getAll().firstOrNull {
                it.type == com.justtrack.app.data.local.CategoryType.INCOME && !it.isArchived && it.name.contains("refund", ignoreCase = true)
            }
            txId = repository.saveTransaction(
                accountId = account.id, categoryId = refundCategory?.id, type = com.justtrack.app.data.local.TransactionType.INCOME,
                amountMinor = amountMinor, currency = item.currency, dateEpochDay = today(),
                description = "Refund: ${item.name}" + (item.store.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
            )
        }
        updateReturn(com.justtrack.app.domain.Returns.move(item, com.justtrack.app.domain.ReturnStage.REFUNDED, today()).copy(refundedMinor = amountMinor, refundTxId = txId, accountId = accountId ?: item.accountId))
        message.value = "Refund of ${MoneyFormat.formatCompact(amountMinor, item.currency)} noted" + if (amountMinor < item.amountMinor) " (${MoneyFormat.formatCompact(item.amountMinor - amountMinor, item.currency)} kept by the shop)" else ""
    }

    /** Back to waiting for the money; the refund entry it logged goes. */
    fun undoRefundCame(item: com.justtrack.app.domain.ReturnItem) = act("Back to waiting for the refund") {
        item.refundTxId?.let { repository.deleteTransaction(it) }
        val src = item.sourceTxId
        val before = item.sourceAmountBefore
        if (src != null && before != null) repository.restoreAmountAndNote(src, before, item.sourceNoteBefore.orEmpty(), item.sourceOwedBefore, item.sourceSharesBefore, item.sourceSettledBefore, item.sourceSettledSharesBefore)
        // Friends' money the refund kept for them goes too.
        if (item.heldTxIds.isNotEmpty()) repository.deleteCreated(item.heldTxIds)
        val back = item.history.dropLast(1)
        updateReturn(item.copy(stage = back.lastOrNull()?.stage ?: com.justtrack.app.domain.ReturnStage.SENT, history = back, refundedMinor = 0L, refundTxId = null, sourceAmountBefore = null, sourceNoteBefore = null, sourceOwedBefore = null, sourceSharesBefore = null, sourceSettledBefore = null, sourceSettledSharesBefore = null, heldTxIds = emptyList()))
    }

    /** Undo: takes the bill's entries back out of your spending, and it waits for you again. */
    fun unlogBillDraft(draft: com.justtrack.app.domain.BillDraft) = act("Taken back out. ${draft.merchant.ifBlank { "The bill" }} is waiting again") {
        draft.loggedIds.forEach { repository.deleteTransaction(it) }
        storeDrafts(_billDrafts.value.map { if (it.id == draft.id) it.copy(loggedIds = emptyList(), loggedAtMillis = null) else it })
    }

    fun updateBillDraft(draft: com.justtrack.app.domain.BillDraft) = storeDrafts(_billDrafts.value.map { if (it.id == draft.id) draft else it })

    /**
     * For each logged split you paid for: who has paid you back, read from the entry itself, so marking someone paid
     * in Settle up (or undoing it) shows here too.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val billSplitPaid: StateFlow<Map<Long, Set<String>>> = _billDrafts.flatMapLatest { drafts ->
        val logged = drafts.filter { d -> d.split?.let { it.paidBy == com.justtrack.app.domain.DraftItem.ME } == true && d.loggedIds.isNotEmpty() }
        val ids = logged.flatMap { it.loggedIds }
        if (ids.isEmpty()) kotlinx.coroutines.flow.flowOf(emptyMap())
        else db.transactionDao().observeByIds(ids).map { rows ->
            logged.associate { d ->
                val paid = rows.filter { it.id in d.loggedIds }.flatMap { com.justtrack.app.domain.SplitPaid.paidOn(it) }
                d.id to d.split!!.people.filter { p -> paid.any { it.equals(splitName(p), ignoreCase = true) } }.toSet()
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private fun splitName(n: String) = n.replace(",", " ").replace(";", " ").replace("=", " ").trim()

    /**
     * Marks [person] as having paid their share of a split, or takes it back. Once the split is logged and you paid,
     * this also changes the entry, so Settle up and the trip agree.
     */
    fun setBillSplitPaid(draft: com.justtrack.app.domain.BillDraft, person: String, paid: Boolean) {
        val plan = draft.split ?: return
        val settled = if (paid) (plan.settled + person).distinct() else plan.settled.filterNot { it == person }
        storeDrafts(_billDrafts.value.map { if (it.id == draft.id) it.copy(split = plan.copy(settled = settled)) else it })
        if (plan.paidBy != com.justtrack.app.domain.DraftItem.ME || draft.loggedIds.isEmpty()) return
        act(if (paid) "${person} paid you back" else "${person} owes you again") {
            draft.loggedIds.forEach { id ->
                val tx = db.transactionDao().findById(id) ?: return@forEach
                com.justtrack.app.domain.SplitPaid.mark(tx, splitName(person), paid)?.let { db.transactionDao().update(it) }
            }
            repository.notifyChanged()
        }
    }

    fun deleteBillDraft(id: Long) = storeDrafts(_billDrafts.value.filterNot { it.id == id })

    /** Logs the draft: one expense per category, split with friends if picked; remembers your picks for next time. */
    fun approveBillDraft(draft: com.justtrack.app.domain.BillDraft) {
        val entries = com.justtrack.app.domain.BillDrafts.entries(draft)
        if (entries.isEmpty() || draft.isLogged) return
        act("Logged ${draft.merchant.ifBlank { "the bill" }}: ${entries.size} ${if (entries.size == 1) "entry" else "entries"}, ${MoneyFormat.formatCompact(entries.sumOf { it.amountMinor }, draft.currency)}") {
            val accounts = db.accountDao().getAll()
            val account = accounts.firstOrNull { it.id == draft.accountId } ?: accounts.first()
            val ids = entries.map { entry ->
                repository.saveTransaction(
                    accountId = account.id,
                    categoryId = entry.categoryId,
                    type = com.justtrack.app.data.local.TransactionType.EXPENSE,
                    amountMinor = entry.amountMinor,
                    currency = draft.currency,
                    dateEpochDay = draft.dateEpochDay,
                    description = entry.note,
                    tripTag = draft.tripTag,
                    tripSplitWith = entry.shares.keys.joinToString(",").ifEmpty { null },
                    tripOwedMinor = entry.shares.values.sum(),
                    tripSplitShares = entry.shares.takeIf { it.isNotEmpty() }?.let { com.justtrack.app.domain.TripSplitCodec.encodeShares(it) },
                )
            }
            learnPrefs.edit().apply {
                draft.items.forEach { item -> item.categoryId?.let { putLong("item:" + item.name.trim().lowercase(), it) } }
                if (draft.merchant.isNotBlank()) putLong("shop:" + draft.merchant.trim().lowercase(), account.id)
            }.apply()
            storeDrafts(_billDrafts.value.map { if (it.id == draft.id) it.copy(loggedIds = ids, loggedAtMillis = System.currentTimeMillis()) else it })
        }
    }

    /** A bill split by who had what: you paid → the whole bill, with what each friend owes you; a friend paid → your share, owed to them. */
    fun approveBillSplit(draft: com.justtrack.app.domain.BillDraft, result: com.justtrack.app.domain.BillSplit.Result) {
        val plan = draft.split ?: return
        if (draft.isLogged) return
        val me = com.justtrack.app.domain.DraftItem.ME
        val mine = result.of(me)?.totalMinor ?: 0L
        val payer = plan.paidBy
        val clean = { n: String -> n.replace(",", " ").replace(";", " ").replace("=", " ").trim() }
        act("Logged ${draft.merchant.ifBlank { "the bill" }}: your share ${MoneyFormat.formatCompact(mine, draft.currency)}") {
            val accounts = db.accountDao().getAll()
            val account = accounts.firstOrNull { it.id == draft.accountId } ?: accounts.first()
            val myLines = result.of(me)?.lines.orEmpty()
            val category = myLines.maxByOrNull { it.amountMinor }?.let { l -> draft.items.firstOrNull { it.id == l.itemId }?.categoryId }
                ?: draft.items.firstNotNullOfOrNull { it.categoryId }
            val note = "${draft.merchant.ifBlank { "Bill" }} · split ${plan.people.size} ways" +
                myLines.joinToString(", ", prefix = ": ") { it.name }.takeIf { myLines.isNotEmpty() }.orEmpty()
            val id = if (payer == me) {
                val owed = result.owedTo(me).mapKeys { clean(it.key) }.filterKeys { it.isNotEmpty() }
                repository.saveTransaction(
                    accountId = account.id, categoryId = category, type = com.justtrack.app.data.local.TransactionType.EXPENSE,
                    amountMinor = result.totalMinor, currency = draft.currency, dateEpochDay = draft.dateEpochDay, description = note.take(240),
                    tripTag = draft.tripTag,
                    tripSplitWith = owed.keys.joinToString(",").ifEmpty { null },
                    tripOwedMinor = owed.values.sum(),
                    tripSplitShares = owed.takeIf { it.isNotEmpty() }?.let { com.justtrack.app.domain.TripSplitCodec.encodeShares(it) },
                )
            } else {
                val who = clean(payer)
                repository.saveTransaction(
                    accountId = account.id, categoryId = category, type = com.justtrack.app.data.local.TransactionType.EXPENSE,
                    amountMinor = mine, currency = draft.currency, dateEpochDay = draft.dateEpochDay, description = note.take(240),
                    tripTag = draft.tripTag, tripSplitWith = who, tripOwedMinor = mine, tripPaidBy = who,
                )
            }
            // Anyone already marked paid before logging has paid you back on the entry too.
            if (payer == me) plan.settled.filter { it != me }.forEach { p ->
                val tx = db.transactionDao().findById(id) ?: return@forEach
                com.justtrack.app.domain.SplitPaid.mark(tx, clean(p), true)?.let { db.transactionDao().update(it) }
            }
            storeDrafts(_billDrafts.value.map { if (it.id == draft.id) it.copy(loggedIds = listOf(id), loggedAtMillis = System.currentTimeMillis()) else it })
        }
    }

    fun deleteTitle(item: WatchItemEntity) = act(null) { db.watchDao().deleteById(item.id) }

    private val everyJob = db.sideJobDao().observeAll()
    val sideJobs: StateFlow<List<SideJobEntity>> = everyJob.map { all -> all.filterNot { it.about.archived } }.held()
    val archivedJobs: StateFlow<List<SideJobEntity>> = everyJob.map { all -> all.filter { it.about.archived } }.held()

    fun archiveJob(job: SideJobEntity, on: Boolean) = act(if (on) null else "Job is back") {
        // Its clock stops too, or it would run unseen.
        db.sideJobDao().upsert(job.with(job.about.stopped(System.currentTimeMillis()).copy(archived = on)))
        if (on) undo.add("job", { db.sideJobDao().upsert(job) }) { n -> if (n == 1) "Job moved to the archive" else "$n jobs moved to the archive" }
    }

    fun saveJobs(jobs: List<SideJobEntity>) = act(if (jobs.size == 1) "Job added" else "${jobs.size} jobs added") { jobs.forEach { db.sideJobDao().upsert(it) } }

    /** The clock, a reminder sent: saved without saying so. */
    fun noteJob(job: SideJobEntity) = act { db.sideJobDao().upsert(job) }

    fun saveJob(job: SideJobEntity) = act(if (job.id == 0L) "Job added" else "Saved") { db.sideJobDao().upsert(job) }

    fun deleteJob(job: SideJobEntity) = act("Job removed") { repository.deleteSideJob(job.id) }

    init {
        // The first time the app opens on a new day, habits untick.
        val prefs = application.getSharedPreferences("just_track_lists", android.content.Context.MODE_PRIVATE)
        val day = java.time.LocalDate.now()
        if (prefs.getLong("habits_reset_day", 0L) < day.toEpochDay()) {
            act {
                val zone = java.time.ZoneId.systemDefault()
                db.todoDao().resetHabits(
                    todayStartMillis = day.atStartOfDay(zone).toInstant().toEpochMilli(),
                    yesterdayStartMillis = day.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
                )
                prefs.edit().putLong("habits_reset_day", day.toEpochDay()).apply()
            }
        }
    }

    val todoLists: StateFlow<List<TodoListEntity>> = db.todoDao().observeLists().held()
    val todoItems: StateFlow<List<TodoItemEntity>> = db.todoDao().observeItems().held()

    /** Saves a list; for a new one, [onMade] gets its id. */
    fun saveList(list: TodoListEntity, onMade: (Long) -> Unit = {}) = act {
        val order = if (list.id == 0L) (todoLists.value.maxOfOrNull { it.sortOrder } ?: 0) + 1 else list.sortOrder
        val id = db.todoDao().upsertList(list.copy(sortOrder = order))
        if (list.id == 0L) onMade(id)
        listsChanged()
    }

    fun deleteList(list: TodoListEntity) = act("${list.name} deleted") {
        todoItems.value.filter { it.listId == list.id }.forEach { com.justtrack.app.notifications.ListReminders.cancel(app, it.id) }
        db.todoDao().deleteItemsOf(list.id)
        db.todoDao().deleteList(list.id)
    }

    /** Each line becomes an item; a line that's only a link keeps it as the link. */
    fun addItems(listId: Long, text: String) = act {
        var order = todoItems.value.filter { it.listId == listId }.maxOfOrNull { it.sortOrder } ?: 0
        text.lines().map { it.trim().removePrefix("- ").removePrefix("• ").trim() }.filter { it.isNotEmpty() }.forEach { line ->
            val link = Regex("""https?://\S+""").find(line)?.value
            val words = link?.let { line.replace(it, "").trim() }.orEmpty()
            val named = if (link == null) line else words.ifEmpty { linkTitle(link) }
            val (text, price) = splitPrice(named)
            db.todoDao().upsertItem(
                TodoItemEntity(
                    listId = listId,
                    text = text,
                    url = link.orEmpty(),
                    priceMinor = price,
                    sortOrder = ++order,
                ),
            )
        }
    }

    private val app get() = getApplication<Application>()

    /** The widget shows lists, so it follows every change. */
    private fun listsChanged() = com.justtrack.app.widget.JustTrackWidgetUpdater.refreshAllAsync(app)

    /** Everything at once, on [list] or on a new one when it has no id yet. */
    fun addThings(list: TodoListEntity, things: List<com.justtrack.app.domain.ListAi.Thing>, onMade: (Long) -> Unit = {}) = act {
        val id = if (list.id != 0L) list.id else db.todoDao().upsertList(list.copy(sortOrder = (todoLists.value.maxOfOrNull { it.sortOrder } ?: 0) + 1))
        var order = todoItems.value.filter { it.listId == id }.maxOfOrNull { it.sortOrder } ?: 0
        things.forEach { db.todoDao().upsertItem(TodoItemEntity(listId = id, text = it.text, note = it.note, priceMinor = it.priceMinor, sortOrder = ++order)) }
        onMade(id)
        listsChanged()
    }

    fun saveItem(item: TodoItemEntity) = act {
        val old = db.todoDao().findItem(item.id)
        // A new time means it should go off again.
        val saved = if (old != null && old.remindAtMillis != item.remindAtMillis) item.copy(remindedAtMillis = null) else item
        val id = db.todoDao().upsertItem(saved)
        com.justtrack.app.notifications.ListReminders.sync(app, saved.copy(id = if (saved.id == 0L) id else saved.id))
        listsChanged()
    }

    fun setDone(item: TodoItemEntity, done: Boolean) = act {
        db.todoDao().setDone(item.id, done, if (done) System.currentTimeMillis() else null)
        if (item.repeatDaily && done != item.isDone) db.todoDao().addToStreak(item.id, if (done) 1 else -1)
        com.justtrack.app.notifications.ListReminders.sync(app, item.copy(isDone = done))
        listsChanged()
    }

    /** Things shared from another app, to a list or a new one. */
    fun addToListOrNew(listId: Long?, newName: String, things: List<String>) = act {
        val id = listId ?: db.todoDao().upsertList(
            TodoListEntity(name = newName.ifBlank { "New list" }, emoji = "📝", sortOrder = (todoLists.value.maxOfOrNull { it.sortOrder } ?: 0) + 1),
        )
        addItems(id, things.joinToString("\n"))
        val name = if (listId == null) newName.ifBlank { "New list" } else todoLists.value.firstOrNull { it.id == listId }?.name.orEmpty()
        message.value = "Added ${things.size} to $name"
    }

    /** A copy with everything unticked: a packing list for the next trip. */
    fun duplicateList(list: TodoListEntity, onMade: (Long) -> Unit) = act("Copied ${list.name}") {
        val id = db.todoDao().upsertList(
            list.copy(id = 0L, name = "${list.name} (copy)", isPinned = false, isArchived = false, sortOrder = (todoLists.value.maxOfOrNull { it.sortOrder } ?: 0) + 1, createdAtMillis = System.currentTimeMillis()),
        )
        todoItems.value.filter { it.listId == list.id }.forEach {
            db.todoDao().upsertItem(it.copy(id = 0L, listId = id, isDone = false, doneAtMillis = null, streak = 0, expenseTxId = null, remindAtMillis = null, remindedAtMillis = null))
        }
        onMade(id)
    }

    fun deleteItem(item: TodoItemEntity) = act {
        db.todoDao().deleteItem(item.id)
        com.justtrack.app.notifications.ListReminders.cancel(app, item.id)
        listsChanged()
    }

    fun restoreItem(item: TodoItemEntity) = act {
        db.todoDao().upsertItem(item)
        com.justtrack.app.notifications.ListReminders.sync(app, item)
        listsChanged()
    }

    fun restoreList(list: TodoListEntity, items: List<TodoItemEntity>) = act("${list.name} is back") {
        db.todoDao().upsertList(list)
        items.forEach {
            db.todoDao().upsertItem(it)
            com.justtrack.app.notifications.ListReminders.sync(app, it)
        }
        listsChanged()
    }

    fun clearDone(listId: Long) = act("Cleared") { db.todoDao().clearDone(listId) }

    fun deleteCoupon(coupon: CouponEntity) =
        act {
            db.cardDao().deleteCoupon(coupon.id)
            undo.add("coupon", { db.cardDao().upsertCoupon(coupon) }) { n -> if (n == 1) "${coupon.title} removed" else "$n coupons removed" }
        }
}

/** "amazon.in" for a link, as a stand-in name. */
internal fun linkTitle(url: String): String =
    runCatching { java.net.URI(url).host.removePrefix("www.").removePrefix("m.") }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Link"

/**
 * "shoes 2500", "jacket ₹3,999", "mx master 9k": the text and the price in minor units. A number counts as
 * a price only after the words, and only with ₹/rs, a k, or when it's 100 or more ("2 towels" stays as it is).
 */
internal fun splitPrice(text: String): Pair<String, Long?> {
    val m = Regex("""^(.*?\S)\s*[-–:@]?\s*(?:(₹|rs\.?|inr)\s*)?(\d[\d,]*(?:\.\d{1,2})?)\s*(k)?\s*(?:/-|rs|rupees)?$""", RegexOption.IGNORE_CASE).find(text.trim())
        ?: return text to null
    val words = m.groupValues[1].trim()
    if (words.none { it.isLetter() }) return text to null
    val number = m.groupValues[3].replace(",", "").toDoubleOrNull() ?: return text to null
    val marked = m.groupValues[2].isNotEmpty() || m.groupValues[4].isNotEmpty()
    val rupees = if (m.groupValues[4].isNotEmpty()) number * 1000 else number
    if (!marked && rupees < 100) return text to null
    return words to Math.round(rupees * 100)
}
