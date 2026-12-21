package com.justtrack.app.ui.metro

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.justtrack.app.domain.Metro
import com.justtrack.app.domain.MetroLine
import com.justtrack.app.domain.MetroNetwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The cities' metros, read once from the app's own files (assets/metro/<city>.json). */
object MetroData {
    private val cache = HashMap<String, MetroNetwork?>()

    fun network(context: Context, city: String): MetroNetwork? = synchronized(cache) {
        cache.getOrPut(city) {
            runCatching {
                context.assets.open("metro/$city.json").bufferedReader().use { Metro.parse(it.readText()) }
            }.getOrNull()
        }
    }
}

/** [city]'s metro once it's read; null until then, or when the app has no map of it. */
@Composable
fun rememberMetro(city: String?): MetroNetwork? {
    val context = LocalContext.current.applicationContext
    val network by produceState<MetroNetwork?>(null, city) {
        value = city?.let { withContext(Dispatchers.IO) { MetroData.network(context, it) } }
    }
    return network
}

val MetroLine.tint: Color
    get() = runCatching { Color(android.graphics.Color.parseColor(color)) }.getOrDefault(Color.Gray)

fun cityLabel(city: String): String = when (city) {
    "bengaluru" -> "Bengaluru"
    "mumbai" -> "Mumbai"
    "delhi" -> "Delhi NCR"
    else -> city.replaceFirstChar { it.uppercase() }
}

/** "Metro · Kadugodi Tree Park → Indiranagar" for a ride with both stations, or null. */
@androidx.compose.runtime.Composable
fun metroRideLabel(fromStop: String?, toStop: String?): String? {
    val from = com.justtrack.app.domain.Metro.splitStop(fromStop) ?: return null
    val to = com.justtrack.app.domain.Metro.splitStop(toStop) ?: return null
    val net = rememberMetro(from.first) ?: return null
    val a = net.station(from.second)?.name ?: return null
    val b = net.station(to.second)?.name ?: return null
    return "Metro · $a → $b"
}

/** A ride's note once From and To are set: "Metro · A → B", keeping anything else it said. Unchanged otherwise. */
fun metroRideNote(context: Context, note: String, fromStop: String?, toStop: String?): String {
    val from = com.justtrack.app.domain.Metro.splitStop(fromStop) ?: return note
    val to = com.justtrack.app.domain.Metro.splitStop(toStop) ?: return note
    if (from.first != to.first) return note
    val net = MetroData.network(context, from.first) ?: return note
    val a = net.station(from.second)?.name ?: return note
    val b = net.station(to.second)?.name ?: return note
    return com.justtrack.app.domain.MetroNote.rideNote(note, a, b, net)
}
