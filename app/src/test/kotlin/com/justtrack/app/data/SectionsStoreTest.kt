package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceVisitEntity
import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.data.transfer.JsonBackupManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SectionsStoreTest {
    @get:Rule
    val fresh = FreshDatabase()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val repository get() = TrackerRepository(context)
    private val db get() = JustTrackDatabase.getInstance(context)

    private suspend fun ride(amount: Long, id: Long? = null, type: TransactionType = TransactionType.EXPENSE) =
        repository.saveTransaction(existingId = id, accountId = db.accountDao().getAll().first().id, categoryId = null, type = type, amountMinor = amount, dateEpochDay = 20_000, description = "Metro")

    @Test
    fun `the balance follows rides, top-ups, edits and deletes`() = runBlocking {
        repository.ensureSeeded()
        val card = repository.addCard(CardEntity(name = "Metro", kind = CardKind.METRO), 20_000)
        assertEquals(20_000L, repository.cardBalance(card))
        val ride = ride(3_000)
        db.cardDao().payWith(ride, card)
        assertEquals(17_000L, repository.cardBalance(card))
        ride(5_000, id = ride)
        assertEquals("an edited ride stays on the card", 15_000L, repository.cardBalance(card))
        repository.topUpCard(card, 10_000)
        assertEquals(25_000L, repository.cardBalance(card))
        repository.setCardBalance(card, 24_000)
        assertEquals(24_000L, repository.cardBalance(card))
        repository.deleteTransaction(ride)
        assertEquals(29_000L, repository.cardBalance(card))
        val other = ride(1_000).also { db.cardDao().payWith(it, card) }
        repository.deleteCard(card)
        assertNull(repository.cardBalance(card))
        assertEquals("the bank never paid for it, so it doesn't become the bank's", card, db.transactionDao().findById(other)!!.cardId)
        assertEquals(0, db.cardDao().getMoves().size)
    }

    @Test
    fun `a top-up from the bank comes off it once, and rides after it don't take from it again`() = runBlocking {
        repository.ensureSeeded()
        val bank = db.accountDao().getAll().first().id
        suspend fun bankNow() = db.accountDao().getAccountBalancesOnce(Long.MAX_VALUE / 2).first { it.accountId == bank }.currentBalanceMinor
        val today = java.time.LocalDate.now().toEpochDay()
        val card = repository.addCard(CardEntity(name = "Metro", kind = CardKind.METRO), 0)
        val old = repository.saveTransaction(accountId = bank, categoryId = null, type = TransactionType.EXPENSE, amountMinor = 4_000, dateEpochDay = today - 30, description = "Metro")
        db.cardDao().payWith(old, card)
        val start = bankNow()
        repository.topUpCard(card, 50_000, fromAccountId = bank)
        assertEquals(start - 50_000, bankNow())
        assertEquals(46_000L, repository.cardBalance(card))
        val ride = repository.saveTransaction(accountId = bank, categoryId = null, type = TransactionType.EXPENSE, amountMinor = 3_000, dateEpochDay = today, description = "Metro")
        db.cardDao().payWith(ride, card)
        assertEquals("the ride is on the card, not the bank again", start - 50_000, bankNow())
        assertEquals(43_000L, repository.cardBalance(card))
        val plain = repository.saveTransaction(accountId = bank, categoryId = null, type = TransactionType.EXPENSE, amountMinor = 1_000, dateEpochDay = today, description = "Tea")
        assertEquals("other spending still comes off", start - 51_000, bankNow())
        repository.deleteTransaction(plain)
        val move = db.cardDao().getMoves().first { it.kind == com.justtrack.app.data.local.CardMoveKind.TOP_UP }
        repository.removeCardMove(move)
        assertEquals("taking the top-up back gives the bank its money, and the ride stays the card's", start, bankNow())
        repository.topUpCard(card, 10_000)
        assertEquals("a cash top-up leaves the bank alone", start, bankNow())
    }

    @Test
    fun `a backup brings everything back, still joined up`() = runBlocking {
        repository.ensureSeeded()
        val card = repository.addCard(CardEntity(name = "Metro", kind = CardKind.METRO, categoryId = db.categoryDao().getAll().first().id), 20_000)
        db.cardDao().payWith(ride(3_000), card)
        db.cardDao().upsertCoupon(CouponEntity(title = "Voucher", valueMinor = 100))
        val place = db.placeDao().upsert(PlaceEntity(name = "Hampi", isBucket = true))
        db.placeDao().addVisit(PlaceVisitEntity(placeId = place, dateEpochDay = 5))
        db.watchDao().upsert(WatchItemEntity(title = "Dune", rating = 4))
        val job = db.sideJobDao().upsert(SideJobEntity(client = "Asha", amountMinor = 9_000))
        db.sideJobDao().linkTo(ride(9_000, type = TransactionType.INCOME), job)
        val backup = repository.exportJsonBackup()

        repository.deleteCard(card)
        repository.deletePlace(place)
        repository.deleteSideJob(job)
        db.watchDao().deleteAll()
        db.cardDao().deleteAllCoupons()
        repository.restoreJsonBackup(backup)

        assertEquals(17_000L, db.cardDao().getBalances().single().balanceMinor)
        val categoryId = db.cardDao().getAll().single().categoryId
        assertEquals(db.categoryDao().getAll().first().id, categoryId)
        assertEquals("Voucher", db.cardDao().getCoupons().single().title)
        assertEquals(db.placeDao().getAll().single().id, db.placeDao().getVisits().single().placeId)
        assertEquals(4, db.watchDao().getAll().single().rating)
        assertEquals(db.sideJobDao().getAll().single().id, db.transactionDao().getAll().single { it.type == TransactionType.INCOME }.jobId)
    }

    @Test
    fun `a backup from before cards leaves the balance alone`() = runBlocking {
        repository.ensureSeeded()
        val card = repository.addCard(CardEntity(name = "Metro", kind = CardKind.METRO), 20_000)
        db.cardDao().payWith(ride(3_000), card)
        repository.restoreJsonBackup(
            JsonBackupManager.encodeBackup(db.accountDao().getAll(), db.categoryDao().getAll(), emptyList())
                .replace(Regex(""""cards": \[]"""), "\"cards\": null"),
        )
        assertEquals(17_000L, repository.cardBalance(card))
    }
}
