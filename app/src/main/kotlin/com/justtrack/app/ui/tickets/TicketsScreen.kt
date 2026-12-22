package com.justtrack.app.ui.tickets

import com.justtrack.app.ui.components.sheetScroll
import com.justtrack.app.ui.components.ModalBottomSheet
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.draw.drawBehind
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.foundation.horizontalScroll
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.Ticket
import com.justtrack.app.domain.TicketKind
import com.justtrack.app.domain.Tickets
import com.justtrack.app.domain.TicketField
import com.justtrack.app.domain.TicketRead
import com.justtrack.app.domain.TicketReader
import com.justtrack.app.domain.Traveller
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Tickets live in one small file on the phone, like scanned bills. */
object TicketStore {
    private val state = MutableStateFlow<List<Ticket>?>(null)
    private fun file(context: Context) = File(context.filesDir, "tickets.json")

    fun flow(context: Context): StateFlow<List<Ticket>?> {
        if (state.value == null) state.value = com.justtrack.app.data.local.SafeFile.read(file(context), emptyList()) { Tickets.decodeOrNull(it) }
        return state
    }

    fun save(context: Context, list: List<Ticket>) {
        state.value = list
        com.justtrack.app.data.local.SafeFile.write(file(context), Tickets.encode(list))
        // Reminders follow what's in the wallet.
        runCatching { com.justtrack.app.notifications.TicketReminders.sync(context) }
        com.justtrack.app.widget.JustTrackWidgetUpdater.refreshAllAsync(context)
    }

    fun put(context: Context, t: Ticket) {
        val now = flow(context).value.orEmpty()
        save(context, if (now.any { it.id == t.id }) now.map { if (it.id == t.id) t else it } else now + t)
    }

    fun remove(context: Context, id: Long) = save(context, flow(context).value.orEmpty().filterNot { it.id == id })
}

/** Text shared from a mail or SMS that looks like a booking, waiting for the tickets page to open. */
object TicketsTarget {
    var incoming by mutableStateOf<String?>(null)
    /** A screenshot or PDF shared to the app, read on the tickets page for its codes and words. */
    var incomingFile by mutableStateOf<Uri?>(null)
    /** Words shared along with that file (an app's share often sends both): read with it, so none is lost. */
    var incomingFileText: String? = null
    /** A ticket to open, from a trip's page. */
    var openId by mutableStateOf<Long?>(null)
    /** It was opened from a trip's page, so Back belongs there, not in the wallet. */
    var fromTrip = false
}

/** A trip a ticket can belong to. Only what the tickets page needs. */
data class TicketTrip(val id: Long, val name: String, val startDay: Long?, val endDay: Long?)

/** The trip whose days cover the ticket, a day either side; the nearest-starting one when several do. */
fun suggestTrip(t: Ticket, trips: List<TicketTrip>): Long? {
    val day = t.startDay ?: return null
    return trips.filter { it.startDay != null && day in (it.startDay - 1)..((it.endDay ?: it.startDay) + 1) }
        .minByOrNull { kotlin.math.abs(it.startDay!! - day) }?.id
}

/** Takes a deleted trip off its tickets. */
fun TicketStore.unlinkTrip(context: Context, tripId: Long) {
    val now = flow(context).value.orEmpty()
    if (now.any { it.tripId == tripId }) save(context, now.map { if (it.tripId == tripId) it.copy(tripId = null) else it })
}

/**
 * The tickets card on a trip's page: a quiet list, one line per booking. The next three first, the rest a tap away,
 * used ones folded. Tap a row for the pass; "All" opens the wallet.
 */
@Composable
fun TripTicketsCard(tripId: Long, tripName: String? = null, tripNotes: String = "", onOpen: (Long?) -> Unit) {
    val context = LocalContext.current
    val all by TicketStore.flow(context).collectAsState()
    val mine = all.orEmpty().filter { it.tripId == tripId }
    if (mine.isEmpty()) return
    val today = remember { LocalDate.now().toEpochDay() }
    val (up, past) = Tickets.sorted(mine, today)
    var more by rememberSaveable { mutableStateOf(false) }
    var used by rememberSaveable { mutableStateOf(false) }
    var byDay by rememberSaveable { mutableStateOf(false) }
    val shown = if (more) up else up.take(3)
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tickets", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                if (byDay) SharePlan(mine, tripName, tripNotes)
                TextButton(onClick = { onOpen(null) }) { Text("All ${mine.size}") }
            }
            if (mine.size > 1) Row(Modifier.fillMaxWidth().padding(end = 8.dp, bottom = 8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(4.dp)) {
                listOf(false to "Next up", true to "Day by day").forEach { (day, label) ->
                    val on = byDay == day
                    Surface(
                        selected = on, onClick = { byDay = day }, shape = CircleShape, modifier = Modifier.weight(1f),
                        color = if (on) MaterialTheme.colorScheme.inverseSurface else Color.Transparent,
                        contentColor = if (on) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    ) { Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 10.dp)) }
                }
            }
            if (byDay) {
                TripDayByDay(mine, today) { onOpen(it) }
                return@Column
            }
            if (up.isEmpty()) Text("All used. Nothing coming up.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
            shown.forEach { TripTicketRow(it, today, faded = false) { onOpen(it.id) } }
            if (up.size > 3) TextButton(onClick = { more = !more }) { Text(if (more) "Show less" else "${up.size - 3} more coming up") }
            if (past.isNotEmpty()) {
                TextButton(onClick = { used = !used }) { Text(if (used) "Hide used" else "${past.size} used") }
                if (used) past.forEach { TripTicketRow(it, today, faded = true) { onOpen(it.id) } }
            }
        }
    }
}

@Composable
private fun KindTile(icon: ImageVector, color: Color, size: Int) =
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.28f).dp)).background(color)) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size((size * 0.55f).dp))
    }

/** For friends without the app: no booking IDs or codes go out. */
@Composable
private fun SharePlan(tickets: List<Ticket>, tripName: String?, tripNotes: String) {
    val context = LocalContext.current
    val look = planLook(tripName.orEmpty(), tripNotes)
    var open by remember { mutableStateOf(false) }
    fun share(asImage: Boolean) {
        open = false
        TripPlanShare.share(context, tripName, com.justtrack.app.domain.TripTimeline.of(tickets), tickets, look, asImage)
    }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.Share, contentDescription = "Share the plan") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Share as a picture") }, onClick = { share(true) })
            DropdownMenuItem(text = { Text("Share as text") }, onClick = { share(false) })
        }
    }
}

/** The trip's tickets as a plan: the date down the left, that day's stops on a line beside it. Days gone by are folded away. */
@Composable
private fun TripDayByDay(tickets: List<Ticket>, today: Long, onOpen: (Long) -> Unit) {
    val days = remember(tickets) { com.justtrack.app.domain.TripTimeline.of(tickets) }
    val byId = remember(tickets) { tickets.associateBy { it.id } }
    val gone = days.count { it.day < today }
    var earlier by rememberSaveable { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(end = 8.dp, top = 6.dp)) {
        // A trip that's over shows everything; on the road, only what's left.
        val fold = gone > 0 && gone < days.size
        if (fold) TextButton(onClick = { earlier = !earlier }, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Text(if (earlier) "Hide earlier days" else if (gone == 1) "Show the earlier day" else "Show $gone earlier days")
        }
        days.filter { !fold || earlier || it.day >= today }.forEach { d ->
            val date = LocalDate.ofEpochDay(d.day)
            val now = d.day == today
            Row(Modifier.fillMaxWidth()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(56.dp).clip(RoundedCornerShape(18.dp)).background(if (now) cs.primary else cs.surfaceContainerHighest).padding(vertical = 8.dp),
                ) {
                    val ink = if (now) cs.onPrimary else cs.onSurface
                    Text(if (now) "Today" else date.format(weekday), style = MaterialTheme.typography.labelMedium, color = ink)
                    Text("${date.dayOfMonth}", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = ink)
                    Text(date.format(monthOnly), style = MaterialTheme.typography.labelMedium, color = ink)
                }
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    d.items.forEachIndexed { i, item ->
                        val (icon, a, _) = kindStyle(item.kind)
                        val brand = byId[item.ticketId]?.let { t -> remember(t) { brandOf(t) } }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpen(item.ticketId) }.heightIn(min = 60.dp)
                                .drawBehind {
                                    val x = 26.dp.toPx(); val mid = size.height / 2
                                    if (i > 0) drawLine(cs.outlineVariant, Offset(x, 0f), Offset(x, mid), 3.dp.toPx())
                                    if (i < d.items.lastIndex) drawLine(cs.outlineVariant, Offset(x, mid), Offset(x, size.height), 3.dp.toPx())
                                }.padding(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            when {
                                item.step == com.justtrack.app.domain.TripTimeline.Step.ARRIVE -> KindTile(Icons.Rounded.Place, a, 36)
                                item.step == com.justtrack.app.domain.TripTimeline.Step.CHECK_OUT -> KindTile(Icons.AutoMirrored.Rounded.Logout, a, 36)
                                brand != null -> com.justtrack.app.ui.components.ViaMark(brand, 36.dp)
                                else -> KindTile(icon, a, 36)
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(item.title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (item.detail.isNotBlank()) Text(item.detail, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            item.minute?.let { Text(Tickets.time(it), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), maxLines = 1, softWrap = false) }
                        }
                    }
                }
            }
        }
    }
}

