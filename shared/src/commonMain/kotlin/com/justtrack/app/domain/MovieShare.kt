package com.justtrack.app.domain

/**
 * A cinema booking as BookMyShow, District, PVR, INOX and Cinepolis share it, by SMS, mail or the app's Share
 * button: the film, the cinema, the screen, the seats and their class, the show time and the booking ID. Shares
 * come as prose ("Booking ID WRK4SXH for Fighter (U/A) - Hindi (2D) at PVR: Forum Mall on …") or one thing a
 * line, so each part is looked for on its own. Whatever isn't read stays in the ticket's original text.
 */
object MovieShare {
    data class Movie(
        val film: String = "",
        val cinema: String = "",
        val screen: String = "",
        val seatClass: String = "",
        val seats: List<String> = emptyList(),
        val count: Int = 0,
        val ref: String = "",
        val minute: Int? = null,
        val amountMinor: Long = 0L,
        val language: String = "",
        val link: String = "",
        /** The show's day, when the share or its QR says it. */
        val day: Long? = null,
    )

    private val chains = """PVR|INOX|Cinepolis|Cinépolis|Miraj|Carnival|Mukta A2|Movietime|MovieMax|Rajhans|SPI|Sathyam|AGS|Asian|Allu|Prasads|Gold Cinema|Wave|Fun Cinemas|Big Cinemas|Cinemax|Mirage|Devi|Urvashi|Gopalan|Innovative|Vaibhav|Sri |Santosh|Glitz|Connplex|Maxus|City Pride|E-Square|Ritz|Sangam|Liberty|Ariesplex|Cinepolis"""
    private val chainRx = Regex("""(?i)\b(?:$chains)\b""")
    /** Any cinema, not only the chains: a single screen in a small town, or one abroad. */
    private val venueWords = """cinemas?|cin[eé]ma|cineplex|multiplex|movieplex|talkies|theatres?|theaters?|picture\s+palace|movie\s+hall|kino|odeon"""
    private val venueRx = Regex("""(?i)\b(?:$chains|$venueWords)\b""")
    /** Lines that are clearly not the film's name. */
    private val notTitle = Regex("""(?i)\b(?:booking|booked|confirm|ticket|thank|order|seats?|screen|audi|total|amount|paid|qty|venue|show\s*time|date|time|enjoy|counter|scan|qr|bookmyshow|district|paytm|http|www\.|language|class|row)\b|₹|\bRs\.?|\bINR\b|\d{1,2}[:.]\d{2}""")
    /** District prints the certificate bare, on the line under the film: "UA13+ English  3D". */
    private val bareCertLine = Regex("""^(?:U/?A|U|A|S)(?:\s?\d{1,2}\+)?(?=\s|$)""")
    private val monthNames = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val certRx = Regex("""\s*\((?:U/?A(?:\s?\d+\+)?|U|A|S|UA\s?\d+\+|U/A\s?\d+\+)\)""", RegexOption.IGNORE_CASE)
    private val langs = listOf("Hindi", "English", "Telugu", "Tamil", "Kannada", "Malayalam", "Marathi", "Bengali", "Punjabi", "Gujarati", "Odia")
    private val formats = Regex("""(?i)\b(?:2D|3D|4DX(?:\s?3D)?|IMAX(?:\s?(?:2D|3D))?|ICE|MX4D|Dolby(?:\s?Atmos)?|PXL|P\[?XL]?|ScreenX|Recliner)\b""")

    /** A cinema booking? Its app, a cinema chain, or a film with seats and a screen. */
    fun looks(text: String): Boolean {
        val t = text.lowercase()
        val app = "bookmyshow" in t || "district.in" in t || "district app" in t || "district by zomato" in t || "pvrcinemas" in t || "pvr cinemas" in t || "inox" in t || "cinepolis" in t || "paytm movies" in t
        val cinemaWords = Regex("""(?i)\b(?:audi|screen|seat\(s\)|seats?)\b""").containsMatchIn(text) && (venueRx.containsMatchIn(text) || certRx.containsMatchIn(text) || "movie" in t || "film" in t)
        // Trains, buses and flights say so; a cinema share never has a PNR.
        val travel = Regex("""(?i)\b(?:pnr|boarding|coach|berth|flight|departure|bus operator|check-?in)\b""").containsMatchIn(text)
        return (app || cinemaWords) && !travel
    }

