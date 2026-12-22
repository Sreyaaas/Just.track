package com.justtrack.app.ui.places

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import com.justtrack.app.domain.PlaceAi
import com.justtrack.app.domain.PlaceFacts
import com.justtrack.app.domain.about
import com.justtrack.app.domain.with
import com.justtrack.app.ui.bills.clipboard
import com.justtrack.app.ui.sections.AskAi
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceKind
import com.justtrack.app.data.local.PlaceVisitEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PlaceStats
import com.justtrack.app.domain.Places
import com.justtrack.app.ui.sections.Choices
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.EmptyNote
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.GroupTitle
import com.justtrack.app.ui.sections.ItemCard
import com.justtrack.app.ui.sections.OnOff
import com.justtrack.app.ui.sections.SectionPage
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val PlaceKind.icon: ImageVector
    get() = when (this) {
        PlaceKind.CAFE -> Icons.Rounded.LocalCafe
        PlaceKind.FOOD -> Icons.Rounded.Restaurant
        PlaceKind.STAY -> Icons.Rounded.Hotel
        PlaceKind.SIGHT -> Icons.Rounded.Landscape
        PlaceKind.SHOP -> Icons.Rounded.Storefront
        PlaceKind.THING -> Icons.Rounded.Flag
    }

private enum class Tab(val label: String) { TO_GO("Want to go"), BEEN("Been"), LOVED("Favourites"), BUCKET("Bucket list") }

