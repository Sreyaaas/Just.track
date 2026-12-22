package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Serializable
enum class TicketKind(val label: String) {
    TRAIN("Train"), FLIGHT("Flight"), BUS("Bus"), STAY("Stay"), EVENT("Event"), OTHER("Booking"),
}

/** One person on a booking, with their own seat or berth and anything else printed for them (age, status). */
@Serializable
data class Traveller(val name: String = "", val seat: String = "", val detail: String = "")

/** A booking kept in the tickets wallet. Times are local: a day (epoch day) and minutes after midnight. */
@Serializable
data class Ticket(
    val id: Long,
    val kind: TicketKind,
    /** "12627 Karnataka Express", "IndiGo 6E 2134", the hotel or the show. */
    val title: String = "",
    val from: String = "",
    val fromCode: String = "",
    val to: String = "",
    val toCode: String = "",
    val startDay: Long? = null,
    val startMinute: Int? = null,
    val endDay: Long? = null,
    val endMinute: Int? = null,
    /** PNR, booking ID or confirmation code. */
    val ref: String = "",
    val refLabel: String = "",
    val seat: String = "",
    val travelClass: String = "",
    val passengers: List<String> = emptyList(),
    val amountMinor: Long = 0L,
    val note: String = "",
    /** The text it was read from, kept so nothing is lost. */
    val raw: String = "",
    val createdAtMillis: Long = 0L,
    /** The trip it belongs to, by the trip's id so a rename keeps the link. */
    val tripId: Long? = null,
    /** The ticket's own barcode or QR, as read, to show again at the gate; [codeFormat] is its kind (QR_CODE, PDF_417, AZTEC…). */
    val code: String = "",
    val codeFormat: String = "",
    /** The screenshot or PDF it came from, kept on the phone (a file name in the tickets folder). */
    val original: String = "",
    /** Everyone on it, each with their seat. [passengers] and [seat] are kept in step as a summary. */
    val travellers: List<Traveller> = emptyList(),
    /** Where a stay or show is: the street and area, to find it on the map. */
    val address: String = "",
    /** The hotel's, operator's or venue's number. */
    val phone: String = "",
    /** Rooms on a stay. */
    val rooms: Int = 0,
    /**
     * Who it was booked with, picked by hand or named by the AI: the app or site (Airbnb, MakeMyTrip, redBus,
     * BookMyShow), the airline, or the operator. Blank: guessed from the title and text.
     */
    val provider: String = "",
) {
    /** Everyone on it, from older tickets too that only had names and one seat line. */
    val people: List<Traveller> get() = travellers.ifEmpty {
        val seats = seat.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        when {
            passengers.isEmpty() -> emptyList()
            seats.size == passengers.size && passengers.size > 1 -> passengers.zip(seats) { n, s -> Traveller(n, s) }
            passengers.size == 1 -> listOf(Traveller(passengers[0], seat))
            else -> passengers.map { Traveller(it) }
        }
    }

    /** Where it is, for stays and shows; older tickets kept it in [from]. */
    val place: String get() = address.ifBlank { if (kind == TicketKind.STAY || kind == TicketKind.EVENT) from else "" }

    /** Still to come, or happening now. */
    fun upcoming(today: Long): Boolean = (endDay ?: startDay ?: Long.MAX_VALUE) >= today
}

