package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.SettledTxState
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.domain.SimplifiedTransfer
import com.justtrack.app.domain.TripGroup
import com.justtrack.app.domain.TripSummaries
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.domain.mySpendMinor
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class TripPaymentsTest {
    @get:Rule
    val fresh = FreshDatabase()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val repository by lazy { TrackerRepository(app) }
    private val db by lazy { JustTrackDatabase.getInstance(app) }
    private val today = LocalDate.now().toEpochDay()

    /** You paid 4,000 for four; Ravi paid 2,000 for four. */
    private suspend fun trip() {
        repository.ensureSeeded()
        repository.upsertTrip(TripEntity(name = "Goa", membersCsv = "Asha,Ravi,Meera"))
        val account = db.accountDao().getAll().first().id
        suspend fun bill(amount: Long, paidBy: String?, owed: Long, share: Long) = db.transactionDao().insert(
            TransactionEntity(
                accountId = account, type = TransactionType.EXPENSE, amountMinor = amount, dateEpochDay = today, tripTag = "Goa", tripPaidBy = paidBy,
                tripSplitWith = "Asha,Ravi,Meera", tripOwedMinor = owed, tripSplitShares = "Asha=$share;Ravi=$share;Meera=$share",
            ),
        )
        bill(400_000, null, 300_000, 100_000)
        bill(200_000, "Ravi", 50_000, 50_000)
    }

    private suspend fun summary(name: String = "Goa"): TripSummary =
        TripSummaries.build(repository.observeTrips().first(), repository.observeAllTransactions(null).first(), repository.observeTripPayments().first())
            .single { it.tripName == name }

    @Test
    fun `paying every suggestion settles the trip, and undo puts it back`() = runBlocking {
        trip()
        val before = summary().group
        assertEquals(250_000, before.you.netMinor)
        before.transfers().forEach { repository.recordTripPayment("Goa", it.from, it.to, it.amountMinor, "INR") }
        assertTrue(summary().group.people.all { it.netMinor == 0L })
        assertEquals(0L, summary().totalOwedToYouMinor)
    }

    @Test
    fun `what a friend pays you comes off your bills once`() = runBlocking {
        trip()
        val outcome = repository.recordTripPayment("Goa", "asha", "", 160_000, "INR")
        // Asha owed 1,000 on your bill; the other 600 is a payment.
        assertEquals(listOf(60_000L), db.tripPaymentDao().getAll().map { it.amountMinor })
        assertEquals(160_000, outcome.appliedMinor)
        val after = summary()
        assertEquals(-150_000L + 160_000L, after.group.stand("Asha")!!.netMinor)
        assertEquals(250_000L - 160_000L, after.group.you.netMinor)
        assertEquals(300_000L, after.transactions.first { it.tripPaidBy == null }.mySpendMinor)

        repository.undoSettlement(outcome.preSettlementSnapshots.map(SettledTxState::of), outcome.postSettlementSnapshots.map(SettledTxState::of))
        repository.deleteTripPayment(outcome.paymentKey!!)
        assertEquals(250_000, summary().group.you.netMinor)
        assertEquals(-150_000, summary().group.stand("Asha")!!.netMinor)
    }

    @Test
    fun `part payments and removing them`() = runBlocking {
        trip()
        repository.recordTripPayment("Goa", "Meera", "Ravi", 20_000, "INR")
        assertEquals(-130_000, summary().group.stand("Meera")!!.netMinor)
        assertEquals(30_000, summary().group.stand("Ravi")!!.netMinor)
        repository.deleteTripPayment(db.tripPaymentDao().getAll().single().createdAtMillis)
        assertEquals(-150_000, summary().group.stand("Meera")!!.netMinor)

        repository.recordTripPayment("Goa", "Meera", "", 40_000, "INR")
        assertTrue(repository.revertTripMemberSettlements("Goa", "meera"))
        assertEquals(-150_000, summary().group.stand("Meera")!!.netMinor)
    }

    @Test
    fun `renaming keeps payments and who left, deleting drops them`() = runBlocking {
        trip()
        repository.recordTripPayment("Goa", "Meera", "Ravi", 20_000, "INR")
        repository.updateTripExtras { it.withLeft("Goa", "Meera", true).withThroughYou("goa", true) }
        val entity = repository.observeTrips().first().single { it.name == "Goa" }
        repository.upsertTrip(entity.copy(name = "South Goa"), "Goa")
        assertEquals(1, summary("South Goa").group.payments.size)
        val extras = repository.observeTripExtras().first()
        assertTrue(extras.hasLeft("south goa", "MEERA") && extras.settlesThroughYou("South Goa"))

        repository.deleteTrip(summary("South Goa").tripEntity)
        assertTrue(db.tripPaymentDao().getAll().isEmpty())
        assertEquals(emptyList<String>(), repository.observeTripExtras().first().leftEarly("South Goa"))
    }

    @Test
    fun `payments survive a backup, and an older backup still opens`() = runBlocking {
        trip()
        repository.recordTripPayment("Goa", "", "Ravi", 20_000, "INR", note = "Cash")
        repository.updateTripExtras { it.withLeft("Goa", "Meera", true) }
        val payment = db.tripPaymentDao().getAll().single()
        val backup = repository.exportJsonBackup()
        repository.deleteTripPayment(payment.createdAtMillis)
        repository.restoreJsonBackup(backup)
        assertEquals(payment, db.tripPaymentDao().getAll().single().copy(id = payment.id))
        assertTrue(repository.observeTripExtras().first().hasLeft("Goa", "Meera"))

        val old = org.json.JSONObject(backup).apply {
            put("version", 6)
            remove("tripPayments")
            remove("tripExtras")
        }
        repository.restoreJsonBackup(old.toString())
        assertTrue(db.tripPaymentDao().getAll().isEmpty())
        assertEquals(2, summary().transactions.size)
    }

    @Test
    fun `settling through you only ever involves you`() = runBlocking {
        trip()
        val transfers = summary().group.transfers(throughYou = true)
        assertEquals(setOf(SimplifiedTransfer(TripGroup.YOU, "Ravi", 50_000), SimplifiedTransfer("Asha", "", 150_000), SimplifiedTransfer("Meera", "", 150_000)), transfers.toSet())
    }
}
