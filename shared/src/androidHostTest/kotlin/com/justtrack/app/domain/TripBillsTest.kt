package com.justtrack.app.domain

import kotlin.random.Random
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class TripBillsTest {
    @Test
    fun `parts never lose a paisa`() {
        assertEquals(mapOf("a" to 34L, "b" to 33L, "c" to 33L), TripBills.equally(100, listOf("a", "b", "c")))
        assertEquals(mapOf("couple" to 200L, "one" to 100L), TripBills.byParts(300, mapOf("couple" to 2, "one" to 1, "away" to 0)))
        assertEquals(emptyMap<String, Long>(), TripBills.byParts(300, mapOf("a" to 0)))
    }

    @Test
    fun `several payers always add up, for anyone and every payer`() {
        val r = Random(7)
        repeat(3_000) {
            val people = listOf("", "Asha", "Ravi", "Meera", "Zoya").shuffled(r)
            val total = r.nextLong(1, 5_000_000)
            val shares = TripBills.byParts(total, people.associateWith { r.nextInt(0, 4) }).ifEmpty { mapOf("Asha" to total) }
            val paid = TripBills.byParts(total, people.take(r.nextInt(1, 5)).associateWith { r.nextInt(1, 9) })
            val each = TripBills.perPayer(TripBills.Bill("x", "INR", 1, null, paid, shares))
            each.forEach { (payer, s) -> assertEquals(paid.getValue(payer), s.values.sum()); assertTrue(s.values.all { v -> v > 0 }) }
            val back = each.flatMap { e -> e.second.entries.map { s -> s.key to s.value } }.groupBy({ p -> p.first }, { p -> p.second }).mapValues { v -> v.value.sum() }
            assertEquals(shares, back)
        }
    }

    @Test
    fun `a chat becomes bills, with nicknames matched and strangers asked about`() {
        val answer = """
            **What:** Cab
            Kind: Bill
            Amount: 1,200
            Paid by: rayan
            For: everyone

            What: Dinner
            Kind: Bill
            Amount: 900.50
            Paid by: Samar=400.50, me=500
            For: Rayan=450.50, Samar=450
            Date: 2026-12-20

            What: Cash
            Kind: Gave money
            Amount: 300
            Paid by: Rayan
            For: Samar

            What: Chips
            Kind: Bill
            Amount: 60
            Paid by: Dev
            For: Dev and Samar

            What: No idea
            Kind: Bill
            Amount: a lot
            Paid by: Samar
        """.trimIndent()
        val found = TripChatAi.read(answer, listOf("Rayan K", "Samar"), "Sreyas", 20_808, "INR")
        assertEquals(4, found.size)
        assertEquals(mapOf("Rayan K" to 120_000L), found[0].bill!!.paid)
        assertEquals(setOf("", "Rayan K", "Samar"), found[0].bill!!.shares.keys)
        assertEquals(mapOf("Samar" to 40_050L, "" to 50_000L), found[1].bill!!.paid)
        assertEquals(mapOf("Rayan K" to 45_050L, "Samar" to 45_000L), found[1].bill!!.shares)
        assertEquals("Rayan K" to "Samar", found[2].gave!!.let { it.from to it.to })
        assertEquals(listOf("Dev"), found[3].unknown)
        assertTrue(found.mapNotNull { it.bill }.all { it.isComplete })
    }
}
