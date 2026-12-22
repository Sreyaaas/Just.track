package com.justtrack.app.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One line of a scanned bill, after you've had your say on it. */
@Serializable
data class DraftItem(
    val id: Long,
    val name: String,
    val quantity: Double = 1.0,
    val amountMinor: Long,
    /** What the AI called its category. */
    val aiCategory: String = "",
    /** The category on this phone it goes to; null until one is picked. */
    val categoryId: Long? = null,
    /** Who it's for: null shares it like the bill, [ME] keeps it yours alone, else a friend who owes all of it. */
    val forWhom: String? = null,
    /** Left out when logging: returned, or not yours. */
    val skipped: Boolean = false,
) {
    companion object { const val ME = "me" }
}

/**
 * A scanned bill waiting to be checked. Nothing is logged until it's approved; then [loggedIds] are its entries.
 * The AI's whole answer is kept in [raw], so nothing it read is lost.
 */
@Serializable
data class BillDraft(
    val id: Long,
    val createdAtMillis: Long,
    val raw: String,
    val merchant: String,
    val dateEpochDay: Long,
    val currency: String = "INR",
    val items: List<DraftItem>,
    val taxMinor: Long = 0L,
    val discountMinor: Long = 0L,
    val otherChargesMinor: Long = 0L,
    val totalMinor: Long,
    val paymentMethod: String = "",
    val notes: String = "",
    val accountId: Long? = null,
    /** Friends it's shared with, equally with you. */
    val splitWith: List<String> = emptyList(),
    val tripTag: String? = null,
    val loggedIds: List<Long> = emptyList(),
    val loggedAtMillis: Long? = null,
    /** One entry for each item (the default), or one for each category. */
    val perItem: Boolean = true,
    /** Who had what, when this bill is split item by item (Split a bill). */
    val split: SplitPlan? = null,
)
 {
    val isLogged: Boolean get() = loggedIds.isNotEmpty()
    val itemsMinor: Long get() = items.sumOf { it.amountMinor }
    val workedOutMinor: Long get() = itemsMinor + taxMinor + otherChargesMinor - discountMinor
    val gapMinor: Long get() = totalMinor - workedOutMinor
    val adds: Boolean get() = kotlin.math.abs(gapMinor) <= 100L
    val uncategorised: Int get() = items.count { it.categoryId == null && !it.skipped }
}

object BillDrafts {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    fun encode(drafts: List<BillDraft>): String = json.encodeToString(drafts)
    /** Null when it can't be read, so an unreadable file is never taken for an empty one. */
    fun decodeOrNull(text: String): List<BillDraft>? = runCatching { json.decodeFromString<List<BillDraft>>(text) }.getOrNull()
    fun decode(text: String): List<BillDraft> = decodeOrNull(text).orEmpty()

    /**
     * A draft from what the AI read. [pick] gives each item a category on this phone from its name and the AI's
     * guess (what you picked last time for that name wins).
     */
    fun from(bill: BillScan.Bill, id: Long, nowMillis: Long, today: Long, raw: String, accountId: Long?, pick: (name: String, ai: String) -> Long?): BillDraft =
        BillDraft(
            id = id,
            createdAtMillis = nowMillis,
            raw = raw,
            merchant = bill.merchant,
            dateEpochDay = bill.dateEpochDay ?: today,
            currency = bill.currency,
            items = bill.items.mapIndexed { i, item -> DraftItem(i + 1L, item.name, item.quantity, item.amountMinor, item.category, pick(item.name, item.category)) },
            taxMinor = bill.taxMinor,
            discountMinor = bill.discountMinor,
            otherChargesMinor = bill.otherChargesMinor,
            totalMinor = bill.totalMinor,
            paymentMethod = bill.paymentMethod,
            notes = bill.notes,
            accountId = accountId,
        )

    /** An entry to log: its share of tax, charges and discount is in [amountMinor]. */
    data class Entry(val categoryId: Long?, val amountMinor: Long, val items: List<DraftItem>, val note: String, val shares: Map<String, Long>)

