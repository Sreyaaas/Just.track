package com.justtrack.app.domain

import kotlinx.datetime.LocalDate

/** The parts of a ticket that can be read, and so marked as read for certain or only guessed. */
enum class TicketField { KIND, TITLE, FROM, TO, START, END, REF, SEAT, CLASS, PASSENGERS, AMOUNT, ADDRESS, PHONE }

/**
 * A ticket as read. [sure] are the parts read for certain, from its barcode or a labelled line like
 * "PNR: 4512345678"; everything else on it was guessed and needs a look. [source] says what it was read from.
 */
data class TicketRead(val ticket: Ticket, val sure: Set<TicketField>, val source: String, val leg: Int = 0, val legs: Int = 1) {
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
    fun boardingPass(code: String, today: Long): Ticket? = boardingPassLegs(code, today).let { legs ->
        val first = legs.firstOrNull() ?: return null
        val others = legs.drop(1).joinToString("; ") { "${it.title.split(' ').takeLast(2).joinToString(" ")} ${it.fromCode} → ${it.toCode}" }
        if (others.isEmpty()) first else first.copy(note = "Then $others")
    }

    /** Every flight on a boarding pass's barcode: a pass for a connection carries each leg. */
    fun boardingPassLegs(code: String, today: Long): List<Ticket> {
        if (code.length < 60 || code[0] != 'M' || !code[1].isDigit()) return emptyList()
        val name = passName(code.substring(2, 22))
        val read = mutableListOf<Leg>()
        var at = 23
        repeat(code[1].digitToInt().coerceAtLeast(1)) {
            if (at + 37 > code.length) return@repeat
            val leg = leg(code, at, today) ?: return if (read.isEmpty()) emptyList() else read.map { legTicket(it, name) }
            read += leg
            at += 37 + (code.substring(at + 35, at + 37).toIntOrNull(16) ?: 0)
        }
        return read.map { legTicket(it, name) }
    }

