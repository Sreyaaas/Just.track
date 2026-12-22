package com.justtrack.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.data.local.SafeFile
import com.justtrack.app.data.transfer.AppExtras
import com.justtrack.app.data.transfer.BackupExtras
import com.justtrack.app.domain.Ticket
import com.justtrack.app.domain.TicketKind
import com.justtrack.app.domain.Tickets
import com.justtrack.app.ui.UndoQueue
import com.justtrack.app.ui.tickets.TicketStore
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(application = android.app.Application::class, sdk = [35])
class KeptSafeTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `an unreadable file is put aside and the copy before it is used`() {
        val dir = File(context.filesDir, "safe").apply { deleteRecursively(); mkdirs() }
        val f = File(dir, "t.json")
        val read = { SafeFile.read(f, emptyList()) { Tickets.decodeOrNull(it) } }
        assertEquals(emptyList<Ticket>(), read())
        SafeFile.write(f, Tickets.encode(listOf(Ticket(1, TicketKind.TRAIN))))
        SafeFile.write(f, Tickets.encode(listOf(Ticket(1, TicketKind.TRAIN), Ticket(2, TicketKind.TRAIN))))
        f.writeText("[{\"id\":1,\"ki")
        assertEquals(listOf(1L), read().map { it.id })
        assertEquals("[{\"id\":1,\"ki", dir.listFiles()!!.single { "unreadable" in it.name }.readText())
    }

    @Test
    fun `tickets, their files and settings come back, but the lock stays with the phone`() = runBlocking {
        val prefs = context.getSharedPreferences("just_track_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("default_currency", "EUR").putBoolean("biometric_lock", true).putStringSet("hidden_features", setOf("LISTS")).putLong("monthly_budget_minor", 900L).commit()
        val pass = File(File(context.filesDir, "tickets").apply { mkdirs() }, "7.img").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        TicketStore.save(context, listOf(Ticket(7, TicketKind.TRAIN, ref = "4521837690", original = "7.img")))
        val extras = AppExtras.collect(context)
        TicketStore.save(context, emptyList()); pass.delete(); prefs.edit().clear().commit()
        val sneaky = extras.copy(ticketFiles = extras.ticketFiles + ("../evil.txt" to "AAAA"))
        AppExtras.restore(context, sneaky)
        assertEquals("4521837690", TicketStore.flow(context).value!!.single().ref)
        assertEquals(listOf<Byte>(1, 2, 3), pass.readBytes().toList())
        assertEquals("EUR", prefs.getString("default_currency", null))
        assertEquals(900L, prefs.getLong("monthly_budget_minor", 0))
        assertEquals(setOf("LISTS"), prefs.getStringSet("hidden_features", null))
        assertFalse(prefs.contains("biometric_lock"))
        assertFalse(File(context.filesDir, "evil.txt").exists())
        AppExtras.restore(context, BackupExtras())
        assertEquals(1, TicketStore.flow(context).value!!.size)
    }

    @Test
    fun `how friends pay you, and how you pay them, come back`() = runBlocking {
        val upi = com.justtrack.app.domain.PayService.UPI
        val store = com.justtrack.app.data.local.PaymentStore
        store.saveWay(context, null, com.justtrack.app.data.local.PayWay(upi, "a@okaxis", "Axis"))
        store.saveWay(context, null, com.justtrack.app.data.local.PayWay(upi, "b@ybl", "HDFC"))
        store.setMain(context, com.justtrack.app.data.local.PayWay(upi, "b@ybl"))
        store.setFriendPayTo(context, "Ravi", "ravi@upi")
        val before = store.ways(context)
        val extras = AppExtras.collect(context)
        context.getSharedPreferences("just_track_payments", Context.MODE_PRIVATE).edit().clear().commit()
        assertTrue(store.ways(context).isEmpty())
        AppExtras.restore(context, extras)
        assertEquals(before, store.ways(context))
        assertEquals("HDFC", store.main(context)?.bank)
        assertEquals("ravi@upi", store.friendPayTo(context, "Ravi"))
    }

    @Test
    fun `quick deletes are undone together, newest first`() = runBlocking {
        val q = UndoQueue(); val back = mutableListOf<Int>()
        q.add("entry", { back += 1 }) { "$it" }
        val first = q.offer.value!!
        q.add("entry", { back += 2 }) { "$it" }
        assertFalse(q.take(first))
        val both = q.offer.value!!
        assertEquals("2", both.message)
        assertTrue(q.take(both)); q.run(both)
        assertEquals(listOf(2, 1), back)
    }
}
