package com.justtrack.app.ui.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CardMoveEntity
import com.justtrack.app.data.local.CardMoveKind
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.Cards
import com.justtrack.app.domain.Metro
import com.justtrack.app.domain.MetroDesign
import com.justtrack.app.domain.MetroHabits
import com.justtrack.app.domain.MetroMonth
import com.justtrack.app.domain.MetroNetwork
import com.justtrack.app.domain.MetroRoute
import com.justtrack.app.domain.MetroRunway
import com.justtrack.app.domain.MetroTimes
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.metro.BoardAmber
import com.justtrack.app.ui.metro.BoardBack
import com.justtrack.app.ui.metro.BoardRed
import com.justtrack.app.ui.metro.BoardSays
import com.justtrack.app.ui.metro.BoardSoft
import com.justtrack.app.ui.metro.BoardText
import com.justtrack.app.ui.metro.boardNow
import com.justtrack.app.ui.metro.ink
import com.justtrack.app.ui.metro.rememberMetro
import com.justtrack.app.ui.metro.tint
import com.justtrack.app.ui.sections.AmountDialog
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay

/** What the metro card can do outside the card itself; each is null on builds without the metro. */
internal class MetroCardActions(
    val rides: List<MetroHabits.Ride> = emptyList(),
    /** Opens a ride's page. */
    val onRide: (from: String, to: String) -> Unit = { _, _ -> },
    val onMap: (() -> Unit)? = null,
    /** Logs a ride on the card: from, to and the fare. */
    val onLogRide: ((from: String, to: String, fareMinor: Long) -> Unit)? = null,
)

/** Your usual ride from here on, with its next train. */
internal class LiveRide(
    val net: MetroNetwork, val route: MetroRoute, val from: String, val to: String,
    val fromName: String, val toName: String, val says: BoardSays?, val fareMinor: Long?,
)

/** The ride you'd take now, looked at again every 15 seconds. Null until you've logged one with stations. */
@Composable
internal fun rememberLiveRide(city: String?, rides: List<MetroHabits.Ride>): LiveRide? {
    val now by produceState(LocalDateTime.now()) { while (true) { delay(15_000); value = LocalDateTime.now() } }
    val mine = remember(rides, city) { if (city == null) rides else rides.filter { it.from.startsWith("$city:") && it.to.startsWith("$city:") } }
    val top = remember(mine, now.hour, now.toLocalDate()) { MetroHabits.routes(mine, now.toLocalDate().toEpochDay(), now.hour, limit = 1).firstOrNull() } ?: return null
    val (where, f) = Metro.splitStop(top.from) ?: return null
    val t = Metro.splitStop(top.to)?.second ?: return null
    val net = rememberMetro(where) ?: return null
    val route = remember(net, f, t) { net.route(f, t) } ?: return null
    val leg = route.legs.firstOrNull() ?: return null
    val fare = remember(mine, net, route) {
        MetroHabits.usualFare(mine, top.from, top.to) ?: MetroTimes.fare(net, route, sunday = now.dayOfWeek.value == 7)?.let { it.cardFare * 100L }
    }
    return LiveRide(
        net, route, top.from, top.to, net.station(f)?.name ?: return null, net.station(t)?.name ?: return null,
        boardNow(net, leg, now.hour * 60 + now.minute, now.dayOfWeek.value), fare,
    )
}

private fun runwayOf(held: Cards.WithBalance, spends: List<TransactionDetailRow>) =
    MetroRunway.of(spends.filter { it.cardId == held.card.id }.map { MetroRunway.Spend(it.dateEpochDay, Cards.takenBy(it)) }, held.balanceMinor, today())

/** "Runs out around Friday". */
private fun runsOutText(runway: MetroRunway.Runway): String {
    val out = runway.runsOutOn ?: return "Lasts more than a month at your pace"
    return when (val days = out - today()) {
        0L -> "Not enough for today's rides"
        1L -> "Runs out around tomorrow"
        in 2L..6L -> "Runs out around ${LocalDate.ofEpochDay(out).dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}"
        else -> "Runs out around ${dayText(out)}, in $days days"
    }
}

/** The metro card on the page: its picture with your train coming in on it, and a station board under it with what to do. */
@Composable
internal fun MetroCardTile(held: Cards.WithBalance, transactions: List<TransactionDetailRow>, actions: MetroCardActions, onOpen: () -> Unit, onTopUp: () -> Unit) {
    val live = rememberLiveRide(Metro.cityFor(MetroDesign.of(held.card)), if (actions.onMap == null) emptyList() else actions.rides)
    val runway = remember(held, transactions) { runwayOf(held, transactions) }
    Surface(onClick = onOpen, shape = RoundedCornerShape(22.dp), color = BoardBack, contentColor = BoardText, modifier = Modifier.fillMaxWidth()) {
        LiveCard(held, live, runway, actions, onTopUp)
    }
}

