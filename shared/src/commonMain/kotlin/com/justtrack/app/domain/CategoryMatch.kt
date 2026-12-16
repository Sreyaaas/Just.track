package com.justtrack.app.domain

/**
 * Finds the category on this phone that means the same as one from a friend's phone, when the
 * names differ: their "Stay" is your "Accommodation", their "Eating out" your "Food".
 */
object CategoryMatch {
    private val groups: List<List<String>> = listOf(
        listOf("stay", "accommodation", "accomodation", "hotel", "hostel", "airbnb", "lodging", "room", "homestay"),
        listOf("food", "eating out", "eat", "meal", "restaurant", "dining", "lunch", "dinner", "breakfast", "snack", "cafe"),
        listOf("drink", "bar", "alcohol", "beer", "booze", "pub"),
        listOf("transport", "travel", "cab", "taxi", "commute", "ride", "auto", "bus", "train", "flight", "fuel", "petrol"),
        listOf("activit", "entertainment", "fun", "ticket", "adventure", "sightseeing", "trek", "tour", "movie"),
        listOf("shopping", "clothes", "souvenir", "gift"),
        listOf("grocer", "supplies", "provision"),
        listOf("health", "medic", "pharma"),
    )

    private fun groupOf(name: String): Int? {
        val n = name.trim().lowercase()
        return groups.indexOfFirst { words -> words.any { it in n } }.takeIf { it >= 0 }
    }

    /** One of [mine] for [theirs]: the same name, or one in the same group. Null when none fits. */
    fun match(theirs: String, mine: List<String>): String? {
        val t = theirs.trim()
        mine.firstOrNull { it.trim().equals(t, ignoreCase = true) }?.let { return it }
        val group = groupOf(t) ?: return null
        return mine.firstOrNull { groupOf(it) == group }
    }
}