    /**
     * What approving logs. Tax, charges, discount and any gap are shared over every item by its size, so with
     * nothing skipped the entries add up to exactly the total; a skipped item takes its share out with it.
     * One entry per item, or per category when [BillDraft.perItem] is off.
     */
    fun entries(draft: BillDraft): List<Entry> {
        if (draft.items.isEmpty()) return if (draft.totalMinor > 0L) listOf(Entry(null, draft.totalMinor, emptyList(), draft.merchant.ifBlank { "Bill" }, shares(draft.totalMinor, draft.splitWith))) else emptyList()
        val withExtras = spread(draft)
        val kept = draft.items.zip(withExtras).filter { (item, amount) -> !item.skipped && amount > 0L }
        val head = draft.merchant.ifBlank { "Bill" }
        return if (draft.perItem) {
            kept.map { (item, amount) ->
                val qty = if (item.quantity != 1.0) " ×${item.quantity.toString().removeSuffix(".0")}" else ""
                Entry(item.categoryId, amount, listOf(item), "${item.name}$qty · $head".take(240), sharesFor(item.forWhom, amount, draft.splitWith))
            }
        } else {
            // Per category; an item for one friend, or kept yours alone, stays apart from what's shared like the bill.
            kept.groupBy { (item, _) -> item.categoryId to item.forWhom }.map { (key, rows) ->
                val amount = rows.sumOf { it.second }
                val items = rows.map { it.first }
                val names = items.joinToString(", ") { it.name }
                Entry(key.first, amount, items, "$head: $names".let { if (it.length <= 240) it else it.take(239) + "…" },
                    sharesFor(key.second, amount, draft.splitWith))
            }.sortedByDescending { it.amountMinor }
        }
    }

    /**
     * Each item's amount with its share of tax, charges, discount and any gap; odd paise go to the biggest.
     * A coupon or discount line (a minus amount) isn't an item: it comes off the others by their size, like a
     * discount on the whole bill, and is 0 itself.
     */
    fun spread(draft: BillDraft): List<Long> {
        val base = draft.items.map { it.amountMinor.coerceAtLeast(0L) }
        val sum = base.sum()
        val extra = draft.totalMinor - sum
        val out = base.map { amount -> amount + if (sum > 0L) extra * amount / sum else extra / base.size }.toMutableList()
        val left = draft.totalMinor - out.sum()
        if (left != 0L && out.isNotEmpty()) { val i = base.indices.maxBy { base[it] }; out[i] += left }
        return out
    }

    private fun sharesFor(forWhom: String?, amountMinor: Long, splitWith: List<String>): Map<String, Long> = when {
        forWhom == DraftItem.ME -> emptyMap()
        !forWhom.isNullOrBlank() -> mapOf(forWhom.replace(",", " ").replace(";", " ").replace("=", " ").trim() to amountMinor)
        else -> shares(amountMinor, splitWith)
    }

    /** Ids of [draft]'s entries that still exist; when none do, it goes back to waiting. */
    fun follow(draft: BillDraft, existing: Set<Long>): BillDraft {
        if (!draft.isLogged) return draft
        val left = draft.loggedIds.filter { it in existing }
        return if (left.size == draft.loggedIds.size) draft else draft.copy(loggedIds = left, loggedAtMillis = draft.loggedAtMillis.takeIf { left.isNotEmpty() })
    }

    /** An equal split between you and [friends]; odd paise stay with you. */
    fun shares(amountMinor: Long, friends: List<String>): Map<String, Long> {
        val names = friends.map { it.replace(",", " ").replace(";", " ").replace("=", " ").trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        if (names.isEmpty()) return emptyMap()
        val each = amountMinor / (names.size + 1)
        return if (each <= 0L) emptyMap() else names.associateWith { each }
    }

    /** Whether [draft] looks like a bill already logged: same shop, day and total. */
    fun alreadyLogged(draft: BillDraft, all: List<BillDraft>): BillDraft? = all.firstOrNull {
        it.id != draft.id && it.isLogged && it.totalMinor == draft.totalMinor && it.dateEpochDay == draft.dateEpochDay &&
            it.merchant.trim().equals(draft.merchant.trim(), ignoreCase = true)
    }
}

/**
 * A bill split by what each person had. [claims] is item id → person → portions: "2 of the 3 burgers" is 2,
 * a shared starter is 1 each. Everyone in [people] is a name; [DraftItem.ME] is you.
 */
@Serializable
data class SplitPlan(
    val people: List<String> = listOf(DraftItem.ME),
    val claims: Map<Long, Map<String, Int>> = emptyMap(),
    /** A tip on top of the bill: [tipPercent] of the food, or a fixed [tipMinor] when the percent is null. */
    val tipPercent: Int? = null,
    val tipMinor: Long = 0L,
    val paidBy: String = DraftItem.ME,
    /** Everyone but whoever paid pays a round number; the payer takes the few rupees of difference. */
    val roundRupees: Boolean = false,
    /** People who have already paid their share back. */
    val settled: List<String> = emptyList(),
)
