package com.justtrack.app.domain

import com.justtrack.app.data.transfer.BackupExtras
import com.justtrack.app.data.transfer.RestoredIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupExtrasTest {
    private val ids = RestoredIds(accounts = mapOf(1L to 11L), categories = mapOf(2L to 22L), transactions = mapOf(3L to 33L), trips = mapOf(4L to 44L))

    @Test
    fun `links follow the restored entries, and lost ones are dropped`() {
        val e = BackupExtras(
            tickets = Tickets.encode(listOf(Ticket(1, TicketKind.TRAIN, tripId = 4), Ticket(2, TicketKind.TRAIN, tripId = 9))),
            returns = Returns.encode(listOf(ReturnItem(1, "Shoes", "Shop", 100, boughtEpochDay = 1, windowDays = 7, sourceTxId = 3, accountId = 1, heldTxIds = listOf(3, 8)))),
            billDrafts = BillDrafts.encode(
                listOf(
                    BillDraft(1, 1, "", "Cafe", 1, items = listOf(DraftItem(1, "Tea", amountMinor = 1, categoryId = 2)), totalMinor = 1, accountId = 1, loggedIds = listOf(3)),
                    BillDraft(2, 1, "", "Gone", 1, items = emptyList(), totalMinor = 1, loggedIds = listOf(8)),
                ),
            ),
            settings = mapOf(
                "just_track_prefs" to mapOf("category_budgets" to "s:" + CategoryBudgetCodec.encode(mapOf(2L to 500L, 7L to 1L)), "widget_account_id" to "l:9", "default_currency" to "s:INR"),
                "bill_learn" to mapOf("item:tea" to "l:2", "shop:cafe" to "l:1"),
            ),
        ).remapped(ids)
        assertEquals(listOf(44L, null), Tickets.decode(e.tickets!!).map { it.tripId })
        Returns.decode(e.returns!!).single().let { assertEquals(33L, it.sourceTxId); assertEquals(11L, it.accountId); assertEquals(listOf(33L), it.heldTxIds) }
        val (cafe, gone) = BillDrafts.decode(e.billDrafts!!)
        assertEquals(22L, cafe.items.single().categoryId)
        assertEquals(listOf(33L), cafe.loggedIds)
        assertEquals(true, gone.isLogged)
        val prefs = e.settings["just_track_prefs"]!!
        assertEquals(mapOf(22L to 500L), CategoryBudgetCodec.decode(prefs["category_budgets"]!!.drop(2)))
        assertNull(prefs["widget_account_id"])
        assertEquals("s:INR", prefs["default_currency"])
        assertEquals(mapOf("item:tea" to "l:22", "shop:cafe" to "l:11"), e.settings["bill_learn"])
    }
}
