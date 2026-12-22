package com.justtrack.app.data.local

import android.content.Context

/** Which payment bought a wishlist item, and what its tag said before. Kept by what doesn't change in a backup, not by row number. */
object WishLinks {
    const val FILE = "just_track_wish_links"

    data class Link(val paidMillis: Long, val tagMinor: Long)

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private fun key(item: WishlistItemEntity) = "${item.createdAtEpochDay}|${item.title}"

    fun of(context: Context, item: WishlistItemEntity): Link? = prefs(context).getString(key(item), null)?.split("|")?.let { p ->
        Link(p.getOrNull(0)?.toLongOrNull() ?: return null, p.getOrNull(1)?.toLongOrNull() ?: 0L)
    }

    fun set(context: Context, item: WishlistItemEntity, link: Link?) {
        prefs(context).edit().apply { if (link == null) remove(key(item)) else putString(key(item), "${link.paidMillis}|${link.tagMinor}") }.apply()
    }

    /** Renaming an item keeps its payment. */
    fun renamed(context: Context, before: WishlistItemEntity, after: WishlistItemEntity) {
        if (key(before) == key(after)) return
        val link = of(context, before) ?: return
        set(context, after, link); set(context, before, null)
    }
}
