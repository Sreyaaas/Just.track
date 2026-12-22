package com.justtrack.app.data.local

/**
 * Parts of the app that can be hidden by people who don't use them. Hiding one takes it out of the menu
 * and stops its notifications; nothing it holds is changed or deleted. [startsOff] marks the ones that
 * aren't about money, which stay out of the way until they're turned on.
 */
/** [beta]: still being worked out. Off until turned on in Settings → Features → Beta, and marked BETA in the menu. */
enum class Feature(val title: String, val about: String, val startsOff: Boolean = false, val beta: Boolean = false) {
    TRIPS("Trips", "Group spending, splits and settling up after"),
    SETTLE_UP("Settle up", "Who owes whom, outside trips"),
    BILLS("Bills & subscriptions", "What's due, free trials and refunds to come"),
    CARDS("Cards & coupons", "Credit cards, metro card and FASTag balances, and coupons"),
    SIDE_INCOME("Side income", "Freelance and other paid work, who still owes you, and what it made"),
    LISTS("Lists", "Trip shopping, chores, things to do: tick them off", beta = true),
    WISHLIST("Wishlist", "Things you want, and how to afford them"),
    INVESTMENTS("Investments", "What you've put in and what it's worth"),
    CHATS("Saved chats", "AI chats to come back to"),
    PLACES("Places", "Where you want to go, where you've been, and your bucket list", startsOff = true, beta = true),
    WATCHLIST("Watchlist", "Films, series, books and games, and whether each subscription is worth it", startsOff = true, beta = true),
    TICKETS("Tickets", "Train, flight and bus tickets, stays and shows, like a wallet", beta = true),
    ON_ME("On me", "What you said you'd do for people, and what they said they'd do for you, with nudges", beta = true),
    METRO("Metro", "The map, next trains, fares and routes. No metro card needed"),
    TRENDS("Trend & Heatmap", "A category's spending over time and by day, from By category"),

    ;

    companion object {
        /** Features that are a tool inside another page, not a page of their own in the menu. */
        private val notPages = setOf(TRENDS)

        /** The order they're liked in; anything not named here still shows, after these, so a new section is never left out. */
        private val preferred = listOf(TRIPS, INVESTMENTS, WISHLIST, CHATS, SETTLE_UP, BILLS, LISTS, ON_ME, CARDS, METRO, TICKETS, SIDE_INCOME, PLACES, WATCHLIST)

        /** Every page, for the side menu. Built from all entries, never a hand-kept list. */
        val inMenu: List<Feature> = entries.filter { it !in notPages }
            .sortedBy { preferred.indexOf(it).let { i -> if (i < 0) Int.MAX_VALUE else i } }
    }
}
