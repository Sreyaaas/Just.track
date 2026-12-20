package com.justtrack.app.data.local

import android.content.Context
import java.time.LocalDate

/** The quiet-days nudge: whether it's on and when it last went out. */
object NudgeStore {
    private const val FILE = "just_track_nudges"
    private const val KEY_ENABLED = "quiet_days_enabled"
    private const val KEY_NOTHING_SPENT = "nothing_spent_day"
    private const val KEY_NOTHING_SPENT_AT = "nothing_spent_at"
    private const val KEY_LAST_NUDGED = "quiet_days_last_nudged"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun enabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, on).apply()
    }

    /** Evening notifications that can each be turned off. */
    enum class Extra(val key: String) {
        BUDGET("extra_budget"),
        TRIP_DAY("extra_trip_day"),
        TRIP_OVER("extra_trip_over"),
        MONTH("extra_month"),
        CARD_LOW("extra_card_low"),
        CARD_DUE("extra_card_due"),
        COUPON("extra_coupon"),
        UNUSED("extra_unused"),
        JOB_LATE("extra_job_late"),
        PACKING("extra_packing"),
    }

    fun enabled(context: Context, extra: Extra): Boolean = prefs(context).getBoolean(extra.key, true)

    fun setEnabled(context: Context, extra: Extra, on: Boolean) {
        prefs(context).edit().putBoolean(extra.key, on).apply()
    }

    /** The last month or trip [extra] was shown for, so each comes only once. */
    fun shownFor(context: Context, extra: Extra): Set<String> = prefs(context).getStringSet(extra.key + "_shown", null).orEmpty()

    fun setShownFor(context: Context, extra: Extra, what: String) {
        prefs(context).edit().putStringSet(extra.key + "_shown", (shownFor(context, extra).toList().takeLast(30) + what).toSet()).apply()
    }

    /** Lets [extra] be shown for [what] again. */
    fun forget(context: Context, extra: Extra, what: String) {
        val left = shownFor(context, extra)
        if (what in left) prefs(context).edit().putStringSet(extra.key + "_shown", left - what).apply()
    }

    /** Remembers that nothing was spent on [day], so it isn't asked about again. */
    fun setNothingSpent(context: Context, day: LocalDate) {
        prefs(context).edit().putLong(KEY_NOTHING_SPENT, day.toEpochDay()).putLong(KEY_NOTHING_SPENT_AT, System.currentTimeMillis()).apply()
    }

    fun nothingSpentOn(context: Context, day: LocalDate): Boolean = prefs(context).getLong(KEY_NOTHING_SPENT, -1L) == day.toEpochDay()

    fun nothingSpentMillis(context: Context): Long = prefs(context).getLong(KEY_NOTHING_SPENT_AT, 0L)

    fun lastNudgedMillis(context: Context): Long = prefs(context).getLong(KEY_LAST_NUDGED, 0L)

    fun setLastNudgedMillis(context: Context, millis: Long) {
        prefs(context).edit().putLong(KEY_LAST_NUDGED, millis).apply()
    }
}
