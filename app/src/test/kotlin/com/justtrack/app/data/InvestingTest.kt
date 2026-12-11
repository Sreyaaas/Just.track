package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.getInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class InvestingTest {
    @get:Rule
    val fresh = FreshDatabase()

    private val repository get() = TrackerRepository(ApplicationProvider.getApplicationContext<Application>())
    private val db get() = JustTrackDatabase.getInstance(ApplicationProvider.getApplicationContext<Application>())
    private val fund = InvestmentEntity(name = "Index", kind = InvestmentKind.MUTUAL_FUND, investedMinor = 10_000, currentValueMinor = 10_000, dateEpochDay = 20_000)

    private suspend fun bank(): AccountEntity { repository.ensureSeeded(); return db.accountDao().getAll().first() }
    private suspend fun balance(id: Long) = repository.observeAccountBalances().first().single { it.accountId == id }.currentBalanceMinor
    private suspend fun item() = db.investmentDao().getAll().single()

    @Test
    fun `money comes off the account without being an expense, and can come back`() = runBlocking {
        val bank = bank().id
        val before = balance(bank)
        val id = repository.startInvestment(fund, bank)
        assertEquals(before - 10_000, balance(bank))
        repository.moveInvestmentMoney(id, 5_000, bank, 20_010)
        assertEquals(before - 15_000, balance(bank))
        assertEquals(15_000L, item().investedMinor)
        repository.upsertInvestment(item().copy(currentValueMinor = 20_000))
        repository.moveInvestmentMoney(id, -18_000, bank, 20_020)
        assertEquals(before + 3_000, balance(bank))
        assertEquals(2_000L, item().currentValueMinor)
        repository.undoInvestmentMove(db.investmentDao().getMoves().single { it.amountMinor < 0 })
        assertEquals(15_000L, item().investedMinor)
        assertEquals(20_000L, item().currentValueMinor)
        assertEquals("nothing is recorded as spending", 0, db.transactionDao().getAll().size)
        repository.deleteInvestment(id)
        assertEquals(before, balance(bank))
    }

    @Test
    fun `one that was already paid leaves accounts alone`() = runBlocking {
        val bank = bank().id
        val before = balance(bank)
        repository.startInvestment(fund, null)
        assertEquals(before, balance(bank))
    }

    @Test
    fun `a backup keeps which account paid, and removing the account moves it`() = runBlocking {
        val bank = bank()
        val other = db.accountDao().insert(AccountEntity(name = "Second"))
        val before = balance(other)
        repository.startInvestment(fund, null)
        repository.startInvestment(fund.copy(name = "Gold"), other)
        val backup = repository.exportJsonBackup()
        db.investmentDao().deleteAll()
        db.investmentDao().deleteAllMoves()
        repository.restoreJsonBackup(backup)
        val second = db.accountDao().getAll().single { it.name == "Second" }
        assertEquals(before - 10_000, balance(second.id))
        val gold = db.investmentDao().getAll().single { it.name == "Gold" }
        assertEquals(second.id, db.investmentDao().getMoves().single { it.investmentId == gold.id }.accountId)
        val main = db.accountDao().getAll().single { it.name == bank.name }
        val mainBefore = balance(main.id)
        repository.deleteAccountReassigning(second, main.id)
        assertEquals(mainBefore - 10_000, balance(main.id))
    }
}
