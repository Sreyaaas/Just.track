package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.local.IpoStatus
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.data.transfer.JsonBackupManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** An IPO blocks money in an account until the result: then shares, a refund, or some of each. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class IpoTest {
    @get:Rule val fresh = FreshDatabase()
    private val repository get() = TrackerRepository(ApplicationProvider.getApplicationContext<Application>())
    private val db get() = JustTrackDatabase.getInstance(ApplicationProvider.getApplicationContext<Application>())
    private suspend fun bank() = repository.observeAccountBalances().first().first { it.cardId == null }
    private suspend fun ipo(id: Long) = db.investmentDao().getAll().single { it.id == id }

    private suspend fun apply(amount: Long): Pair<Long, Long> {
        repository.ensureSeeded()
        val account = bank().accountId
        val id = repository.startInvestment(
            InvestmentEntity(
                name = "Acme IPO", kind = InvestmentKind.STOCK, investedMinor = amount, currentValueMinor = amount, dateEpochDay = 20_000,
                ipoStatus = IpoStatus.APPLIED, ipoListingEpochDay = 20_005, ipoAppliedMinor = amount,
            ),
            account,
        )
        return id to account
    }

    @Test
    fun `applying blocks the money and not getting it brings it all back`() = runBlocking {
        val before = run { repository.ensureSeeded(); bank().currentBalanceMinor }
        val (id, _) = apply(1_485_000)
        assertEquals("blocked", before - 1_485_000, bank().currentBalanceMinor)

        repository.settleIpo(id, allottedMinor = 0, worthMinor = null)
        assertEquals("all back", before, bank().currentBalanceMinor)
        assertEquals(IpoStatus.NOT_ALLOTTED, ipo(id).ipoStatus)
        assertEquals(0L, ipo(id).investedMinor)
    }

    @Test
    fun `a part allotment keeps the shares and unblocks the rest`() = runBlocking {
        val before = run { repository.ensureSeeded(); bank().currentBalanceMinor }
        val (id, _) = apply(4_455_000)
        repository.settleIpo(id, allottedMinor = 1_485_000, worthMinor = 1_900_000)
        assertEquals(before - 1_485_000, bank().currentBalanceMinor)
        assertEquals(IpoStatus.ALLOTTED, ipo(id).ipoStatus)
        assertEquals(1_485_000L, ipo(id).investedMinor)
        assertEquals(1_900_000L, ipo(id).currentValueMinor)

        repository.reopenIpo(id)
        assertEquals("blocked again", before - 4_455_000, bank().currentBalanceMinor)
        assertEquals(IpoStatus.APPLIED, ipo(id).ipoStatus)
        assertEquals(4_455_000L, ipo(id).investedMinor)
    }

    @Test
    fun `a backup keeps the IPO`() = runBlocking {
        val (id, _) = apply(1_485_000)
        val json = repository.exportJsonBackup()
        val dto = JsonBackupManager.decodeBackup(json).investments.single { it.id == id }
        assertEquals("APPLIED", dto.ipoStatus)
        assertEquals(20_005L, dto.ipoListingEpochDay)
        assertEquals(1_485_000L, dto.ipoAppliedMinor)
    }
}
