package com.justtrack.app.ui.watchlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.WatchStatus
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.ServiceUse
import com.justtrack.app.domain.Watchlist
import com.justtrack.app.ui.places.openLink
import com.justtrack.app.ui.sections.Choices
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.EmptyNote
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.GroupTitle
import com.justtrack.app.ui.sections.ItemCard
import com.justtrack.app.ui.sections.SectionPage
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors

private val WatchKind.icon: ImageVector
    get() = when (this) {
        WatchKind.MOVIE -> Icons.Rounded.Movie
        WatchKind.SERIES -> Icons.Rounded.LiveTv
        WatchKind.BOOK -> Icons.AutoMirrored.Rounded.MenuBook
        WatchKind.GAME -> Icons.Rounded.SportsEsports
    }

private val WatchStatus.label: String
    get() = when (this) {
        WatchStatus.WAITING -> "Up next"
        WatchStatus.STARTED -> "In progress"
        WatchStatus.FINISHED -> "Finished"
    }

@Composable
fun WatchlistScreen(
    items: List<WatchItemEntity>,
    bills: List<RecurringBillEntity>,
    onBack: () -> Unit,
    onSave: (WatchItemEntity) -> Unit,
    onDelete: (WatchItemEntity) -> Unit,
    onOpenBills: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(WatchStatus.WAITING) }
    var kind by rememberSaveable { mutableStateOf<WatchKind?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var finishing by remember { mutableStateOf<WatchItemEntity?>(null) }
    val services = remember(items, bills) { Watchlist.services(items, bills, today()) }

    val inTab = items.filter { it.status == tab }.let { list ->
        if (tab == WatchStatus.WAITING) list else list.sortedByDescending { it.touchedEpochDay ?: it.finishedEpochDay ?: 0L }
    }
    val kinds = WatchKind.entries.filter { k -> inTab.any { it.kind == k } }
    val onlyKind = kind?.takeIf { it in kinds && kinds.size > 1 }
    val shown = if (onlyKind == null) inTab else inTab.filter { it.kind == onlyKind }

    SectionPage("Watchlist", onBack, "Add title", { adding = true }) {
        item { Choices(WatchStatus.entries, tab, { it.label }) { tab = it } }
        if (kinds.size > 1) {
            item { Choices(listOf<WatchKind?>(null) + kinds, onlyKind, { it?.plural ?: "Everything" }) { kind = it } }
        }
        if (shown.isEmpty()) {
            item {
                when (tab) {
                    WatchStatus.WAITING -> EmptyNote(Icons.Rounded.Movie, "Nothing lined up", "Films, series, books and games people keep telling you about. Share one from Netflix, IMDb or Goodreads, or type its name.")
                    WatchStatus.STARTED -> EmptyNote(Icons.Rounded.LiveTv, "Nothing on the go", "Start something and it remembers the episode you're on.")
                    WatchStatus.FINISHED -> EmptyNote(Icons.Rounded.Star, "Nothing finished yet", "What you've finished, and what you thought of it.")
                }
            }
        }
        items(shown, key = { it.id }) { item ->
            ItemCard(
                icon = item.kind.icon,
                title = item.title,
                subtitle = subtitle(item),
                trailing = if (item.rating > 0) "${item.rating} ★" else null,
                about = listOfNotNull(item.recommendedBy.ifBlank { null }?.let { "$it recommended it" }, item.notes.ifBlank { null }).joinToString(". "),
                onOpen = { openId = item.id },
                buttons = when (item.status) {
                    WatchStatus.WAITING -> ({ SmallButton("Start") { onSave(Watchlist.start(item, today())) } })
                    WatchStatus.STARTED -> ({
                        if (item.kind == WatchKind.SERIES) SmallButton("+1 episode") { onSave(Watchlist.nextEpisode(item, today())) }
                        SmallButton("Finished", filled = item.kind != WatchKind.SERIES) { finishing = item }
                    })
                    WatchStatus.FINISHED -> null
                },
            )
        }
        if (services.isNotEmpty()) {
            item(key = "services") { ServicesCard(services, onOpenBills) }
        }
    }

    val opened = items.firstOrNull { it.id == openId }
    when {
        opened != null -> WatchEditor(
            start = opened,
            services = bills.map { it.name },
            onDismiss = { openId = null },
            onSave = { onSave(it); openId = null },
            onDelete = { onDelete(opened); openId = null },
        )
        adding -> WatchEditor(
            start = WatchItemEntity(title = "", kind = onlyKind ?: WatchKind.MOVIE, status = tab),
            services = bills.map { it.name },
            onDismiss = { adding = false },
            onSave = { onSave(it); adding = false },
        )
    }
    finishing?.let { item ->
        var rating by remember { mutableIntStateOf(item.rating) }
        AlertDialog(
            onDismissRequest = { finishing = null },
            title = { Text("How was ${item.title}?") },
            text = { Stars(rating) { rating = it } },
            confirmButton = {
                TextButton(onClick = {
                    onSave(Watchlist.finish(item, rating, today()))
                    finishing = null
                }) { Text(if (rating == 0) "Skip rating" else "Done") }
            },
            dismissButton = { TextButton(onClick = { finishing = null }) { Text("Cancel") } },
        )
    }
}