    private fun legTicket(l: Leg, name: String) = Ticket(
        id = 0L, kind = TicketKind.FLIGHT,
        title = listOf(TravelCodes.airlines[l.carrier].orEmpty(), "${l.carrier} ${l.flight}").filter { it.isNotBlank() }.joinToString(" "),
        from = TravelCodes.airports[l.from].orEmpty(), fromCode = l.from, to = TravelCodes.airports[l.to].orEmpty(), toCode = l.to,
        startDay = l.day, ref = l.pnr, refLabel = "PNR", seat = l.seat, travelClass = TravelCodes.cabin(l.cabin),
        passengers = listOfNotNull(name.takeIf { it.isNotBlank() }),
    )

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
        ADDRESS, PHONE, COUNT, ROOMS,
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
        Slot.ADDRESS to listOf("Hotel Address", "Property Address", "Venue Address", "Boarding Address", "Boarding Point Address", "Pickup Address",
            "Address", "Location", "Locality", "Area", "Landmark"),
        Slot.PHONE to listOf("Hotel Phone", "Hotel Contact", "Hotel Contact Number", "Property Contact", "Property Phone", "Operator Contact",
            "Bus Contact", "Bus Contact Number", "Conductor Number", "Conductor Contact", "Driver Number", "Driver Contact", "Contact Number",
            "Contact No", "Contact", "Helpline", "Reception", "Phone", "Phone Number", "Tel", "Telephone"),
        Slot.COUNT to listOf("No. of Passengers", "Number of Passengers", "Total Passengers", "Passengers", "No. of Seats", "Number of Seats",
            "Total Seats", "No. of Tickets", "Number of Tickets", "Tickets", "Quantity", "Qty", "No. of Guests", "Number of Guests", "Guests",
            "Travellers", "No. of Travellers", "Pax", "Adults"),
        Slot.ROOMS to listOf("No. of Rooms", "Number of Rooms", "Rooms", "Room(s)"),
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
            // "Passengers: Asha Rao, Ravi Kumar" names them; "Passengers: 4" counts them.
            if (slot == Slot.COUNT && value.trim().firstOrNull()?.isLetter() == true) {
                value.split(',', ';', '&').mapNotNull { person(it) }.forEach { if (it !in passengers) passengers += it }; continue
            }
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
        // A show's venue is where it is; a stay's "From" is rarely printed, so its address goes on its own line.
        val address = listOf(venue, v(Slot.ADDRESS)).map { it.trim().trimEnd(',') }.filter { it.isNotBlank() }.distinct()
            .fold(listOf<String>()) { acc, s -> if (acc.any { s in it }) acc else acc.filterNot { it in s } + s }.joinToString(", ").take(160)
        if (address.isNotBlank()) sure += TicketField.ADDRESS
        val phone = phoneIn(v(Slot.PHONE)) ?: v(Slot.PHONE).takeIf { it.count(Char::isDigit) in 6..15 }?.take(20).orEmpty()
        if (phone.isNotBlank()) sure += TicketField.PHONE
        val count = Regex("""\d{1,2}""").find(v(Slot.COUNT))?.value?.toInt()?.takeIf { it in 1..12 } ?: 0
        val rooms = Regex("""\d{1,2}""").find(v(Slot.ROOMS))?.value?.toInt()?.takeIf { it in 1..20 } ?: 0
        // Seats in a row ("L4, L5, L6") go one each to the people named, in order.
        val seats = splitSeats(seat)
        val travellers = when {
            passengers.size > 1 && seats.size == passengers.size -> passengers.zip(seats) { n, s -> Traveller(n, s) }
            passengers.isEmpty() && seats.size > 1 -> seats.map { Traveller(seat = it) }
            else -> passengers.map { Traveller(it) }
        }.let { pad(it, count, seats) }
        if (travellers.size > 1) sure += TicketField.PASSENGERS
        val ticket = Ticket(
            id = 0L, kind = kind ?: TicketKind.OTHER, title = title,
            from = from, fromCode = fromCode, to = to, toCode = toCode,
            startDay = startDay, startMinute = startTime, endDay = endDay, endMinute = endTime,
            ref = ref, refLabel = refLabel, seat = seat, travelClass = travelClass, passengers = passengers.take(12),
            amountMinor = amount, note = note, travellers = travellers.take(12), address = if (placeIsVenue || kind == TicketKind.BUS) address else "",
            phone = phone, rooms = rooms,
        )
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

    /** "L4, L5, L6" or "L4/L5" → each seat; one seat, or a train berth like "S5 · 41 · Middle", stays whole. */
    internal fun splitSeats(seat: String): List<String> {
        if ('·' in seat) return listOfNotNull(seat.trim().takeIf { it.isNotEmpty() })
        val parts = seat.split(Regex("""\s*[,;&]\s*|\s+and\s+|\s*/\s*(?=[A-Z]{0,2}\d)""")).map { it.trim() }.filter { it.isNotEmpty() }
        return if (parts.size > 1 && parts.all { it.length <= 8 }) parts else listOfNotNull(seat.trim().takeIf { it.isNotEmpty() })
    }

    /** Fills up to [count] people when the booking says how many but names fewer, with any seats not yet given out. */
    private fun pad(people: List<Traveller>, count: Int, seats: List<String>): List<Traveller> {
        if (count <= people.size) return people
        val spare = seats.drop(people.size)
        return people + (people.size until count).map { i -> Traveller(seat = spare.getOrNull(i - people.size).orEmpty()) }
    }

    private val phoneRx = Regex("""(?<![\d])(?:\+?91[\s-]?|0)?[6-9]\d{4}[\s-]?\d{5}(?![\d])|(?<![\d])0\d{2,4}[\s-]?\d{6,8}(?![\d])|(?<![\d])1800[\s-]?\d{3}[\s-]?\d{3,4}(?![\d])""")

