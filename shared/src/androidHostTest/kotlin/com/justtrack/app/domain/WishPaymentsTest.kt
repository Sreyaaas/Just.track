package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.WishlistStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WishPaymentsTest {
    private val today = 20_000L
    private val wish = WishlistItemEntity(id = 1, title = "Sony headphones", storeName = "Amazon", priceMinor = 250_000L, createdAtEpochDay = today - 30)
    private fun paid(id: Long, what: String, minor: Long, ago: Long, type: TransactionType = TransactionType.EXPENSE) = TransactionDetailRow(
        id = id, accountId = 1, accountName = "Bank", categoryId = null, categoryName = null, categoryIconKey = null, categoryColorHex = null, type = type,
        transferAccountId = null, transferAccountName = null, amountMinor = minor, currency = "INR", dateEpochDay = today - ago, createdAtMillis = id, description = what,
    )

    @Test
    fun `the payment from two days ago is found though the price changed`() {
        val rows = listOf(paid(1, "Groceries", 249_000L, 1), paid(2, "Headphones from Amazon", 199_900L, 2), paid(3, "Rent", 1_800_000L, 3))
        val it = WishPayments.likely(wish, rows, today)!!
        assertEquals(2L, it.id)
        val got = WishPayments.bought(wish, it)
        assertEquals(listOf(WishlistStatus.BOUGHT, today - 2, 199_900L), listOf(got.status, got.resolvedAtEpochDay, got.priceMinor))
    }

    @Test
    fun `nothing is offered when nothing fits, and money in never is`() {
        assertNull(WishPayments.likely(wish, listOf(paid(1, "Chai", 2_000L, 1), paid(2, "Headphones refund Amazon", 250_000L, 1, TransactionType.INCOME)), today))
    }

    @Test
    fun `searching reaches older payments by words or amount`() {
        val rows = listOf(paid(1, "Old headset", 199_900L, 300), paid(2, "Chai", 2_000L, 1))
        assertEquals(listOf(1L), WishPayments.find(wish, rows, today, "headset").map { it.id })
        assertEquals(listOf(1L), WishPayments.find(wish, rows, today, "₹1,999").map { it.id })
        assertEquals(listOf(2L), WishPayments.find(wish, rows, today).map { it.id })
    }
}
