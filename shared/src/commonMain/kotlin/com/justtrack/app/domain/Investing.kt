package com.justtrack.app.domain

import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.local.IpoStatus
import com.justtrack.app.data.sipDaysDue
import kotlin.math.pow

/** What's ahead for the money already put in. */
object InvestAhead {
    enum class What { SIP, MATURES, UNLOCKS }

    data class Next(val item: InvestmentEntity, val day: Long, val what: What, val amountMinor: Long?)

    /** Instalments in the next month, and deposits or lock-ins ending within [within] days, soonest first. */
    fun next(items: List<InvestmentEntity>, today: Long, within: Long = 60): List<Next> = items.filter { it.ipoStatus != IpoStatus.APPLIED && it.ipoStatus != IpoStatus.NOT_ALLOTTED }.flatMap { item ->
        val amount = item.sipAmountMinor
        val day = item.sipDay
        val sip = if (amount != null && amount > 0L && day != null) {
            sipDaysDue(day, maxOf(item.sipLastEpochDay ?: item.dateEpochDay, today), today + 31).firstOrNull()
                ?.takeIf { d -> item.maturityEpochDay.let { it == null || d < it } }?.let { Next(item, it, What.SIP, amount) }
        } else null
        val end = item.maturityEpochDay?.takeIf { it in today..(today + within) && item.investedMinor > 0L }?.let {
            val deposit = item.kind == InvestmentKind.FIXED_DEPOSIT || item.kind == InvestmentKind.RECURRING_DEPOSIT
            val pays = item.ratePercent?.let { rate ->
                when (item.kind) {
                    InvestmentKind.FIXED_DEPOSIT -> Deposits.fdMaturity(item.investedMinor, rate, item.dateEpochDay, it)
                    InvestmentKind.RECURRING_DEPOSIT -> amount?.let { a -> Deposits.rdMaturity(a, rate, Deposits.monthsBetween(item.dateEpochDay, it)) }
                    else -> null
                }
            }
            Next(item, it, if (deposit) What.MATURES else What.UNLOCKS, pays ?: item.currentValueMinor)
        }
        listOfNotNull(sip, end)
    }.sortedBy { it.day }

    /** What [monthly] put in at the start of every month, and [once] today, come to after [years] at [percent] a year. */
    fun grows(monthly: Long, once: Long, percent: Double, years: Int): Long {
        val months = years.coerceIn(0, 60) * 12
        if (percent <= 0.0) return once + monthly * months
        val r = (1 + percent / 100).pow(1 / 12.0) - 1
        val sip = monthly * ((1 + r).pow(months) - 1) / r * (1 + r)
        return (sip + once * (1 + r).pow(months)).toLong()
    }
}

/** Holdings read off a broker's screen by an AI app, and plain explanations of what's held. */
object InvestAi {
    data class Held(val name: String, val kind: InvestmentKind, val platform: String?, val investedMinor: Long, val worthMinor: Long?)

    /** [old] when it's one already here: only what it's worth changes then. */
    data class Change(val held: Held, val old: InvestmentEntity?)

    private val kinds = mapOf(
        "mutual fund" to InvestmentKind.MUTUAL_FUND, "stock" to InvestmentKind.STOCK, "gold" to InvestmentKind.GOLD, "bond" to InvestmentKind.BONDS,
        "crypto" to InvestmentKind.CRYPTO, "ppf" to InvestmentKind.PPF, "epf" to InvestmentKind.EPF, "nps" to InvestmentKind.NPS, "other" to InvestmentKind.OTHER,
    )

    val readPrompt: String = """
I'm attaching screenshots of my investments page from an app like Kite, Coin or Groww. Read every holding in them. Copy numbers exactly as shown, never guess one you can't see, and add nothing that isn't there. Amounts are totals for the holding, not the price of one share. Reply with ONLY these lines for each holding, in exactly this form, with an empty line between them:
Holding: its name
Kind: ${kinds.keys.joinToString(", ")}
App: the app it's in, if you can tell
Invested: total put in, number only
Now: what it's worth now, number only
""".trim()

    /** For reading over there. Asks for how it works, not for what to buy. */
    fun explainPrompt(name: String, kind: InvestmentKind): String = """
I hold this: ${name.trim()} (${kind.label}, India). Explain it to me like I'm new to investing, in under 250 words:
1. What it really is and where the money goes
2. What it costs me to hold and to sell, like expense ratio, exit load or charges
3. How it's taxed in India when I take money out, and what changes with how long I've held it
4. What could make it fall, and how badly it has fallen before
5. Any lock-in or date I should know
Look up current figures and give the source for each. Don't tell me to buy or sell.
""".trim()

    fun read(answer: String): List<Held> = AiLines.blocks(answer, "holding").mapNotNull { m ->
        val now = amount(m["now"])
        // Without what went in, what it's worth is the closest there is.
        val put = amount(m["invested"]) ?: now ?: return@mapNotNull null
        val said = m["kind"].orEmpty().lowercase()
        Held(m.getValue("holding").take(80), kinds.entries.firstOrNull { it.key in said }?.value ?: InvestmentKind.OTHER, m["app"]?.take(30), put, now)
    }.distinctBy { key(it.name) to it.platform?.lowercase() }.take(200)

    fun compare(held: List<Held>, mine: List<InvestmentEntity>): List<Change> {
        val open = mine.filter { it.ipoStatus != IpoStatus.APPLIED && it.ipoStatus != IpoStatus.NOT_ALLOTTED }.toMutableList()
        return held.map { h ->
            val same = open.filter { key(it.name) == key(h.name) }
            // The same share in two apps is two holdings.
            val old = same.firstOrNull { it.platform != null && it.platform.equals(h.platform, ignoreCase = true) } ?: same.firstOrNull { it.platform == null || h.platform == null }
            if (old != null) open.remove(old)
            Change(h, old)
        }
    }

    /** "Nifty 50 Index Fund - Direct Growth" and "nifty 50 index" are the same thing. */
    private fun key(name: String): String {
        val words = name.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        return words.filter { it !in setOf("fund", "direct", "growth", "plan", "option", "ltd", "limited", "the") }.ifEmpty { words }.joinToString(" ")
    }

    private fun amount(raw: String?): Long? {
        val text = raw.orEmpty().lowercase().replace(",", "")
        val number = Regex("""\d+(?:\.\d+)?""").find(text) ?: return null
        val times = when { Regex("""\b(cr|crore)""").containsMatchIn(text) || text.trim().endsWith("cr") -> 10_000_000.0; Regex("""\d\s*l(ac|akh)?s?\b""").containsMatchIn(text) -> 100_000.0; Regex("""\d\s*k\b""").containsMatchIn(text) -> 1_000.0; else -> 1.0 }
        return (number.value.toDouble() * times * 100).takeIf { it >= 1 && it < 1e14 }?.let { kotlin.math.round(it).toLong() }
    }
}
