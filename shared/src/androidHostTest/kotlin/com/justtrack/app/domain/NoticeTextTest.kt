package com.justtrack.app.domain

import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoticeTextTest {
    private val today = LocalDate(2026, 12, 10)

    private fun row(id: Long, name: String, amount: Long, shares: Map<String, Long> = emptyMap(), paidBy: String? = null, owed: Long = shares.values.sum()) =
        TransactionDetailRow(
            id = id, accountId = 1, accountName = "Cash", categoryId = 1, categoryName = "Food", categoryIconKey = null, categoryColorHex = null,
            type = TransactionType.EXPENSE, transferAccountId = null, transferAccountName = null, amountMinor = amount, currency = "INR",
            dateEpochDay = today.toEpochDay() - id, createdAtMillis = id, description = name, tripTag = null, excludeFromBudget = false,
            tripSplitWith = shares.keys.joinToString(",").ifEmpty { null }, tripOwedMinor = owed,
            tripSplitShares = TripSplitCodec.encodeShares(shares).takeIf { shares.isNotEmpty() }, tripPaidBy = paidBy,
        )

    private fun person(name: String, vararg rows: TransactionDetailRow) = SettleUp.people(rows.toList()).first { it.personName == name }

    @Test
    fun `says who owes what, and for what`() {
        val swedha = person("Swedha", row(1, "Dinner", 160_000, mapOf("Swedha" to 80_000)), row(2, "Cab", 88_000, mapOf("Swedha" to 44_000)))
        assertEquals(NoticeText.Notice("Swedha owes you ₹1,240", "Dinner ₹800 · Cab ₹440"), NoticeText.settle(swedha, "INR"))
        assertEquals("Swedha owes you ₹••••", NoticeText.settle(swedha, "INR", masked = true)!!.title)
    }

    @Test
    fun `the other way round, and nothing when even`() {
        val arjun = person("Arjun", row(1, "Petrol", 60_000, paidBy = "Arjun", owed = 60_000))
        assertEquals(NoticeText.Notice("You owe Arjun ₹600", "Petrol ₹600"), NoticeText.settle(arjun, "INR"))
        val even = person("Arjun", row(1, "Petrol", 60_000, paidBy = "Arjun", owed = 60_000), row(2, "Back", 60_000, mapOf("Arjun" to 60_000)))
        assertNull(NoticeText.settle(even, "INR"))
    }

    @Test
    fun `leaves out parts that don't add up to the balance`() {
        val mixed = person("Arjun", row(1, "Petrol", 20_000, paidBy = "Arjun", owed = 20_000), row(2, "Dinner", 60_000, mapOf("Arjun" to 60_000)))
        assertEquals(NoticeText.Notice("Arjun owes you ₹400", "Tap to see what it's for"), NoticeText.settle(mixed, "INR"))
    }

    @Test
    fun `bills say when they're due`() {
        fun due(inDays: Long) = NoticeText.bill(RecurringBillEntity(name = "Netflix", amountMinor = 64_900, nextDueEpochDay = today.toEpochDay() + inDays), today).title
        assertEquals("Netflix ₹649 is due tomorrow", due(1))
        assertEquals("Netflix ₹649 is due today", due(0))
        assertEquals("Netflix ₹649 was due yesterday", due(-1))
        assertEquals("Netflix ₹649 was due 4 days ago", due(-4))
        assertEquals("Netflix ₹649 is due in 2 days", due(2))
    }

    @Test
    fun `the daily one shows today and what's left`() {
        assertEquals(NoticeText.Notice("₹340 logged today", "₹281 a day left this month"), NoticeText.daily(34_000, 3, 28_140, "INR"))
        assertEquals("Nothing logged today", NoticeText.daily(0, 0, null, "INR").title)
        assertEquals("This month's budget is used up", NoticeText.daily(100, 1, 0, "INR").text)
    }

    @Test
    fun `quiet days name the day`() {
        assertEquals("Nothing logged since Monday", NoticeText.quietDays(LocalDate(2026, 12, 7), today))
        assertEquals("Nothing logged since 1 Dec", NoticeText.quietDays(LocalDate(2026, 12, 1), today))
    }

    @Test
    fun `reads typed notes`() {
        fun one(text: String) = QuickNote.parse(text).single().let { it.name to it.amountMinor }
        assertEquals("chai" to 2_000L, one("chai 20"))
        assertEquals("chai" to 2_000L, one("20 chai"))
        assertEquals("chai" to 2_000L, one("₹20 chai"))
        assertEquals("chai" to 2_050L, one("chai rs 20.50"))
        assertEquals("2 chai" to 4_000L, one("2 chai 40"))
        assertEquals("coke 500ml" to 4_000L, one("coke 500ml 40"))
        assertEquals("rent" to 1_250_000L, one("rent 12,500"))
        assertEquals("rent" to 1_250_000L, one("rent 12.5k"))
        assertEquals(listOf("auto", "dinner"), QuickNote.parse("auto 60, dinner 240").map { it.name })
        listOf("", "chai", "chai 0", "auto 60, dinner", "500ml").forEach { assertEquals(it, emptyList<QuickNote.Item>(), QuickNote.parse(it)) }
    }
}
