package com.justtrack.app.data.local

import android.content.Context
import com.justtrack.app.domain.CardReminders

/** The card reminders that were picked, and the cards they're off for. */
object CardReminderStore {
    private fun prefs(context: Context) = context.getSharedPreferences("just_track_card_reminders", Context.MODE_PRIVATE)

    fun load(context: Context): CardReminders.Choices {
        val prefs = prefs(context)
        val usual = CardReminders.Choices()
        return CardReminders.Choices(
            daysBefore = prefs.getStringSet("days", null)?.mapNotNull { it.toIntOrNull() }?.toSet() ?: usual.daysBefore,
            ifUnpaid = prefs.getBoolean("unpaid", usual.ifUnpaid),
            billReady = prefs.getBoolean("ready", usual.billReady),
            limitPercent = prefs.getInt("limit", usual.limitPercent ?: 0).takeIf { it > 0 },
            fee = prefs.getBoolean("fee", usual.fee),
        )
    }

    fun save(context: Context, choices: CardReminders.Choices) {
        prefs(context).edit()
            .putStringSet("days", choices.daysBefore.map { it.toString() }.toSet())
            .putBoolean("unpaid", choices.ifUnpaid)
            .putBoolean("ready", choices.billReady)
            .putInt("limit", choices.limitPercent ?: 0)
            .putBoolean("fee", choices.fee)
            .apply()
    }

    /** What each kind was last said for, so it comes once. */
    fun lastTold(context: Context, card: CardEntity, kind: CardReminders.Kind): String? = prefs(context).getString("told_${kind}_${card.createdAtMillis}", null)

    fun setTold(context: Context, card: CardEntity, kind: CardReminders.Kind, what: String?) = prefs(context).edit().putString("told_${kind}_${card.createdAtMillis}", what).apply()

    // Cards are told apart by when they were added, since a restore can reuse the database's numbers.
    fun isQuiet(context: Context, card: CardEntity) = prefs(context).getBoolean("quiet_${card.createdAtMillis}", false)

    fun setQuiet(context: Context, card: CardEntity, quiet: Boolean) = prefs(context).edit().putBoolean("quiet_${card.createdAtMillis}", quiet).apply()
}