/** The picture and the board together, the same outside and inside. Without [onTopUp], topping up is somewhere else on the page. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveCard(held: Cards.WithBalance, live: LiveRide?, runway: MetroRunway.Runway?, actions: MetroCardActions, onTopUp: (() -> Unit)?) {
    val masked = LocalPrivacyBlur.current
    val card = held.card
    Column {
        MetroFace(MetroDesign.of(card) ?: MetroDesign.PLAIN, card.name, MoneyFormat.format(held.balanceMinor, card.currency, masked = masked), arrive = held.balanceMinor, near = live?.says?.near)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            if (live != null) {
                val says = live.says
                val hot = if (says?.urgent == true) BoardRed else BoardAmber
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Open this ride") { actions.onRide(live.from, live.to) }) {
                    if (says != null) Column(Modifier.padding(end = 16.dp)) {
                        Row {
                            Text(says.big, style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = hot, modifier = Modifier.alignByBaseline())
                            if (says.unit.isNotEmpty()) Text(says.unit, style = MaterialTheme.typography.titleSmall, color = hot, modifier = Modifier.alignByBaseline().padding(start = 4.dp))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text("${live.fromName} → ${live.toName}", style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (says != null) Text(
                            listOf(says.label, says.detail).filter { it.isNotEmpty() }.joinToString(". "),
                            style = MaterialTheme.typography.labelMedium, color = if (says.urgent) BoardRed else BoardSoft, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            val note = runway?.let(::runsOutText) ?: if (held.isLow) "Running low" else null
            if (note != null && !masked) Text(note, style = MaterialTheme.typography.bodySmall, color = if (held.isLow) BoardRed else BoardSoft)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val log = actions.onLogRide
                val fare = live?.fareMinor
                if (log != null && live != null && fare != null) RodeIt(if (masked) "Rode it" else "Rode it, ${MoneyFormat.format(fare, card.currency)}") { log(live.from, live.to, fare) }
                if (onTopUp != null) BoardButton("Top up", main = live == null, onClick = onTopUp)
                actions.onMap?.let { map -> BoardButton(if (live == null) "Plan a ride" else "Map", onClick = map) }
            }
        }
    }
}

@Composable
private fun BoardButton(text: String, main: Boolean = false, onClick: () -> Unit) = Button(
    onClick = onClick, contentPadding = PaddingValues(horizontal = 16.dp), modifier = Modifier.height(40.dp),
    colors = ButtonDefaults.buttonColors(if (main) BoardAmber else BoardText.copy(alpha = 0.12f), if (main) BoardBack else BoardText),
) { Text(text, maxLines = 1) }

/** Logs the ride in one tap, then rests a moment so a second tap can't log it twice. */
@Composable
private fun RodeIt(text: String, onRode: () -> Unit) {
    var done by remember { mutableIntStateOf(0) }
    var resting by remember { mutableStateOf(false) }
    LaunchedEffect(done) { if (done > 0) { delay(4_000); resting = false } }
    Button(
        onClick = { if (!resting) { resting = true; done++; onRode() } }, enabled = !resting,
        contentPadding = PaddingValues(horizontal = 16.dp), modifier = Modifier.height(40.dp),
        colors = ButtonDefaults.buttonColors(BoardAmber, BoardBack, BoardText.copy(alpha = 0.12f), BoardText),
    ) {
        if (resting) Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
        Text(if (resting) "Logged" else text, maxLines = 1)
    }
}

