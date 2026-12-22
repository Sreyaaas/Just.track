package com.justtrack.app.ui.places

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceKind
import com.justtrack.app.data.local.PlaceVisitEntity
import com.justtrack.app.domain.OnMe
import com.justtrack.app.domain.PlaceAi
import com.justtrack.app.domain.about
import com.justtrack.app.domain.with
import com.justtrack.app.ui.sections.AskAi
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.today
import kotlinx.coroutines.delay

/** The reel an AI was last asked about, kept so Paste still knows it after a trip to the other app. */
internal object ReelWait {
    private fun prefs(context: Context) = context.getSharedPreferences("places_reel", Context.MODE_PRIVATE)
    fun link(context: Context): String? = prefs(context).getString("link", null)
    fun set(context: Context, link: String?) = prefs(context).edit().putString("link", link).apply()
}

internal fun linkIn(text: String): String = Regex("""https?://[^\s<>"]+""").find(text)?.value.orEmpty()

internal fun sendText(context: Context, text: String) {
    runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send")) }
}

private val PlaceKind.colors: List<Color>
    get() = when (this) {
        PlaceKind.CAFE -> listOf(Color(0xFF8A5A3B), Color(0xFF54301C))
        PlaceKind.FOOD -> listOf(Color(0xFFE4572E), Color(0xFF9C2A14))
        PlaceKind.STAY -> listOf(Color(0xFF4C5BD4), Color(0xFF28307F))
        PlaceKind.SIGHT -> listOf(Color(0xFF1C8C6E), Color(0xFF0B4F4A))
        PlaceKind.SHOP -> listOf(Color(0xFFC0357F), Color(0xFF6E1A56))
        PlaceKind.THING -> listOf(Color(0xFFC77700), Color(0xFF7A3E00))
    }

/** A cover in the kind's colours with its icon large and half out of frame. */
@Composable
private fun Cover(place: PlaceEntity, height: Dp, modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    Box(modifier.fillMaxWidth().height(height).clipToBounds().background(Brush.linearGradient(place.kind.colors))) {
        Icon(
            place.kind.icon, contentDescription = null, tint = Color.White.copy(alpha = 0.2f),
            modifier = Modifier.align(Alignment.CenterEnd).size(height * 1.15f).offset(x = height * 0.22f, y = height * 0.12f).graphicsLayer { rotationZ = -14f },
        )
        content()
    }
}

@Composable
private fun OnCover(text: String, modifier: Modifier = Modifier) = Text(
    text,
    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
    color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
    modifier = modifier.clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.3f)).padding(horizontal = 8.dp, vertical = 3.dp),
)

