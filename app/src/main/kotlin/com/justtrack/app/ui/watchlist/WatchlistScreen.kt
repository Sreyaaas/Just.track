package com.justtrack.app.ui.watchlist

import androidx.compose.foundation.layout.Arrangement
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Brush
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.justtrack.app.ui.components.BrandLogoImage
import com.justtrack.app.ui.components.brandLogoFor
import com.justtrack.app.ui.sections.DayField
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

/** The word for doing it: you read a book and play a game, you don't watch them. */
internal val WatchKind.doing: String
    get() = when (this) { WatchKind.BOOK -> "reading"; WatchKind.GAME -> "playing"; else -> "watching" }

/** And for having done it. */
internal val WatchKind.done: String
    get() = when (this) { WatchKind.BOOK -> "Read"; WatchKind.GAME -> "Played"; else -> "Watched" }

private val WatchStatus.label: String
    get() = when (this) {
        WatchStatus.WAITING -> "Up next"
        WatchStatus.STARTED -> "In progress"
        WatchStatus.FINISHED -> "Finished"
    }

private enum class Order(val label: String) { NEWEST("Newest"), BY_FRIEND("By friend"), OLDEST("Oldest first") }

/** Who to filter by: everything, one kind, or one service. */
private data class Filter(val kind: WatchKind? = null, val service: String? = null)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatchlistScreen(
    items: List<WatchItemEntity>,
    bills: List<RecurringBillEntity>,
    onBack: () -> Unit,
    onSave: (WatchItemEntity) -> Unit,
    onDelete: (WatchItemEntity) -> Unit,
    onOpenBills: () -> Unit,
    outings: Map<Long, List<com.justtrack.app.data.local.TransactionDetailRow>> = emptyMap(),
    friendNames: List<String> = emptyList(),
    accounts: List<com.justtrack.app.data.local.AccountEntity> = emptyList(),
    onRecordOuting: ((WatchItemEntity, OutingDraft) -> Unit)? = null,
) {
    var tab by rememberSaveable { mutableStateOf(WatchStatus.WAITING) }
    var filterKind by rememberSaveable { mutableStateOf<WatchKind?>(null) }
    var filterService by rememberSaveable { mutableStateOf<String?>(null) }
    var order by rememberSaveable { mutableStateOf(Order.NEWEST) }
    var query by rememberSaveable { mutableStateOf("") }
    var adding by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var friendOpen by rememberSaveable { mutableStateOf<String?>(null) }
    var partyFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var finishing by remember { mutableStateOf<WatchItemEntity?>(null) }
    var pickSeed by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val services = remember(items, bills) { Watchlist.services(items, bills, today()) }
    val friends = remember(items) { WatchFriends.names(items) }

    // Deleting keeps a copy for a few seconds, so a slip of the finger costs nothing.
    fun delete(item: WatchItemEntity) {
        onDelete(item)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar("${item.title} removed", actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onSave(item) else Posters.delete(context, Posters.key(item))
        }
    }

    val kindsAll = WatchKind.entries.filter { k -> items.any { it.kind == k } }
    val kindNow = filterKind?.takeIf { it in kindsAll }
    val ofKind = items.filter { kindNow == null || it.kind == kindNow }
    val inTab = ofKind.filter { it.status == tab }
    val serviceNames = inTab.mapNotNull { it.whereTo.trim().ifBlank { null } }.distinctBy { it.lowercase() }
    val serviceNow = filterService?.takeIf { f -> serviceNames.any { it.equals(f, ignoreCase = true) } }
    val needle = query.trim().lowercase()
    val shown = inTab
        .filter { serviceNow == null || it.whereTo.trim().equals(serviceNow, ignoreCase = true) }
        .filter { needle.isEmpty() || listOf(it.title, it.recommendedBy, it.whereTo, it.notes).any { f -> f.lowercase().contains(needle) } }
        .let { list ->
            when {
                tab != WatchStatus.WAITING -> list.sortedByDescending { it.touchedEpochDay ?: it.finishedEpochDay ?: 0L }
                order == Order.OLDEST -> list.sortedBy { it.createdAtMillis }
                else -> list.sortedByDescending { it.createdAtMillis }
            }
        }
    val watching = ofKind.filter { it.status == WatchStatus.STARTED }.sortedByDescending { it.touchedEpochDay ?: 0L }
    val upNext = ofKind.filter { it.status == WatchStatus.WAITING }
    // The same pick stays until you ask for another, and moves on once it's started.
    val pick = upNext.takeIf { it.isNotEmpty() }?.let { list -> list.sortedBy { it.id }[((pickSeed % list.size) + list.size) % list.size] }

    fun buttons(item: WatchItemEntity): (@Composable () -> Unit)? = when (item.status) {
        WatchStatus.WAITING -> ({ SmallButton("Start") { onSave(Watchlist.start(item, today())) } })
        WatchStatus.STARTED -> ({
            if (item.kind == WatchKind.SERIES) SmallButton("+1 episode") { onSave(Watchlist.nextEpisode(item, today())) }
            if (item.kind == WatchKind.BOOK || item.kind == WatchKind.GAME) SmallButton(Watchlist.stepLabel(item)) { onSave(Watchlist.step(item, today())) }
            SmallButton("Finished", filled = item.kind != WatchKind.SERIES) { finishing = item }
        })
        WatchStatus.FINISHED -> ({ SmallButton("Recommend") { recommend(context, item) } })
    }

    SectionPage("Watchlist", onBack, "Add title", { adding = true }, snackbar = snackbar) {
        if (kindsAll.size > 1) {
            item(key = "kinds") {
                KindSwitcher(
                    kinds = kindsAll,
                    counts = kindsAll.associateWith { k -> items.count { it.kind == k && it.status != WatchStatus.FINISHED } },
                    selected = kindNow,
                    onPick = { filterKind = it; filterService = null },
                )
            }
        }
        item(key = "tabs") {
            StatusTabs(
                counts = WatchStatus.entries.associateWith { s -> ofKind.count { it.status == s } },
                selected = tab,
                onPick = { tab = it; filterService = null },
            )
        }
        if (tab == WatchStatus.WAITING && pick != null && needle.isEmpty() && upNext.size > 1) {
            item(key = "pick") {
                PickCard(
                    item = pick,
                    onOpen = { openId = pick.id },
                    onStart = { onSave(Watchlist.start(pick, today())) },
                    onShuffle = { pickSeed += 1 + (0 until upNext.size - 1).random() },
                )
            }
        }
        if (tab == WatchStatus.WAITING && watching.isNotEmpty()) {
            item(key = "watching") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val kinds = watching.map { it.kind }.toSet()
                    GroupTitle(kinds.singleOrNull()?.let { "Continue ${it.doing}" } ?: "Pick up where you left off")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(watching, key = { it.id }) { item ->
                            ContinueCard(
                                item = item,
                                onOpen = { openId = item.id },
                                onNext = { onSave(Watchlist.step(item, today())) },
                                onFinish = { finishing = item },
                            )
                        }
                    }
                }
            }
        }
        if (inTab.size > 5) {
            item(key = "search") {
                Field(query, { query = it.take(60) }, "Search titles, friends, services", leading = { Icon(Icons.Rounded.Search, contentDescription = null) })
            }
        }
        if (serviceNames.size > 1) {
            item(key = "filters") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    FilterChip(selected = serviceNow == null, onClick = { filterService = null }, label = { Text("All services") })
                    serviceNames.forEach { name ->
                        val on = serviceNow.equals(name, ignoreCase = true)
                        FilterChip(
                            selected = on,
                            onClick = { filterService = if (on) null else name },
                            label = { Text(name) },
                            leadingIcon = brandLogoFor(name)?.let { logo -> { BrandLogoImage(logo, 18.dp) } },
                        )
                    }
                }
            }
        }
        if (tab == WatchStatus.WAITING && inTab.size > 1) {
            item(key = "order") { Choices(Order.entries, order, { it.label }) { order = it } }
        }
        if (shown.isEmpty()) {
            item(key = "empty") {
                when {
                    needle.isNotEmpty() || serviceNow != null -> EmptyNote(Icons.Rounded.Search, "Nothing matches", "Try a friend's name, another service, or clear the search.")
                    tab == WatchStatus.WAITING -> EmptyNote(kindNow?.icon ?: Icons.Rounded.Movie, "Nothing lined up", "When a friend tells you about a film or a show, add it with their name so you remember who said it. Share one from Netflix, Hotstar, IMDb or Google, or type its name.")
                    tab == WatchStatus.STARTED -> EmptyNote(kindNow?.icon ?: Icons.Rounded.LiveTv, "Nothing on the go", when (kindNow) { WatchKind.BOOK -> "Start a book and it stays here till you finish it."; WatchKind.GAME -> "Start a game and it stays here till you finish it."; else -> "Start something and it remembers the episode you're on." })
                    else -> EmptyNote(Icons.Rounded.Star, "Nothing finished yet", "What you've finished, and what you thought of it.")
                }
            }
        }

        // Movies as posters two to a row, series as wide cards with the episode up front, the rest as plain cards.
        fun section(list: List<WatchItemEntity>, keyPrefix: String, showFriend: Boolean) {
            val movies = list.filter { it.kind == WatchKind.MOVIE }
            val series = list.filter { it.kind == WatchKind.SERIES }
            val rest = list.filter { it.kind != WatchKind.MOVIE && it.kind != WatchKind.SERIES }
            val headed = listOf(movies, series, rest).count { it.isNotEmpty() } > 1
            if (movies.isNotEmpty()) {
                if (headed) item(key = "$keyPrefix-h-movies") { KindHeader(WatchKind.MOVIE, movies.size) }
                movies.chunked(2).forEachIndexed { row, pair ->
                    item(key = "$keyPrefix-m-${pair.first().id}") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            pair.forEach { item ->
                                PosterCard(item, showFriend, Modifier.weight(1f), onOpen = { openId = item.id }, onStart = { onSave(Watchlist.start(item, today())) }, onFinish = { finishing = item })
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            if (series.isNotEmpty()) {
                if (headed) item(key = "$keyPrefix-h-series") { KindHeader(WatchKind.SERIES, series.size) }
                items(series, key = { "$keyPrefix-s-${it.id}" }) { item ->
                    SeriesCard(
                        item, showFriend,
                        onOpen = { openId = item.id },
                        onLink = { openLink(context, item.url) },
                        onStart = { onSave(Watchlist.start(item, today())) },
                        onNext = { onSave(Watchlist.nextEpisode(item, today())) },
                        onFinish = { finishing = item },
                    )
                }
            }
            if (rest.isNotEmpty()) {
                if (headed) item(key = "$keyPrefix-h-rest") { GroupTitle("Books and games") }
                items(rest, key = { "$keyPrefix-r-${it.id}" }) { item ->
                    WatchCard(item, showFriend, onOpen = { openId = item.id }, onLink = { openLink(context, item.url) }, buttons = buttons(item))
                }
            }
        }

        if (tab == WatchStatus.WAITING && order == Order.BY_FRIEND) {
            shown.groupBy { it.recommendedBy.trim().lowercase() }
                .toList()
                .sortedWith(compareBy<Pair<String, List<WatchItemEntity>>> { it.first.isEmpty() }.thenByDescending { it.second.size })
                .forEach { (key, group) ->
                    item(key = "friend-$key") { FriendHeader(group.first().recommendedBy.trim(), group.size) }
                    section(group, "f-$key", showFriend = false)
                }
        } else {
            section(shown, "all", showFriend = true)
        }
        val taste = WatchFriends.taste(items)
        if (taste.isNotEmpty() && tab != WatchStatus.STARTED && needle.isEmpty()) {
            item(key = "taste") { TasteCard(taste) { friendOpen = it } }
        }
        if (services.isNotEmpty()) {
            item(key = "services") { ServicesCard(services, onOpenBills) }
        }
    }

    val opened = items.firstOrNull { it.id == openId }
    val editing = items.firstOrNull { it.id == editId }
    if (opened != null && editing == null) {
        WatchDetail(
            item = opened,
            onDismiss = { openId = null },
            onEdit = { editId = opened.id },
            onDelete = { delete(opened); openId = null },
            onSave = onSave,
            onFinish = { finishing = opened },
            outings = outings[Posters.key(opened)].orEmpty(),
            onWatchedWith = onRecordOuting?.takeIf { opened.kind == WatchKind.MOVIE || opened.kind == WatchKind.SERIES }?.let { { partyFor = opened.id } },
        )
    }
    val party = items.firstOrNull { it.id == partyFor }
    if (party != null && onRecordOuting != null) {
        val theatres = remember(outings) {
            outings.values.flatten().mapNotNull { row ->
                row.description.removePrefix("🎬 ").split(" · ").getOrNull(1)?.substringBefore(" via ")?.trim()?.takeIf { it.isNotEmpty() && !it.endsWith("seats") }
            }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
        }
        WatchPartySheet(
            item = party,
            friends = friendNames,
            accounts = accounts,
            pastTheatres = theatres,
            onDismiss = { partyFor = null },
            onSave = { draft -> onRecordOuting(party, draft); partyFor = null },
        )
    }
    when {
        editing != null -> WatchEditor(
            start = editing,
            services = bills.map { it.name },
            friends = friends,
            others = items,
            onDismiss = { editId = null },
            onSave = { onSave(it); editId = null },
            onDelete = { delete(editing); editId = null; openId = null },
            onOpenOther = { editId = null; openId = it.id },
        )
        adding -> WatchEditor(
            start = WatchItemEntity(title = "", kind = kindNow ?: WatchKind.MOVIE, status = tab),
            services = bills.map { it.name },
            friends = friends,
            others = items,
            onDismiss = { adding = false },
            onSave = { onSave(it); adding = false },
            onOpenOther = { adding = false; openId = it.id },
        )
    }
    friendOpen?.let { name ->
        FriendSheet(
            name = name,
            items = items,
            onDismiss = { friendOpen = null },
            onOpenTitle = { friendOpen = null; openId = it.id },
        )
    }
    RecommendHost()
    finishing?.let { item ->
        var rating by remember { mutableIntStateOf(item.rating) }
        AlertDialog(
            onDismissRequest = { finishing = null },
            title = { Text("How was ${item.title}?") },
            text = {
                Column {
                    Stars(rating) { rating = it }
                    if (item.recommendedBy.isNotBlank()) {
                        Text("This counts towards ${item.recommendedBy.trim()}'s taste.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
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

/** Two colours from the title, so every poster looks its own and the same title always looks the same. */
private val posterPalettes = listOf(
    0xFF3A1C71 to 0xFFD76D77, 0xFF0F2027 to 0xFF2C5364, 0xFF42275A to 0xFF734B6D, 0xFF141E30 to 0xFF243B55,
    0xFF603813 to 0xFFB29F94, 0xFF16222A to 0xFF3A6073, 0xFF4B134F to 0xFFC94B4B, 0xFF1D4350 to 0xFFA43931,
    0xFF0B486B to 0xFFF56217, 0xFF232526 to 0xFF414345, 0xFF2B5876 to 0xFF4E4376, 0xFF134E5E to 0xFF71B280,
)

internal fun posterBrush(title: String): Brush {
    val (a, b) = posterPalettes[(title.trim().lowercase().hashCode() and 0x7FFFFFFF) % posterPalettes.size]
    return Brush.linearGradient(listOf(Color(a), Color(b)))
}

@Composable
private fun KindSwitcher(kinds: List<WatchKind>, counts: Map<WatchKind, Int>, selected: WatchKind?, onPick: (WatchKind?) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        FilterChip(selected = selected == null, onClick = { onPick(null) }, label = { Text("Everything") })
        kinds.forEach { k ->
            FilterChip(
                selected = selected == k,
                onClick = { onPick(if (selected == k) null else k) },
                label = { Text(counts[k]?.takeIf { it > 0 }?.let { "${k.plural} · $it" } ?: k.plural) },
                leadingIcon = { Icon(k.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
        }
    }
}

@Composable
private fun KindHeader(kind: WatchKind, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Icon(kind.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(kind.plural, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
        Text("$count", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Something from Up next, picked for you. */
@Composable
private fun PickCard(item: WatchItemEntity, onOpen: () -> Unit, onStart: () -> Unit, onShuffle: () -> Unit) {
    Surface(onClick = onOpen, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.background(posterBrush(item.title))) {
            rememberPoster(item)?.let { poster ->
                Image(poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.8f), Color.Black.copy(alpha = 0.35f)))))
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(item.kind.icon, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("TONIGHT'S PICK", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp), color = Color.White.copy(alpha = 0.85f), modifier = Modifier.weight(1f))
                    brandLogoFor(item.whereTo, item.url)?.let { BrandLogoImage(it, 28.dp) }
                }
                Text(item.title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(
                        item.kind.label,
                        item.whereTo.trim().ifBlank { null },
                        item.recommendedBy.trim().ifBlank { null }?.let { "from $it, ${agoText(item.createdAtMillis)}" },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onStart, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start")
                    }
                    OutlinedButton(onClick = onShuffle, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White), border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f))) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Another")
                    }
                }
            }
        }
    }
}

/** A film as a poster: the title on its colours, the service in the corner, who said it underneath. */
@Composable
private fun PosterCard(item: WatchItemEntity, showFriend: Boolean, modifier: Modifier, onOpen: () -> Unit, onStart: () -> Unit, onFinish: () -> Unit) {
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.78f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(posterBrush(item.title)),
            ) {
                val poster = rememberPoster(item)
                if (poster != null) {
                    Image(poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                } else {
                    Icon(
                        Icons.Rounded.Movie, contentDescription = null, tint = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.size(96.dp).align(Alignment.Center),
                    )
                }
                brandLogoFor(item.whereTo, item.url)?.let { BrandLogoImage(it, 28.dp, Modifier.align(Alignment.TopEnd).padding(10.dp)) }
                if (item.status == WatchStatus.FINISHED && item.rating > 0) {
                    Text(
                        "${item.rating} ★",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.Black,
                        modifier = Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFF5B400)).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 20.sp),
                    color = Color.White,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))))
                        .padding(12.dp),
                )
            }
            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val who = item.recommendedBy.trim()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (who.isNotEmpty() && showFriend) {
                        FriendAvatar(who, 20.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        when {
                            item.status == WatchStatus.FINISHED -> item.finishedEpochDay?.let { "${item.kind.done} ${dayText(it)}" } ?: item.kind.done
                            who.isNotEmpty() && showFriend -> "$who · ${agoText(item.createdAtMillis)}"
                            else -> "Added ${agoText(item.createdAtMillis)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                when (item.status) {
                    WatchStatus.WAITING -> FilledTonalButton(onClick = onStart, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 4.dp)) { Text("Start") }
                    WatchStatus.STARTED -> FilledTonalButton(onClick = onFinish, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 4.dp)) { Text("Finished") }
                    WatchStatus.FINISHED -> {
                        val ctx = LocalContext.current
                        FilledTonalButton(onClick = { recommend(ctx, item) }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 4.dp)) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Recommend")
                        }
                    }
                }
            }
        }
    }
}