/** What the page can do with a place. */
class PlaceActions(
    val save: (PlaceEntity) -> Unit,
    val delete: (PlaceEntity) -> Unit,
    /** Been there today. */
    val visit: (PlaceEntity) -> Unit,
    val removeVisit: (PlaceEntity, Long) -> Unit,
    /** Opens the expense sheet with the place's name filled in. */
    val logSpend: (PlaceEntity) -> Unit,
    /** Several at once, from one reel. */
    val saveAll: (List<PlaceEntity>) -> Unit = {},
    /** [delete] only puts a place here. */
    val archived: List<PlaceEntity> = emptyList(),
    val restore: (PlaceEntity) -> Unit = {},
    val deleteForGood: (PlaceEntity) -> Unit = {},
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlacesScreen(
    places: List<PlaceEntity>,
    visits: List<PlaceVisitEntity>,
    transactions: List<TransactionDetailRow>,
    currency: String,
    onBack: () -> Unit,
    actions: PlaceActions,
) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Tab.TO_GO) }
    var city by rememberSaveable { mutableStateOf<String?>(null) }
    var kind by rememberSaveable { mutableStateOf<PlaceKind?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var planningDay by rememberSaveable { mutableStateOf(false) }
    var reel by rememberSaveable { mutableStateOf<String?>(null) }
    var waitingFor by remember { mutableStateOf(ReelWait.link(context)) }
    var justWent by remember { mutableStateOf<PlaceEntity?>(null) }
    val masked = LocalPrivacyBlur.current
    val stats by produceState(emptyMap<Long, PlaceStats>(), places, visits, transactions, currency) {
        value = withContext(Dispatchers.Default) { places.associate { it.id to Places.stats(it, visits, transactions, currency) } }
    }

    val inTab = places.filter {
        when (tab) {
            Tab.TO_GO -> !it.isDone && !it.isBucket
            Tab.BEEN -> it.isDone
            Tab.LOVED -> it.isFavourite
            Tab.BUCKET -> it.isBucket
        }
    }
    val cities = inTab.map { it.city.trim() }.filter { it.isNotEmpty() }.groupBy { it.lowercase() }.values.sortedByDescending { it.size }.map { it.first() }
    val inCity = city?.takeIf { picked -> cities.any { it.equals(picked, ignoreCase = true) } }
    val ofCity = if (inCity == null) inTab else inTab.filter { it.city.trim().equals(inCity, ignoreCase = true) }
    val kinds = PlaceKind.entries.filter { k -> ofCity.any { it.kind == k } }
    val inKind = kind?.takeIf { it in kinds }
    val shown = (if (inKind == null) ofCity else ofCity.filter { it.kind == inKind }).sortedByDescending { it.createdAtMillis }
    val planned = places.filter { p -> p.about.planDay?.let { it >= today() } == true }.sortedBy { it.about.planDay }

    var showArchive by rememberSaveable { mutableStateOf(false) }
    if (showArchive) com.justtrack.app.ui.sections.ArchiveSheet(
        actions.archived.map { p ->
            com.justtrack.app.ui.sections.Archived(p.id, p.name, p.city, "Its details and your visits go. Expenses you logged there stay.", { actions.restore(p) }, { actions.deleteForGood(p) })
        },
    ) { showArchive = false }

    fun went(place: PlaceEntity) {
        actions.visit(place.with(place.about.copy(planDay = null)))
        justWent = place
    }

    SectionPage("Places", onBack, if (tab == Tab.BUCKET) "Add to bucket list" else "Add place", { adding = true }) {
        item(key = "reel") { ReelCard(waitingFor != null, places.isEmpty()) { reel = waitingFor ?: linkIn(clipboard(context)) } }
        if (planned.isNotEmpty()) {
            item(key = "planned") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GroupTitle("Going soon")
                    planned.take(3).forEach { p -> PlannedRow(p) { openId = p.id } }
                }
            }
        }
        item(key = "tabs") { Choices(Tab.entries, tab, { t -> t.label }) { tab = it } }
        if (cities.size > 1) {
            item(key = "cities") { Choices(listOf<String?>(null) + cities, inCity, { it ?: "Everywhere" }) { city = it } }
        }
        if (kinds.size > 1 && ofCity.size > 5) {
            item(key = "kinds") { Choices(listOf<PlaceKind?>(null) + kinds, inKind, { it?.label ?: "Anything" }) { kind = it } }
        }
        if (tab == Tab.TO_GO && shown.size > 1) {
            item(key = "do") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton("Pick one for me") { picking = true }
                    (inCity ?: cities.singleOrNull())?.let { SmallButton("Plan a day in $it") { planningDay = true } }
                    SmallButton("Send this list", filled = false) {
                        sendText(context, PlaceAi.shareText(if (inCity != null) "Places in $inCity" else "Places I want to go", shown))
                    }
                }
            }
        }
        if (shown.isEmpty()) {
            item {
                when (tab) {
                    Tab.TO_GO -> EmptyNote(Icons.Rounded.Place, "Nowhere yet", "In Instagram, tap Share on a reel and pick just.track. Google Maps, YouTube and Zomato links work too.")
                    Tab.BEEN -> EmptyNote(Icons.Rounded.Place, "Nothing here yet", "Places you've been, with how often and what it usually costs you.")
                    Tab.LOVED -> EmptyNote(Icons.Rounded.FavoriteBorder, "No favourites yet", "For the ones worth going back to.")
                    Tab.BUCKET -> EmptyNote(Icons.Rounded.Flag, "Your bucket list is empty", "Northern lights, a skydive, that one trek. Nobody's counting.")
                }
            }
        }
        val (done, open) = if (tab == Tab.BUCKET) shown.partition { it.isDone } else emptyList<PlaceEntity>() to shown
        tiles(open, stats, currency, masked) { openId = it.id }
        if (done.isNotEmpty()) {
            item(key = "done") { GroupTitle("Done · ${done.size} of ${shown.size}") }
            tiles(done, stats, currency, masked) { openId = it.id }
        }
        if (actions.archived.isNotEmpty()) item(key = "archive") { com.justtrack.app.ui.sections.ArchiveLink(actions.archived.size) { showArchive = true } }
    }

    val opened = places.firstOrNull { it.id == openId }
    val edited = places.firstOrNull { it.id == editingId }
    when {
        edited != null -> PlaceEditor(
            start = edited,
            onDismiss = { editingId = null },
            onSave = { actions.save(it); editingId = null },
            onDelete = { actions.delete(edited); editingId = null; openId = null },
        )
        opened != null -> PlaceSheet(
            place = opened,
            statsLine = visitLine(stats[opened.id], currency, masked)?.let { line -> line + stats[opened.id]?.lastEpochDay?.let { ". Last on ${dayText(it)}" }.orEmpty() },
            visits = visits.filter { it.placeId == opened.id },
            onDismiss = { openId = null },
            onSave = actions.save,
            onVisit = { openId = null; went(opened) },
            onRemoveVisit = { actions.removeVisit(opened, it) },
            onEdit = { editingId = opened.id },
        )
        adding -> PlaceEditor(
            start = PlaceEntity(name = "", kind = if (tab == Tab.BUCKET) PlaceKind.THING else PlaceKind.SIGHT, city = inCity.orEmpty(), isBucket = tab == Tab.BUCKET),
            onDismiss = { adding = false },
            onSave = { actions.save(it); adding = false },
        )
    }
    reel?.let { link ->
        ReelSheet(
            link = link,
            known = places,
            onDismiss = { reel = null; waitingFor = ReelWait.link(context) },
            onSave = { actions.saveAll(it); reel = null; waitingFor = null; tab = Tab.TO_GO },
            onForget = { reel = null; waitingFor = null },
        )
    }
    if (picking) PickForMe(shown, onDismiss = { picking = false }, onOpen = { picking = false; openId = it.id })
    if (planningDay) {
        val where = inCity ?: cities.firstOrNull().orEmpty()
        EditorSheet("Plan a day in $where", onDismiss = { planningDay = false }) {
            Text(
                "Sends your ${shown.size.coerceAtMost(25)} saved places there to an AI, which picks what fits in a day and puts it in order. Only their names and details go, not your spending.",
                style = MaterialTheme.typography.bodyMedium,
            )
            AskAi(prompt = { PlaceAi.dayPrompt(where, shown) }, toast = "Your places are in the prompt. Send it to get the day")
        }
    }
    justWent?.let { place ->
        AlertDialog(
            onDismissRequest = { justWent = null },
            title = { Text(if (place.kind == PlaceKind.THING) "Did ${place.name}. How was it?" else "How was ${place.name}?") },
            text = {
                Column(horizontalAlignment = Alignment.Start) {
                    if (!place.isFavourite) {
                        TextButton(onClick = {
                            actions.save(place.with(place.about.copy(planDay = null)).copy(isDone = true, isFavourite = true))
                            justWent = null
                        }) { Text("Loved it, add to favourites") }
                    }
                    TextButton(onClick = {
                        actions.logSpend(place)
                        justWent = null
                    }) { Text("Add what I spent") }
                }
            },
            confirmButton = { TextButton(onClick = { justWent = null }) { Text("Done") } },
        )
    }
}

