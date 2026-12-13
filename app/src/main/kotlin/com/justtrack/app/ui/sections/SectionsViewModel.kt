package com.justtrack.app.ui.sections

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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Cards & coupons, Places, Watchlist and Side income. */
class SectionsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TrackerRepository(application)
    private val db = repository.db

    private fun <T> Flow<List<T>>.held(): StateFlow<List<T>> = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Shown once at the bottom of the screen. */
    val message = MutableStateFlow<String?>(null)

    private fun act(said: String? = null, work: suspend () -> Unit) {
        viewModelScope.launch {
            work()
            if (said != null) message.value = said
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

    fun topUp(card: CardEntity, amountMinor: Long) = act {
        repository.topUpCard(card.id, amountMinor)
        val left = MoneyFormat.format(repository.cardBalance(card.id) ?: 0L, card.currency)
        message.value = "${card.name} topped up, $left on it now"
    }

    fun correctBalance(card: CardEntity, balanceMinor: Long) = act("Balance corrected") { repository.setCardBalance(card.id, balanceMinor) }

    fun removeMove(move: CardMoveEntity) = act { db.cardDao().deleteMove(move.id) }

    fun saveCoupon(coupon: CouponEntity) = act("Saved") { db.cardDao().upsertCoupon(coupon) }

    fun useCoupon(coupon: CouponEntity, used: Boolean) =
        act { db.cardDao().upsertCoupon(coupon.copy(usedEpochDay = if (used) today() else null)) }

    val places: StateFlow<List<PlaceEntity>> = db.placeDao().observeAll().held()
    val placeVisits: StateFlow<List<PlaceVisitEntity>> = db.placeDao().observeVisits().held()

    fun savePlace(place: PlaceEntity) = act(if (place.id != 0L) "Saved" else if (place.isBucket) "Added to your bucket list" else "Saved to Places") { db.placeDao().upsert(place) }

    fun deletePlace(place: PlaceEntity) = act("${place.name} removed") { repository.deletePlace(place.id) }

    fun visitPlace(place: PlaceEntity) = act {
        db.placeDao().addVisit(PlaceVisitEntity(placeId = place.id, dateEpochDay = today()))
        if (!place.isDone) db.placeDao().upsert(place.copy(isDone = true))
    }

    fun removeVisit(place: PlaceEntity, day: Long) = act { db.placeDao().deleteVisit(place.id, day) }

    val watchlist: StateFlow<List<WatchItemEntity>> = db.watchDao().observeAll().held()

    fun saveTitle(item: WatchItemEntity) = act(if (item.id == 0L) "Added to your watchlist" else null) { db.watchDao().upsert(item) }

    fun deleteTitle(item: WatchItemEntity) = act("${item.title} removed") { db.watchDao().deleteById(item.id) }

    val sideJobs: StateFlow<List<SideJobEntity>> = db.sideJobDao().observeAll().held()

    fun saveJob(job: SideJobEntity) = act(if (job.id == 0L) "Job added" else "Saved") { db.sideJobDao().upsert(job) }

    fun deleteJob(job: SideJobEntity) = act("Job removed") { repository.deleteSideJob(job.id) }

    val todoLists: StateFlow<List<TodoListEntity>> = db.todoDao().observeLists().held()
    val todoItems: StateFlow<List<TodoItemEntity>> = db.todoDao().observeItems().held()

    /** Saves a list; for a new one, [onMade] gets its id. */
    fun saveList(list: TodoListEntity, onMade: (Long) -> Unit = {}) = act {
        val order = if (list.id == 0L) (todoLists.value.maxOfOrNull { it.sortOrder } ?: 0) + 1 else list.sortOrder
        val id = db.todoDao().upsertList(list.copy(sortOrder = order))
        if (list.id == 0L) onMade(id)
    }

    fun deleteList(list: TodoListEntity) = act("${list.name} deleted") {
        db.todoDao().deleteItemsOf(list.id)
        db.todoDao().deleteList(list.id)
    }

    /** Each line becomes an item; a line that's only a link keeps it as the link. */
    fun addItems(listId: Long, text: String) = act {
        var order = todoItems.value.filter { it.listId == listId }.maxOfOrNull { it.sortOrder } ?: 0
        text.lines().map { it.trim().removePrefix("- ").removePrefix("• ").trim() }.filter { it.isNotEmpty() }.forEach { line ->
            val link = Regex("""https?://\S+""").find(line)?.value
            val words = link?.let { line.replace(it, "").trim() }.orEmpty()
            db.todoDao().upsertItem(
                TodoItemEntity(
                    listId = listId,
                    text = if (link == null) line else words.ifEmpty { linkTitle(link) },
                    url = link.orEmpty(),
                    sortOrder = ++order,
                ),
            )
        }
    }

    fun saveItem(item: TodoItemEntity) = act { db.todoDao().upsertItem(item) }

    fun setDone(item: TodoItemEntity, done: Boolean) = act { db.todoDao().setDone(item.id, done, if (done) System.currentTimeMillis() else null) }

    fun deleteItem(item: TodoItemEntity) = act { db.todoDao().deleteItem(item.id) }

    fun restoreItem(item: TodoItemEntity) = act { db.todoDao().upsertItem(item) }

    fun clearDone(listId: Long) = act("Cleared") { db.todoDao().clearDone(listId) }

    fun deleteCoupon(coupon: CouponEntity) = act("${coupon.title} removed") { db.cardDao().deleteCoupon(coupon.id) }
}

/** "amazon.in" for a link, as a stand-in name. */
internal fun linkTitle(url: String): String =
    runCatching { java.net.URI(url).host.removePrefix("www.").removePrefix("m.") }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Link"