/** A series: what episode you're on comes first. */
@Composable
private fun SeriesCard(
    item: WatchItemEntity, showFriend: Boolean,
    onOpen: () -> Unit, onLink: () -> Unit, onStart: () -> Unit, onNext: () -> Unit, onFinish: () -> Unit,
) {
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            // A poster-shaped tile: the picked poster when there is one, the title's colours otherwise,
            // with the episode you're on as a badge so it never hides the picture.
            val poster = rememberPoster(item, maxSide = 500)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.width(100.dp).heightIn(min = 143.dp).fillMaxHeight().background(posterBrush(item.title)),
            ) {
                if (poster != null) {
                    Image(poster, contentDescription = "Poster", contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                    Text(
                        Watchlist.progress(item),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.65f)).padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("S${item.season}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White.copy(alpha = 0.85f))
                        Text(
                            if (item.episode > 0) "E${item.episode}" else "—",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black), color = Color.White,
                        )
                        if (Watchlist.lengthOf(item) > 0) Text("of ${Watchlist.lengthOf(item)}", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                    }
                }
                brandLogoFor(item.whereTo, item.url)?.let { BrandLogoImage(it, 22.dp, Modifier.align(Alignment.TopStart).padding(6.dp)) }
            }
            Column(Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (item.url.isNotBlank()) {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open link",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp).clip(CircleShape).clickable(onClick = onLink),
                        )
                    }
                }
                Text(
                    listOfNotNull(
                        item.creator.trim().ifBlank { null }?.takeIf { item.kind == WatchKind.BOOK || item.kind == WatchKind.GAME },
                        Watchlist.bookOrGameProgress(item)?.takeIf { item.status == WatchStatus.STARTED },
                        item.whereTo.trim().ifBlank { null },
                        when (item.status) {
                            WatchStatus.STARTED -> item.touchedEpochDay?.let { "last ${if (item.kind == WatchKind.BOOK) "read" else if (item.kind == WatchKind.GAME) "played" else "watched"} ${dayText(it)}" }
                            WatchStatus.FINISHED -> item.finishedEpochDay?.let { "finished ${dayText(it)}" }
                            WatchStatus.WAITING -> null
                        },
                    ).joinToString(" · ").ifEmpty { item.kind.label },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val who = item.recommendedBy.trim()
                if (who.isNotEmpty() && showFriend) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FriendAvatar(who, 20.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("$who · ${agoText(item.createdAtMillis)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else if (item.status == WatchStatus.WAITING) {
                    Text("Added ${agoText(item.createdAtMillis)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (item.status == WatchStatus.FINISHED && item.rating > 0) {
                    Text("★".repeat(item.rating) + "☆".repeat(5 - item.rating), color = Color(0xFFF5B400), style = MaterialTheme.typography.bodyMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (item.status) {
                        WatchStatus.WAITING -> SmallButton("Start ${item.kind.doing}", onClick = onStart)
                        WatchStatus.STARTED -> {
                            if (item.kind == WatchKind.SERIES) SmallButton("+1 episode", onClick = onNext)
                            SmallButton("Finished", filled = item.kind != WatchKind.SERIES, onClick = onFinish)
                        }
                        WatchStatus.FINISHED -> {
                            val ctx = LocalContext.current
                            SmallButton("Recommend") { recommend(ctx, item) }
                        }
                    }
                }
            }
        }
    }
}

