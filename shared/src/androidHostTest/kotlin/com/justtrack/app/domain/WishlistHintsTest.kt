package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.WishlistHints.Kind
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WishlistHintsTest {
    private val today = LocalDate(2026, 12, 10)

    private fun row(ago: Long, name: String, amount: Long, category: String = "Snacks", type: TransactionType = TransactionType.EXPENSE, with: String? = null) =
        TransactionDetailRow(
            id = ago, accountId = 1, accountName = "Cash", categoryId = 1, categoryName = category, categoryIconKey = null, categoryColorHex = null,
            type = type, transferAccountId = null, transferAccountName = null, amountMinor = amount, currency = "INR",
            dateEpochDay = today.toEpochDay() - ago, createdAtMillis = 10_000 - ago, description = name, tripTag = null, excludeFromBudget = false,
            tripSplitWith = with, tripOwedMinor = 0L,
        )

    /** Biryani every fourth day for 60 days: 15 times, 240 each. */
    private val biryani = (0L until 60L step 4).map { row(it, "Biryani", 24_000) } + row(59, "Pen", 1_000, "Misc")

    @Test
    fun `says how many to skip, and how long that takes`() {
        val hints = WishlistHints.learn(biryani, today, "INR").hints(240_000)
        val skip = hints.first { it.kind == Kind.SKIP }
        assertEquals("Skip Biryani 10 times and it's yours", skip.title)
        assertEquals("₹240 each. At your usual pace that takes 6 weeks.", skip.detail)
        assertEquals(40, skip.days)
    }

    @Test
    fun `halving a category`() {
        val cut = WishlistHints.learn(biryani, today, "INR").hints(240_000).first { it.kind == Kind.CUT }
        // 3,600 in 60 days is 420 a week; half of that is 210.
        assertEquals("Cut Snacks in half for 3 months and it's yours", cut.title)
        assertEquals("You spend about ₹420 a week on it.", cut.detail)
    }

    @Test
    fun `never suggests skipping what's needed`() {
        val rows = listOf("Lunch" to "Food", "Medicines" to "Health", "Bus" to "Transport", "Rent" to "PG", "Chai" to "Groceries").flatMap { (name, category) ->
            (0L until 60L step 3).map { row(it, name, 10_000, category) }
        }
        val hints = WishlistHints.learn(rows, today, "INR").hints(100_000)
        assertFalse(hints.any { it.kind == Kind.SKIP || it.kind == Kind.CUT })
        assertTrue(WishlistHints.learn(listOf(row(1, "Gossip mag", 5_000)) + (0L until 60L step 3).map { row(it, "Gossip mag", 5_000) }, today, "INR").hints(50_000).any { it.kind == Kind.SKIP })
    }

    @Test
    fun `leaves out silly numbers`() {
        val hints = WishlistHints.learn(biryani, today, "INR")
        assertFalse("more than 60 skips", hints.hints(24_000 * 61).any { it.kind == Kind.SKIP })
        assertFalse("just one", hints.hints(20_000).any { it.kind == Kind.SKIP })
        assertTrue(hints.hints(0).isEmpty())
        assertTrue(hints.hints(100_000, "USD").isEmpty())
    }

    @Test
    fun `with nothing to go on it only suggests saving`() {
        val hint = WishlistHints.learn(emptyList(), today, "INR").hints(600_000).single()
        assertEquals("Put aside ₹100 a day and it's yours by 8 Feb", hint.title)
        assertEquals(Kind.SAVE, hint.kind)
    }

    @Test
    fun `knows what a usual month leaves over`() {
        val months = listOf(25L, 55L, 85L).flatMap { ago -> listOf(row(ago, "Salary", 3_000_000, type = TransactionType.INCOME), row(ago, "Laptop", 2_400_000, "Tech")) }
        val habits = WishlistHints.learn(months, today, "INR")
        assertEquals("What you keep in a month covers it", habits.hints(500_000).first { it.kind == Kind.SPARE }.title)
        val longer = habits.hints(1_200_000).first { it.kind == Kind.SPARE }
        assertEquals("2 months of what you keep covers it", longer.title)
        assertEquals("You've been keeping about ₹6,000 a month.", longer.detail)
    }

    @Test
    fun `amounts hide when asked`() {
        assertTrue(WishlistHints.learn(biryani, today, "INR").hints(240_000, masked = true).none { hint -> "240" in hint.detail || "420" in hint.detail })
    }

    @Test
    fun `the same treat under different names is one habit`() {
        val names = listOf("biriyani", "Cool land biriyani", "Nandhanas biriyani + coke", "briyani")
        val rows = (0L until 60L step 5).map { row(it, names[(it / 5 % 4).toInt()], 20_000, "Food") }
        val hints = WishlistHints.learn(rows, today, "INR").hints(200_000)
        assertEquals("Skip biriyani 10 times and it's yours", hints.first { it.kind == Kind.SKIP }.title)
    }

    @Test
    fun `food is trimmed, never halved`() {
        val rows = (0L until 60L step 2).map { row(it, "Place $it", 20_000, "Food") }
        val cut = WishlistHints.learn(rows, today, "INR").hints(200_000).first { it.kind == Kind.CUT }
        // 700 a week; a quarter of that is 175.
        assertEquals("Spend a quarter less on Food for 3 months and it's yours", cut.title)
    }

    @Test
    fun `split bills aren't habits`() {
        val rows = (0L until 60L step 4).map { row(it, "Pizza", 24_000, with = "Asha") }
        assertFalse(WishlistHints.learn(rows, today, "INR").hints(240_000).any { it.kind == Kind.SKIP })
    }
}
