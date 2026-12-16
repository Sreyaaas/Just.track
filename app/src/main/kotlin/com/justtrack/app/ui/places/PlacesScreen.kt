package com.justtrack.app.ui.places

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
)

@Composable
fun PlacesScreen(
    places: List<PlaceEntity>,
    visits: List<PlaceVisitEntity>,
    transactions: List<TransactionDetailRow>,
    currency: String,
    onBack: () -> Unit,
    actions: PlaceActions,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.TO_GO) }
    var city by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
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
    val shown = if (inCity == null) inTab else inTab.filter { it.city.trim().equals(inCity, ignoreCase = true) }

    fun went(place: PlaceEntity) {
        actions.visit(place)
        justWent = place
    }

    SectionPage("Places", onBack, if (tab == Tab.BUCKET) "Add to bucket list" else "Add place", { adding = true }) {
        item { Choices(Tab.entries, tab, { it.label }) { tab = it } }
        if (cities.size > 1) {
            item { Choices(listOf<String?>(null) + cities, inCity, { it ?: "Everywhere" }) { city = it } }
        }
        if (shown.isEmpty()) {
            item {
                when (tab) {
                    Tab.TO_GO -> EmptyNote(Icons.Rounded.Place, "Nowhere yet", "Share a place to just.track from Google Maps or Instagram, or type its name.")
                    Tab.BEEN -> EmptyNote(Icons.Rounded.Place, "Nothing here yet", "Places you've been, with how often and what it usually costs you.")
                    Tab.LOVED -> EmptyNote(Icons.Rounded.FavoriteBorder, "No favourites yet", "For the ones worth going back to.")
                    Tab.BUCKET -> EmptyNote(Icons.Rounded.Flag, "Your bucket list is empty", "Northern lights, a skydive, that one trek. Nobody's counting.")
                }
            }
        }
        val (done, open) = if (tab == Tab.BUCKET) shown.partition { it.isDone } else emptyList<PlaceEntity>() to shown
        items(open, key = { it.id }) { place ->
            PlaceRow(place, stats[place.id], currency, masked, { openId = place.id }) {
                if (!place.isDone) {
                    SmallButton(if (place.kind == PlaceKind.THING) "Did it" else "I went") { went(place) }
                } else {
                    SmallButton(if (place.kind == PlaceKind.THING) "Did it again" else "Went again") { went(place) }
                }
            }
        }
        if (done.isNotEmpty()) {
            item(key = "done") { GroupTitle("Done · ${done.size} of ${shown.size}") }
            items(done, key = { it.id }) { place -> PlaceRow(place, stats[place.id], currency, masked, { openId = place.id }, null) }
        }
    }

    val opened = places.firstOrNull { it.id == openId }
    when {
        opened != null -> PlaceEditor(
            start = opened,
            onDismiss = { openId = null },
            onSave = { actions.save(it); openId = null },
            onDelete = { actions.delete(opened); openId = null },
            stats = stats[opened.id],
            visits = visits.filter { it.placeId == opened.id },
            currency = currency,
            onVisit = { openId = null; went(opened) },
            onRemoveVisit = { actions.removeVisit(opened, it) },
        )
        adding -> PlaceEditor(
            start = PlaceEntity(name = "", kind = if (tab == Tab.BUCKET) PlaceKind.THING else PlaceKind.SIGHT, city = inCity.orEmpty(), isBucket = tab == Tab.BUCKET),
            onDismiss = { adding = false },
            onSave = { actions.save(it); adding = false },
        )
    }
    justWent?.let { place ->
        AlertDialog(
            onDismissRequest = { justWent = null },
            title = { Text(if (place.kind == PlaceKind.THING) "Did ${place.name}. How was it?" else "How was ${place.name}?") },
            text = {
                Column(horizontalAlignment = Alignment.Start) {
                    if (!place.isFavourite) {
                        TextButton(onClick = {
                            actions.save(place.copy(isDone = true, isFavourite = true))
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

/** "6 visits, about ₹380 each". */
private fun visitLine(stats: PlaceStats?, currency: String, masked: Boolean): String? {
    if (stats == null || stats.visits == 0) return null
    val times = if (stats.visits == 1) "1 visit" else "${stats.visits} visits"
    val cost = stats.perVisitMinor.takeIf { it > 0L }?.let { MoneyFormat.format(it, currency, masked = masked) }
    return when {
        cost == null -> times
        stats.visits == 1 -> "$times, $cost"
        else -> "$times, about $cost each"
    }
}

private fun whatAndWhere(place: PlaceEntity): String = when {
    place.city.isBlank() -> place.kind.label
    place.kind == PlaceKind.THING -> place.city
    else -> "${place.kind.label} in ${place.city}"
}

@Composable
private fun PlaceRow(
    place: PlaceEntity, stats: PlaceStats?, currency: String, masked: Boolean, onOpen: () -> Unit, buttons: (@Composable () -> Unit)?,
) = ItemCard(
    icon = if (place.isFavourite) Icons.Rounded.Favorite else place.kind.icon,
    title = place.name,
    subtitle = listOfNotNull(whatAndWhere(place), visitLine(stats, currency, masked)).joinToString(" · "),
    about = listOfNotNull(place.recommendedBy.ifBlank { null }?.let { "$it said to go" }, place.note.ifBlank { null }).joinToString(". "),
    onOpen = onOpen,
    buttons = buttons,
)

/** Adds a place, or looks at one. [header] goes above the fields, for picking where something shared is saved. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlaceEditor(
    start: PlaceEntity,
    onDismiss: () -> Unit,
    onSave: (PlaceEntity) -> Unit,
    onDelete: (() -> Unit)? = null,
    stats: PlaceStats? = null,
    visits: List<PlaceVisitEntity> = emptyList(),
    currency: String = "INR",
    onVisit: (() -> Unit)? = null,
    onRemoveVisit: (Long) -> Unit = {},
    header: (@Composable () -> Unit)? = null,
) {
    var name by remember { mutableStateOf(start.name) }
    var kind by remember { mutableStateOf(start.kind) }
    var city by remember { mutableStateOf(start.city) }
    var note by remember { mutableStateOf(start.note) }
    var who by remember { mutableStateOf(start.recommendedBy) }
    var bucket by remember { mutableStateOf(start.isBucket) }
    var loved by remember { mutableStateOf(start.isFavourite) }
    var done by remember { mutableStateOf(start.isDone) }
    val context = LocalContext.current
    val masked = LocalPrivacyBlur.current
    val isNew = start.id == 0L
    val fromInstagram = "instagr" in start.url

    EditorSheet(
        title = if (isNew) "Save a place" else start.name,
        onDismiss = onDismiss,
        canSave = name.isNotBlank(),
        onSave = {
            onSave(
                start.copy(
                    name = name.trim(), kind = kind, city = city.trim(), note = note.trim(), recommendedBy = who.trim(),
                    isBucket = bucket, isFavourite = loved, isDone = done,
                ),
            )
        },
        deleteNote = "Expenses you logged there stay in your records.",
        onDelete = onDelete,
    ) {
        header?.invoke()
        if (!isNew) {
            visitLine(stats, currency, masked)?.let { line ->
                val last = stats?.lastEpochDay?.let { ". Last on ${dayText(it)}" }.orEmpty()
                Text(line + last, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onVisit != null) SmallButton(if (start.kind == PlaceKind.THING) "Did it today" else "Went today", onClick = onVisit)
                if (start.kind != PlaceKind.THING || start.city.isNotBlank()) SmallButton("Find in Maps", filled = false) { openInMaps(context, start) }
                if (start.url.isNotBlank()) SmallButton("Open link", filled = false) { openLink(context, start.url) }
            }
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
        Field(
            name, { name = it }, "Name", capitals = KeyboardCapitalization.Words,
            placeholder = if (kind == PlaceKind.THING) "See the northern lights" else "Third Wave Coffee",
            hint = if (isNew && fromInstagram && start.name.isBlank()) "Instagram only shares the link, so this part is yours" else null,
        )
        OnOff(if (isNew) "Add to bucket list" else "On your bucket list", bucket) { bucket = it }
        Choices(PlaceKind.entries, kind, { it.label }) { kind = it }
        Field(city, { city = it }, "City", capitals = KeyboardCapitalization.Words, hint = "Shows up in trips to this city")
        Field(who, { who = it }, "Who told you about it", capitals = KeyboardCapitalization.Words)
        Field(note, { note = it }, "Note", placeholder = "What to order, when to go", singleLine = false)
        if (!isNew) {
            OnOff("Favourite", loved) { loved = it }
            OnOff(if (kind == PlaceKind.THING) "Done" else "Been there", done) { done = it }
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

private fun openInMaps(context: Context, place: PlaceEntity) {
    val query = listOf(place.name, place.city).filter { it.isNotBlank() }.joinToString(", ")
    open(context, Uri.parse("geo:0,0?q=${Uri.encode(query)}"), "There's no maps app on this phone")
}

private fun open(context: Context, uri: Uri, otherwise: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, otherwise, Toast.LENGTH_SHORT).show()
    }
}