/** Friends who recommend things, and how their picks went. */
internal object WatchFriends {
    data class Taste(val name: String, val picks: Int, val finished: Int, val averageRating: Double?)

    fun names(items: List<WatchItemEntity>): List<String> = items
        .mapNotNull { it.recommendedBy.trim().ifBlank { null } }
        .groupBy { it.lowercase() }
        .values.sortedByDescending { it.size }
        .map { it.first() }

    fun taste(items: List<WatchItemEntity>): List<Taste> = items
        .filter { it.recommendedBy.isNotBlank() }
        .groupBy { it.recommendedBy.trim().lowercase() }
        .values.map { picks ->
            val rated = picks.filter { it.status == WatchStatus.FINISHED && it.rating > 0 }
            Taste(
                name = picks.first().recommendedBy.trim(),
                picks = picks.size,
                finished = picks.count { it.status == WatchStatus.FINISHED },
                averageRating = rated.takeIf { it.isNotEmpty() }?.map { it.rating }?.average(),
            )
        }
        .sortedWith(compareByDescending<Taste> { it.averageRating ?: -1.0 }.thenByDescending { it.picks })
}

/** "today", "yesterday", "5 days ago", "3 weeks ago", "4 months ago". */
internal fun agoText(millis: Long): String {
    val day = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
    val days = today() - day
    return when {
        days <= 0L -> "today"
        days == 1L -> "yesterday"
        days < 7L -> "$days days ago"
        days < 14L -> "a week ago"
        days < 31L -> "${days / 7} weeks ago"
        days < 60L -> "a month ago"
        days < 365L -> "${days / 30} months ago"
        days < 730L -> "a year ago"
        else -> "${days / 365} years ago"
    }
}

