package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import kotlin.math.abs

/** A line of text found in a picture, with where it is in pixels. [firstRight] is where its first character ends. */
data class SeenLine(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val firstRight: Int = left,
) {
    val height: Int get() = bottom - top
}

/** The brightness (0 to 255) of each pixel of the picture a [SeenLine] came from. */
interface GrayPicture {
    val width: Int
    val height: Int
    fun at(x: Int, y: Int): Int
}

/** What a payment screenshot or message says. Anything that couldn't be made out is left empty. */
data class Receipt(
    val amountMinor: Long? = null,
    /** The other way the amount could be read, when its first character wasn't clear. */
    val otherAmountMinor: Long? = null,
    val income: Boolean = false,
    val failed: Boolean = false,
    /** Who was paid, or who paid you. */
    val person: String = "",
    /** The note typed while paying. */
    val note: String = "",
    val epochDay: Long? = null,
) {
    val description: String get() = listOf(note, person).filter { it.isNotBlank() }.joinToString(", ")
}

/** Finds the amount, the person and the day in a payment screenshot from GPay, PhonePe, Paytm and the like. */
object ReceiptReader {
    /** A number on its own, after up to three marks: "₹450", "Rs. 1,250.00", or "Z450" when ₹ was misread. */
    private val ALONE = Regex("""^\D{0,4}?((?:\d{1,3}(?:,\d{2,3})+|\d{1,7})(?:\.\d{1,2})?)\s*(?:/-)?$""")
    private val MARKED = Regex("""(?:₹|\brs\.?|\binr)\s*((?:\d{1,3}(?:,\d{2,3})+|\d{1,7})(?:\.\d{1,2})?)(?![\d,])""", RegexOption.IGNORE_CASE)
    private val MARK = Regex("""^(?:₹|rs\.?|inr)\s*""", RegexOption.IGNORE_CASE)

    private val TOTAL = Regex("""\b(grand total|bill total|order total|total (paid|amount|bill|payable)|amount paid|you paid|net payable|to pay|total)\b""", RegexOption.IGNORE_CASE)
    private val NOT_TOTAL = Regex("""\b([il]tem total|sub ?total|total (savings?|saved|discount|items?)|saved|savings|discount|cashback|delivery|balance)\b""", RegexOption.IGNORE_CASE)
    private val FAILED = Regex("""^\W*(payment|transaction|transfer|order)?\s*(has |was )?(failed|declined|unsuccessful|cancelled)\W*$""", RegexOption.IGNORE_CASE)
    private val RECEIVED = Regex("""\b(received from|money received|payment received|you received|credited to your|received successfully)\b""", RegexOption.IGNORE_CASE)
    private val DONE = Regex("""^\W*(completed|paid|success|successful|payment|transaction|processing|pending|money sent|pay again)\b""", RegexOption.IGNORE_CASE)
    private val PAYMENT = Regex("""\b(paid|sent|received|debited|credited|payment|transaction|upi|utr)\b""", RegexOption.IGNORE_CASE)

