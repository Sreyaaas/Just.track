package com.justtrack.app.data

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.domain.ImportItem
import com.justtrack.app.domain.ImportStatus
import com.justtrack.app.domain.RecurringIou
import com.justtrack.app.domain.TripShare
import com.justtrack.app.domain.TripShareFile
import com.justtrack.app.domain.TripSplitCodec
import com.justtrack.app.domain.TripSummaries
import com.justtrack.app.domain.TripSummary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Phones sending a trip back and forth, each with its own database. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class TripSyncTest {
    private val phones = mutableListOf<Phone>()

    private inner class Phone(val owner: String) {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), JustTrackDatabase::class.java)
            .allowMainThreadQueries().build()
        val repository = TrackerRepository(
            db,
            object : RecurringIouStorage {
                override fun load() = emptyList<RecurringIou>()
                override fun save(rules: List<RecurringIou>) = Unit
            },
        )

        init {
            phones += this
        }

        suspend fun bill(
            note: String, amount: Long, paidBy: String, shares: Map<String, Long>, day: Long = 20_000, id: Long? = null, trip: String? = "Goa",
        ): Long {
            repository.ensureSeeded()
            val mine = shares[owner] ?: 0L
            val others = shares - owner
            Thread.sleep(2) // creation times are the keys
            return repository.saveTransaction(
                existingId = id, accountId = db.accountDao().getAll().first().id, categoryId = null, type = TransactionType.EXPENSE,
                amountMinor = amount, dateEpochDay = day, description = note, tripTag = trip,
                tripSplitWith = others.keys.joinToString(",").ifEmpty { if (paidBy == owner) null else paidBy },
                tripOwedMinor = if (paidBy == owner) others.values.sum() else mine,
                tripSplitShares = TripSplitCodec.encodeShares(others), tripPaidBy = paidBy.takeIf { it != owner },
            )
        }

        suspend fun rows() = db.transactionDao().getForTripOrdered("Goa")
        suspend fun row(note: String): TransactionEntity = rows().single { it.description == note }
        suspend fun trip(): TripSummary =
            TripSummaries.build(repository.observeTrips().first(), repository.observeAllTransactions(null).first(), repository.observeTripPayments().first())
                .single { it.tripName == "Goa" }

        suspend fun nets(): Map<String, Long> = trip().group.people.associate { it.name.ifEmpty { owner } to it.netMinor }.filterValues { it != 0L }

        /** The file as the other app reads it. */
        suspend fun send(): TripShareFile = TripShare.decodeOrNull(TripShare.encode(repository.exportTripShare("Goa", owner)!!))!!
        suspend fun preview(file: TripShareFile): List<ImportItem> =
            repository.planTripImport(file, owner).filter { it.status != ImportStatus.ALREADY_HERE }

        suspend fun merge(file: TripShareFile, all: Boolean = false): Int =
            repository.importTripShare(file, owner, preview(file).filter { all || it.suggested }.map { it.expense.key }.toSet())
    }

    @After
    fun close() = phones.forEach { it.db.close() }

    private fun four(each: Long) = mapOf("Sam" to each, "Asha" to each, "Ravi" to each, "Meera" to each)

    private suspend fun samsTrip() = Phone("Sam").apply {
        repository.ensureSeeded()
        repository.upsertTrip(TripEntity(name = "Goa", membersCsv = "Asha,Ravi,Meera"))
        bill("Hotel", 400_000, "Sam", four(100_000))
        bill("Cab", 200_000, "Ravi", four(50_000), day = 20_001)
        bill("Pottery", 60_000, "Asha", mapOf("Asha" to 30_000L, "Meera" to 30_000L), day = 20_002)
    }

    private fun bill(paid: Map<String, Long>, shares: Map<String, Long>, note: String = "Dinner", currency: String = "INR") =
        com.justtrack.app.domain.TripBills.Bill(note, currency, 20_003, "Food", paid, shares)

    @Test
    fun `a bill between two friends reaches everyone and never counts as mine`() = runBlocking {
        val sam = samsTrip()
        val before = sam.nets()
        val saved = sam.repository.saveTripBills("Goa", listOf(bill(mapOf("Ravi" to 10_000L), mapOf("Meera" to 10_000L), "Scarf")), emptyList())
        assertEquals((before["Ravi"] ?: 0L) + 10_000, sam.nets()["Ravi"])
        assertEquals((before["Meera"] ?: 0L) - 10_000, sam.nets()["Meera"])
        assertEquals(before["Sam"], sam.nets()["Sam"])
        val meera = Phone("Meera")
        meera.merge(sam.send())
        assertEquals(sam.nets(), meera.nets())
        assertEquals(10_000L, meera.row("Scarf").tripOwedMinor)
        // Undone after it was sent: it goes from the other phone too.
        sam.repository.removeTripBills(saved)
        assertEquals(before, sam.nets())
        meera.merge(sam.send(), all = true)
        assertEquals(before, meera.nets())
    }

    @Test
    fun `a bill two people paid adds up and mirrors`() = runBlocking {
        val sam = samsTrip()
        val before = sam.nets()
        sam.repository.saveTripBills("Goa", listOf(bill(mapOf("" to 33_333L, "Ravi" to 66_668L), mapOf("" to 25_001L, "Ravi" to 25_000L, "Asha" to 25_000L, "Meera" to 25_000L))), emptyList())
        val after = sam.nets()
        fun moved(n: String) = (after[n] ?: 0L) - (before[n] ?: 0L)
        assertEquals(33_333L - 25_001L, moved("Sam"))
        assertEquals(66_668L - 25_000L, moved("Ravi"))
        assertEquals(-25_000L, moved("Asha"))
        assertEquals(-25_000L, moved("Meera"))
        assertEquals(sam.rows().size, sam.rows().map { it.createdAtMillis }.toSet().size)
        val ravi = Phone("Ravi")
        val file = sam.send()
        ravi.merge(file)
        assertEquals(after, ravi.nets())
        assertEquals(0, ravi.preview(sam.send()).size)
        assertEquals(after, sam.apply { merge(ravi.send()) }.nets())
    }

    @Test
    fun `a friend giving a friend money mirrors on a third phone`() = runBlocking {
        val sam = samsTrip()
        sam.repository.saveTripBills("Goa", emptyList(), listOf(com.justtrack.app.domain.TripBills.Gave("Asha", "Ravi", 5_000, "INR", 20_003, "cash")))
        val meera = Phone("Meera")
        meera.merge(sam.send())
        assertEquals(sam.nets(), meera.nets())
        assertEquals(0, meera.preview(sam.send()).size)
    }

    @Test
    fun `money given back to me is taken off my bills and undo restores them`() = runBlocking {
        val sam = samsTrip()
        val before = sam.nets()
        val saved = sam.repository.saveTripBills("Goa", emptyList(), listOf(com.justtrack.app.domain.TripBills.Gave("Asha", "", 150_000, "INR", 20_003)))
        assertEquals((before["Asha"] ?: 0L) + 150_000, sam.nets()["Asha"])
        sam.repository.removeTripBills(saved)
        assertEquals(before, sam.nets())
    }

    @Test
    fun `two spellings of one person can be joined and the others hear of it`() = runBlocking {
        val sam = samsTrip()
        sam.repository.saveTripBills("Goa", listOf(bill(mapOf("Ravi K" to 40_000L), mapOf("" to 20_000L, "Ravi" to 20_000L))), emptyList(), newPeople = listOf("Ravi K"))
        val before = sam.nets()
        val asha = Phone("Asha").apply { merge(sam.send()) }
        sam.repository.renameTripMember("Goa", "Ravi K", "Ravi")
        assertEquals((before["Ravi"] ?: 0L) + (before["Ravi K"] ?: 0L), sam.nets()["Ravi"] ?: 0L)
        assertEquals(before["Sam"], sam.nets()["Sam"])
        assertEquals(null, sam.nets()["Ravi K"])
        asha.merge(sam.send())
        assertEquals(sam.nets(), asha.nets())
    }

    @Test
    fun `a renamed trip still finds itself and nothing comes in twice`() = runBlocking {
        val sam = samsTrip()
        val ravi = Phone("Ravi").apply { merge(sam.send()) }
        val trip = ravi.db.tripDao().findByNameIgnoreCase("Goa")!!
        ravi.repository.upsertTrip(trip.copy(name = "Goa with Sam"), "Goa")
        assertEquals(0, ravi.preview(sam.send()).size)
        sam.bill("Lunch", 8_000, "Sam", four(2_000), day = 20_004)
        assertEquals(1, ravi.merge(sam.send()))
        assertEquals(1, ravi.db.tripDao().getAll().size)
    }

    @Test
    fun `a bill taken off the trip goes back in instead of being copied`() = runBlocking {
        val sam = samsTrip()
        val ravi = Phone("Ravi").apply { merge(sam.send()) }
        val all = ravi.db.transactionDao().getAll().size
        val cab = ravi.row("Cab")
        ravi.repository.saveTransaction(existingId = cab.id, accountId = cab.accountId, categoryId = null, type = TransactionType.EXPENSE, amountMinor = 200_000, dateEpochDay = 20_001, description = "Cab")
        ravi.merge(sam.send(), all = true)
        assertEquals(all, ravi.db.transactionDao().getAll().size)
        assertEquals(sam.nets(), ravi.nets())
    }

    @Test
    fun `a dollar bill counts in rupees and still mirrors`() = runBlocking {
        val sam = samsTrip()
        sam.repository.saveTripBills("Goa", listOf(bill(mapOf("" to 10_001L), mapOf("" to 3_335L, "Asha" to 3_333L, "Ravi" to 3_333L), "Dive", "USD")), emptyList())
        suspend fun Phone.inRupees() = TripSummaries.build(repository.observeTrips().first(), repository.observeAllTransactions(null).first(), repository.observeTripPayments().first(), "INR").single { it.tripName == "Goa" }
        val here = sam.inRupees()
        assertEquals(0L, here.group.people.sumOf { it.netMinor })
        assertEquals(660_000L + com.justtrack.app.domain.moneyIn(10_001, "USD", "INR"), here.totalSpentMinor)
        assertEquals("USD", here.transactions.first { it.description == "Dive" }.currency)
        val asha = Phone("Asha").apply { merge(sam.send()) }
        fun nets(owner: String, t: TripSummary) = t.group.people.associate { it.name.ifEmpty { owner } to it.netMinor }
        assertEquals(nets("Sam", here), nets("Asha", asha.inRupees()))
        // Rupees from Asha never come off the dollar bill.
        sam.repository.recordTripPayment("Goa", "Asha", "", 100_000_000, "INR")
        assertEquals(10_001L, sam.row("Dive").amountMinor)
    }

    @Test
    fun `a damaged file does no harm`() = runBlocking {
        val sam = samsTrip()
        val good = sam.repository.exportTripShare("Goa", "Sam")!!
        val text = TripShare.encode(good)
        assertEquals(null, TripShare.decodeOrNull(text.dropLast(20)))
        assertEquals(null, TripShare.decodeOrNull(text.replace("\"version\":2", "\"version\":3")))
        assertEquals(null, TripShare.decodeOrNull(TripShare.encode(good.copy(trip = good.trip.copy(name = "  ")))))
        val one = good.expenses.first()
        val bad = good.copy(
            expenses = listOf(
                one.copy(dateEpochDay = Long.MAX_VALUE), one.copy(key = 5, totalMinor = Long.MAX_VALUE), one.copy(key = 6, totalMinor = -5),
                one.copy(key = 7, paidBy = "Ravi, K", shares = mapOf("Ravi, K" to one.totalMinor)), one.copy(key = 8, shares = mapOf("Sam" to one.totalMinor * 3)),
            ),
        )
        val read = TripShare.decodeOrNull(TripShare.encode(bad))!!
        assertEquals(listOf(7L, 8L), read.expenses.map { it.key })
        assertEquals("Ravi K", read.expenses[0].paidBy)
        assertTrue(read.expenses[1].shares.isEmpty())
        val asha = Phone("Asha")
        asha.merge(read, all = true)
        assertEquals(0L, asha.trip().group.people.sumOf { it.netMinor })
    }

    @Test
    fun `balances mirror on every phone and back again`() = runBlocking {
        val sam = samsTrip()
        sam.repository.recordTripPayment("Goa", "Meera", "Ravi", 20_000, "INR")
        sam.repository.recordTripPayment("Goa", "Asha", "", 60_000, "INR")
        val asha = Phone("Asha")
        val ravi = Phone("Ravi")
        val file = sam.send()
        asha.merge(file)
        ravi.merge(file)
        assertEquals(sam.nets(), asha.nets())
        assertEquals(sam.nets(), ravi.nets())
        assertEquals(sam.trip().totalPaidGrossMinor, asha.trip().totalPaidGrossMinor)
        assertEquals(660_000, asha.trip().totalPaidGrossMinor)

        asha.bill("Lunch", 80_000, "Asha", four(20_000), day = 20_003)
        asha.repository.recordTripPayment("Goa", "", "Sam", 10_000, "INR")
        sam.merge(asha.send())
        assertEquals(asha.nets(), sam.nets())

        // Ravi hears about Asha's lunch from Sam.
        ravi.merge(sam.send())
        assertEquals(sam.nets(), ravi.nets())
    }

    private suspend fun longTrip() = samsTrip().apply {
        (1..5).forEach { bill("Meal $it", 40_000L * it, "Ravi", four(10_000L * it), day = 20_003L + it) }
    }

    @Test
    fun `a messed up phone can't quietly rewrite a good trip, and undo brings it all back`() = runBlocking {
        val asha = Phone("Asha")
        val sam = longTrip()
        asha.merge(sam.send())
        val good = asha.rows()
        val nets = asha.nets()
        // Sam deletes some, changes the rest, and adds one real bill.
        (1..3).forEach { sam.repository.deleteTransaction(sam.row("Meal $it").id) }
        (4..5).forEach { sam.bill("Oops $it", 4_000L, "Ravi", four(1_000), day = 20_100, id = sam.row("Meal $it").id) }
        sam.bill("Cab", 8_000, "Ravi", four(2_000), day = 20_001, id = sam.row("Cab").id)
        sam.bill("Ferry", 40_000, "Sam", four(10_000), day = 20_010)
        val file = sam.send()
        val seen = asha.preview(file)
        assertEquals(listOf("Ferry"), seen.filter { it.suggested }.map { it.expense.note })
        assertEquals(6, seen.count { it.held })
        asha.merge(file)
        assertTrue(asha.rows().containsAll(good))

        // Even if she ticks everything, it can be taken back whole.
        val before = asha.rows()
        val (count, undo) = asha.repository.importTripShareUndoable(file, "Asha", asha.preview(file).map { it.expense.key }.toSet())
        assertEquals(6, count)
        val kept = TripSyncUndo.decode(undo!!.encode())!!
        assertEquals(undo, kept)
        assertEquals(0, asha.repository.undoTripSync(kept))
        assertEquals(before, asha.rows())
        asha.repository.deleteTransaction(asha.row("Ferry").id)
        assertEquals(nets, asha.nets())
        // And her good copy isn't marked as deleted for the others.
        assertTrue(asha.send().deletedExpenses.none { gone -> good.any { it.createdAtMillis == gone.key } })
    }

    @Test
    fun `undoing a sync leaves later work alone, and takes away a trip that only came with it`() = runBlocking {
        val sam = samsTrip()
        sam.repository.recordTripPayment("Goa", "Meera", "Ravi", 20_000, "INR")
        val asha = Phone("Asha")
        val file = sam.send()
        suspend fun all() = asha.repository.importTripShareUndoable(file, "Asha", asha.preview(file).map { it.expense.key }.toSet()).second!!
        assertEquals(0, asha.repository.undoTripSync(all()))
        assertTrue(asha.repository.observeTrips().first().isEmpty())
        assertTrue(asha.repository.observeTripPayments().first().isEmpty())

        val again = all()
        asha.bill("Cab", 240_000, "Ravi", four(60_000), day = 20_001, id = asha.row("Cab").id)
        asha.bill("Lunch", 80_000, "Asha", four(20_000), day = 20_003)
        assertEquals(1, asha.repository.undoTripSync(again))
        assertEquals(setOf("Cab", "Lunch"), asha.rows().map { it.description }.toSet())
    }

    @Test
    fun `copies left outside a trip by older versions are taken out, and nothing else is`() = runBlocking {
        val sam = samsTrip()
        val asha = Phone("Asha")
        asha.merge(sam.send())
        val dao = asha.db.transactionDao()
        val trip = asha.rows()
        assertEquals(0, asha.repository.removeTripDoubles())
        // As 1.6 left it: the same bills again, without the trip or a category.
        trip.forEach { dao.insert(it.copy(id = 0, tripTag = null, categoryId = null)) }
        // Alike, but not copies: another time, another amount, or one she paid herself.
        val cab = trip.single { it.description == "Cab" }
        dao.insert(cab.copy(id = 0, tripTag = null, createdAtMillis = cab.createdAtMillis + 1))
        dao.insert(cab.copy(id = 0, tripTag = null, amountMinor = cab.amountMinor + 100))
        val paidByFriends = trip.count { it.tripPaidBy != null }
        assertEquals(paidByFriends, asha.repository.removeTripDoubles())
        assertEquals(trip, asha.rows())
        assertEquals(2 + trip.size - paidByFriends, dao.getAll().count { it.tripTag == null })
        assertEquals(0, asha.repository.removeTripDoubles())
    }

    @Test
    fun `tickets go along with a trip, and ones that can't be read don't stop it`() = runBlocking {
        val sam = samsTrip()
        val contents = TripShare.encode(sam.send())
        val ticket = com.justtrack.app.domain.Ticket(5, com.justtrack.app.domain.TicketKind.TRAIN, title = "12627 Karnataka Express", ref = "4512345678", code = "QR")
        assertEquals(contents, TripShare.withTickets(contents, emptyList()))
        val got = TripShare.decodeOrNull(TripShare.withTickets(contents, listOf(ticket, ticket.copy(id = 6, title = "Hotel"))))!!
        assertEquals(listOf(ticket, ticket.copy(id = 6, title = "Hotel")), got.ticketList())
        assertEquals(sam.send().expenses, got.expenses)
        val bad = TripShare.decodeOrNull(TripShare.encode(got.copy(tickets = "[{\"kind\":\"ROCKET\"}]")))!!
        assertTrue(bad.ticketList().isEmpty())
        assertEquals(3, Phone("Asha").merge(bad))
    }

    @Test
    fun `a phone with its clock ahead doesn't win`() = runBlocking {
        val sam = samsTrip()
        val asha = Phone("Asha")
        asha.merge(sam.send())
        val ahead = System.currentTimeMillis() + 30 * 86_400_000L
        val file = sam.send()
        val cab = file.expenses.single { it.note == "Cab" }
        val changed = file.copy(expenses = file.expenses.map { if (it == cab) it.copy(totalMinor = 4_000, shares = four(1_000), editedAtMillis = ahead) else it })
        assertFalse(asha.preview(changed).single().suggested)
        val gone = file.copy(expenses = file.expenses - cab, deletedExpenses = listOf(com.justtrack.app.domain.SharedDeletion(cab.key, ahead)))
        assertFalse(asha.preview(gone).single().suggested)
        // Accepted anyway, a later change here still counts as later.
        asha.merge(changed, all = true)
        asha.bill("Cab", 200_000, "Ravi", four(50_000), day = 20_001, id = asha.row("Cab").id)
        assertTrue(asha.send().expenses.single { it.note == "Cab" }.editedAtMillis!! < ahead)
    }

    @Test
    fun `a different trip with the same name, and a sender nobody knows, are pointed out`() = runBlocking {
        val sam = samsTrip()
        val asha = Phone("Asha")
        assertEquals(null, asha.repository.sameNameOtherTrip(sam.send()))
        asha.merge(sam.send())
        assertEquals(null, asha.repository.sameNameOtherTrip(sam.send()))
        assertFalse(asha.repository.unknownSender(sam.send()))
        assertTrue(asha.repository.unknownSender(sam.send().copy(senderName = "Sammy")))
        val other = Phone("Meera")
        other.repository.ensureSeeded()
        other.repository.upsertTrip(TripEntity(name = "Goa", membersCsv = "Zoya"))
        other.bill("Old hotel", 90_000, "Meera", mapOf("Meera" to 45_000L, "Zoya" to 45_000L), day = 18_000)
        assertEquals("Goa", other.repository.sameNameOtherTrip(sam.send()))
    }

    @Test
    fun `merging the same file twice changes nothing`() = runBlocking {
        val sam = samsTrip()
        sam.repository.recordTripPayment("Goa", "Meera", "Ravi", 20_000, "INR")
        sam.repository.recordTripPayment("Goa", "Asha", "", 60_000, "INR")
        val asha = Phone("Asha")
        val file = sam.send()
        assertEquals(5, asha.merge(file))
        val rows = asha.rows()
        assertTrue(asha.preview(file).isEmpty())
        assertEquals(0, asha.merge(file, all = true))
        assertEquals(rows, asha.rows())
        // Nor does her copy coming straight back.
        assertTrue(sam.preview(asha.send()).isEmpty())
    }

    @Test
    fun `changes and deletions come through, in both directions`() = runBlocking {
        val sam = samsTrip()
        val asha = Phone("Asha")
        asha.merge(sam.send())

        sam.bill("Hotel", 440_000, "Sam", four(110_000), id = sam.row("Hotel").id)
        sam.repository.deleteTransaction(sam.row("Cab").id)
        sam.bill("Ferry", 40_000, "Sam", four(10_000), day = 20_004)
        val preview = asha.preview(sam.send())
        assertEquals(
            mapOf("Hotel" to ImportStatus.UPDATED, "Ferry" to ImportStatus.NEW, "Cab" to ImportStatus.DELETED),
            preview.associate { it.expense.note to it.status },
        )
        assertTrue(preview.all { it.suggested })
        assertEquals(3, asha.rows().size)
        asha.merge(sam.send())
        assertEquals(sam.nets(), asha.nets())
        assertEquals(setOf("Hotel", "Pottery", "Ferry"), asha.rows().map { it.description }.toSet())

        // Sam paid the ferry, so a change from Asha is shown but left for him to tick.
        asha.bill("Ferry", 48_000, "Sam", four(12_000), day = 20_004, id = asha.row("Ferry").id)
        asha.repository.deleteTransaction(asha.row("Pottery").id)
        val back = sam.preview(asha.send())
        assertEquals(mapOf("Ferry" to false, "Pottery" to true), back.associate { it.expense.note to it.suggested })
        sam.merge(asha.send(), all = true)
        assertEquals(asha.nets(), sam.nets())
        assertTrue(sam.preview(asha.send()).isEmpty())
    }

    @Test
    fun `something changed later here is shown, not ticked`() = runBlocking {
        val sam = samsTrip()
        val asha = Phone("Asha")
        asha.merge(sam.send())
        val early = sam.send()
        asha.bill("Cab", 240_000, "Ravi", four(60_000), day = 20_001, id = asha.row("Cab").id)
        val stale = asha.preview(early).single()
        assertEquals(ImportStatus.UPDATED, stale.status)
        assertFalse(stale.suggested)

        sam.repository.deleteTransaction(sam.row("Cab").id)
        val afterDeletion = sam.send()
        assertTrue(asha.preview(afterDeletion).single().suggested)
        asha.bill("Cab", 250_000, "Ravi", mapOf("Sam" to 62_500L, "Asha" to 62_500L, "Ravi" to 62_500L, "Meera" to 62_500L), day = 20_001, id = asha.row("Cab").id)
        assertFalse(asha.preview(afterDeletion).single().suggested)

        // She deleted the hotel, and an old file doesn't bring it back by itself.
        asha.repository.deleteTransaction(asha.row("Pottery").id)
        val again = asha.preview(early).single { it.expense.note == "Pottery" }
        assertEquals(ImportStatus.DELETED_HERE, again.status)
        assertFalse(again.suggested)
    }

    @Test
    fun `the same thing logged on both phones is flagged`() = runBlocking {
        val sam = samsTrip()
        val asha = Phone("Asha")
        asha.repository.ensureSeeded()
        asha.repository.upsertTrip(TripEntity(name = "goa", membersCsv = "Sam"))
        asha.bill("Pots", 60_000, "Asha", mapOf("Asha" to 30_000L, "Meera" to 30_000L), day = 20_002, trip = "goa")
        sam.repository.recordTripPayment("Goa", "Asha", "", 50_000, "INR")
        asha.repository.recordTripPayment("goa", "", "Sam", 50_000, "INR")
        val flagged = asha.preview(sam.send()).filter { it.status == ImportStatus.MAYBE_DUPLICATE }
        assertEquals(setOf("Pottery", "Asha paid Sam"), flagged.map { it.expense.note }.toSet())
        assertTrue(flagged.none { it.suggested })
        // Sam's own record of being paid back wins on his phone too.
        assertEquals(ImportStatus.MAYBE_DUPLICATE, sam.preview(asha.repository.exportTripShare("goa", "Asha")!!).single { it.payment != null }.status)
    }

    @Test
    fun `payments follow their changes`() = runBlocking {
        val sam = samsTrip()
        val asha = Phone("Asha")
        sam.repository.recordTripPayment("Goa", "Asha", "", 30_000, "INR")
        asha.merge(sam.send())
        sam.repository.recordTripPayment("Goa", "Asha", "", 20_000, "INR")
        asha.merge(sam.send())
        assertEquals(sam.nets(), asha.nets())
        sam.repository.revertTripMemberSettlements("Goa", "Asha")
        asha.merge(sam.send())
        assertTrue(asha.db.tripPaymentDao().getAll().isEmpty())
        assertEquals(sam.nets(), asha.nets())
        sam.repository.recordTripPayment("Goa", "Asha", "", 10_000, "INR")
        asha.merge(sam.send())
        assertEquals(sam.nets(), asha.nets())

        // Deleted by the one who got it.
        sam.repository.recordTripPayment("Goa", "Meera", "Ravi", 5_000, "INR")
        asha.merge(sam.send())
        sam.repository.deleteTripPayment(sam.db.tripPaymentDao().getAll().single().createdAtMillis)
        asha.merge(sam.send())
        assertEquals(sam.nets(), asha.nets())
    }

    @Test
    fun `a change never undercuts what was already paid back`() = runBlocking {
        val sam = samsTrip()
        val asha = Phone("Asha")
        asha.merge(sam.send())
        sam.repository.recordTripPayment("Goa", "Asha", "", 100_000, "INR")
        asha.bill("Hotel", 200_000, "Sam", four(50_000), id = asha.row("Hotel").id)
        assertEquals(ImportStatus.KEPT, sam.preview(asha.send()).single { it.expense.note == "Hotel" }.status)

        asha.bill("Hotel", 480_000, "Sam", four(120_000), id = asha.row("Hotel").id)
        sam.merge(asha.send(), all = true)
        val hotel = sam.row("Hotel")
        assertEquals(480_000, hotel.amountMinor + hotel.tripSettledMinor)
        assertEquals(100_000, hotel.tripSettledMinor)
        assertEquals(260_000, hotel.tripOwedMinor)
    }

    @Test
    fun `a change keeps the card and job of your copy`() = runBlocking {
        val sam = samsTrip()
        val asha = Phone("Asha")
        asha.merge(sam.send())
        sam.db.transactionDao().update(sam.row("Hotel").copy(cardId = 4, jobId = 9))
        asha.bill("Hotel", 440_000, "Sam", four(110_000), id = asha.row("Hotel").id)
        sam.merge(asha.send(), all = true)
        val hotel = sam.row("Hotel")
        assertEquals(440_000, hotel.amountMinor)
        assertEquals(4L to 9L, hotel.cardId to hotel.jobId)
        sam.repository.recordTripPayment("Goa", "Asha", "", 10_000, "INR")
        assertEquals(4L to 9L, sam.row("Hotel").let { it.cardId to it.jobId })
    }

    @Test
    fun `moving an expense out of the trip deletes it for the others, and a renamed trip is still found`() = runBlocking {
        val sam = samsTrip()
        val asha = Phone("Asha")
        asha.merge(sam.send())
        sam.bill("Hotel", 400_000, "Sam", four(100_000), id = sam.row("Hotel").id, trip = null)
        assertEquals(listOf("Hotel" to ImportStatus.DELETED), asha.preview(sam.send()).map { it.expense.note to it.status })

        val goa = asha.repository.observeTrips().first().single()
        asha.repository.upsertTrip(goa.copy(name = "Beach week"), "Goa")
        asha.merge(sam.send())
        assertEquals(listOf("Beach week"), asha.repository.observeTrips().first().map { it.name })
    }

    @Test
    fun `an old bill without sharers is filled in by someone who knows`() = runBlocking {
        val sam = samsTrip()
        val asha = Phone("Asha")
        asha.merge(sam.send())
        val cab = asha.row("Cab")
        asha.db.transactionDao().update(cab.copy(tripSplitShares = null, tripSplitWith = "Ravi"))
        // Her copy knows less, so it doesn't touch Sam's.
        assertTrue(sam.preview(asha.send()).isEmpty())
        val fill = asha.preview(sam.send()).single()
        assertTrue(fill.suggested)
        asha.merge(sam.send())
        assertEquals(cab, asha.row("Cab"))
    }

    @Test
    fun `a version 1 file still opens, and a newer one doesn't`() = runBlocking {
        val v1 = """{"format":"just.track trip","version":1,"senderName":"Sam","trip":{"name":"Goa","members":["Asha","Ravi","Sam"]},
            "expenses":[{"key":111,"dateEpochDay":20000,"totalMinor":300000,"currency":"INR","category":"House","note":"Hotel","paidBy":"Sam","shares":{"Asha":100000,"Ravi":100000}},
            {"key":222,"dateEpochDay":20001,"totalMinor":90000,"currency":"INR","note":"Dinner","paidBy":"Asha","shares":{"Sam":30000}},
            {"key":333,"dateEpochDay":20002,"totalMinor":60000,"currency":"INR","note":"Cab","paidBy":"Ravi","shares":{"Sam":20000}}]}"""
        val file = TripShare.decodeOrNull(v1)!!
        assertEquals(mapOf("Asha" to 100_000L, "Ravi" to 100_000L, "Sam" to 100_000L), file.expenses[0].shares)
        val asha = Phone("Asha")
        asha.merge(file)
        val hotel = asha.row("Hotel")
        assertEquals(100_000, hotel.tripOwedMinor)
        assertEquals("Ravi=100000;Sam=100000", hotel.tripSplitShares)
        assertEquals(30_000, asha.row("Dinner").tripOwedMinor)
        assertEquals(1, asha.trip().group.billsWithoutSharers)
        assertTrue(asha.preview(file).isEmpty())

        assertEquals(null, TripShare.decodeOrNull(v1.replace("\"version\":1", "\"version\":3")))
    }

    private suspend fun Phone.pots() = com.justtrack.app.domain.TripCash.pots(
        trip().transactions, trip().group.payments, repository.observeTripExtras().first().cashBillsIn("Goa"), "INR",
    )

    private fun put(from: String, to: String, minor: Long, note: String = com.justtrack.app.domain.TripCash.PUT_IN) =
        com.justtrack.app.domain.TripBills.Gave(from, to, minor, "INR", 20_003, note)

    @Test
    fun `trip cash a friend carries is the same on both phones, his own part too`() = runBlocking {
        val sam = samsTrip()
        val before = sam.nets()
        sam.repository.saveTripBills("Goa", emptyList(), listOf("", "Asha", "Ravi", "Meera").map { put(it, "Ravi", 500_000) })
        // His cab from two days earlier isn't taken for cash.
        assertEquals(2_000_000L, sam.pots().single().leftMinor)
        assertEquals((before["Ravi"] ?: 0L) - 1_500_000, sam.nets()["Ravi"])
        sam.repository.saveTripBills("Goa", listOf(bill(mapOf("Ravi" to 800_000L), four(200_000).mapKeys { if (it.key == "Sam") "" else it.key }, "Stay")), emptyList())
        assertEquals(1_200_000L, sam.pots().single().leftMinor)

        val ravi = Phone("Ravi")
        ravi.merge(sam.send())
        assertEquals("", ravi.pots().single().holder)
        assertEquals(1_200_000L, ravi.pots().single().leftMinor)
        assertEquals(sam.nets(), ravi.nets())
        assertEquals(0, sam.preview(ravi.send()).size)

        // Paid another way after all: said on one phone, known on the other, and nobody's balance moves.
        val nets = sam.nets()
        ravi.repository.setTripBillCash("Goa", ravi.row("Stay").createdAtMillis, false)
        assertEquals(2_000_000L, ravi.pots().single().leftMinor)
        assertEquals(1, sam.preview(ravi.send()).size)
        sam.merge(ravi.send())
        assertEquals(2_000_000L, sam.pots().single().leftMinor)
        assertEquals(nets, sam.nets())
        assertEquals(0, sam.preview(ravi.send()).size)
        assertEquals(0, ravi.preview(sam.send()).size)
    }

    @Test
    fun `cash given to me stays whole when they owe me, and handing it back clears everyone`() = runBlocking {
        val sam = Phone("Sam").apply { repository.ensureSeeded(); repository.upsertTrip(TripEntity(name = "Goa", membersCsv = "Asha,Ravi,Meera")) }
        sam.bill("Hotel", 400_000, "Sam", four(100_000))
        val people = listOf("", "Asha", "Ravi", "Meera")
        val saved = sam.repository.saveTripBills("Goa", emptyList(), people.map { put(it, "", 500_000) })
        assertEquals(4, sam.pots().single().putIn.size)
        assertEquals(2_000_000L, sam.pots().single().leftMinor)
        assertEquals(0L, sam.row("Hotel").tripSettledMinor)
        sam.repository.removeTripBills(saved)
        assertEquals(0, sam.pots().size)

        sam.repository.saveTripBills("Goa", emptyList(), people.map { put(it, "", 500_000) })
        sam.repository.saveTripBills("Goa", listOf(bill(mapOf("" to 800_001L), mapOf("" to 200_001L, "Asha" to 200_000L, "Ravi" to 200_000L, "Meera" to 200_000L), "Stay")), emptyList())
        val pot = sam.pots().single()
        assertEquals(1_199_999L, pot.leftMinor)
        val back = com.justtrack.app.domain.TripCash.handBack(pot)
        assertEquals(300_000L, back["Asha"])
        assertEquals(299_999L, back[""])
        assertEquals(1_199_999L, back.values.sum())
        sam.repository.saveTripBills("Goa", emptyList(), back.map { (to, minor) -> put("", to, minor, com.justtrack.app.domain.TripCash.HANDED_BACK) })
        assertEquals(0L, sam.pots().single().leftMinor)
        // Only the hotel, paid before there was any cash, is still owed.
        assertEquals(mapOf("Sam" to 300_000L, "Asha" to -100_000L, "Ravi" to -100_000L, "Meera" to -100_000L), sam.nets())
        assertEquals(0L, sam.row("Hotel").tripSettledMinor)

        // Meera's own ₹9,000 comes out of ₹5,000 she put in: the carrier has less left, and it still adds up.
        sam.repository.saveTripBills("Goa", emptyList(), people.map { put(it, "", 500_000) })
        sam.repository.saveTripBills("Goa", listOf(bill(mapOf("" to 900_000L), mapOf("Meera" to 900_000L), "Shawl")), emptyList())
        assertEquals(mapOf("" to 100_000L, "Asha" to 500_000L, "Ravi" to 500_000L), com.justtrack.app.domain.TripCash.handBack(sam.pots().single()))
        sam.repository.saveTripBills("Goa", emptyList(), listOf(put("", "", 1_100_000, com.justtrack.app.domain.TripCash.HANDED_BACK)))

        // Two people turning out to be one keeps the cash whole.
        sam.repository.renameTripMember("Goa", "Meera", "Ravi")
        assertEquals(4_000_000L, sam.pots().single().inMinor)
        assertEquals(0L, sam.pots().single().leftMinor)
    }
}
