package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import kotlinx.datetime.LocalDate

/**
 * A bill on a trip whoever paid it and whoever it was for, you or not. An empty name is you, as everywhere on a trip.
 * One paid by several people is kept as one entry for each payer, so balances and syncing need no new rules.
 */
object TripBills {
    const val ME = ""

    data class Bill(
        val note: String,
        val currency: String,
        val dateEpochDay: Long,
        val category: String? = null,
        /** What each payer put in. */
        val paid: Map<String, Long>,
        /** What each person's part is. Adds up to what was paid. */
        val shares: Map<String, Long>,
    ) {
        val totalMinor: Long get() = paid.values.sum()
        val isComplete: Boolean get() = totalMinor > 0L && paid.values.all { it > 0L } && shares.values.all { it >= 0L } && shares.values.sum() == totalMinor
    }

    /** Money handed from one person to another. */
    data class Gave(val from: String, val to: String, val amountMinor: Long, val currency: String, val dateEpochDay: Long, val note: String = "")

    /** The whole amount by each person's parts: a couple counts as 2. No paisa is lost: the first ones take the odd ones. */
    fun byParts(totalMinor: Long, parts: Map<String, Int>): Map<String, Long> {
        val each = parts.filterValues { it > 0 }
        val all = each.values.sum().toLong()
        if (totalMinor <= 0L || all <= 0L) return emptyMap()
        val out = LinkedHashMap<String, Long>()
        each.forEach { (name, n) -> out[name] = MulDiv.of(totalMinor, n.toLong(), all) }
        var odd = totalMinor - out.values.sum()
        while (odd > 0L) for (name in out.keys.toList()) { if (odd <= 0L) break; out[name] = out.getValue(name) + 1L; odd-- }
        return out.filterValues { it > 0L }
    }

    fun equally(totalMinor: Long, people: List<String>): Map<String, Long> = byParts(totalMinor, people.associateWith { 1 })

    /** Each payer with the shares their money covered. Every payer's add up to what they paid, and every person's to their part. */
    fun perPayer(bill: Bill): List<Pair<String, Map<String, Long>>> {
        val left = LinkedHashMap(bill.shares.filterValues { it > 0L })
        return bill.paid.entries.map { (payer, minor) ->
            val rest = left.values.sum()
            val took = LinkedHashMap<String, Long>()
            left.forEach { (name, part) -> took[name] = MulDiv.of(part, minor, rest) }
            var odd = minor - took.values.sum()
            while (odd > 0L) {
                val open = left.keys.filter { left.getValue(it) > took.getValue(it) }
                if (open.isEmpty()) break
                for (name in open) { if (odd <= 0L) break; took[name] = took.getValue(name) + 1L; odd-- }
            }
            took.forEach { (name, part) -> left[name] = left.getValue(name) - part }
            payer to took.filterValues { it > 0L }
        }
    }

    /**
     * The entry with every amount in [currency], for adding up a trip that has more than one. Only for totals: the
     * real entry keeps the currency it was paid in. The parts still add up to the whole after rounding.
     */
    fun counted(tx: TransactionDetailRow, currency: String?): TransactionDetailRow {
        if (currency.isNullOrBlank() || tx.currency.isBlank() || tx.currency.equals(currency, ignoreCase = true)) return tx
        fun conv(minor: Long) = moneyIn(minor, tx.currency, currency)
        fun conv(shares: String?) = TripSplitCodec.decodeShares(shares).mapValues { conv(it.value) }.toMutableMap()
        val shares = conv(tx.tripSplitShares)
        val friendPaid = tx.type == TransactionType.EXPENSE && !tx.tripPaidBy.isNullOrBlank()
        if (tx.type != TransactionType.EXPENSE || shares.isEmpty()) {
            return tx.copy(amountMinor = conv(tx.amountMinor), tripOwedMinor = conv(tx.tripOwedMinor), tripSettledMinor = conv(tx.tripSettledMinor), currency = currency)
        }
        val total = conv(tx.amountMinor + tx.tripSettledMinor)
        if (friendPaid) {
            val mine = conv(tx.tripOwedMinor)
            // A rounding paisa goes to whoever has the most, so it can never turn a share negative.
            if (FriendPaidSplit.isComplete(tx.amountMinor, tx.tripOwedMinor, tx.tripSplitShares)) shares.maxByOrNull { it.value }?.let { shares[it.key] = it.value + (total - mine - shares.values.sum()) }
            return tx.copy(amountMinor = total, tripOwedMinor = mine, tripSplitShares = TripSplitCodec.encodeShares(shares), currency = currency)
        }
        val settled = conv(tx.tripSettledShares)
        val back = settled.values.sum()
        return tx.copy(
            amountMinor = (total - back).coerceAtLeast(0L), tripOwedMinor = (shares.values.sum() - back).coerceAtLeast(0L), tripSplitShares = TripSplitCodec.encodeShares(shares),
            tripSettledMinor = back, tripSettledShares = TripSplitCodec.encodeShares(settled), currency = currency,
        )
    }

    fun counted(payments: List<com.justtrack.app.data.local.TripPaymentEntity>, currency: String?): List<com.justtrack.app.data.local.TripPaymentEntity> =
        if (currency.isNullOrBlank()) payments else payments.map {
            if (it.currency.isBlank() || it.currency.equals(currency, ignoreCase = true)) it else it.copy(amountMinor = moneyIn(it.amountMinor, it.currency, currency), currency = currency)
        }

    /** A CSV of names with [from] as [to], each person once. */
    fun renamedCsv(csv: String?, from: String, to: String): String? =
        csv?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.map { if (it.equals(from.trim(), ignoreCase = true)) to.trim() else it }?.distinctBy { it.lowercase() }?.joinToString(",")