    private fun phoneIn(raw: String): String? = phoneRx.find(raw)?.value?.trim()

    private val genderRx = "(M|F|Male|Female|Other|T|Transgender)"
    private val seatToken = Regex("""^(?:Seat\s*(?:No\.?)?\s*[:\-]?\s*)?([A-Z]{0,2}\d{1,3}[A-Z]?)\b""", RegexOption.IGNORE_CASE)

    /**
     * Rows of people as tickets print them: IRCTC's "1. ASHA RAO 28 F CNF/S5/41/LOWER", a bus app's
     * "Asha Rao  28  F  L4", or "Asha Rao (28, F) - Seat L4". Each with their own seat and status.
     */
    internal fun travellerRows(text: String): List<Traveller> {
        val row = Regex("""^\s*(?:\d{1,2}[.)]?\s+|Passenger\s*\d{1,2}\s*[:\-]?\s*)?([A-Za-z][A-Za-z .']{1,40}?)\s*[,|]?\s+(\d{1,3})\s*(?:yrs?|years)?\s*[,/|]?\s*$genderRx\b[\s,|]*(.*)$""", RegexOption.IGNORE_CASE)
        val paren = Regex("""^\s*(?:\d{1,2}[.)]\s*)?([A-Za-z][A-Za-z .']{1,40}?)\s*\(\s*(\d{1,3})\s*(?:yrs?)?\s*[,/]\s*$genderRx\s*\)\s*[-–:,|]?\s*(.*)$""", RegexOption.IGNORE_CASE)
        return text.lines().map { it.replace('\t', ' ').replace(Regex("""\s{2,}"""), "  ").trim() }.mapNotNull { line ->
            val m = paren.find(line) ?: row.find(line) ?: return@mapNotNull null
            val name = person(m.groupValues[1]) ?: return@mapNotNull null
            if (isKnownLabel(m.groupValues[1]) || name.split(' ').any { it.lowercase() in setOf("total", "seat", "age", "date", "fare") }) return@mapNotNull null
            val age = m.groupValues[2]; val gender = m.groupValues[3].first().uppercase()
            val rest = m.groupValues[4].trim()
            // IRCTC prints the booking status, then the current one: the last says where they are now.
            val statuses = Regex("""\b(?:CNF|RAC|WL|RLWL|PQWL|GNWL|TQWL|CAN|Confirmed)\b[^\s]*(?:\s*/\s*[^\s]+)*""", RegexOption.IGNORE_CASE).findAll(rest).map { it.value }.toList()
            val now = statuses.lastOrNull().orEmpty()
            val seat = if (now.isNotBlank()) seatOf(now, "", "") else seatToken.find(rest)?.groupValues?.get(1)?.uppercase().orEmpty()
            val status = now.substringBefore('/').trim().uppercase().let { s ->
                when { s.isBlank() -> ""; s == "CONFIRMED" || s == "CNF" -> "Confirmed"; "WL" in s -> "Waitlist"; s == "RAC" -> "RAC"; s == "CAN" -> "Cancelled"; else -> s }
            }
            Traveller(name, seat.removePrefix("Waitlist ").let { if (status == "Waitlist") "" else seat }, listOf("$age $gender", status, if (status == "Waitlist") seat else "").filter { it.isNotBlank() }.joinToString(" · "))
        }.distinctBy { it.name }.take(12)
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
            ticket = unlabelled(ticket, text, today)
            // Rows of people with age and gender are as sure as labels: they're only printed for the people on it.
            val rows = travellerRows(text)
            if (rows.isNotEmpty() && rows.size >= ticket.people.size) {
                val seats = splitSeats(ticket.seat)
                val seated = if (rows.all { it.seat.isBlank() } && seats.size == rows.size) rows.zip(seats) { r, s -> r.copy(seat = s) } else rows
                ticket = ticket.copy(travellers = seated)
                sure += TicketField.PASSENGERS
                if (seated.any { it.seat.isNotBlank() }) sure += TicketField.SEAT
            }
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
        return TicketRead(Tickets.settle(ticket.copy(id = id, createdAtMillis = nowMillis, raw = text.ifBlank { keep?.first.orEmpty() })), sure, source)
    }