    private val TO = Regex("""^(?:paid to|sent to|payment to|transferred to|to)\b\s*:?\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val FROM = Regex("""^(?:received from|from)\b\s*:?\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val TO_INSIDE = Regex("""\b(?:paid|sent|payment)\b.*?\bto\s+([\p{L}][\p{L}\p{M} .&'-]{1,40}?)(?=\s+(?:on|via|using|from|with|at|for)\b|[,.!\n]|$)""", RegexOption.IGNORE_CASE)
    private val FROM_INSIDE = Regex("""\breceived\b.*?\bfrom\s+([\p{L}][\p{L}\p{M} .&'-]{1,40}?)(?=\s+(?:on|via|using|with|at|for|in)\b|[,.!\n]|$)""", RegexOption.IGNORE_CASE)

    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private const val MONTH = """(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*"""
    private val DAY_MONTH = Regex("""\b(\d{1,2})(?:st|nd|rd|th)?\s*[- ]?\s*$MONTH\.?,?\s*[-']?\s*(\d{4}|\d{2}(?![\d:]))?""", RegexOption.IGNORE_CASE)
    private val MONTH_DAY = Regex("""\b$MONTH\.?\s+(\d{1,2})(?:st|nd|rd|th)?\b(?!:),?\s*(\d{4})?""", RegexOption.IGNORE_CASE)
    private val SLASHES = Regex("""\b(\d{1,2})[/-](\d{1,2})[/-](\d{4}|\d{2})\b""")

    /** Reads a screenshot. [picture] settles whether an amount's first character is a digit or the ₹ sign. */
    fun read(found: List<SeenLine>, today: Long, picture: GrayPicture? = null): Receipt {
        val height = picture?.height ?: found.maxOfOrNull { it.bottom } ?: 0
        // The phone's own clock and battery aren't part of the receipt.
        val lines = found.filter { it.text.isNotBlank() && it.bottom > height * 0.04 }.sortedWith(compareBy({ it.top }, { it.left }))
        if (lines.isEmpty()) return Receipt()
        val people = people(lines)
        val amount = amountIn(lines, picture)
        return Receipt(
            amountMinor = amount?.first,
            otherAmountMinor = amount?.second,
            income = people.second,
            failed = lines.any { FAILED.matches(it.text.trim()) },
            person = people.first,
            note = noteUnder(amount?.third, lines),
            epochDay = dayIn(lines.joinToString("\n") { it.text }, today),
        )
    }

    /** Reads a shared message, or null when it isn't about a payment. */
    fun readText(text: String, today: Long): Receipt? {
        if ("://" in text || !PAYMENT.containsMatchIn(text)) return null
        val amount = MARKED.find(text)?.let { minorOf(it.groupValues[1]) } ?: return null
        val received = FROM_INSIDE.find(text) ?: RECEIVED.find(text)
        val person = (if (received != null) FROM_INSIDE.find(text) else TO_INSIDE.find(text))?.groupValues?.get(1).orEmpty()
        return Receipt(amount, income = received != null, person = tidyName(person), epochDay = dayIn(text, today))
    }

    // Amount

    private class Candidate(val line: SeenLine, val minor: Long, val other: Long?, val marked: Boolean)

    private fun amountIn(lines: List<SeenLine>, picture: GrayPicture?): Triple<Long, Long?, SeenLine>? {
        val usual = lines.map { it.height }.sorted()[lines.size / 2]
        val found = lines.mapNotNull { candidate(it, picture) }
        if (found.isEmpty()) return null

        // A bill lists many prices; the one beside "Total" is what was paid.
        val total = found.filter { c -> labelOf(c, lines).let { TOTAL.containsMatchIn(it) && !NOT_TOTAL.containsMatchIn(it) } }.maxByOrNull { it.line.top }
        val best = total
            ?: found.filter { c -> !NOT_TOTAL.containsMatchIn(labelOf(c, lines)) && (c.marked || c.line.height >= usual * 1.3) }
                .maxByOrNull { it.line.height + (if (it.marked) usual / 2 else 0) }
            ?: return null
        // The same amount is often there twice. One clear copy settles the other.
        val sure = best.other == null || found.any { it !== best && it.other == null && it.minor == best.minor }
        return Triple(best.minor, if (sure) null else best.other, best.line)
    }

    private fun candidate(line: SeenLine, picture: GrayPicture?): Candidate? {
        val text = line.text.trim()
        val alone = ALONE.find(text)
        if (alone == null) {
            val inside = MARKED.find(text) ?: return null
            return minorOf(inside.groupValues[1])?.let { Candidate(line, it, null, marked = true) }
        }
        val digits = alone.groupValues[1]
        val before = text.substring(0, text.indexOf(digits, alone.range.first))
        if (before.isNotEmpty() && (before.any { it.isLetter() } && before.trim().length > 3)) return null
        if (before.trim() in setOf("-", "x", "X", ":")) return null
        if (digits.length > 7 && ',' !in digits && '.' !in digits) return null
        if (before.isNotEmpty()) return minorOf(digits)?.let { Candidate(line, it, null, marked = true) }

        // No mark was read before the number, so its first digit may be a misread ₹.
        val whole = minorOf(digits) ?: return null
        val rest = digits.drop(1).takeIf { it.isNotEmpty() && it[0] in '1'..'9' }?.let(::minorOf)
        return when (picture?.let { RupeeSign.look(it, line, digits.count(Char::isDigit)) } ?: RupeeSign.Seen.NO) {
            RupeeSign.Seen.NO -> Candidate(line, whole, null, marked = false)
            RupeeSign.Seen.BEFORE_THE_NUMBER -> Candidate(line, whole, null, marked = true)
            RupeeSign.Seen.READ_AS_A_DIGIT -> if (rest == null) Candidate(line, whole, null, marked = true) else Candidate(line, rest, null, marked = true)
            RupeeSign.Seen.UNCLEAR -> if (rest == null) Candidate(line, whole, null, marked = true) else Candidate(line, rest, whole, marked = true)
        }
    }

    /** What's written to the left of an amount on the same row, along with the amount's own line. */
    private fun labelOf(c: Candidate, lines: List<SeenLine>): String {
        val middle = (c.line.top + c.line.bottom) / 2
        return lines.filter { it === c.line || (it.right <= c.line.left && middle in it.top..it.bottom) }.joinToString(" ") { it.text }
    }

    internal fun minorOf(number: String): Long? {
        val parts = number.replace(",", "").split('.')
        val rupees = parts[0].toLongOrNull() ?: return null
        val paise = parts.getOrNull(1)?.padEnd(2, '0')?.toLongOrNull() ?: 0L
        return (rupees * 100 + paise).takeIf { it in 1..100_000_000_00L }
    }

    // Who and what for

    /** The name, and whether the money came in. A receipt names both sides, so the one nearer the top counts. */
    private fun people(lines: List<SeenLine>): Pair<String, Boolean> {
        val whole = lines.joinToString("\n") { it.text }
        lines.forEachIndexed { i, line ->
            val text = line.text.trim()
            val income = FROM.matches(text)
            val rest = (TO.matchEntire(text) ?: FROM.matchEntire(text))?.groupValues?.get(1) ?: return@forEachIndexed
            val name = if (rest.isNotBlank()) rest else {
                // "Paid to", with the name on the next line.
                lines.drop(i + 1).filter { it.top >= line.bottom - line.height / 2 && it.left < line.right + line.height * 5 }
                    .firstOrNull { looksLikeName(it.text) }?.text.orEmpty()
            }
            if (looksLikeName(name)) return tidyName(name) to income
        }
        FROM_INSIDE.find(whole)?.let { return tidyName(it.groupValues[1]) to true }
        TO_INSIDE.find(whole)?.let { return tidyName(it.groupValues[1]) to false }
        return "" to RECEIVED.containsMatchIn(whole)
    }

    private fun looksLikeName(text: String): Boolean {
        val t = text.trim()
        return t.count { it.isLetter() } >= 2 && '@' !in t && ALONE.find(t) == null && t.length <= 60 &&
            !Regex("""\b(upi|bank account|your|utr|transaction|account|a/c)\b""", RegexOption.IGNORE_CASE).containsMatchIn(t)
    }

    /** "RAVI KUMAR (HDFC Bank)" becomes "Ravi Kumar". */
    private fun tidyName(raw: String): String {
        val name = raw.substringBefore('(').replace(Regex("""\s+"""), " ").trim(' ', '.', ',', ':', '-', '•')
        val shouted = name.length > 4 && name.none { it.isLowerCase() }
        if (shouted) return name.split(' ').joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }.take(60)
        // A capital I looks just like a small l: "Meera lyer" is Meera Iyer.
        val capitals = name.firstOrNull()?.isUpperCase() == true
        return name.split(' ').joinToString(" ") { w -> if (capitals && w.length >= 4 && w[0] == 'l') "I" + w.drop(1) else w }.take(60)
    }

