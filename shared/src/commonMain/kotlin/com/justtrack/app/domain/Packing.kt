package com.justtrack.app.domain

/** A starting packing list for a trip, from how you're getting there and how long you're away. Yours to edit after. */
object Packing {
    fun starter(kinds: Set<TicketKind>, nights: Int?): List<String> {
        val n = nights?.coerceAtLeast(0)
        val clothes = when {
            n == null -> "Clothes"
            n == 0 -> "A change of clothes"
            else -> "Clothes for ${n + 1} days"
        }
        return buildList {
            add("ID card")
            add("Phone charger")
            add("Power bank")
            add("Wallet and cards")
            add(clothes)
            add("Toiletries")
            add("Medicines")
            if (n == null || n >= 2) add("Laundry bag")
            if (TicketKind.FLIGHT in kinds) {
                add("Web check-in done")
                add("Liquids under 100 ml, in one bag")
            }
            if (TicketKind.TRAIN in kinds || TicketKind.BUS in kinds) {
                add("Neck pillow")
                add("Water and snacks for the way")
            }
            if (TicketKind.STAY in kinds) add("Booking ID for check-in")
            add("House locked, lights and gas off")
        }
    }
}
