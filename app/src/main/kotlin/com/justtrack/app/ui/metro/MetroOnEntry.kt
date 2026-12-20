package com.justtrack.app.ui.metro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.Metro
import com.justtrack.app.domain.MetroHabits
import com.justtrack.app.domain.MetroNetwork
import com.justtrack.app.domain.MetroNote
import java.time.LocalDate
import java.time.LocalTime

/** What the entry sheet needs for a metro ride's stations. Off unless [enabled]. */
data class MetroForEntry(
    val enabled: Boolean = false,
    /** The city to start in: the metro card's, or the last ride's. */
    val city: String? = null,
    /** Your metro rides, newest first. */
    val rides: List<MetroHabits.Ride> = emptyList(),
    val onOpenRoute: (fromKey: String, toKey: String) -> Unit = { _, _ -> },
)

/**
 * "From ▸ To ⇄" for a metro ride, with the routes you ride most as one-tap chips. The note fills in what
 * it names ("metro to seetharampalya") until a station is picked by hand; a route you've ridden before
 * fills in what it usually cost when the amount is still empty.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetroRideStops(
    metro: MetroForEntry,
    note: String,
    fromKey: String?,
    toKey: String?,
    pickedByHand: Boolean,
    onStops: (fromKey: String?, toKey: String?, byHand: Boolean) -> Unit,
    amountEmpty: Boolean,
    onUsualFare: (Long) -> Unit,
    /** Paid with the metro card, so the card's fare is the one to offer. */
    withCard: Boolean = false,
) {
    val keyed = Metro.splitStop(fromKey ?: toKey)?.first
    var city by remember { mutableStateOf(keyed ?: metro.city ?: Metro.CITIES.first()) }
    if (keyed != null && keyed != city) city = keyed
    val network = rememberMetro(city) ?: return
    val rides = remember(metro.rides, city) { metro.rides.filter { it.from.startsWith("$city:") && it.to.startsWith("$city:") } }
    val hour = remember { LocalTime.now().hour }
    val today = remember { LocalDate.now().toEpochDay() }

    // The note says where: fill in what it names, and the usual start when it only says where to.
    LaunchedEffect(note, network, pickedByHand) {
        if (pickedByHand) return@LaunchedEffect
        val read = MetroNote.read(note, network)
        if (read.fromId == null && read.toId == null) return@LaunchedEffect
        val to = read.toId?.let { Metro.stopKey(city, it) }
        val from = read.fromId?.let { Metro.stopKey(city, it) }
            ?: MetroHabits.usualStart(rides.filter { it.from != to && it.to != to }, hour)
        onStops(from, to, false)
    }
    LaunchedEffect(fromKey, toKey, amountEmpty) {
        if (!amountEmpty || fromKey == null || toKey == null) return@LaunchedEffect
        MetroHabits.usualFare(rides, fromKey, toKey)?.let(onUsualFare)
    }

    var picking by remember { mutableStateOf<Boolean?>(null) } // true: From, false: To
    val routes = remember(rides) { MetroHabits.routes(rides, today, hour) }
    fun name(key: String?) = Metro.splitStop(key)?.second?.let { network.station(it)?.name }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        val offered = routes.filterNot { it.from == fromKey && it.to == toKey }
        if (offered.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                offered.forEach { r ->
                    RouteChip("${name(r.from) ?: "?"} → ${name(r.to) ?: "?"}") { onStops(r.from, r.to, true) }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.DirectionsSubway, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            StopField(name(fromKey) ?: "From", filled = fromKey != null, modifier = Modifier.weight(1f)) { picking = true }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            StopField(name(toKey) ?: "To", filled = toKey != null, modifier = Modifier.weight(1f)) { picking = false }
            IconButton(onClick = { onStops(toKey, fromKey, true) }, enabled = fromKey != null || toKey != null, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap stations", modifier = Modifier.size(20.dp))
            }
        }
        // Where today's last ride ended is likely where this one starts: a tiny guess, one tap to take, easy to ignore.
        val endedAt = remember(rides, today) { rides.firstOrNull { it.epochDay == today }?.to }
        if (endedAt != null && endedAt != fromKey && endedAt != toKey && !pickedByHand) {
            name(endedAt)?.let { station ->
                Text(
                    "From $station?",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 24.dp).clickable { onStops(endedAt, toKey, true) }.padding(vertical = 2.dp),
                )
            }
        }
        val from = Metro.splitStop(fromKey)?.second
        val to = Metro.splitStop(toKey)?.second
        val route = remember(network, from, to) { if (from != null && to != null) network.route(from, to) else null }
        if (route != null && fromKey != null && toKey != null) {
            val change = route.changeAt.mapNotNull { network.station(it)?.name?.let { n -> "change at $n" } } +
                route.walks.values.mapNotNull { w -> network.station(w.to)?.name?.let { "walk to $it" } }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.clickable { metro.onOpenRoute(fromKey, toKey) }.padding(start = 24.dp, top = 2.dp, bottom = 2.dp),
            ) {
                route.legs.forEach { Box(Modifier.size(width = 14.dp, height = 4.dp).background(it.line.tint, RoundedCornerShape(2.dp))) }
                Spacer(Modifier.width(2.dp))
                Text(
                    buildString {
                        append("${route.stops} stops · about ${com.justtrack.app.domain.MetroTimes.minutes(route)} min")
                        if (change.isNotEmpty()) append(" · ${change.joinToString(", ")}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // No ride like this yet to go by: offer the official fare, one tap to fill it in.
            val fare = remember(network, route) { com.justtrack.app.domain.MetroTimes.fare(network, route) }
            if (fare != null && amountEmpty && MetroHabits.usualFare(rides, fromKey, toKey) == null) {
                val rupees = if (withCard) fare.cardFare else fare.fare
                Surface(
                    onClick = { onUsualFare(rupees * 100L) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.padding(start = 24.dp),
                ) {
                    Text(
                        "Fare ₹$rupees" + (if (withCard && fare.cardFare < fare.fare) " with card" else "") + " · tap to fill",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }

    picking?.let { isFrom ->
        StationPicker(
            network = network,
            city = city,
            recent = remember(rides) { MetroHabits.recentStations(rides).mapNotNull { Metro.splitStop(it)?.second } },
            title = if (isFrom) "From" else "To",
            onCity = { c -> if (c != city) { city = c; onStops(null, null, true) } },
            onPick = { id ->
                val key = Metro.stopKey(city, id)
                if (isFrom) onStops(key, toKey.takeIf { it != key }, true) else onStops(fromKey.takeIf { it != key }, key, true)
                picking = null
            },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun StopField(text: String, filled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (filled) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (filled) FontWeight.SemiBold else FontWeight.Normal),
            color = if (filled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun RouteChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

/** Dots in the colours of the lines that stop here. */
@Composable
fun LineDots(network: MetroNetwork, stationId: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        network.linesAt(stationId).forEach { Box(Modifier.size(9.dp).background(it.tint, CircleShape)) }
    }
}

/**
 * Picking a station: one tab per line in its colour, with that line's stations in order from one end to the
 * other, the way they're listed at the station. "Yours" comes first once you've ridden; search finds any name.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StationPicker(
    network: MetroNetwork,
    city: String,
    recent: List<String>,
    title: String,
    onCity: (String) -> Unit,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    MetroPrefs.flipped // redraw when flipped
    var query by remember { mutableStateOf("") }
    val yours = remember(recent, network) { recent.mapNotNull { network.station(it) } }
    var tab by remember(network) { mutableStateOf(if (yours.isNotEmpty()) YOURS else network.lines.first().id) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                Metro.CITIES.forEach { c -> FilterChip(selected = c == city, onClick = { onCity(c) }, label = { Text(cityLabel(c)) }) }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Any station") },
                modifier = Modifier.fillMaxWidth(),
            )
            if (query.isBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    if (yours.isNotEmpty()) FilterChip(selected = tab == YOURS, onClick = { tab = YOURS }, label = { Text("Yours") })
                    network.lines.forEach { line ->
                        FilterChip(
                            selected = tab == line.id,
                            onClick = { tab = line.id },
                            leadingIcon = { Box(Modifier.size(12.dp).background(line.tint, CircleShape)) },
                            label = { Text(line.name.removeSuffix(" Line")) },
                            colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(selectedContainerColor = line.tint.copy(alpha = 0.28f)),
                        )
                    }
                }
            }
            val line = network.lines.firstOrNull { it.id == tab }
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                when {
                    query.isNotBlank() -> items(network.search(query), key = { "q" + it.id }) { StationRow(network, it.id, it.name) { onPick(it.id) } }
                    line == null -> items(yours, key = { "y" + it.id }) { StationRow(network, it.id, it.name) { onPick(it.id) } }
                    else -> MetroPrefs.segments(context, city, line).forEachIndexed { i, segment ->
                        // A ring closes on its first station: list that once.
                        val stops = if (segment.size > 1 && segment.last() == segment.first()) segment.dropLast(1) else segment
                        if (i > 0) item(key = "b$i") {
                            Text("Branch from ${network.station(stops.first())?.name}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                        }
                        stops.forEachIndexed { j, id ->
                            if (i > 0 && j == 0) return@forEachIndexed
                            item(key = "s$i-$id") {
                                LineStationRow(network, line, id, first = j == 0 || (i > 0 && j == 1), last = j == stops.lastIndex) { onPick(id) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.size(12.dp))
        }
    }
}

private const val YOURS = "__yours"

/** A stop on the line's strip: the line in its colour through a dot, and the other lines' dots where you can change. */
@Composable
private fun LineStationRow(network: MetroNetwork, line: com.justtrack.app.domain.MetroLine, id: String, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val change = network.linesAt(id).filter { it.id != line.id }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick),
    ) {
        Box(Modifier.width(24.dp).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            Column(Modifier.size(width = 6.dp, height = 48.dp)) {
                Box(Modifier.fillMaxWidth().weight(1f).background(if (first) androidx.compose.ui.graphics.Color.Transparent else line.tint))
                Box(Modifier.fillMaxWidth().weight(1f).background(if (last) androidx.compose.ui.graphics.Color.Transparent else line.tint))
            }
            Box(
                Modifier.size(if (change.isEmpty()) 10.dp else 14.dp)
                    .background(if (change.isEmpty()) line.tint else MaterialTheme.colorScheme.surface, CircleShape)
                    .then(if (change.isEmpty()) Modifier else Modifier.border(3.dp, line.tint, CircleShape)),
            )
        }
        Text(network.station(id)?.name ?: id, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            change.forEach { Box(Modifier.size(10.dp).background(it.tint, CircleShape)) }
        }
    }
}

@Composable
private fun StationRow(network: MetroNetwork, id: String, name: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
    ) {
        LineDots(network, id)
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}