object Tickets {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = false }
    fun encode(list: List<Ticket>): String = json.encodeToString(list)
    /** Null when it can't be read, so an unreadable file is never taken for an empty one. */
    fun decodeOrNull(text: String): List<Ticket>? = runCatching { json.decodeFromString<List<Ticket>>(text) }.getOrNull()
    fun decode(text: String): List<Ticket> = decodeOrNull(text).orEmpty()

    /** Upcoming first, soonest first; then past ones, latest first. */
    fun sorted(list: List<Ticket>, today: Long): Pair<List<Ticket>, List<Ticket>> {
        val (up, past) = list.partition { it.upcoming(today) }
        return up.sortedWith(compareBy({ it.startDay ?: Long.MAX_VALUE }, { it.startMinute ?: 0 })) to
            past.sortedWith(compareByDescending<Ticket> { it.startDay ?: 0L }.thenByDescending { it.startMinute ?: 0 })
    }

    /**
     * [t] with [Ticket.travellers] filled from the names and seat line when only those were read, and the
     * summary ([Ticket.passengers], [Ticket.seat]) brought in step with the travellers.
     */
    fun settle(t: Ticket): Ticket {
        // People with no name still count: "4 seats" is four people even when the booking names one.
        val people = t.people.map { it.copy(name = it.name.trim(), seat = it.seat.trim(), detail = it.detail.trim()) }.take(20)
        if (people.isEmpty()) return t.copy(travellers = emptyList())
        val seats = people.map { it.seat.trim() }.filter { it.isNotEmpty() }
        return t.copy(
            travellers = people,
            passengers = people.map { it.name.trim() }.filter { it.isNotEmpty() },
            seat = if (seats.isEmpty()) t.seat else seats.joinToString(", "),
        )
    }

    /**
     * What fits of a long place: "Kempegowda Bus Station (Majestic), Platform 14, Near Gate 2, Bengaluru"
     * reads as "Kempegowda Bus Station". The whole of it stays on the ticket's own page.
     */
    fun short(s: String): String {
        var head = s.trim().split(',', ';', '\n').first().split(" - ", " – ", " | ").first().trim()
        if (head.length > 22) head = head.replace(Regex("""\s*\([^)]*\)"""), "").trim()
        return head.ifBlank { s.trim() }
    }

    fun time(minute: Int?): String = minute?.let { "${(it / 60).toString().padStart(2, '0')}:${(it % 60).toString().padStart(2, '0')}" } ?: ""

    /** The same booking again: same reference, or same kind, day and route with nothing telling them apart. */
    fun duplicateOf(t: Ticket, all: List<Ticket>): Ticket? = all.firstOrNull { o ->
        // One booking ID can cover a return trip or a connection: the same ID is the same ticket only on the same journey.
        fun same(a: String, b: String) = a.isBlank() || b.isBlank() || a.equals(b, ignoreCase = true)
        val sameJourney = (o.startDay == null || t.startDay == null || o.startDay == t.startDay) &&
            same(o.fromCode.ifBlank { o.from }, t.fromCode.ifBlank { t.from }) && same(o.toCode.ifBlank { o.to }, t.toCode.ifBlank { t.to })
        // Two bookings on the same bus or train, for other people: a different reference, seat or traveller is its own ticket.
        val otherBooking = (t.ref.isNotBlank() && o.ref.isNotBlank() && !o.ref.equals(t.ref, ignoreCase = true)) ||
            (t.seat.isNotBlank() && o.seat.isNotBlank() && !o.seat.equals(t.seat, ignoreCase = true)) ||
            (t.people.isNotEmpty() && o.people.isNotEmpty() && t.people.map { it.name.trim().lowercase() }.toSet() != o.people.map { it.name.trim().lowercase() }.toSet())
        o.id != t.id && ((t.ref.isNotBlank() && o.ref.equals(t.ref, ignoreCase = true) && sameJourney) ||
            (!otherBooking && o.kind == t.kind && o.startDay == t.startDay && t.startDay != null && o.fromCode == t.fromCode && o.toCode == t.toCode && o.title == t.title))
    }

    /** For an AI app, when a mail is too messy to read here. */
    /** What each ticket in the AI's answer holds. */
    private val aiFields = """
{"kind": "train | flight | bus | stay | event | other (stay for any hotel, hostel, homestay, Airbnb or other place to sleep)",
 "provider": "who it was booked with or through, as its brand is written: the app or site (Airbnb, Booking.com, MakeMyTrip, Goibibo, Agoda, redBus, AbhiBus, IRCTC, BookMyShow, District), else the airline (IndiGo, Air India), bus operator or hotel chain",
 "title": "train number and name / airline and flight number / bus operator / hotel, hostel or listing name (not the app's name) / show name",
 "from": "short name of the station, airport or city it leaves from (for a bus, the city)", "from_code": "station or airport code",
 "to": "short name of the station, airport or city it goes to (for a bus, the city)", "to_code": "station or airport code",
 "start": "YYYY-MM-DD HH:MM (24-hour) leaving, check-in or show time", "end": "YYYY-MM-DD HH:MM arrival or check-out",
 "ref": "PNR, booking ID or confirmation code", "ref_label": "PNR / Booking ID / Ticket no. / Confirmation",
 "class": "class, cabin, bus type or room type",
 "travellers": [{"name": "full name", "seat": "seat, berth, coach/berth or room/bed", "detail": "age, gender, status like CNF or WL 5"}],
 "address": "full address and area of the hotel, venue or bus boarding point", "phone": "hotel, operator or venue phone",
 "rooms": 0, "amount": 0.00,
 "note": "anything else useful: platform, terminal, gate, screen, baggage, pay at hotel, reporting time"}
""".trim()

    private val aiRules = """
Rules:
- One object per journey. A return trip, a connecting flight or a round trip is one object for each journey, each with its own from, to, start, end and seats.
- Repeat what the booking says once (ref, travellers, address, phone) in every object it applies to.
- amount is what was paid for that object; when one payment covers several journeys, put it on the first and 0 on the others.
- One object per person only when they are on separate bookings; people on the same booking go together in travellers, one entry each, even when only their seats are printed.
- provider is the company the booking is with, never the kind: an Airbnb booking is kind "stay" with provider "Airbnb" and the listing's own name as title.
- Leave out what isn't on it; never guess. Dates as YYYY-MM-DD with the year; times 24-hour.
""".trim()

    /** For one booking (which may still hold a return trip or a connection). */
    val prompt: String = """
Read this booking (train, flight, bus, hotel, hostel or event ticket) and reply with ONLY JSON, no other words:
a JSON array with one object per journey, each like this:
$aiFields
$aiRules
Paste the booking text or attach the screenshot or PDF after this.
""".trim()

    /** For several bookings at once: every ticket in one answer. */
    val promptMany: String = """
I'm going to give you several bookings at once (train, flight, bus, hotel, hostel or event tickets: screenshots, PDFs or pasted text).
Read ALL of them and reply with ONLY one JSON array, no other words, with one object per ticket, each like this:
$aiFields
$aiRules
- Don't skip any booking, and don't merge two different bookings into one object.
- Keep the array in the order the trips happen.
Attach or paste all the bookings after this.
""".trim()

    /** Reads the AI's JSON answer, even with fences or words around it. */
    fun fromAi(answer: String, id: Long, nowMillis: Long): Ticket? = fromAiAll(answer, id, nowMillis).firstOrNull()

    /** Every journey in the AI's answer: a list, {"tickets": [...]}, or one ticket. Ids count up from [id]. */
    fun fromAiAll(answer: String, id: Long, nowMillis: Long): List<Ticket> {
        val starts = listOf(answer.indexOf('['), answer.indexOf('{')).filter { it >= 0 }
        if (starts.isEmpty()) return emptyList()
        val start = starts.min()
        val end = if (answer[start] == '[') answer.lastIndexOf(']') else answer.lastIndexOf('}')
        if (end <= start) return emptyList()
        val root = runCatching { json.parseToJsonElement(answer.substring(start, end + 1)) }.getOrNull() ?: return emptyList()
        val objects = when (root) {
            is JsonArray -> root.mapNotNull { it as? JsonObject }
            is JsonObject -> listOf("tickets", "journeys", "legs", "segments").firstNotNullOfOrNull { k -> (root[k] as? JsonArray)?.mapNotNull { it as? JsonObject } }
                ?.takeIf { it.isNotEmpty() }?.map { leg -> JsonObject(root.filterKeys { it !in setOf("tickets", "journeys", "legs", "segments") } + leg) }
                ?: listOf(root)
            else -> emptyList()
        }
        return objects.mapIndexedNotNull { i, o -> aiTicket(o, id + i, nowMillis, if (objects.size > 1) o.toString() else answer) }
    }

    private fun aiTicket(o: JsonObject, id: Long, nowMillis: Long, answer: String): Ticket? {
        fun s(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" }.orEmpty()
        val kind = when (s("kind").lowercase()) {
            "train" -> TicketKind.TRAIN; "flight" -> TicketKind.FLIGHT; "bus" -> TicketKind.BUS
            "stay", "hotel" -> TicketKind.STAY; "event", "movie", "show" -> TicketKind.EVENT; else -> TicketKind.OTHER
        }
        fun when_(v: String): Pair<Long?, Int?> {
            val d = Regex("""(\d{4})-(\d{2})-(\d{2})""").find(v)?.let { m -> runCatching { LocalDate(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()).toEpochDays().toLong() }.getOrNull() }
            val t = Regex("""(\d{1,2}):(\d{2})""").find(v)?.let { m -> m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt() }
            return d to t
        }
        val (sd, sm) = when_(s("start")); val (ed, em) = when_(s("end"))
        val amount = (o["amount"] as? JsonPrimitive)?.contentOrNull?.replace(",", "")?.toDoubleOrNull()?.let { kotlin.math.round(it * 100).toLong() } ?: 0L
        val people = (o["passengers"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { n -> n.isNotEmpty() } }.orEmpty()
        val travellers = (o["travellers"] as? JsonArray)?.mapNotNull { e ->
            when (e) {
                is JsonObject -> {
                    fun f(k: String) = (e[k] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it != "null" }.orEmpty()
                    Traveller(f("name"), f("seat"), f("detail")).takeIf { it.name.isNotEmpty() || it.seat.isNotEmpty() }
                }
                is JsonPrimitive -> e.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.let { Traveller(it) }
                else -> null
            }
        }.orEmpty()
        val rooms = (o["rooms"] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()?.toInt()?.coerceIn(0, 50) ?: 0
        val t = Ticket(
            id, kind, s("title"), s("from"), s("from_code").uppercase(), s("to"), s("to_code").uppercase(), sd, sm, ed, em,
            s("ref").uppercase(), s("ref_label"), s("seat"), s("class"), people, amount, s("note"), answer, nowMillis,
            travellers = travellers, address = s("address"), phone = s("phone"), rooms = rooms,
            provider = s("provider").take(40),
        )
        return t.takeIf { it.title.isNotBlank() || it.ref.isNotBlank() || it.startDay != null }?.let(::settle)
    }

    // ---------- reading a booking mail or SMS on the phone ----------

    private val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private const val MON = "(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*"
    private val datePatterns = listOf(
        // "3 Aug 10:10 PM" is the 3rd of August at ten past ten, not the year 2010.
        Regex("""\b(\d{1,2})(?:st|nd|rd|th)?[\s\-/.,]+$MON[\s\-/.,']+(\d{2,4})\b(?![:.]\d)""", RegexOption.IGNORE_CASE) to "dmy",
        Regex("""\b$MON\s+(\d{1,2})(?:st|nd|rd|th)?,?\s+(\d{4})\b""", RegexOption.IGNORE_CASE) to "mdy",
        Regex("""\b(\d{4})-(\d{1,2})-(\d{1,2})\b""") to "iso",
        Regex("""\b(\d{1,2})[/\-.](\d{1,2})[/\-.](\d{2,4})\b""") to "num",
    )
    private val timeRx = Regex("""\b([01]?\d|2[0-3])[:.]([0-5]\d)(?:\s*(?:hrs|hours|h))?\s*([AaPp]\.?[Mm]\.?)?""")

    internal data class Found(val at: Int, val day: Long)

    internal fun dates(text: String): List<Found> = datePatterns.flatMap { (rx, how) ->
        rx.findAll(text).mapNotNull { m ->
            val g = m.groupValues
            val (d, mo, y) = when (how) {
                "dmy" -> Triple(g[1].toInt(), months.indexOf(g[2].take(3).lowercase()) + 1, g[3].toInt())
                "mdy" -> Triple(g[2].toInt(), months.indexOf(g[1].take(3).lowercase()) + 1, g[3].toInt())
                "iso" -> Triple(g[3].toInt(), g[2].toInt(), g[1].toInt())
                else -> Triple(g[1].toInt(), g[2].toInt(), g[3].toInt())
            }
            val year = if (y < 100) 2000 + y else y
            runCatching { Found(m.range.first, LocalDate(year, Month(mo), d).toEpochDays().toLong()) }.getOrNull()
        }.toList()
    }.sortedBy { it.at }

    internal fun times(text: String): List<Pair<Int, Int>> = timeRx.findAll(text).mapNotNull { m ->
        var h = m.groupValues[1].toInt(); val min = m.groupValues[2].toInt()
        val ap = m.groupValues[3].lowercase().replace(".", "")
        if (ap == "pm" && h < 12) h += 12
        if (ap == "am" && h == 12) h = 0
        // "12.50" could be money; skip times glued to a currency.
        val before = text.substring((m.range.first - 4).coerceAtLeast(0), m.range.first)
        if (before.contains("₹") || before.contains("Rs", true) || before.contains("INR")) null else m.range.first to h * 60 + min
    }.toList()

    private fun after(text: String, labels: Regex, window: Int = 90): IntRange? =
        labels.find(text)?.let { m -> m.range.last + 1..(m.range.last + window).coerceAtMost(text.length) }

    private fun firstDateIn(text: String, r: IntRange?, all: List<Found>) = r?.let { range -> all.firstOrNull { it.at in range } }
    private fun firstTimeIn(r: IntRange?, all: List<Pair<Int, Int>>) = r?.let { range -> all.firstOrNull { it.first in range }?.second }

    private fun field(text: String, label: String, max: Int = 40): String =
        Regex("""(?:$label)\s*[:#\-–]?\s*([^\n|]{1,$max})""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.split(Regex("""\s{2,}"""))?.first()?.trim()?.trimEnd(',', '.', ';').orEmpty()

    fun kindOf(text: String): TicketKind {
        val t = text.lowercase()
        fun has(vararg w: String) = w.count { it in t }
        val scores = mapOf(
            TicketKind.TRAIN to has("irctc", "train", "date of journey", "train no", "train name", "berth", "coach", "pnr", "sleeper", "3a", "2a", "chair car", "railway", "boarding station", "rac", "cnf/"),
            TicketKind.FLIGHT to has("flight", "indigo", "air india", "akasa", "spicejet", "vistara", "airport", "terminal", "boarding pass", "web check-in", "gate", "baggage", "cabin") +
                (if (Regex("""\b(6E|AI|UK|SG|QP|IX|I5|G8|EK|QR|SQ)[\s-]?\d{2,4}\b""").containsMatchIn(text)) 2 else 0),
            TicketKind.BUS to has("redbus", "abhibus", "bus", "boarding point", "dropping point", "ksrtc", "volvo", "operator", "travels", "intrcity", "zingbus", "nuego", "freshbus", "pickup point", "drop point", "sleeper (", "seater"),
            TicketKind.STAY to has("check-in", "check in", "check-out", "check out", "hotel", "hostel", "room", "guest", "booking.com", "airbnb", "oyo", "agoda", "night", "dorm", "bed", "zostel", "gostops", "hosteller", "hostelworld", "madpackers", "property"),
            TicketKind.EVENT to has("bookmyshow", "district", "screen", "show time", "showtime", "venue", "audi", "concert", "movie", "event", "gate opens"),
        )
        val best = scores.maxByOrNull { it.value } ?: return TicketKind.OTHER
        return if (best.value >= 2) best.key else TicketKind.OTHER
    }

    fun looksLikeTicket(raw: String): Boolean {
        if (raw.length < 40) return false
        val text = tidy(raw)
        val kind = kindOf(text)
        if (kind == TicketKind.OTHER) return false
        val hasRef = Regex("""\b(PNR|Booking ID|Booking No|Booking Number|Booking reference|Booking Code|Confirmation|Reservation|Ticket No|Ticket Number|Ticket ID|Order ID|Trip ID|Itinerary)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
        return hasRef && dates(text).isNotEmpty()
    }

    private val labelWords = listOf(
        "PNR", "PNR No", "PNR Number", "Booking ID", "Booking Id", "Booking Reference", "Confirmation Number", "Confirmation Code", "Ticket No", "Ticket Number",
        "Train", "Train No", "Train Name", "Train No./Name", "Flight", "Flight No", "From", "To", "Departure", "Arrival", "Date of Journey", "Journey Date",
        "Date", "Time", "Seat", "Seats", "Seat No", "Berth", "Coach", "Class", "Quota", "Booking Status", "Current Status", "Passenger", "Passenger Name",
        "Check-in", "Check-out", "Check in", "Check out", "Hotel", "Room", "Room Type", "Guest", "Guests", "Boarding Point", "Dropping Point", "Operator",
        "Total", "Total Fare", "Total Amount", "Amount Paid", "Grand Total", "Showtime", "Show Time", "Screen", "Venue", "Movie", "Event", "Terminal", "Gate",
        "Boarding Station", "Reservation Upto", "Scheduled Departure", "Scheduled Arrival",
    ).map { it.lowercase() }.toSet()

    private fun isLabel(cell: String) = cell.trim().trimEnd(':', '*', ' ').lowercase() in labelWords || TicketReader.isKnownLabel(cell)

    /**
     * Mail apps copy bookings in odd shapes: a label on one line and its value on the next, or a table whose
     * header row is followed by a row of values. Both are turned into "Label: value" lines first.
     */
    fun tidy(text: String): String {
        val lines = text.replace('\u00a0', ' ').replace("\r", "").replace("\t", "  ").lines().map { it.trimEnd() }.filter { it.isNotBlank() }
        val out = mutableListOf<String>()
        val cells = { l: String -> l.trim().split(Regex("""\s{2,}""")).filter { it.isNotBlank() } }
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val next = lines.getOrNull(i + 1)
            val head = cells(line)
            if (next != null && head.size >= 2 && head.all(::isLabel)) {
                val values = cells(next)
                if (values.size == head.size && values.none(::isLabel)) {
                    head.zip(values).forEach { (h, v) -> out += "${h.trim().trimEnd(':', '*')}: $v" }
                    i += 2; continue
                }
            }
            if (next != null && head.size == 1 && isLabel(line) && !isLabel(next)) {
                val label = line.trim().trimEnd(':', '*')
                out += "$label: ${next.trim()}"
                // A bus app shows "Boarding point / Madiwala / 21:30": the time on its own line belongs to the place.
                val after = lines.getOrNull(i + 2)?.trim()
                if (after != null && Regex("""\d{1,2}[:.]\d{2}(?:\s*[AaPp]\.?[Mm]\.?)?""").matches(after)) {
                    val l = label.lowercase()
                    val which = when {
                        l.startsWith("check") && "out" in l -> "Check-out Time"
                        l.startsWith("check") -> "Check-in Time"
                        listOf("boarding", "pick", "from", "depart").any { it in l } -> "Departure Time"
                        listOf("drop", "to", "arriv", "destination").any { l.startsWith(it) || " $it" in l } -> "Arrival Time"
                        else -> null
                    }
                    if (which != null) { out += "$which: $after"; i += 3; continue }
                }
                i += 2; continue
            }
            out += line
            i++
        }
        return out.joinToString("\n")
    }

    /** Reads a booking mail or SMS. Anything it can't find stays empty, to fill in on the card. */
    fun read(text: String, id: Long, nowMillis: Long): Ticket {
        val clean = tidy(text)
        val kind = kindOf(clean)
        val allDates = dates(clean)
        val allTimes = times(clean)

        val refMatch = Regex(
            """\b(PNR(?:\s*(?:No\.?|Number))?|Booking\s*(?:ID|Id|Reference|Ref\.?|No\.?)|Confirmation\s*(?:Number|Code|No\.?)?|Ticket\s*(?:No\.?|Number|ID)|Itinerary\s*(?:No\.?|ID)?)\s*[:#\-–]?\s*([A-Z0-9][A-Z0-9\-]{4,19})\b""",
            RegexOption.IGNORE_CASE,
        ).findAll(clean).firstOrNull { m -> m.groupValues[2].any { it.isDigit() } || m.groupValues[2].length == 6 }
        val ref = refMatch?.groupValues?.get(2)?.uppercase().orEmpty()
        val refLabel = refMatch?.groupValues?.get(1)?.let { l ->
            when {
                l.startsWith("PNR", true) -> "PNR"; l.startsWith("Booking", true) -> "Booking ID"
                l.startsWith("Ticket", true) -> "Ticket no."; l.startsWith("Itinerary", true) -> "Itinerary"; else -> "Confirmation"
            }
        }.orEmpty()

        // Route: station or airport codes in brackets, "BLR → DEL", or From / To labels.
        val codes = Regex("""\(([A-Z]{2,5})\)""").findAll(clean).map { it.groupValues[1] to it.range.first }.toList()
        val arrow = Regex("""\b([A-Z]{3})\s*(?:→|->|–|-|to|✈)\s*([A-Z]{3})\b""").find(clean)
        var fromCode = ""; var toCode = ""; var from = ""; var to = ""
        if (codes.size >= 2) {
            fromCode = codes[0].first; toCode = codes[1].first
            from = nameBefore(clean, codes[0].second); to = nameBefore(clean, codes[1].second)
        } else if (arrow != null) {
            fromCode = arrow.groupValues[1]; toCode = arrow.groupValues[2]
        }
        val routeText = arrow?.value.orEmpty()
        // "from Bangalore to Delhi on 5 March": each place stops where the next part of the sentence starts.
        val stop = Regex("""\s+(?:to|on|at|via|by|for|dep|departing|arriving|pnr|booking|ticket|seat|seats|coach|berth|class|date|departure|arrival)\b.*|[,;(].*""", RegexOption.IGNORE_CASE)
        // A label's value that is only the route again ("DEL 28 Dec") isn't a place.
        fun notRoute(v: String) = v.takeUnless { routeText.isNotEmpty() && (v.uppercase().startsWith(toCode) || v.uppercase().startsWith(fromCode)) }.orEmpty()
        if (from.isBlank()) from = notRoute(field(clean, """\bFrom|Boarding (?:Point|Station|At)|Origin|Source""", 40).replace(stop, "").trim())
        if (to.isBlank()) to = notRoute(field(clean, """\bTo\b|Dropping Point|Destination|Reservation Upto|Going to""", 40).replace(stop, "").trim())
        if (from.isBlank() && to.isBlank() && fromCode.isBlank()) {
            Regex("""\b([A-Z][a-zA-Z]+(?:[ \t][A-Z][a-zA-Z]+)?)[ \t]+(?:to|→|->)[ \t]+([A-Z][a-zA-Z]+(?:[ \t][A-Z][a-zA-Z]+)?)\b""").find(clean)?.let { from = it.groupValues[1]; to = it.groupValues[2] }
        }

        // When: after the labels that mean leaving or checking in, else the first date in the text.
        val startLabels = Regex("""Departure|Dep\.?\b|Date of Journey|Journey Date|Travel Date|Check[\s-]?in|Show\s*time|Showtime|Event Date|Date\s*&\s*Time|Boarding Time|Scheduled Departure""", RegexOption.IGNORE_CASE)
        val endLabels = Regex("""Arrival|Arr\.?\b|Check[\s-]?out|Ends""", RegexOption.IGNORE_CASE)
        val startRange = after(clean, startLabels)
        val endRange = after(clean, endLabels)
        val startDate = firstDateIn(clean, startRange, allDates) ?: allDates.firstOrNull()
        val endDate = firstDateIn(clean, endRange, allDates)
        val startTime = firstTimeIn(startRange, allTimes) ?: startDate?.let { d -> allTimes.firstOrNull { it.first in d.at - 40..d.at + 60 }?.second }
        val endTime = firstTimeIn(endRange, allTimes)

        val title = when (kind) {
            TicketKind.TRAIN -> field(clean, """Train\s*(?:No\.?\s*/\s*Name|No\.?\s*&\s*Name|Name|No\.?|Number)""", 45).replace("/", " ").replace(Regex("\\s+"), " ")
            TicketKind.FLIGHT -> {
                val airline = Regex("""\b(IndiGo|Air India Express|Air India|Akasa Air|Akasa|SpiceJet|Vistara|Emirates|Qatar Airways|Singapore Airlines)\b""", RegexOption.IGNORE_CASE).find(clean)?.value.orEmpty()
                val number = Regex("""\b(?:6E|AI|UK|SG|QP|IX|I5|G8|EK|QR|SQ)[\s-]?\d{2,4}\b""").find(clean)?.value?.replace("-", " ").orEmpty()
                listOf(airline, number).filter { it.isNotBlank() }.joinToString(" ")
            }
            TicketKind.BUS -> field(clean, """Operator|Travels|Bus Operator|Service""", 40)
            TicketKind.STAY -> field(clean, """Hotel|Property|Hostel|Stay at|Your booking at""", 50)
            TicketKind.EVENT -> field(clean, """\bMovie\b|\bEvent\b|\bFilm\b|\bShow\b|\bConcert\b""", 50)
            TicketKind.OTHER -> ""
        }
        val seat = listOf("Seat\\s*(?:No\\.?|Number|s)?", "Berth", "Coach", "Current Status", "Booking Status", "Room(?:\\s*Type)?", "Seats")
            .firstNotNullOfOrNull { field(clean, it, 30).takeIf { v -> v.any(Char::isLetterOrDigit) } }.orEmpty()
        val travelClass = field(clean, """\bClass|Cabin|Quota|Room Type""", 30)
        val amount = Regex("""(?:Total\s*(?:Fare|Amount|Paid|Price)?|Amount\s*Paid|Grand\s*Total|Fare)\s*[:\-]?\s*(?:₹|Rs\.?|INR)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
            .find(clean)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()?.let { kotlin.math.round(it * 100).toLong() } ?: 0L
        val people = Regex("""(?:Passenger|Traveller|Guest)\s*(?:Name)?\s*\d*\s*[:\-]\s*([A-Z][A-Za-z .]{2,30})""").findAll(clean)
            .map { it.groupValues[1].trim() }.distinct().take(8).toList()
        val platformOrGate = listOf("Platform", "Gate", "Terminal", "Venue", "Address", "Screen").firstNotNullOfOrNull { l -> field(clean, "\\b$l", 50).takeIf { it.isNotBlank() }?.let { "$l $it" } }.orEmpty()

        return Ticket(
            id = id, kind = kind, title = title, from = from.take(40), fromCode = fromCode, to = to.take(40), toCode = toCode,
            startDay = startDate?.day, startMinute = startTime, endDay = endDate?.day, endMinute = endTime,
            ref = ref, refLabel = refLabel, seat = seat, travelClass = travelClass, passengers = people,
            amountMinor = amount, note = platformOrGate, raw = text, createdAtMillis = nowMillis,
        )
    }

    /** "KSR BENGALURU (SBC)": the words just before the bracket. */
    private fun nameBefore(text: String, at: Int): String {
        val lineStart = text.lastIndexOf('\n', at).let { if (it < 0) 0 else it + 1 }
        val chunk = text.substring(lineStart, at).substringAfterLast(":").substringAfterLast("|").trim()
        return chunk.split(Regex("\\s+")).takeLast(3).joinToString(" ").trim().trim('-', '–', ',')
    }
}
