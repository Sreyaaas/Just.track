package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.domain.TripSplitCodec
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A refund on a split bill shrinks what friends owe by the same share. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class RefundSplitTest {
    @get:Rule val fresh = FreshDatabase()
    private val repository get() = TrackerRepository(ApplicationProvider.getApplicationContext<Application>())
    private val db get() = JustTrackDatabase.getInstance(ApplicationProvider.getApplicationContext<Application>())

    private suspend fun order(): Long {
        repository.ensureSeeded()
        val bank = db.accountDao().getAll().first().id
        return repository.saveTransaction(
            accountId = bank, categoryId = null, type = TransactionType.EXPENSE, amountMinor = 90_000, dateEpochDay = 20_000,
            description = "Swiggy", tripSplitWith = "Asha,Ravi", tripOwedMinor = 60_000, tripSplitShares = "Asha=30000;Ravi=30000",
        )
    }

    @Test
    fun `a full refund leaves nobody owing`() = runBlocking {
        val id = order()
        repository.refundExpense(id, 90_000)
        val tx = db.transactionDao().findById(id)!!
        assertEquals(0L, tx.amountMinor)
        assertEquals(0L, tx.tripOwedMinor)
        assertNull(tx.tripSplitShares)
    }

    @Test
    fun `a part refund shrinks every share alike and undo puts it back`() = runBlocking {
        val id = order()
        val (owed, shares) = repository.splitState(id)!!
        repository.refundExpense(id, 30_000)
        val tx = db.transactionDao().findById(id)!!
        assertEquals(60_000L, tx.amountMinor)
        assertEquals(40_000L, tx.tripOwedMinor)
        assertEquals(mapOf("Asha" to 20_000L, "Ravi" to 20_000L), TripSplitCodec.decodeShares(tx.tripSplitShares))

        repository.restoreAmountAndNote(id, 90_000, "Swiggy", owed, shares)
        val back = db.transactionDao().findById(id)!!
        assertEquals(60_000L, back.tripOwedMinor)
        assertEquals("Asha=30000;Ravi=30000", back.tripSplitShares)
    }

    @Test
    fun `only expenses can be refunded`() = runBlocking {
        repository.ensureSeeded()
        val bank = db.accountDao().getAll().first().id
        val id = repository.saveTransaction(accountId = bank, categoryId = null, type = TransactionType.INCOME, amountMinor = 5_000, dateEpochDay = 20_000, description = "Salary")
        assertNull(repository.refundExpense(id, 1_000))
    }

    @Test
    fun `a refund after one friend settled shrinks the others, not back up`() = runBlocking {
        val id = order()
        repository.settleFriendExpenseReduction("Asha", 30_000)
        val settled = db.transactionDao().findById(id)!!
        assertEquals(60_000L, settled.amountMinor)
        assertEquals(30_000L, settled.tripOwedMinor)
        repository.refundExpense(id, 30_000) // a ₹900 bill becomes ₹600: everyone's share ₹200
        val tx = db.transactionDao().findById(id)!!
        assertEquals(30_000L, tx.amountMinor)
        assertEquals("Ravi owes ₹200; Asha already paid her ₹200 and more", 20_000L, tx.tripOwedMinor)
        assertEquals(mapOf("Asha" to 20_000L, "Ravi" to 20_000L), TripSplitCodec.decodeShares(tx.tripSplitShares))
    }

    @Test
    fun `a refund never makes anyone owe more`() = runBlocking {
        val id = order()
        repository.settleFriendExpenseReduction("Asha", 30_000)
        repository.settleFriendExpenseReduction("Ravi", 20_000)
        repository.refundExpense(id, 40_000)
        val tx = db.transactionDao().findById(id)!!
        assertEquals(0L, tx.amountMinor)
        assertEquals(0L, tx.tripOwedMinor)
    }
}
