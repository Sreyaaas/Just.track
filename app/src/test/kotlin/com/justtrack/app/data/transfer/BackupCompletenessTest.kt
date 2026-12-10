package com.justtrack.app.data.transfer

import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RefundEntity
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.SavedItemPresetEntity
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.WishlistStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupCompletenessTest {

    @Test
    fun `bills, wishlist, saved notes and saved chats are in the backup`() {
        val raw = JsonBackupManager.encodeBackup(
            accounts = listOf(AccountEntity(id = 1, name = "Cash")),
            categories = emptyList(),
            transactions = emptyList(),
            recurringBills = listOf(
                RecurringBillEntity(id = 4, name = "Rent", amountMinor = 1_100_000, accountId = 1, billingCycle = BillingCycle.MONTHLY, nextDueEpochDay = 20_823, isTrial = true),
            ),
            wishlist = listOf(
                WishlistItemEntity(title = "Headphones", priceMinor = 799_900, status = WishlistStatus.BOUGHT, createdAtEpochDay = 20_700),
            ),
            savedNotes = listOf(SavedItemPresetEntity(title = "Chai", normalizedKey = "chai", isPinned = true)),
            savedChats = listOf(
                SavedChatEntity(title = "Spiti plan", url = "https://claude.ai/share/1", notes = "Day 3", isPinned = true, createdAtMillis = 5, remindAtMillis = 9),
            ),
            refunds = listOf(RefundEntity(title = "Shoes", amountMinor = 249_900, expectedEpochDay = 20_810, createdAtMillis = 7)),
        )
        val back = JsonBackupManager.decodeBackup(raw)
        assertEquals(9, back.version)
        assertEquals(true, back.recurringBills!!.single().isTrial)
        assertEquals(BackupRefundDto("Shoes", 249_900, "INR", 20_810, createdAtMillis = 7), back.refunds!!.single())
        assertEquals("Rent", back.recurringBills!!.single().name)
        assertEquals("MONTHLY", back.recurringBills!!.single().billingCycle)
        assertEquals("BOUGHT", back.wishlist!!.single().status)
        assertEquals(true, back.savedNotes!!.single().isPinned)
        assertEquals(
            BackupSavedChatDto("Spiti plan", "https://claude.ai/share/1", "Day 3", true, createdAtMillis = 5, remindAtMillis = 9),
            back.savedChats!!.single(),
        )
    }

    @Test
    fun `older backups without those sections leave them alone`() {
        val v4 = """
            {"version":4,"exportedAtMillis":1,"accounts":[{"id":1,"name":"Cash","initialBalanceMinor":0,
            "currency":"INR","iconKey":"cash","colorHex":0,"sortOrder":0}],"categories":[],"transactions":[]}
        """.trimIndent()
        val back = JsonBackupManager.decodeBackup(v4)
        assertNull(back.recurringBills)
        assertNull(back.wishlist)
        assertNull(back.savedNotes)
        assertNull(back.savedChats)
        assertNull(back.refunds)
        assertNull(back.cards)
        assertNull(back.sideJobs)
        assertNull(back.tripPayments)
    }
}
