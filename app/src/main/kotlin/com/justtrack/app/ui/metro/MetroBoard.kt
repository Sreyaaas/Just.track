package com.justtrack.app.ui.metro

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.MetroLeg
import com.justtrack.app.domain.MetroLine
import com.justtrack.app.domain.MetroNetwork
import com.justtrack.app.domain.MetroRoute
import com.justtrack.app.domain.MetroTimes
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors

// The board is a station sign: dark with amber numbers in light and dark themes alike.
internal val BoardBack = Color(0xFF171B22)
internal val BoardText = Color(0xFFF3F5F8)
internal val BoardSoft = Color(0xFFABB4C1)
internal val BoardAmber = Color(0xFFFFC65C)
internal val BoardRed = Color(0xFFFF9A8F)

/** What the board says: [big] is the number to read from across the room. [near] is how close the train is, 0 to 1; null for no train. */
internal data class BoardSays(val label: String, val big: String, val unit: String, val detail: String, val urgent: Boolean = false, val near: Float? = null)

/** The next train on [leg] right now. */
internal fun boardNow(net: MetroNetwork, leg: MetroLeg, minute: Int, day: Int): BoardSays? = when (val next = MetroTimes.nextTrain(net, leg, minute, day)) {
    is MetroTimes.NextTrain.Running -> {
        val after = MetroTimes.departures(net, leg, minute + next.inMin + 1, minute + next.inMin + 60, day).take(2)
        val left = next.lastAt?.let { last -> last - (if (last > 1440 && minute < 240) minute + 1440 else minute) }
        val lastSoon = left != null && left in 0..60
        BoardSays(
            "Next train, estimated",
            if (next.inMin <= 0) "Now" else "~${next.inMin}",
            if (next.inMin <= 0) "" else "min",
            listOfNotNull(
                after.takeIf { it.isNotEmpty() }?.let { a -> "then " + a.joinToString(", ") { MetroTimes.clock(it) } },
                if (lastSoon) "last train in $left min" else next.lastAt?.let { "last ~${MetroTimes.clock(it)}" },
            ).joinToString(" · "),
            urgent = lastSoon,
            near = 1f - (next.inMin.toFloat() / next.everyMin.coerceAtLeast(1)).coerceIn(0f, 1f),
        )
    }
    is MetroTimes.NextTrain.First -> BoardSays("First train, estimated", MetroTimes.clock(next.at), "", "Not running yet")
    is MetroTimes.NextTrain.Done -> BoardSays(
        "No more trains tonight", next.at?.let { MetroTimes.clock(it) } ?: "Closed", "", when { next.at == null -> ""; next.today -> "First train in the morning, estimated"; else -> "First train tomorrow, estimated" }, urgent = true,
    )
    MetroTimes.NextTrain.Unknown -> null
}

/** A ride on a departure board: when to go, the line it takes drawn stop by stop, and what's worth knowing. */
@Composable
internal fun MetroBoard(
    net: MetroNetwork,
    route: MetroRoute,
    title: String,
    says: BoardSays,
    facts: List<String>,
    onClick: (() -> Unit)? = null,
    onSwap: (() -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(20.dp), color = BoardBack, contentColor = BoardText,
        modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClickLabel = "Open this ride", onClick = onClick) else Modifier),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 24.dp)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = BoardSoft, modifier = Modifier.weight(1f))
                if (onSwap != null) IconButton(onClick = onSwap, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.SwapVert, contentDescription = "Swap", tint = BoardText) }
            }
            Text(says.label, style = MaterialTheme.typography.labelMedium, color = BoardSoft, modifier = Modifier.padding(top = 4.dp))
            Row {
                Text(says.big, style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold), color = if (says.urgent) BoardRed else BoardAmber, modifier = Modifier.alignByBaseline())
                if (says.unit.isNotEmpty()) Text(says.unit, style = MaterialTheme.typography.titleMedium, color = if (says.urgent) BoardRed else BoardAmber, modifier = Modifier.alignByBaseline().padding(start = 6.dp))
            }
            if (says.detail.isNotEmpty()) Text(says.detail, style = MaterialTheme.typography.bodySmall, color = if (says.urgent) BoardRed else BoardSoft)
            RouteTrack(route, says.near, Modifier.fillMaxWidth().padding(top = 12.dp).height(26.dp))
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Spacer(Modifier.weight(LEAD - 0.03f))
                Text(net.station(route.legs.first().from)?.name.orEmpty(), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight((1f - LEAD) / 2))
                Text(net.station(route.walks[route.legs.size]?.to ?: route.legs.last().to)?.name.orEmpty(), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight((1f - LEAD) / 2).padding(start = 12.dp))
            }
            if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = BoardSoft, modifier = Modifier.padding(top = 10.dp))
            if (below != null) Box(Modifier.padding(top = 12.dp)) { below() }
        }
    }
}