/** Everything about a metro card: the live card, how long the money lasts, your month, and every ride. */
@Composable
internal fun MetroCardSheet(
    held: Cards.WithBalance,
    moves: List<CardMoveEntity>,
    spends: List<TransactionDetailRow>,
    actions: MetroCardActions,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onCorrect: (Long) -> Unit,
    onRemoveMove: (CardMoveEntity) -> Unit,
    onSetTopUpLink: (String?) -> Unit,
    /** An amount already paid, or 0 to be asked for one. */
    onTopUp: (Long) -> Unit,
    onOpenEntry: (TransactionDetailRow) -> Unit,
) {
    val masked = LocalPrivacyBlur.current
    val card = held.card
    fun money(minor: Long) = MoneyFormat.format(minor, card.currency, masked = masked)
    var correcting by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf(false) }
    var qrNote by remember { mutableStateOf<String?>(null) }
    val pickQr = rememberQrFromPhoto { read ->
        if (read != null && com.justtrack.app.domain.UpiLink.payeeOf(read) != null) { onSetTopUpLink(read); qrNote = null }
        else qrNote = if (read == null) "Couldn't find a QR in that photo. Try a closer, sharper one." else "That QR isn't a UPI payment QR."
    }
    if (paying) PayTopUpDialog(card, { paying = false }) { onTopUp(it); paying = false }
    if (correcting) AmountDialog(
        "What's on it now?", "Balance (${MoneyFormat.symbolFor(card.currency).trim()})", "Save",
        initial = if (masked) "" else MoneyFormat.formatPlainNumber(held.balanceMinor.coerceAtLeast(0L)),
        allowZero = true, onDismiss = { correcting = false },
    ) { onCorrect(it); correcting = false }

    val live = rememberLiveRide(Metro.cityFor(MetroDesign.of(card)), if (actions.onMap == null) emptyList() else actions.rides)
    val runway = remember(held, spends) { runwayOf(held, spends) }
    EditorSheet(card.name, onDismiss, secure = true) {
        Surface(shape = RoundedCornerShape(22.dp), color = BoardBack, contentColor = BoardText, modifier = Modifier.fillMaxWidth()) {
            // How long it lasts is drawn just below, so the board leaves it out.
            LiveCard(held, live, null, actions, onTopUp = null)
        }
        Money(held, runway, ::money, masked, onTopUp, onPay = if (card.topUpLink != null) ({ paying = true }) else null)
        Month(spends, live?.net, ::money)
        Rides(moves, spends, live?.net, ::money, onRemoveMove, onOpenEntry)
        Heading("This card")
        SecretsPanel(card)
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column {
                Option(Icons.Rounded.Tune, "Correct the balance", "If the gate shows a different number") { correcting = true }
                val link = card.topUpLink
                if (link == null) Option(Icons.Rounded.QrCode, "Add top-up QR (Beta)", qrNote ?: "A photo of the QR on its back, to pay from here") { pickQr() }
                else {
                    Option(Icons.Rounded.QrCode, "Change top-up QR", qrNote ?: "Pays ${com.justtrack.app.domain.UpiLink.payeeOf(link) ?: "the saved QR"}") { pickQr() }
                    Option(Icons.Rounded.Close, "Remove top-up QR", null) { onSetTopUpLink(null) }
                }
                Option(Icons.Rounded.Edit, "Edit card", "Name, look and low balance alert", onEdit)
            }
        }
    }
}

@Composable
private fun Heading(text: String) = Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))

