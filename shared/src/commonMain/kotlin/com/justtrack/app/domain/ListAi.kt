package com.justtrack.app.domain

import com.justtrack.app.data.local.TodoItemEntity

/** A list to begin from, for things most people write down again and again. */
enum class ListStarter(val label: String, val emoji: String, val things: List<String>) {
    GROCERIES("Groceries", "🛒", listOf("Milk", "Eggs", "Bread", "Rice", "Dal", "Onions", "Tomatoes", "Fruit", "Curd", "Oil", "Tea or coffee")),
    PACKING("Packing", "🎒", listOf("ID card", "Phone charger", "Power bank", "Clothes", "Toiletries", "Medicines", "Water bottle", "Wallet and cards", "House locked, lights and gas off")),
    PARTY("Party", "🎉", listOf("Guest list", "Book the place", "Order the cake", "Snacks", "Drinks and ice", "Plates and cups", "Music", "Bin bags")),
    MOVING("Moving house", "📦", listOf("Book movers", "Boxes and tape", "Shift the gas connection", "Shift the internet", "Update your address at the bank", "Meter readings and photos", "Get the deposit back", "Deep clean")),
    CLEANING("Deep clean", "🧹", listOf("Kitchen shelves", "Fridge", "Bathroom tiles", "Fans", "Windows", "Under the bed", "Wash the curtains", "Clothes to give away")),
    HABITS("Every day", "🌱", listOf("Drink enough water", "Walk 20 minutes", "Read 10 pages", "Sleep by 11")),
}

/** Lists that go out to an AI app as a question and come back filled in. */
object ListAi {
    data class Thing(val text: String, val note: String = "", val priceMinor: Long? = null)

    data class Made(val name: String, val emoji: String, val things: List<Thing>)

    /** Where something is in the shop and about what it costs. */
    data class Placed(val id: Long, val aisle: String, val priceMinor: Long?)

    private const val THING_LINES = """Item: what it is, with how much ("Onions, 1 kg")
Price: about what it costs in rupees, number only, or empty if it isn't something to buy
Note: only if there's something I'd get wrong without it, under 10 words"""

    fun makePrompt(about: String): String = """
Make me a checklist for this: ${about.trim().take(3000)}
If I attach a recipe, a photo or a message, use everything in it, and work out the right amounts. Leave out what everyone has at home, like salt and water. Keep it to what's really needed, in the order I'd do it or walk through a shop. Reply with ONLY these lines, in exactly this form. First, once:
List: a short name for it
Emoji: one emoji

Then for each thing, with an empty line between them:
$THING_LINES
""".trim()

    fun missingPrompt(name: String, things: List<String>, trip: String?): String = """
Here is my list "${name.trim()}"${trip?.let { " for my trip to $it" } ?: ""}:
${things.take(100).joinToString("\n") { "- $it" }}

What have I probably forgotten? Only things that really belong on it, the most important first, at most 10, and nothing that's there already. Reply with ONLY these lines for each one, in exactly this form, with an empty line between them:
$THING_LINES
""".trim()

    fun shopPrompt(items: List<TodoItemEntity>): String = """
I'm going shopping with this list:
${items.mapIndexed { i, it -> "${i + 1}. ${it.text}" + if (it.note.isNotBlank()) " (${it.note})" else "" }.joinToString("\n")}

Put it in the order I'd walk through an Indian supermarket, with cold and frozen things last, and estimate each price. Reply with ONLY these lines for each one, in exactly this form, with an empty line between them:
Number: its number from my list
Aisle: vegetables, dairy, staples and so on, one or two words
Price: about what it costs in rupees, number only
""".trim()

    fun read(answer: String): Made {
        val head = AiLines.blocks(answer, "list").firstOrNull()
        val things = AiLines.blocks(answer, "item").map { m ->
            Thing(m.getValue("item").trimEnd('.').take(120), m["note"].orEmpty().take(120), price(m["price"]))
        }.distinctBy { it.text.lowercase() }.take(100)
        val emoji = head?.get("emoji")?.trim()?.takeIf { e -> e.isNotEmpty() && e.length <= 8 && e.none { it.isLetterOrDigit() } }.orEmpty()
        return Made(head?.get("list").orEmpty().take(40), emoji, things)
    }

    fun readShop(answer: String, items: List<TodoItemEntity>): List<Placed> = AiLines.blocks(answer, "number").mapNotNull { m ->
        val item = Regex("""\d+""").find(m.getValue("number"))?.value?.toIntOrNull()?.let { items.getOrNull(it - 1) } ?: return@mapNotNull null
        Placed(item.id, m["aisle"].orEmpty().take(30), price(m["price"]))
    }.distinctBy { it.id }

    /** [items] in the shop's order, with the aisle and price filled in where there was none. What you wrote yourself stays. */
    fun shopReady(items: List<TodoItemEntity>, placed: List<Placed>): List<TodoItemEntity> {
        val byId = items.associateBy { it.id }
        val first = placed.mapNotNull { p -> byId[p.id]?.let { it to p } }
        val rest = items.filter { i -> placed.none { it.id == i.id } }
        val start = items.minOfOrNull { it.sortOrder } ?: 0
        return (first.map { (item, p) -> item.copy(note = item.note.ifBlank { p.aisle }, priceMinor = item.priceMinor ?: p.priceMinor) } + rest).mapIndexed { i, item -> item.copy(sortOrder = start + i) }
    }

    /** "₹1,200", "80-100" (the higher, so the basket isn't a surprise), "about 45.50". */
    private fun price(raw: String?): Long? {
        val numbers = Regex("""\d+(?:\.\d{1,2})?""").findAll(raw.orEmpty().replace(",", "")).mapNotNull { it.value.toDoubleOrNull() }.take(2).toList()
        return numbers.maxOrNull()?.takeIf { it > 0 && it < 100_000_000 }?.let { kotlin.math.round(it * 100).toLong() }
    }
}
