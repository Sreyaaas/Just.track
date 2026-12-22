package com.justtrack.app.data.local

import android.content.Context
import com.justtrack.app.domain.PayLink
import com.justtrack.app.domain.PayService
import org.json.JSONArray
import org.json.JSONObject

/** One way friends can pay you: an ID or link, and the bank account it pays into when you've said. */
data class PayWay(val service: PayService, val handle: String, val bank: String? = null) {
    val shown: String get() = PayLink.cleanHandle(service, handle)
    fun same(other: PayWay) = service == other.service && shown.equals(other.shown, ignoreCase = true)
}

/**
 * Payment requests: whether the feature is on, how friends pay you, your name, and the payment
 * IDs or links you saved for friends. Kept on this phone, and in your backups.
 */
object PaymentStore {
    private const val FILE = "just_track_payments"
    // "enabled" was the same switch when it started off; nobody found it.
    private const val KEY_ENABLED = "requests_on"
    private const val KEY_SERVICE = "service"
    private const val KEY_HANDLE = "handle"
    /** All the ways to be paid. The main one is also in [KEY_SERVICE] and [KEY_HANDLE], where everything that uses just one reads it. */
    private const val KEY_WAYS = "ways"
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

    /** Every way you've saved, in the order added. One saved before there could be several is the first. */
    fun ways(context: Context): List<PayWay> {
        val saved = prefs(context).getString(KEY_WAYS, null)?.let { text ->
            runCatching {
                val all = JSONArray(text)
                (0 until all.length()).mapNotNull { i ->
                    val o = all.getJSONObject(i)
                    val service = PayService.entries.firstOrNull { it.name == o.optString("service") } ?: return@mapNotNull null
                    PayWay(service, o.getString("handle"), o.optString("bank").takeIf { it.isNotBlank() })
                }
            }.getOrNull()
        }.orEmpty()
        val service = service(context)
        val handle = handle(context)
        val main = if (service != null && handle != null) PayWay(service, handle) else null
        return if (main == null || saved.any { it.same(main) }) saved else listOf(main) + saved
    }

    /** The one used unless you pick another. */
    fun main(context: Context): PayWay? {
        val service = service(context) ?: return null
        val handle = handle(context) ?: return null
        return ways(context).firstOrNull { it.same(PayWay(service, handle)) }
    }

    fun setMain(context: Context, way: PayWay) {
        keep(context, ways(context))
        setMethod(context, way.service, way.handle)
    }

    /** Saves [way] in place of [old], or as a new one. The first is the main one, and a changed main one stays main. */
    fun saveWay(context: Context, old: PayWay?, way: PayWay) {
        val before = ways(context)
        val main = main(context)
        val clean = way.copy(handle = way.handle.trim())
        val at = before.indexOfFirst { old != null && it.same(old) }
        // The same ID typed twice stays one.
        val rest = before.filterIndexed { i, it -> i != at && !it.same(clean) }
        keep(context, if (at < 0) rest + clean else rest.toMutableList().apply { add(at.coerceAtMost(size), clean) })
        if (main == null || (old != null && main.same(old))) setMethod(context, clean.service, clean.handle)
    }

    /** Takes [way] away; if it was the main one, the next takes over. */
    fun removeWay(context: Context, way: PayWay) {
        val wasMain = main(context)?.same(way) == true
        val left = ways(context).filterNot { it.same(way) }
        keep(context, left)
        if (!wasMain) return
        val next = left.firstOrNull()
        if (next != null) setMethod(context, next.service, next.handle)
        else prefs(context).edit().remove(KEY_SERVICE).remove(KEY_HANDLE).apply()
    }

    private fun keep(context: Context, ways: List<PayWay>) {
        val all = JSONArray()
        ways.forEach { all.put(JSONObject().put("service", it.service.name).put("handle", it.handle).put("bank", it.bank.orEmpty())) }
        prefs(context).edit().putString(KEY_WAYS, all.toString()).apply()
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
