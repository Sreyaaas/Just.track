package com.justtrack.app.domain

import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RecurringBillKind
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.WishlistStatus
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
enum class PromptTopic(val label: String) { FOOD("Food"), TRAVEL("Travel"), BUYING("Buying"), WRITING("Writing"), WORK("Work"), LEARNING("Learning"), MONEY("Money"), LIFE("Life"), MINE("Yours") }

/**
 * A question with gaps in it. A gap is {What it's called}, {Budget?} when it can stay empty, or
 * {Tone: warm|firm} when there are answers to choose from.
 */
@Serializable
data class PromptTemplate(
    val id: String, val title: String, val about: String = "", val topic: PromptTopic = PromptTopic.MINE, val text: String,
    /** Goes better with a photo or two. */
    val photos: Boolean = false,
    /** Other words people look for it by. */
    val words: String = "",
)

data class PromptGap(val name: String, val choices: List<String>, val optional: Boolean)

/** One worth trying today, and what in your records says so. [fill] answers what the app already knows. */
data class PromptIdea(val template: PromptTemplate, val title: String, val why: String, val fill: Map<String, String> = emptyMap(), val isNew: Boolean = false)

object Prompts {
    private val gap = Regex("\\{([^{}\\n]{1,200})\\}")
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    private fun read(inside: String): PromptGap {
        val name = inside.substringBefore(':').trim()
        return PromptGap(name.removeSuffix("?").trim(), inside.substringAfter(':', "").split('|').map { it.trim() }.filter { it.isNotEmpty() }, name.endsWith("?"))
    }

    fun gaps(text: String): List<PromptGap> = gap.findAll(text).map { read(it.groupValues[1]) }.filter { it.name.isNotEmpty() }.distinctBy { it.name }.toList()

    fun ready(text: String, answers: Map<String, String>) = gaps(text).all { it.optional || !answers[it.name].isNullOrBlank() }

    /** The finished question. A line about something left empty is dropped, except the first, which says what it's all about. */
    fun fill(text: String, answers: Map<String, String>): String {
        val first = text.lines().indexOfFirst { it.isNotBlank() }
        return text.lines().mapIndexedNotNull { n, line ->
            val empty = gap.findAll(line).any { answers[read(it.groupValues[1]).name].isNullOrBlank() }
            if (empty && n != first) null
            else gap.replace(line) { m -> answers[read(m.groupValues[1]).name]?.trim()?.ifEmpty { null } ?: "(not decided yet)" }
        }.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()
    }

    fun encode(mine: List<PromptTemplate>): String = json.encodeToString(ListSerializer(PromptTemplate.serializer()), mine)
    fun decode(text: String?): List<PromptTemplate> = text?.let { runCatching { json.decodeFromString(ListSerializer(PromptTemplate.serializer()), it) }.getOrNull() }.orEmpty()

    fun search(all: List<PromptTemplate>, query: String): List<PromptTemplate> {
        val asked = query.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        return all.filter { t ->
            val hay = "${t.title} ${t.about} ${t.words} ${t.topic.label}".lowercase()
            asked.all { it in hay }
        }
    }

    /** How an answer can look, for a prompt you make yourself. */
    val shapes = listOf(
        "Short list" to "Answer as a short list, the most useful thing first. No introduction.",
        "Step by step" to "Answer in numbered steps I can follow one at a time.",
        "One clear pick" to "Give me one clear answer and the reason in two lines, not a list of options.",
        "A table" to "Answer as a small table, then one line saying what you'd do.",
        "Ask me first" to "Before you answer, ask me up to three questions if anything important is missing.",
    )

    /** A prompt from three plain answers: what you keep asking, what's different each time, and how you like the answer. */
    fun make(what: String, changes: String, shape: String?): String = buildString {
        appendLine("Help me with this: ${what.trim().trimEnd('.').replace("{", "(").replace("}", ")")}.")
        val gaps = changes.split(',', '\n').map { it.trim().replace(Regex("[{}:|?]"), "") }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(6)
        if (gaps.isNotEmpty()) appendLine()
        gaps.forEach { g ->
            val name = g.replaceFirstChar { it.uppercase() }
            appendLine("$name: {$name}")
        }
        appendLine()
        append(shapes.firstOrNull { it.first == shape }?.second ?: "Keep it practical and short. If you're not sure about something, say so.")
    }

    /** Has an AI write the template, in a shape [parse] can read back. */
    fun askToWrite(what: String, changes: String, shape: String?): String = buildString {
        appendLine("Write me a prompt I can reuse with an AI assistant.")
        appendLine()
        appendLine("What I keep asking for: ${what.trim()}")
        if (changes.isNotBlank()) appendLine("What's different each time: ${changes.trim()}")
        if (shape != null) appendLine("How I like the answer: $shape")
        appendLine()
        appendLine("Put each thing I fill in inside curly brackets, on its own line, like {Budget}. End the name with a question mark when it can stay empty, like {Deadline?}. Give choices like this when there are only a few: {Tone: warm|firm|funny}. Use at most five.")
        appendLine("Make it specific: say what a good answer has, what to leave out, and to ask me instead of guessing.")
        appendLine()
        appendLine("Reply with only this, nothing before or after it:")
        appendLine("Title: a name of up to five words")
        appendLine("Prompt:")
        append("the prompt")
    }

