package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.getInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A SIP puts the same amount in every month on its day, once each, from its account. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SipTest {
    @get:Rule val fresh = FreshDatabase()
    private val repository get() = TrackerRepository(ApplicationProvider.getApplicationContext<Application>())
    private val db get() = JustTrackDatabase.getInstance(ApplicationProvider.getApplicationContext<Application>())
    private fun day(y: Int, m: Int, d: Int) = LocalDate(y, m, d).toEpochDays().toLong()

    @Test
    fun `due days skip the start and stop at today`() {
        assertEquals(listOf(day(2026, 2, 5), day(2026, 3, 5)), sipDaysDue(5, day(2026, 1, 5), day(2026, 3, 10)))
        assertEquals(emptyList<Long>(), sipDaysDue(5, day(2026, 3, 5), day(2026, 4, 4)))
        assertEquals("the 31st becomes the 28th", listOf(day(2026, 2, 28)), sipDaysDue(31, day(2026, 1, 31), day(2026, 3, 1)))
    }

    @Test
    fun `missed months are put in once each, from the account`() = runBlocking {
        repository.ensureSeeded()
        val bank = repository.observeAccountBalances().first().first { it.cardId == null }
        val id = repository.startInvestment(
            InvestmentEntity(
                name = "Index", kind = InvestmentKind.MUTUAL_FUND, investedMinor = 500_000, currentValueMinor = 500_000, dateEpochDay = day(2026, 9, 5),
                sipAmountMinor = 500_000, sipDay = 5, sipAccountId = bank.accountId, sipLastEpochDay = day(2026, 9, 5),
            ),
            bank.accountId,
        )
        assertEquals(3, repository.applyDueSips(day(2026, 12, 14)))
        assertEquals("nothing twice", 0, repository.applyDueSips(day(2026, 12, 14)))
        val fund = db.investmentDao().getAll().single { it.id == id }
        assertEquals(2_000_000L, fund.investedMinor)
        assertEquals(day(2026, 12, 5), fund.sipLastEpochDay)
        val after = repository.observeAccountBalances().first().first { it.accountId == bank.accountId }
        assertEquals(bank.currentBalanceMinor - 2_000_000L, after.currentBalanceMinor)
    }

    @Test
    fun `a withdrawal from Kite lands in the bank and is kept under Kite`() = runBlocking {
        repository.ensureSeeded()
        val bank = repository.observeAccountBalances().first().first { it.cardId == null }
        repository.withdrawFromPlatform("Kite", 2_500_000, bank.accountId)
        repository.withdrawFromPlatform("Kite", 500_000, bank.accountId)
        val after = repository.observeAccountBalances().first().first { it.accountId == bank.accountId }
        assertEquals(bank.currentBalanceMinor + 3_000_000L, after.currentBalanceMinor)
        val kite = db.investmentDao().getAll().single { it.name == "Kite" }
        assertEquals(-3_000_000L, kite.investedMinor)
        assertEquals(2, db.investmentDao().getMoves().count { it.investmentId == kite.id })
    }
}
