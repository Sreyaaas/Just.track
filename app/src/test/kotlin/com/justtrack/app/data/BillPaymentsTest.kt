package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.getInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BillPaymentsTest {
    @get:Rule
    val fresh = FreshDatabase()

    private val repository get() = TrackerRepository(ApplicationProvider.getApplicationContext<Application>())
    private val db get() = JustTrackDatabase.getInstance(ApplicationProvider.getApplicationContext<Application>())

    private val paidOn = LocalDate(2026, 12, 12).toEpochDays().toLong()

    private suspend fun addPaidYearly(): Long {
        repository.ensureSeeded()
        val bank = db.accountDao().getAll().first().id
        return repository.addPaidRecurringBill(
            RecurringBillEntity(name = "Domain", amountMinor = 90_000L, accountId = bank, billingCycle = BillingCycle.YEARLY, nextDueEpochDay = paidOn),
            paidOn,
        )
    }

    @Test
    fun `adding an already paid bill logs the payment and sets it due a year later`() = runBlocking {
        val id = addPaidYearly()
        val bill = db.recurringBillDao().findById(id)!!
        assertEquals(LocalDate(2027, 12, 12).toEpochDays().toLong(), bill.nextDueEpochDay)
        assertEquals(paidOn, bill.lastPaidEpochDay)
        val payments = repository.observeBillPayments().first()
        assertEquals(1, payments.size)
        assertEquals(id, payments.single().billId)
        assertEquals(90_000L, payments.single().amountMinor)
    }

    @Test
    fun `deleting the payment puts the bill back to unpaid`() = runBlocking {
        val id = addPaidYearly()
        repository.deleteTransaction(repository.observeBillPayments().first().single().id)
        val bill = db.recurringBillDao().findById(id)!!
        assertEquals(paidOn, bill.nextDueEpochDay)
        assertNull(bill.lastPaidEpochDay)
    }

    @Test
    fun `deleting the bill can keep or remove its payments`() = runBlocking {
        val kept = addPaidYearly()
        repository.deleteRecurringBill(kept, removePayments = false)
        assertTrue(repository.observeBillPayments().first().isEmpty())
        assertEquals(1, db.transactionDao().getAll().count { it.description == "Domain" })

        val removed = addPaidYearly()
        repository.deleteRecurringBill(removed, removePayments = true)
        assertEquals(1, db.transactionDao().getAll().count { it.description == "Domain" })
    }
}
