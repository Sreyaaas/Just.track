package com.justtrack.app.domain

import kotlinx.serialization.Serializable

/**
 * When the tickets wallet speaks up, and what it says. All times are local "minutes since 1970" (a ticket's day
 * times 1440 plus its minute), so this stays free of time zones; the phone turns them into alarms.
 */
object TicketAlerts {
    /** What the person picked in Settings → Ticket reminders. */
    @Serializable
    data class Settings(
        val on: Boolean = true,
        /** The evening before: "Tomorrow: bus to Manali at 21:15". */
        val dayBefore: Boolean = true,
        val dayBeforeMinute: Int = 20 * 60,
        /** Time to leave, this long before it goes. */
        val leaveBy: Boolean = true,
        val flightLead: Int = 180,
        val trainLead: Int = 60,
        val busLead: Int = 60,
        val eventLead: Int = 60,
        /** Stays: the morning of check-in and of check-out. */
        val stays: Boolean = true,
        val stayMorningMinute: Int = 9 * 60,
        /** Shows: the morning of the show too, when it starts late. */
        val showDay: Boolean = false,
    ) {
        fun lead(kind: TicketKind): Int = when (kind) {
            TicketKind.FLIGHT -> flightLead
            TicketKind.TRAIN -> trainLead
            TicketKind.BUS -> busLead
            TicketKind.EVENT -> eventLead
            else -> 60
        }
    }

    enum class Kind { DAY_BEFORE, LEAVE, CHECK_IN, CHECK_OUT }

    /** One reminder. [key] stays the same for the same ticket and moment, so it's shown once. */
    data class Alert(val ticketId: Long, val at: Long, val kind: Kind, val title: String, val text: String) {
        val key: String get() = "$ticketId:${kind.name}:$at"
    }

    const val DAY = 1440L

    /** Every reminder still to come for [tickets], soonest first. [now] is local minutes since 1970. */
    fun plan(tickets: List<Ticket>, settings: Settings, now: Long): List<Alert> {
        if (!settings.on) return emptyList()
        return tickets.flatMap { alertsFor(it, settings) }.filter { it.at > now - 1 }
            // Two bookings on the same bus: one reminder, not two alike.
            .groupBy { Triple(it.at, it.kind, it.title) }.values.map { same -> if (same.size == 1) same[0] else same[0].copy(text = same[0].text + " · and ${same.size - 1} more booking${if (same.size > 2) "s" else ""}") }
            .sortedBy { it.at }
    }

    internal fun alertsFor(t: Ticket, s: Settings): List<Alert> {
        val day = t.startDay ?: return emptyList()
        val start = t.startMinute?.let { day * DAY + it }
        val what = what(t)
        val out = mutableListOf<Alert>()
        when (t.kind) {
            TicketKind.STAY -> if (s.stays) {
                val inAt = t.startMinute?.let { " from ${Tickets.time(it)}" }.orEmpty()
                out += Alert(t.id, day * DAY + s.stayMorningMinute, Kind.CHECK_IN, "Check in today: $what", listOfNotNull("Check-in$inAt", rooms(t), t.ref.takeIf { it.isNotBlank() }?.let { "${t.refLabel.ifBlank { "Booking" }} $it" }, t.place.ifBlank { null }).joinToString(" · "))
                t.endDay?.let { end ->
                    val outBy = t.endMinute?.let { " by ${Tickets.time(it)}" }.orEmpty()
                    out += Alert(t.id, end * DAY + s.stayMorningMinute, Kind.CHECK_OUT, "Check out today: $what", "Check-out$outBy. Pack up and leave nothing behind.")
                }
            }
            else -> {
                val time = t.startMinute?.let { Tickets.time(it) }
                if (s.dayBefore) {
                    val text = listOfNotNull(time?.let { "${verb(t)} $it" }, from(t), seats(t), t.ref.takeIf { it.isNotBlank() }?.let { "${t.refLabel.ifBlank { "Ref" }} $it" }).joinToString(" · ")
                    out += Alert(t.id, (day - 1) * DAY + s.dayBeforeMinute, Kind.DAY_BEFORE, "Tomorrow: $what", text)
                }
                if (t.kind == TicketKind.EVENT && s.showDay && start != null && t.startMinute!! >= 12 * 60) {
                    out += Alert(t.id, day * DAY + 10 * 60, Kind.DAY_BEFORE, "Today: $what at ${time.orEmpty()}", listOfNotNull(from(t), seats(t)).joinToString(" · "))
                }
                if (s.leaveBy && start != null) {
                    val lead = s.lead(t.kind)
                    val title = if (t.kind == TicketKind.EVENT) "$what starts in ${span(lead)}" else "Time to leave: $what"
                    val text = listOfNotNull("${verb(t)} $time", from(t), seats(t), if (t.code.isNotBlank()) "Tap for the QR" else null).joinToString(" · ")
                    out += Alert(t.id, start - lead, Kind.LEAVE, title, text)
                }
            }
        }
        return out
    }

    /** "Bus Delhi → Manali", "Flight BLR → AGR", "Spider-Man at PVR Aura", "Zostel Old Manali". */
    fun what(t: Ticket): String {
        val a = t.fromCode.ifBlank { Tickets.short(t.from) }
        val b = t.toCode.ifBlank { Tickets.short(t.to) }
        return when (t.kind) {
            TicketKind.STAY -> t.title.ifBlank { Tickets.short(t.place) }.ifBlank { "your stay" }
            TicketKind.EVENT -> t.title.ifBlank { "your show" }
            else -> if (a.isNotBlank() || b.isNotBlank()) "${t.kind.label} ${a.ifBlank { "?" }} → ${b.ifBlank { "?" }}" else t.title.ifBlank { t.kind.label }
        }
    }

