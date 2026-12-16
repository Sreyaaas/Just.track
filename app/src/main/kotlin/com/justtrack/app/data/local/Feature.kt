package com.justtrack.app.data.local

/**
 * Parts of the app that can be hidden by people who don't use them. Hiding one takes it out of the menu
 * and stops its notifications; nothing it holds is changed or deleted. [startsOff] marks the ones that
 * aren't about money, which stay out of the way until they're turned on.
 */
enum class Feature(val title: String, val about: String, val startsOff: Boolean = false) {
    HISTORY("Account history", "Every entry for one bank account or card: in, out and moved"),
    TRIPS("Trips", "Group spending, splits and settling up after"),
    SETTLE_UP("Settle up", "Who owes whom, outside trips"),
    BILLS("Bills & subscriptions", "What's due, free trials and refunds to come"),
    CARDS("Cards & coupons", "Credit cards, metro card and FASTag balances, and coupons"),
    SIDE_INCOME("Side income", "Freelance and other paid work, who still owes you, and what it made"),
    LISTS("Lists", "Trip shopping, chores, things to do: tick them off"),
    WISHLIST("Wishlist", "Things you want, and how to afford them"),
    INVESTMENTS("Investments", "What you've put in and what it's worth"),
    CHATS("Saved chats", "AI chats to come back to"),
    PLACES("Places", "Where you want to go, where you've been, and your bucket list", startsOff = true),
    WATCHLIST("Watchlist", "Films, series, books and games, and whether each subscription is worth it", startsOff = true),
    TRENDS("Trend & Heatmap", "A category's spending over time and by day, from By category"),
}
