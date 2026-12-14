package com.justtrack.app.data.local

import android.content.Context

/**
 * Which cinema outings belong to which watchlist title: the title's key (when it was added) to the ids of
 * the split entries. The entries themselves are ordinary expenses, so they're in backups; the link isn't.
 */
object OutingLinks {
    private const val FILE = "watch_outings"

    fun all(context: Context): Map<Long, List<Long>> =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).all.mapNotNull { (key, value) ->
            val title = key.toLongOrNull() ?: return@mapNotNull null
            val ids = (value as? String)?.split(',')?.mapNotNull { it.trim().toLongOrNull() }.orEmpty()
            if (ids.isEmpty()) null else title to ids
        }.toMap()

    fun add(context: Context, titleKey: Long, transactionId: Long) {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val now = prefs.getString(titleKey.toString(), "").orEmpty().split(',').filter { it.isNotBlank() }
        prefs.edit().putString(titleKey.toString(), (now + transactionId.toString()).distinct().joinToString(",")).apply()
    }
}