    private val busType = Regex("""\b(?:a/?c|non[\s-]?a/?c|sleeper|seater|semi[\s-]?sleeper|volvo|multi[\s-]?axle|scania|bharat\s?benz)\b|\(\d\s?\+\s?\d\)""", RegexOption.IGNORE_CASE)
    private val operatorWords = Regex("""\b(?:travels|tours|tours\s*&\s*travels|roadways|transports?|bus(?:es)?|[a-z]?srtc|smartbus|intrcity|zingbus|nuego|freshbus)\b""", RegexOption.IGNORE_CASE)
    private val stayWords = Regex("""\b(?:hostels?|hotel|resort|inn|homestay|villa|guest\s?house|backpackers|lodge|stays|zostel|gostops|hosteller|madpackers|moustache|treebo|fabhotel|oyo|camp|cottage)\b""", RegexOption.IGNORE_CASE)
    private val notAName = Regex("""confirm|booking|thank|your |receipt|invoice|details|ticket|policy|cancel|http|www\.|@""", RegexOption.IGNORE_CASE)

    /**
     * Bus and hostel screenshots name the operator or the place on a line of its own with no label: "SRS Travels",
     * "Zostel Goa (Anjuna)". The kind of bus ("A/C Sleeper (2+1)") is its class, not its name.
     */
    internal fun unlabelled(t: Ticket, text: String, today: Long = 0L): Ticket = bare(more(bare(t, text), text, today), text)

    private val addressWords = Regex("""\b(?:road|rd|street|st|nagar|layout|colony|sector|block|cross|main|lane|marg|near|opp|behind|beach|village|taluk|district|mall|complex|tower|floor|phase|stage|circle|chowk|bazaar|market|highway|nh\s?\d+)\b\.?""", RegexOption.IGNORE_CASE)
    private val pin = Regex("""\b[1-9]\d{2}\s?\d{3}\b""")
    private const val MONTHS = "(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*"

