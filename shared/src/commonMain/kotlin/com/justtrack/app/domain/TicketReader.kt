package com.justtrack.app.domain

import kotlinx.datetime.LocalDate

/** The parts of a ticket that can be read, and so marked as read for certain or only guessed. */
enum class TicketField { KIND, TITLE, FROM, TO, START, END, REF, SEAT, CLASS, PASSENGERS, AMOUNT }

/**
 * A ticket as read. [sure] are the parts read for certain, from its barcode or a labelled line like
 * "PNR: 4512345678"; everything else on it was guessed and needs a look. [source] says what it was read from.
 */
data class TicketRead(val ticket: Ticket, val sure: Set<TicketField>, val source: String) {
    /** Parts that have something in them but were only guessed. */
    val guessed: Set<TicketField> get() = TicketReader.filled(ticket) - sure
}

/**
 * Reads a ticket the most certain way first: the boarding pass's own barcode (a set layout every airline
 * uses), a QR code with the booking in it, then lines with labels ("Train No./Name", "Boarding At") as the
 * big booking sites print them, and only then guessing from the words around. All on the phone.
 */
object TicketReader {

    // ---------- the boarding pass barcode (IATA's layout, on every airline's pass) ----------

    /** A boarding pass's barcode text, or null if it isn't one. The first flight; any others go in the note. */
    fun boardingPass(code: String, today: Long): Ticket? {
        if (code.length < 60 || code[0] != 'M' || !code[1].isDigit()) return null
        val legs = code[1].digitToInt().coerceAtLeast(1)
        val name = passName(code.substring(2, 22))
        val read = mutableListOf<Leg>()
        var at = 23
        repeat(legs) {
            if (at + 37 > code.length) return@repeat
            val leg = leg(code, at, today) ?: return null
            read += leg
            val extra = code.substring(at + 35, at + 37).toIntOrNull(16) ?: 0
            at += 37 + extra
        }
        val first = read.firstOrNull() ?: return null
        val airline = TravelCodes.airlines[first.carrier].orEmpty()
        val others = read.drop(1).joinToString("; ") { "${it.carrier} ${it.flight} ${it.from} → ${it.to}" }
        return Ticket(
            id = 0L, kind = TicketKind.FLIGHT,
            title = listOf(airline, "${first.carrier} ${first.flight}").filter { it.isNotBlank() }.joinToString(" "),
            from = TravelCodes.airports[first.from].orEmpty(), fromCode = first.from,
            to = TravelCodes.airports[first.to].orEmpty(), toCode = first.to,
            startDay = first.day, ref = first.pnr, refLabel = "PNR", seat = first.seat,
            travelClass = TravelCodes.cabin(first.cabin), passengers = listOfNotNull(name.takeIf { it.isNotBlank() }),
            note = if (others.isEmpty()) "" else "Then $others",
        )
    }

    private data class Leg(val pnr: String, val from: String, val to: String, val carrier: String, val flight: String, val day: Long?, val cabin: Char, val seat: String)

    private fun leg(code: String, p: Int, today: Long): Leg? {
        fun part(a: Int, b: Int) = code.substring(p + a, p + b).trim()
        val from = part(7, 10); val to = part(10, 13)
        if (from.length != 3 || to.length != 3 || !from.all { it.isLetter() } || !to.all { it.isLetter() }) return null
        val flightRaw = part(16, 21)
        if (flightRaw.isEmpty() || !flightRaw.first().isDigit()) return null
        val flight = flightRaw.trimStart('0').ifEmpty { "0" }
        val day = dayOfYear(part(21, 24).toIntOrNull(), today) ?: return null
        val seat = part(25, 29).trimStart('0').takeIf { it.isNotEmpty() && it.any(Char::isLetterOrDigit) }.orEmpty()
        return Leg(part(0, 7).uppercase(), from.uppercase(), to.uppercase(), part(13, 16).uppercase(), flight, day, code[p + 24], seat)
    }

    /** A boarding pass gives only the day of the year: the year that puts it nearest today. */
    private fun dayOfYear(doy: Int?, today: Long): Long? {
        if (doy == null || doy !in 1..366) return null
        val year = LocalDate.fromEpochDays(today.toInt()).year
        return (year - 1..year + 1).mapNotNull { y ->
            val jan1 = LocalDate(y, 1, 1).toEpochDays().toLong()
            val day = jan1 + doy - 1
            day.takeIf { LocalDate.fromEpochDays(it.toInt()).year == y }
        }.minByOrNull { kotlin.math.abs(it - today) }
    }

