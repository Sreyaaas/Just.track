package com.justtrack.app.data.local

/**
 * Parts of the app that can be hidden by people who don't use them. Hiding one takes it out of the menu
 * and stops its notifications; nothing it holds is changed or deleted.
 */
enum class Feature(val title: String, val about: String) {
    TRIPS("Trips", "Group spending, splits and settling up after"),
    SETTLE_UP("Settle up", "Who owes whom, outside trips"),
    BILLS("Bills & subscriptions", "What's due, free trials and refunds to come"),
    WISHLIST("Wishlist", "Things you want, and how to afford them"),
    INVESTMENTS("Investments", "What you've put in and what it's worth"),
    CHATS("Saved chats", "AI chats to come back to"),
}
