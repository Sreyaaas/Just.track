package com.justtrack.app.data.local

import android.content.Context

/** Archived Settle up friends: lower-case name to the id of the newest entry when archived. Kept with the settings, not in backups. */
object SettleArchiveStore {
    private const val FILE = "settle_archive"

    fun all(context: Context): Map<String, Long> =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).all.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }.toMap()

    fun archive(context: Context, names: Collection<String>, upToId: Long) {
        val edit = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        names.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.forEach { edit.putLong(it, upToId) }
        edit.apply()
    }

    fun unarchive(context: Context, name: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().remove(name.trim().lowercase()).apply()
    }
}