    /** "SHARMA/RAHUL MR" → "Rahul Sharma". */
    private fun passName(raw: String): String {
        val (last, first) = raw.trim().split('/', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val given = first.split(' ').filter { it.isNotBlank() && it.uppercase() !in titles }.joinToString(" ")
        return pretty(listOf(given, last).filter { it.isNotBlank() }.joinToString(" "))
    }

    private val titles = setOf("MR", "MRS", "MS", "MSTR", "MISS", "DR", "CHD", "INF")

    // ---------- any ticket's code: a boarding pass, a QR with the booking in it, or just its number ----------

    fun fromCode(code: String, today: Long): TicketRead? {
        val text = code.trim()
        if (text.isEmpty()) return null
        boardingPass(text, today)?.let { return TicketRead(it, filled(it), "the boarding-pass barcode") }
        val labelled = labelled(text)
        if (labelled.sure.size >= 2) return labelled.copy(source = "the ticket's QR code")
        if (Regex("""^[A-Z0-9][A-Z0-9\-]{4,19}$""").matches(text) && text.any(Char::isDigit)) {
            return TicketRead(Ticket(0L, TicketKind.OTHER, ref = text), setOf(TicketField.REF), "the ticket's QR code")
        }
        return null
    }

    // ---------- labelled lines, as booking sites print them ----------

    private enum class Slot {
        REF, TRAIN, TRAIN_NO, TRAIN_NAME, FLIGHT, OPERATOR, HOTEL, EVENT, VENUE,
        FROM, TO, START, START_DATE, START_TIME, END, END_DATE, END_TIME,
        SEAT, COACH, STATUS, CLASS, PASSENGER, AMOUNT, GATE, TERMINAL, PLATFORM, SCREEN,
    }

    /** Labels for each slot, the more telling first: "Boarding At" beats "Booked From" for where you get on. */
    private val labels: Map<Slot, List<String>> = mapOf(
        Slot.REF to listOf("PNR", "PNR No", "PNR Number", "Airline PNR", "Record Locator", "Booking Reference", "Booking Ref", "Booking Ref No",
            "Confirmation Number", "Confirmation Code", "Confirmation No", "Confirmation", "Booking ID", "Booking Id", "Booking No", "Booking Number",
            "Booking Code", "Reservation Number", "Reservation No", "Reservation ID", "Reservation Code", "Ticket No", "Ticket Number", "Ticket ID",
            "Ticket PNR", "Operator PNR", "Bus PNR", "Order ID", "Order No", "Trip ID", "Booking Reference Number"),
        Slot.TRAIN to listOf("Train No./Name", "Train No/Name", "Train Number/Name", "Train No. & Name", "Train No and Name", "Train"),
        Slot.TRAIN_NO to listOf("Train No", "Train Number"),
        Slot.TRAIN_NAME to listOf("Train Name"),
        Slot.FLIGHT to listOf("Flight", "Flight No", "Flight Number", "Flight No."),
        Slot.OPERATOR to listOf("Operator", "Bus Operator", "Operator Name", "Travels", "Bus Name", "Travels Name", "Bus Partner"),
        Slot.HOTEL to listOf("Hotel", "Hotel Name", "Property", "Property Name", "Hostel", "Hostel Name", "Stay", "Stay At", "Accommodation"),
        Slot.EVENT to listOf("Movie", "Movie Name", "Event", "Event Name", "Show", "Film"),
        Slot.VENUE to listOf("Venue", "Theatre", "Cinema", "Address"),
        Slot.FROM to listOf("Boarding At", "Boarding Station", "Boarding Point", "From", "From Station", "Origin", "Source", "Departure City", "Leaving From", "Booked From", "Pickup", "Pickup Point", "Pick Up Point", "Pick-up Point", "Boarding Point & Time", "Boarding Location"),
        Slot.TO to listOf("To", "To Station", "Destination", "Reservation Upto", "Reservation Up To", "Dropping Point", "Drop Point", "Arrival City", "Going To", "Drop", "Drop Off", "Drop-off Point", "Dropping At", "Dropping Point & Time", "Drop Location"),
        Slot.START to listOf("Departure", "Scheduled Departure", "Departure Date & Time", "Departs", "Check-in", "Check in", "Check-in Date", "Check in Date",
            "Showtime", "Show Time", "Show Date & Time", "Event Date", "Date & Time", "Date and Time", "Boarding Time", "Date of Journey", "Journey Date",
            "Travel Date", "Departure Date", "Start Date", "Arriving", "Arrival Date & Check-in", "Date"),
        Slot.START_TIME to listOf("Departure Time", "Dep Time", "Time", "Check-in Time", "Check in Time", "Reporting Time"),
        Slot.END to listOf("Arrival", "Scheduled Arrival", "Arrival Date & Time", "Arrives", "Check-out", "Check out", "Check-out Date", "Check out Date", "Arrival Date", "Departing", "Leaving"),
        Slot.END_TIME to listOf("Arrival Time", "Arr Time", "Check-out Time", "Check out Time"),
        Slot.SEAT to listOf("Seat", "Seat No", "Seat Number", "Seats", "Seat Nos", "Seat(s)", "Berth", "Berth No", "Coach/Seat", "Seat/Berth", "Seat No(s)", "Seat Number(s)", "Room", "Room No", "Bed", "Bed No", "Beds"),
        Slot.COACH to listOf("Coach", "Coach No"),
        Slot.STATUS to listOf("Current Status", "Booking Status", "Status"),
        Slot.CLASS to listOf("Class", "Travel Class", "Cabin", "Cabin Class", "Room Type", "Fare Type", "Bus Type", "Coach Type", "Bed Type", "Dorm Type"),
        Slot.PASSENGER to listOf("Passenger Name", "Passenger", "Traveller Name", "Traveller", "Guest Name", "Lead Guest", "Guest", "Name"),
        Slot.AMOUNT to listOf("Total Fare", "Total Amount", "Amount Paid", "Total Paid", "Grand Total", "Total Price", "Ticket Fare", "Total", "Fare", "Amount"),
        Slot.GATE to listOf("Gate"),
        Slot.TERMINAL to listOf("Terminal"),
        Slot.PLATFORM to listOf("Platform"),
        Slot.SCREEN to listOf("Screen", "Audi", "Auditorium"),
    )

    private fun key(label: String) = label.lowercase().filter { it.isLetterOrDigit() }

    /** "Passenger 2" is a passenger label too. */
    private fun slotOf(label: String): Pair<Slot, Int>? = byKey[key(label)] ?: byKey[key(label.trim().replace(Regex("""\s*\d{1,2}$"""), ""))]

    private val byKey: Map<String, Pair<Slot, Int>> = buildMap {
        labels.forEach { (slot, names) -> names.forEachIndexed { rank, n -> if (key(n) !in this) put(key(n), slot to rank) } }
    }

    /** Whether [cell] is one of the labels booking sites print, for lining up a label with its value. */
    fun isKnownLabel(cell: String): Boolean {
        val c = cell.trim().trimEnd(':', '*', ' ')
        return ':' !in c && slotOf(c) != null
    }

    private val pairRx = Regex("""^([A-Za-z][A-Za-z0-9 .&/()'#\-]{0,40}?)\s*\*?\s*[:：]\s*(.+)$""")

    /** Every "Label: value" in [text], tidied first so labels and values on separate lines or in a table line up. */
    private fun pairs(text: String): List<Pair<String, String>> =
        Tickets.tidy(text).lines().flatMap { line -> line.split(Regex("""\s{3,}|\s\|\s|\t""")) }.mapNotNull { seg ->
            pairRx.find(seg.trim())?.let { m -> m.groupValues[1].trim() to m.groupValues[2].trim().trimEnd(',', ';').trim() }
        }.filter { it.second.isNotEmpty() }

    private data class Source(val name: String, val words: Regex, val kind: TicketKind?, val refLabel: String)

    /** The big booking sites: knowing which one it is settles the kind and what its reference is called. */
    private val sources = listOf(
        Source("IRCTC", Regex("""\birctc\b|indian railways""", RegexOption.IGNORE_CASE), TicketKind.TRAIN, "PNR"),
        Source("Air India Express", Regex("""air\s?india\s?express""", RegexOption.IGNORE_CASE), TicketKind.FLIGHT, "PNR"),
        Source("IndiGo", Regex("""\bindigo\b|goindigo""", RegexOption.IGNORE_CASE), TicketKind.FLIGHT, "PNR"),
        Source("Air India", Regex("""\bair\s?india\b""", RegexOption.IGNORE_CASE), TicketKind.FLIGHT, "PNR"),
        Source("Akasa Air", Regex("""\bakasa\b""", RegexOption.IGNORE_CASE), TicketKind.FLIGHT, "PNR"),
        Source("SpiceJet", Regex("""\bspicejet\b""", RegexOption.IGNORE_CASE), TicketKind.FLIGHT, "PNR"),
        Source("redBus", Regex("""\bredbus\b""", RegexOption.IGNORE_CASE), TicketKind.BUS, "Ticket no."),
        Source("AbhiBus", Regex("""\babhibus\b""", RegexOption.IGNORE_CASE), TicketKind.BUS, "Ticket no."),
        Source("KSRTC", Regex("""\b[a-z]?srtc\b""", RegexOption.IGNORE_CASE), TicketKind.BUS, "PNR"),
        Source("IntrCity SmartBus", Regex("""\bintrcity\b""", RegexOption.IGNORE_CASE), TicketKind.BUS, "Booking ID"),
        Source("zingbus", Regex("""\bzingbus\b""", RegexOption.IGNORE_CASE), TicketKind.BUS, "PNR"),
        Source("NueGo", Regex("""\bnuego\b""", RegexOption.IGNORE_CASE), TicketKind.BUS, "Booking ID"),
        Source("FreshBus", Regex("""\bfresh\s?bus\b""", RegexOption.IGNORE_CASE), TicketKind.BUS, "Booking ID"),
        Source("Zostel", Regex("""\bzostel\b""", RegexOption.IGNORE_CASE), TicketKind.STAY, "Booking ID"),
        Source("goSTOPS", Regex("""\bgostops\b""", RegexOption.IGNORE_CASE), TicketKind.STAY, "Booking ID"),
        Source("The Hosteller", Regex("""\bhosteller\b""", RegexOption.IGNORE_CASE), TicketKind.STAY, "Booking ID"),
        Source("Hostelworld", Regex("""\bhostelworld\b""", RegexOption.IGNORE_CASE), TicketKind.STAY, "Booking reference"),
        Source("Moustache", Regex("""\bmoustache\s+(?:hostel|escapes)\b""", RegexOption.IGNORE_CASE), TicketKind.STAY, "Booking ID"),
        Source("Madpackers", Regex("""\bmadpackers\b""", RegexOption.IGNORE_CASE), TicketKind.STAY, "Booking ID"),
        Source("BookMyShow", Regex("""\bbookmyshow\b""", RegexOption.IGNORE_CASE), TicketKind.EVENT, "Booking ID"),
        Source("District", Regex("""\bdistrict(?:\.in| by zomato)\b""", RegexOption.IGNORE_CASE), TicketKind.EVENT, "Booking ID"),
        Source("Paytm Insider", Regex("""\binsider\.in\b|paytm insider""", RegexOption.IGNORE_CASE), TicketKind.EVENT, "Booking ID"),
        Source("Booking.com", Regex("""\bbooking\.com\b""", RegexOption.IGNORE_CASE), TicketKind.STAY, "Confirmation"),
        Source("Agoda", Regex("""\bagoda\b""", RegexOption.IGNORE_CASE), TicketKind.STAY, "Booking ID"),
        Source("Airbnb", Regex("""\bairbnb\b""", RegexOption.IGNORE_CASE), TicketKind.STAY, "Confirmation code"),
        Source("OYO", Regex("""\boyo\b|oyorooms""", RegexOption.IGNORE_CASE), TicketKind.STAY, "Booking ID"),
        Source("MakeMyTrip", Regex("""\bmakemytrip\b""", RegexOption.IGNORE_CASE), null, "Booking ID"),
        Source("Goibibo", Regex("""\bgoibibo\b""", RegexOption.IGNORE_CASE), null, "Booking ID"),
        Source("Cleartrip", Regex("""\bcleartrip\b""", RegexOption.IGNORE_CASE), null, "Trip ID"),
        Source("ixigo", Regex("""\bixigo\b""", RegexOption.IGNORE_CASE), null, "Booking ID"),
        Source("EaseMyTrip", Regex("""\beasemytrip\b""", RegexOption.IGNORE_CASE), null, "Booking ID"),
    )

    /** What labelled lines say, and only that: every part it fills is [TicketRead.sure]. */
    fun labelled(text: String): TicketRead {
        val found = mutableMapOf<Slot, Pair<Int, String>>()
        val every = mutableMapOf<Slot, MutableList<String>>()
        val passengers = mutableListOf<String>()
        for ((label, value) in pairs(text)) {
            val (slot, rank) = slotOf(label) ?: continue
            if (slot == Slot.PASSENGER) { person(value)?.let { if (it !in passengers) passengers += it }; continue }
            every.getOrPut(slot) { mutableListOf() } += value
            val before = found[slot]
            if (before == null || rank < before.first) found[slot] = rank to value
        }
        fun v(s: Slot) = found[s]?.second.orEmpty()
        val source = sources.firstOrNull { it.words.containsMatchIn(text) }
        val sure = mutableSetOf<TicketField>()

        val kind = source?.kind ?: when {
            v(Slot.TRAIN).isNotEmpty() || v(Slot.TRAIN_NO).isNotEmpty() || v(Slot.TRAIN_NAME).isNotEmpty() -> TicketKind.TRAIN
            v(Slot.FLIGHT).isNotEmpty() -> TicketKind.FLIGHT
            v(Slot.OPERATOR).isNotEmpty() -> TicketKind.BUS
            v(Slot.HOTEL).isNotEmpty() -> TicketKind.STAY
            v(Slot.EVENT).isNotEmpty() || v(Slot.SCREEN).isNotEmpty() -> TicketKind.EVENT
            else -> null
        }
        if (kind != null) sure += TicketField.KIND

        val title = when {
            v(Slot.TRAIN).isNotEmpty() -> train(v(Slot.TRAIN))
            v(Slot.TRAIN_NO).isNotEmpty() || v(Slot.TRAIN_NAME).isNotEmpty() -> train("${v(Slot.TRAIN_NO)} ${v(Slot.TRAIN_NAME)}")
            v(Slot.FLIGHT).isNotEmpty() -> flight(v(Slot.FLIGHT))
            v(Slot.OPERATOR).isNotEmpty() -> v(Slot.OPERATOR)
            v(Slot.HOTEL).isNotEmpty() -> v(Slot.HOTEL)
            v(Slot.EVENT).isNotEmpty() -> v(Slot.EVENT)
            else -> ""
        }.take(60)
        if (title.isNotBlank()) sure += TicketField.TITLE

        // "Boarding At: SBC" names the station only by code; "From: KSR BENGALURU (SBC)" has its name.
        fun named(slot: Slot): Pair<String, String> {
            val (name, code) = place(v(slot))
            if (name.isNotBlank() || code.isBlank()) return name to code
            val other = every[slot].orEmpty().map { place(it) }.firstOrNull { it.second == code && it.first.isNotBlank() }
            return (other?.first ?: TravelCodes.airports[code].orEmpty()) to code
        }
        val (from, fromCode) = named(Slot.FROM)
        val (to, toCode) = named(Slot.TO)
        val venue = v(Slot.VENUE)
        if (from.isNotBlank() || fromCode.isNotBlank()) sure += TicketField.FROM
        if (to.isNotBlank() || toCode.isNotBlank()) sure += TicketField.TO

        val (startDay, startTime) = whenOf(v(Slot.START)).let { (d, t) -> d to (t ?: whenOf(v(Slot.START_TIME)).second) }
        val (endDay, endTime) = whenOf(v(Slot.END)).let { (d, t) -> d to (t ?: whenOf(v(Slot.END_TIME)).second) }
        if (startDay != null) sure += TicketField.START
        if (endDay != null || endTime != null) sure += TicketField.END

        val ref = Regex("""\b([A-Z0-9][A-Z0-9\-]{4,19})\b""").findAll(v(Slot.REF).uppercase()).map { it.value }
            .firstOrNull { it.any(Char::isDigit) || it.length == 6 }.orEmpty()
        val refLabel = found[Slot.REF]?.let { (rank, _) -> labels.getValue(Slot.REF)[rank] }?.let { l ->
            when {
                l.startsWith("PNR") || l == "Airline PNR" || l == "Record Locator" -> "PNR"
                l.startsWith("Confirmation") -> "Confirmation"
                l.startsWith("Ticket") -> "Ticket no."
                else -> source?.refLabel ?: "Booking ID"
            }
        }.orEmpty()
        if (ref.isNotBlank()) sure += TicketField.REF

        val seat = seatOf(v(Slot.STATUS), v(Slot.COACH), v(Slot.SEAT))
        if (seat.isNotBlank()) sure += TicketField.SEAT
        val travelClass = v(Slot.CLASS).take(40)
        if (travelClass.isNotBlank()) sure += TicketField.CLASS
        if (passengers.isNotEmpty()) sure += TicketField.PASSENGERS
        val amount = money(v(Slot.AMOUNT))
        if (amount > 0L) sure += TicketField.AMOUNT
        val note = listOf("Platform" to Slot.PLATFORM, "Terminal" to Slot.TERMINAL, "Gate" to Slot.GATE, "Screen" to Slot.SCREEN)
            .mapNotNull { (l, s) -> v(s).takeIf { it.isNotBlank() }?.let { "$l ${it.take(20)}" } }.joinToString(" · ")

        val placeIsVenue = kind == TicketKind.STAY || kind == TicketKind.EVENT
        val ticket = Ticket(
            id = 0L, kind = kind ?: TicketKind.OTHER, title = title,
            from = if (placeIsVenue && from.isBlank()) venue.take(60) else from, fromCode = fromCode, to = to, toCode = toCode,
            startDay = startDay, startMinute = startTime, endDay = endDay, endMinute = endTime,
            ref = ref, refLabel = refLabel, seat = seat, travelClass = travelClass, passengers = passengers.take(9),
            amountMinor = amount, note = note,
        )
        if (placeIsVenue && venue.isNotBlank()) sure += TicketField.FROM
        return TicketRead(ticket, sure, source?.let { "the ${it.name} ticket" } ?: "the ticket's labels")
    }

    private fun train(raw: String): String {
        val m = Regex("""(\d{5})\s*[/\-–:]?\s*(.*)""").find(raw.trim()) ?: return pretty(raw.trim())
        return listOf(m.groupValues[1], pretty(m.groupValues[2].trim())).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun flight(raw: String): String {
        val m = Regex("""\b([A-Z0-9]{2})\s*[\-]?\s*(\d{1,4})\b""").find(raw.uppercase()) ?: return raw.trim()
        val code = m.groupValues[1]
        return listOf(TravelCodes.airlines[code].orEmpty(), "$code ${m.groupValues[2]}").filter { it.isNotBlank() }.joinToString(" ")
    }

    /** "KSR BENGALURU (SBC)", "Bengaluru - BLR", "SBC" or just a name. */
    private fun place(raw: String): Pair<String, String> {
        val v = raw.trim()
        if (v.isEmpty()) return "" to ""
        Regex("""^(.*?)\s*[(\[]\s*([A-Z]{2,5})\s*[)\]]""").find(v)?.let { return pretty(it.groupValues[1].trim(' ', '-', ',')) to it.groupValues[2] }
        if (Regex("""^[A-Z]{3,5}$""").matches(v)) return (TravelCodes.airports[v] ?: "") to v
        Regex("""^(.*?)\s*[-–,]\s*([A-Z]{3,5})$""").find(v)?.let { return pretty(it.groupValues[1]) to it.groupValues[2] }
        return pretty(v.take(50)) to ""
    }

    /** A date and a time from one value; numbers like 05.01.2026 are taken as a date, not as 05:01. */
    private fun whenOf(raw: String): Pair<Long?, Int?> {
        if (raw.isBlank()) return null to null
        val day = Tickets.dates(raw).firstOrNull()?.day
        val noDates = raw.replace(Regex("""\b\d{1,4}[/\-.]\d{1,2}[/\-.]\d{1,4}\b"""), " ")
        val time = Tickets.times(noDates).firstOrNull()?.second
        return day to time
    }

    /** IRCTC's status "CNF/S5/41/MIDDLE" reads as "S5 · 41 · Middle"; a waitlist as "WL 12". */
    private fun seatOf(status: String, coach: String, seat: String): String {
        val parts = status.split('/').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size >= 3 && parts[0].uppercase() in setOf("CNF", "CONFIRMED", "RAC")) {
            return parts.drop(1).joinToString(" · ") { pretty(it) }.let { if (parts[0].uppercase() == "RAC") "RAC $it" else it }
        }
        val first = parts.firstOrNull()?.uppercase().orEmpty()
        if ("WL" in first) return "Waitlist " + (parts.getOrNull(1) ?: first.filter(Char::isDigit))
        return listOf(coach.trim(), seat.trim()).filter { it.isNotBlank() }.distinct().joinToString(" · ").take(30)
    }

    /** A passenger line: "RAHUL KUMAR, 28, M" → "Rahul Kumar". */
    private fun person(value: String): String? {
        val name = value.split(',', '|', '(').first().replace(Regex("""\b\d+\b.*$"""), "").trim()
        if (name.length < 2 || !name.any { it.isLetter() }) return null
        val words = name.split(Regex("\\s+")).filter { it.uppercase().trimEnd('.') !in titles }
        return pretty(words.joinToString(" ")).takeIf { it.isNotBlank() }
    }

    private fun money(raw: String): Long =
        Regex("""(?:₹|Rs\.?|INR)?\s*(\d[\d,]*(?:\.\d{1,2})?)""").find(raw)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
            ?.let { kotlin.math.round(it * 100).toLong() } ?: 0L

    /** "KARNATAKA EXP" → "Karnataka Exp"; short codes without vowels ("KSR", "JN", "PVR") stay in capitals. */
    private fun pretty(s: String): String {
        if (s.any { it.isLowerCase() }) return s.trim()
        return s.trim().split(Regex("\\s+")).joinToString(" ") { w ->
            if (w.length <= 4 && w.all { it.isLetter() } && w.none { it in "AEIOU" }) w else w.lowercase().replaceFirstChar { it.uppercase() }
        }
    }

    // ---------- putting it together ----------

    /**
     * Reads [text] and the [codes] found on the picture: the most certain reading of each part wins.
     * An AI's JSON answer counts as certain too, since it was asked for exactly these parts.
     */
    fun read(text: String, codes: List<Pair<String, String>>, id: Long, nowMillis: Long, today: Long): TicketRead {
        Tickets.fromAi(text, id, nowMillis)?.let { return TicketRead(it, filled(it), "an AI's answer") }
        var ticket = Tickets.read(text, id, nowMillis)
        val sure = mutableSetOf<TicketField>()
        val from = mutableListOf<String>()
        if (text.isNotBlank()) {
            val l = labelled(text)
            ticket = over(ticket, l.ticket, l.sure)
            sure += l.sure
            if (l.sure.isNotEmpty()) from += l.source
            ticket = unlabelled(ticket, text)
        }
        // Codes last, so they win: a boarding pass's barcode is the airline's own record.
        val read = codes.mapNotNull { (code, format) -> fromCode(code, today)?.let { Triple(code, format, it) } }
            .sortedBy { (_, _, r) -> if (r.source.contains("boarding")) 1 else 0 }
        for ((_, _, r) in read) {
            ticket = over(ticket, r.ticket, r.sure)
            sure += r.sure
            from += r.source
        }
        val keep = read.lastOrNull()?.let { it.first to it.second } ?: codes.firstOrNull()
        if (keep != null) ticket = ticket.copy(code = keep.first, codeFormat = keep.second)
        val source = from.distinct().let { s ->
            if (s.isEmpty()) "the words on it" else s.joinToString(" and ")
        }
        return TicketRead(ticket.copy(id = id, createdAtMillis = nowMillis, raw = text.ifBlank { keep?.first.orEmpty() }), sure, source)
    }

    private val busType = Regex("""\b(?:a/?c|non[\s-]?a/?c|sleeper|seater|semi[\s-]?sleeper|volvo|multi[\s-]?axle|scania|bharat\s?benz)\b|\(\d\s?\+\s?\d\)""", RegexOption.IGNORE_CASE)
    private val operatorWords = Regex("""\b(?:travels|tours|tours\s*&\s*travels|roadways|transports?|bus(?:es)?|[a-z]?srtc|smartbus|intrcity|zingbus|nuego|freshbus)\b""", RegexOption.IGNORE_CASE)
    private val stayWords = Regex("""\b(?:hostels?|hotel|resort|inn|homestay|villa|guest\s?house|backpackers|lodge|stays|zostel|gostops|hosteller|madpackers|moustache|treebo|fabhotel|oyo|camp|cottage)\b""", RegexOption.IGNORE_CASE)
    private val notAName = Regex("""confirm|booking|thank|your |receipt|invoice|details|ticket|policy|cancel|http|www\.|@""", RegexOption.IGNORE_CASE)

    /**
     * Bus and hostel screenshots name the operator or the place on a line of its own with no label: "SRS Travels",
     * "Zostel Goa (Anjuna)". The kind of bus ("A/C Sleeper (2+1)") is its class, not its name.
     */
    internal fun unlabelled(t: Ticket, text: String): Ticket {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() && ':' !in it && it.length <= 50 && !notAName.containsMatchIn(it) && Tickets.dates(it).isEmpty() }
        var out = t
        when (t.kind) {
            TicketKind.BUS -> {
                if (busType.containsMatchIn(out.title) && !operatorWords.containsMatchIn(out.title)) {
                    out = out.copy(travelClass = out.travelClass.ifBlank { out.title }, title = "")
                }
                if (out.travelClass.isBlank()) lines.firstOrNull { busType.containsMatchIn(it) && !operatorWords.containsMatchIn(it) }?.let { out = out.copy(travelClass = it) }
                if (out.title.isBlank()) {
                    lines.firstOrNull { operatorWords.containsMatchIn(it) && it.split(' ').size >= 2 && !isKnownLabel(it) && !Regex("""\bredbus|abhibus\b""", RegexOption.IGNORE_CASE).containsMatchIn(it) }
                        ?.let { out = out.copy(title = pretty(it)) }
                }
            }
            TicketKind.STAY -> if (out.title.isBlank()) {
                lines.firstOrNull { stayWords.containsMatchIn(it) && it.split(' ').size >= 2 && !isKnownLabel(it) && !Regex("""\b\d+\s*(?:bed|beds|night|nights|guest|guests)\b""", RegexOption.IGNORE_CASE).containsMatchIn(it) }
                    ?.let { out = out.copy(title = it) }
            }
            else -> {}
        }
        // "Arrives 06:15" with no day: the same day, or the next one when it's earlier than leaving (an overnight bus).
        if (out.endDay == null && out.endMinute != null && out.startDay != null && out.kind != TicketKind.STAY) {
            out = out.copy(endDay = out.startDay!! + if (out.endMinute!! < (out.startMinute ?: 0)) 1 else 0)
        }
        return out
    }