private val weekday = DateTimeFormatter.ofPattern("EEE")
private val monthOnly = DateTimeFormatter.ofPattern("MMM")

/** One booking in a line: its logo or kind, where to, when, and how soon. */
@Composable
private fun TripTicketRow(t: Ticket, today: Long, faded: Boolean, onClick: () -> Unit) {
    val (icon, a, _) = kindStyle(t.kind)
    val brand = remember(t.id, t.title, t.raw, t.provider) { brandOf(t) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val what = when {
        t.kind == TicketKind.STAY -> shortPlace(t.title.ifBlank { t.place }.ifBlank { t.kind.label })
        t.kind == TicketKind.EVENT -> t.title.ifBlank { shortPlace(t.place) }.ifBlank { t.kind.label }
        t.fromCode.isNotBlank() || t.toCode.isNotBlank() || t.from.isNotBlank() || t.to.isNotBlank() ->
            "${t.fromCode.ifBlank { shortPlace(t.from) }.ifBlank { "?" }} → ${t.toCode.ifBlank { shortPlace(t.to) }.ifBlank { "?" }}"
        else -> t.title.ifBlank { t.kind.label }
    }
    val time = if (t.kind == TicketKind.STAY) stayDates(t.startDay, t.endDay, today)
    else listOf(dayText(t.startDay, today), Tickets.time(t.startMinute)).filter { it.isNotBlank() }.joinToString(" · ")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .alpha(if (faded) 0.55f else 1f).padding(vertical = 8.dp).padding(end = 8.dp),
    ) {
        if (brand != null) com.justtrack.app.ui.components.ViaMark(brand, 40.dp)
        else KindTile(icon, a, 40)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(what, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(time.ifBlank { t.kind.label }, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        countdown(t, today)?.takeIf { !faded }?.let {
            Spacer(Modifier.width(8.dp))
            Text(it, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun kindPlural(kind: TicketKind): String = when (kind) {
    TicketKind.TRAIN -> "Trains"; TicketKind.FLIGHT -> "Flights"; TicketKind.BUS -> "Buses"
    TicketKind.STAY -> "Stays"; TicketKind.EVENT -> "Events"; TicketKind.OTHER -> "Other"
}

internal fun kindStyle(kind: TicketKind): Triple<ImageVector, Color, Color> = when (kind) {
    TicketKind.TRAIN -> Triple(Icons.Rounded.Train, Color(0xFF1A3A8F), Color(0xFF2F6BD8))
    TicketKind.FLIGHT -> Triple(Icons.Rounded.Flight, Color(0xFF3B1E8C), Color(0xFF7C4DFF))
    TicketKind.BUS -> Triple(Icons.Rounded.DirectionsBus, Color(0xFFB3261E), Color(0xFFF2711C))
    TicketKind.STAY -> Triple(Icons.Rounded.Hotel, Color(0xFF00695C), Color(0xFF26A69A))
    TicketKind.EVENT -> Triple(Icons.Rounded.LocalActivity, Color(0xFF8E1F5C), Color(0xFFE5488A))
    TicketKind.OTHER -> Triple(Icons.Rounded.ConfirmationNumber, Color(0xFF37474F), Color(0xFF607D8B))
}

/** The app or company a booking came from, when we have its logo: IndiGo, redBus, IRCTC, Booking.com, BookMyShow… */
/** Its title first: an AI's answer for several bookings names every brand in its text. */
internal fun brandOf(t: Ticket): com.justtrack.app.ui.components.Via? = t.provider.takeIf { it.isNotBlank() }?.let { providerVia(it, t.kind) }
    ?: brandIn(t.title, t.kind) ?: brandIn(t.title + "\n" + t.raw, t.kind)
    // Every train in India is booked through IRCTC, whoever sold it on.
    ?: if (t.kind == TicketKind.TRAIN) brandIn("irctc", t.kind) else null

/** Who a ticket is booked with, by name: its logo when we have one, else its first letter on a tile. */
internal fun providerVia(name: String, kind: TicketKind): com.justtrack.app.ui.components.Via {
    val clean = name.trim()
    val known = (providerChoices(kind) + providerChoices(null)).firstOrNull { it.label.equals(clean, true) || it.key.equals(clean, true) }
    return known ?: brandIn(clean, kind) ?: brandIn(clean, TicketKind.EVENT)
        ?: com.justtrack.app.ui.components.Via("p_" + clean.lowercase().replace(Regex("[^a-z0-9]+"), ""), clean, tile = Color(0xFF455A64))
}

/** Providers to offer for a kind, most likely first; [kind] null gives every one we know. */
internal fun providerChoices(kind: TicketKind?): List<com.justtrack.app.ui.components.Via> {
    val travel = com.justtrack.app.ui.components.SpendVia.builtIn(com.justtrack.app.ui.components.ViaGroup.TRAVEL)
    val events = com.justtrack.app.ui.components.SpendVia.builtIn(com.justtrack.app.ui.components.ViaGroup.TICKETS).filter { it.icon == null }
    fun pick(vararg keys: String) = keys.mapNotNull { k -> (travel + events).firstOrNull { it.key == k } }
    return when (kind) {
        TicketKind.FLIGHT -> pick("indigo", "airindia", "akasa", "spicejet", "makemytrip", "goibibo", "cleartrip", "ixigo", "easemytrip")
        TicketKind.TRAIN -> pick("irctc", "ixigo", "makemytrip", "goibibo", "cleartrip")
        TicketKind.BUS -> pick("redbus", "abhibus", "intrcity", "zingbus", "nuego", "makemytrip", "goibibo")
        TicketKind.STAY -> pick("airbnb", "bookingcom", "makemytrip", "goibibo", "agoda", "oyo", "zostel", "hosteller", "gostops", "hostelworld")
        TicketKind.EVENT -> events
        else -> (travel.filter { it.icon == null } + events).distinctBy { it.key }
    }
}

private fun brandIn(text: String, kind: TicketKind): com.justtrack.app.ui.components.Via? {
    val groups = if (kind == TicketKind.EVENT) listOf(com.justtrack.app.ui.components.ViaGroup.TICKETS)
    else listOf(com.justtrack.app.ui.components.ViaGroup.TRAVEL, com.justtrack.app.ui.components.ViaGroup.TRANSPORT)
    return groups.firstNotNullOfOrNull { g ->
        com.justtrack.app.ui.components.SpendVia.options(g).filter { it.icon == null }.firstOrNull { via ->
            via.words.any { w -> Regex("\\b${Regex.escape(w)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(text) }
        }
    }
}

private val dayFmt = DateTimeFormatter.ofPattern("EEE, d MMM")
private val dayYearFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")

private fun dayText(day: Long?, today: Long): String {
    if (day == null) return ""
    val d = LocalDate.ofEpochDay(day)
    return if (d.year == LocalDate.ofEpochDay(today).year) d.format(dayFmt) else d.format(dayYearFmt)
}

/** A stay's dates, short: "Sat 9 → Tue 12 Jan", the year only when it isn't this one. */
private fun stayDates(start: Long?, end: Long?, today: Long): String {
    if (start == null) return ""
    val a = LocalDate.ofEpochDay(start)
    val b = end?.let { LocalDate.ofEpochDay(it) } ?: return dayText(start, today)
    val wd = java.time.format.DateTimeFormatter.ofPattern("EEE d")
    val wdm = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM")
    val left = if (a.month == b.month && a.year == b.year) a.format(wd) else a.format(wdm)
    val year = if (b.year != LocalDate.ofEpochDay(today).year) " ${b.year}" else ""
    return "$left → ${b.format(wdm)}$year"
}

/**
 * What a card can show of a long place: "Kempegowda Bus Station (Majestic), Platform 14, Near Gate 2, Bengaluru"
 * reads as "Kempegowda Bus Station". The whole of it stays on the ticket's own page.
 */
internal fun shortPlace(s: String): String = Tickets.short(s)

private fun countdown(t: Ticket, today: Long): String? {
    val start = t.startDay ?: return null
    val diff = start - today
    return when {
        diff > 1 -> "In $diff days"
        diff == 1L -> "Tomorrow"
        diff == 0L -> "Today"
        t.endDay != null && t.endDay!! >= today -> "Now"
        else -> null
    }
}

private fun copy(context: Context, text: String, label: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

private fun clipboard(context: Context): String =
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
        ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()

/**
 * The tickets wallet: train, flight and bus tickets, stays and shows, as cards. Share a booking mail or SMS to
 * just.track, or paste it here, and it's read on the phone; a messy one can go through an AI app instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketsScreen(trips: List<TicketTrip> = emptyList(), onOpenTrip: (String) -> Unit = {}, onBack: () -> Unit) {
    val context = LocalContext.current
    val all by TicketStore.flow(context).collectAsState()
    val list = all.orEmpty()
    val today = remember { LocalDate.now().toEpochDay() }
    // All, or one kind: Flights, Trains, Stays… Only kinds you have show, each with how many.
    var kindShown by rememberSaveable { mutableStateOf<String?>(null) }
    val kinds = remember(list) { TicketKind.entries.mapNotNull { k -> list.count { it.kind == k }.takeIf { it > 0 }?.let { k to it } } }
    if (kindShown != null && kinds.none { it.first.name == kindShown }) kindShown = null
    val (upcoming, past) = remember(list, kindShown) { Tickets.sorted(list.filter { kindShown == null || it.kind.name == kindShown }, today) }
    // Reminders for tickets are on from the start, but Android shows none of them until it's been asked.
    val askToNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val hasUpcoming = upcoming.isNotEmpty()
    LaunchedEffect(hasUpcoming) {
        if (hasUpcoming && com.justtrack.app.notifications.TicketReminders.shouldAsk(context)) askToNotify.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    // Read straight away, so the wallet never flashes by on the way to a ticket opened from a trip.
    var openId by rememberSaveable { mutableStateOf(TicketsTarget.openId) }
    var direct by rememberSaveable { mutableStateOf(TicketsTarget.openId != null && TicketsTarget.fromTrip) }
    var editing by remember { mutableStateOf<TicketRead?>(null) }
    // The file a ticket being checked was read from, kept with it once saved.
    var pendingFile by remember { mutableStateOf<Pair<Uri, Boolean>?>(null) }
    var adding by remember { mutableStateOf(false) }
    // Sending a ticket to a friend's phone by tapping, or waiting for one.
    var tapping by remember { mutableStateOf<List<Ticket>>(emptyList()) }
    var picking by remember { mutableStateOf(false) }
    var receiving by remember { mutableStateOf(false) }
    var showPast by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var reading by remember { mutableStateOf(false) }

    // The other journeys on the same booking, checked one after another.
    var waiting by remember { mutableStateOf<List<TicketRead>>(emptyList()) }
    var savedNow by remember { mutableStateOf<List<Long>>(emptyList()) }

    /** Opens the next journey to check, skipping any already in the wallet. */
    fun next(file: Pair<Uri, Boolean>?, current: List<Ticket>) {
        while (waiting.isNotEmpty()) {
            val read = waiting.first()
            waiting = waiting.drop(1)
            val dup = Tickets.duplicateOf(read.ticket, current)
            if (dup != null) {
                Toast.makeText(context, if (read.legs > 1) "Journey ${read.leg + 1} is already in your tickets" else "Already in your tickets", Toast.LENGTH_SHORT).show()
                if (read.legs == 1) openId = dup.id
                continue
            }
            pendingFile = file
            // Nothing is kept until it's been checked.
            editing = read.copy(ticket = read.ticket.copy(tripId = suggestTrip(read.ticket, trips)))
            return
        }
        editing = null
        pendingFile = null
        savedNow.lastOrNull()?.let { openId = savedNow.first() }
        if (savedNow.size > 1) Toast.makeText(context, "Saved ${savedNow.size} tickets", Toast.LENGTH_SHORT).show()
        savedNow = emptyList()
    }

    fun check(reads: List<TicketRead>, file: Pair<Uri, Boolean>? = null) {
        adding = false
        savedNow = emptyList()
        waiting = reads
        next(file, list)
    }

    fun take(text: String) {
        if (text.isBlank()) { Toast.makeText(context, "Copy the booking mail or SMS first", Toast.LENGTH_SHORT).show(); return }
        val id = System.currentTimeMillis()
        check(TicketReader.readAll(text, emptyList(), id, id, today))
    }

    /** A screenshot or PDF: its barcodes and QR codes first (exact), then its words. */
    suspend fun takeFile(uri: Uri, sharedText: String? = null) {
        reading = true
        val pdf = com.justtrack.app.PictureText.isPdf(context, uri)
        val codes = withContext(Dispatchers.Default) {
            com.justtrack.app.PictureText.pictures(context, uri).flatMap { runCatching { TicketCodes.find(it) }.getOrDefault(emptyList()) }.distinctBy { it.first }
        }
        val (read, problem) = com.justtrack.app.PictureText.textOf(context, uri)
        // The app's own words first (exact), then what was read off the picture.
        val text = listOfNotNull(sharedText?.takeIf { it.isNotBlank() }, read?.takeIf { it.isNotBlank() }).joinToString("\n\n").ifBlank { null }
        reading = false
        if (text.isNullOrBlank() && codes.isEmpty()) {
            Toast.makeText(context, when (problem) {
                com.justtrack.app.PictureText.Result.NotReady -> "Android is downloading its text reader, just this once. Try again in a minute."
                com.justtrack.app.PictureText.Result.Unavailable -> "Reading the words needs Google Play services, and there's no barcode on it to read instead."
                else -> "Couldn't read that file"
            }, Toast.LENGTH_LONG).show()
            return
        }
        val id = System.currentTimeMillis()
        check(TicketReader.readAll(text.orEmpty(), codes, id, id, today), uri to pdf)
    }

    LaunchedEffect(TicketsTarget.openId) {
        TicketsTarget.openId?.let { openId = it; direct = TicketsTarget.fromTrip; TicketsTarget.openId = null; TicketsTarget.fromTrip = false }
    }
    val tripName = { t: Ticket -> t.tripId?.let { id -> trips.firstOrNull { it.id == id }?.name } }
    // A screenshot or PDF picked from the phone, read here without going online.
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { takeFile(uri) }
    }

    LaunchedEffect(TicketsTarget.incoming) {
        TicketsTarget.incoming?.let { take(it); TicketsTarget.incoming = null }
    }
    LaunchedEffect(TicketsTarget.incomingFile) {
        TicketsTarget.incomingFile?.let { uri ->
            val with = TicketsTarget.incomingFileText
            TicketsTarget.incomingFile = null; TicketsTarget.incomingFileText = null
            scope.launch { takeFile(uri, with) }
        }
    }

    val open = list.firstOrNull { it.id == openId }
    if (open != null) {
        val leave = { if (direct) onBack() else openId = null }
        BackHandler { leave() }
        TicketDetail(open, today, trip = tripName(open), onOpenTrip = onOpenTrip, onTap = { tapping = listOf(open) }, onBack = leave, onEdit = { editing = TicketRead(open, TicketReader.filled(open), "") }, onDelete = {
            TicketStore.remove(context, open.id)
            // Stays in the wallet after this, where Undo is.
            openId = null; direct = false
            scope.launch {
                if (snackbar.showSnackbar("Ticket deleted", actionLabel = "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) TicketStore.put(context, open)
                else TicketFiles.delete(context, open.original)
            }
        })
    } else {
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Tickets", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
                    actions = {
                        if (list.isNotEmpty()) IconButton(onClick = { if (list.size == 1) tapping = list else picking = true }) { Icon(Icons.Rounded.Contactless, contentDescription = "Send tickets by tap") }
                    },
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(expanded = !listState.canScrollBackward, onClick = { adding = true }, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Add a ticket") })
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { pad ->
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding() + 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (list.isEmpty()) item { EmptyWallet(onPaste = { take(clipboard(context)) }) }
                if (kinds.size > 1) item {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = kindShown == null, onClick = { kindShown = null }, label = { Text("All · ${list.size}") })
                        kinds.forEach { (k, n) ->
                            FilterChip(
                                selected = kindShown == k.name, onClick = { kindShown = if (kindShown == k.name) null else k.name },
                                leadingIcon = { Icon(kindStyle(k).first, null, Modifier.size(16.dp)) },
                                label = { Text("${kindPlural(k)} · $n") },
                            )
                        }
                    }
                }
                if (list.isNotEmpty() && upcoming.isEmpty() && past.isEmpty()) item {
                    Text("Nothing here yet", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
                }
                if (upcoming.isNotEmpty()) {
                    item { Label("Coming up") }
                    items(upcoming, key = { it.id }) { t -> TicketCard(t, today, big = t == upcoming.first(), trip = tripName(t)) { openId = t.id } }
                }
                if (past.isNotEmpty()) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showPast = !showPast }.padding(vertical = 6.dp)) {
                            Label("Past · ${past.size}", Modifier.weight(1f))
                            Icon(if (showPast) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = if (showPast) "Hide past" else "Show past")
                        }
                    }
                    if (showPast) items(past, key = { it.id }) { t -> TicketCard(t, today, big = false, faded = true, trip = tripName(t)) { openId = t.id } }
                }
            }
        }
    }

    if (reading) Dialog(onDismissRequest = {}) {
        Surface(shape = RoundedCornerShape(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(24.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp)); Spacer(Modifier.width(16.dp)); Text("Reading the ticket…")
            }
        }
    }

    /** A ticket from a friend's phone: kept as it came, with its QR, its trip guessed here. */
    fun received(json: String): Boolean {
        val got = Tickets.decode(json).ifEmpty { return false }
        val before = all.orEmpty()
        val added = TicketStore.takeIn(context, got) { suggestTrip(it, trips) }
        val here = got.size - added.size
        Toast.makeText(context, when {
            added.isEmpty() -> "Already in your tickets"
            got.size == 1 -> "Ticket received"
            here == 0 -> "${added.size} tickets received"
            else -> "${added.size} received, $here already here"
        }, Toast.LENGTH_SHORT).show()
        // One opens straight away; several are seen in the wallet.
        openId = if (got.size > 1) null else added.firstOrNull()?.id ?: Tickets.duplicateOf(got.first().copy(id = Long.MIN_VALUE), before)?.id
        return true
    }
    if (picking) PickTicketsSheet(list, today, onSend = { picking = false; tapping = it }, onDismiss = { picking = false })
    if (tapping.isNotEmpty()) {
        com.justtrack.app.ui.trips.TripTapSyncSheet(
            tripName = tapping.singleOrNull()?.let { t -> t.title.ifBlank { t.kind.label } } ?: "${tapping.size} tickets", initialSenderName = "",
            // Without the screenshot it came from (that stays here) or this phone's trip; the QR goes with it.
            onBuildShare = { _, _, ready -> ready("", Tickets.encode(tapping.map { it.toSend() })) },
            onReceivedJson = ::received, onDismiss = { tapping = emptyList() }, thing = "ticket", askName = false,
        )
    }
    if (receiving) com.justtrack.app.ui.trips.TripTapSyncSheet(
        tripName = null, initialSenderName = "", onBuildShare = { _, _, ready -> ready("", "") },
        onReceivedJson = ::received, onDismiss = { receiving = false }, thing = "ticket", askName = false,
    )

    if (adding) AddTicketSheet(onReceive = { adding = false; receiving = true }, onPaste = { take(clipboard(context)) }, onFile = { adding = false; pickFile.launch(arrayOf("image/*", "application/pdf")) }, onText = ::take, onManual = {
        adding = false
        val id = System.currentTimeMillis()
        editing = TicketRead(Ticket(id, TicketKind.TRAIN, createdAtMillis = id), emptySet(), "")
    }, onDismiss = { adding = false })

    editing?.let { r -> androidx.compose.runtime.key(r.ticket.id) {
        // Closing one journey without saving moves on to the next; the others aren't lost.
        // Keyed by ticket, so the next one gets a sheet of its own rather than the one just closing.
        TicketEditor(r, trips, onDismiss = { val file = pendingFile; editing = null; next(file, list) }, onSave = { saved ->
            val file = pendingFile
            val kept = file?.let { (uri, pdf) -> TicketFiles.keep(context, uri, saved.id, pdf) }
            val final = if (kept != null) saved.copy(original = kept) else saved
            TicketStore.put(context, final)
            savedNow = savedNow + final.id
            editing = null
            next(file, list + final)
        }, onSaveAll = { saved ->
            // The rest saved without a look, each with its trip guessed; ones already in the wallet are skipped.
            val file = pendingFile
            var current = list
            for (t in listOf(saved) + waiting.map { it.ticket.copy(tripId = suggestTrip(it.ticket, trips)) }) {
                if (t.id != saved.id && Tickets.duplicateOf(t, current) != null) continue
                val kept = file?.let { (uri, pdf) -> TicketFiles.keep(context, uri, t.id, pdf) }
                val final = Tickets.settle(if (kept != null) t.copy(original = kept) else t)
                TicketStore.put(context, final)
                current = current + final
                savedNow = savedNow + final.id
            }
            waiting = emptyList()
            editing = null
            next(file, current)
        })
    } }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary, modifier = modifier.padding(start = 4.dp, top = 4.dp))

@Composable
private fun EmptyWallet(onPaste: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 40.dp, start = 12.dp, end = 12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
            listOf(TicketKind.TRAIN, TicketKind.FLIGHT, TicketKind.STAY).forEach { k ->
                val (icon, a, b) = kindStyle(k)
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(a, b)))) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
        }
        Text("All your bookings in one place", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
        Text(
            "Share a booking mail or SMS to just.track from Gmail or Messages, or copy it and paste here. Trains, flights, buses, stays and shows. It's read on your phone; nothing goes online.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Button(onClick = onPaste, shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Rounded.ContentPaste, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Paste a booking")
        }
    }
}

