package com.justtrack.app.ui.metro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
    var query by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Metro.CITIES.forEach { c -> FilterChip(selected = c == city, onClick = { onCity(c) }, label = { Text(cityLabel(c)) }) }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Station") },
                modifier = Modifier.fillMaxWidth(),
            )
            val yours = if (query.isBlank()) recent.mapNotNull { network.station(it) } else emptyList()
            val all = network.search(query).filter { s -> yours.none { it.id == s.id } }
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                if (yours.isNotEmpty()) {
                    item { Text("Yours", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 6.dp)) }
                    items(yours, key = { "y" + it.id }) { StationRow(network, it.id, it.name) { onPick(it.id) } }
                    item { Text("All stations", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)) }
                }
                items(all, key = { it.id }) { StationRow(network, it.id, it.name) { onPick(it.id) } }
            }
            Spacer(Modifier.size(12.dp))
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
