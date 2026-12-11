package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.data.transfer.JsonBackupManager
import com.justtrack.app.domain.CreditCards
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CreditCardsTest {
    @get:Rule
    val fresh = FreshDatabase()

    private val repository get() = TrackerRepository(ApplicationProvider.getApplicationContext<Application>())
    private val db get() = JustTrackDatabase.getInstance(ApplicationProvider.getApplicationContext<Application>())

    private suspend fun card() = db.cardDao().getAll().single { it.kind == CardKind.CREDIT }
    private suspend fun balance(accountId: Long) = repository.observeAccountBalances().first().single { it.accountId == accountId }.currentBalanceMinor
    private suspend fun owed() = -balance(card().accountId!!)
    private suspend fun bank() = db.accountDao().getAll().first().id
    private suspend fun add(owedMinor: Long = 10_000L) {
        repository.ensureSeeded()
        repository.saveCreditCard(CardEntity(name = "Swiggy", kind = CardKind.CREDIT, limitMinor = 100_000L, billDay = 14, dueDay = 3), owedMinor)
    }
    private suspend fun spend(amount: Long, day: Long = 20_000) =
        repository.saveTransaction(accountId = card().accountId!!, categoryId = null, type = TransactionType.EXPENSE, amountMinor = amount, dateEpochDay = day, description = "Food")

    @Test
    fun `expenses raise what's owed and paying the bill lowers it`() = runBlocking {
        add()
        assertEquals(10_000L, owed())
        val bank = bank()
        val before = balance(bank)
        val id = spend(5_000)
        assertEquals(15_000L, owed())
        assertEquals("the bank isn't touched by the expense", before, balance(bank))
        repository.payCreditCard(card(), bank, 12_000, 20_001)
        assertEquals(3_000L, owed())
        assertEquals(before - 12_000, balance(bank))
        repository.deleteTransaction(id)
        assertEquals("paid more than was owed", -2_000L, owed())
        repository.setCreditOwed(card(), 700)
        assertEquals(700L, owed())
    }

    @Test
    fun `renaming the card renames its account, and a taken name still works`() = runBlocking {
        add()
        repository.saveCreditCard(card().copy(name = db.accountDao().getAll().first().name))
        val names = db.accountDao().getAll().map { it.name.lowercase() }
        assertEquals(names.size, names.toSet().size)
        assertEquals(10_000L, owed())
    }

    @Test
    fun `removing the card keeps its expenses and the bank's balance`() = runBlocking {
        add()
        val bank = bank()
        val id = spend(5_000)
        repository.payCreditCard(card(), bank, 2_000, 20_001)
        val before = balance(bank)
        val gone = card().accountId!!
        repository.deleteCreditCard(card())
        assertTrue(db.accountDao().getAll().none { it.id == gone })
        assertTrue(db.cardDao().getAll().none { it.kind == CardKind.CREDIT })
        assertEquals(bank, db.transactionDao().findById(id)!!.accountId)
        assertEquals(before, balance(bank))
    }

    @Test
    fun `a backup brings the card back, joined to its account`() = runBlocking {
        add()
        spend(5_000)
        val backup = repository.exportJsonBackup()
        repository.deleteCreditCard(card())
        repository.restoreJsonBackup(backup)
        assertEquals(15_000L, owed())
        assertEquals(100_000L, card().limitMinor)
    }

    @Test
    fun `a backup from before cards leaves what's owed alone`() = runBlocking {
        val old = run {
            repository.ensureSeeded()
            JsonBackupManager.encodeBackup(db.accountDao().getAll(), db.categoryDao().getAll(), emptyList()).replace(Regex(""""cards": \[]"""), "\"cards\": null")
        }
        add()
        spend(5_000)
        repository.restoreJsonBackup(old)
        assertNotEquals(null, card().accountId)
        assertEquals(15_000L, owed())
    }

    @Test
    fun `the bill is what was owed on the bill day, less what's been paid`() = runBlocking {
        add()
        fun day(text: String) = LocalDate.parse(text)
        spend(5_000, day("2026-11-10").toEpochDays())
        spend(2_500, day("2026-11-20").toEpochDays())
        suspend fun on(text: String) = CreditCards.standing(card(), -owed(), repository.observeAllTransactions(null).first(), day(text))
        val bill = on("2026-11-25")
        assertEquals(15_000L, bill.billLeftMinor)
        assertEquals(2_500L, bill.sinceMinor)
        assertEquals(day("2026-12-03").toEpochDays(), bill.dueEpochDay)
        assertEquals(day("2026-12-14").toEpochDays(), bill.nextBillEpochDay)
        assertEquals(82_500L, bill.availableMinor)
        repository.payCreditCard(card(), bank(), 15_000, day("2026-11-26").toEpochDays())
        val paid = on("2026-11-27")
        assertEquals(0L, paid.billLeftMinor)
        assertEquals(2_500L, paid.owedMinor)
    }

    @Test
    fun `all cards together add up, and one without a limit doesn't change how much is used`() {
        val today = LocalDate.parse("2026-12-12")
        fun held(id: Long, owed: Long, limit: Long?, billDay: Int?, dueDay: Int?) =
            com.justtrack.app.domain.Cards.WithBalance(CardEntity(id = id, name = "Card $id", kind = CardKind.CREDIT, accountId = id, limitMinor = limit, billDay = billDay, dueDay = dueDay), -owed)
        val all = CreditCards.overview(listOf(held(1, 20_000, 100_000, 1, 20), held(2, 5_000, null, 5, 15), held(3, -1_000, 100_000, null, null)), emptyList(), today)
        assertEquals(25_000L, all.owedMinor)
        assertEquals(200_000L, all.limitMinor)
        assertEquals(181_000L, all.leftMinor)
        assertEquals(0.1f, all.used!!, 0.001f)
        assertEquals(25_000L, all.billLeftMinor)
        assertEquals("Card 2", all.nextDue!!.name)
        assertEquals(LocalDate.parse("2026-12-15").toEpochDays(), all.nextDue!!.epochDay)
    }
}