/** How much of the track is before your station, for the train to come in on. */
private const val LEAD = 0.2f

/** Every stop of the ride on its lines, with the train closing in on the first one as its time comes. */
@Composable
private fun RouteTrack(route: MetroRoute, near: Float?, modifier: Modifier) {
    val animate = LocalAnimationsEnabled.current
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    // Moves only when the wait changes, never on its own, so it costs nothing while you read.
    val at by animateFloatAsState(if (shown || !animate) near ?: 0f else 0f, if (animate) tween(900) else snap(), label = "train")
    Canvas(modifier) {
        val y = size.height / 2
        val start = size.width * LEAD
        val end = size.width - 8.dp.toPx()
        val gaps = (route.legs.sumOf { it.stops } + route.walks.count { it.key in 1..route.legs.size }).coerceAtLeast(1)
        val step = (end - start) / gaps
        val firstTint = lerp(route.legs.first().line.tint, Color.White, 0.18f)
        drawLine(firstTint.copy(alpha = 0.35f), Offset(0f, y), Offset(start, y), 6.dp.toPx())
        var x = start
        route.legs.forEachIndexed { i, leg ->
            if (i > 0 && i in route.walks) {
                drawLine(BoardSoft, Offset(x, y), Offset(x + step, y), 3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
                x += step
            }
            val tint = lerp(leg.line.tint, Color.White, 0.18f)
            drawLine(tint, Offset(x, y), Offset(x + step * leg.stops, y), 6.dp.toPx())
            if (step > 7.dp.toPx()) for (n in 1 until leg.stops) drawCircle(BoardText, 1.6.dp.toPx(), Offset(x + step * n, y))
            if (i > 0) ring(Offset(x, y))
            x += step * leg.stops
            if (i < route.legs.lastIndex && (i + 1) in route.walks) ring(Offset(x, y))
        }
        ring(Offset(start, y)); ring(Offset(x, y))
        if (near != null) {
            val long = 34.dp.toPx()
            val nose = long + (start + 6.dp.toPx() - long) * at
            train(nose, y, long, route.legs.first().line.tint)
        }
    }
}

private fun DrawScope.ring(at: Offset) {
    drawCircle(BoardText, 7.dp.toPx(), at)
    drawCircle(BoardBack, 4.dp.toPx(), at)
}

private fun DrawScope.train(nose: Float, y: Float, long: Float, tint: Color) {
    val tall = 15.dp.toPx()
    val left = nose - long
    drawRoundRect(BoardText, Offset(left, y - tall / 2), Size(long, tall), CornerRadius(5.dp.toPx()))
    drawRect(tint, Offset(left, y + tall * 0.16f), Size(long, 2.5.dp.toPx()))
    val pane = 5.dp.toPx()
    repeat(4) { drawRoundRect(BoardBack, Offset(left + 4.dp.toPx() + it * (pane + 2.dp.toPx()), y - tall * 0.3f), Size(pane, pane), CornerRadius(1.5.dp.toPx())) }
}

/** A choice on the board, like Now or Leave at. */
@Composable
internal fun BoardChip(text: String, on: Boolean, onClick: () -> Unit) {
    Surface(selected = on, onClick = onClick, shape = CircleShape, color = if (on) BoardAmber else BoardText.copy(alpha = 0.1f), contentColor = if (on) BoardBack else BoardText) {
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
    }
}

/** The card you tap in with: what's on it, how many of this ride that is, and a top-up. */
@Composable
internal fun MetroCardStrip(card: MetroCardInfo, rideMinor: Long?, currency: String) {
    val masked = LocalPrivacyBlur.current
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${MoneyFormat.format(card.balanceMinor, currency, masked = masked)} on ${card.name}", style = MaterialTheme.typography.titleSmall,
                    color = if (card.low) LocalTrackerColors.current.expense else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val rides = rideMinor?.takeIf { it > 0 }?.let { card.balanceMinor / it }
                val note = when {
                    rides == null -> if (card.low) "Running low" else null
                    rides <= 0 -> "Not enough for this ride"
                    else -> "About $rides ${if (rides == 1L) "ride" else "rides"} like this"
                }
                if (note != null && !masked) Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = card.onTopUp, contentPadding = PaddingValues(horizontal = 14.dp), modifier = Modifier.height(36.dp)) { Text("Top up") }
        }
    }
}