    /** Shares with [from] as [to]. When both had one, they're added together. */
    fun renamedShares(shares: String?, from: String, to: String): String? {
        val out = LinkedHashMap<String, Long>()
        TripSplitCodec.decodeShares(shares).forEach { (name, minor) ->
            val now = if (name.equals(from.trim(), ignoreCase = true)) to.trim() else name
            val key = out.keys.firstOrNull { it.equals(now, ignoreCase = true) } ?: now
            out[key] = (out[key] ?: 0L) + minor
        }
        return if (out.isEmpty()) shares else TripSplitCodec.encodeShares(out)
    }
}

/** Turns a group's chat into bills: it goes to an AI app as a question, and its answer comes back as a list to check. */
object TripChatAi {
    /** Stands for you in a list of names, where an empty one already means something else. */
    const val SELF = "\u0000me"

    /** One line of the answer. [bill] or [gave] is set, never both. [unknown] are names nobody on the trip has. */
    data class Found(val bill: TripBills.Bill? = null, val gave: TripBills.Gave? = null, val unknown: List<String> = emptyList())

    fun prompt(chat: String, people: List<String>, me: String, today: LocalDate, currency: String): String = """
Read this group chat from a trip and list every expense someone paid and every time one person gave another money. Today is $today.
The people: ${(listOf(me) + people).joinToString(", ")}. "I", "me" and "my" mean whoever wrote that message${if (me.isNotBlank()) ", and I am $me" else ""}. Match nicknames to these names.
Reply with ONLY these lines for each one, in exactly this form, with an empty line between them. Don't guess an amount: leave out anything without one. If a message corrects an earlier one, only list the corrected one.

What: a few words
Kind: Bill or Gave money
Amount: number only
Currency: 3 letters, $currency unless it says otherwise
Paid by: name, or for several people name=amount, name=amount
For: everyone, or the names it was for, or name=amount, name=amount when the parts differ. For money given, who got it
Date: YYYY-MM-DD
Category: Food, Stay, Transport, Activities, Shopping or Other

The chat:
${chat.trim().take(12_000)}
""".trim()

    fun looksLikeAnswer(text: String): Boolean = AiLines.blocks(text, "what").any { "amount" in it && "paid by" in it }

    fun read(answer: String, people: List<String>, me: String, today: Long, currency: String): List<Found> = AiLines.blocks(answer, "what").take(200).mapNotNull { m ->
        val total = minor(m["amount"].orEmpty()) ?: return@mapNotNull null
        val money = m["currency"]?.trim()?.uppercase()?.takeIf { c -> c.length == 3 && c.all { it in 'A'..'Z' } } ?: currency
        val day = Regex("""\d{4}-\d{2}-\d{2}""").find(m["date"].orEmpty())?.value?.let { runCatching { LocalDate.parse(it).toEpochDays().toLong() }.getOrNull() }?.takeIf { it in (today - 3_660)..today } ?: today
        val note = m.getValue("what").take(80)
        val unknown = linkedSetOf<String>()
        fun who(raw: String): String {
            val n = raw.trim().trim('.', '@').replace(Regex("[,;=]"), " ").trim().take(40)
            if (n.equals(me.trim(), ignoreCase = true) || n.lowercase() in setOf("me", "i", "myself", "you")) return TripBills.ME
            people.firstOrNull { it.equals(n, ignoreCase = true) }?.let { return it }
            // "Rayan" for "Rayan K", but never when two could be meant.
            people.filter { it.substringBefore(' ').equals(n.substringBefore(' '), ignoreCase = true) }.singleOrNull()?.let { return it }
            unknown += n
            return n
        }
        fun parts(raw: String): Map<String, Long>? = raw.split(',', ';').filter { it.isNotBlank() }.map { it.split('=', limit = 2) }.takeIf { l -> l.isNotEmpty() && l.all { it.size == 2 && minor(it[1]) != null } }
            ?.groupBy({ who(it[0]) }, { minor(it[1])!! })?.mapValues { it.value.sum() }
        fun names(raw: String): List<String> = raw.split(',', ';', '&').flatMap { it.split(" and ") }.map { it.trim() }.filter { it.isNotEmpty() }.map(::who).distinct()

        val by = m["paid by"].orEmpty()
        val to = m["for"].orEmpty()
        if ("gave" in m["kind"].orEmpty().lowercase()) {
            val from = names(by).singleOrNull() ?: return@mapNotNull null
            val got = names(to).singleOrNull()?.takeIf { it != from } ?: return@mapNotNull null
            return@mapNotNull Found(gave = TripBills.Gave(from, got, total, money, day, note), unknown = unknown.toList())
        }
        val paid = parts(by)?.takeIf { it.values.sum() == total } ?: mapOf((names(by).firstOrNull() ?: return@mapNotNull null) to total)
        val everyone = to.isBlank() || to.trim().lowercase().trimEnd('.') in setOf("everyone", "all", "all of us", "everybody", "us")
        val shares = parts(to)?.takeIf { it.values.sum() == total } ?: TripBills.equally(total, if (everyone) listOf(TripBills.ME) + people else names(to.substringBefore('=')).ifEmpty { listOf(TripBills.ME) + people })
        Found(bill = TripBills.Bill(note, money, day, m["category"]?.trim()?.takeIf { it.isNotEmpty() && !it.equals("other", true) }, paid, shares), unknown = unknown.toList())
    }

    private fun minor(raw: String): Long? {
        val n = Regex("""\d+(?:\.\d{1,2})?""").find(raw.replace(",", ""))?.value ?: return null
        val whole = n.substringBefore('.').takeIf { it.length <= 10 }?.toLong() ?: return null
        return (whole * 100 + n.substringAfter('.', "").padEnd(2, '0').take(2).toLong()).takeIf { it > 0L }
    }
}