    /** [base] with the [fields] of [top] laid over it. */
    private fun over(base: Ticket, top: Ticket, fields: Set<TicketField>): Ticket {
        var t = base
        for (f in fields) t = when (f) {
            TicketField.KIND -> t.copy(kind = top.kind)
            TicketField.TITLE -> t.copy(title = top.title)
            TicketField.FROM -> t.copy(from = top.from.ifBlank { t.from.takeIf { top.fromCode.isBlank() }.orEmpty() }, fromCode = top.fromCode)
            TicketField.TO -> t.copy(to = top.to.ifBlank { t.to.takeIf { top.toCode.isBlank() }.orEmpty() }, toCode = top.toCode)
            TicketField.START -> t.copy(startDay = top.startDay, startMinute = top.startMinute ?: t.startMinute.takeIf { t.startDay == top.startDay })
            TicketField.END -> t.copy(endDay = top.endDay ?: t.endDay, endMinute = top.endMinute ?: t.endMinute)
            TicketField.REF -> t.copy(ref = top.ref, refLabel = top.refLabel.ifBlank { t.refLabel })
            TicketField.SEAT -> t.copy(seat = top.seat)
            TicketField.CLASS -> t.copy(travelClass = top.travelClass)
            TicketField.PASSENGERS -> t.copy(passengers = top.passengers)
            TicketField.AMOUNT -> t.copy(amountMinor = top.amountMinor)
        }
        if (top.note.isNotBlank() && top.note !in t.note) t = t.copy(note = listOf(t.note, top.note).filter { it.isNotBlank() }.joinToString(" · "))
        return t
    }

