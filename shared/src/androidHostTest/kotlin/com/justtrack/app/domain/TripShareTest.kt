package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripShareTest {
    private fun row(id: Long, amount: Long, category: String, paidBy: String? = null, owed: Long, settled: Long = 0L, with: String, shares: String?, back: String? = null) = TransactionDetailRow(
        id = id, type = TransactionType.EXPENSE, amountMinor = amount, currency = "INR", description = category, dateEpochDay = 20_000L, createdAtMillis = id,
        accountId = 1L, accountName = "Bank", transferAccountId = null, transferAccountName = null,
        categoryId = 1L, categoryName = category, categoryIconKey = null, categoryColorHex = null,
        tripTag = "Hills", tripPaidBy = paidBy, tripOwedMinor = owed, tripSettledMinor = settled, tripSplitWith = with, tripSplitShares = shares, tripSettledShares = back,
    )

    private fun trip(vararg rows: TransactionDetailRow) = TripSummaries.build(listOf(TripEntity(name = "Hills", membersCsv = "Ryan,Sam,Dev")), rows.toList(), emptyList(), "INR").single()

    @Test
    fun aFriendsStayCountsOnlyYourPart() {
        val t = trip(row(1, 960_000, "Stay", "Ryan", 240_000, with = "Ryan,Sam,Dev", shares = TripSplitCodec.encodeShares(mapOf("Ryan" to 240_000L, "Sam" to 240_000L, "Dev" to 240_000L))))
        val stay = t.categories.single()
        assertEquals(240_000, stay.yourMinor)
        assertEquals(960_000, stay.amountMinor)
        assertEquals(240_000, t.yourDailyBars.single().second)
        assertEquals(240_000, t.yourNetSpentMinor)
    }

    @Test
    fun payingYouBackChangesNoTotals() {
        val shares = TripSplitCodec.encodeShares(mapOf("Ryan" to 30_000L))
        val before = trip(row(1, 60_000, "Food", owed = 30_000, with = "Ryan", shares = shares))
        val after = trip(row(1, 30_000, "Food", owed = 0, settled = 30_000, with = "Ryan", shares = shares, back = shares))
        listOf(before, after).forEach {
            assertEquals(60_000, it.totalSpentMinor)
            assertEquals(60_000, it.categories.single().amountMinor)
            assertEquals(30_000, it.categories.single().yourMinor)
            assertEquals(30_000, it.yourNetSpentMinor)
        }
    }

    @Test
    fun everySettleUpStyleSaysWhoPaysWhat() {
        val pays = listOf(SimplifiedTransfer("", "Ryan", 240_000), SimplifiedTransfer("Sam", "", 5_000))
        SettleUpMessage.Style.entries.forEach { style ->
            repeat(SettleUpMessage.count(style)) { pick ->
                val text = SettleUpMessage.of("Hills", pays, "INR", style, pick, payTo = { if (it == "Ryan") "ryan@upi" else null })
                assertTrue(text, "I pay Ryan *${MoneyFormat.format(240_000, "INR")}* (ryan@upi)" in text && "Sam pays me *${MoneyFormat.format(5_000, "INR")}*" in text)
            }
        }
    }
}
