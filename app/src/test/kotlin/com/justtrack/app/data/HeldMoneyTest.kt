package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.domain.SettleUp
import com.justtrack.app.domain.isYours
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * You order something for Ravi on your card, he pays you back into the bank, the order is cancelled and refunded,
 * and he asks for something ₹100 dearer. Every step keeps the accounts, your spending, your income and what's owed true.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class HeldMoneyTest {
    @get:Rule val fresh = FreshDatabase()
    private val repository get() = TrackerRepository(ApplicationProvider.getApplicationContext<Application>())
    private val db get() = JustTrackDatabase.getInstance(ApplicationProvider.getApplicationContext<Application>())
    private suspend fun balances() = repository.observeAccountBalances().first().associate { it.accountId to it.currentBalanceMinor }
    private suspend fun rows() = repository.observeAllTransactions(null).first()
    private suspend fun spend() = rows().filter { it.isYours && it.type == TransactionType.EXPENSE }.sumOf { com.justtrack.app.domain.mySpendMinor(it.type, it.amountMinor, it.tripPaidBy, it.tripOwedMinor) }
    private suspend fun income() = rows().filter { it.isYours && it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
    private suspend fun ravi() = SettleUp.people(rows()).firstOrNull { it.personName == "Ravi" } ?: com.justtrack.app.domain.SettleUpPerson("Ravi", 0L, 0L, emptyList())

    private suspend fun setUp(): Pair<Long, Long> {
        repository.ensureSeeded()
        repository.saveCreditCard(CardEntity(name = "Card", kind = CardKind.CREDIT, limitMinor = 500_000L, billDay = 14, dueDay = 3), 0L)
        val card = db.cardDao().getAll().single { it.kind == CardKind.CREDIT }.accountId!!
        val bank = db.accountDao().getAll().filter { it.id != card }.minWith(compareBy({ it.sortOrder }, { it.id })).id
        return card to bank
    }

    private suspend fun orderFor(account: Long, friend: String, minor: Long) = repository.saveTransaction(
        accountId = account, categoryId = null, type = TransactionType.EXPENSE, amountMinor = minor, dateEpochDay = 20_000,
        description = "Headphones", tripSplitWith = friend, tripOwedMinor = minor, tripSplitShares = "$friend=$minor",
    )

    /** Ordered for Ravi on the card, and he paid it all back into the bank. */
    private suspend fun paidOrder(): Triple<Long, Long, Long> {
        val (card, bank) = setUp()
        val id = orderFor(card, "Ravi", 100_000)
        repository.settleFriendExpenseReduction("Ravi", 100_000)
        assertEquals(-100_000L, balances()[card])
        assertEquals(100_000L, balances()[bank])
        assertEquals(0L, spend())
        assertEquals(0L, ravi().netOwedToYouMinor)
        return Triple(card, bank, id)
    }

    @Test
    fun `a cancelled order he'd paid for keeps his money as his, and his next order uses it`() = runBlocking {
        val (card, bank, id) = paidOrder()

        val refund = repository.refundExpense(id, 100_000)!!
        assertEquals(100_000L, refund.appliedMinor)
        assertEquals(mapOf("Ravi" to 100_000L), refund.held)
        assertEquals("the refund is back on the card", 0L, balances()[card])
        assertEquals("his money is still in the bank", 100_000L, balances()[bank])
        assertEquals(0L, spend())
        assertEquals("his money isn't your income", 0L, income())
        assertEquals("you hold ₹1,000 of his", -100_000L, ravi().netOwedToYouMinor)
        assertEquals(100_000L, ravi().heldMinor)

        // He asks for something ₹100 dearer: his ₹1,000 goes towards it.
        val next = orderFor(card, "Ravi", 110_000)
        val used = repository.useHeldMoney(next)!!
        assertEquals(mapOf("Ravi" to 100_000L), used.held)
        assertEquals(10_000L, db.transactionDao().findById(next)!!.tripOwedMinor)
        assertEquals(-110_000L, balances()[card])
        assertEquals(100_000L, balances()[bank])
        assertEquals(0L, spend() - 10_000L)
        assertEquals("he owes ₹100", 10_000L, ravi().netOwedToYouMinor)
        assertEquals(0L, ravi().heldMinor)

        repository.settleFriendExpenseReduction("Ravi", 10_000)
        assertEquals(0L, ravi().netOwedToYouMinor)
        assertEquals(110_000L, balances()[bank])
        assertEquals(0L, spend())
        assertEquals(0L, income())
        // The whole story stays in his list: the refunded order, his money kept, and the new order.
        val log = ravi().recentEntries.map { it.id }
        assertTrue("the refunded order is still listed", id in log)
        assertTrue("his money, used up, is still listed", refund.createdIds.all { it in log })
        assertTrue(next in log)
    }

    @Test
    fun `giving his money back clears it, from the bank or from another account`() = runBlocking {
        val (card, bank, id) = paidOrder()
        repository.refundExpense(id, 100_000)
        val cash = db.accountDao().getAll().first { it.id != card && it.id != bank }.id

        val back = repository.payFriendBack("Ravi", 100_000, cash, 20_002, "")
        assertEquals(100_000L, back.appliedMinor)
        assertEquals(0L, ravi().netOwedToYouMinor)
        assertEquals("the bank keeps what came in", 100_000L, balances()[bank])
        assertEquals("it left the cash", -100_000L, balances()[cash])
        assertEquals("giving it back isn't spending", 0L, spend())
        assertEquals(0L, balances()[card])
    }

    @Test
    fun `a part refund keeps only what he paid beyond his new share`() = runBlocking {
        val (card, bank, id) = paidOrder()
        repository.refundExpense(id, 40_000)
        val order = db.transactionDao().findById(id)!!
        assertEquals("he still owes nothing on what's left", 0L, order.tripOwedMinor)
        assertEquals(60_000L, order.tripSettledMinor)
        assertEquals(-60_000L, balances()[card])
        assertEquals(100_000L, balances()[bank])
        assertEquals(-40_000L, ravi().netOwedToYouMinor)
        assertEquals(0L, spend())
    }

    @Test
    fun `undoing the refund takes the held money away again`() = runBlocking {
        val (card, bank, id) = paidOrder()
        val refund = repository.refundExpense(id, 100_000)!!
        val entry = com.justtrack.app.data.local.UndoEntry(
            id = 1, kind = com.justtrack.app.data.local.UndoKind.REFUND, createdAtMillis = 0, title = "x",
            txBefore = refund.before, txAfter = refund.after, createdTxIds = refund.createdIds,
        )
        assertTrue(repository.undo(entry))
        assertEquals(-100_000L, balances()[card])
        assertEquals(100_000L, balances()[bank])
        assertEquals(0L, ravi().netOwedToYouMinor)
        assertEquals(0, db.transactionDao().getAll().count { it.via == "held" })
    }

    @Test
    fun `a refund on an order nobody paid back works as before`() = runBlocking {
        val (card, _) = setUp()
        val id = orderFor(card, "Ravi", 100_000)
        val refund = repository.refundExpense(id, 100_000)!!
        assertTrue(refund.held.isEmpty())
        assertEquals(0L, balances()[card])
        assertEquals(0L, db.transactionDao().findById(id)!!.tripOwedMinor)
        assertEquals(0L, ravi().netOwedToYouMinor)
    }
}
