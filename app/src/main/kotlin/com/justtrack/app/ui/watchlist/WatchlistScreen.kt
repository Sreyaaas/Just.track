package com.justtrack.app.ui.watchlist

import androidx.compose.foundation.layout.Arrangement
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
) {
    var tab by rememberSaveable { mutableStateOf(WatchStatus.WAITING) }
    var filterKind by rememberSaveable { mutableStateOf<WatchKind?>(null) }
    var filterService by rememberSaveable { mutableStateOf<String?>(null) }
    var order by rememberSaveable { mutableStateOf(Order.NEWEST) }
    var query by rememberSaveable { mutableStateOf("") }
    var adding by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var finishing by remember { mutableStateOf<WatchItemEntity?>(null) }
    val context = LocalContext.current
    val services = remember(items, bills) { Watchlist.services(items, bills, today()) }
    val friends = remember(items) { WatchFriends.names(items) }

    val inTab = items.filter { it.status == tab }
    val kinds = WatchKind.entries.filter { k -> inTab.any { it.kind == k } }
    val serviceNames = inTab.mapNotNull { it.whereTo.trim().ifBlank { null } }.distinctBy { it.lowercase() }
    val needle = query.trim().lowercase()
    val shown = inTab
        .filter { filterKind == null || it.kind == filterKind }
        .filter { filterService == null || it.whereTo.equals(filterService, ignoreCase = true) }
        .filter { needle.isEmpty() || listOf(it.title, it.recommendedBy, it.whereTo, it.notes).any { f -> f.lowercase().contains(needle) } }
        .let { list ->
            when {
                tab != WatchStatus.WAITING -> list.sortedByDescending { it.touchedEpochDay ?: it.finishedEpochDay ?: 0L }
                order == Order.OLDEST -> list.sortedBy { it.createdAtMillis }
                else -> list.sortedByDescending { it.createdAtMillis }
            }
        }
    val watching = items.filter { it.status == WatchStatus.STARTED }.sortedByDescending { it.touchedEpochDay ?: 0L }

    fun buttons(item: WatchItemEntity): (@Composable () -> Unit)? = when (item.status) {
        WatchStatus.WAITING -> ({ SmallButton("Start") { onSave(Watchlist.start(item, today())) } })
        WatchStatus.STARTED -> ({
            if (item.kind == WatchKind.SERIES) SmallButton("+1 episode") { onSave(Watchlist.nextEpisode(item, today())) }
            SmallButton("Finished", filled = item.kind != WatchKind.SERIES) { finishing = item }
        })
        WatchStatus.FINISHED -> null
    }

    SectionPage("Watchlist", onBack, "Add title", { adding = true }) {
        item(key = "tabs") {
            StatusTabs(
                counts = WatchStatus.entries.associateWith { s -> items.count { it.status == s } },
                selected = tab,
                onPick = { tab = it; filterKind = null; filterService = null },
            )
        }
        if (tab == WatchStatus.WAITING && watching.isNotEmpty()) {
            item(key = "watching") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GroupTitle("Continue watching")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(watching, key = { it.id }) { item ->
                            ContinueCard(
                                item = item,
                                onOpen = { openId = item.id },
                                onNext = { onSave(Watchlist.nextEpisode(item, today())) },
                                onFinish = { finishing = item },
                            )
                        }
                    }
                }
            }
        }
        if (inTab.size > 5) {
            item(key = "search") {
                Field(query, { query = it }, "Search titles, friends, services", leading = { Icon(Icons.Rounded.Search, contentDescription = null) })
            }
        }
        if (kinds.size > 1 || serviceNames.size > 1) {
            item(key = "filters") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    FilterChip(selected = filterKind == null && filterService == null, onClick = { filterKind = null; filterService = null }, label = { Text("Everything") })
                    if (kinds.size > 1) kinds.forEach { k ->
                        FilterChip(
                            selected = filterKind == k,
                            onClick = { filterKind = if (filterKind == k) null else k },
                            label = { Text(k.plural) },
                            leadingIcon = { Icon(k.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                    if (serviceNames.size > 1) serviceNames.forEach { name ->
                        FilterChip(
                            selected = filterService.equals(name, ignoreCase = true),
                            onClick = { filterService = if (filterService.equals(name, ignoreCase = true)) null else name },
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
                    needle.isNotEmpty() -> EmptyNote(Icons.Rounded.Search, "Nothing called that", "Try a friend's name or a service.")
                    tab == WatchStatus.WAITING -> EmptyNote(Icons.Rounded.Movie, "Nothing lined up", "When a friend tells you about a film or a show, add it with their name so you remember who said it. Share one from Netflix, Hotstar, IMDb or Google, or type its name.")
                    tab == WatchStatus.STARTED -> EmptyNote(Icons.Rounded.LiveTv, "Nothing on the go", "Start something and it remembers the episode you're on.")
                    else -> EmptyNote(Icons.Rounded.Star, "Nothing finished yet", "What you've finished, and what you thought of it.")
                }
            }
        }
        if (tab == WatchStatus.WAITING && order == Order.BY_FRIEND) {
            val groups = shown.groupBy { it.recommendedBy.trim().ifBlank { "" }.lowercase() }
                .toList()
                .sortedWith(compareBy<Pair<String, List<WatchItemEntity>>> { it.first.isEmpty() }.thenByDescending { it.second.size })
            groups.forEach { (key, group) ->
                val name = group.first().recommendedBy.trim()
                item(key = "friend-$key") { FriendHeader(name, group.size) }
                items(group, key = { it.id }) { item -> WatchCard(item, showFriend = false, onOpen = { openId = item.id }, onLink = { openLink(context, item.url) }, buttons = buttons(item)) }
            }
        } else {
            items(shown, key = { it.id }) { item -> WatchCard(item, showFriend = true, onOpen = { openId = item.id }, onLink = { openLink(context, item.url) }, buttons = buttons(item)) }
        }
        val taste = WatchFriends.taste(items)
        if (taste.isNotEmpty() && tab != WatchStatus.STARTED && needle.isEmpty()) {
            item(key = "taste") { TasteCard(taste) }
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
            friends = friends,
            onDismiss = { openId = null },
            onSave = { onSave(it); openId = null },
            onDelete = { onDelete(opened); openId = null },
        )
        adding -> WatchEditor(
            start = WatchItemEntity(title = "", kind = filterKind ?: WatchKind.MOVIE, status = tab),
            services = bills.map { it.name },
            friends = friends,
            onDismiss = { adding = false },
            onSave = { onSave(it); adding = false },
        )
    }
    finishing?.let { item ->
        var rating by remember { mutableIntStateOf(item.rating) }
        AlertDialog(
            onDismissRequest = { finishing = null },
            title = { Text("How was ${item.title}?") },
            text = {
                Column {
                    Stars(rating) { rating = it }
                    if (item.recommendedBy.isNotBlank()) {
                        Text("${item.recommendedBy.trim()} will count this towards their taste.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    Text(Watchlist.progress(item), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (item.kind == WatchKind.SERIES) SmallButton("+1 ep", onClick = onNext)
                SmallButton("Done", filled = item.kind != WatchKind.SERIES, onClick = onFinish)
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
                            item.whereTo.ifBlank { null },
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

/** Whose recommendations turn out well. */
@Composable
private fun TasteCard(taste: List<WatchFriends.Taste>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GroupTitle("Friends' taste")
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                taste.take(8).forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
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

/** Services offered in the editor, with logos, before any subscriptions you have. */
private val commonServices = listOf("Netflix", "Prime Video", "JioHotstar", "SonyLIV", "ZEE5", "Apple TV", "YouTube", "Crunchyroll", "Theatre")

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
    var saidOn by remember { mutableStateOf(epochDayOf(start.createdAtMillis)) }
    val context = LocalContext.current
    val offered = remember(services) {
        (listOf(start.whereTo) + services.filter(Watchlist::isStreaming) + commonServices).map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy { name -> brandLogoFor(name)?.res?.toString() ?: name.lowercase() }
    }

    EditorSheet(
        title = if (start.id == 0L) "Add to watchlist" else "Edit",
        onDismiss = onDismiss,
        canSave = title.isNotBlank(),
        onSave = {
            val edited = start.copy(
                title = title.trim(), kind = kind, whereTo = where.trim(), recommendedBy = who.trim(), notes = notes.trim(), rating = rating,
                createdAtMillis = if (saidOn == epochDayOf(start.createdAtMillis)) start.createdAtMillis
                else java.time.LocalDate.ofEpochDay(saidOn).atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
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
        ) { picked -> saidOn = picked ?: today() }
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
        if (start.url.isNotBlank()) {
            FlowRow { SmallButton("Open link", filled = false) { openLink(context, start.url) } }
        }
    }
}
