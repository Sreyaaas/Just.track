package com.justtrack.app.shared

import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.UndoEntry
import com.justtrack.app.data.local.UndoKind
import com.justtrack.app.domain.TripSplitCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IphoneLayerTest {
    private val today = Dates.today()
    private val food = CategoryEntity(id = 1, name = "Food", type = CategoryType.EXPENSE, iconKey = "food", colorHex = 0xFF4CAF50L)

    private fun row(
        id: Long,
        amount: Long,
        day: Long = today,
        type: TransactionType = TransactionType.EXPENSE,
        note: String = "",
        category: CategoryEntity? = food,
        accountId: Long = 1,
        transferTo: Long? = null,
        splitWith: String? = null,
        owed: Long = 0,
        shares: String? = null,
        settled: Long = 0,
        settledShares: String? = null,
    ) = TransactionDetailRow(
        id = id, accountId = accountId, accountName = "Bank", categoryId = category?.id, categoryName = category?.name,
        categoryIconKey = category?.iconKey, categoryColorHex = category?.colorHex, type = type,
        transferAccountId = transferTo, transferAccountName = null, amountMinor = amount, currency = "INR",
        dateEpochDay = day, createdAtMillis = id, description = note, tripSplitWith = splitWith, tripOwedMinor = owed,
        tripSplitShares = shares, tripSettledMinor = settled, tripSettledShares = settledShares,
    )

    private fun snapshot(vararg rows: TransactionDetailRow) =
        LedgerSnapshot.EMPTY.copy(categories = listOf(food), transactions = rows.toList())

    private fun overview(s: LedgerSnapshot, filter: String = "DAY", account: Long = 0) =
        Screens.overview(s, filter, today, 0, 0, true, account, false, 0)

    @Test
    fun `overview totals skip future entries and transfers`() {
        val o = overview(
            snapshot(
                row(1, 10_000), row(2, 50_000, type = TransactionType.INCOME, category = null),
                row(3, 7_000, type = TransactionType.TRANSFER, category = null, transferTo = 2), row(4, 900, day = today + 1),
            ),
            "ALL",
        )
        assertEquals(10_000, o.expenseMinor)
        assertEquals(50_000, o.incomeMinor)
        assertEquals(listOf(4L), o.upcoming.map { it.id })
        assertEquals(1f, o.categories.single().share)
        assertEquals(40_000, o.days.single().netMinor)
    }

    @Test
    fun `a transfer counts in and out when one account is picked`() {
        val s = snapshot(row(3, 7_000, type = TransactionType.TRANSFER, category = null, transferTo = 2))
        assertEquals(7_000, overview(s, account = 1).expenseMinor)
        assertEquals(7_000, overview(s, account = 2).incomeMinor)
    }

    @Test
    fun `search matches every word and the amount`() {
        val s = snapshot(row(1, 25_050, note = "Masala dosa"), row(2, 100, note = "Bus"))
        assertEquals(listOf(1L), Screens.search(s, "dosa food").map { it.id })
        assertEquals(listOf(1L), Screens.search(s, "250.5").map { it.id })
        assertTrue(Screens.search(s, "zzz").isEmpty())
    }

    @Test
    fun `equal split counts you and gives back the whole amount`() {
        val p = Splits.plan(10_000, listOf("Asha", "Ravi"), "", SplitMode.EQUAL, emptyList(), 0, false)
        assertTrue(p.valid)
        assertEquals("Asha,Ravi", p.splitWith)
        assertEquals(6_667, p.owedMinor)
        assertEquals(10_000, p.amountMinor)
        assertEquals(p.owedMinor, TripSplitCodec.decodeShares(p.shares).values.sum())
    }

    @Test
    fun `when a friend pays outside a trip only your share is your expense`() {
        val p = Splits.plan(9_000, listOf("Asha", "Ravi"), "Asha", SplitMode.EQUAL, emptyList(), 0, false)
        assertEquals(3_000, p.amountMinor)
        assertEquals(3_000, p.owedMinor)
        assertEquals("Asha", p.paidBy)
        val trip = Splits.plan(9_000, listOf("Asha", "Ravi"), "Asha", SplitMode.EQUAL, emptyList(), 0, true)
        assertEquals(9_000, trip.amountMinor)
        assertEquals(3_000, trip.owedMinor)
    }

    @Test
    fun `a custom split outside a trip must add up`() {
        val shares = listOf(PersonShare("Asha", 4_000))
        val short = Splits.plan(10_000, listOf("Asha"), "", SplitMode.CUSTOM, shares, 5_000, false)
        assertFalse(short.valid)
        assertEquals(1_000, short.leftMinor)
        assertTrue(Splits.plan(10_000, listOf("Asha"), "", SplitMode.CUSTOM, shares, 6_000, false).valid)
    }

    @Test
    fun `left and settled amounts per person`() {
        val r = row(1, 8_000, splitWith = "Asha", owed = 3_000, shares = "Asha=5000", settled = 2_000, settledShares = "Asha=2000")
        assertEquals(3_000, Splits.leftFor(r, "asha"))
        assertEquals(2_000, Splits.settledFor(r, "Asha"))
    }

    @Test
    fun `undo entries expire after a day`() {
        var now = 1_000_000L
        val book = UndoBook(MemoryKeyValueStore()) { now }
        book.add(UndoEntry(id = 1, kind = UndoKind.BILL_SKIP, createdAtMillis = now, title = "Rent"))
        assertNotNull(book.find(1))
        now += 24L * 60 * 60 * 1000 + 1
        assertNull(book.find(1))
    }

    @Test
    fun `month report counts an overdue bill once and reads budgets`() {
        val bill = RecurringBillEntity(id = 1, name = "Phone", amountMinor = 29_900, billingCycle = BillingCycle.YEARLY, nextDueEpochDay = today - 3)
        val s = snapshot(row(1, 10_000)).copy(bills = listOf(bill))
        val report = MonthView.report(s, 0, 100_000, true, CategoryBudgets(mapOf(1L to 20_000L)))!!
        assertEquals(10_000, report.spentMinor)
        assertEquals(today, report.upcomingBills.single().dueEpochDay)
        assertEquals(0.5f, report.budgets.single().progress)
        assertNull(MonthView.report(LedgerSnapshot.EMPTY, 0, 0, true, CategoryBudgets(emptyMap())))
    }

    @Test
    fun `category history covers six months and every day`() {
        val h = MonthView.categoryHistory(snapshot(row(1, 600)), 1, today, true)
        assertEquals(6, h.months.size)
        assertEquals(100, h.averageMinor)
        assertEquals(600, h.days.sumOf { it.amountMinor })
        assertTrue(h.leadingBlanks in 0..6)
    }

    @Test
    fun `analysis handles an empty ledger`() {
        listOf(0, 1, 3, 6, 12).forEach {
            assertEquals(0, Screens.analysis(LedgerSnapshot.EMPTY, it, 0, true).totalMinor)
        }
    }

    @Test
    fun `typed amounts`() {
        assertEquals(125_050, Money.parseMinor("1,250.50"))
        assertEquals(16_500, Money.parseMinor("120+45"))
        assertEquals(0, Money.parseMinor("abc"))
        assertEquals("", Payments.requestLink(Payments.service("UPI")!!, "not an id", 100, "INR", "", ""))
    }
}