    fun read(text: String, codes: List<String> = emptyList(), today: Long = 0L): Movie? {
        if (!looks(text)) return null
        val flat = text.replace('\u00A0', ' ').replace('·', '|').replace('•', '|')
        val lines = flat.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val ref = Regex("""(?i)\b(?:Booking\s*(?:ID|No\.?|Number|Ref(?:erence)?)|Order\s*ID|Confirmation\s*(?:No\.?|Code))\s*[:#\-]?\s*([A-Z0-9]{5,16})\b""").find(flat)?.groupValues?.get(1).orEmpty()

        val film = listOf(
            Regex("""(?i)\b(?:you(?:'|’)re|you are)\s+all\s+set\s+for\s+(.+?)\s*[!.\n]"""),
            Regex("""(?i)\bMovie(?:\s*Name)?\s*[:\-]\s*([^\n.]+?)(?=\s*(?:\(|\.\s|\n|$| - |,\s*(?:$chains)))"""),
            Regex("""(?i)\btickets?\s+(?:for|to)\s+(.+?)\s+(?:are|is|has been|have been)\s+(?:confirmed|booked)"""),
            Regex("""(?i)\b(?:booked\s+)?(?:tickets?\s+)?for\s+(.+?)(?=\s*\((?:U|A|S)|\s+-\s+(?:${langs.joinToString("|")})|\s+at\s+|\s+on\s+)"""),
        ).firstNotNullOfOrNull { rx -> rx.find(flat)?.groupValues?.get(1)?.trim()?.takeIf { it.length in 2..80 } }
            // One thing a line: the film is the line with its certificate on it.
            ?: lines.firstOrNull { certRx.containsMatchIn(it) && !chainRx.containsMatchIn(it.substringBefore('(')) }?.let { certRx.split(it).first().trim() }
            ?: lines.indexOfFirst { bareCertLine.containsMatchIn(it) }.takeIf { it > 0 }?.let { lines[it - 1] }
            // Any other wording: the first line that is only words, not the cinema, a date, seats or an ID.
            ?: lines.firstOrNull { l -> l.length in 2..60 && !notTitle.containsMatchIn(l) && !venueRx.containsMatchIn(l) && !Regex("""(?i)^(?:mon|tue|wed|thu|fri|sat|sun)""").containsMatchIn(l) && l.count { it.isDigit() } * 3 < l.length }
            ?: ""

        val cinema = listOf(
            Regex("""(?i)\b(?:Cinema|Theatre|Theater|Venue)\s*[:\-]\s*([^\n]+?)(?=\.\s|\n|$|\s*\|)"""),
            Regex("""(?i)\bat\s+((?:$chains)[^\n]*?)(?=\s+on\s+|\.\s|\n|$)"""),
        ).firstNotNullOfOrNull { rx -> rx.find(flat)?.groupValues?.get(1)?.trim()?.trimEnd('.', ',') }
            ?: lines.firstOrNull { chainRx.find(it)?.range?.first == 0 && !Regex("""(?i)booking|confirmed""").containsMatchIn(it) }?.trimEnd('.', ',')
            // "at Raj Talkies, Belgaum on …": any name with a cinema word in it, not "at the theatre".
            ?: Regex("""\bat\s+([A-Z](?:(?!\bon\b)[^\n.]){0,40}?\b(?i:$venueWords)\b[^\n]*?)(?=\s+on\s+|\.\s|\n|$)""").find(flat)?.groupValues?.get(1)?.trim()?.trimEnd('.', ',')
            ?: lines.firstOrNull { l -> venueRx.containsMatchIn(l) && !Regex("""(?i)booking|confirmed|tickets?\b|seats?\b|screen\b""").containsMatchIn(l) }?.trimEnd('.', ',')
            ?: ""

        val screen = Regex("""(?i)\b(?:Screen|Audi(?:torium)?)\s*[:\-]?\s*([A-Z0-9][A-Z0-9 ]{0,12}?)(?=\s*(?:[.,|\n]|$|Seats?\b|\s{2}))""").find(flat)
            ?.let { m -> val word = m.value.trim().substringBefore(' ').replaceFirstChar { it.uppercase() }.let { if (it.startsWith("Audi", true)) "Audi" else "Screen" }; "$word ${m.groupValues[1].trim()}" }
            .orEmpty()

        // "Seat(s): EXECUTIVE-J1,J2", "PLATINUM - H12, H13", "Seats F7, F8", "Seats: GOLD-F12,F13"
        val seatRx = Regex("""(?i)(?:\bSeats?(?:\(s\))?\s*[:\-]?\s*)?(?:\b([A-Z][A-Za-z ]{2,20}?)\s*-\s*)?((?:[A-Z]{1,2}\s?-?\d{1,3})(?:\s*,\s*[A-Z]{0,2}\s?-?\d{1,3})*)""")
        val seatLine = Regex("""(?i)\bSeats?(?:\(s\))?\s*[:\-]?\s*([^\n.|]+)""").find(flat)?.groupValues?.get(1)
            ?: lines.firstOrNull { Regex("""^[A-Z][A-Za-z ]{2,20}\s*-\s*[A-Z]{1,2}\d""").containsMatchIn(it) }
        var seatClass = ""
        val seats = mutableListOf<String>()
        seatLine?.let { l ->
            seatRx.find(l)?.let { m ->
                seatClass = m.groupValues[1].trim().takeUnless { it.equals("Seat", true) || it.equals("Seats", true) }.orEmpty()
                var row = ""
                m.groupValues[2].split(',').map { it.trim().replace(" ", "").replace("-", "") }.filter { it.isNotEmpty() }.forEach { s ->
                    // "J1,2" keeps the row: J1, J2.
                    val letters = s.takeWhile { it.isLetter() }
                    if (letters.isNotEmpty()) row = letters
                    seats += if (letters.isEmpty()) row + s else s
                }
            }
        }
        val count = Regex("""(?i)(?<![:.\d])\b(\d{1,2})[ \t]*(?:tickets?|seats?)\b""").find(flat)?.groupValues?.get(1)?.toIntOrNull() ?: 0

        val minute = Tickets.times(flat).firstOrNull()?.second
        val amount = Regex("""(?i)(?:Total|Amount|Paid|Grand Total|Order Total)\s*(?:Paid|Amount)?\s*[:\-]?\s*(?:Rs\.?|INR|₹)\s*([\d,]+(?:\.\d{1,2})?)""").find(flat)
            ?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()?.let { (it * 100).toLong() } ?: 0L

        val language = buildList {
            langs.firstOrNull { Regex("""\b$it\b""").containsMatchIn(flat) }?.let(::add)
            formats.find(flat)?.value?.let(::add)
        }.joinToString(" · ")
        val link = Regex("""https?://\S+""").find(flat)?.value.orEmpty()

        if (film.isBlank() && cinema.isBlank() && seats.isEmpty() && ref.isBlank()) return null
        return Movie(
            film = certRx.replace(film, "").substringBefore(" - ").trim().trimEnd('.', ',', ':'),
            // "PLATINUM" reads as Platinum; a short code ("OR", "RR") stays as printed.
            cinema = cinema, screen = screen, seatClass = seatClass.uppercase().let { if (it.length <= 3) it else it.lowercase().replaceFirstChar { c -> c.uppercase() } },
            seats = seats.distinct(), count = maxOf(count, seats.distinct().size), ref = ref, minute = minute, amountMinor = amount,
            language = language, link = link, day = dayOf(flat, codes, today),
        )
    }

