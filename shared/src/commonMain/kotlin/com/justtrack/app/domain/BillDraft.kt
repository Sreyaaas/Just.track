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
)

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
) {
    val isLogged: Boolean get() = loggedIds.isNotEmpty()
    val itemsMinor: Long get() = items.sumOf { it.amountMinor }
    val workedOutMinor: Long get() = itemsMinor + taxMinor + otherChargesMinor - discountMinor
    val gapMinor: Long get() = totalMinor - workedOutMinor
    val adds: Boolean get() = kotlin.math.abs(gapMinor) <= 100L
    val uncategorised: Int get() = items.count { it.categoryId == null }
}

object BillDrafts {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    fun encode(drafts: List<BillDraft>): String = json.encodeToString(drafts)
    fun decode(text: String): List<BillDraft> = runCatching { json.decodeFromString<List<BillDraft>>(text) }.getOrDefault(emptyList())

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

    /** One entry for each category, adding up to exactly the total, tax and the rest shared out by size. */
    data class Entry(val categoryId: Long?, val amountMinor: Long, val items: List<DraftItem>, val note: String, val shares: Map<String, Long>)

    fun entries(draft: BillDraft): List<Entry> {
        val asBill = BillScan.Bill(
            merchant = draft.merchant, dateEpochDay = draft.dateEpochDay, currency = draft.currency,
            items = draft.items.map { BillScan.Item(it.name, it.quantity, it.amountMinor, it.categoryId?.toString() ?: "none") },
            taxMinor = draft.taxMinor, discountMinor = draft.discountMinor, otherChargesMinor = draft.otherChargesMinor,
            totalMinor = draft.totalMinor, paymentMethod = draft.paymentMethod, notes = draft.notes,
        )
        val byId = draft.items.groupBy { it.categoryId?.toString() ?: "none" }
        return BillScan.byCategory(asBill).filter { it.amountMinor > 0L }.map { part ->
            val items = byId[part.category].orEmpty()
            Entry(part.category.toLongOrNull(), part.amountMinor, items, BillScan.note(draft.merchant, part), shares(part.amountMinor, draft.splitWith))
        }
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
