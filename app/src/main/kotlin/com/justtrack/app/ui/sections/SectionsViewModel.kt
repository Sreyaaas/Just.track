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

    fun deleteCoupon(coupon: CouponEntity) = act("${coupon.title} removed") { db.cardDao().deleteCoupon(coupon.id) }
}