    /**
     * What screenshots leave unlabelled: the address under a hotel's name, its phone, how many people
     * ("2 Adults, 1 Child", "4 seats"), rooms, and days printed without a year ("Sat, 14 Mar").
     */
    private fun more(t: Ticket, text: String, today: Long): Ticket {
        var out = t
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        // A seat or room has a number in it; words there are a room type at best ("Deluxe Double"), or the next line ("Pay at hotel").
        if (out.seat.isNotBlank() && out.seat.none(Char::isDigit) && !out.seat.startsWith("Waitlist") && out.travellers.isEmpty()) {
            val roomType = out.kind == TicketKind.STAY && Regex("""room|suite|dorm|bed|deluxe|standard|twin|double|single|king|queen|villa|cottage|tent|private""", RegexOption.IGNORE_CASE).containsMatchIn(out.seat)
            out = out.copy(seat = "", travelClass = if (roomType && out.travelClass.isBlank()) out.seat else out.travelClass)
        }
        // The address: a line with a PIN code or street words, joined to the line before it when that one is part of it too.
        if (out.place.isBlank() && (out.kind == TicketKind.STAY || out.kind == TicketKind.EVENT)) {
            val i = lines.indexOfFirst { l ->
                val bare = l.substringAfter(':').trim()
                (pin.containsMatchIn(bare) || (addressWords.containsMatchIn(bare) && ',' in bare)) && Tickets.dates(bare).isEmpty() &&
                    !Regex("""₹|Rs\.?\s?\d|INR|PNR|booking|ticket|\d{1,2}:\d{2}""", RegexOption.IGNORE_CASE).containsMatchIn(bare) && phoneRx.find(bare)?.value?.length != bare.length
            }
            if (i >= 0) {
                // Addresses run over two or three lines: take the lines around it that read like one too.
                fun part(l: String?) = l != null && l.trim() != out.title && ':' !in l && Tickets.dates(l).isEmpty() && l.length <= 80 &&
                    !Regex("""₹|Rs\.?\s?\d|INR|PNR|booking|ticket|check|call|\d{1,2}:\d{2}|adults?|guests?""", RegexOption.IGNORE_CASE).containsMatchIn(l) &&
                    (pin.containsMatchIn(l) || addressWords.containsMatchIn(l) || ',' in l)
                var address = lines[i].let { if (':' in it && isKnownLabel(it.substringBefore(':'))) it.substringAfter(':') else it }.trim()
                if (part(lines.getOrNull(i - 1))) address = "${lines[i - 1].trim()}, $address"
                var j = i + 1
                while (j <= i + 2 && part(lines.getOrNull(j))) { address = "$address, ${lines[j].trim()}"; j++ }
                out = out.copy(address = address.replace(Regex("""(?:\s*,)+\s*"""), ", ").trim(' ', ',').take(160))
            }
        }
        // A phone printed beside "call", "contact" or "reception", never the traveller's own "mobile".
        if (out.phone.isBlank() && out.kind != TicketKind.FLIGHT && out.kind != TicketKind.TRAIN) {
            lines.firstOrNull { Regex("""call|contact|phone|tel\b|reception|helpline|whatsapp|conductor|driver""", RegexOption.IGNORE_CASE).containsMatchIn(it) &&
                !Regex("""your|registered|customer|mobile no|email""", RegexOption.IGNORE_CASE).containsMatchIn(it) }
                ?.let { phoneIn(it) }?.let { out = out.copy(phone = it) }
        }
        // How many: "2 Adults, 1 Child", "4 seats", "x4 tickets".
        val kids = Regex("""\b(\d{1,2})\s*(adults?|child(?:ren)?|kids?|infants?)\b""", RegexOption.IGNORE_CASE).findAll(text).sumOf { it.groupValues[1].toInt() }
        val heads = kids.takeIf { it > 0 } ?: Regex("""\b(\d{1,2})\s*(?:passengers?|travell?ers?|seats?|tickets?|guests?|pax|people|persons?)\b|\b(?:x|×)\s?(\d{1,2})\s*tickets?\b""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toInt() ?: 0
        if (heads in 2..12 && out.people.size < heads) out = out.copy(travellers = pad(out.people, heads, splitSeats(out.seat)))
        if (out.rooms == 0) Regex("""\b(\d{1,2})\s*rooms?\b""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.toInt()?.takeIf { it in 1..20 }?.let { out = out.copy(rooms = it) }
        if (out.kind == TicketKind.STAY && Regex("""pay\s+at\s+(?:the\s+)?(?:hotel|property|hostel|check-?in)""", RegexOption.IGNORE_CASE).containsMatchIn(text) && "Pay at" !in out.note) {
            out = out.copy(note = listOf(out.note, "Pay at the property").filter { it.isNotBlank() }.joinToString(" · "))
        }
        // Days without a year: the nearest one that isn't long gone.
        if (today > 0 && (out.startDay == null || (out.kind == TicketKind.STAY && out.endDay == null))) {
            val year = LocalDate.fromEpochDays(today.toInt()).year
            val bare = Regex("""\b(\d{1,2})(?:st|nd|rd|th)?\s+$MONTHS\b(?![\s,'\-/.]*\d{2,4}\b)|\b$MONTHS\s+(\d{1,2})(?:st|nd|rd|th)?\b(?![\s,]*\d{4}\b)""", RegexOption.IGNORE_CASE)
            val days = bare.findAll(text).mapNotNull { m ->
                val g = m.groupValues
                val (d, mon) = if (g[1].isNotEmpty()) g[1].toInt() to g[2] else g[4].toInt() to g[3]
                val mo = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec").indexOf(mon.take(3).lowercase()) + 1
                if (mo == 0) null else (year - 1..year + 1).mapNotNull { y -> runCatching { LocalDate(y, mo, d).toEpochDays().toLong() }.getOrNull() }
                    .filter { it >= today - 60 }.minOrNull()
            }.toList()
            if (out.startDay == null) days.firstOrNull()?.let { out = out.copy(startDay = it) }
            if (out.kind == TicketKind.STAY && out.endDay == null) out.startDay?.let { s -> days.firstOrNull { it > s }?.let { out = out.copy(endDay = it) } }
        }
        return out
    }

    private fun bare(t0: Ticket, text: String): Ticket {
        // A phone number or a booking number is never a name.
        val t = if (t0.title.count(Char::isDigit) * 2 > t0.title.count { !it.isWhitespace() } && t0.kind != TicketKind.TRAIN && t0.kind != TicketKind.FLIGHT) t0.copy(title = "") else t0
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

    // ---------- several journeys on one booking ----------

    private val legFields = setOf(TicketField.TITLE, TicketField.FROM, TicketField.TO, TicketField.START, TicketField.END)

    /**
     * One ticket per journey: a return trip, a connection, or a boarding pass for two flights each become
     * their own ticket, sharing what the booking says once (PNR, people, the amount). One journey reads as [read].
     */
    fun readAll(text: String, codes: List<Pair<String, String>>, id: Long, nowMillis: Long, today: Long): List<TicketRead> {
        Tickets.fromAiAll(text, id, nowMillis).takeIf { it.size > 1 }?.let { all ->
            return all.mapIndexed { i, t -> TicketRead(t.copy(createdAtMillis = nowMillis), filled(t), "an AI's answer", i, all.size) }
        }
        val base = read(text, codes, id, nowMillis, today)
        // A cinema booking shared from BookMyShow, District, PVR…: read as one, film, cinema, screen and seats.
        MovieShare.read(text, codes.map { it.first }, today)?.let { return listOf(MovieShare.over(base, it)) }
        // A boarding pass for a connection: each flight from the barcode, the rest from the booking.
        codes.firstNotNullOfOrNull { (code, _) -> boardingPassLegs(code, today).takeIf { it.size > 1 } }?.let { legs ->
            return legs.mapIndexed { i, l ->
                val t = base.ticket.copy(
                    id = id + i, title = l.title, from = l.from, fromCode = l.fromCode, to = l.to, toCode = l.toCode, startDay = l.startDay,
                    startMinute = base.ticket.startMinute.takeIf { i == 0 }, endDay = null, endMinute = null, seat = l.seat,
                    travellers = base.ticket.people.map { it.copy(seat = l.seat.takeIf { base.ticket.people.size == 1 }.orEmpty()) },
                    note = base.ticket.note.substringBefore("Then ").trim(' ', '·'), amountMinor = if (i == 0) base.ticket.amountMinor else 0L,
                )
                TicketRead(Tickets.settle(withShare(t, i, legs.size, base.ticket.amountMinor)), base.sure, base.source, i, legs.size)
            }
        }
        val parts = journeys(text)
        if (parts.size < 2) return listOf(base)
        val legs = parts.map { read(it, emptyList(), id, nowMillis, today) }
        // Each part has to be a journey of its own: somewhere to go or a day to go on.
        if (legs.count { it.ticket.startDay != null || it.ticket.fromCode.isNotBlank() || it.ticket.from.isNotBlank() } < 2) return listOf(base)
        var lastDay: Long? = null
        return legs.mapIndexed { i, r ->
            // A connection's next flight often prints no date: it's the day of the flight before, else the booking's.
            val day = r.ticket.startDay ?: lastDay ?: base.ticket.startDay
            val s = codesFor(times(r.copy(ticket = r.ticket.copy(startDay = day)), parts[i]))
            lastDay = s.endDay ?: s.startDay
            // Only what the part's own labels or rows said counts as sure; the rest of it was guessed.
            val own = r.sure.filter { it in legFields }
            var t = base.ticket.copy(
                id = id + i, title = s.title.ifBlank { base.ticket.title }, kind = if (s.kind != TicketKind.OTHER) s.kind else base.ticket.kind,
                from = s.from, fromCode = s.fromCode, to = s.to, toCode = s.toCode,
                startDay = s.startDay, startMinute = s.startMinute, endDay = s.endDay, endMinute = s.endMinute,
                amountMinor = if (i == 0) base.ticket.amountMinor else 0L,
            )
            // A part with its own PNR, seats or fare (a return train booked separately) keeps them.
            if (TicketField.REF in r.sure) t = t.copy(ref = s.ref, refLabel = s.refLabel)
            if (TicketField.SEAT in r.sure || (TicketField.PASSENGERS in r.sure && s.people.isNotEmpty())) t = t.copy(seat = s.seat, travellers = s.travellers.ifEmpty { t.travellers })
            if (TicketField.AMOUNT in r.sure) t = t.copy(amountMinor = s.amountMinor)
            val sure = (base.sure - legFields) + own + r.sure.filter { it == TicketField.REF || it == TicketField.SEAT || it == TicketField.AMOUNT }
            TicketRead(Tickets.settle(if (TicketField.AMOUNT in r.sure) t else withShare(t, i, parts.size, base.ticket.amountMinor)), sure.toSet(), base.source, i, parts.size)
        }
    }

    /** The whole booking's amount stays on the first journey, and says so. */
    private fun withShare(t: Ticket, i: Int, n: Int, total: Long): Ticket =
        if (i != 0 || total <= 0L) t else t.copy(note = listOf(t.note, "Paid for all $n journeys").filter { it.isNotBlank() }.joinToString(" · "))

    /** "BLR → BOM" read as names: airport codes are codes. */
    private fun codesFor(t: Ticket): Ticket {
        var out = t
        if (out.fromCode.isBlank() && Regex("""^[A-Z]{3}$""").matches(out.from) && out.from in TravelCodes.airports) out = out.copy(fromCode = out.from, from = TravelCodes.airports.getValue(out.from))
        if (out.toCode.isBlank() && Regex("""^[A-Z]{3}$""").matches(out.to) && out.to in TravelCodes.airports) out = out.copy(toCode = out.to, to = TravelCodes.airports.getValue(out.to))
        return out
    }

    /** "06:15 BLR → BOM 08:05": with no "arrives" label, the second time on a journey is when it gets in. */
    private fun times(r: TicketRead, part: String): Ticket {
        val t = r.ticket
        if (t.endMinute != null || t.startDay == null) return t
        val all = Tickets.times(part.replace(Regex("""\b\d{1,4}[/\-.]\d{1,2}[/\-.]\d{1,4}\b"""), " ")).map { it.second }.distinct()
        if (all.size < 2) return t
        val start = t.startMinute ?: all[0]
        val end = all.firstOrNull { it != start } ?: return t
        return t.copy(startMinute = start, endMinute = end, endDay = t.endDay ?: (t.startDay + if (end < start) 1 else 0))
    }

    private val journeyHead = Regex(
        """^\W{0,3}(?:onward|outbound|return|inbound|going|coming back|depart(?:ing|ure)?\s+(?:flight|journey|trip)|(?:journey|leg|segment|sector|trip|flight)\s*\d)\b(?!\s*(?:policy|date|ticket price|fare|:\s*\d))[^\n]{0,50}$""",
        RegexOption.IGNORE_CASE,
    )
    private val tail = Regex("""^\W{0,3}(?:passenger|traveller|fare|total|payment|baggage|cancellation|terms|booked on|booking date|important|contact|price|amount|grand total|guest)""", RegexOption.IGNORE_CASE)

    /**
     * The journeys in a booking: parts headed "Onward" and "Return" (or "Flight 1", "Leg 2"), else one part
     * per flight number when two or more different flights are on it. Fewer than two means one journey.
     */
    internal fun journeys(text: String): List<String> {
        val lines = text.lines()
        fun cut(starts: List<Int>): List<String> = starts.mapIndexed { k, s ->
            var end = starts.getOrNull(k + 1) ?: lines.size
            if (k == starts.lastIndex) (s + 1 until end).firstOrNull { tail.containsMatchIn(lines[it].trim()) }?.let { end = it }
            lines.subList(s, end).joinToString("\n")
        }
        val heads = lines.indices.filter { journeyHead.containsMatchIn(lines[it].trim()) && !lines[it].contains(Regex("""(?i)refund|cancel|policy|baggage""")) }
        if (heads.size >= 2) return cut(heads)
        // Flights by number: "6E 2134" then "6E 5021"; a route line just above a flight number belongs to it.
        val flightRx = Regex("""\b([A-Z0-9]{2})[\s-]?(\d{2,4})\b""")
        val flightAt = lines.indices.mapNotNull { i ->
            flightRx.findAll(lines[i]).firstOrNull { m -> m.groupValues[1] in TravelCodes.airlines && m.groupValues[1].any(Char::isLetter) }
                ?.let { m -> i to "${m.groupValues[1]}${m.groupValues[2].trimStart('0')}" }
        }.distinctBy { it.second }
        if (flightAt.size < 2) return emptyList()
        val route = Regex("""\b[A-Z]{3}\b\s*(?:→|->|–|-|to)\s*\b[A-Z]{3}\b""")
        val starts = flightAt.map { (i, _) ->
            var s = i
            while (s > 0 && i - s < 2 && route.containsMatchIn(lines[s - 1]) && !flightRx.findAll(lines[s - 1]).any { it.groupValues[1] in TravelCodes.airlines }) s--
            s
        }
        return cut(starts)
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
            TicketField.PASSENGERS -> t.copy(passengers = top.passengers, travellers = top.travellers)
            TicketField.ADDRESS -> t.copy(address = top.address)
            TicketField.PHONE -> t.copy(phone = top.phone)
            TicketField.AMOUNT -> t.copy(amountMinor = top.amountMinor)
        }
        if (top.note.isNotBlank() && top.note !in t.note) t = t.copy(note = listOf(t.note, top.note).filter { it.isNotBlank() }.joinToString(" · "))
        if (top.rooms > 0) t = t.copy(rooms = top.rooms)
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
        if (t.people.isNotEmpty()) add(TicketField.PASSENGERS)
        if (t.amountMinor > 0L) add(TicketField.AMOUNT)
        if (t.place.isNotBlank()) add(TicketField.ADDRESS)
        if (t.phone.isNotBlank()) add(TicketField.PHONE)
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
        else if (t.kind == TicketKind.STAY && t.endDay == null && t.startDay != null) put(TicketField.END, "Add the check-out day")
        else if (t.kind == TicketKind.STAY && t.endDay != null && t.startDay != null && t.endDay - t.startDay > 60) put(TicketField.END, "That's over two months: check the days")
        // Each person has a seat, or none do: "4 people but 3 seats" means one was missed.
        val people = t.people
        val seats = people.count { it.seat.isNotBlank() }.let { n -> if (n == 0 && people.size > 1) splitSeats(t.seat).size.takeIf { it > 1 } ?: 0 else n }
        if (people.size > 1 && seats > 0 && seats != people.size && t.kind != TicketKind.STAY) put(TicketField.PASSENGERS, "${people.size} people but $seats seats")
        val seatList = people.map { it.seat.trim().uppercase() }.filter { it.isNotEmpty() && '·' !in it }
        if (seatList.size != seatList.distinct().size) put(TicketField.SEAT, "Two people have the same seat")
        if (t.phone.isNotBlank() && t.phone.count(Char::isDigit) !in 8..13) put(TicketField.PHONE, "This number looks short")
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