    /** The parts of [t] that have something in them. */
    fun filled(t: Ticket): Set<TicketField> = buildSet {
        if (t.kind != TicketKind.OTHER) add(TicketField.KIND)
        if (t.title.isNotBlank()) add(TicketField.TITLE)
        if (t.from.isNotBlank() || t.fromCode.isNotBlank()) add(TicketField.FROM)
        if (t.to.isNotBlank() || t.toCode.isNotBlank()) add(TicketField.TO)
        if (t.startDay != null) add(TicketField.START)
        if (t.endDay != null || t.endMinute != null) add(TicketField.END)
        if (t.ref.isNotBlank()) add(TicketField.REF)
        if (t.seat.isNotBlank()) add(TicketField.SEAT)
        if (t.travelClass.isNotBlank()) add(TicketField.CLASS)
        if (t.passengers.isNotEmpty()) add(TicketField.PASSENGERS)
        if (t.amountMinor > 0L) add(TicketField.AMOUNT)
    }

    // ---------- catching what can't be right ----------

    /** What looks wrong on [t], to fix before keeping it: each part with a short reason. */
    fun problems(t: Ticket, today: Long): Map<TicketField, String> = buildMap {
        val stayOrShow = t.kind == TicketKind.STAY || t.kind == TicketKind.EVENT
        when {
            t.startDay == null -> put(TicketField.START, if (t.kind == TicketKind.STAY) "Add the check-in day" else "Add the day")
            t.startDay < today - 400 || t.startDay > today + 730 -> put(TicketField.START, "This day looks off")
        }
        val start = t.startDay?.let { it * 1440 + (t.startMinute ?: 0) }
        val end = t.endDay?.let { it * 1440 + (t.endMinute ?: 1439) }
        if (start != null && end != null && end < start) put(TicketField.END, if (t.kind == TicketKind.STAY) "Check-out is before check-in" else "Arrives before it leaves")
        if (t.ref.isBlank()) put(TicketField.REF, "Add the ${t.refLabel.ifBlank { if (t.kind == TicketKind.TRAIN || t.kind == TicketKind.FLIGHT) "PNR" else "booking ID" }}")
        else when {
            t.kind == TicketKind.TRAIN && t.refLabel == "PNR" && !Regex("""^\d{10}$""").matches(t.ref) -> put(TicketField.REF, "A train PNR is 10 digits")
            t.kind == TicketKind.FLIGHT && t.refLabel == "PNR" && !Regex("""^[A-Z0-9]{5,8}$""").matches(t.ref) -> put(TicketField.REF, "An airline PNR is about 6 letters and numbers")
        }
        if (!stayOrShow) {
            if (t.fromCode.isNotBlank() && t.fromCode == t.toCode) put(TicketField.TO, "From and to are the same")
            if (t.kind == TicketKind.FLIGHT) {
                if (t.fromCode.isNotBlank() && !Regex("""^[A-Z]{3}$""").matches(t.fromCode)) put(TicketField.FROM, "An airport code is 3 letters")
                if (t.toCode.isNotBlank() && !Regex("""^[A-Z]{3}$""").matches(t.toCode)) put(TicketField.TO, "An airport code is 3 letters")
            }
            if (t.from.isBlank() && t.fromCode.isBlank()) if (TicketField.FROM !in this) put(TicketField.FROM, "Where does it leave from?")
            if (t.to.isBlank() && t.toCode.isBlank()) if (TicketField.TO !in this) put(TicketField.TO, "Where does it go?")
        }
    }
}