/** From and To, one above the other. Tapping one looks for its station. */
@Composable
internal fun MetroPlanner(from: String?, to: String?, picking: Int, onPick: (Int) -> Unit, onSwap: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                End(from, "Where from?", picking == PICK_FROM) { onPick(PICK_FROM) }
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(start = 40.dp))
                End(to, "Where to?", picking == PICK_TO) { onPick(PICK_TO) }
            }
            if (from != null || to != null) IconButton(onClick = onSwap) { Icon(Icons.Rounded.SwapVert, contentDescription = "Swap", tint = cs.onSurfaceVariant) }
        }
    }
}

internal const val PICK_NONE = 0
internal const val PICK_FROM = 1
internal const val PICK_TO = 2

@Composable
private fun End(name: String?, hint: String, on: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 14.dp)) {
        Box(Modifier.size(12.dp).background(if (on || name != null) cs.primary else cs.outlineVariant, CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(5.dp).background(cs.surfaceContainerLow, CircleShape))
        }
        Text(
            name ?: hint, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (name != null) cs.onSurface else if (on) cs.primary else cs.onSurfaceVariant, modifier = Modifier.padding(start = 14.dp),
        )
    }
}

/** Black or white, whichever reads on [this]. */
internal val Color.ink: Color get() = if (0.2126f * red + 0.7152f * green + 0.0722f * blue > 0.6f) Color(0xFF1A1A1A) else Color.White

/** A line's short name on its colour: "P" for Purple, "2A" for Line 2A. */
@Composable
internal fun LineBadge(line: MetroLine) {
    val short = if (line.name.startsWith("Line ")) line.name.removePrefix("Line ").substringBefore(" (").replace(" & ", "/") else line.name.take(1)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(34.dp).background(line.tint, RoundedCornerShape(10.dp))) {
        Text(short, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = line.tint.ink, maxLines = 1)
    }
}

/** The whole line in small: a tick at each stop, and a ring in the other line's colour where you can change. */
@Composable
internal fun MiniTrack(net: MetroNetwork, line: MetroLine, stationIds: List<String>, modifier: Modifier = Modifier) {
    val paper = MaterialTheme.colorScheme.surfaceContainerLow
    val meets = remember(net, line, stationIds) { stationIds.map { id -> net.linesAt(id).firstOrNull { it.id != line.id }?.tint } }
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        if (stationIds.size < 2) return@Canvas
        val y = size.height / 2
        val edge = 5.dp.toPx()
        val step = (size.width - edge * 2) / (stationIds.size - 1)
        drawLine(line.tint, Offset(edge, y), Offset(size.width - edge, y), 4.dp.toPx(), StrokeCap.Round)
        meets.forEachIndexed { i, other ->
            val at = Offset(edge + step * i, y)
            if (other != null) {
                drawCircle(paper, 5.dp.toPx(), at)
                drawCircle(other, 4.dp.toPx(), at, style = Stroke(2.dp.toPx()))
            } else if (step > 5.dp.toPx()) drawCircle(paper, 1.dp.toPx(), at)
        }
    }
}

/** "every 5–10 min", or null when it isn't known. */
internal fun everyText(line: MetroLine): String? {
    val times = listOfNotNull(line.peakEveryMin, line.offPeakEveryMin).distinct().sorted()
    return if (times.isEmpty()) null else "every ${times.joinToString("–")} min"
}
