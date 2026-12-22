package com.justtrack.app.domain

import com.justtrack.app.data.local.WishlistItemEntity

/** Small questions for an AI app that don't belong to one page: is it worth buying, what to say to a shop, how the month went. */
object HelpAi {
    data class Worth(val verdict: String, val price: String = "", val wait: String = "", val instead: String = "") {
        /** Kept in the item's note, in place of the last answer. */
        fun into(notes: String): String {
            val mine = notes.substringBefore(MARK).trim()
            val said = listOfNotNull(verdict, price.takeIf { it.isNotBlank() }?.let { "Fair price: $it" }, wait.takeIf { it.isNotBlank() }, instead.takeIf { it.isNotBlank() }?.let { "Or: $it" }).joinToString("\n")
            return listOf(mine, "$MARK\n$said").filter { it.isNotBlank() }.joinToString("\n\n")
        }
    }

    private const val MARK = "Asked an AI:"

    fun worthPrompt(item: WishlistItemEntity): String = """
I'm thinking of buying this in India: ${item.title}${item.storeName.takeIf { it.isNotBlank() }?.let { ", from $it" }.orEmpty()}, for ${MoneyFormat.format(item.priceMinor, item.currency)}.${item.url.takeIf { it.isNotBlank() }?.let { "\nLink: $it" }.orEmpty()}

Look up what it sells for now, what it has sold for lately, and what people who own it say. Be straight with me: I'd rather not buy it than regret it. Never guess a price. Reply with ONLY these lines, in exactly this form, and leave out a line you can't confirm:
Verdict: buy, wait or skip, and why, in one sentence
Price: what a fair price is today, and where
Wait: when it's likely to be cheaper, like the next big sale, and by about how much
Instead: one thing that does the job better or for less, with its price
""".trim()

    fun readWorth(answer: String): Worth? = AiLines.blocks(answer, "verdict").firstOrNull()?.let {
        Worth(it.getValue("verdict").take(240), it["price"].orEmpty().take(160), it["wait"].orEmpty().take(200), it["instead"].orEmpty().take(200))
    }

    /** What happened with an order, as facts, for a complaint a shop has to answer. */
    fun complaintPrompt(item: ReturnItem, today: Long, dayText: (Long) -> String): String = """
Write a complaint I can send to a shop in India about an order. These are the facts:
- Item: ${item.name}, ${MoneyFormat.format(item.amountMinor, item.currency)}, bought ${dayText(item.boughtEpochDay)}
- Shop: ${item.store.ifBlank { "leave a blank for the name" }}${item.orderId.takeIf { it.isNotBlank() }?.let { "\n- Order number: $it" }.orEmpty()}${item.reason.takeIf { it.isNotBlank() }?.let { "\n- Why it went back: $it" }.orEmpty()}
- What I asked for: ${when (item.kind) { ReturnKind.CANCELLED -> "the refund for a cancelled order"; ReturnKind.REPLACEMENT -> "a replacement"; ReturnKind.RETURN -> "a refund for a return" }}
${item.history.joinToString("\n") { "- ${dayText(it.epochDay)}: ${it.stage.label}" }}${item.refundLate(today).takeIf { it > 0 }?.let { "\n- The refund is $it days late" }.orEmpty()}${if (item.stage == ReturnStage.REJECTED) "\n- The shop refused" else ""}

First check the shop's own return and refund policy and India's consumer rules for this. Then give me:
1. A short, polite, firm message for their support chat, with a date to answer by.
2. An email for their grievance officer if that doesn't work, with the official address if you can find it.
3. In two sentences, how to go to the National Consumer Helpline after that.
Use only the facts above, and don't promise me anything the rules don't say.
""".trim()

    /** Category totals only: no names, shops, notes or accounts leave the app. */
    fun monthPrompt(recap: MonthRecap, month: String): String {
        fun money(m: Long) = MoneyFormat.format(m, recap.currency)
        return """
This is my spending in $month. Only totals, by category:
Spent: ${money(recap.spentMinor)}${recap.previousSpentMinor.takeIf { it > 0 }?.let { ", ${money(it)} the month before" }.orEmpty()}${recap.incomeMinor.takeIf { it > 0 }?.let { "\nCame in: ${money(it)}" }.orEmpty()}
Days with no spending: ${recap.noSpendDays} of ${recap.days}
${recap.top.joinToString("\n") { c -> "- ${c.name}: ${money(c.amountMinor)}" + if (c.previousMinor > 0) " (${money(c.previousMinor)} the month before)" else "" }}

Tell me, kindly and in under 200 words: what stands out, one thing that went well, and three small changes for next month with roughly how much each would save. Ask me about anything that isn't clear instead of assuming. No investment advice.
""".trim()
    }
}