    /** GPay puts the note between the amount and "Completed". */
    private fun noteUnder(amount: SeenLine?, lines: List<SeenLine>): String {
        amount ?: return ""
        val done = lines.firstOrNull { it.top >= amount.bottom && DONE.containsMatchIn(it.text) } ?: return ""
        if (!Regex("""completed|processing|pending""", RegexOption.IGNORE_CASE).containsMatchIn(done.text)) return ""
        return lines.filter { it.top >= amount.bottom && it.bottom <= done.top }
            .map { it.text.trim() }
            .singleOrNull { t -> t.count { it.isLetter() } >= 3 && !DONE.containsMatchIn(t) && !t.startsWith("Rupees", ignoreCase = true) && '@' !in t }
            .orEmpty().take(80)
    }

    // When

    internal fun dayIn(text: String, today: Long): Long? {
        val now = LocalDate.fromEpochDays(today.toInt())
        fun day(d: String, month: Int, y: String): Long? {
            val year = y.toIntOrNull()?.let { if (it < 100) 2000 + it else it }
            fun at(year: Int) = runCatching { LocalDate(year, month, d.toInt()).toEpochDays().toLong() }.getOrNull()
            // Without a year it's the last time that day came round.
            return if (year != null) at(year) else at(now.year)?.takeIf { it <= today } ?: at(now.year - 1)
        }
        val days = DAY_MONTH.findAll(text).map { m -> day(m.groupValues[1], monthOf(m.groupValues[2]), m.groupValues[3]) } +
            MONTH_DAY.findAll(text).map { m -> day(m.groupValues[2], monthOf(m.groupValues[1]), m.groupValues[3]) } +
            SLASHES.findAll(text).map { m -> m.groupValues[2].toInt().let { if (it in 1..12) day(m.groupValues[1], it, m.groupValues[3]) else null } }
        return days.filterNotNull().firstOrNull { it in (today - 366)..today }
    }