@Composable
internal fun PlaceTile(place: PlaceEntity, visits: String?, modifier: Modifier, onOpen: () -> Unit) {
    val about = place.about
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier) {
        Column {
            Cover(place, 92.dp) {
                (about.area.ifBlank { place.city }).takeIf { it.isNotBlank() }?.let { OnCover(it, Modifier.align(Alignment.BottomStart).padding(10.dp)) }
                if (place.isFavourite) Icon(Icons.Rounded.Favorite, contentDescription = "Favourite", tint = Color.White, modifier = Modifier.align(Alignment.TopStart).padding(10.dp).size(18.dp))
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(place.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                val line = visits ?: about.cost.ifBlank { place.kind.label }
                Text(line, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val more = about.mustTry.ifBlank { place.note }.ifBlank { place.recommendedBy.takeIf { it.isNotBlank() }?.let { "$it said to go" }.orEmpty() }
                if (more.isNotBlank()) Text(more, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun PlannedRow(place: PlaceEntity, onOpen: () -> Unit) {
    val day = place.about.planDay ?: return
    Surface(onClick = onOpen, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(14.dp)) {
            Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(place.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(
                when (day - today()) { 0L -> "Today"; 1L -> "Tomorrow"; else -> dayText(day) },
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

/** The way in for a reel: shared from Instagram, or its link copied. */
@Composable
internal fun ReelCard(waiting: Boolean, big: Boolean, onOpen: () -> Unit) {
    val ink = Color.White
    Surface(onClick = onOpen, shape = RoundedCornerShape(24.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.background(Brush.linearGradient(listOf(Color(0xFF6A2BC2), Color(0xFFC2185B), Color(0xFFC94F00)))).padding(horizontal = 18.dp, vertical = if (big) 26.dp else 16.dp),
        ) {
            Icon(Icons.Rounded.Movie, contentDescription = null, tint = ink, modifier = Modifier.size(if (big) 40.dp else 30.dp))
            Column(Modifier.weight(1f)) {
                Text(if (waiting) "Got the answer?" else "Saw it in a reel?", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = ink)
                Text(
                    if (waiting) "Copy what the AI said, then tap here to save the places." else "Copy its link and tap here. Every place in it gets saved.",
                    style = MaterialTheme.typography.bodyMedium, color = ink,
                )
            }
        }
    }
}

/** A reel in, places out: pick an AI, paste what it says, untick what you don't want. */
@Composable
internal fun ReelSheet(
    link: String,
    known: List<PlaceEntity>,
    onDismiss: () -> Unit,
    onSave: (List<PlaceEntity>) -> Unit,
    onForget: () -> Unit,
    answer: String? = null,
    onTypeIt: (() -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    var url by rememberSaveable { mutableStateOf(link) }
    var caption by rememberSaveable { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf(answer?.let { PlaceAi.read(it, link) }.orEmpty()) }
    var skip by remember { mutableStateOf(emptySet<Int>()) }
    fun saved(p: PlaceEntity) = known.any { it.name.equals(p.name, ignoreCase = true) && (it.city.isBlank() || p.city.isBlank() || it.city.equals(p.city, ignoreCase = true)) }

    if (found.isNotEmpty()) {
        EditorSheet(if (found.size == 1) "Found it" else "Found ${found.size} places", onDismiss) {
            found.forEachIndexed { i, p ->
                val on = i !in skip
                val a = p.about
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.toggleable(on, role = Role.Checkbox) { skip = if (on) skip + i else skip - i }.padding(end = 6.dp),
                    ) {
                        Box(Modifier.width(64.dp).padding(10.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(p.kind.colors)).height(44.dp), contentAlignment = Alignment.Center) {
                            Icon(p.kind.icon, contentDescription = p.kind.label, tint = Color.White)
                        }
                        Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                listOf(a.area, p.city, a.cost).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (saved(p)) Text("Already saved, this adds the details", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            else if (a.why.isNotBlank()) Text(a.why, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(8.dp))
                    }
                }
            }
            Text("An AI can get prices, hours and even names wrong, so check before you travel.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val count = found.size - skip.size
            Button(
                enabled = count > 0,
                onClick = {
                    ReelWait.set(context, null)
                    onSave(
                        found.filterIndexed { i, _ -> i !in skip }.map { p ->
                            // Saving one you already have adds the details to it.
                            val old = known.firstOrNull { saved(p) && it.name.equals(p.name, ignoreCase = true) } ?: return@map p
                            old.copy(city = old.city.ifBlank { p.city }, url = old.url.ifBlank { p.url }).with(p.about.copy(planDay = old.about.planDay))
                        },
                    )
                },
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text(if (count == 1) "Save this place" else "Save $count places") }
        }
        return
    }
    EditorSheet("Find the places in a reel", onDismiss) {
        header?.invoke()
        Field(url, { url = it.trim() }, "Link", placeholder = "https://www.instagram.com/reel/…")
        FieldLabel("1. Send it to an AI")
        AskAi(
            prompt = { PlaceAi.reelPrompt(url, caption) },
            onAsked = { ReelWait.set(context, url); note = null },
            enabled = url.isNotBlank() || caption.isNotBlank(),
        )
        FieldLabel("2. Copy its whole answer and come back")
        Button(
            onClick = {
                val got = PlaceAi.read(com.justtrack.app.ui.bills.clipboard(context), url)
                if (got.isEmpty()) note = "No places in what you copied. If the AI couldn't open the reel, send it a screenshot in the same chat, then copy the new answer."
                else { found = got; skip = emptySet() }
            },
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp),
        ) { Text("Paste its answer") }
        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        Field(caption, { caption = it }, "Caption (optional)", singleLine = false, hint = "Some AIs can't open Instagram. Pasting the caption helps.")
        FlowRowButtons(onTypeIt, ReelWait.link(context) != null) { ReelWait.set(context, null); onForget() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowButtons(onTypeIt: (() -> Unit)?, waiting: Boolean, onForget: () -> Unit) {
    if (onTypeIt == null && !waiting) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        onTypeIt?.let { SmallButton("Type it myself", filled = false, onClick = it) }
        if (waiting) SmallButton("Forget this reel", filled = false, onClick = onForget)
    }
}

/** Everything about one place, with what you'd do next up top. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlaceSheet(
    place: PlaceEntity,
    statsLine: String?,
    visits: List<PlaceVisitEntity>,
    onDismiss: () -> Unit,
    onSave: (PlaceEntity) -> Unit,
    onVisit: () -> Unit,
    onRemoveVisit: (Long) -> Unit,
    onEdit: () -> Unit,
) {
    val context = LocalContext.current
    val about = place.about
    val isThing = place.kind == PlaceKind.THING
    var planning by remember { mutableStateOf(false) }
    EditorSheet(place.name, onDismiss) {
        Cover(place, 120.dp, Modifier.clip(RoundedCornerShape(20.dp))) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                listOf(place.kind.label, listOf(about.area, place.city).filter { it.isNotBlank() }.distinct().joinToString(", "), about.cost).filter { it.isNotBlank() }.forEach { OnCover(it) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isThing || place.city.isNotBlank()) SmallButton("Directions") { openInMaps(context, place) }
            SmallButton(if (isThing) "Did it" else if (place.isDone) "Went again" else "I went", onClick = onVisit)
            if (place.url.isNotBlank()) SmallButton(if ("instagr" in place.url) "Watch the reel" else "Open link") { openLink(context, place.url) }
            SmallButton(if (about.planDay != null) "Change the day" else "Plan a day", filled = false) { planning = !planning }
            SmallButton("Send", filled = false) { sendText(context, PlaceAi.shareText(if (isThing) "Let's do this" else "Let's go here", listOf(place))) }
            SmallButton("Edit", filled = false, onClick = onEdit)
        }
        if (planning || about.planDay?.let { it >= today() } == true) {
            DayField("Going on", about.planDay, quick = listOf("Today" to 0L, "Tomorrow" to 1L, "Saturday" to OnMe.nextWeekday(today(), 5, sameDayCounts = false) - today()), none = "No day yet") { day ->
                onSave(place.with(about.copy(planDay = day)))
            }
        }
        if (about.why.isNotBlank()) Text(about.why, style = MaterialTheme.typography.bodyLarge)
        Fact("Must try", about.mustTry)
        Fact("Best time", about.bestTime)
        Fact("Hours", about.hours)
        Fact("Tip", about.tip)
        Fact("Vibe", about.vibe)
        Fact("Address", about.address)
        Fact("Note", place.note.takeIf { it != about.address }.orEmpty())
        Fact("Told by", place.recommendedBy)
        if (!about.any() && !isThing) {
            Text("No details yet. Edit it to get the address, cost, hours and what to try from an AI.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        statsLine?.let { Text(it, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)) }
        if (visits.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                visits.sortedByDescending { it.dateEpochDay }.take(12).forEach { visit ->
                    InputChip(
                        selected = false,
                        onClick = { onRemoveVisit(visit.dateEpochDay) },
                        label = { Text(dayText(visit.dateEpochDay)) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove this visit", modifier = Modifier.size(16.dp)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    if (value.isBlank()) return
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(84.dp).padding(top = 2.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

/** For "where should we go?": the names roll past and one stops. */
@Composable
internal fun PickForMe(places: List<PlaceEntity>, onDismiss: () -> Unit, onOpen: (PlaceEntity) -> Unit) {
    if (places.isEmpty()) return onDismiss()
    val order = remember { places.shuffled() }
    var at by rememberSaveable { mutableIntStateOf(0) }
    var round by rememberSaveable { mutableIntStateOf(1) }
    var rolling by remember { mutableStateOf(true) }
    LaunchedEffect(round) {
        rolling = true
        val steps = 14 + (0 until order.size).random()
        repeat(steps) { i -> at++; delay(55L + i * i) }
        rolling = false
    }
    val place = order[at % order.size]
    EditorSheet(if (rolling) "Picking…" else "Go here", onDismiss) {
        AnimatedContent(place, transitionSpec = { slideInVertically { it } togetherWith slideOutVertically { -it } }, label = "pick", modifier = Modifier.clip(RoundedCornerShape(24.dp)).clipToBounds()) { p ->
            Cover(p, 180.dp) {
                Column(Modifier.align(Alignment.Center).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(p.name, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = Color.White, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(listOf(p.about.area.ifBlank { p.city }, p.about.cost).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(enabled = !rolling, onClick = { onOpen(place) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Text("Take me there") }
            Spacer(Modifier.width(0.dp))
            androidx.compose.material3.OutlinedButton(enabled = !rolling, onClick = { round++ }, shape = RoundedCornerShape(14.dp)) { Text("Pick again") }
        }
    }
}