@Composable
private fun Option(icon: ImageVector, title: String, note: String?, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Icon(icon, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (note != null) Text(note, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

/** The week ahead, a stop for each day the money reaches, and the top-up that covers a usual week. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Money(held: Cards.WithBalance, runway: MetroRunway.Runway?, money: (Long) -> String, masked: Boolean, onTopUp: (Long) -> Unit, onPay: (() -> Unit)?) {
    val cs = MaterialTheme.colorScheme
    val red = LocalTrackerColors.current.expense
    Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
            if (runway != null && !masked) {
                Column {
                    Text(runsOutText(runway), style = MaterialTheme.typography.titleMedium, color = if (runway.days.any { !it.covered }) red else cs.onSurface)
                    Text("You usually spend ${money(runway.weekMinor)} a week", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                WeekAhead(runway)
            } else if (!masked) {
                Text(if (held.isLow) "Running low" else "${money(held.balanceMinor)} on the card", style = MaterialTheme.typography.titleMedium, color = if (held.isLow) red else cs.onSurface)
                Text("After three rides, this shows how long the money lasts", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (runway != null && !masked) {
                    Button(onClick = { onTopUp(runway.topUpMinor) }, modifier = Modifier.height(40.dp), contentPadding = PaddingValues(horizontal = 16.dp)) { Text("Top up ${money(runway.topUpMinor)}") }
                } else TOP_UPS.forEach { amount ->
                    FilledTonalButton(onClick = { onTopUp(amount) }, modifier = Modifier.height(40.dp), contentPadding = PaddingValues(horizontal = 14.dp)) { Text("+${MoneyFormat.format(amount, held.card.currency)}") }
                }
                FilledTonalButton(onClick = { onTopUp(0L) }, modifier = Modifier.height(40.dp), contentPadding = PaddingValues(horizontal = 14.dp)) { Text("Other amount") }
                if (onPay != null) FilledTonalButton(onClick = onPay, modifier = Modifier.height(40.dp), contentPadding = PaddingValues(horizontal = 14.dp)) { Text("Pay now (Beta)") }
            }
            if (runway != null && !masked) Text("${money(runway.topUpMinor)} gets you through a usual week", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeekAhead(runway: MetroRunway.Runway) {
    val cs = MaterialTheme.colorScheme
    val red = LocalTrackerColors.current.expense
    val covered = runway.days.count { it.covered }
    Column(Modifier.clearAndSetSemantics { contentDescription = "The card covers $covered of the next 7 days" }) {
        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            val step = size.width / runway.days.size
            val y = size.height / 2
            fun x(i: Int) = step * (i + 0.5f)
            drawLine(cs.outlineVariant, Offset(x(0), y), Offset(x(runway.days.lastIndex), y), 4.dp.toPx(), StrokeCap.Round)
            val last = runway.days.takeWhile { it.covered }.lastIndex
            if (last > 0) drawLine(cs.primary, Offset(x(0), y), Offset(x(last), y), 4.dp.toPx(), StrokeCap.Round)
            runway.days.forEachIndexed { i, day ->
                val tint = if (day.covered) cs.primary else red
                // A day you don't usually ride is a small stop.
                drawCircle(tint, (if (day.needMinor > 0L) 9 else 5).dp.toPx(), Offset(x(i), y))
                if (day.needMinor > 0L) drawCircle(cs.surfaceContainerLow, 4.5.dp.toPx(), Offset(x(i), y))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            runway.days.forEachIndexed { i, day ->
                Text(
                    if (i == 0) "Today" else LocalDate.ofEpochDay(day.epochDay).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall, color = if (day.covered) cs.onSurfaceVariant else red, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** A month in rides, a bar for each day. */
@Composable
private fun Month(spends: List<TransactionDetailRow>, net: MetroNetwork?, money: (Long) -> String) {
    val cs = MaterialTheme.colorScheme
    val oldest = remember(spends) { spends.filter { Cards.takenBy(it) > 0L }.minOfOrNull { it.dateEpochDay } } ?: return
    var back by remember { mutableIntStateOf(0) }
    val month = remember(back) { java.time.YearMonth.now().minusMonths(back.toLong()) }
    val first = month.atDay(1).toEpochDay()
    val last = month.atEndOfMonth().toEpochDay()
    val sum = remember(spends, month) { MetroMonth.of(spends, first, last) }
    val city = sum.topStop?.let { Metro.splitStop(it)?.first }
    val map = if (net != null && net.city == city) net else rememberMetro(city)
    val saved = remember(spends, map, month) { map?.let { MetroMonth.savedMinor(spends, it, first, last) } }
    Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(month.format(DateTimeFormatter.ofPattern(if (month.year == LocalDate.now().year) "MMMM" else "MMMM yyyy", Locale.getDefault())), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { back++ }, enabled = oldest < first) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "The month before") }
                IconButton(onClick = { back-- }, enabled = back > 0) { Icon(Icons.Rounded.ChevronRight, contentDescription = "The month after") }
            }
            Row(Modifier.fillMaxWidth()) {
                Stat("${sum.rides}", if (sum.rides == 1) "ride" else "rides", Modifier.weight(1f))
                Stat(money(sum.spentMinor), "spent", Modifier.weight(1f))
                if (saved != null && saved > 0L) Stat("~${money(saved)}", "saved with the card", Modifier.weight(1f))
            }
            val most = sum.perDay.max().coerceAtLeast(2)
            Canvas(Modifier.fillMaxWidth().padding(top = 12.dp).height(40.dp).clearAndSetSemantics { contentDescription = "Rides on each day of the month" }) {
                val step = size.width / sum.perDay.size
                val wide = step * 0.6f
                sum.perDay.forEachIndexed { i, rides ->
                    val x = step * (i + 0.5f)
                    val tall = if (rides == 0) 0f else (size.height - wide) * rides / most
                    drawLine(if (rides == 0) cs.outlineVariant else cs.primary, Offset(x, size.height - wide / 2), Offset(x, size.height - wide / 2 - tall), wide, StrokeCap.Round)
                }
            }
            val place = sum.topStop?.let { Metro.splitStop(it)?.second }?.let { map?.station(it)?.name }
            if (place != null) Text("You were at $place the most", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) = Column(modifier) {
    Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1)
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private class RideLine(val day: Long, val at: Long, val text: String, val amount: Long, val move: CardMoveEntity?, val ride: TransactionDetailRow?)

private enum class Kinds(val label: String) { ALL("All"), RIDES("Rides"), TOP_UPS("Top-ups") }

/** Every ride and top-up, newest first. A ride has its line's colour and opens as the expense it is. */
@Composable
private fun Rides(moves: List<CardMoveEntity>, spends: List<TransactionDetailRow>, net: MetroNetwork?, money: (Long) -> String, onRemoveMove: (CardMoveEntity) -> Unit, onOpenEntry: (TransactionDetailRow) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val all = remember(moves, spends) {
        (moves.map { RideLine(it.dateEpochDay, it.createdAtMillis, if (it.kind == CardMoveKind.TOP_UP) "Top-up" else "Balance set", it.amountMinor, it, null) } +
            // The bank's side of a top-up is already here as the top-up.
            spends.filter { Cards.takenBy(it) > 0L }.map { RideLine(it.dateEpochDay, it.createdAtMillis, it.description.removePrefix("Metro · ").ifBlank { it.categoryName ?: "Ride" }, -Cards.takenBy(it), null, it) })
            .sortedWith(compareByDescending<RideLine> { it.day }.thenByDescending { it.at })
    }
    var kind by remember { mutableStateOf(Kinds.ALL) }
    var shown by remember(kind) { mutableIntStateOf(12) }
    val lines = remember(all, kind) { all.filter { when (kind) { Kinds.ALL -> true; Kinds.RIDES -> it.ride != null; Kinds.TOP_UPS -> it.move?.kind == CardMoveKind.TOP_UP } } }
    val tints = remember(spends, net) {
        val known = HashMap<Pair<String?, String?>, Color?>()
        spends.associate { s ->
            s.id to known.getOrPut(s.fromStop to s.toStop) {
                val f = Metro.splitStop(s.fromStop); val t = Metro.splitStop(s.toStop)
                if (net == null || f == null || t == null || f.first != net.city) null else net.route(f.second, t.second)?.legs?.firstOrNull()?.line?.tint
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.weight(1f)) { Heading("Rides and top-ups") }
        if (all.any { it.move != null } && all.any { it.ride != null }) Kinds.entries.forEach { k ->
            Surface(selected = k == kind, onClick = { kind = k }, shape = CircleShape, color = if (k == kind) cs.secondaryContainer else cs.surfaceContainerLow) {
                Text(k.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
            }
        }
    }
    if (lines.isEmpty()) {
        Text("No rides yet. Log one and pay with this card, and it shows here.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        return
    }
    Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 6.dp)) {
            var day = Long.MIN_VALUE
            lines.take(shown).forEach { line ->
                if (line.day != day) {
                    day = line.day
                    Text(when (today() - day) { 0L -> "Today"; 1L -> "Yesterday"; else -> dayText(day) }, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 2.dp))
                }
                LineRow(line, line.ride?.let { tints[it.id] }, money, onRemoveMove, onOpenEntry)
            }
            if (lines.size > shown) TextButton(onClick = { shown += 40 }, modifier = Modifier.padding(horizontal = 4.dp)) { Text("Show ${minOf(40, lines.size - shown)} more") }
        }
    }
}

