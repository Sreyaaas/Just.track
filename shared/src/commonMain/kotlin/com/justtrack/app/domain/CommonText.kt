package com.justtrack.app.domain

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.YearMonth
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number

/**
 * Exact decimal numbers as an unscaled Long and a scale: 12.50 is (1250, 2). Enough for money,
 * keypad sums and exchange rates, and the same on Android and iPhone.
 */
data class ExactDecimal(val unscaled: Long, val scale: Int) {

    /** Rounds half away from zero to [newScale] places, like BigDecimal's HALF_UP. */
    fun rounded(newScale: Int): ExactDecimal {
        if (newScale >= scale) return ExactDecimal(unscaled * pow10(newScale - scale), newScale)
        val divisor = pow10(scale - newScale)
        val q = unscaled / divisor
        val r = unscaled % divisor
        val bump = if (kotlin.math.abs(r) * 2 >= divisor) (if (unscaled < 0) -1 else 1) else 0
        return ExactDecimal(q + bump, newScale)
    }

    /** BigDecimal.toPlainString(): "1200.50", "-0.05", "7". */
    fun plain(): String {
        if (scale <= 0) return (unscaled * pow10(-scale)).toString()
        val negative = unscaled < 0
        val digits = kotlin.math.abs(unscaled).toString().padStart(scale + 1, '0')
        val whole = digits.dropLast(scale)
        val fraction = digits.takeLast(scale)
        return (if (negative) "-" else "") + whole + "." + fraction
    }

    /** Drops trailing zeros after the point: 12.50 -> 12.5, 100.00 -> 100. */
    fun stripped(): ExactDecimal {
        var u = unscaled
        var s = scale
        while (s > 0 && u % 10 == 0L) {
            u /= 10
            s--
        }
        return ExactDecimal(u, s)
    }

    companion object {
        fun pow10(n: Int): Long {
            var result = 1L
            repeat(n) { result *= 10L }
            return result
        }

        /** Parses plain decimal text such as "1,200.5" (commas ignored) or "-3". Null if it isn't one. */
        fun parse(text: String): ExactDecimal? {
            val t = text.replace(",", "").trim()
            val m = Regex("""^(-?)(\d*)(?:\.(\d*))?$""").matchEntire(t) ?: return null
            val whole = m.groupValues[2]
            val fraction = m.groupValues[3]
            if (whole.isEmpty() && fraction.isEmpty()) return null
            if (whole.length + fraction.length > 17) return null
            val digits = (whole + fraction).ifEmpty { "0" }
            val unscaled = digits.toLongOrNull() ?: return null
            return ExactDecimal(if (m.groupValues[1] == "-") -unscaled else unscaled, fraction.length)
        }

        /**
         * The decimal a Double prints as (the shortest text that reads back as the same Double),
         * which is what BigDecimal.valueOf(double) uses. Null for values in exponent form.
         */
        fun ofDouble(value: Double): ExactDecimal? {
            if (value.isNaN() || value.isInfinite()) return null
            val text = value.toString()
            if (text.contains('E') || text.contains('e')) return null
            return parse(text)
        }

        /** Rounds [value] half up to [places] decimals and prints it, like String.format("%.Nf"). */
        fun formatFixed(value: Double, places: Int): String {
            val exact = ofDouble(value)
            if (exact != null) return exact.rounded(places).plain()
            val factor = pow10(places).toDouble()
            val scaled = kotlin.math.floor(kotlin.math.abs(value) * factor + 0.5).toLong()
            return ExactDecimal(if (value < 0) -scaled else scaled, places).plain()
        }
    }
}

/** Percent-encoding that matches java.net.URLEncoder with UTF-8 (space becomes '+'). */
object UrlEncoding {
    private const val HEX = "0123456789ABCDEF"

    fun formEncode(value: String): String = buildString {
        value.encodeToByteArray().forEach { byte ->
            val b = byte.toInt() and 0xFF
            val c = b.toChar()
            when {
                b < 0x80 && (c.isLetterOrDigit() || c == '.' || c == '-' || c == '*' || c == '_') -> append(c)
                c == ' ' -> append('+')
                else -> {
                    append('%')
                    append(HEX[b shr 4])
                    append(HEX[b and 0x0F])
                }
            }
        }
    }

    /** As above, with spaces as %20, which links and apps read more reliably. */
    fun encode(value: String): String = formEncode(value).replace("+", "%20")
}

/** Host and path of a web link, read the simple way. */
object WebLink {
    fun host(url: String): String? {
        val afterScheme = url.substringAfter("://", missingDelimiterValue = "")
        if (afterScheme.isEmpty()) return null
        val authority = afterScheme.takeWhile { it != '/' && it != '?' && it != '#' }
        val host = authority.substringAfterLast('@').substringBefore(':')
        return host.ifEmpty { null }
    }

    fun path(url: String): String {
        val afterScheme = url.substringAfter("://", missingDelimiterValue = url)
        val slash = afterScheme.indexOf('/')
        if (slash < 0) return ""
        return afterScheme.substring(slash).takeWhile { it != '?' && it != '#' }
    }
}

/** English date text, the same on every phone. */
object DateText {
    private val monthsShort = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val monthsLong = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )
    private val daysShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    private val daysLong = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    fun monthShort(month: Int): String = monthsShort[month - 1]

    fun monthLong(month: Int): String = monthsLong[month - 1]

    fun dayShort(day: DayOfWeek): String = daysShort[day.isoDayNumber - 1]

    fun dayLong(day: DayOfWeek): String = daysLong[day.isoDayNumber - 1]

    /** "5 Jan" */
    fun dayMonth(date: LocalDate): String = "${date.day} ${monthShort(date.month.number)}"

    /** "5 Jan 2026" */
    fun dayMonthYear(date: LocalDate): String = "${dayMonth(date)} ${date.year}"

    /** "Mon, 5 Jan 2026" */
    fun fullDay(date: LocalDate): String = "${dayShort(date.dayOfWeek)}, ${dayMonthYear(date)}"

    /** "Mon 5 Jan" */
    fun weekdayDayMonth(date: LocalDate): String = "${dayShort(date.dayOfWeek)} ${dayMonth(date)}"

    /** "Jan 2026" */
    fun monthYearShort(month: YearMonth): String = "${monthShort(month.month.number)} ${month.year}"

    /** "January 2026" */
    fun monthYear(month: YearMonth): String = "${monthLong(month.month.number)} ${month.year}"

    /** "05-01-2026" */
    fun ddMMyyyy(date: LocalDate): String =
        "${date.day.toString().padStart(2, '0')}-${date.month.number.toString().padStart(2, '0')}-${date.year}"

    /** "2026-01-05" */
    fun iso(date: LocalDate): String = date.toString()

    /** "10:00 AM" */
    fun time12(at: LocalDateTime): String {
        val hour12 = if (at.hour % 12 == 0) 12 else at.hour % 12
        val amPm = if (at.hour < 12) "AM" else "PM"
        return "$hour12:${at.minute.toString().padStart(2, '0')} $amPm"
    }
}
