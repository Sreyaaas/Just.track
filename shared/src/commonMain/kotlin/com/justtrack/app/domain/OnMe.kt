package com.justtrack.app.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Whose move it is: something you said you'd do, or something someone said they'd do for you. */
@Serializable
enum class OnMeWay { ON_ME, ON_THEM }

/** How often a promise comes round again. */
@Serializable
enum class OnMeEvery(val label: String) { DAY("Every day"), WEEK("Every week"), MONTH("Every month"), YEAR("Every year") }

@Serializable
data class OnMeStep(val text: String, val done: Boolean = false)

/** Open: still to do. Waiting: you did your part and are waiting to hear back. Done: closed. */
@Serializable
enum class OnMeState { OPEN, WAITING, DONE }

/**
 * One promise: "Vishal asked me to fill the form and send it on the portal, by tomorrow".
 * Days are epoch days and times minutes after midnight, in the phone's own time zone.
 */
@Serializable
data class OnMeItem(
    val id: Long,
    val what: String,
    /** Who asked, or who said they'd do it. Empty when it's just for you. */
    val who: String = "",
    val way: OnMeWay = OnMeWay.ON_ME,
    val dueDay: Long? = null,
    val dueMinute: Int? = null,
    /** How to do it: the portal, the form. */
    val link: String = "",
    val note: String = "",
    val state: OnMeState = OnMeState.OPEN,
    val createdAtMillis: Long,
    val doneAtMillis: Long? = null,
    /** Waiting, or on them: the day to ask whether it happened. */
    val followUpDay: Long? = null,
    /** "Tonight" or "Tomorrow" from a reminder: the next reminder comes then. */
    val snoozedUntilMillis: Long? = null,
    /** When the last reminder was shown; each is shown once. */
    val nudgedAtMillis: Long? = null,
    val every: OnMeEvery? = null,
    /** The day of the month it belongs on, kept so one for the 31st comes back to the 31st after February. */
    val monthDay: Int? = null,
    val steps: List<OnMeStep> = emptyList(),
)

/** What a typed or shared line says, before it's saved. */
data class OnMeDraft(
    val what: String,
    val who: String = "",
    val way: OnMeWay = OnMeWay.ON_ME,
    val dueDay: Long? = null,
    val dueMinute: Int? = null,
    val link: String = "",
    val every: OnMeEvery? = null,
)

object OnMe {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val listSerializer = ListSerializer(OnMeItem.serializer())

    fun encode(items: List<OnMeItem>): String = json.encodeToString(listSerializer, items)
    /** Null when it can't be read, so an unreadable file is never taken for an empty one. */
    fun decodeOrNull(text: String): List<OnMeItem>? = runCatching { json.decodeFromString(listSerializer, text) }.getOrNull()
    fun decode(text: String): List<OnMeItem> = decodeOrNull(text).orEmpty()

    /** Days after one is overdue that it still gets a morning reminder. */
    private val OVERDUE_MORNINGS = listOf(1L, 3L)
    const val MORNING = 9 * 60
    const val EVENING = 18 * 60
    const val NIGHT_BEFORE = 21 * 60
    const val TONIGHT = 20 * 60
    const val FOLLOW_UP_DAYS = 3L

    /**
     * When the next reminder for [item] is due, or null for none. Reminders come as a sequence: the night
     * before, the morning of, an hour before a set time (or the evening when there's none), then a couple of
     * mornings once it's late. A snooze replaces the sequence until it has fired. [at] turns a day and minute
     * into a moment on this phone's clock. A moment already past and not yet shown means "now".
     */
    fun nextNudge(item: OnMeItem, at: (day: Long, minute: Int) -> Long): Long? {
        val since = item.nudgedAtMillis ?: item.createdAtMillis
        item.snoozedUntilMillis?.takeIf { it > since }?.let { return it }
        val moments = when {
            item.state == OnMeState.DONE -> emptyList()
            item.state == OnMeState.WAITING || item.way == OnMeWay.ON_THEM ->
                listOfNotNull((item.followUpDay ?: item.dueDay)?.let { at(it, 10 * 60) })
            item.dueDay == null -> {
                // No day given: one quiet check the next morning, so it isn't forgotten.
                val createdDay = dayOf(item.createdAtMillis, at)
                listOf(at(createdDay + 1, MORNING))
            }
            else -> {
                val day = item.dueDay
                val minute = item.dueMinute
                buildList {
                    add(at(day - 1, NIGHT_BEFORE))
                    if (minute == null || minute > MORNING + 60) add(at(day, MORNING))
                    add(if (minute != null) at(day, (minute - 60).coerceAtLeast(0)) else at(day, EVENING))
                    OVERDUE_MORNINGS.forEach { add(at(day + it, MORNING)) }
                }
            }
        }
        // Only what's after the last one shown, and never a pile of missed ones: the latest missed one, once.
        val ahead = moments.filter { it > since }.sorted()
        return ahead.firstOrNull()
    }

