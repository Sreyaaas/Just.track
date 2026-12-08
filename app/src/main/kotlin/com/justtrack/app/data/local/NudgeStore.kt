package com.justtrack.app.data.local

import android.content.Context

/** The quiet-days nudge: whether it's on and when it last went out. */
object NudgeStore {
    private const val FILE = "just_track_nudges"
    private const val KEY_ENABLED = "quiet_days_enabled"
    private const val KEY_LAST_NUDGED = "quiet_days_last_nudged"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun enabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, on).apply()
    }

    fun lastNudgedMillis(context: Context): Long = prefs(context).getLong(KEY_LAST_NUDGED, 0L)

    fun setLastNudgedMillis(context: Context, millis: Long) {
        prefs(context).edit().putLong(KEY_LAST_NUDGED, millis).apply()
    }
}