/** A wallet pass: gradient by kind, the route big, then the stub with day, seat and reference. */
@Composable
private fun TicketCard(t: Ticket, today: Long, big: Boolean, faded: Boolean = false, trip: String? = null, onClick: () -> Unit) {
    val (icon, a, b) = kindStyle(t.kind)
    val brush = Brush.linearGradient(if (faded) listOf(a.copy(alpha = 0.55f), b.copy(alpha = 0.55f)) else listOf(a, b))
    val white = Color.White
    val soft = Color.White.copy(alpha = 0.75f)
    val brand = remember(t.id, t.title, t.raw, t.provider) { brandOf(t) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(brush).clickable(onClick = onClick)) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = if (big) 18.dp else 14.dp, bottom = if (big) 14.dp else 8.dp), verticalArrangement = Arrangement.spacedBy(if (big) 10.dp else 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (brand != null) {
                    com.justtrack.app.ui.components.ViaMark(brand, 38.dp)
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(32.dp).clip(CircleShape).background(white.copy(alpha = 0.18f))) {
                        Icon(icon, contentDescription = null, tint = white, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text((brand?.let { "${t.kind.label} · ${it.label}" } ?: t.kind.label).uppercase(), color = soft, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(t.title.ifBlank { t.kind.label }, color = white, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                countdown(t, today)?.takeIf { !faded }?.let {
                    Spacer(Modifier.width(8.dp))
                    Text(it, color = a, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(white).padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
            if (t.kind == TicketKind.STAY || t.kind == TicketKind.EVENT || (t.fromCode.isBlank() && t.from.isBlank())) {
                Text(
                    if (t.kind == TicketKind.STAY) stayDates(t.startDay, t.endDay, today) else shortPlace(t.to.ifBlank { t.from }.ifBlank { t.place }.ifBlank { t.note }),
                    color = white, style = (if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge).copy(fontWeight = FontWeight.Bold),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (t.kind == TicketKind.STAY) {
                    val guests = t.people.size.takeIf { it > 0 }?.let { "$it guest${if (it == 1) "" else "s"}" }
                    val rooms = t.rooms.takeIf { it > 0 }?.let { "$it room${if (it == 1) "" else "s"}" }
                    val line = listOfNotNull(t.startMinute?.let { "check-in ${Tickets.time(it)}" }, guests.takeIf { big }, rooms).joinToString(" · ")
                    if (line.isNotBlank()) Text(line, color = soft, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (big && t.place.isNotBlank()) Text(t.place, color = soft, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else if (t.kind == TicketKind.EVENT && t.startMinute != null) {
                    Text("Starts ${Tickets.time(t.startMinute)}", color = soft, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                // From the top, so both codes sit on one line even when only one side has a name under it.
                Row(verticalAlignment = Alignment.Top) {
                    Place(t.fromCode, t.from, Tickets.time(t.startMinute), big, Alignment.Start, Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp).padding(top = if (big) 10.dp else 6.dp)) {
                        Icon(icon, contentDescription = null, tint = white, modifier = Modifier.size(20.dp))
                        Canvas(Modifier.width(if (big) 64.dp else 40.dp).height(2.dp)) {
                            drawLine(Color.White.copy(alpha = 0.6f), Offset(0f, 1f), Offset(size.width, 1f), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                        }
                    }
                    Place(t.toCode, t.to, Tickets.time(t.endMinute), big, Alignment.End, Modifier.weight(1f))
                }
            }
        }
        val refLabel = t.refLabel.ifBlank { "Ref" }
        val longRef = t.ref.length > 7 || (t.ref.isNotBlank() && refLabel.length > 7)
        // The tear line, with notches like a paper ticket.
        Box(Modifier.fillMaxWidth().height(16.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val y = size.height / 2
                drawLine(Color.White.copy(alpha = 0.45f), Offset(24f, y), Offset(size.width - 24f, y), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            }
            Box(Modifier.align(Alignment.CenterStart).offset(x = (-8).dp).size(16.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface))
            Box(Modifier.align(Alignment.CenterEnd).offset(x = 8.dp).size(16.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface))
        }
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = if (big) 8.dp else 4.dp, bottom = if (big) 16.dp else 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (t.kind == TicketKind.STAY) {
                val n = if (t.startDay != null && t.endDay != null) (t.endDay!! - t.startDay!!) else null
                Stub("Nights", n?.toString() ?: "–", Modifier.weight(0.8f))
            } else Stub("Date", dayText(t.startDay, today).ifBlank { "–" }, Modifier.weight(1.3f))
            val count = t.people.size
            if (t.seat.isNotBlank()) Stub(if (t.kind == TicketKind.STAY) "Room" else if (count > 1) "$count seats" else "Seat", t.seat, Modifier.weight(1f))
            else if (count > 1) Stub(if (t.kind == TicketKind.STAY) "Guests" else "People", count.toString(), Modifier.weight(0.8f))
            // A short reference fits beside the rest; a longer one gets the whole width below, never cut off.
            if (t.ref.isNotBlank() && !longRef) Stub(refLabel, t.ref, Modifier.weight(1.1f), mono = true)
        }
        if (longRef) Stub(refLabel, t.ref, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp), mono = true, whole = true)
        if (trip != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 20.dp, bottom = 14.dp).clip(RoundedCornerShape(20.dp)).background(white.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Icon(Icons.Rounded.Luggage, null, tint = white, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(trip, color = white, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun Place(code: String, name: String, time: String, big: Boolean, align: Alignment.Horizontal, modifier: Modifier) {
    val end = align == Alignment.End
    Column(horizontalAlignment = align, modifier = modifier) {
        if (code.isBlank()) {
            // No code (a bus stop, a city): the name itself, sized to fit, rather than three made-up letters.
            val short = shortPlace(name).ifBlank { "—" }
            val size = when { short.length <= 10 -> if (big) 26 else 22; short.length <= 16 -> if (big) 21 else 18; else -> 17 }
            androidx.compose.foundation.text.BasicText(
                short,
                style = androidx.compose.material3.LocalTextStyle.current.copy(
                    color = Color.White, fontWeight = FontWeight.Black, lineHeight = (size + 3).sp,
                    textAlign = if (end) androidx.compose.ui.text.style.TextAlign.End else androidx.compose.ui.text.style.TextAlign.Start,
                ),
                // One word shrinks to stay whole, whatever the phone's text size.
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = size.sp, stepSize = 1.sp),
                maxLines = if (' ' in short) 2 else 1, overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(code, color = Color.White, fontWeight = FontWeight.Black, fontSize = if (big) 34.sp else 26.sp, maxLines = 1)
            // The airport or station's own name only on the big card, and only when it says more than the code.
            if (big && name.isNotBlank() && !name.trim().substringBefore(' ').equals(code, true)) Text(
                shortPlace(name), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = if (end) androidx.compose.ui.text.style.TextAlign.End else null,
            )
        }
        if (time.isNotBlank()) Text(time, color = Color.White, style = (if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall).copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun Stub(label: String, value: String, modifier: Modifier, mono: Boolean = false, whole: Boolean = false) {
    Column(modifier) {
        Text(label.uppercase(), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp))
        Text(
            value, color = Color.White, maxLines = if (whole) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis,
            style = (if (value.length > 12) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium).copy(fontWeight = FontWeight.Bold, fontFamily = if (mono) FontFamily.Monospace else null),
        )
    }
}

/** The pass large, everything read from the booking, and the actions. */
@Composable
private fun TicketDetail(t: Ticket, today: Long, trip: String?, onOpenTrip: (String) -> Unit, onTap: () -> Unit, onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val masked = LocalPrivacyBlur.current
    var showRaw by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var showOriginal by remember { mutableStateOf(false) }
    val original = remember(t.original) { TicketFiles.file(context, t.original) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            Spacer(Modifier.weight(1f))
            var shareMenu by remember { mutableStateOf(false) }
            fun shareText() {
                val text = buildString {
                    append(t.kind.label).append(": ").append(t.title.ifBlank { t.kind.label })
                    if (t.from.isNotBlank() || t.fromCode.isNotBlank()) append("\n").append(t.from.ifBlank { t.fromCode }).append(" → ").append(t.to.ifBlank { t.toCode })
                    t.startDay?.let { append("\n").append(dayText(it, today)); if (t.startMinute != null) append(" ").append(Tickets.time(t.startMinute)) }
                    val people = t.people
                    if (people.size > 1) people.forEachIndexed { i, p -> append("\n").append(p.name.ifBlank { "Person ${i + 1}" }).append(if (p.seat.isNotBlank()) " · ${p.seat}" else "") }
                    else if (t.seat.isNotBlank()) append("\nSeat: ").append(t.seat)
                    if (t.place.isNotBlank()) append("\n").append(t.place)
                    if (t.phone.isNotBlank()) append("\nPhone: ").append(t.phone)
                    if (t.ref.isNotBlank()) append("\n").append(t.refLabel.ifBlank { "Ref" }).append(": ").append(t.ref)
                }
                com.justtrack.app.ui.theme.Buzz.sending(context)
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share ticket"))
            }
            Box {
                IconButton(onClick = { shareMenu = true }) { Icon(Icons.Rounded.Share, contentDescription = "Share") }
                androidx.compose.material3.DropdownMenu(expanded = shareMenu, onDismissRequest = { shareMenu = false }) {
                    androidx.compose.material3.DropdownMenuItem(text = { Text("As a picture") }, onClick = { shareMenu = false; TicketPicture.share(context, t, withCode = true) })
                    // A friend who needs to know when and where, but shouldn't be able to walk in on it.
                    if (t.code.isNotBlank()) androidx.compose.material3.DropdownMenuItem(text = { Text("As a picture, without the code") }, onClick = { shareMenu = false; TicketPicture.share(context, t, withCode = false) })
                    androidx.compose.material3.DropdownMenuItem(text = { Text("As text") }, onClick = { shareMenu = false; shareText() })
                }
            }
            IconButton(onClick = onTap) { Icon(Icons.Rounded.Contactless, contentDescription = "Tap to send to a friend's phone") }
            IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
            IconButton(onClick = { confirm = true }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete") }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TicketCard(t, today, big = true, trip = trip) {}
            if (t.code.isNotBlank()) GateCode(t)
            else {
                val addCode = rememberCodePicker { code, format ->
                    TicketStore.put(context, t.copy(code = code, codeFormat = format))
                    Toast.makeText(context, "Kept. It shows here, with the screen turned up.", Toast.LENGTH_SHORT).show()
                }
                OutlinedButton(onClick = addCode, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Rounded.QrCode2, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add its QR from a screenshot")
                }
            }
            if (trip != null) {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth().clickable { onOpenTrip(trip) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                        Icon(Icons.Rounded.Luggage, null)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Part of a trip", style = MaterialTheme.typography.labelMedium)
                            Text(trip, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Open the trip")
                    }
                }
            }
            if (t.ref.isNotBlank()) {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().clickable { copy(context, t.ref, t.refLabel.ifBlank { "Reference" }) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(t.refLabel.ifBlank { "Reference" }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(t.ref, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 2.sp))
                        }
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                    }
                }
            }
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (t.startDay != null) Line(if (t.kind == TicketKind.STAY) "Check-in" else if (t.kind == TicketKind.EVENT) "Starts" else "Leaves", "${dayText(t.startDay, today)} ${Tickets.time(t.startMinute)}".trim())
                    if (t.endDay != null || t.endMinute != null) Line(if (t.kind == TicketKind.STAY) "Check-out" else "Arrives", "${dayText(t.endDay, today)} ${Tickets.time(t.endMinute)}".trim())
                    // A bus's From that is its boarding point already shows in full below.
                    val boardingSaysIt = t.kind == TicketKind.BUS && t.place.isNotBlank() && t.from.isNotBlank() &&
                        t.place.replace(" ", "").startsWith(t.from.replace(" ", "").take(24), ignoreCase = true)
                    if (t.from.isNotBlank() && !boardingSaysIt) Line("From", t.from + if (t.fromCode.isNotBlank()) " (${t.fromCode})" else "")
                    if (t.to.isNotBlank()) Line("To", t.to + if (t.toCode.isNotBlank()) " (${t.toCode})" else "")
                    val people = t.people
                    if (t.seat.isNotBlank() && (people.size <= 1 || t.kind == TicketKind.STAY)) Line(if (t.kind == TicketKind.STAY) "Room" else "Seat", t.seat)
                    if (t.travelClass.isNotBlank()) Line(when (t.kind) { TicketKind.STAY -> "Room type"; TicketKind.BUS -> "Bus type"; else -> "Class" }, t.travelClass)
                    if (t.rooms > 0) Line("Rooms", t.rooms.toString())
                    if (people.size == 1 && people[0].name.isNotBlank()) Line(if (t.kind == TicketKind.STAY) "Guest" else "Passenger", listOf(people[0].name, people[0].detail).filter { it.isNotBlank() }.joinToString(" · "))
                    if (t.place.isNotBlank()) Line(if (t.kind == TicketKind.BUS) "Boarding at" else "Address", t.place)
                    if (t.amountMinor > 0L) Line("Paid", MoneyFormat.format(t.amountMinor, "INR", masked = masked))
                    if (t.note.isNotBlank()) Line("Note", t.note)
                }
            }
            if (t.people.size > 1 && t.people.any { it.name.isNotBlank() || it.seat.isNotBlank() }) PeopleCard(t)
            if (t.phone.isNotBlank()) {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().clickable {
                    // Opens the dialer with the number in; nothing is called without you.
                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + t.phone.filter { it.isDigit() || it == '+' }))) }
                }) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(when (t.kind) { TicketKind.STAY -> "Property"; TicketKind.EVENT -> "Venue"; TicketKind.BUS -> "Bus or operator"; else -> "Phone" }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(t.phone, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                        }
                        Icon(Icons.Rounded.Call, contentDescription = "Call")
                    }
                }
            }
            val place = (if (t.kind == TicketKind.STAY || t.kind == TicketKind.EVENT) listOf(t.title, t.place).filter { it.isNotBlank() }.joinToString(", ") else if (t.kind == TicketKind.BUS) t.place.ifBlank { t.from } else "").takeIf { it.isNotBlank() }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!place.isNullOrBlank()) OutlinedButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(place)))) }
                }) { Icon(Icons.Rounded.Map, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Map") }
                if (original != null) OutlinedButton(onClick = { showOriginal = true }) { Icon(Icons.Rounded.Description, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Open the original") }
                if (t.raw.isNotBlank()) TextButton(onClick = { showRaw = !showRaw }) { Text(if (showRaw) "Hide the text" else "Text it was read from") }
            }
            AnimatedVisibility(showRaw) {
                Text(t.raw, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(14.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (showOriginal && original != null) OriginalViewer(original) { showOriginal = false }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete this ticket?") },
        text = { Text("Only from just.track. Your booking isn't cancelled.") },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep") } },
    )
}

/**
 * Pick the booking's screenshot or PDF and keep the QR or barcode on it. For tickets made from text, the AI or by hand:
 * BookMyShow, District, PVR and the rest put the code in the app or the mail, so a screenshot of it is enough.
 */
@Composable
private fun rememberCodePicker(onFound: (code: String, format: String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val codes = withContext(Dispatchers.Default) {
                com.justtrack.app.PictureText.pictures(context, uri).flatMap { runCatching { TicketCodes.find(it) }.getOrDefault(emptyList()) }.distinctBy { it.first }
            }
            // A QR first: a ticket page can carry an app's promo barcode too.
            val best = codes.firstOrNull { it.second == "QR_CODE" } ?: codes.firstOrNull()
            if (best == null) Toast.makeText(context, "No QR or barcode found on it. Try a sharper screenshot with the whole code in view.", Toast.LENGTH_LONG).show()
            else onFound(best.first, best.second)
        }
    }
    return { launcher.launch(arrayOf("image/*", "application/pdf")) }
}

/** The ticket's own barcode or QR, drawn sharp on white, with the screen turned up so a gate scanner reads it. */
@Composable
private fun GateCode(t: Ticket) {
    val context = LocalContext.current
    val picture = remember(t.code, t.codeFormat) { TicketCodes.draw(t.code, t.codeFormat, 900)?.asImageBitmap() } ?: return
    val activity = context as? android.app.Activity
    DisposableEffect(activity) {
        val window = activity?.window
        val before = window?.attributes?.screenBrightness
        window?.attributes = window?.attributes?.apply { screenBrightness = 1f }
        onDispose { if (window != null && before != null) window.attributes = window.attributes.apply { screenBrightness = before } }
    }
    Surface(shape = RoundedCornerShape(18.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
            Image(
                picture, contentDescription = "The ticket's code",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth(if (t.codeFormat == "PDF_417") 1f else 0.7f),
            )
            Spacer(Modifier.height(8.dp))
            Text("Show this at the gate", style = MaterialTheme.typography.labelMedium, color = Color.DarkGray)
        }
    }
}

/** The screenshot or PDF the ticket came from, page by page, kept on the phone. */
@Composable
private fun OriginalViewer(file: File, onClose: () -> Unit) {
    val context = LocalContext.current
    var pages by remember(file) { mutableStateOf<List<androidx.compose.ui.graphics.ImageBitmap>?>(null) }
    LaunchedEffect(file) {
        pages = com.justtrack.app.PictureText.pictures(context, Uri.fromFile(file), most = 10).map { it.asImageBitmap() }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(4.dp)) {
                    IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                    Text("The original", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
                val list = pages
                when {
                    list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    list.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Couldn't open it") }
                    else -> Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        list.forEach { Image(it, contentDescription = null, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Line(label: String, value: String) = Row {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(96.dp))
    Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
}

/**
 * Adding a ticket. Asking an AI comes first: it reads any booking, even a pile at once. Then reading it on the phone
 * from a screenshot, PDF or text, and last filling it in or receiving one by tap.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddTicketSheet(onReceive: () -> Unit, onPaste: () -> Unit, onFile: () -> Unit, onText: (String) -> Unit, onManual: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(false) }
    var many by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.sheetScroll().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Add a ticket", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))

            // 1. The AI: the way most tickets come in.
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DocumentScanner, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Let an AI read it", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        Text("Best", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                    Text("Pick an AI, attach the ticket there, send, then copy its answer.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf(false to "One ticket", true to "Several at once").forEachIndexed { i, (v, label) ->
                            SegmentedButton(selected = many == v, onClick = { many = v }, shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        com.justtrack.app.ui.bills.Assistant.entries.forEach { ai ->
                            Surface(
                                onClick = { com.justtrack.app.ui.bills.openAssistant(context, ai, if (many) Tickets.promptMany else Tickets.prompt, if (many) "the tickets" else "the ticket") },
                                shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.weight(1f),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 8.dp)) {
                                    com.justtrack.app.ui.chats.AiAppLogo(ai.app, 28.dp)
                                    Text(ai.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                            }
                        }
                        // Any other AI app: the prompt is copied and Android's share list opens.
                        Surface(
                            onClick = {
                                val prompt = if (many) Tickets.promptMany else Tickets.prompt
                                copy(context, prompt, "Prompt")
                                runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, prompt), "Open an AI app")) }
                            },
                            shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.weight(1f),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 8.dp)) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.MoreHoriz, null) }
                                Text("Other", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                    Button(onClick = onPaste, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Icon(Icons.Rounded.ContentPaste, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Paste its answer", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }

            // 2. On the phone, nothing goes online.
            Text("Or read it on this phone", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AddWay(Icons.Rounded.Image, "Screenshot or PDF", "Gallery, files, a Gmail PDF", Modifier.weight(1f), onFile)
                AddWay(Icons.Rounded.ContentPaste, "Copied text", "From an SMS or mail", Modifier.weight(1f)) { if (text.isBlank() && !typing) onPaste() else typing = true }
            }
            if (typing || text.isNotBlank()) {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Paste it here") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
                if (text.isNotBlank()) Button(onClick = { onText(text) }, modifier = Modifier.fillMaxWidth()) { Text("Read it") }
            } else {
                TextButton(onClick = { typing = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp)) {
                    Text("Type or paste it in a box instead", style = MaterialTheme.typography.labelMedium)
                }
            }

            // 3. The rest.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onManual, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Fill in myself") }
                OutlinedButton(onClick = onReceive, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.Contactless, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Receive by tap") }
            }
        }
    }
}

/** A square-ish way in: icon, what it is, where it comes from. */
@Composable
private fun AddWay(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(MaterialTheme.colorScheme.secondaryContainer)) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 2)
                Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
        }
    }
}

/**
 * Check and fix what was read before it's kept. Parts read for certain (from the barcode or a labelled line)
 * look normal; guessed ones say so; ones that can't be right are in red, with why.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TicketEditor(start: TicketRead, trips: List<TicketTrip>, onDismiss: () -> Unit, onSave: (Ticket) -> Unit, onSaveAll: ((Ticket) -> Unit)? = null) {
    var t by remember(start.ticket.id) {
        mutableStateOf(start.ticket.let { s ->
            // Older stays and shows kept their address in From.
            val moved = if ((s.kind == TicketKind.STAY || s.kind == TicketKind.EVENT) && s.address.isBlank() && s.from.isNotBlank()) s.copy(address = s.from, from = "") else s
            moved.copy(travellers = moved.people.ifEmpty { if (moved.seat.isNotBlank() && moved.kind != TicketKind.STAY) listOf(Traveller(seat = moved.seat)) else emptyList() })
        })
    }
    var touched by remember(start.ticket.id) { mutableStateOf(setOf<TicketField>()) }
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now().toEpochDay() }
    val wasRead = start.source.isNotBlank()
    val problems = TicketReader.problems(t, today)
    val guessed = if (wasRead) TicketReader.filled(t) - start.sure - touched else emptySet()
    fun edit(f: TicketField, change: (Ticket) -> Ticket) { t = change(t); touched = touched + f }
    fun flag(f: TicketField): String? = problems[f] ?: if (f in guessed) "Guessed: check it" else null
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.sheetScroll().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (wasRead) "Check the ticket" else if (start.ticket.raw.isBlank() && start.ticket.title.isBlank()) "New ticket" else "Edit the ticket", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            val word = if ("AI" in start.source) "Ticket" else "Journey"
            if (start.legs > 1) Text(
                "$word ${start.leg + 1} of ${start.legs}: each is saved as its own ticket" + if (start.leg + 1 < start.legs) ". The next one opens after this." else ".",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
            )
            if (wasRead) ReadSummary(start.source, start.sure.size, guessed.size, problems.size)
            // How it will look in the wallet, changing as you fix things.
            TicketCard(t, today, big = true, trip = t.tripId?.let { id -> trips.firstOrNull { it.id == id }?.name }) {}
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TicketKind.entries.forEach { k -> FilterChip(selected = t.kind == k, onClick = { edit(TicketField.KIND) { it.copy(kind = k) } }, label = { Text(k.label) }, leadingIcon = { Icon(kindStyle(k).first, null, Modifier.size(16.dp)) }) }
            }
            ProviderPicker(t) { p -> t = t.copy(provider = p) }
            Field(when (t.kind) { TicketKind.TRAIN -> "Train"; TicketKind.FLIGHT -> "Airline and flight"; TicketKind.BUS -> "Bus operator"; TicketKind.STAY -> "Hotel or place"; TicketKind.EVENT -> "Show or event"; else -> "What" }, t.title, flag = flag(TicketField.TITLE)) { v -> edit(TicketField.TITLE) { it.copy(title = v) } }
            if (t.kind != TicketKind.STAY && t.kind != TicketKind.EVENT) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("From", t.from, Modifier.weight(1f), flag = flag(TicketField.FROM), bad = TicketField.FROM in problems) { v -> edit(TicketField.FROM) { it.copy(from = v) } }
                    Field("Code", t.fromCode, Modifier.width(88.dp), caps = true, bad = TicketField.FROM in problems) { v -> edit(TicketField.FROM) { it.copy(fromCode = v.uppercase().take(5)) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("To", t.to, Modifier.weight(1f), flag = flag(TicketField.TO), bad = TicketField.TO in problems) { v -> edit(TicketField.TO) { it.copy(to = v) } }
                    Field("Code", t.toCode, Modifier.width(88.dp), caps = true, bad = TicketField.TO in problems) { v -> edit(TicketField.TO) { it.copy(toCode = v.uppercase().take(5)) } }
                }
            }
            if (t.kind == TicketKind.STAY || t.kind == TicketKind.EVENT || t.kind == TicketKind.BUS) {
                Field(when (t.kind) { TicketKind.STAY -> "Address and area"; TicketKind.EVENT -> "Venue and address"; else -> "Boarding address or landmark" }, t.address, flag = flag(TicketField.ADDRESS)) { v -> edit(TicketField.ADDRESS) { it.copy(address = v) } }
                Field(when (t.kind) { TicketKind.STAY -> "Property's phone"; TicketKind.EVENT -> "Venue's phone"; else -> "Bus or operator's phone" }, t.phone, flag = flag(TicketField.PHONE), bad = TicketField.PHONE in problems, phone = true) { v -> edit(TicketField.PHONE) { it.copy(phone = v.trim()) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { pickStart = true }, modifier = Modifier.weight(1f)) { Text(t.startDay?.let { dayText(it, today) } ?: if (t.kind == TicketKind.STAY) "Check-in day" else "Day") }
                Field("Time", Tickets.time(t.startMinute), Modifier.width(100.dp), number = true) { v -> edit(TicketField.START) { it.copy(startMinute = parseTime(v) ?: it.startMinute.takeIf { _ -> v.isNotBlank() }) } }
            }
            FieldNote(flag(TicketField.START), TicketField.START in problems)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { pickEnd = true }, modifier = Modifier.weight(1f)) { Text(t.endDay?.let { dayText(it, today) } ?: if (t.kind == TicketKind.STAY) "Check-out day" else "Arrives (day)") }
                Field("Time", Tickets.time(t.endMinute), Modifier.width(100.dp), number = true) { v -> edit(TicketField.END) { it.copy(endMinute = parseTime(v) ?: it.endMinute.takeIf { _ -> v.isNotBlank() }) } }
            }
            FieldNote(flag(TicketField.END), TicketField.END in problems)
            Field(t.refLabel.ifBlank { "PNR / booking ID" }, t.ref, caps = true, flag = flag(TicketField.REF), bad = TicketField.REF in problems) { v -> edit(TicketField.REF) { it.copy(ref = v.uppercase().trim()) } }
            Field(when (t.kind) { TicketKind.STAY -> "Room type"; TicketKind.BUS -> "Bus type"; else -> "Class" }, t.travelClass, flag = flag(TicketField.CLASS)) { v -> edit(TicketField.CLASS) { it.copy(travelClass = v) } }
            if (t.kind == TicketKind.STAY) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Room or bed no.", t.seat, Modifier.weight(1f), flag = flag(TicketField.SEAT)) { v -> edit(TicketField.SEAT) { it.copy(seat = v) } }
                    Field("Rooms", if (t.rooms > 0) t.rooms.toString() else "", Modifier.width(100.dp), number = true) { v -> t = t.copy(rooms = v.trim().toIntOrNull()?.coerceIn(0, 50) ?: 0) }
                }
            }
            People(t, flag(TicketField.PASSENGERS) ?: flag(TicketField.SEAT), TicketField.PASSENGERS in problems || TicketField.SEAT in problems) { list ->
                edit(TicketField.PASSENGERS) { it.copy(travellers = list) }
            }
            Field("Paid (₹)", if (t.amountMinor > 0L) (t.amountMinor / 100.0).let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } else "", number = true, flag = flag(TicketField.AMOUNT)) { v ->
                edit(TicketField.AMOUNT) { it.copy(amountMinor = v.replace(",", "").toDoubleOrNull()?.let { a -> kotlin.math.round(a * 100).toLong() } ?: 0L) }
            }
            Field("Note", t.note) { v -> t = t.copy(note = v) }
            if (trips.isNotEmpty()) {
                Text("Part of a trip?", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                val near = remember(t.startDay, trips) {
                    // Trips around this ticket's day first, then the newest.
                    trips.sortedWith(compareBy<TicketTrip> { tr -> t.startDay?.let { d -> tr.startDay?.let { kotlin.math.abs(it - d) } } ?: Long.MAX_VALUE }.thenByDescending { it.id })
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = t.tripId == null, onClick = { t = t.copy(tripId = null) }, label = { Text("No trip") })
                    near.forEach { tr ->
                        FilterChip(selected = t.tripId == tr.id, onClick = { t = t.copy(tripId = tr.id) }, label = { Text(tr.name) }, leadingIcon = { Icon(Icons.Rounded.Luggage, null, Modifier.size(16.dp)) })
                    }
                }
            }
            val pickCode = rememberCodePicker { code, format -> t = t.copy(code = code, codeFormat = format) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.QrCode2, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (t.code.isNotBlank()) "Its ${if (t.codeFormat == "QR_CODE") "QR code" else "barcode"} is kept, to show at the gate." else "No QR yet. Add one from the booking's screenshot.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                )
                if (t.code.isNotBlank()) TextButton(onClick = { t = t.copy(code = "", codeFormat = "") }) { Text("Remove") }
                TextButton(onClick = pickCode) { Text(if (t.code.isNotBlank()) "Change" else "Add") }
            }
            Button(onClick = { onSave(Tickets.settle(t)) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Text((if (problems.isEmpty()) "Save to tickets" else "Save anyway") + if (start.legs > 1 && start.leg + 1 < start.legs) " · next journey" else "")
            }
            val left = start.legs - start.leg - 1
            if (onSaveAll != null && left > 0) OutlinedButton(onClick = { onSaveAll(Tickets.settle(t)) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Save this and the other $left as they are")
            }
        }
    }
    if (pickStart || pickEnd) {
        val state = rememberDatePickerState(initialSelectedDateMillis = ((if (pickStart) t.startDay else t.endDay ?: t.startDay) ?: today) * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { pickStart = false; pickEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms -> val d = ms / 86_400_000L; if (pickStart) edit(TicketField.START) { it.copy(startDay = d) } else edit(TicketField.END) { it.copy(endDay = d) } }
                    pickStart = false; pickEnd = false
                }) { Text("OK") }
            },
        ) { DatePicker(state) }
    }
}

/**
 * Everyone on the booking, one row each with their own seat: four on a bus is four rows. A name can stay
 * empty ("Person 3") when only the seat is known.
 */
/**
 * Who it's booked with, picked here rather than guessed from the name: Airbnb, IndiGo, redBus… or typed in.
 * Tap the picked one again to go back to guessing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderPicker(t: Ticket, onPick: (String) -> Unit) {
    val choices = providerChoices(t.kind)
    val guess = remember(t.title, t.raw, t.kind) { if (t.provider.isBlank()) brandOf(t) else null }
    var typing by remember(t.id) { mutableStateOf(false) }
    val custom = t.provider.isNotBlank() && choices.none { it.label.equals(t.provider, true) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            when {
                t.provider.isNotBlank() -> "Booked with ${t.provider}"
                guess != null -> "Booked with: looks like ${guess.label}. Tap to confirm, or pick another"
                else -> "Booked with"
            },
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            val shown = (listOfNotNull(guess) + choices).distinctBy { it.key }
            shown.forEach { via ->
                val on = t.provider.equals(via.label, true)
                com.justtrack.app.ui.components.ViaChip(via, selected = on) { onPick(if (on) "" else via.label) }
            }
            if (custom) com.justtrack.app.ui.components.ViaChip(providerVia(t.provider, t.kind), selected = true) { onPick("") }
            AssistChip(onClick = { typing = true }, label = { Text("Other") }, leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp)) })
        }
        if (typing) {
            var name by remember { mutableStateOf(if (custom) t.provider else "") }
            AlertDialog(
                onDismissRequest = { typing = false },
                title = { Text("Booked with") },
                text = { OutlinedTextField(name, { name = it.take(40) }, singleLine = true, placeholder = { Text("The app, airline, operator or hotel") }) },
                confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onPick(name.trim()); typing = false }) { Text("Use it") } },
                dismissButton = { TextButton(onClick = { typing = false }) { Text("Cancel") } },
            )
        }
    }
}

@Composable
private fun People(t: Ticket, flag: String?, bad: Boolean, onChange: (List<Traveller>) -> Unit) {
    val stay = t.kind == TicketKind.STAY
    val list = t.travellers
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (stay) "Guests" else "People", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            if (list.isNotEmpty()) Text("${list.size} ${if (list.size == 1) "person" else "people"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        list.forEachIndexed { i, p ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Field("Name", p.name, Modifier.weight(1f)) { v -> onChange(list.toMutableList().also { it[i] = p.copy(name = v) }) }
                if (!stay) Field(if (t.kind == TicketKind.TRAIN) "Berth" else "Seat", p.seat, Modifier.width(110.dp), caps = true) { v -> onChange(list.toMutableList().also { it[i] = p.copy(seat = v) }) }
                IconButton(onClick = { onChange(list.toMutableList().also { it.removeAt(i) }) }) { Icon(Icons.Rounded.Close, contentDescription = "Remove person ${i + 1}") }
            }
            if (p.detail.isNotBlank()) Text(p.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        }
        FieldNote(flag, bad)
        TextButton(onClick = { onChange(list + Traveller()) }) {
            Icon(Icons.Rounded.PersonAdd, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (stay) "Add a guest" else "Add a person")
        }
    }
}

/** Everyone on it, each with their seat and status. */
@Composable
private fun PeopleCard(t: Ticket) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${t.people.size} ${if (t.kind == TicketKind.STAY) "guests" else "people"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            t.people.forEachIndexed { i, p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer)) {
                        Text(p.name.replace(Regex("""^\s*(mr|mrs|ms|miss|mstr|master|dr)\b\.?\s+""", RegexOption.IGNORE_CASE), "").trim().firstOrNull()?.uppercase() ?: "${i + 1}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name.ifBlank { "Person ${i + 1}" }, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), color = if (p.name.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
                        if (p.detail.isNotBlank()) Text(p.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (p.seat.isNotBlank()) Text(p.seat, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

/** What it was read from, and how much of it is certain. */
@Composable
private fun ReadSummary(source: String, sure: Int, guessed: Int, wrong: Int) {
    val fine = guessed == 0 && wrong == 0
    val good = com.justtrack.app.ui.theme.LocalTrackerColors.current.income
    Surface(shape = RoundedCornerShape(16.dp), color = if (wrong > 0) MaterialTheme.colorScheme.errorContainer else if (fine) good.copy(alpha = 0.16f) else MaterialTheme.colorScheme.secondaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Icon(if (wrong > 0) Icons.Rounded.ErrorOutline else if (fine) Icons.Rounded.Verified else Icons.Rounded.FactCheck, null)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Read from $source", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(
                    listOfNotNull(
                        if (sure > 0) "$sure part${if (sure == 1) "" else "s"} read for sure" else null,
                        if (guessed > 0) "$guessed guessed, marked below" else null,
                        if (wrong > 0) "$wrong to fix" else null,
                    ).joinToString(" · ").ifBlank { "Nothing read for sure: check it all" },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun FieldNote(text: String?, bad: Boolean) {
    if (text != null) Text(text, style = MaterialTheme.typography.bodySmall, color = if (bad) MaterialTheme.colorScheme.error else guessed(), modifier = Modifier.padding(start = 4.dp))
}

/** Amber for "guessed, have a look": not the red of something that can't be right. */
@Composable
private fun guessed(): Color = if (MaterialTheme.colorScheme.surface.red + MaterialTheme.colorScheme.surface.green < 1f) Color(0xFFFFB74D) else Color(0xFFB26A00)

private fun parseTime(s: String): Int? = Regex("""^(\d{1,2})[:.]?(\d{2})$""").find(s.trim())?.let { m ->
    val h = m.groupValues[1].toInt(); val mi = m.groupValues[2].toInt()
    if (h in 0..23 && mi in 0..59) h * 60 + mi else null
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), caps: Boolean = false, number: Boolean = false, flag: String? = null, bad: Boolean = false, phone: Boolean = false, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    val guessColor = guessed()
    OutlinedTextField(
        value = text, onValueChange = { text = it; if (!number) onChange(it) },
        label = { Text(label) }, singleLine = true, modifier = modifier.then(if (number) Modifier.onFocusLeave { onChange(text) } else Modifier),
        keyboardOptions = if (phone) KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone) else KeyboardOptions(capitalization = if (caps) KeyboardCapitalization.Characters else KeyboardCapitalization.Words.takeIf { label.contains("name", true) } ?: KeyboardCapitalization.Sentences),
        placeholder = if (number && label == "Time") ({ Text("19:20") }) else null,
        isError = bad,
        supportingText = flag?.let { { Text(it, color = if (bad) MaterialTheme.colorScheme.error else guessColor) } },
        colors = if (flag != null && !bad) OutlinedTextFieldDefaults.colors(unfocusedBorderColor = guessColor, unfocusedLabelColor = guessColor) else OutlinedTextFieldDefaults.colors(),
    )
}

/** Runs [block] when the field loses focus, so a half-typed time isn't read early. */
private fun Modifier.onFocusLeave(block: () -> Unit): Modifier = this.then(
    Modifier.onFocusChanged { if (!it.isFocused) block() },
)