    private fun monthOf(name: String): Int = MONTHS.indexOf(name.lowercase().take(3)) + 1
}

/**
 * Tells ₹ from a digit by its shape. The text reader doesn't know ₹ and turns "₹450" into "7450" more often
 * than not. ₹ has two bars across its top half; no digit does.
 */
internal object RupeeSign {
    enum class Seen { NO, BEFORE_THE_NUMBER, READ_AS_A_DIGIT, UNCLEAR }

    /** [digits] is how many digits were read in [line], which has nothing but a number in it. */
    fun look(picture: GrayPicture, line: SeenLine, digits: Int): Seen {
        val marks = marksIn(picture, line)
        val first = marks.firstOrNull() ?: return Seen.NO
        if (!isRupee(first)) return Seen.NO
        // Commas and points are short, so what's left is ₹ and the digits.
        val tall = marks.count { it.rows.size >= first.rows.size * 0.6 }
        val covers = line.firstRight <= first.right + (first.right - first.left) * 0.35
        return when {
            tall == digits + 1 -> Seen.BEFORE_THE_NUMBER
            tall == digits && covers -> Seen.READ_AS_A_DIGIT
            // Two digits touch and count as one, so the count can't settle it.
            covers -> Seen.UNCLEAR
            else -> Seen.BEFORE_THE_NUMBER
        }
    }

    class Mark(val left: Int, val right: Int, val rows: List<BooleanArray>)

    /** Everything drawn in the line, left to right, split where there's a gap. */
    fun marksIn(picture: GrayPicture, line: SeenLine): List<Mark> {
        val pad = maxOf(2, line.height / 8)
        val left = maxOf(0, line.left - pad)
        val right = minOf(picture.width, line.right + pad)
        val top = maxOf(0, line.top)
        val bottom = minOf(picture.height, line.bottom)
        if (right - left < 5 || bottom - top < 10) return emptyList()
        val shades = List(bottom - top) { y -> IntArray(right - left) { x -> picture.at(left + x, top + y) } }
        val sorted = shades.flatMap { it.asIterable() }.sorted()
        val paper = sorted[sorted.size / 2]
        val contrast = maxOf(abs(sorted.first() - paper), abs(sorted.last() - paper))
        if (contrast < 40) return emptyList()
        val ink = shades.map { row -> BooleanArray(row.size) { abs(row[it] - paper) > contrast * 0.45 } }

        val marks = mutableListOf<Mark>()
        var start = -1
        for (x in 0..(right - left)) {
            val inked = x < right - left && ink.any { it[x] }
            if (inked && start < 0) start = x
            if (!inked && start >= 0) {
                val rows = ink.map { it.copyOfRange(start, x) }.dropWhile { row -> row.none { it } }.dropLastWhile { row -> row.none { it } }
                marks += Mark(left + start, left + x, rows)
                start = -1
            }
        }
        return marks
    }

    fun isRupee(mark: Mark): Boolean {
        val height = mark.rows.size
        val width = mark.right - mark.left
        if (height < 10 || width < 5 || width > height * 1.1) return false
        val top = mark.rows.take(height / 2)
        val columns = (width * 0.12).toInt()..(width * 0.42).toInt()
        val crossed = columns.count { x -> strokes(top) { it[x] } >= 2 }
        val bars = strokes(top) { row -> row.count { it } >= width * 0.7 }
        return crossed >= columns.count() * 0.7 && bars >= 2
    }

    private fun strokes(rows: List<BooleanArray>, inked: (BooleanArray) -> Boolean): Int {
        var count = 0
        var before = false
        for (row in rows) {
            val now = inked(row)
            if (now && !before) count++
            before = now
        }
        return count
    }
}
