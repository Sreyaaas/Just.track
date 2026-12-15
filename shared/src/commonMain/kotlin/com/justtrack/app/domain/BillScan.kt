package com.justtrack.app.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Scan bill (beta): an AI chat app reads the photo of a bill with [prompt] and answers in JSON; [read] turns that
 * answer into items, checks them against the bill's total, and [byCategory] makes one expense per category.
 * Nothing is dropped: every item stays in a note, and a gap between the items and the total is shown, never hidden.
 */
object BillScan {
    data class Item(val name: String, val quantity: Double, val amountMinor: Long, val category: String)

    data class Bill(
        val merchant: String,
        val dateEpochDay: Long?,
        val currency: String,
        val items: List<Item>,
        val taxMinor: Long,
        val discountMinor: Long,
        val otherChargesMinor: Long,
        val totalMinor: Long,
        val paymentMethod: String,
        val notes: String,
    ) {
        val itemsMinor: Long get() = items.sumOf { it.amountMinor }
        val workedOutMinor: Long get() = itemsMinor + taxMinor + otherChargesMinor - discountMinor
        /** What the items, tax and charges miss of the printed total: above zero, the bill says more. */
        val gapMinor: Long get() = totalMinor - workedOutMinor
        val adds: Boolean get() = kotlin.math.abs(gapMinor) <= 100L // within ₹1 of rounding
    }

    sealed interface Result {
        data class Read(val bill: Bill) : Result
        data class Problem(val why: String) : Result
    }

    /** One expense for each category; tax, charges, discount and any gap are shared out by each one's share. */
    data class Part(val category: String, val amountMinor: Long, val items: List<Item>)

    val prompt: String = """
You read a photo of a shop or restaurant bill for a money tracker app. Look at the bill photo I attach and reply with ONLY this JSON, no other words, no code fences:
{
  "merchant": "shop name as printed",
  "date": "YYYY-MM-DD or null if not printed",
  "currency": "INR",
  "items": [
    {"name": "item as printed", "quantity": 1, "amount": 0.00, "category": "one of: Food, Groceries, Household, Personal care, Health, Clothes, Electronics, Transport, Entertainment, Drinks, Other"}
  ],
  "tax": 0.00,
  "discount": 0.00,
  "other_charges": 0.00,
  "total": 0.00,
  "payment_method": "cash / card / UPI / unknown",
  "notes": "anything unclear, cut off or hard to read"
}
Rules:
- "amount" is the line total for that item (quantity × price), after any discount printed on that line.
- List EVERY line item, even small ones. Do not merge or skip any.
- "tax" is all GST/CGST/SGST/VAT/cess added together. "other_charges" is service charge, delivery, packing, tip, round-off up.
- "discount" is any bill-level discount, coupon or round-off down, as a positive number.
- "total" is the final amount paid as printed on the bill.
- Numbers only, no currency symbols or commas. If you can't read something, say so in "notes" rather than guessing.
- If there are several bills in the photo, only read the main one and say so in "notes".
""".trim()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Reads what the AI answered, even wrapped in ```json fences or a sentence either side. */
    fun read(answer: String, todayEpochDay: Long): Result {
        val start = answer.indexOf('{')
        val end = answer.lastIndexOf('}')
        if (start < 0 || end <= start) return Result.Problem("There's no JSON in that. Copy the AI's whole answer and paste it again.")
        val root = runCatching { json.parseToJsonElement(answer.substring(start, end + 1)) as? JsonObject }.getOrNull()
            ?: return Result.Problem("That JSON is broken or cut off. Ask the AI to send it again, complete.")
        val items = (root["items"] as? JsonArray).orEmpty().mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            val name = o.text("name").ifBlank { "Item" }
            val amount = o.money("amount") ?: o.money("price")?.let { price -> (price * (o.number("quantity") ?: 1.0)).toLong() } ?: return@mapNotNull null
            Item(name.take(80), o.number("quantity")?.takeIf { it > 0 } ?: 1.0, amount, o.text("category").ifBlank { "Other" }.take(40))
        }
        val total = root.money("total") ?: 0L
        if (items.isEmpty() && total <= 0L) return Result.Problem("No items or total in that answer. Try the photo again, flat and in good light.")
        val date = root.text("date").takeIf { it.length >= 10 }?.let { runCatching { kotlinx.datetime.LocalDate.parse(it.take(10)).toEpochDays().toLong() }.getOrNull() }
            ?.takeIf { it <= todayEpochDay && it > todayEpochDay - 3650 }
        return Result.Read(
            Bill(
                merchant = root.text("merchant").take(60),
                dateEpochDay = date,
                currency = root.text("currency").uppercase().takeIf { it.length == 3 && it.all(Char::isLetter) } ?: "INR",
                items = items,
                taxMinor = root.money("tax") ?: 0L,
                discountMinor = kotlin.math.abs(root.money("discount") ?: 0L),
                otherChargesMinor = root.money("other_charges") ?: 0L,
                totalMinor = if (total > 0L) total else items.sumOf { it.amountMinor },
                paymentMethod = root.text("payment_method"),
                notes = root.text("notes").take(300),
            ),
        )
    }

    /**
     * Groups items by category and shares tax, charges, discount and any gap out by size, so the parts add up to
     * exactly what was paid. Odd paise go to the biggest part.
     */
    fun byCategory(bill: Bill): List<Part> {
        val groups = bill.items.groupBy { it.category.trim().ifBlank { "Other" } }
        if (groups.isEmpty()) return listOf(Part("Other", bill.totalMinor, emptyList()))
        val base = groups.mapValues { (_, items) -> items.sumOf { it.amountMinor } }
        val baseSum = base.values.sum()
        val extra = bill.totalMinor - baseSum
        val parts = base.map { (category, amount) ->
            val share = if (baseSum > 0L) extra * amount / baseSum else extra / base.size
            Part(category, amount + share, groups.getValue(category))
        }.sortedByDescending { it.amountMinor }.toMutableList()
        val left = bill.totalMinor - parts.sumOf { it.amountMinor }
        if (left != 0L) parts[0] = parts[0].copy(amountMinor = parts[0].amountMinor + left)
        return parts.filter { it.amountMinor != 0L }
    }

    /** "DMart: Milk ×2, Bread, Eggs" for the expense's note, as long as it fits. */
    fun note(merchant: String, part: Part, max: Int = 240): String {
        val names = part.items.joinToString(", ") { item ->
            if (item.quantity != 1.0) "${item.name} ×${item.quantity.toString().removeSuffix(".0")}" else item.name
        }
        val head = merchant.ifBlank { "Bill" }
        val text = if (names.isBlank()) head else "$head: $names"
        return if (text.length <= max) text else text.take(max - 1).trimEnd(',', ' ') + "…"
    }

    private fun JsonObject.text(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull?.trim()?.takeIf { !it.equals("null", true) }.orEmpty()

    private fun JsonObject.number(key: String): Double? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.replace(Regex("[^0-9.\\-]"), "")?.toDoubleOrNull()

    private fun JsonObject.money(key: String): Long? = number(key)?.let { kotlin.math.round(it * 100).toLong() }

    private fun JsonElement?.orEmpty(): List<JsonElement> = (this as? JsonArray) ?: emptyList()
}
