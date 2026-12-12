package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.getInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Where a friend's payback lands: the default account, one picked, or the card itself. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PaybackAccountTest {
    @get:Rule val fresh = FreshDatabase()
    private val repository get() = TrackerRepository(ApplicationProvider.getApplicationContext<Application>())
    private val db get() = JustTrackDatabase.getInstance(ApplicationProvider.getApplicationContext<Application>())
    private suspend fun balances() = repository.observeAccountBalances().first().associate { it.accountId to it.currentBalanceMinor }

    private suspend fun setUp(): Triple<Long, Long, Long> {
        repository.ensureSeeded()
        repository.saveCreditCard(CardEntity(name = "Card", kind = CardKind.CREDIT, limitMinor = 500_000L, billDay = 14, dueDay = 3), 0L)
        val card = db.cardDao().getAll().single { it.kind == CardKind.CREDIT }.accountId!!
        val others = db.accountDao().getAll().filter { it.id != card }
        return Triple(card, others[0].id, others[1].id)
    }

    private suspend fun dinner(account: Long, friend: String) = repository.saveTransaction(
        accountId = account, categoryId = null, type = TransactionType.EXPENSE, amountMinor = 100_000, dateEpochDay = 20_000,
        description = "Dinner", tripSplitWith = friend, tripOwedMinor = 50_000, tripSplitShares = "$friend=50000",
    )

    @Test
    fun `card paybacks go to the first account, or where they were picked, or the card`() = runBlocking {
        val (card, bank, cash) = setUp()
        val id = dinner(card, "Rahul")
        repository.settleFriendExpenseReduction("Rahul", 50_000)
        assertEquals(-100_000L, balances()[card])
        assertEquals(50_000L, balances()[bank])

        db.transactionDao().setPaybackAccount(listOf(id), cash)
        assertEquals(0L, balances()[bank])
        assertEquals(50_000L, balances()[cash])
        assertEquals("the card is still owed in full", -100_000L, balances()[card])

        db.transactionDao().setPaybackAccount(listOf(id), card)
        assertEquals(0L, balances()[cash])
        assertEquals("they paid the card: half is owed", -50_000L, balances()[card])
    }

    @Test
    fun `bank paybacks stay in the bank unless picked elsewhere`() = runBlocking {
        val (_, bank, cash) = setUp()
        val id = dinner(bank, "Ravi")
        repository.settleFriendExpenseReduction("Ravi", 50_000)
        assertEquals(-50_000L, balances()[bank])
        db.transactionDao().setPaybackAccount(listOf(id), cash)
        assertEquals(-100_000L, balances()[bank])
        assertEquals(50_000L, balances()[cash])
    }

    @Test
    fun `paying back a friend who paid keeps spend and clears the debt`() = runBlocking {
        val (_, bank, _) = setUp()
        repository.saveTransaction(
            accountId = bank, categoryId = null, type = TransactionType.EXPENSE, amountMinor = 25_000, dateEpochDay = 20_000,
            description = "biriyani", tripSplitWith = "Revanth", tripOwedMinor = 25_000, tripPaidBy = "Revanth",
        )
        fun spend() = runBlocking { db.transactionDao().getAll().sumOf { com.justtrack.app.domain.mySpendMinor(it.type, it.amountMinor, it.tripPaidBy, it.tripOwedMinor) } }
        assertEquals(25_000L, spend())
        assertEquals(0L, balances()[bank])
        assertEquals(25_000L, repository.payFriendBack("Revanth", 25_000, bank, 20_001, "revanth gpay"))
        assertEquals(25_000L, spend())
        assertEquals(-25_000L, balances()[bank])
        assertEquals(0, db.transactionDao().getAll().count { it.tripPaidBy != null && it.tripOwedMinor > 0L })
    }
}
