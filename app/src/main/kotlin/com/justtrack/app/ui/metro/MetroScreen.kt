package com.justtrack.app.ui.metro

import androidx.compose.animation.animateContentSize
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Accessible
import androidx.compose.material.icons.rounded.NoFood
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.Woman
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.Elevator
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.Metro
import com.justtrack.app.domain.MetroHabits
import com.justtrack.app.domain.MetroLine
import com.justtrack.app.domain.MetroNetwork
import com.justtrack.app.domain.MetroRoute
import com.justtrack.app.domain.MoneyFormat
import java.time.LocalDate
import java.time.LocalTime

/**
 * A city's metro: its lines in their colours, each line's stations as a strip, and a route between two
 * stations with where to change. With [startFrom] and [startTo] it opens on that route.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetroScreen(
    startCity: String,
    startFrom: String? = null,
    startTo: String? = null,
    rides: List<MetroHabits.Ride>,
    currency: String,
    onBack: () -> Unit,
    /** Your metro card for a city, if you have one: what's on it, and topping it up. */
    cardFor: (city: String) -> MetroCardInfo? = { null },
    /** Opens on a line's page. */
    startLine: String? = null,
    /** A line's page or a route as a page of its own, so Back comes back here. */
    onOpen: (city: String, line: String?, from: String?, to: String?) -> Unit = { _, _, _, _ -> },
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // The clock the next-train times count from, moved on every 15 seconds.
    val now by androidx.compose.runtime.produceState(java.time.LocalDateTime.now()) {
        while (true) { kotlinx.coroutines.delay(15_000); value = java.time.LocalDateTime.now() }
    }
    var city by rememberSaveable { mutableStateOf(Metro.splitStop(startFrom)?.first ?: startCity) }
    var from by rememberSaveable { mutableStateOf(Metro.splitStop(startFrom)?.second) }
    var to by rememberSaveable { mutableStateOf(Metro.splitStop(startTo)?.second) }
    val openLine = startLine
    var stationSheet by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val network = rememberMetro(city)
    val cityRides = remember(rides, city) { rides.filter { it.from.startsWith("$city:") && it.to.startsWith("$city:") } }
    val inRoute = from != null && to != null

    // A route picked on this page clears on Back; one opened as its own page goes back where it came from.
    BackHandler(enabled = inRoute && startTo == null) { from = null; to = null }
    val sheetNet = network
    stationSheet?.let { id ->
        if (sheetNet != null) StationSheet(
            net = sheetNet,
            id = id,
            onFrom = { stationSheet = null; MetroPick.set(city, id, asFrom = true) { f, t -> onOpen(city, null, f, t) } },
            onTo = { stationSheet = null; MetroPick.set(city, id, asFrom = false) { f, t -> onOpen(city, null, f, t) } },
            onDismiss = { stationSheet = null },
        )
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(network?.lines?.firstOrNull { it.id == openLine }?.name ?: "Metro", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { if (inRoute && startTo == null) { from = null; to = null } else onBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val line = network?.lines?.firstOrNull { it.id == openLine }
                    if (line != null) {
                        MetroPrefs.flipped // redraw when flipped
                        IconButton(onClick = { MetroPrefs.flip(context, city, line.id) }) {
                            Icon(Icons.Rounded.SwapVert, contentDescription = "Turn the line round")
                        }
                    }
                },
            )
        },
    ) { pad ->
        val net = network ?: return@Scaffold
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val line = net.lines.firstOrNull { it.id == openLine }
            when {
                line != null -> {
                    MetroPick.banner(this, net, city)
                    item { LineTimes(line) }
                    line.note?.let { item { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                    MetroPrefs.flipped // redraw when flipped
                    MetroPrefs.segments(context, city, line).forEachIndexed { i, segment ->
                        if (i > 0) item { Text("Branch", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp)) }
                        item { Strip(net, segment, line.tint) { id -> stationSheet = id } }
                    }
                }
                inRoute -> {
                    // Pinned: the list can draw once more after leaving the route, when the stations are already cleared.
                    val start = from ?: return@LazyColumn
                    val end = to ?: return@LazyColumn
                    val route = net.route(start, end)
                    item {
                        RouteHeader(net, start, end, route) { val f = from; from = to; to = f }
                    }
                    if (route != null) item {
                        val key = Metro.stopKey(city, start) to Metro.stopKey(city, end)
                        RideNow(net, route, now, currency, MetroHabits.usualFare(cityRides, key.first, key.second), cardFor(city))
                    }
                    if (route == null) item { Text("No way between these two yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    else route.legs.forEachIndexed { i, leg ->
                        route.walks[i]?.let { w ->
                            item { Step(Icons.AutoMirrored.Rounded.DirectionsWalk, "Walk to ${net.station(w.to)?.name}", "about ${w.minutes} min, outside the gates") }
                        }
                        if (i > 0 && i !in route.walks) item {
                            Step(Icons.Rounded.SyncAlt, "Change at ${net.station(leg.from)?.name}", "to the ${leg.line.name}", leg.line.tint)
                        }
                        item(key = "leg$i") {
                            LegCard(net, leg, towards(net, leg.line, leg.from, leg.to).let { if (it == "the ring") "round the ring via ${net.station(leg.stationIds[1])?.name}" else "towards $it" })
                        }
                    }
                    route?.walks?.get(route.legs.size)?.let { w ->
                        item { Step(Icons.AutoMirrored.Rounded.DirectionsWalk, "Walk to ${net.station(w.to)?.name}", "about ${w.minutes} min") }
                    }
                    net.station(end)?.takeIf { it.exits.isNotEmpty() }?.let { st ->
                        item { ExitsCard(st) }
                    }
                    val key = Metro.stopKey(city, start) to Metro.stopKey(city, end)
                    val taken = cityRides.count { setOf(it.from, it.to) == setOf(key.first, key.second) }
                    if (taken > 0) item {
                        val fare = MetroHabits.usualFare(cityRides, key.first, key.second)
                        Text(
                            buildString {
                                append(if (taken == 1) "You've ridden this once" else "You've ridden this $taken times")
                                if (fare != null) append(" · usually ${MoneyFormat.format(fare, currency)}")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item { Text(asOf(net), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                else -> {
                    item {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Metro.CITIES.forEach { c ->
                                FilterChip(selected = c == city, onClick = { if (c != city) { city = c; from = null; to = null; query = "" } }, label = { Text(cityLabel(c)) })
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            placeholder = { Text(if (from == null) "Where from?" else "To where, from ${from?.let { net.station(it)?.name }}?") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MetroPick.banner(this, net, city)
                    if (query.isNotBlank()) {
                        items(net.search(query).take(12), key = { "s" + it.id }) { s ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    pickStation(s.id, from, to) { f, t -> from = f; to = t }
                                    query = ""
                                }.padding(vertical = 10.dp),
                            ) {
                                LineDots(net, s.id)
                                Text(s.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Text(net.linesAt(s.id).joinToString(", ") { it.name.removeSuffix(" Line") }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        val yours = MetroHabits.routes(cityRides, LocalDate.now().toEpochDay(), LocalTime.now().hour, limit = 5)
                        val card = cardFor(city)
                        yours.firstOrNull()?.let { top ->
                            val f = Metro.splitStop(top.from)?.second
                            val t = Metro.splitStop(top.to)?.second
                            val route = if (f != null && t != null) net.route(f, t) else null
                            if (route != null) item {
                                CommuteCard(net, f!!, t!!, route, now, currency, MetroHabits.usualFare(cityRides, top.from, top.to), card) { from = f; to = t }
                            }
                        }
                        if (yours.isEmpty() && card != null) item { CardLine(card, null, currency) }
                        if (yours.isNotEmpty()) {
                            item { Label("Your rides") }
                            items(yours, key = { "r" + it.from + it.to }) { r ->
                                val f = Metro.splitStop(r.from)?.second
                                val t = Metro.splitStop(r.to)?.second
                                Surface(
                                    onClick = { from = f; to = t },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${f?.let { net.station(it)?.name }} → ${t?.let { net.station(it)?.name }}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                        Text("${r.rides}×", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            val month = LocalDate.now().withDayOfMonth(1).toEpochDay()
                            val thisMonth = cityRides.filter { it.epochDay >= month }
                            if (thisMonth.isNotEmpty()) item {
                                Text(
                                    "${thisMonth.size} rides this month · ${MoneyFormat.format(thisMonth.sumOf { it.amountMinor }, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        item { Label("Lines") }
                        items(net.lines, key = { "l" + it.id }) { l -> LineCard(net, l, city) { onOpen(city, l.id, null, null) } }
                        if (net.guide.isNotEmpty() || net.fareTables.isNotEmpty()) {
                            item { Label("Riding in ${net.name}") }
                            if (net.fareTables.isNotEmpty()) item { FaresCard(net) }
                            items(net.guide, key = { "g" + it.title }) { tip -> GuideCard(tip) }
                        }
                        item { Text(asOf(net), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}

/** The first station picked is where from, the next where to. */
private fun pickStation(id: String, from: String?, to: String?, set: (String?, String?) -> Unit) = when {
    from == null || (to != null) -> set(id, null)
    id == from -> set(null, null)
    else -> set(from, id)
}

private fun asOf(net: MetroNetwork) = "Stations and times as of ${net.asOf}. Times are approximate; check at the station."

/** The end of [line] you're heading for, going from [a] to [b]. */
private fun towards(net: MetroNetwork, line: MetroLine, a: String, b: String): String {
    val segment = line.segments.firstOrNull { a in it && b in it } ?: line.segments.first()
    // A ring has no end to head for: name the way it goes instead.
    if (segment.last() in segment.dropLast(1)) return "the ring"
    val end = if (segment.indexOf(b) > segment.indexOf(a)) segment.last() else segment.first()
    return net.station(end)?.name ?: end
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun LineTag(line: MetroLine, extra: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.background(line.tint, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp)) {
            Text(line.name, style = MaterialTheme.typography.labelLarge, color = if (line.tint.luminance() > 0.6f) Color.Black else Color.White)
        }
        extra?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

@Composable
private fun LineTimes(line: MetroLine) {
    val parts = listOfNotNull(
        line.firstTrain?.let { "First $it" },
        line.lastTrain?.let { "Last $it" },
        when {
            line.peakEveryMin != null && line.offPeakEveryMin != null && line.peakEveryMin != line.offPeakEveryMin -> "every ${line.peakEveryMin}–${line.offPeakEveryMin} min"
            line.peakEveryMin != null -> "every ${line.peakEveryMin} min"
            else -> null
        },
    )
    if (parts.isNotEmpty()) Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun LineCard(net: MetroNetwork, line: MetroLine, city: String, onClick: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    MetroPrefs.flipped // redraw when flipped
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.width(6.dp).height(44.dp).background(line.tint, RoundedCornerShape(3.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(line.name + if (line.isPartlyOpen) " · part open" else "", style = MaterialTheme.typography.titleMedium)
                val ends = MetroPrefs.ends(context, city, line) { net.station(it)?.name ?: it }.let { (a, b) -> "$a – $b" }
                Text("$ends · ${line.stationIds.size} stations", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LineTimes(line)
            }
        }
    }
}

@Composable
private fun RouteHeader(net: MetroNetwork, from: String, to: String, route: MetroRoute?, onSwap: () -> Unit) {
    val first = route?.legs?.firstOrNull()?.line?.tint ?: MaterialTheme.colorScheme.primary
    val last = route?.legs?.lastOrNull()?.line?.tint ?: first
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    EndRow(first, net.station(from)?.name.orEmpty())
                    Box(Modifier.padding(start = 5.dp).width(2.dp).height(14.dp).background(MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.3f)))
                    EndRow(last, net.station(to)?.name.orEmpty())
                }
                IconButton(onClick = onSwap) { Icon(Icons.Rounded.SwapVert, contentDescription = "Swap") }
            }
            if (route != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                Pill("~${com.justtrack.app.domain.MetroTimes.minutes(route)} min")
                Pill("${route.stops} stops")
                Pill("${"%.1f".format(com.justtrack.app.domain.MetroTimes.km(route))} km")
                Pill(when (route.changes) { 0 -> "No change"; 1 -> "1 change"; else -> "${route.changes} changes" })
            }
        }
    }
}

@Composable
private fun EndRow(tint: Color, name: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(12.dp).border(3.dp, tint, CircleShape))
        Text(name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun Pill(text: String) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)) {
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
    }
}

/** A step between rides: a change of line, or a walk. */
@Composable
private fun Step(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, detail: String, tint: Color? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 2.dp)) {
        Surface(shape = CircleShape, color = (tint ?: MaterialTheme.colorScheme.tertiary).copy(alpha = 0.2f)) {
            Icon(icon, contentDescription = null, modifier = Modifier.padding(6.dp).size(18.dp), tint = tint ?: MaterialTheme.colorScheme.tertiary)
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One ride on one line: where you get on and off, with the stops between folded away. */
@Composable
private fun LegCard(net: MetroNetwork, leg: com.justtrack.app.domain.MetroLeg, towardsText: String) {
    var open by rememberSaveable(leg.from, leg.to) { mutableStateOf(false) }
    val between = leg.stationIds.size - 2
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.animateContentSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LineTag(leg.line, towardsText)
            Strip(net, if (open || between <= 1) leg.stationIds else listOf(leg.stationIds.first(), leg.stationIds.last()), leg.line.tint, ends = true)
            if (between > 1) androidx.compose.material3.TextButton(onClick = { open = !open }) {
                Text(if (open) "Hide the stops" else "$between stops in between")
            }
        }
    }
}

/** Where to get out at the end: each gate and what it's near. */
@Composable
private fun ExitsCard(station: com.justtrack.app.domain.MetroStation) {
    var open by rememberSaveable(station.id) { mutableStateOf(false) }
    Surface(onClick = { open = !open }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.animateContentSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Exits at ${station.name}", style = MaterialTheme.typography.titleSmall)
            val shown = if (open) station.exits else station.exits.take(3)
            shown.forEach { exit ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
                        Text(exit.gate, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                    Text(exit.towards ?: "—", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    if (exit.lift) Icon(Icons.Rounded.Elevator, contentDescription = "Lift", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (station.exits.size > 3) Text(if (open) "Less" else "All ${station.exits.size} exits", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("Unofficial, from OpenStreetMap", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Stations as a metro strip: a line in [color] with a dot at each stop, a ring where other lines meet
 * (shown as their own dots), and the ends drawn bigger when it's a route.
 */
@Composable
private fun Strip(net: MetroNetwork, stationIds: List<String>, color: Color, ends: Boolean = false, onStation: ((String) -> Unit)? = null) {
    Column {
        stationIds.forEachIndexed { i, id ->
            val first = i == 0
            val last = i == stationIds.lastIndex
            val big = ends && (first || last)
            val change = net.isInterchange(id)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp)
                    .then(if (onStation != null) Modifier.clickable { onStation(id) } else Modifier),
            ) {
                Box(Modifier.width(28.dp).height(40.dp), contentAlignment = Alignment.Center) {
                    Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.width(6.dp).weight(1f).background(if (first) Color.Transparent else color))
                        Box(Modifier.width(6.dp).weight(1f).background(if (last) Color.Transparent else color))
                    }
                    val size = if (big || change) 16.dp else 10.dp
                    Box(
                        Modifier.size(size).background(if (change || big) MaterialTheme.colorScheme.surface else color, CircleShape)
                            .border(if (change || big) 3.dp else 0.dp, if (change || big) color else Color.Transparent, CircleShape),
                    )
                }
                Text(
                    net.station(id)?.name ?: id,
                    style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                if (change) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        net.linesAt(id).filter { it.tint != color }.forEach { Box(Modifier.size(10.dp).background(it.tint, CircleShape)) }
                    }
                }
            }
        }
    }
}

/** Your metro card in a city: what's on it, and a way to top it up. */
data class MetroCardInfo(val name: String, val balanceMinor: Long, val low: Boolean, val onTopUp: () -> Unit)

private fun dayOf(now: java.time.LocalDateTime) = now.dayOfWeek.value

/** "Next in 4 min · then every 6 · last 23:12", or when the first one comes. */
@Composable
private fun NextTrainLine(net: MetroNetwork, leg: com.justtrack.app.domain.MetroLeg, now: java.time.LocalDateTime, big: Boolean = false) {
    val next = com.justtrack.app.domain.MetroTimes.nextTrain(net, leg, now.hour * 60 + now.minute, dayOf(now))
    val (head, rest) = when (next) {
        is com.justtrack.app.domain.MetroTimes.NextTrain.Running -> (if (next.inMin <= 0) "Due now" else "Next in ~${next.inMin} min") to buildString {
            append("then every ${next.everyMin} min")
            next.lastAt?.let { last ->
                val left = last - (now.hour * 60 + now.minute).let { if (last > 1440 && it < 240) it + 1440 else it }
                append(if (left in 0..60) " · last train in $left min!" else " · last ~${com.justtrack.app.domain.MetroTimes.clock(last)}")
            }
        }
        is com.justtrack.app.domain.MetroTimes.NextTrain.First -> "First train ~${com.justtrack.app.domain.MetroTimes.clock(next.at)}" to "not running yet"
        is com.justtrack.app.domain.MetroTimes.NextTrain.Done -> "No more trains tonight" to (next.at?.let { "first tomorrow ~${com.justtrack.app.domain.MetroTimes.clock(it)}" } ?: "")
        com.justtrack.app.domain.MetroTimes.NextTrain.Unknown -> return
    }
    val urgent = next is com.justtrack.app.domain.MetroTimes.NextTrain.Done || (next is com.justtrack.app.domain.MetroTimes.NextTrain.Running && next.lastAt?.let { it - (now.hour * 60 + now.minute) in 0..60 } == true)
    Column {
        Text(head, style = if (big) MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.titleMedium, color = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        if (rest.isNotEmpty()) Text(rest, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun fareText(fare: com.justtrack.app.domain.MetroTimes.Fare, currency: String): String = buildString {
    append(MoneyFormat.format(fare.fare * 100L, currency))
    if (fare.cardFare < fare.fare) append(" · ${MoneyFormat.format(fare.cardFare * 100L, currency)} with card")
    if (fare.tickets > 1) append(" · ${fare.tickets} tickets")
}

/** Right now on this route: the next train from where you start, what it costs, and what your card has. */
private enum class PlanMode { NOW, LEAVE, ARRIVE }

/**
 * The ride, now or later: the next train and when you get in; or, for a time you pick, the train to take,
 * when to be at the station, and the trains either side. Then the fare and your card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RideNow(net: MetroNetwork, route: MetroRoute, now: java.time.LocalDateTime, currency: String, usualMinor: Long?, card: MetroCardInfo?) {
    var mode by rememberSaveable { mutableStateOf(PlanMode.NOW) }
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    var asking by remember { mutableStateOf<PlanMode?>(null) }
    val nowMin = now.hour * 60 + now.minute
    val at = picked ?: nowMin
    // A time well before now is for tomorrow.
    val tomorrow = mode != PlanMode.NOW && at < nowMin - 30
    val day = if (tomorrow) now.dayOfWeek.value % 7 + 1 else now.dayOfWeek.value
    val sunday = day == 7
    val fareMinute = if (mode == PlanMode.NOW) nowMin else at
    val fare = com.justtrack.app.domain.MetroTimes.fare(net, route, sunday, offPeak = !com.justtrack.app.domain.MetroTimes.isPeak(net, fareMinute, sunday))
    val leg = route.legs.firstOrNull()
    val clock = com.justtrack.app.domain.MetroTimes::clock
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(selected = mode == PlanMode.NOW, onClick = { mode = PlanMode.NOW; picked = null }, label = { Text("Now") })
                FilterChip(
                    selected = mode == PlanMode.LEAVE,
                    onClick = { asking = PlanMode.LEAVE },
                    label = { Text(if (mode == PlanMode.LEAVE) "Leave at ${clock(at)}" else "Leave at…") },
                )
                FilterChip(
                    selected = mode == PlanMode.ARRIVE,
                    onClick = { asking = PlanMode.ARRIVE },
                    label = { Text(if (mode == PlanMode.ARRIVE) "Get in by ${clock(at)}" else "Get in by…") },
                )
            }
            if (leg != null) {
                val towardsText = "${net.station(leg.from)?.name} · towards ${towards(net, leg.line, leg.from, leg.to)}"
                if (mode == PlanMode.NOW) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LegLabel(leg.line.tint, towardsText)
                        NextTrainLine(net, leg, now, big = true)
                    }
                    val arrive = now.plusMinutes(com.justtrack.app.domain.MetroTimes.minutes(route).toLong())
                    Text("Leave now and you're in by about ${"%02d:%02d".format(arrive.hour, arrive.minute)}", style = MaterialTheme.typography.bodyMedium)
                } else {
                    val plan = if (mode == PlanMode.LEAVE) com.justtrack.app.domain.MetroTimes.leaveAt(net, route, at, day)
                    else com.justtrack.app.domain.MetroTimes.arriveBy(net, route, at, day)
                    if (plan == null) {
                        Text(
                            if (mode == PlanMode.LEAVE) "No trains after ${clock(at)}${if (tomorrow) " tomorrow" else ""}." else "No train gets you in by ${clock(at)}. The first ones start later.",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LegLabel(leg.line.tint, towardsText + if (tomorrow) " · tomorrow" else "")
                        Text("Take the ${clock(plan.board)}", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            "Be at the station by ${clock(plan.board - BUFFER_MIN)} · in by about ${clock(plan.arrive)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        val others = buildList {
                            if (plan.earlier.isNotEmpty()) add("earlier ${plan.earlier.joinToString(", ") { clock(it) }}")
                            if (plan.later.isNotEmpty()) add(if (mode == PlanMode.ARRIVE) "${clock(plan.later.first())} is too late" else "then ${plan.later.joinToString(", ") { clock(it) }}")
                        }
                        if (others.isNotEmpty()) Text(others.joinToString(" · ").replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (fare != null || usualMinor != null || card != null) {
                androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (fare != null || usualMinor != null) Row(verticalAlignment = Alignment.Top) {
                    Text("Fare", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        if (fare != null) Text(fareText(fare, currency), style = MaterialTheme.typography.titleSmall)
                        if (usualMinor != null) Text("you usually pay ${MoneyFormat.format(usualMinor, currency)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (fare != null && fare.tickets > 1) Text("separate tickets", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (card != null) CardLine(card, fare?.cardFare?.let { it * 100L } ?: usualMinor, currency)
            }
            Text("Estimated from the timetable, not live.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    asking?.let { which ->
        val start = picked ?: ((nowMin / 15 + 2) * 15).coerceAtMost(23 * 60 + 45)
        val state = androidx.compose.material3.rememberTimePickerState(initialHour = start / 60, initialMinute = start % 60)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(if (which == PlanMode.LEAVE) "Leave at" else "Get in by") },
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { androidx.compose.material3.TimePicker(state) } },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { mode = which; picked = state.hour * 60 + state.minute; asking = null }) { Text("OK") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { asking = null }) { Text("Cancel") } },
        )
    }
}

/** Minutes to get through the gates and down to the platform. */
private const val BUFFER_MIN = 5

@Composable
private fun LegLabel(tint: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(10.dp).background(tint, CircleShape))
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

/** "₹230 on Namma card · about 6 rides", with a top-up when it's low. */
@Composable
private fun CardLine(card: MetroCardInfo, rideMinor: Long?, currency: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("${MoneyFormat.format(card.balanceMinor, currency)} on ${card.name}", style = MaterialTheme.typography.bodyMedium, color = if (card.low) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            rideMinor?.takeIf { it > 0 }?.let { r ->
                val n = card.balanceMinor / r
                Text(if (n <= 0) "Not enough for this ride" else "About $n ride${if (n == 1L) "" else "s"} like this", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        androidx.compose.material3.FilledTonalButton(onClick = card.onTopUp) { Text("Top up") }
    }
}

/** The route you ride most, ready to go: next train, fare and card. */
@Composable
private fun CommuteCard(net: MetroNetwork, from: String, to: String, route: MetroRoute, now: java.time.LocalDateTime, currency: String, usualMinor: Long?, card: MetroCardInfo?, onOpen: () -> Unit) {
    val minute = now.hour * 60 + now.minute
    val sunday = now.dayOfWeek.value == 7
    val fare = com.justtrack.app.domain.MetroTimes.fare(net, route, sunday, offPeak = !com.justtrack.app.domain.MetroTimes.isPeak(net, minute, sunday))
    Surface(onClick = onOpen, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Your usual ride", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text("${net.station(from)?.name} → ${net.station(to)?.name}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            route.legs.firstOrNull()?.let { NextTrainLine(net, it, now, big = true) }
            Text(
                listOfNotNull(
                    "about ${com.justtrack.app.domain.MetroTimes.minutes(route)} min",
                    (usualMinor ?: fare?.cardFare?.let { it * 100L })?.let { MoneyFormat.format(it, currency) },
                    route.changeAt.firstOrNull()?.let { "change at ${net.station(it)?.name}" },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (card != null) CardLine(card, usualMinor ?: fare?.cardFare?.let { it * 100L }, currency)
        }
    }
}

@Composable
private fun FaresCard(net: MetroNetwork) {
    var open by remember { mutableStateOf(false) }
    Surface(onClick = { open = !open }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.animateContentSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Fares", style = MaterialTheme.typography.titleMedium)
            net.fareTables.firstOrNull { !it.slabs.isNullOrEmpty() }?.let { t ->
                val slabs = t.slabs.orEmpty()
                Text(
                    "From ₹${slabs.minOf { it.fare }} to ₹${slabs.maxOf { it.fare }}, by distance" + (t.cardDiscountPct?.let { " · ${it.toInt()}% off with a card" } ?: "") + " · tap for the table",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (open) net.fareTables.forEach { table ->
                if (net.fareTables.size > 1) Text(net.lines.filter { it.id in table.lines }.joinToString(", ") { it.name }, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                val byStops = table.basis == "stations"
                val unit = if (byStops) "stops" else "km"
                var lower = 0.0
                if (table.basis == "flat") Text("₹${table.slabs?.firstOrNull()?.fare} for any ride" + (table.pairFares.firstOrNull()?.let { " (₹${it.fare} for a few longer pairs)" } ?: ""), style = MaterialTheme.typography.bodyMedium)
                else if (table.basis == "stationPair") Text("By station: ₹${table.matrix?.flatten()?.filter { it > 0 }?.minOrNull()} to ₹${table.matrix?.flatten()?.maxOrNull()}", style = MaterialTheme.typography.bodyMedium)
                else table.slabs.orEmpty().sortedBy { (if (byStops) it.upToStations?.toDouble() else it.upToKm) ?: Double.MAX_VALUE }.forEach { slab ->
                    val upTo = if (byStops) slab.upToStations?.toDouble() else slab.upToKm
                    Row(Modifier.fillMaxWidth()) {
                        Text(upTo?.let { "${lower.fmt()}–${it.fmt()} $unit" } ?: "Over ${lower.fmt()} $unit", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("₹${slab.fare}", style = MaterialTheme.typography.bodyMedium)
                    }
                    lower = upTo ?: lower
                }
                table.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

private fun Double.fmt(): String = if (this % 1.0 == 0.0) toInt().toString() else toString()

@Composable
private fun GuideCard(tip: com.justtrack.app.domain.MetroTip) {
    var open by remember { mutableStateOf(false) }
    val quick = tip.quick ?: tip.text.substringBefore(". ").let { if (it.length < tip.text.length) "$it." else it }
    Surface(onClick = { open = !open }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(guideIcon(tip.title), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(8.dp).size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tip.title, style = MaterialTheme.typography.titleMedium)
                Text(quick, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                if (open && tip.text != quick) Text(tip.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A picture for each kind of tip, from its title. */
private fun guideIcon(title: String): androidx.compose.ui.graphics.vector.ImageVector {
    val t = title.lowercase()
    val i = androidx.compose.material.icons.Icons.Rounded
    return when {
        "airport" in t -> i.Flight
        "card" in t || "saving" in t || "pass" in t -> i.CreditCard
        "pay" in t || "ticket" in t || "token" in t || "qr" in t -> i.QrCode2
        "rush" in t || "peak" in t || "crowd" in t -> i.Groups
        "first" in t || "last" in t || "hour" in t || "timing" in t || "time" in t -> i.Schedule
        "chang" in t || "interchange" in t || "transfer" in t -> i.SyncAlt
        "women" in t || "ladies" in t -> i.Woman
        "bag" in t || "luggage" in t -> i.Luggage
        "help" in t || "lost" in t || "emergenc" in t -> i.SupportAgent
        "food" in t || "eat" in t || "rules" in t -> i.NoFood
        "lift" in t || "access" in t || "wheelchair" in t -> i.Accessible
        "park" in t -> i.LocalParking
        "bus" in t || "feeder" in t || "last mile" in t || "getting" in t -> i.DirectionsBus
        "exit" in t || "gate" in t -> i.Logout
        else -> i.Info
    }
}