/** Two to a row, so a list of places reads like a shelf of postcards. */
private fun LazyListScope.tiles(places: List<PlaceEntity>, stats: Map<Long, PlaceStats>, currency: String, masked: Boolean, onOpen: (PlaceEntity) -> Unit) {
    items(places.chunked(2), key = { it.first().id }) { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(IntrinsicSize.Max)) {
            pair.forEach { p -> PlaceTile(p, visitLine(stats[p.id], currency, masked), Modifier.weight(1f).fillMaxHeight()) { onOpen(p) } }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** "6 visits, about ₹380 each". */
internal fun visitLine(stats: PlaceStats?, currency: String, masked: Boolean): String? {
    if (stats == null || stats.visits == 0) return null
    val times = if (stats.visits == 1) "1 visit" else "${stats.visits} visits"
    val cost = stats.perVisitMinor.takeIf { it > 0L }?.let { MoneyFormat.format(it, currency, masked = masked) }
    return when {
        cost == null -> times
        stats.visits == 1 -> "$times, $cost"
        else -> "$times, about $cost each"
    }
}

/** Adds a place, or changes one. [header] goes above the fields, for picking where something shared is saved. */
@Composable
internal fun PlaceEditor(
    start: PlaceEntity,
    onDismiss: () -> Unit,
    onSave: (PlaceEntity) -> Unit,
    onDelete: (() -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
) {
    var place by remember(start.id) { mutableStateOf(start) }
    var more by remember(start.id) { mutableStateOf(start.about.any()) }
    var note by remember { mutableStateOf<String?>(null) }
    val about = place.about
    fun facts(change: PlaceFacts) { place = place.with(change) }
    val isThing = place.kind == PlaceKind.THING

    EditorSheet(
        title = if (start.id == 0L) "Save a place" else "Edit place",
        onDismiss = onDismiss,
        canSave = place.name.isNotBlank(),
        onSave = { onSave(place.copy(name = place.name.trim(), city = place.city.trim(), note = place.note.trim(), recommendedBy = place.recommendedBy.trim())) },
        deleteLabel = "Archive", deleteTitle = "Move to the archive?", deleteIcon = androidx.compose.material.icons.Icons.Rounded.Archive, deleteDestructive = false,
        deleteNote = "You can bring it back, or delete it for good, from the archive at the end of Places.",
        onDelete = onDelete,
    ) {
        header?.invoke()
        Field(
            place.name, { place = place.copy(name = it.take(120)) }, "Name", capitals = KeyboardCapitalization.Words,
            placeholder = if (isThing) "See the northern lights" else "Third Wave Coffee",
        )
        Field(place.city, { place = place.copy(city = it.take(60)) }, "City", capitals = KeyboardCapitalization.Words, hint = "Shows up in trips to this city")
        Choices(PlaceKind.entries, place.kind, { it.label }) { place = place.copy(kind = it) }
        if (place.name.isNotBlank() && !isThing) {
            FieldLabel(if (about.any()) "Ask an AI again for fresh details" else "Get the address, cost, hours and what to try from an AI")
            AskAi(prompt = { PlaceAi.namePrompt(place.name, place.city) }, note = note) { answer ->
                val got = PlaceAi.fill(place, answer)
                if (got == null) note = "Couldn't find this place in what you copied. Copy the AI's whole answer and try again"
                else { place = got; more = true; note = null }
            }
        }
        Field(place.note, { place = place.copy(note = it) }, "Note", singleLine = false)
        Field(place.recommendedBy, { place = place.copy(recommendedBy = it) }, "Who told you about it", capitals = KeyboardCapitalization.Words)
        if (more) {
            Field(about.area, { facts(about.copy(area = it)) }, "Area", capitals = KeyboardCapitalization.Words)
            Field(about.cost, { facts(about.copy(cost = it)) }, "Cost", placeholder = "₹800 for two")
            Field(about.mustTry, { facts(about.copy(mustTry = it)) }, "Must try", singleLine = false)
            Field(about.bestTime, { facts(about.copy(bestTime = it)) }, "Best time")
            Field(about.hours, { facts(about.copy(hours = it)) }, "Hours")
            Field(about.address, { facts(about.copy(address = it)) }, "Address", singleLine = false)
            Field(about.tip, { facts(about.copy(tip = it)) }, "Tip", singleLine = false)
        } else {
            SmallButton("Add cost, hours and more", filled = false) { more = true }
        }
        OnOff(if (start.id == 0L) "Add to bucket list" else "On your bucket list", place.isBucket) { place = place.copy(isBucket = it) }
        if (start.id != 0L) {
            OnOff("Favourite", place.isFavourite) { place = place.copy(isFavourite = it) }
            OnOff(if (isThing) "Done" else "Been there", place.isDone) { place = place.copy(isDone = it) }
        }
    }
}

/** On a trip's page: what's saved in that city. */
@Composable
internal fun SavedPlacesCard(places: List<PlaceEntity>, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    if (places.isEmpty()) return
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
            FieldLabel("Saved for here")
            places.sortedBy { it.isDone }.take(5).forEach { place ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(place.kind.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Text(place.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.weight(1f))
                    if (place.isDone) Text("Been", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (places.size > 5) Text("${places.size - 5} more", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal fun openLink(context: Context, url: String) = open(context, Uri.parse(url), "There's no app to open that link")

internal fun openInMaps(context: Context, place: PlaceEntity) {
    val query = listOf(place.name, place.about.area, place.city).filter { it.isNotBlank() }.joinToString(", ")
    open(context, Uri.parse("geo:0,0?q=${Uri.encode(query)}"), "There's no maps app on this phone")
}

private fun open(context: Context, uri: Uri, otherwise: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, otherwise, Toast.LENGTH_SHORT).show()
    }
}
