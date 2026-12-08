package com.justtrack.app.data.local

import android.content.Context
import com.justtrack.app.domain.RecurringIou
import com.justtrack.app.domain.RecurringIous

/** Monthly settle-up entries, kept on this phone. */
object RecurringIouStore {
    private const val FILE = "just_track_recurring_ious"
    private const val KEY_RULES = "rules"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun all(context: Context): List<RecurringIou> = RecurringIous.decode(prefs(context).getString(KEY_RULES, null))

    fun save(context: Context, rules: List<RecurringIou>) {
        prefs(context).edit().putString(KEY_RULES, RecurringIous.encode(rules)).commit()
    }
}
