package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.InvestmentMoveEntity
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.AccountLedger
import com.justtrack.app.domain.CARD_ONLY_SINCE_MILLIS
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import kotlin.random.Random

/** Account history and the balances shown everywhere else are worked out in two places, and have to agree. */
@RunWith(RobolectricTestRunner::class)
class AccountLedgerTest {
    @get:Rule
    val fresh = FreshDatabase()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val repository get() = TrackerRepository(context)
    private val db get() = JustTrackDatabase.getInstance(context)
    private val today = LocalDate.now().toEpochDay()

    private suspend fun accounts() = db.accountDao().getAccountBalancesOnce(today)
    private suspend fun balance(id: Long) = accounts().first { it.accountId == id }.currentBalanceMinor

    /** Every account's lines, up to today, end on the balance shown for it. */
    private suspend fun assertAgree(what: String) {
        val rows = accounts()
        val entries = db.transactionDao().observeAllDetails(null).first()
        val moves = db.investmentDao().getMoves()
        rows.forEach { a ->
            val lines = AccountLedger.lines(a.accountId, rows, entries, moves).filter { it.dateEpochDay <= today }
            assertEquals("$what: ${a.name}", a.currentBalanceMinor, a.initialBalanceMinor + lines.sumOf { it.amountMinor })
        }
    }

    private suspend fun bank(name: String, balance: Long, order: Int) = db.accountDao().insert(AccountEntity(name = name, initialBalanceMinor = balance, sortOrder = order))

    private suspend fun ride(bank: Long, card: Long, amount: Long): Long =
        repository.saveTransaction(accountId = bank, categoryId = null, type = TransactionType.EXPENSE, amountMinor = amount, dateEpochDay = today, description = "Metro")
            .also { db.cardDao().payWith(it, card) }

    @Test
    fun `a metro ride comes off the card and never the bank, topped up or not`() = runBlocking {
        repository.ensureSeeded()
        val bank = bank("Bank A", 1_00_000, 0)
        val card = repository.addCard(CardEntity(name = "Metro", kind = CardKind.METRO), 20_000)
        ride(bank, card, 3_000)
        assertEquals("nothing put on the card from a bank", 1_00_000L, balance(bank))
        assertEquals(17_000L, repository.cardBalance(card))
        repository.topUpCard(card, 10_000, fromAccountId = bank)
        ride(bank, card, 4_000)
        assertEquals("only the top-up left the bank", 90_000L, balance(bank))
        assertEquals(23_000L, repository.cardBalance(card))
        assertAgree("rides and a top-up")
    }

    @Test
    fun `deleting a card doesn't put its rides on the bank`() = runBlocking {
        repository.ensureSeeded()
        val bank = bank("Bank A", 1_00_000, 0)
        val card = repository.addCard(CardEntity(name = "Metro", kind = CardKind.METRO), 0)
        // One from before the change, which came off the bank as well, and has to stay that way.
        val old = db.transactionDao().insert(
            TransactionEntity(accountId = bank, type = TransactionType.EXPENSE, amountMinor = 1_000, dateEpochDay = today - 60, createdAtMillis = CARD_ONLY_SINCE_MILLIS - 60 * 86_400_000L, cardId = card),
        )
        repository.topUpCard(card, 10_000, fromAccountId = bank)
        ride(bank, card, 4_000)
        assertEquals(89_000L, balance(bank))
        repository.deleteCard(card)
        assertEquals(89_000L, balance(bank))
        assertNull(db.transactionDao().findById(old)!!.cardId)
        assertAgree("after deleting the card")
    }

    @Test
    fun `taking back a top-up from either side undoes both, and only one of two alike`() = runBlocking {
        repository.ensureSeeded()
        val bank = bank("Bank A", 1_00_000, 0)
        val card = repository.addCard(CardEntity(name = "Metro", kind = CardKind.METRO), 0)
        repository.topUpCard(card, 5_000, fromAccountId = bank)
        repository.topUpCard(card, 5_000, fromAccountId = bank)
        repository.removeCardMove(db.cardDao().getMoves().first())
        assertEquals(95_000L, balance(bank))
        assertEquals(5_000L, repository.cardBalance(card))
        val paid = db.transactionDao().getAll().single { it.type == TransactionType.TRANSFER }
        val undo = repository.deleteTransactionUndoable(paid.id)!!
        assertEquals(1_00_000L, balance(bank))
        assertEquals(0L, repository.cardBalance(card))
        undo()
        assertEquals(95_000L, balance(bank))
        assertEquals(5_000L, repository.cardBalance(card))
    }

    @Test
    fun `history agrees with every balance for any mix of entries`() = runBlocking {
        repository.ensureSeeded()
        val banks = listOf(bank("Bank A", 5_00_000, 0), bank("Bank B", 20_000, 1), bank("Bank C", 0, 2))
        val metro = repository.addCard(CardEntity(name = "Metro", kind = CardKind.METRO), 30_000)
        val gift = repository.addCard(CardEntity(name = "Gift", kind = CardKind.GIFT), 50_000)
        val credit = repository.saveCreditCard(CardEntity(name = "Credit", kind = CardKind.CREDIT), 70_000)
        val all = banks + db.cardDao().findById(credit)!!.accountId!!
        val r = Random(7)
        repeat(400) { n ->
            val type = TransactionType.entries.random(r)
            val from = all.random(r)
            val topUp = type == TransactionType.TRANSFER && r.nextInt(4) == 0
            val shared = type == TransactionType.EXPENSE && r.nextInt(3) == 0
            db.transactionDao().insert(
                TransactionEntity(
                    accountId = from, type = type, amountMinor = r.nextLong(100, 50_000), dateEpochDay = today - r.nextLong(-5, 200),
                    createdAtMillis = CARD_ONLY_SINCE_MILLIS + r.nextLong(-200, 5) * 86_400_000L + n,
                    transferAccountId = if (type == TransactionType.TRANSFER && !topUp) all.filter { it != from }.random(r) else null,
                    cardId = if (topUp || (type == TransactionType.EXPENSE && r.nextInt(3) == 0)) listOf(metro, gift).random(r) else null,
                    tripPaidBy = if (shared && r.nextBoolean()) "Ravi" else null,
                    tripSettledMinor = if (shared) r.nextLong(0, 9_000) else 0L,
                    paybackAccountId = if (shared && r.nextBoolean()) all.random(r) else null,
                ),
            )
            if (n % 10 == 0) db.investmentDao().addMove(InvestmentMoveEntity(investmentId = 1, accountId = banks.random(r), amountMinor = r.nextLong(-20_000, 20_000), dateEpochDay = today - r.nextLong(-3, 100)))
        }
        assertAgree("a mix")
        repository.deleteCard(metro)
        assertAgree("a mix, one card gone")
    }
}
