package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripPaymentEntity
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripGroupTest {
    private val friends = listOf("Asha", "Ravi", "Meera", "Dev", "Tara", "Om")

    private fun row(amount: Long, paidBy: String? = null, mine: Long = 0L, shares: Map<String, Long> = emptyMap(), settled: Map<String, Long> = emptyMap()) =
        TransactionDetailRow(
            id = 1, accountId = 1, accountName = "Bank", categoryId = null, categoryName = null, categoryIconKey = null,
            categoryColorHex = null, type = TransactionType.EXPENSE, transferAccountId = null, transferAccountName = null,
            amountMinor = amount - settled.values.sum(), currency = "INR", dateEpochDay = 20_000, createdAtMillis = 1, description = "",
            tripTag = "Goa", tripPaidBy = paidBy, tripSplitWith = shares.keys.joinToString(",").ifEmpty { paidBy },
            tripOwedMinor = if (paidBy == null) shares.values.sum() - settled.values.sum() else mine,
            tripSplitShares = TripSplitCodec.encodeShares(shares), tripSettledMinor = settled.values.sum(),
            tripSettledShares = TripSplitCodec.encodeShares(settled),
        )

    private fun payment(from: String, to: String, amount: Long) =
        TripPaymentEntity(tripName = "Goa", fromName = from, toName = to, amountMinor = amount, dateEpochDay = 20_000, createdAtMillis = 1)

    private fun randomTrip(random: Random): Pair<List<TransactionDetailRow>, List<TripPaymentEntity>> {
        val people = friends.take(random.nextInt(1, friends.size + 1))
        fun odd(name: String) = if (random.nextBoolean()) name.uppercase() else name
        val rows = List(random.nextInt(1, 15)) {
            val amount = random.nextLong(1, 900_001)
            val sharers = people.filter { random.nextInt(3) > 0 }.map(::odd)
            if (random.nextBoolean()) {
                val (_, shares) = TripSplitCodec.computeEqualShares(amount, sharers, includeSelf = random.nextBoolean())
                val settled = shares.filterValues { it > 0 }.filter { random.nextInt(4) == 0 }.mapValues { random.nextLong(1, it.value + 1) }
                row(amount, shares = shares, settled = settled)
            } else {
                val split = FriendPaidSplit.plan(amount, sharers.ifEmpty { listOf(people[0]) }, random.nextBoolean(), TripSplitMode.EQUAL)
                val known = random.nextInt(5) > 0
                row(amount, paidBy = odd(people.random(random)), mine = split.mineMinor, shares = if (known) split.others else emptyMap())
            }
        }
        val payments = List(random.nextInt(0, 4)) {
            val (a, b) = (people + "").shuffled(random).take(2)
            payment(a, b, random.nextLong(1, 50_000))
        }
        return rows to payments
    }

    @Test
    fun `balances add to zero and the suggested payments clear them`() {
        val random = Random(42)
        repeat(1_500) {
            val (rows, payments) = randomTrip(random)
            val group = TripGroup.of(friends, rows, payments)
            assertEquals(0L, group.people.sumOf { it.netMinor })
            assertEquals(group.people.size, group.people.map { it.name.lowercase() }.distinct().size)
            assertEquals(rows.sumOf { it.amountMinor + it.tripSettledMinor }, group.people.sumOf { it.paidMinor })
            if (group.billsWithoutSharers == 0) assertEquals(group.people.sumOf { it.paidMinor }, group.people.sumOf { it.shareMinor })

            listOf(false, true).forEach { throughYou ->
                val transfers = group.transfers(throughYou)
                assertTrue(transfers.all { it.amountMinor > 0L })
                assertTrue(transfers.size <= maxOf(0, group.people.count { it.netMinor != 0L } - if (throughYou) 0 else 1))
                if (throughYou) assertTrue(transfers.all { it.from == TripGroup.YOU || it.to == TripGroup.YOU })
                val after = TripGroup.of(friends, rows, payments + transfers.map { payment(it.from, it.to, it.amountMinor) })
                assertTrue(after.people.all { it.netMinor == 0L })
                assertTrue(after.transfers(throughYou).isEmpty())
            }
        }
    }

    @Test
    fun `nobody pays more often than needed`() {
        // Biggest first would take five payments here; two groups cancel out on their own.
        val nets = listOf("A" to -50L, "B" to -40L, "C" to 30L, "D" to 20L, "E" to 25L, "F" to 15L)
        assertEquals(4, TripDebtSimplifier.settle(nets).size)

        val pairs = listOf("A" to -700L, "B" to 700L, "C" to -500L, "D" to 500L, "E" to -300L, "F" to 300L)
        assertEquals(3, TripDebtSimplifier.settle(pairs).size)
    }

    @Test
    fun `many people still settle`() {
        val random = Random(3)
        val nets = List(40) { "P$it" to random.nextLong(-90_000, 90_000) }
        val all = nets + ("Last" to -nets.sumOf { it.second })
        val left = all.toMap().toMutableMap()
        TripDebtSimplifier.settle(all).forEach {
            left[it.from] = left.getValue(it.from) + it.amountMinor
            left[it.to] = left.getValue(it.to) - it.amountMinor
        }
        assertTrue(left.values.all { it == 0L })
    }

    @Test
    fun `four people, three payers`() {
        // You paid 4,000 and Ravi 2,000 for all four; Asha paid 600 for Meera and herself.
        val rows = listOf(
            row(400_000, shares = mapOf("Asha" to 100_000, "Ravi" to 100_000, "Meera" to 100_000)),
            row(200_000, paidBy = "Ravi", mine = 50_000, shares = mapOf("Asha" to 50_000, "Ravi" to 50_000, "Meera" to 50_000)),
            row(60_000, paidBy = "asha", shares = mapOf("Asha" to 30_000, "Meera" to 30_000)),
        )
        val group = TripGroup.of(listOf("Asha", "Ravi", "Meera"), rows, emptyList())
        assertEquals(250_000, group.you.netMinor)
        assertEquals(50_000, group.stand("Ravi")!!.netMinor)
        assertEquals(-120_000, group.stand("ASHA")!!.netMinor)
        assertEquals(-180_000, group.stand("Meera")!!.netMinor)
        assertEquals(3, group.transfers().size)
        assertEquals(
            setOf(SimplifiedTransfer("", "Ravi", 50_000), SimplifiedTransfer("Asha", "", 120_000), SimplifiedTransfer("Meera", "", 180_000)),
            group.transfers(throughYou = true).toSet(),
        )
    }

    @Test
    fun `a bill without sharers only counts between its payer and you`() {
        val group = TripGroup.of(listOf("Asha", "Ravi"), listOf(row(90_000, paidBy = "Ravi", mine = 30_000)), emptyList())
        assertEquals(1, group.billsWithoutSharers)
        assertEquals(listOf(SimplifiedTransfer("", "Ravi", 30_000)), group.transfers())
        assertEquals(0L, group.stand("Asha")!!.netMinor)
    }
}
