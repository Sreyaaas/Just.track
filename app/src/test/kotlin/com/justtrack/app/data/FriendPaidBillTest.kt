package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.getInstance
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Bills a friend paid on a trip, through the real database. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FriendPaidBillTest {
    @get:Rule
    val fresh = FreshDatabase()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val repository by lazy { TrackerRepository(app) }
    private val db by lazy { JustTrackDatabase.getInstance(app) }
    private val today = LocalDate.now().toEpochDay()

    private suspend fun account() = db.accountDao().getAll().first().id

    private suspend fun bill(amount: Long, paidBy: String? = null, owed: Long = 0, shares: String? = null, with: String? = paidBy) =
        db.transactionDao().insert(
            TransactionEntity(
                accountId = account(), type = TransactionType.EXPENSE, amountMinor = amount, dateEpochDay = today, description = "Lunch",
                tripTag = "Goa", tripPaidBy = paidBy, tripSplitWith = with, tripOwedMinor = owed, tripSplitShares = shares,
            ),
        )

    @Test
    fun `widget totals count your share`() = runBlocking {
        repository.ensureSeeded()
        bill(10_000)
        bill(40_000, "Ravi", 10_000)
        assertEquals(20_000L, db.transactionDao().getPeriodTotalsOnce(today, today).expenseMinor)
        assertEquals(-10_000L, db.accountDao().getAccountBalancesOnce(today).sumOf { it.netChangeMinor })
    }

    private suspend fun save(existing: TransactionEntity?, paidBy: String?, owed: Long, with: String?, shares: String?) =
        repository.saveTransaction(
            existingId = existing?.id, accountId = account(), categoryId = null, type = TransactionType.EXPENSE, transferAccountId = null,
            amountMinor = 40_000, currency = "INR", dateEpochDay = today, description = "Jeep", tripTag = "Goa", excludeFromBudget = false,
            tripSplitWith = with, tripOwedMinor = owed, tripSplitShares = shares, tripPaidBy = paidBy,
        )

    private suspend fun only() = db.transactionDao().getAll().single()

    @Test
    fun `shares survive a save, an unchanged edit and a backup`() = runBlocking {
        repository.ensureSeeded()
        save(null, "Ravi", 10_000, "Asha,Ravi,Meera", "Asha=10000;Ravi=10000;Meera=10000")
        val first = only()
        assertEquals("Asha=10000;Ravi=10000;Meera=10000", first.tripSplitShares)
        save(first, first.tripPaidBy, first.tripOwedMinor, first.tripSplitWith, first.tripSplitShares)
        assertEquals(first, only())

        val json = repository.exportJsonBackup()
        repository.restoreJsonBackup(json)
        assertEquals(first, only().copy(id = first.id, accountId = first.accountId))
    }

    @Test
    fun `handing the bill to a friend drops what was paid back to you`() = runBlocking {
        repository.ensureSeeded()
        db.transactionDao().insert(
            TransactionEntity(
                accountId = account(), type = TransactionType.EXPENSE, amountMinor = 30_000, dateEpochDay = today, tripTag = "Goa",
                tripSplitWith = "Ravi,Asha", tripOwedMinor = 10_000, tripSplitShares = "Ravi=10000;Asha=10000",
                tripSettledMinor = 10_000, tripSettledShares = "Ravi=10000",
            ),
        )
        save(only(), "Ravi", 20_000, "Ravi,Asha", "Ravi=10000;Asha=10000")
        assertEquals(0L, only().tripSettledMinor)
        assertEquals(null, only().tripSettledShares)
    }
}