@Composable
private fun LineRow(line: RideLine, tint: Color?, money: (Long) -> String, onRemoveMove: (CardMoveEntity) -> Unit, onOpenEntry: (TransactionDetailRow) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalTrackerColors.current
    val ride = line.ride
    val move = line.move
    val back = if (ride != null) tint ?: cs.primary else if (move?.kind == CardMoveKind.TOP_UP) colors.incomeContainer else cs.secondaryContainer
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().then(if (ride != null) Modifier.clickable { onOpenEntry(ride) } else Modifier).padding(start = 14.dp, end = if (move != null) 4.dp else 14.dp, top = 7.dp, bottom = 7.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(32.dp).background(back, RoundedCornerShape(10.dp))) {
            Icon(
                if (ride != null) Icons.Rounded.DirectionsSubway else if (move?.kind == CardMoveKind.TOP_UP) Icons.Rounded.Add else Icons.Rounded.Tune, contentDescription = null,
                tint = if (ride != null) (if (tint == null) cs.onPrimary else tint.ink) else if (move?.kind == CardMoveKind.TOP_UP) colors.onIncomeContainer else cs.onSecondaryContainer,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(line.text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            formatHistoryTime(line.at)?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant) }
        }
        Text(
            (if (line.amount > 0L) "+" else if (line.amount < 0L) "−" else "") + money(kotlin.math.abs(line.amount)),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = if (line.amount > 0L) colors.income else cs.onSurface,
        )
        if (move != null) IconButton(onClick = { onRemoveMove(move) }, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Remove ${line.text.lowercase()}", tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}