private fun epochDayOf(millis: Long): Long =
    java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()

private val avatarColors = listOf(0xFF6750A4, 0xFF1F8A5B, 0xFFB3261E, 0xFF0B57D0, 0xFFE8710A, 0xFF8E24AA, 0xFF00897B, 0xFFC2185B)

@Composable
private fun FriendAvatar(name: String, size: androidx.compose.ui.unit.Dp) {
    val color = Color(avatarColors[(name.trim().lowercase().hashCode() and 0x7FFFFFFF) % avatarColors.size])
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size).clip(CircleShape).background(color)) {
        Text(
            name.trim().split(" ").filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" },
            color = Color.White,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp),
        )
    }
}

/** The service's logo, or the kind's icon when it isn't one we know. */
@Composable
private fun TitleBadge(item: WatchItemEntity, size: androidx.compose.ui.unit.Dp) {
    val logo = brandLogoFor(item.whereTo, item.url)
    if (logo != null) {
        BrandLogoImage(logo, size)
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(MaterialTheme.colorScheme.secondaryContainer),
        ) {
            Icon(item.kind.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(size * 0.5f))
        }
    }
}

@Composable
private fun StatusTabs(counts: Map<WatchStatus, Int>, selected: WatchStatus, onPick: (WatchStatus) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        WatchStatus.entries.forEach { status ->
            val on = status == selected
            Surface(
                onClick = { onPick(status) },
                shape = RoundedCornerShape(16.dp),
                color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.weight(1f),
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text(
                        "${counts[status] ?: 0}",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        status.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueCard(item: WatchItemEntity, onOpen: () -> Unit, onNext: () -> Unit, onFinish: () -> Unit) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.width(220.dp),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TitleBadge(item, 36.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (item.kind == WatchKind.SERIES) Watchlist.progress(item) else Watchlist.bookOrGameProgress(item) ?: item.kind.doing.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            Watchlist.fraction(item)?.let { f ->
                androidx.compose.material3.LinearProgressIndicator(progress = { f }, drawStopIndicator = {}, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when (item.kind) {
                    WatchKind.SERIES -> SmallButton("+1 ep", onClick = onNext)
                    WatchKind.BOOK, WatchKind.GAME -> SmallButton(Watchlist.stepLabel(item).replace(" pages", " p").replace(" hour", " h").replace(" chapter", " ch"), onClick = onNext)
                    else -> {}
                }
                SmallButton("Done", filled = item.kind == WatchKind.MOVIE, onClick = onFinish)
            }
        }
    }
}

@Composable
private fun FriendHeader(name: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        if (name.isNotEmpty()) {
            FriendAvatar(name, 28.dp)
            Spacer(Modifier.width(10.dp))
        }
        Text(
            if (name.isEmpty()) "Found yourself" else name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.weight(1f),
        )
        Text(if (count == 1) "1 pick" else "$count picks", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WatchCard(item: WatchItemEntity, showFriend: Boolean, onOpen: () -> Unit, onLink: () -> Unit, buttons: (@Composable () -> Unit)?) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TitleBadge(item, 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(
                            if (item.status == WatchStatus.STARTED) Watchlist.progress(item) else item.kind.label,
                            item.creator.trim().ifBlank { null },
                            item.format.ifBlank { null } ?: item.whereTo.ifBlank { null },
                            item.finishedEpochDay?.takeIf { item.status == WatchStatus.FINISHED }?.let { "finished ${dayText(it)}" },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.status == WatchStatus.STARTED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (item.status == WatchStatus.FINISHED && item.rating > 0) {
                        Row {
                            (1..5).forEach { star ->
                                Icon(
                                    if (star <= item.rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = null,
                                    tint = if (star <= item.rating) Color(0xFFF5B400) else MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
                if (item.url.isNotBlank()) {
                    IconButton(onClick = onLink) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open link", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            // Who said it and when: the part you forget first.
            val who = item.recommendedBy.trim()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                if (who.isNotEmpty() && showFriend) {
                    FriendAvatar(who, 24.dp)
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    buildString {
                        if (who.isNotEmpty()) append(if (showFriend) "$who recommended " else "Recommended ") else append("Added ")
                        append(agoText(item.createdAtMillis))
                        append(" · ")
                        append(dayText(epochDayOf(item.createdAtMillis)))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.notes.isNotBlank()) {
                Text("“${item.notes.trim()}”", style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (buttons != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) { buttons() }
            }
        }
    }
}

/** Everything one friend has recommended, and how it went. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun FriendSheet(name: String, items: List<WatchItemEntity>, onDismiss: () -> Unit, onOpenTitle: (WatchItemEntity) -> Unit) {
    val picks = items.filter { it.recommendedBy.trim().equals(name.trim(), ignoreCase = true) }
    val rated = picks.filter { it.status == WatchStatus.FINISHED && it.rating > 0 }
    val average = rated.takeIf { it.isNotEmpty() }?.map { it.rating }?.average()
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        androidx.compose.foundation.lazy.LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FriendAvatar(name, 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(name.trim(), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            picks.maxOfOrNull { it.createdAtMillis }?.let { "Last recommended ${agoText(it)}" } ?: "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    @Composable
                    fun Stat(value: String, label: String, modifier: Modifier) {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier) {
                            Column(Modifier.padding(12.dp)) {
                                Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Stat("${picks.size}", if (picks.size == 1) "pick" else "picks", Modifier.weight(1f))
                    Stat("${picks.count { it.status == WatchStatus.FINISHED }}", "you finished", Modifier.weight(1f))
                    Stat(average?.let { "%.1f★".format(it) } ?: "–", "your average", Modifier.weight(1f))
                }
            }
            listOf(WatchStatus.STARTED to "On the go", WatchStatus.WAITING to "Still up next", WatchStatus.FINISHED to "Finished").forEach { (status, label) ->
                val group = picks.filter { it.status == status }.sortedByDescending { it.createdAtMillis }
                if (group.isNotEmpty()) {
                    item(key = "h-$status") { GroupTitle("$label · ${group.size}") }
                    items(group, key = { "f-${it.id}" }) { pick ->
                        Surface(
                            onClick = { onOpenTitle(pick) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                                val poster = rememberPoster(pick, maxSide = 200)
                                Box(
                                    Modifier.width(40.dp).aspectRatio(0.7f).clip(RoundedCornerShape(8.dp)).background(posterBrush(pick.title)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (poster != null) Image(poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                                    else Icon(pick.kind.icon, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(pick.title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOfNotNull(
                                            if (pick.status == WatchStatus.STARTED) Watchlist.progress(pick) else pick.kind.label,
                                            pick.whereTo.trim().ifBlank { null },
                                            agoText(pick.createdAtMillis),
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (pick.rating > 0) Text("${pick.rating}★", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFFF5B400))
                                brandLogoFor(pick.whereTo, pick.url)?.let { Spacer(Modifier.width(8.dp)); BrandLogoImage(it, 24.dp) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Whose recommendations turn out well. */
@Composable
private fun TasteCard(taste: List<WatchFriends.Taste>, onOpen: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GroupTitle("Friends' taste")
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                taste.take(8).forEach { t ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpen(t.name) },
                    ) {
                        FriendAvatar(t.name, 32.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                            Text(
                                "${if (t.picks == 1) "1 pick" else "${t.picks} picks"} · you finished ${t.finished}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            t.averageRating?.let { "%.1f ★".format(it) } ?: "not rated",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (t.averageRating != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterPicker(item: WatchItemEntity, note: String?, onPick: () -> Unit, onRemove: () -> Unit) {
    val poster = rememberPoster(item, maxSide = 300)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.width(64.dp).aspectRatio(0.7f).clip(RoundedCornerShape(10.dp)).background(posterBrush(item.title.ifBlank { "?" })).clickable(onClick = onPick),
        ) {
            if (poster != null) {
                Image(poster, contentDescription = "Poster", contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            } else {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = Color.White.copy(alpha = 0.9f))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Poster", style = MaterialTheme.typography.labelLarge)
            Text(
                note ?: "From your gallery: a screenshot or a saved poster. Kept on this phone only.",
                style = MaterialTheme.typography.bodySmall,
                color = if (note != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SmallButton(if (poster == null) "Choose" else "Change", filled = false, onClick = onPick)
                if (poster != null) SmallButton("Remove", filled = false, onClick = onRemove)
            }
        }
    }
}

/** Services offered in the editor, with logos, before any subscriptions you have. */
/** Where each kind of thing usually is, offered with logos before any subscriptions you have. */
private fun commonServices(kind: WatchKind): List<String> = when (kind) {
    WatchKind.MOVIE -> listOf("Netflix", "Prime Video", "JioHotstar", "SonyLIV", "ZEE5", "Apple TV", "YouTube", "Theatre")
    WatchKind.SERIES -> listOf("Netflix", "Prime Video", "JioHotstar", "SonyLIV", "ZEE5", "Apple TV", "Crunchyroll", "YouTube")
    WatchKind.BOOK -> listOf("Kindle", "Audible", "Paperback", "Library", "Google Play Books", "Apple Books")
    WatchKind.GAME -> listOf("Steam", "PlayStation", "Xbox", "Nintendo", "Epic Games", "Mobile")
}

private val bookWords = listOf("kindle", "audible", "book", "library", "paperback", "storytel", "pocket fm")
private val gameWords = listOf("steam", "playstation", "ps plus", "xbox", "game pass", "nintendo", "epic", "ea play", "ubisoft")

/** Whether a subscription fits [kind]: Netflix for films and shows, Kindle for books, Game Pass for games. */
private fun fits(name: String, kind: WatchKind): Boolean {
    val lower = name.lowercase()
    val book = bookWords.any { it in lower }
    val game = gameWords.any { it in lower }
    return when (kind) {
        WatchKind.BOOK -> book
        WatchKind.GAME -> game
        else -> !book && !game && Watchlist.isStreaming(name)
    }
}

private val WatchKind.plural: String
    get() = when (this) {
        WatchKind.MOVIE -> "Movies"
        WatchKind.SERIES -> "Series"
        WatchKind.BOOK -> "Books"
        WatchKind.GAME -> "Games"
    }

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
    /** People who've recommended things before, most frequent first. */
    friends: List<String> = emptyList(),
    /** Everything already saved, to warn before the same title goes in twice. */
    others: List<WatchItemEntity> = emptyList(),
    onOpenOther: ((WatchItemEntity) -> Unit)? = null,
) {
    var title by remember { mutableStateOf(start.title) }
    var kind by remember { mutableStateOf(start.kind) }
    var status by remember { mutableStateOf(start.status) }
    var season by remember { mutableStateOf(start.season.toString()) }
    var episode by remember { mutableStateOf(if (start.episode == 0) "" else start.episode.toString()) }
    val seasonLengths = remember { androidx.compose.runtime.mutableStateListOf<String>().apply { addAll(Watchlist.lengths(start).map { if (it > 0) it.toString() else "" }) } }
    var rating by remember { mutableIntStateOf(start.rating) }
    var where by remember { mutableStateOf(start.whereTo) }
    var who by remember { mutableStateOf(start.recommendedBy) }
    var notes by remember { mutableStateOf(start.notes) }
    var saidOn by remember { mutableStateOf(epochDayOf(start.createdAtMillis)) }
    var creator by remember { mutableStateOf(start.creator) }
    var format by remember { mutableStateOf(start.format) }
    var progressText by remember { mutableStateOf(if (start.progress > 0) start.progress.toString() else "") }
    var totalText by remember { mutableStateOf(if (start.progressTotal > 0) start.progressTotal.toString() else "") }
    // The details an AI fills in (year, cast, scores…); editable under "More about it".
    var more by remember { mutableStateOf(start) }
    var showMore by remember { mutableStateOf(WatchFacts.any(start)) }
    var aiNote by remember { mutableStateOf<String?>(null) }
    val posterContext = LocalContext.current
    val posterKey = Posters.key(start)
    val hadPoster = remember { Posters.has(posterContext, posterKey) }
    var savedIt by remember { mutableStateOf(false) }
    var posterNote by remember { mutableStateOf<String?>(null) }
    val posterScope = rememberCoroutineScope()
    val pickPoster = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) posterScope.launch {
            posterNote = if (Posters.save(posterContext, posterKey, uri)) null else "Couldn't read that picture. Try another"
        }
    }
    // A poster picked for a title that's then not saved goes with it.
    DisposableEffect(Unit) {
        onDispose { if (!savedIt && start.id == 0L && !hadPoster) Posters.delete(posterContext, posterKey) }
    }
    val context = LocalContext.current
    val offered = remember(services, kind) {
        (listOf(start.whereTo.takeIf { start.kind == kind }.orEmpty()) + services.filter { fits(it, kind) } + commonServices(kind)).map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy { name -> brandLogoFor(name)?.res?.toString() ?: name.lowercase() }
    }

    val twin = remember(title, kind, others) { Watchlist.sameTitle(others, title, kind, except = start.id) }
    EditorSheet(
        title = if (start.id == 0L) "Add to watchlist" else "Edit",
        onDismiss = onDismiss,
        canSave = title.isNotBlank(),
        onSave = {
            val edited = start.copy(
                title = Watchlist.cleanTitle(title), kind = kind, whereTo = where.trim().take(40), recommendedBy = who.trim().replace(Regex("\\s+"), " ").take(40),
                notes = notes.trim().take(1000), rating = rating.coerceIn(0, 5),
                createdAtMillis = if (saidOn == epochDayOf(start.createdAtMillis)) start.createdAtMillis
                else java.time.LocalDate.ofEpochDay(saidOn).atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
                season = season.trim().toIntOrNull()?.coerceIn(1, 999) ?: 1,
                episode = if (kind == WatchKind.SERIES) episode.trim().toIntOrNull()?.coerceIn(0, 99_999) ?: 0 else 0,
                creator = creator.trim().replace(Regex("\\s+"), " ").take(80),
                format = if (kind == WatchKind.BOOK || kind == WatchKind.GAME) format else "",
                progress = if (kind == WatchKind.BOOK || kind == WatchKind.GAME) progressText.toIntOrNull()?.coerceIn(0, 99_999) ?: 0 else 0,
                progressTotal = if (kind == WatchKind.BOOK || kind == WatchKind.GAME) totalText.toIntOrNull()?.coerceIn(0, 99_999) ?: 0 else 0,
                year = more.year, genres = more.genres.trim(), runtimeMinutes = more.runtimeMinutes, language = more.language.trim(),
                castNames = more.castNames.trim(), synopsis = more.synopsis.trim(), scores = more.scores.trim(), ageRating = more.ageRating.trim(),
                vibe = more.vibe.trim(), similar = more.similar.trim(), awards = more.awards.trim(), trivia = more.trivia.trim(),
            ).let { e -> if (kind == WatchKind.SERIES) Watchlist.withLengths(e, seasonLengths.map { it.toIntOrNull() ?: 0 }) else e.copy(seasonLengths = "") }
                .let { if (start.id != 0L && (it.season != start.season || it.episode != start.episode || it.progress != start.progress)) it.copy(touchedEpochDay = today()) else it }
            savedIt = true
            Posters.move(posterContext, posterKey, edited.createdAtMillis)
            onSave(Watchlist.moved(edited, from = if (start.id == 0L) WatchStatus.WAITING else start.status, to = status, today = today()))
        },
        onDelete = onDelete,
    ) {
        header?.invoke()
        Field(title, { title = it.take(120) }, "Title", capitals = KeyboardCapitalization.Words, placeholder = "Past Lives")
        AskAiCard(
            name = title,
            kind = kind,
            filled = WatchFacts.any(more),
            note = aiNote,
            onPaste = {
                val current = start.copy(title = title, kind = kind, creator = creator, whereTo = where,
                    progressTotal = totalText.toIntOrNull() ?: 0, seasonLengths = "").let { e ->
                    if (kind == WatchKind.SERIES) Watchlist.withLengths(e, seasonLengths.map { it.toIntOrNull() ?: 0 }) else e
                }.copy(year = more.year, genres = more.genres, runtimeMinutes = more.runtimeMinutes, language = more.language, castNames = more.castNames,
                    synopsis = more.synopsis, scores = more.scores, ageRating = more.ageRating, vibe = more.vibe, similar = more.similar, awards = more.awards, trivia = more.trivia)
                val got = com.justtrack.app.domain.WatchAi.apply(current, com.justtrack.app.ui.bills.clipboard(context))
                if (got == null) aiNote = "Couldn't read that. Copy the AI's whole answer, then tap Paste again"
                else {
                    aiNote = null
                    title = got.title; kind = got.kind; creator = got.creator
                    if (where.isBlank()) where = got.whereTo
                    if (got.progressTotal > 0) totalText = got.progressTotal.toString()
                    if (got.kind == WatchKind.SERIES) { seasonLengths.clear(); seasonLengths.addAll(Watchlist.lengths(got).map { if (it > 0) it.toString() else "" }) }
                    more = got
                    showMore = true
                }
            },
        )
        if (twin != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.tertiaryContainer).padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    "Already on your list (${twin.status.label}${twin.recommendedBy.trim().ifBlank { null }?.let { ", from $it" } ?: ""})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f),
                )
                if (onOpenOther != null) TextButton(onClick = { onOpenOther(twin) }) { Text("Open that one") }
            }
        }
        Choices(WatchKind.entries, kind, { it.label }) { picked ->
            // Netflix on a book makes no sense: a service from the old kind goes when the kind changes.
            if (picked != kind && where.isNotBlank() && commonServices(kind).any { it.equals(where.trim(), ignoreCase = true) } &&
                commonServices(picked).none { it.equals(where.trim(), ignoreCase = true) }
            ) where = ""
            kind = picked
        }
        Field(
            creator, { creator = it.take(80) },
            when (kind) { WatchKind.BOOK -> "Author"; WatchKind.GAME -> "Studio"; WatchKind.MOVIE -> "Director"; WatchKind.SERIES -> "Created by" } + " (optional)",
            capitals = KeyboardCapitalization.Words,
            placeholder = when (kind) { WatchKind.BOOK -> "Haruki Murakami"; WatchKind.GAME -> "FromSoftware"; WatchKind.MOVIE -> "Celine Song"; WatchKind.SERIES -> "Vince Gilligan" },
        )
        if (kind == WatchKind.BOOK || kind == WatchKind.GAME) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldLabel(if (kind == WatchKind.BOOK) "Format" else "Platform")
                val formats = if (kind == WatchKind.BOOK) listOf("Paper", "Kindle", "Audiobook", "PDF") else listOf("PS5", "PC", "Xbox", "Switch", "Mobile", "Steam Deck")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    formats.forEach { f -> FilterChip(selected = format == f, onClick = { format = if (format == f) "" else f }, label = { Text(f) }) }
                }
            }
            val audio = format == "Audiobook"
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(
                    progressText, { v -> progressText = v.filter { it.isDigit() }.take(5) },
                    when { kind == WatchKind.GAME -> "Hours played"; audio -> "Chapter you're on"; else -> "Page you're on" },
                    number = true, modifier = Modifier.weight(1f),
                )
                Field(
                    totalText, { v -> totalText = v.filter { it.isDigit() }.take(5) },
                    when { kind == WatchKind.GAME -> "Hours to finish"; audio -> "Chapters"; else -> "Last page" },
                    number = true, placeholder = "Optional", modifier = Modifier.weight(1f),
                )
            }
        }
        PosterPicker(
            item = start,
            note = posterNote,
            onPick = { pickPoster.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onRemove = { Posters.delete(posterContext, posterKey) },
        )
        Choices(WatchStatus.entries, status, { it.label }) { status = it }
        if (kind == WatchKind.SERIES) {
            SeasonsEditor(
                lengths = seasonLengths,
                current = season.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                onCurrent = { n -> if (n != season.toIntOrNull()) { season = n.toString(); episode = "" } },
                episode = episode,
                onEpisode = { episode = it },
                watching = status == WatchStatus.STARTED,
            )
        }
        if (status == WatchStatus.FINISHED) {
            Column {
                FieldLabel("Your rating")
                Stars(rating) { rating = it }
            }
        }
        MoreAboutIt(more, kind, showMore, { showMore = !showMore }) { more = it }
        Field(who, { who = it }, "Who recommended it", capitals = KeyboardCapitalization.Words, placeholder = "A friend's name",
            leading = if (who.isNotBlank()) ({ FriendAvatar(who, 24.dp) }) else null)
        val others = friends.filter { !it.equals(who.trim(), ignoreCase = true) }.take(8)
        if (others.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                others.forEach { name ->
                    AssistChip(onClick = { who = name }, label = { Text(name) }, leadingIcon = { FriendAvatar(name, 18.dp) })
                }
            }
        }
        DayField(
            label = if (who.isBlank()) "Added on" else "Recommended on",
            value = saidOn.takeIf { it != today() },
            quick = listOf("Yesterday" to -1L),
            none = "Today",
        ) { picked -> saidOn = (picked ?: today()).coerceAtMost(today()) }
        FieldLabel(if (kind == WatchKind.BOOK || kind == WatchKind.GAME) "Where you have it" else "Where to watch")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            offered.forEach { name ->
                FilterChip(
                    selected = name.equals(where.trim(), ignoreCase = true),
                    onClick = { where = if (name.equals(where.trim(), ignoreCase = true)) "" else name },
                    label = { Text(name) },
                    leadingIcon = brandLogoFor(name)?.let { logo -> { BrandLogoImage(logo, 18.dp) } },
                )
            }
        }
        Field(where, { where = it }, "Or type it", capitals = KeyboardCapitalization.Words, placeholder = if (kind == WatchKind.BOOK) "Kindle" else if (kind == WatchKind.GAME) "Steam" else "Netflix",
            leading = brandLogoFor(where)?.let { logo -> { BrandLogoImage(logo, 24.dp) } })
        Field(notes, { notes = it }, "Note", singleLine = false)
        if (start.url.isNotBlank() || start.id != 0L) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (start.id != 0L) SmallButton("Recommend to a friend") {
                    recommend(context, start.copy(title = title, whereTo = where, rating = rating, status = status,
                        season = season.trim().toIntOrNull() ?: start.season, episode = episode.trim().toIntOrNull() ?: start.episode))
                }
                if (start.url.isNotBlank()) SmallButton("Open link", filled = false) { openLink(context, start.url) }
            }
        }
    }
}