    /** Title and text from an AI's answer, or null when it isn't one. */
    fun parse(answer: String): Pair<String, String>? {
        val clean = answer.replace("**", "").lines().filterNot { it.trim().startsWith("```") }
        val at = clean.indexOfFirst { it.trim().startsWith("Prompt:", ignoreCase = true) }
        if (at < 0) return null
        val title = clean.take(at).lastOrNull { it.trim().startsWith("Title:", ignoreCase = true) }?.substringAfter(':')?.trim().orEmpty()
        val text = (listOf(clean[at].substringAfter(':')) + clean.drop(at + 1)).joinToString("\n").trim()
        // What was asked, pasted back by mistake.
        if (text.isEmpty() || text == "the prompt") return null
        return title.take(50) to text.take(4_000)
    }

    private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private fun day(epoch: Long) = LocalDate.fromEpochDays(epoch.toInt()).let { "${it.day} ${months[it.month.ordinal]}" }

    /** What to try today, from what's already on this phone. Nothing here leaves it until you send a prompt yourself. */
    fun ideas(
        today: Long, currency: String, rows: List<TransactionDetailRow>, trips: List<TripEntity>, wishes: List<WishlistItemEntity>, bills: List<RecurringBillEntity>,
        chats: List<ChatPrompts.Kept>, mine: List<PromptTemplate>,
    ): List<PromptIdea> = buildList {
        fun t(id: String) = PromptLibrary.all.first { it.id == id }
        val month = rows.filter { it.type == TransactionType.EXPENSE && it.dateEpochDay in (today - 29)..today && it.currency.equals(currency, ignoreCase = true) && it.tripPaidBy.isNullOrBlank() }

        trips.filter { (it.startDateEpochDay ?: -1L) in today..(today + 60) }.minByOrNull { it.startDateEpochDay ?: 0L }?.let { trip ->
            val start = trip.startDateEpochDay ?: today
            val end = trip.endDateEpochDay?.takeIf { it > start }
            val away = start - today
            add(PromptIdea(
                t("trip"), "Plan ${trip.name}", if (away == 0L) "It starts today" else if (away == 1L) "It starts tomorrow" else "It starts in $away days",
                buildMap {
                    put("Where", trip.name)
                    put("When", day(start) + if (end != null) " to ${day(end)}, ${end - start + 1} days" else "")
                    val others = trip.membersCsv.split(',').count { it.isNotBlank() }
                    if (others > 0) put("Who's going", "${others + 1} friends")
                    trip.budgetMinor?.takeIf { it > 0L }?.let { put("Budget", MoneyFormat.format(it, currency)) }
                },
            ))
        }
        wishes.filter { it.status == WishlistStatus.WAITING }.maxByOrNull { it.createdAtEpochDay }?.let { w ->
            add(PromptIdea(t("worth"), "Is it worth buying?", "${w.title.take(40)} is on your wishlist", buildMap {
                put("What", w.title + if (w.storeName.isNotBlank()) " from ${w.storeName}" else "")
                if (w.priceMinor > 0L) put("Price", MoneyFormat.format(w.priceMinor, w.currency))
            }))
        }
        val food = month.count { r -> r.categoryName?.lowercase()?.let { c -> listOf("food", "eating", "dining", "restaurant").any { it in c } } == true }
        if (food >= 8) add(PromptIdea(t("cook"), "Cook something tonight", "You logged food $food times in 30 days"))
        if (month.size >= 15) {
            val by = month.groupBy { it.categoryName ?: "Other" }.map { (name, list) -> Triple(name, list.sumOf { it.amountMinor }, list.size) }.sortedByDescending { it.second }
            add(PromptIdea(t("cut"), "Where could I spend less?", "Mostly on ${by.take(2).joinToString(" and ") { it.first }} lately", mapOf(
                "What I spent" to by.take(10).joinToString("\n") { (name, sum, n) -> "$name: ${MoneyFormat.format(sum, currency)} in $n payment" + if (n == 1) "" else "s" },
            )))
        }
        val subs = bills.filter { it.isActive && it.kind == RecurringBillKind.SUBSCRIPTION }
        if (subs.size >= 3) add(PromptIdea(t("subs"), "Which subscriptions to drop?", "You're paying for ${subs.size}", mapOf(
            "What I pay for" to subs.take(15).joinToString("\n") { "${it.name}: ${MoneyFormat.format(it.amountMinor, it.currency)} ${it.billingCycle.name.lowercase()}" },
        )))
        // Something you keep asking about gets a prompt of its own.
        val offered = map { it.template.id }.toSet()
        val alike = PromptLibrary.all.filter { it.id !in offered && it.words.isNotBlank() }.map { p ->
            val keys = p.words.split(' ')
            p to chats.count { c -> c.title.lowercase().split(Regex("[^\\p{L}\\d]+")).any { it in keys } }
        }.filter { it.second >= 2 }.maxByOrNull { it.second }
        if (alike != null) add(PromptIdea(alike.first, alike.first.title, "You've saved ${alike.second} chats like this"))
        chats.flatMap { ChatGist.topicsIn(it.notes) }.groupingBy { it }.eachCount().entries
            .filter { (tag, n) -> n >= 2 && mine.none { tag in "${it.title} ${it.text}".lowercase() } }.maxByOrNull { it.value }?.let { (tag, n) ->
                val made = PromptTemplate(
                    id = "", title = "My $tag questions",
                    text = "I have a question about $tag: {My question}\n\nWhat I know already: {What I know?}\n\nAnswer in plain words, the useful part first. If it depends on something I haven't said, ask me.",
                )
                add(PromptIdea(made, "Make a $tag prompt", "You've saved $n chats about it", isNew = true))
            }
    }
}