    private fun verb(t: Ticket) = when (t.kind) {
        TicketKind.FLIGHT -> "Takes off"
        TicketKind.EVENT -> "Starts"
        else -> "Leaves"
    }

    private fun from(t: Ticket): String? = when (t.kind) {
        TicketKind.EVENT -> t.place.ifBlank { null }?.let { Tickets.short(it) }
        TicketKind.BUS -> (t.address.ifBlank { t.from }).ifBlank { null }?.let { "from ${Tickets.short(it)}" }
        else -> t.from.ifBlank { t.fromCode }.ifBlank { null }?.let { "from ${Tickets.short(it)}" }
    }

    private fun seats(t: Ticket): String? = t.seat.ifBlank { null }?.let { if (',' in it) "Seats $it" else "Seat $it" }
    private fun rooms(t: Ticket): String? = t.rooms.takeIf { it > 0 }?.let { "$it room${if (it == 1) "" else "s"}" }
    private fun span(min: Int) = if (min % 60 == 0) "${min / 60} hour${if (min == 60) "" else "s"}" else "$min min"
}

/** A trip's tickets laid out day by day: what leaves, lands, checks in and starts, in order. */
object TripTimeline {
    /** "zingbus plus · Seats 36, 35" and "zingbus plus · Seats 31, 32" → "zingbus plus · Seats 36, 35, 31, 32". */
    private fun merged(details: List<String>): String {
        val seats = details.flatMap { d -> Regex("""Seats? ([^·]+)""").find(d)?.groupValues?.get(1)?.split(',')?.map { it.trim() }.orEmpty() }.filter { it.isNotEmpty() }.distinct()
        val rest = details.map { it.replace(Regex("""\s*·?\s*Seats? [^·]+"""), "").trim(' ', '·') }.filter { it.isNotEmpty() }.distinct()
        return (rest + listOfNotNull(seats.takeIf { it.isNotEmpty() }?.let { if (it.size == 1) "Seat ${it[0]}" else "Seats ${it.joinToString(", ")}" })).joinToString(" · ")
    }

    enum class Step { LEAVE, ARRIVE, CHECK_IN, CHECK_OUT, SHOW }
    data class Item(val ticketId: Long, val minute: Int?, val step: Step, val kind: TicketKind, val title: String, val detail: String)
    data class Day(val day: Long, val items: List<Item>)

    fun of(tickets: List<Ticket>): List<Day> {
        val items = mutableListOf<Pair<Long, Item>>()
        for (t in tickets) {
            val day = t.startDay ?: continue
            when (t.kind) {
                TicketKind.STAY -> {
                    val name = t.title.ifBlank { Tickets.short(t.place) }.ifBlank { "Stay" }
                    val nights = t.endDay?.let { it - day }?.takeIf { it > 0 }?.let { "$it night${if (it == 1L) "" else "s"}" }
                    items += day to Item(t.id, t.startMinute, Step.CHECK_IN, t.kind, "Check in · $name", listOfNotNull(nights, Tickets.short(t.place).takeIf { it.isNotBlank() && it != name }).joinToString(" · "))
                    t.endDay?.let { items += it to Item(t.id, t.endMinute, Step.CHECK_OUT, t.kind, "Check out · $name", "") }
                }
                TicketKind.EVENT -> items += day to Item(t.id, t.startMinute, Step.SHOW, t.kind, t.title.ifBlank { "Show" }, listOfNotNull(Tickets.short(t.place).ifBlank { null }, t.seat.ifBlank { null }?.let { "Seats $it" }).joinToString(" · "))
                else -> {
                    items += day to Item(t.id, t.startMinute, Step.LEAVE, t.kind, TicketAlerts.what(t), listOfNotNull(t.title.takeIf { it.isNotBlank() && it != TicketAlerts.what(t) }, t.seat.ifBlank { null }?.let { if (',' in it) "Seats $it" else "Seat $it" }).joinToString(" · "))
                    val to = t.toCode.ifBlank { Tickets.short(t.to) }
                    // Arriving the same day shows under that day; landing past midnight with no date given, on the next.
                    val endDay = t.endDay ?: t.endMinute?.let { e -> if (t.startMinute != null && e < t.startMinute) day + 1 else day }
                    if (endDay != null && to.isNotBlank()) items += endDay to Item(t.id, t.endMinute, Step.ARRIVE, t.kind, "Arrive $to", Tickets.short(t.to).takeIf { it != to }.orEmpty())
                }
            }
        }
        return items.groupBy({ it.first }, { it.second }).entries.sortedBy { it.key }.map { (d, all) ->
            // Two bookings on the same bus or show are one line, with everyone's seats.
            val list = all.groupBy { Triple(it.minute, it.step, it.title) }.values.map { same ->
                if (same.size == 1) same[0] else same[0].copy(detail = merged(same.map { it.detail }))
            }
            // Untimed things (a check-in with no hour) go first; check-out before the day's travel.
            Day(d, list.sortedWith(compareBy<Item> { it.minute ?: if (it.step == Step.CHECK_OUT) -1 else 0 }.thenBy { it.step.ordinal }))
        }
    }
}
