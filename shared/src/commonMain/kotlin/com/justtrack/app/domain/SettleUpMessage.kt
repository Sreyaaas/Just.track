package com.justtrack.app.domain

/** Just who pays whom on a trip, as a message for the group. The jokes sit around the amounts, never in them. */
object SettleUpMessage {
    enum class Style(val label: String) { SIMPLE("Simple"), FUNNY("Funny"), FILMY("Filmy"), DRAMA("Dramatic"), OFFICE("Office"), NICE("Nice") }

    private class Words(val open: String, val close: String)

    private fun words(style: Style, trip: String): List<Words> = when (style) {
        Style.SIMPLE -> listOf(Words("*$trip: settle up*", ""))
        Style.FUNNY -> listOf(
            Words("The $trip photos are free. The rest is not. 📸", "Payments accepted in UPI, cash and guilt."),
            Words("Breaking news from $trip: some money has gone missing, and we know exactly who has it. 📰", "The family just wants it back safe."),
            Words("What happens on $trip stays on $trip. Except this. 👀", "First to pay picks the next trip. Last to pay carries the bags."),
            Words("Weather update for the $trip group: cloudy, with a strong chance of payments. ⛅", "Please carry your UPI PIN."),
            Words("I would never bring up money after $trip. My app has no shame. 😌", "Don't blame me, blame the maths."),
            Words("Today's horoscope for everyone from $trip: money will leave you, but peace will follow. 🔮", "Lucky number: your UPI PIN. Keep it to yourself."),
        )
        Style.FILMY -> listOf(
            Words("$trip, the climax. The bus has left, the music slows down, and the bill walks in. 🎬", "Pay now, or wait for the sequel."),
            Words("Every story has a hero, a villain and a pending payment. This is $trip. 🍿", "Every villain gets one chance to turn good."),
            Words("Slow motion. Wind in the hair. The $trip gang opens the UPI app. 🎉", "The crowd goes wild."),
        )
        Style.DRAMA -> listOf(
            Words("They laughed together on $trip. They ate together. And then came the maths. 🎻", "History is watching. So is the group chat."),
            Words("Everyone will forget $trip one day. My wallet will not. 🕯️", "Please, let it heal."),
            Words("If our friendship survived $trip, it can survive this list. 📜", "Be brave. Press send."),
        )
        Style.OFFICE -> listOf(
            Words("Hi team, sharing the action items from $trip. 💼", "Kindly close by end of day. This could have been an email."),
            Words("Dear all, please find below the pending items from $trip. 📎", "Warm regards, Accounts."),
            Words("Quick update on Project $trip: delivery excellent, payments in progress. 📈", "Let's close these tickets before the next sprint."),
        )
        Style.NICE -> listOf(
            Words("$trip was so much fun, thank you all! Here's what's left to settle. 😊", "No rush, whenever you get a minute."),
            Words("Already missing $trip! Just this small thing left between us. 💛", "Thank you, and let's go again soon."),
        )
    }

    fun count(style: Style): Int = words(style, "").size

    /** [myName] is how friends know you; without it, "I" and "me". [pick] wraps round. */
    fun of(
        trip: String,
        transfers: List<SimplifiedTransfer>,
        currency: String,
        style: Style = Style.SIMPLE,
        pick: Int = 0,
        myName: String? = null,
        payTo: (name: String) -> String? = { null },
    ): String {
        val me = myName?.trim()?.takeIf { it.isNotEmpty() }
        val around = words(style, trip.trim()).let { it[pick.mod(it.size)] }
        return buildString {
            appendLine(around.open)
            appendLine()
            transfers.forEach { t ->
                val who = when {
                    me != null -> "${t.from.ifEmpty { me }} pays ${t.to.ifEmpty { me }}"
                    t.from == TripGroup.YOU -> "I pay ${t.to}"
                    t.to == TripGroup.YOU -> "${t.from} pays me"
                    else -> "${t.from} pays ${t.to}"
                }
                appendLine("- $who *${MoneyFormat.format(t.amountMinor, currency)}*" + payTo(t.to)?.let { " ($it)" }.orEmpty())
            }
            if (around.close.isNotEmpty()) { appendLine(); appendLine(around.close) }
        }.trimEnd()
    }
}
