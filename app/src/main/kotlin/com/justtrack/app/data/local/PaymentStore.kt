package com.justtrack.app.data.local

import android.content.Context
import com.justtrack.app.domain.PayService

/**
 * Payment requests: whether the feature is on, how friends pay you, your name, and the payment
 * IDs or links you saved for friends. Kept on this phone only.
 */
object PaymentStore {
    private const val FILE = "just_track_payments"
    // "enabled" was the same switch when it started off; nobody found it.
    private const val KEY_ENABLED = "requests_on"
    private const val KEY_SERVICE = "service"
    private const val KEY_HANDLE = "handle"
    private const val KEY_SELF_NAME = "self_name"
    private const val FRIEND_PREFIX = "friend:"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun enabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, on).apply()
    }

    fun service(context: Context): PayService? =
        prefs(context).getString(KEY_SERVICE, null)?.let { runCatching { PayService.valueOf(it) }.getOrNull() }

    fun handle(context: Context): String? = prefs(context).getString(KEY_HANDLE, null)?.takeIf { it.isNotBlank() }

    fun setMethod(context: Context, service: PayService, handle: String) {
        prefs(context).edit().putString(KEY_SERVICE, service.name).putString(KEY_HANDLE, handle.trim()).apply()
    }

    fun selfName(context: Context): String? = prefs(context).getString(KEY_SELF_NAME, null)?.takeIf { it.isNotBlank() }

    /** Who you are in one trip, as the others named you. */
    fun tripSelf(context: Context, trip: String): String? =
        prefs(context).getString("trip_me_" + trip.trim().lowercase(), null)?.takeIf { it.isNotBlank() }

    fun setTripSelf(context: Context, trip: String, name: String) {
        prefs(context).edit().putString("trip_me_" + trip.trim().lowercase(), name.trim()).apply()
    }

    fun setSelfName(context: Context, name: String?) {
        prefs(context).edit().putString(KEY_SELF_NAME, name?.trim()).apply()
    }

    /** A friend's UPI ID or payment link. */
    fun friendPayTo(context: Context, friend: String): String? =
        prefs(context).getString(FRIEND_PREFIX + friend.trim().lowercase(), null)?.takeIf { it.isNotBlank() }

    fun setFriendPayTo(context: Context, friend: String, value: String?) {
        val key = FRIEND_PREFIX + friend.trim().lowercase()
        prefs(context).edit().apply {
            if (value.isNullOrBlank()) remove(key) else putString(key, value.trim())
        }.apply()
    }
}