private val WatchKind.plural: String
    get() = when (this) {
        WatchKind.MOVIE -> "Movies"
        WatchKind.SERIES -> "Series"
        WatchKind.BOOK -> "Books"
        WatchKind.GAME -> "Games"
    }

private fun subtitle(item: WatchItemEntity): String = listOfNotNull(
    if (item.status == WatchStatus.STARTED) Watchlist.progress(item) else item.kind.label,
    item.whereTo.ifBlank { null },
    item.finishedEpochDay?.takeIf { item.status == WatchStatus.FINISHED }?.let(::dayText),
).joinToString(" · ")

/** 1 to 5; tapping the same star again clears it. */
@Composable
private fun Stars(rating: Int, onRate: (Int) -> Unit) {
    Row {
        (1..5).forEach { star ->
            IconButton(onClick = { onRate(if (star == rating) 0 else star) }) {
                Icon(
                    if (star <= rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = if (star == 1) "1 star" else "$star stars",
                    tint = if (star <= rating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** What each subscription costs per title finished. */
@Composable
private fun ServicesCard(services: List<ServiceUse>, onOpenBills: () -> Unit) {
    val masked = LocalPrivacyBlur.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GroupTitle("Worth what you pay?")
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            onClick = onOpenBills,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                services.forEach { service ->
                    fun money(minor: Long) = MoneyFormat.format(minor, service.currency, masked = masked)
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text(service.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                            Text(
                                when {
                                    service.isIdle -> service.lastUsedEpochDay?.let { "Nothing on it since ${dayText(it)}" } ?: "Nothing on it in two months"
                                    service.finished == 0 -> "Nothing finished lately"
                                    service.finished == 1 -> "1 title in three months"
                                    else -> "${service.finished} titles in three months"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (service.isIdle) LocalTrackerColors.current.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            service.perTitleMinor?.let { "${money(it)} each" } ?: "${money(service.monthlyMinor)} a month",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }
        }
    }
}

/** Adds a title, or changes one. [header] goes above the fields, for picking where something shared is saved. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WatchEditor(
    start: WatchItemEntity,
    services: List<String>,
    onDismiss: () -> Unit,
    onSave: (WatchItemEntity) -> Unit,
    onDelete: (() -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
) {
    var title by remember { mutableStateOf(start.title) }
    var kind by remember { mutableStateOf(start.kind) }
    var status by remember { mutableStateOf(start.status) }
    var season by remember { mutableStateOf(start.season.toString()) }
    var episode by remember { mutableStateOf(if (start.episode == 0) "" else start.episode.toString()) }
    var rating by remember { mutableIntStateOf(start.rating) }
    var where by remember { mutableStateOf(start.whereTo) }
    var who by remember { mutableStateOf(start.recommendedBy) }
    var notes by remember { mutableStateOf(start.notes) }
    val context = LocalContext.current
    val offered = remember(services) { (services.filter(Watchlist::isStreaming) + start.whereTo).map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() } }

    EditorSheet(
        title = if (start.id == 0L) "Add to watchlist" else "Edit",
        onDismiss = onDismiss,
        canSave = title.isNotBlank(),
        onSave = {
            val edited = start.copy(
                title = title.trim(), kind = kind, whereTo = where.trim(), recommendedBy = who.trim(), notes = notes.trim(), rating = rating,
                season = season.trim().toIntOrNull()?.coerceIn(1, 999) ?: 1,
                episode = if (kind == WatchKind.SERIES) episode.trim().toIntOrNull()?.coerceIn(0, 99_999) ?: 0 else 0,
            )
                .let { if (start.id != 0L && (it.season != start.season || it.episode != start.episode)) it.copy(touchedEpochDay = today()) else it }
            onSave(Watchlist.moved(edited, from = if (start.id == 0L) WatchStatus.WAITING else start.status, to = status, today = today()))
        },
        onDelete = onDelete,
    ) {
        header?.invoke()
        Field(title, { title = it }, "Title", capitals = KeyboardCapitalization.Words, placeholder = "Past Lives")
        Choices(WatchKind.entries, kind, { it.label }) { kind = it }
        Choices(WatchStatus.entries, status, { it.label }) { status = it }
        if (kind == WatchKind.SERIES && status == WatchStatus.STARTED) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(season, { season = it }, "Season", number = true, modifier = Modifier.weight(1f))
                Field(episode, { episode = it }, "Last episode seen", number = true, modifier = Modifier.weight(1f))
            }
        }
        if (status == WatchStatus.FINISHED) {
            Column {
                FieldLabel("Your rating")
                Stars(rating) { rating = it }
            }
        }
        Field(where, { where = it }, if (kind == WatchKind.BOOK || kind == WatchKind.GAME) "Where you have it" else "Where to watch", capitals = KeyboardCapitalization.Words, placeholder = if (kind == WatchKind.BOOK) "Kindle" else if (kind == WatchKind.GAME) "Steam" else "Netflix")
        if (offered.isNotEmpty()) {
            Choices(offered, offered.firstOrNull { it.equals(where.trim(), ignoreCase = true) }, { it }) { where = it }
        }
        Field(who, { who = it }, "Who recommended it", capitals = KeyboardCapitalization.Words)
        Field(notes, { notes = it }, "Note", singleLine = false)
        if (start.url.isNotBlank()) {
            FlowRow { SmallButton("Open link", filled = false) { openLink(context, start.url) } }
        }
    }
}