    /**
     * The show's day. A date with its year (in the text or the ticket's QR: "TDAMFT9,18610,03-Aug-2026,22:10") wins;
     * else "Monday 3 Aug" gets the year whose 3 August is a Monday, nearest to today.
     */
    private fun dayOf(text: String, codes: List<String>, today: Long): Long? {
        (codes + text).firstNotNullOfOrNull { Tickets.dates(it).firstOrNull()?.day }?.let { return it }
        val m = Regex("""(?i)\b(?:(mon|tue|wed|thu|fri|sat|sun)[a-z]*,?\s+)?(\d{1,2})(?:st|nd|rd|th)?\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\b""").find(text) ?: return null
        val d = m.groupValues[2].toInt(); val mo = monthNames.indexOf(m.groupValues[3].lowercase()) + 1
        val weekday = m.groupValues[1].lowercase().takeIf { it.isNotEmpty() }
        val now = kotlinx.datetime.LocalDate.fromEpochDays(today.toInt())
        val options = (now.year - 1..now.year + 1).mapNotNull { y -> runCatching { kotlinx.datetime.LocalDate(y, mo, d) }.getOrNull() }
        val fits = options.filter { weekday == null || it.dayOfWeek.name.take(3).equals(weekday, true) }.ifEmpty { options }
        return fits.minByOrNull { kotlin.math.abs(it.toEpochDays() - today) }?.toEpochDays()?.toLong()
    }

    /** The movie's parts over what the general reader made of it; the rest of that stays. */
    internal fun over(base: TicketRead, m: Movie): TicketRead {
        val b = base.ticket
        val people = if (m.count > 1 || m.seats.size > 1) List(maxOf(m.count, m.seats.size)) { i -> Traveller(seat = m.seats.getOrNull(i).orEmpty()) } else b.travellers
        val note = listOf(m.screen, m.language, b.note.takeIf { m.screen.isBlank() && m.language.isBlank() }.orEmpty(), m.link).filter { it.isNotBlank() }.distinct().joinToString(" · ")
        val t = b.copy(
            kind = TicketKind.EVENT,
            title = m.film.ifBlank { b.title },
            address = m.cinema.ifBlank { b.address },
            from = if (m.cinema.isNotBlank()) "" else b.from, to = "", fromCode = "", toCode = "",
            startDay = m.day ?: b.startDay, startMinute = m.minute ?: b.startMinute,
            ref = m.ref.ifBlank { b.ref }, refLabel = if (m.ref.isNotBlank()) "Booking ID" else b.refLabel,
            seat = m.seats.joinToString(", ").ifBlank { b.seat },
            travelClass = m.seatClass.ifBlank { b.travelClass },
            travellers = people,
            amountMinor = if (m.amountMinor > 0) m.amountMinor else b.amountMinor,
            note = note,
        )
        val sure = base.sure + listOfNotNull(
            TicketField.KIND, TicketField.START.takeIf { m.day != null },
            TicketField.TITLE.takeIf { m.film.isNotBlank() }, TicketField.ADDRESS.takeIf { m.cinema.isNotBlank() },
            TicketField.REF.takeIf { m.ref.isNotBlank() }, TicketField.SEAT.takeIf { m.seats.isNotEmpty() },
            TicketField.CLASS.takeIf { m.seatClass.isNotBlank() }, TicketField.AMOUNT.takeIf { m.amountMinor > 0 },
        )
        return base.copy(ticket = Tickets.settle(t), sure = sure)
    }
}
