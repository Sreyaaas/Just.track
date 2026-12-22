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
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.focusRequester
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
    // Which end a station is being looked for, if either.
    var picking by rememberSaveable { mutableStateOf(PICK_NONE) }
    BackHandler(enabled = picking != PICK_NONE) { picking = PICK_NONE; query = "" }
    fun pick(id: String) {
        query = ""
        if (picking == PICK_TO) { to = id; if (from == id) from = null } else { from = id; if (to == id) to = null }
        picking = if (from == null) PICK_FROM else if (to == null) PICK_TO else PICK_NONE
    }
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
                title = { Text(network?.lines?.firstOrNull { it.id == openLine }?.name ?: if (inRoute) "Your ride" else "Metro", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        when {
                            picking != PICK_NONE -> { picking = PICK_NONE; query = "" }
                            inRoute && startTo == null -> { from = null; to = null }
                            else -> onBack()
                        }
                    }) {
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
                    item { LineSign(net, line, city) }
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
                    if (route == null) item {
                        Text("No way between ${net.station(start)?.name} and ${net.station(end)?.name} yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val key = Metro.stopKey(city, start) to Metro.stopKey(city, end)
                        item(key = "ride") {
                            RideBoard(net, route, now, currency, MetroHabits.usualFare(cityRides, key.first, key.second), cardFor(city)) { val f = from; from = to; to = f }
                        }
                        item(key = "journey") { Journey(net, route) }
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
                    if (picking == PICK_NONE) item(key = "cities") {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Metro.CITIES.forEach { c ->
                                FilterChip(selected = c == city, onClick = { if (c != city) { city = c; from = null; to = null; query = "" } }, label = { Text(cityLabel(c)) })
                            }
                        }
                    }
                    val yours = MetroHabits.routes(cityRides, LocalDate.now().toEpochDay(), LocalTime.now().hour, limit = 5).mapNotNull { r ->
                        val f = Metro.splitStop(r.from)?.second ?: return@mapNotNull null
                        val t = Metro.splitStop(r.to)?.second ?: return@mapNotNull null
                        net.route(f, t)?.let { r to it }
                    }
                    val card = cardFor(city)
                    val minute = now.hour * 60 + now.minute
                    if (picking == PICK_NONE) {
                        val top = yours.firstOrNull()
                        if (top != null) {
                            val (habit, route) = top
                            val paid = MetroHabits.usualFare(cityRides, habit.from, habit.to) ?: fareNow(net, route, now)?.cardFare?.let { it * 100L }
                            item(key = "usual") {
                                MetroBoard(
                                    net, route, "Your usual ride", boardNow(net, route.legs.first(), minute, dayOf(now)) ?: rideLength(route),
                                    listOfNotNull("${com.justtrack.app.domain.MetroTimes.minutes(route)} min ride", paid?.let { MoneyFormat.format(it, currency) }, changesText(net, route)),
                                    onClick = { from = Metro.splitStop(habit.from)?.second; to = Metro.splitStop(habit.to)?.second },
                                )
                            }
                            if (card != null) item(key = "card") { MetroCardStrip(card, paid, currency) }
                        } else if (card != null) item(key = "card") { MetroCardStrip(card, null, currency) }
                    }
                    item(key = "planner") {
                        MetroPlanner(from?.let { net.station(it)?.name }, to?.let { net.station(it)?.name }, picking, { picking = it; query = "" }) { val f = from; from = to; to = f }
                    }
                    if (picking != PICK_NONE) {
                        item(key = "search") {
                            val focus = remember { androidx.compose.ui.focus.FocusRequester() }
                            androidx.compose.runtime.LaunchedEffect(picking) { focus.requestFocus() }
                            com.justtrack.app.ui.components.SlimSearch(
                                query, { query = it }, if (picking == PICK_FROM) "Which station are you starting from?" else "Which station are you going to?",
                                Modifier.focusRequester(focus),
                            )
                        }
                        val found = if (query.isNotBlank()) net.search(query).take(12)
                        else MetroHabits.recentStations(cityRides).mapNotNull { k -> Metro.splitStop(k)?.second?.let(net::station) }.filter { it.id != from && it.id != to }.take(6)
                        if (query.isBlank() && found.isNotEmpty()) item(key = "recent") { Label("Stations you use") }
                        if (query.isNotBlank() && found.isEmpty()) item(key = "none") {
                            Text("No station called \"$query\" in ${net.name}.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        items(found, key = { "s" + it.id }) { s ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth().clickable { pick(s.id) }.padding(vertical = 10.dp),
                            ) {
                                LineDots(net, s.id)
                                Text(s.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Text(net.linesAt(s.id).joinToString(", ") { it.name.removeSuffix(" Line") }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        MetroPick.banner(this, net, city)
                        val others = yours.drop(1)
                        if (others.isNotEmpty()) {
                            item { Label("Your other rides") }
                            item(key = "rides") {
                                Group(others) { (habit, route) ->
                                    val leg = route.legs.first()
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().clickable { from = Metro.splitStop(habit.from)?.second; to = Metro.splitStop(habit.to)?.second }.padding(horizontal = 14.dp, vertical = 12.dp),
                                    ) {
                                        Box(Modifier.size(10.dp).background(leg.line.tint, CircleShape))
                                        Text(
                                            "${net.station(leg.from)?.name} → ${net.station(route.legs.last().to)?.name}", style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                                        )
                                        nextHead(com.justtrack.app.domain.MetroTimes.nextTrain(net, leg, minute, dayOf(now)))?.let {
                                            Text(it.removePrefix("Next "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                        val month = LocalDate.now().withDayOfMonth(1).toEpochDay()
                        val thisMonth = cityRides.filter { it.epochDay >= month }
                        if (thisMonth.isNotEmpty()) item(key = "month") {
                            Text(
                                "${thisMonth.size} ${if (thisMonth.size == 1) "ride" else "rides"} this month · ${MoneyFormat.format(thisMonth.sumOf { it.amountMinor }, currency, masked = com.justtrack.app.ui.theme.LocalPrivacyBlur.current)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        item { Label("Lines") }
                        item(key = "lines") { Group(net.lines) { l -> LineRow(net, l, city) { onOpen(city, l.id, null, null) } } }
                        if (net.guide.isNotEmpty() || net.fareTables.isNotEmpty()) {
                            item { Label("Good to know") }
                            if (net.fareTables.isNotEmpty()) item { FaresCard(net) }
                            if (net.guide.isNotEmpty()) item(key = "tips$city") { Tips(net.guide) }
                        }
                        item { Text(asOf(net), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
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
            Text(line.name, style = MaterialTheme.typography.labelLarge, color = line.tint.ink)
        }
        extra?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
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

/** The next train in a few words, or null when the times aren't known. */
private fun nextHead(next: com.justtrack.app.domain.MetroTimes.NextTrain): String? = when (next) {
    is com.justtrack.app.domain.MetroTimes.NextTrain.Running -> if (next.inMin <= 0) "Due now" else "Next in ~${next.inMin} min"
    is com.justtrack.app.domain.MetroTimes.NextTrain.First -> "First train ~${com.justtrack.app.domain.MetroTimes.clock(next.at)}"
    is com.justtrack.app.domain.MetroTimes.NextTrain.Done -> "No more trains tonight"
    com.justtrack.app.domain.MetroTimes.NextTrain.Unknown -> null
}

private fun fareText(fare: com.justtrack.app.domain.MetroTimes.Fare, currency: String): String = buildString {
    append(MoneyFormat.format(fare.fare * 100L, currency))
    if (fare.cardFare < fare.fare) append(" · ${MoneyFormat.format(fare.cardFare * 100L, currency)} with card")
    if (fare.tickets > 1) append(" · ${fare.tickets} tickets")
}

private enum class PlanMode { NOW, LEAVE, ARRIVE }

/** Minutes to get through the gates and down to the platform. */
private const val BUFFER_MIN = 5

@Composable
private fun FaresCard(net: MetroNetwork) {
    var open by remember { mutableStateOf(false) }
    Surface(onClick = { open = !open }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.animateContentSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Fares", style = MaterialTheme.typography.titleSmall)
            net.fareTables.firstOrNull { !it.slabs.isNullOrEmpty() }?.let { t ->
                val slabs = t.slabs.orEmpty()
                Text(
                    "From ₹${slabs.minOf { it.fare }} to ₹${slabs.maxOf { it.fare }}, by distance" + (t.cardDiscountPct?.let { " · ${it.toInt()}% off with a card" } ?: "") + " · tap for the table",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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

/** Rows in one quiet card, a thin line between them. */
@Composable
private fun <T> Group(rows: List<T>, row: @Composable (T) -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.animateContentSize()) {
            rows.forEachIndexed { i, r ->
                if (i > 0) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 14.dp))
                row(r)
            }
        }
    }
}

/** A line: its name on its colour, all its stops in small, where it ends and how often it runs. */
@Composable
private fun LineRow(net: MetroNetwork, line: MetroLine, city: String, onClick: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    MetroPrefs.flipped // redraw when flipped
    val (a, b) = MetroPrefs.ends(context, city, line) { net.station(it)?.name ?: it }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp)) {
        LineBadge(line)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(line.name + if (line.isPartlyOpen) " · part open" else "", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                everyText(line)?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            MiniTrack(net, line, MetroPrefs.segments(context, city, line).first(), Modifier.padding(vertical = 3.dp))
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(a, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(b, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** The top of a line's page, on the line's own colour like the sign on its platforms. */
@Composable
private fun LineSign(net: MetroNetwork, line: MetroLine, city: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    MetroPrefs.flipped // redraw when flipped
    val (a, b) = MetroPrefs.ends(context, city, line) { net.station(it)?.name ?: it }
    Surface(shape = RoundedCornerShape(20.dp), color = line.tint, contentColor = line.tint.ink, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$a → $b", style = MaterialTheme.typography.titleMedium)
            Text(
                listOfNotNull("${line.stationIds.size} stations", everyText(line)).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
            )
            val times = listOfNotNull(line.firstTrain?.let { "First train $it" }, line.lastTrain?.let { "last $it" })
            if (times.isNotEmpty()) Text(times.joinToString(" · ").replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium)
            line.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/** Tips as short lines; tapping one says the rest. The first few show until you ask for all. */
@Composable
private fun Tips(tips: List<com.justtrack.app.domain.MetroTip>) {
    var all by rememberSaveable { mutableStateOf(false) }
    Column {
        Group(if (all) tips else tips.take(4)) { tip ->
            var open by remember(tip.title) { mutableStateOf(false) }
            val quick = tip.quick ?: tip.text.substringBefore(". ").let { if (it.length < tip.text.length) "$it." else it }
            Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Icon(guideIcon(tip.title), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 1.dp).size(20.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(tip.title, style = MaterialTheme.typography.titleSmall)
                    Text(quick, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (open && tip.text != quick) Text(tip.text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        if (tips.size > 4) androidx.compose.material3.TextButton(onClick = { all = !all }) { Text(if (all) "Show fewer" else "All ${tips.size} tips") }
    }
}

private fun fareNow(net: MetroNetwork, route: MetroRoute, now: java.time.LocalDateTime, minute: Int = now.hour * 60 + now.minute, sunday: Boolean = now.dayOfWeek.value == 7) =
    com.justtrack.app.domain.MetroTimes.fare(net, route, sunday, offPeak = !com.justtrack.app.domain.MetroTimes.isPeak(net, minute, sunday))

private fun changesText(net: MetroNetwork, route: MetroRoute): String = when (route.changes) {
    0 -> "no change"
    1 -> route.changeAt.firstOrNull()?.let { "change at ${net.station(it)?.name}" } ?: "1 change"
    else -> "${route.changes} changes"
}

/** For a line whose times aren't known: how long the ride takes instead. */
private fun rideLength(route: MetroRoute) = BoardSays("The ride, about", "${com.justtrack.app.domain.MetroTimes.minutes(route)}", "min", "Train times for this line aren't known")

/**
 * The ride, now or later: the next train and when you get in; or, for a time you pick, the train to take,
 * when to be at the station, and the trains either side. Then the fare and your card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RideBoard(net: MetroNetwork, route: MetroRoute, now: java.time.LocalDateTime, currency: String, usualMinor: Long?, card: MetroCardInfo?, onSwap: () -> Unit) {
    var mode by rememberSaveable { mutableStateOf(PlanMode.NOW) }
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    var asking by remember { mutableStateOf<PlanMode?>(null) }
    val nowMin = now.hour * 60 + now.minute
    val at = picked ?: nowMin
    // A time well before now is for tomorrow.
    val tomorrow = mode != PlanMode.NOW && at < nowMin - 30
    val day = if (tomorrow) now.dayOfWeek.value % 7 + 1 else now.dayOfWeek.value
    val fare = fareNow(net, route, now, if (mode == PlanMode.NOW) nowMin else at, day == 7)
    val leg = route.legs.first()
    val clock = com.justtrack.app.domain.MetroTimes::clock
    val ride = com.justtrack.app.domain.MetroTimes.minutes(route)
    val says = if (mode == PlanMode.NOW) boardNow(net, leg, nowMin, day) ?: rideLength(route) else {
        val plan = if (mode == PlanMode.LEAVE) com.justtrack.app.domain.MetroTimes.leaveAt(net, route, at, day) else com.justtrack.app.domain.MetroTimes.arriveBy(net, route, at, day)
        if (plan == null) BoardSays(
            if (mode == PlanMode.LEAVE) "No trains after ${clock(at)}${if (tomorrow) " tomorrow" else ""}" else "No train gets you in by ${clock(at)}", "None", "", "Try another time", urgent = true,
        ) else BoardSays(
            if (tomorrow) "Tomorrow, the train at about" else "Take the train at about", clock(plan.board), "",
            listOfNotNull(
                "be there by ${clock(plan.board - BUFFER_MIN)}",
                "in by ~${clock(plan.arrive)}",
                plan.earlier.takeIf { it.isNotEmpty() }?.let { e -> "earlier ${e.joinToString(", ") { clock(it) }}" },
                plan.later.takeIf { it.isNotEmpty() }?.let { l -> if (mode == PlanMode.ARRIVE) "${clock(l.first())} is too late" else "then ${l.joinToString(", ") { clock(it) }}" },
            ).joinToString(" · ").replaceFirstChar { it.uppercase() },
        )
    }
    val running = com.justtrack.app.domain.MetroTimes.nextTrain(net, leg, nowMin, day) as? com.justtrack.app.domain.MetroTimes.NextTrain.Running
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MetroBoard(
            net, route, "Towards ${towards(net, leg.line, leg.from, leg.to)}", says,
            listOfNotNull(
                if (mode == PlanMode.NOW && running != null) "in by ~${clock((nowMin + running.inMin + ride) % 1440)}" else null,
                "$ride min", "${route.stops} ${if (route.stops == 1) "stop" else "stops"}", "${"%.1f".format(com.justtrack.app.domain.MetroTimes.km(route))} km", changesText(net, route),
            ),
            onSwap = onSwap,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                BoardChip("Now", mode == PlanMode.NOW) { mode = PlanMode.NOW; picked = null }
                BoardChip(if (mode == PlanMode.LEAVE) "Leave at ${clock(at)}" else "Leave at…", mode == PlanMode.LEAVE) { asking = PlanMode.LEAVE }
                BoardChip(if (mode == PlanMode.ARRIVE) "Get in by ${clock(at)}" else "Get in by…", mode == PlanMode.ARRIVE) { asking = PlanMode.ARRIVE }
            }
        }
        if (fare != null || usualMinor != null) Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Fare", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    if (fare != null) Text(fareText(fare, currency), style = MaterialTheme.typography.titleSmall)
                    if (usualMinor != null) Text("you usually pay ${MoneyFormat.format(usualMinor, currency)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (card != null) MetroCardStrip(card, fare?.cardFare?.let { it * 100L } ?: usualMinor, currency)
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

/** The whole way in one card: each line you take, its stops folded away, and the changes and walks between. */
@Composable
private fun Journey(net: MetroNetwork, route: MetroRoute) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.animateContentSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            route.legs.forEachIndexed { i, leg ->
                route.walks[i]?.let { w -> Step(Icons.AutoMirrored.Rounded.DirectionsWalk, "Walk to ${net.station(w.to)?.name}", "about ${w.minutes} min, outside the gates") }
                if (i > 0 && i !in route.walks) Step(Icons.Rounded.SyncAlt, "Change at ${net.station(leg.from)?.name}", "to the ${leg.line.name}", leg.line.tint)
                var open by rememberSaveable(leg.from, leg.to) { mutableStateOf(false) }
                val between = leg.stationIds.size - 2
                LineTag(leg.line, towards(net, leg.line, leg.from, leg.to).let { if (it == "the ring") "round the ring via ${net.station(leg.stationIds[1])?.name}" else "towards $it" })
                Strip(net, if (open || between <= 1) leg.stationIds else listOf(leg.from, leg.to), leg.line.tint, ends = true)
                if (between > 1) androidx.compose.material3.TextButton(onClick = { open = !open }) { Text(if (open) "Hide the stops" else "$between stops in between") }
            }
            route.walks[route.legs.size]?.let { w -> Step(Icons.AutoMirrored.Rounded.DirectionsWalk, "Walk to ${net.station(w.to)?.name}", "about ${w.minutes} min") }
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

