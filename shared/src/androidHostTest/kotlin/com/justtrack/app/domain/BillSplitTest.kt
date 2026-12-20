package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BillSplitTest {
    private val me = DraftItem.ME
    private val friends = listOf("Asha", "Ravi", "Meera", "Kiran", "Dev", "Nisha", "Arjun", "Pooja", "Sam", "Tara", "Vik", "Zoya", "Imran", "Leela")
    private val everyone = listOf(me) + friends // 15 people

    // 22 lines, ₹16,320 of food, 5% GST ₹816, service ₹864: ₹18,000 on the bill.
    private val menu = listOf(
        "Smash Burger" to (6 to 269400L), "Double Smash" to (4 to 219600L), "Chicken Smash" to (3 to 143700L),
        "Veg Smash" to (2 to 79800L), "Loaded Fries" to (3 to 89700L), "Peri Peri Fries" to (2 to 49800L),
        "Onion Rings" to (2 to 45800L), "Nachos" to (1 to 34900L), "Wings" to (2 to 79800L), "Cheese Bites" to (1 to 27900L),
        "Coke" to (5 to 49500L), "Lemon Iced Tea" to (3 to 44700L), "Oreo Shake" to (2 to 49800L), "Biscoff Shake" to (2 to 55800L),
        "Cold Coffee" to (2 to 39800L), "Water" to (3 to 18000L), "Brownie Sundae" to (2 to 59800L), "Choco Lava" to (2 to 39800L),
        "Extra Cheese" to (4 to 19600L), "Mojito" to (2 to 37800L), "Corn Salad" to (1 to 24900L), "Party Platter" to (1 to 152100L),
    )
    private val bill = BillDraft(
        id = 1, createdAtMillis = 0, raw = "", merchant = "Smash Burger Co", dateEpochDay = 20_000,
        items = menu.mapIndexed { i, (name, q) -> DraftItem(i + 1L, name, q.first.toDouble(), q.second) },
        taxMinor = 81600, otherChargesMinor = 86400, totalMinor = 1_800_000,
    )

    /** Each item's portions go to people in turn; the platter and nachos are for the whole table. */
    private fun table(): SplitPlan {
        val claims = mutableMapOf<Long, Map<String, Int>>()
        var seat = 0
        bill.items.forEach { item ->
            claims[item.id] = when (item.name) {
                "Party Platter", "Nachos" -> everyone.associateWith { 1 }
                else -> buildMap { repeat(item.quantity.toInt()) { val p = everyone[seat++ % everyone.size]; put(p, (get(p) ?: 0) + 1) } }
            }
        }
        return SplitPlan(people = everyone, claims = claims)
    }

    @Test
    fun `fifteen people, twenty two items, shares add up to the bill to the paisa`() {
        assertEquals(22, bill.items.size)
        assertTrue(bill.adds)
        val r = BillSplit.split(bill, table())
        assertEquals(15, r.shares.size)
        assertTrue(r.unclaimed.isEmpty())
        assertEquals(1_800_000L, r.shares.sumOf { it.totalMinor })
        assertEquals(1_632_000L, r.shares.sumOf { it.itemsMinor })
        assertEquals(168_000L, r.shares.sumOf { it.extrasMinor })
        // Everyone got a piece of the shared platter.
        r.shares.forEach { s -> assertTrue(s.lines.any { it.name == "Party Platter" && it.ofPortions == 15 }) }
        // Tax and service follow the food: whoever ate more pays more of them.
        val big = r.shares.maxBy { it.itemsMinor }; val small = r.shares.minBy { it.itemsMinor }
        assertTrue(big.extrasMinor > small.extrasMinor)
    }

    @Test
    fun `a tip goes on top by what each ate, and rounding keeps the total exact`() {
        val plan = table().copy(tipPercent = 10, roundRupees = true, paidBy = "Ravi")
        val r = BillSplit.split(bill, plan)
        assertEquals(163_200L, r.tipMinor)
        assertEquals(1_963_200L, r.shares.sumOf { it.totalMinor })
        r.shares.filter { it.person != "Ravi" }.forEach { assertEquals(0L, it.totalMinor % 100) }
        assertEquals(friends.size, r.owedTo("Ravi").size)
        assertTrue(r.owedTo("Ravi").keys.none { it == "Ravi" })
    }

    @Test
    fun `an item nobody claimed is shared by everyone and reported`() {
        val plan = table().let { it.copy(claims = it.claims - 8L) } // the nachos
        val r = BillSplit.split(bill, plan)
        assertEquals(listOf("Nachos"), r.unclaimed.map { it.name })
        assertEquals(1_800_000L, r.shares.sumOf { it.totalMinor })
    }

    @Test
    fun `portions split an item unevenly, odd paise land exactly`() {
        val d = bill.copy(items = listOf(DraftItem(1, "Fries", 3.0, 10000)), taxMinor = 0, otherChargesMinor = 0, totalMinor = 10000)
        val r = BillSplit.split(d, SplitPlan(listOf(me, "Asha", "Ravi"), mapOf(1L to mapOf(me to 1, "Asha" to 1, "Ravi" to 1))))
        assertEquals(listOf(3334L, 3333L, 3333L), r.shares.map { it.totalMinor })
        val r2 = BillSplit.split(d, SplitPlan(listOf(me, "Asha"), mapOf(1L to mapOf(me to 2, "Asha" to 1))))
        assertEquals(listOf(6667L, 3333L), r2.shares.map { it.totalMinor })
    }

    @Test
    fun `left-out items, discounts, people who had nothing and people who left`() {
        val d = bill.copy(
            items = listOf(DraftItem(1, "Burger", 1.0, 40000), DraftItem(2, "Shake", 1.0, 20000), DraftItem(3, "Paid separately", 1.0, 10000, skipped = true), DraftItem(4, "Coupon", 1.0, -6000)),
            taxMinor = 0, otherChargesMinor = 0, totalMinor = 64000,
        )
        val plan = SplitPlan(
            people = listOf(me, "Asha", "Ravi"),
            claims = mapOf(1L to mapOf(me to 1), 2L to mapOf("Asha" to 1, "Gone" to 1), 4L to mapOf(me to 1, "Asha" to 1)),
        )
        val r = BillSplit.split(d, plan)
        assertEquals(0L, r.of("Ravi")!!.totalMinor) // had nothing
        assertEquals(r.billMinor, r.shares.sumOf { it.totalMinor })
        assertEquals(d.totalMinor - BillDrafts.spread(d)[2], r.billMinor) // the separate item left with its share
        assertTrue(r.of(me)!!.totalMinor < 40000L) // the coupon took some off
        assertTrue(r.shares.none { it.person == "Gone" })
    }

    @Test
    fun `allocate always adds up`() {
        listOf(0L, 1L, 7L, 99_999L, -501L).forEach { t ->
            listOf(listOf(1L), listOf(1L, 1L, 1L), listOf(5L, 0L, 3L), listOf(0L, 0L)).forEach { w ->
                assertEquals(t, BillSplit.allocate(t, w).sum())
            }
        }
    }
}
