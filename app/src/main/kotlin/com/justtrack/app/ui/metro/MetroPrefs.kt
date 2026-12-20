package com.justtrack.app.ui.metro

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.justtrack.app.domain.MetroLine

/**
 * Which end of each line is shown at the top, everywhere a line is listed: its page, the station picker and
 * the map's lines. Kept as the lines turned the other way round, by "city:line".
 */
object MetroPrefs {
    private const val FILE = "metro_prefs"
    private const val FLIPPED = "flipped_lines"
    var flipped by mutableStateOf<Set<String>?>(null)
        private set

    fun load(context: Context): Set<String> =
        flipped ?: context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getStringSet(FLIPPED, emptySet()).orEmpty().toSet().also { flipped = it }

    fun isFlipped(context: Context, city: String, line: String) = "$city:$line" in load(context)

    fun flip(context: Context, city: String, line: String) {
        val key = "$city:$line"
        val now = load(context).let { if (key in it) it - key else it + key }
        flipped = now
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putStringSet(FLIPPED, now).apply()
    }

    /** The line's stretches top to bottom as you like them: the main stretch turned round; a branch still starts where it leaves the line. */
    fun segments(context: Context, city: String, line: MetroLine): List<List<String>> =
        if (isFlipped(context, city, line.id)) line.segments.mapIndexed { i, s -> if (i == 0) s.reversed() else s } else line.segments

    /** "Kadugodi Tree Park ↕ Challaghatta": the top end first. */
    fun ends(context: Context, city: String, line: MetroLine, name: (String) -> String): Pair<String, String> {
        val main = segments(context, city, line).first()
        return name(main.first()) to name(main.last())
    }
}