    /** The day a moment falls on, found with [at] (day 0 starts at at(0, 0)). */
    private fun dayOf(millis: Long, at: (Long, Int) -> Long): Long {
        var day = (millis - at(0, 0)).floorDiv(86_400_000L)
        // Daylight saving can shift a day's start by an hour; settle on the day that holds it.
        while (at(day + 1, 0) <= millis) day++
        while (at(day, 0) > millis) day--
        return day
    }

    /** The one after [item], for one that repeats: the next of its days after [today], with its steps unticked. */
    fun nextTime(item: OnMeItem, today: Long, id: Long, nowMillis: Long): OnMeItem? {
        val every = item.every ?: return null
        val from = item.dueDay ?: today
        val (_, _, dom) = dateOf(from)
        val anchor = item.monthDay ?: dom
        var day = from
        var n = 0
        while (day <= today || n == 0) {
            n++
            day = when (every) {
                OnMeEvery.DAY -> maxOf(from + 1, today + 1)
                OnMeEvery.WEEK -> from + 7L * n
                OnMeEvery.MONTH, OnMeEvery.YEAR -> {
                    val (y, m, _) = dateOf(from)
                    val months = y * 12 + (m - 1) + n * (if (every == OnMeEvery.YEAR) 12 else 1)
                    monthDay(months / 12, months % 12 + 1, anchor)
                }
            }
        }
        return item.copy(
            id = id, dueDay = day, monthDay = if (every == OnMeEvery.MONTH || every == OnMeEvery.YEAR) anchor else null, steps = item.steps.map { it.copy(done = false) },
            state = OnMeState.OPEN, createdAtMillis = nowMillis, doneAtMillis = null, snoozedUntilMillis = null, nudgedAtMillis = null,
            followUpDay = item.followUpDay?.let { day },
        )
    }

    /** The [dom] of a month, or its last day when it's shorter. */
    private fun monthDay(year: Int, month: Int, dom: Int): Long {
        val first = epochDay(year, month, 1)
        val after = if (month == 12) epochDay(year + 1, 1, 1) else epochDay(year, month + 1, 1)
        return first + minOf(dom.toLong(), after - first) - 1
    }

    fun everyLabel(item: OnMeItem): String? = item.every?.label?.lowercase()

    /** The day it's shown on in the week: late ones are today's. Null when it has none. */
    fun shownDay(item: OnMeItem, today: Long): Long? {
        val theirs = item.way == OnMeWay.ON_THEM || item.state == OnMeState.WAITING
        return (if (theirs) item.followUpDay ?: item.dueDay else item.dueDay)?.coerceAtLeast(today)
    }

    /** Of your last 20 finished promises that had a day, how many were done by it. */
    fun kept(done: List<OnMeItem>, dayOf: (Long) -> Long): Pair<Int, Int> {
        val last = done.filter { it.way == OnMeWay.ON_ME && it.state == OnMeState.DONE && it.dueDay != null && it.doneAtMillis != null }.sortedByDescending { it.doneAtMillis }.take(20)
        return last.count { dayOf(it.doneAtMillis!!) <= it.dueDay!! } to last.size
    }

    fun moreTimeMessage(item: OnMeItem): String {
        val what = item.what.trim().replaceFirstChar { it.lowercase() }.trimEnd('.', '!')
        return "Hi ${item.who.trim().substringBefore(' ')}, I haven't been able to $what yet. Is it okay if I do it by tomorrow?"
    }

    /** Due today or earlier, still to do by you. */
    fun isDueBy(item: OnMeItem, today: Long): Boolean =
        item.state == OnMeState.OPEN && item.way == OnMeWay.ON_ME && item.dueDay != null && item.dueDay <= today

    /** The message to tell them it's done. */
    fun doneMessage(item: OnMeItem): String {
        val what = item.what.trim().replaceFirstChar { it.lowercase() }.trimEnd('.', '!')
        return "Done ✅ $what"
    }

