package com.justtrack.app.domain

import com.justtrack.app.data.local.SideJobEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The clock, the tax a client held back and when you last asked. Kept as JSON in the job's own row. */
@Serializable
data class JobFacts(
    val workedMinutes: Long = 0L,
    /** Set while the clock is running. */
    val clockSinceMillis: Long? = null,
    /** TDS: the client pays this to the tax office for you, so it isn't still owed. */
    val tdsMinor: Long = 0L,
    val askedEpochDay: Long? = null,
    val askedTimes: Int = 0,
    val archived: Boolean = false,
) {
    fun minutesAt(nowMillis: Long): Long = workedMinutes + (clockSinceMillis?.let { ((nowMillis - it) / 60_000L).coerceAtLeast(0L) } ?: 0L)

    fun started(nowMillis: Long) = if (clockSinceMillis != null) this else copy(clockSinceMillis = nowMillis)
    fun stopped(nowMillis: Long) = copy(workedMinutes = minutesAt(nowMillis), clockSinceMillis = null)
}

private val jobJson = Json { ignoreUnknownKeys = true; encodeDefaults = false }

val SideJobEntity.about: JobFacts
    get() = if (facts.isBlank()) JobFacts() else runCatching { jobJson.decodeFromString(JobFacts.serializer(), facts) }.getOrDefault(JobFacts())

fun SideJobEntity.with(about: JobFacts): SideJobEntity =
    copy(facts = if (about == JobFacts()) "" else jobJson.encodeToString(JobFacts.serializer(), about))

object JobAi {
    val SideJobEntity.isArchived: Boolean get() = about.archived

    /** Paste a client's messages; the AI finds who, what, how much and by when. */
    fun chatPrompt(chat: String, today: String): String = """
Read this chat with a client and list each paid job in it. Today is $today. Reply with ONLY these lines for each job, in exactly this form, with an empty line between jobs. Leave a value empty if the chat doesn't say. Don't guess an amount.
Client: 
Work: what I'm doing, under 8 words
Amount: number only
Currency: 3 letters, e.g. INR
Payment due: YYYY-MM-DD
Notes: what was agreed that I shouldn't forget, one or two sentences

The chat:
${chat.trim().take(6000)}
""".trim()

    /** What to charge, from what you've really earned an hour. */
    fun quotePrompt(work: String, hourly: String?, currency: String): String = """
Help me price a freelance job. The job: ${work.trim()}
${if (hourly != null) "On past jobs I've really earned about $hourly an hour, counting every hour." else "I don't know my hourly rate yet."}
Work out realistic hours including calls and changes, then give me three prices in $currency: a fair one, a confident one and the lowest I should accept. Say what each includes, how many rounds of changes, and how much to ask for up front. Then write the short message I can send the client. If something about the job would change the price a lot, ask me that first.
""".trim()

    fun read(answer: String, currency: String): List<SideJobEntity> = AiLines.blocks(answer, "client").map { m ->
        SideJobEntity(
            client = m.getValue("client").take(80),
            work = m["work"].orEmpty().take(120),
            amountMinor = amount(m["amount"].orEmpty()) ?: 0L,
            currency = m["currency"]?.uppercase()?.takeIf { code -> code.length == 3 && code.all { it in 'A'..'Z' } } ?: currency,
            dueEpochDay = day(m["payment due"].orEmpty()),
            notes = m["notes"].orEmpty().take(500),
        )
    }

    internal fun day(text: String): Long? = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""").find(text)?.let { m ->
        val (y, mo, d) = m.destructured
        if (mo.toInt() in 1..12 && d.toInt() in 1..31) OnMe.epochDay(y.toInt(), mo.toInt(), d.toInt()) else null
    }

    private val MONEY = Regex("""(₹|rs\.?|inr|\$|€|£)?\s?(\d[\d,]*(?:\.\d{1,2})?)\s?(k|lakhs?|l)?(?![\w:/])""", RegexOption.IGNORE_CASE)

    private fun value(m: MatchResult): Long? {
        val number = m.groupValues[2].replace(",", "").toDoubleOrNull() ?: return null
        val times = when (m.groupValues[3].lowercase()) { "k" -> 1_000.0; "l", "lakh", "lakhs" -> 100_000.0; else -> 1.0 }
        return (number * times * 100).toLong().takeIf { it in 1..100_000_000_000L }
    }

    fun amount(text: String): Long? = MONEY.find(text)?.let(::value)

    /** "Logo for Asha 8000 due Friday": the amount is the number with a sign, a k, or at least three digits. */
    fun quick(text: String, today: Long, currency: String, clients: List<String> = emptyList()): SideJobEntity? {
        val money = MONEY.findAll(text).firstOrNull { m ->
            m.groupValues[1].isNotEmpty() || m.groupValues[3].isNotEmpty() || m.groupValues[2].substringBefore('.').count(Char::isDigit) >= 3
        } ?: return null
        val amount = value(money) ?: return null
        val rest = text.removeRange(money.range).replace(Regex("""\s+(?:for|at)\s*(?=,|$)|\bdue\b""", RegexOption.IGNORE_CASE), " ").replace(Regex("""\s*,\s*"""), " ").trim()
        val read = OnMe.read(rest, today)
        val known = clients.firstOrNull { it.isNotBlank() && WordMatch.mentions(rest, it) }
        val named = Regex("""\bfor\s+(.+)$""", RegexOption.IGNORE_CASE).find(read.what)
        val client = known ?: named?.groupValues?.get(1)?.trim().orEmpty()
        val work = read.what.let { w -> named?.let { w.removeRange(it.range) } ?: w }.trim()
        if (client.isBlank() && work.isBlank()) return null
        return SideJobEntity(
            client = client.ifBlank { work }.replaceFirstChar { it.uppercase() }, work = if (client.isBlank()) "" else work.replaceFirstChar { it.uppercase() },
            amountMinor = amount, currency = currency, dueEpochDay = read.dueDay,
        )
    }

    /** What to send about a payment. It starts friendly and gets plainer the later it is. */
    fun nudge(client: String, work: String, amount: String, daysLate: Long, dueText: String?, payTo: String?): String {
        val who = client.trim().substringBefore(' ')
        val what = if (work.isBlank()) "the work" else work.trim().replaceFirstChar { it.lowercase() }
        val body = when {
            daysLate <= 0L -> "Hi $who, sharing the payment for $what: $amount${dueText?.let { ", due $it" }.orEmpty()}. Thank you!"
            daysLate <= 7L -> "Hi $who, hope you're doing well. A small reminder that $amount for $what was due $dueText. Could you check on it when you get a minute?"
            daysLate <= 21L -> "Hi $who, following up on $amount for $what. It was due $dueText, so it's $daysLate days late now. Which day should I expect it?"
            else -> "Hi $who, $amount for $what has been pending since $dueText, which is $daysLate days. Please pay it this week. If something is holding it up, tell me today so we can sort it out."
        }
        return if (payTo.isNullOrBlank()) body else "$body\n\nPay to: $payTo"
    }
}
