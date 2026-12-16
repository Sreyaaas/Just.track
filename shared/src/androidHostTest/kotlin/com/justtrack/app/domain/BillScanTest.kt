package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BillScanTest {
    private val today = 20_437L // 15 Dec 2025

    private val answer = """
        Sure! Here it is:
        ```json
        {"merchant": "DMart", "date": "2025-12-14", "currency": "INR",
         "items": [
           {"name": "Milk", "quantity": 2, "amount": 64.00, "category": "Groceries"},
           {"name": "Bread", "quantity": 1, "amount": "₹45", "category": "Groceries"},
           {"name": "Detergent", "quantity": 1, "amount": 199.5, "category": "Household"}
         ],
         "tax": 15.5, "discount": 4, "other_charges": 0, "total": 320, "payment_method": "UPI", "notes": null}
        ```
    """.trimIndent()

    private fun bill() = (BillScan.read(answer, today) as BillScan.Result.Read).bill

    @Test
    fun `reads an answer wrapped in fences and chatter`() {
        val bill = bill()
        assertEquals("DMart", bill.merchant)
        assertEquals(20_436L, bill.dateEpochDay)
        assertEquals(3, bill.items.size)
        assertEquals(4500L, bill.items[1].amountMinor)
        assertEquals(32000L, bill.totalMinor)
        assertEquals("", bill.notes)
        assertTrue(bill.adds)
    }

    @Test
    fun `parts add up to exactly what was paid`() {
        val parts = BillScan.byCategory(bill())
        assertEquals(listOf("Groceries", "Household"), parts.map { it.category }.sorted())
        assertEquals(32000L, parts.sumOf { it.amountMinor })
        assertEquals(2, parts.first { it.category == "Groceries" }.items.size)
    }

    @Test
    fun `a gap is shown, not hidden, and still lands in the parts`() {
        val bill = (BillScan.read("""{"merchant":"X","items":[{"name":"A","amount":100}],"total":150}""", today) as BillScan.Result.Read).bill
        assertEquals(5000L, bill.gapMinor)
        assertTrue(!bill.adds)
        assertEquals(15000L, BillScan.byCategory(bill).sumOf { it.amountMinor })
    }

    @Test
    fun `price times quantity when there's no line amount, and future dates are dropped`() {
        val bill = (BillScan.read("""{"date":"2099-01-01","items":[{"name":"Tea","quantity":3,"price":"20"}],"total":60}""", today) as BillScan.Result.Read).bill
        assertEquals(6000L, bill.items.single().amountMinor)
        assertEquals(null, bill.dateEpochDay)
    }

    @Test
    fun `broken or empty answers say what to do`() {
        assertTrue(BillScan.read("I can't read this photo", today) is BillScan.Result.Problem)
        assertTrue(BillScan.read("{\"items\": [", today) is BillScan.Result.Problem)
        assertTrue(BillScan.read("{\"items\": []}", today) is BillScan.Result.Problem)
    }

    @Test
    fun `the note lists items and stays short`() {
        val part = BillScan.byCategory(bill()).first { it.category == "Groceries" }
        assertEquals("DMart: Milk ×2, Bread", BillScan.note("DMart", part))
        val long = part.copy(items = List(60) { BillScan.Item("Thing $it", 1.0, 100, "Groceries") })
        assertTrue(BillScan.note("DMart", long).length <= 240)
    }

    private fun readOk(text: String) = (BillScan.read(text, today) as? BillScan.Result.Read)?.bill
        ?: throw AssertionError("not read: " + BillScan.read(text, today))

    @Test
    fun `messy AI JSON is fixed up`() {
        val bill = readOk(
            """
            Here's the bill:
            {
              “merchant”: “Truffles”, // the restaurant
              'date': '2025-12-14',
              "items": [
                {"name": "Burger "Classic"", "quantity": 2, "amount": ₹1,240.50, "category": "Food",},
                {"name": "Coke", "quantity": 1, "amount": Rs. 60, "category": "Drinks"},
              ],
              "tax": 65.03, "discount": -, "other_charges": 0,
              "total": 1,365.53,
            }
            Let me know if you need anything else! {not json}
            """.trimIndent(),
        )
        assertEquals("Truffles", bill.merchant)
        assertEquals(2, bill.items.size)
        assertEquals(124050L, bill.items[0].amountMinor)
        assertEquals(6000L, bill.items[1].amountMinor)
        assertEquals(136553L, bill.totalMinor)
        assertTrue(bill.adds)
    }

    @Test
    fun `a cut-off answer keeps what came through`() {
        val bill = readOk(
            """{"merchant": "DMart", "items": [{"name": "Milk", "quantity": 1, "amount": 32, "category": "Groceries"}, {"name": "Bre""",
        )
        assertEquals(1, bill.items.size)
        assertEquals(3200L, bill.items.single().amountMinor)
    }

    @Test
    fun `newlines inside a name don't break it`() {
        val bill = readOk("{\"merchant\": \"A\nB\", \"items\": [{\"name\": \"Tea\", \"amount\": 20}], \"total\": 20}")
        assertEquals("A B", bill.merchant)
    }

    @Test
    fun `Markdown-escaped brackets from a chat's copy button are read`() {
        val bill = readOk(
            """{ "merchant": "Cafe", "items": \[ { "name": "Tea\_Large", "quantity": 1, "amount": 50.00, "category": "Food" }, { "name": "Bun", "quantity": 1, "amount": 30.00, "category": "Food" } \], "tax": 4.00, "total": 84.00, "notes": "Subtotal 80. CGST 2.5% (2.00)." }""",
        )
        assertEquals(2, bill.items.size)
        assertEquals("Tea_Large", bill.items[0].name)
        assertEquals(8400L, bill.totalMinor)
        assertTrue(bill.adds)
    }
}