    /** What to send someone about something that's on them. */
    fun askMessage(item: OnMeItem): String {
        val hi = if (item.who.isBlank()) "Hi" else "Hi ${item.who.trim().substringBefore(' ')}"
        val what = item.what.trim().replaceFirstChar { it.lowercase() }.trimEnd('.', '!')
        return if (item.way == OnMeWay.ON_THEM) "$hi, did you get a chance to $what?" else "$hi, any news on this? \"${item.what.trim()}\""
    }

    /** "Did Ravi send the photos?" for something on them. */
    fun followUpQuestion(item: OnMeItem): String = when {
        item.way == OnMeWay.ON_THEM && item.who.isNotBlank() -> "Did ${item.who} ${item.what.replaceFirstChar { it.lowercase() }}?"
        item.who.isNotBlank() -> "Heard back from ${item.who}?"
        else -> "Heard back?"
    }

    // ---- Reading a line ----

    private val URL = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)
    private val ASKED = Regex(
        """^\s*([A-Za-z][A-Za-z.]*)\s+(?:told|asked|wants|needs|reminded|said|has asked)\s+me\s+(?:to\s+)?""",
        RegexOption.IGNORE_CASE,
    )
    private val THEY_WILL = Regex(
        """^\s*([A-Za-z][A-Za-z.]*)\s+(?:said|says|promised)\s+(?:that\s+)?(?:he|she|they)\s*(?:'ll|’ll|'d|’d|\s+will|\s+would|\s+is going to|\s+are going to)\s+""",
        RegexOption.IGNORE_CASE,
    )
    private val WAITING_ON = Regex("""^\s*(?:waiting\s+(?:on|for))\s+([A-Za-z][A-Za-z.]*)\s+(?:to\s+)?""", RegexOption.IGNORE_CASE)
    private val FOR_SOMEONE = Regex("""\bfor\s+([A-Z][a-z]+)\b""")

    private val WEEKDAYS = listOf(
        listOf("monday", "mon"), listOf("tuesday", "tue", "tues"), listOf("wednesday", "wed"), listOf("thursday", "thu", "thurs"),
        listOf("friday", "fri"), listOf("saturday", "sat"), listOf("sunday", "sun"),
    )
    private val EVERY = Regex("""\b(?:every|each)\s+(day|week|month|year|${WEEKDAYS.flatten().sortedByDescending { it.length }.joinToString("|")})\b""", RegexOption.IGNORE_CASE)
    private val ON_THE = Regex("""\s(?:on\s|by\s)?(?:the\s)?(\d{1,2})(?:st|nd|rd|th)\b""", RegexOption.IGNORE_CASE)
    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    /**
     * Reads "Vishal told me to fill the form and send it on the portal by tomorrow 5pm" into who, what, when
     * and a link. [people] are names the app already knows (friends from trips and Settle up); a word that is
     * one of them is taken as who, even in a lowercase "vishal form portal tmrw".
     */
    fun read(text: String, today: Long, people: List<String> = emptyList()): OnMeDraft {
        var rest = text.replace('\n', ' ').trim()
        val link = URL.find(rest)?.value?.trimEnd('.', ',', ')') ?: ""
        if (link.isNotEmpty()) rest = rest.replace(link, " ")

        var every: OnMeEvery? = null
        EVERY.find(rest)?.let { m ->
            val said = m.groupValues[1].lowercase()
            every = when {
                said.startsWith("day") -> OnMeEvery.DAY
                said.startsWith("month") -> OnMeEvery.MONTH
                said.startsWith("year") -> OnMeEvery.YEAR
                else -> OnMeEvery.WEEK
            }
            // "every friday" still says which day; "every month on the 1st" says it after.
            rest = rest.replaceRange(m.range, if (WEEKDAYS.any { said in it }) " $said " else " ")
        }
        var who = ""
        var way = OnMeWay.ON_ME
        THEY_WILL.find(rest)?.let { m -> who = m.groupValues[1]; way = OnMeWay.ON_THEM; rest = rest.removeRange(m.range) }
            ?: WAITING_ON.find(rest)?.let { m -> who = m.groupValues[1]; way = OnMeWay.ON_THEM; rest = rest.removeRange(m.range) }
            ?: ASKED.find(rest)?.let { m -> who = m.groupValues[1]; rest = rest.removeRange(m.range) }
        if (who.isEmpty()) {
            val known = people.filter { it.isNotBlank() }.sortedByDescending { it.length }
            for (name in known) {
                val first = name.trim().split(' ').first()
                val m = Regex("""\b${Regex.escape(first)}\b""", RegexOption.IGNORE_CASE).find(rest) ?: continue
                who = name.trim()
                // "for vishal", "vishal's form": keep the sense, drop the name from the task only when it leads.
                if (m.range.first == 0) rest = rest.removeRange(m.range)
                break
            }
        }
        if (who.isEmpty()) FOR_SOMEONE.find(rest)?.let { who = it.groupValues[1] }

        var onThe: Long? = null
        if (every == OnMeEvery.MONTH) ON_THE.find(rest)?.let { m ->
            val dom = m.groupValues[1].toInt()
            if (dom in 1..31) {
                val (y, mo, _) = dateOf(today)
                onThe = monthDay(y, mo, dom).takeIf { it >= today } ?: if (mo == 12) monthDay(y + 1, 1, dom) else monthDay(y, mo + 1, dom)
                rest = rest.removeRange(m.range)
            }
        }
        val (said, minute, left) = readWhen(rest, today)
        val day = onThe ?: said ?: today.takeIf { every != null }
        val what = tidy(left)
        return OnMeDraft(
            what = what.ifEmpty { tidy(text.replace(link, " ")).ifEmpty { text.trim() } },
            who = who.replaceFirstChar { it.uppercase() },
            way = way,
            dueDay = day,
            dueMinute = minute,
            link = link,
            every = every,
        )
    }

    private data class When(val day: Long?, val minute: Int?, val rest: String)

    private fun readWhen(input: String, today: Long): When {
        var rest = " $input "
        var day: Long? = null
        var minute: Int? = null
        fun take(regex: Regex, use: (MatchResult) -> Unit) {
            val m = regex.find(rest) ?: return
            use(m)
            rest = rest.removeRange(m.range).let { " $it " }
        }
        val by = """(?:\s(?:by|on|before|till|until|this|coming))?"""
        take(Regex("""$by\s(?:day after tomorrow|day after tmrw|day after)\b""", RegexOption.IGNORE_CASE)) { day = today + 2 }
        if (day == null) take(Regex("""$by\s(?:tomorrow|tmrw|tmr|tmw|tom|2mrw|2moro)\b""", RegexOption.IGNORE_CASE)) { day = today + 1 }
        if (day == null) take(Regex("""$by\s(?:today|tdy|eod|end of day)\b""", RegexOption.IGNORE_CASE)) { m ->
            day = today
            if (m.value.contains("eod", true) || m.value.contains("end of day", true)) minute = EVENING
        }
        if (day == null) take(Regex("""$by\s(?:tonight|tonite)\b""", RegexOption.IGNORE_CASE)) { day = today; minute = TONIGHT }
        if (day == null) take(Regex("""\sin\s(\d{1,2})\s+days?\b""", RegexOption.IGNORE_CASE)) { day = today + it.groupValues[1].toLong() }
        if (day == null) take(Regex("""\s(?:in\s)?(?:a|one)\sweek\b|\snext\sweek\b""", RegexOption.IGNORE_CASE)) { m ->
            day = if (m.value.contains("next", true)) nextWeekday(today, 0, sameDayCounts = false).let { if (it - today < 3) it + 7 else it } else today + 7
        }
        if (day == null) take(Regex("""$by\s(?:the\s)?weekend\b""", RegexOption.IGNORE_CASE)) { day = nextWeekday(today, 5, sameDayCounts = true) }
        if (day == null) {
            val names = WEEKDAYS.flatten().sortedByDescending { it.length }.joinToString("|")
            take(Regex("""$by(\snext)?\s($names)\b""", RegexOption.IGNORE_CASE)) { m ->
                val index = WEEKDAYS.indexOfFirst { m.groupValues[2].lowercase() in it }
                var d = nextWeekday(today, index, sameDayCounts = false)
                if (m.groupValues[1].isNotBlank() && d - today < 7 && d - today <= 3) d += 7
                day = d
            }
        }
        if (day == null) {
            val months = MONTHS.joinToString("|")
            take(Regex("""$by\s(\d{1,2})(?:st|nd|rd|th)?\s(?:of\s)?($months)[a-z]*\b|$by\s($months)[a-z]*\s(\d{1,2})(?:st|nd|rd|th)?\b""", RegexOption.IGNORE_CASE)) { m ->
                val g = m.groupValues
                val dom = (g[1].ifEmpty { g[4] }).toInt()
                val month = MONTHS.indexOf((g[2].ifEmpty { g[3] }).lowercase().take(3)) + 1
                day = dayFor(today, month, dom)
            }
        }
        if (day == null) {
            take(Regex("""$by\s(\d{1,2})[/.-](\d{1,2})\b""")) { m ->
                val dom = m.groupValues[1].toInt()
                val month = m.groupValues[2].toInt()
                if (month in 1..12 && dom in 1..31) day = dayFor(today, month, dom)
            }
        }
        // A time: "5pm", "at 5:30 pm", "17:00", "by noon", "morning".
        take(Regex("""\s(?:at|by|before|around)?\s?(\d{1,2})(?::|\.)?(\d{2})?\s?(am|pm)\b""", RegexOption.IGNORE_CASE)) { m ->
            var h = m.groupValues[1].toInt() % 12
            if (m.groupValues[3].equals("pm", true)) h += 12
            minute = h * 60 + (m.groupValues[2].toIntOrNull() ?: 0)
        }
        if (minute == null) take(Regex("""\s(?:at|by|before|around)\s(\d{1,2}):(\d{2})\b""", RegexOption.IGNORE_CASE)) { m ->
            val h = m.groupValues[1].toInt()
            if (h < 24) minute = h * 60 + m.groupValues[2].toInt()
        }
        if (minute == null) take(Regex("""\s(?:by\s|at\s|before\s)?(?:noon|midday)\b""", RegexOption.IGNORE_CASE)) { minute = 12 * 60 }
        if (minute == null) take(Regex("""\s(?:in\sthe\s)?morning\b""", RegexOption.IGNORE_CASE)) { minute = 10 * 60 }
        if (minute == null) take(Regex("""\s(?:in\sthe\s)?evening\b""", RegexOption.IGNORE_CASE)) { minute = EVENING }
        // A time with no day: today if it's still ahead is for the app to decide; here it means today.
        if (day == null && minute != null) day = today
        return When(day, minute, rest)
    }

    /** The next [weekday] (0 Monday … 6 Sunday) from [today]; today itself only when [sameDayCounts]. */
    fun nextWeekday(today: Long, weekday: Int, sameDayCounts: Boolean): Long {
        val now = weekdayOf(today)
        var ahead = ((weekday - now) % 7 + 7) % 7
        if (ahead == 0 && !sameDayCounts) ahead = 7
        return today + ahead
    }

    /** 0 Monday … 6 Sunday. Day 0 (1 Jan 1970) was a Thursday. */
    fun weekdayOf(day: Long): Int = (((day + 3) % 7 + 7) % 7).toInt()

    /** The next [month]/[dom] on or after [today]. */
    private fun dayFor(today: Long, month: Int, dom: Int): Long {
        val year = yearOf(today)
        val thisYear = epochDay(year, month, dom)
        return if (thisYear >= today) thisYear else epochDay(year + 1, month, dom)
    }

    /** Days since 1 Jan 1970 for a calendar date (proleptic Gregorian). */
    fun epochDay(year: Int, month: Int, dom: Int): Long {
        val y = if (month <= 2) year - 1 else year
        val era = y.floorDiv(400)
        val yoe = y - era * 400
        val mp = (month + 9) % 12
        val doy = (153 * mp + 2) / 5 + dom - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097L + doe - 719468L
    }

    private fun yearOf(day: Long): Int = dateOf(day).first

    /** Year, month and day of the month. */
    private fun dateOf(day: Long): Triple<Int, Int, Int> {
        val z = day + 719468
        val era = z.floorDiv(146097L)
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val month = if (mp < 10) mp + 3 else mp - 9
        return Triple((yoe + era * 400 + if (month <= 2) 1 else 0).toInt(), month.toInt(), (doy - (153 * mp + 2) / 5 + 1).toInt())
    }

    private val LEADING = Regex("""^(?:to|and|pls|please|plz|i\s+have\s+to|i\s+need\s+to|need\s+to|have\s+to|remember\s+to|gotta)\s+""", RegexOption.IGNORE_CASE)
    private val TRAILING = Regex("""\s+(?:by|on|before|at|till|until|and|to|for)$""", RegexOption.IGNORE_CASE)

    private fun tidy(text: String): String {
        var s = text.replace(Regex("""\s+"""), " ").trim().trim(',', ';', ':', '-', '.', ' ')
        repeat(3) { s = s.replace(LEADING, "").replace(TRAILING, "").trim().trim(',', ';', ':', '-', ' ') }
        return s.replaceFirstChar { it.uppercase() }
    }
}
