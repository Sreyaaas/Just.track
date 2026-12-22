package com.justtrack.app.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The liquid in Home's chart that shows the budget left: off until you turn it on in Settings → Home screen. Kept in the file the old pet used, so backups still carry it. */
object LiquidStore {
    private const val FILE = "just_track_pet"
    private val state = MutableStateFlow<Boolean?>(null)

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun flow(context: Context): StateFlow<Boolean?> {
        if (state.value == null) reload(context)
        return state
    }

    fun reload(context: Context) { state.value = prefs(context).getBoolean("on", false) }

    fun save(context: Context, on: Boolean) {
        state.value = on
        prefs(context).edit().putBoolean("on", on).apply()
    }
}
