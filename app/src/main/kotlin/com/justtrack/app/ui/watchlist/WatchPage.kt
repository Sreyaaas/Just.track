package com.justtrack.app.ui.watchlist

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.WatchStatus
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.ServiceUse
import com.justtrack.app.domain.WatchAi
import com.justtrack.app.domain.WatchExtras
import com.justtrack.app.domain.Watchlist
import com.justtrack.app.ui.components.BrandLogoImage
import com.justtrack.app.ui.components.brandLogoFor
import com.justtrack.app.ui.places.openLink
import com.justtrack.app.ui.sections.AskAi
import com.justtrack.app.ui.sections.EmptyNote
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors

/** One title, as a page of its own: its picture across the top, the next step, then everything known about it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WatchPage(
    item: WatchItemEntity,
    all: List<WatchItemEntity>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSave: (WatchItemEntity) -> Unit,
    onFinish: () -> Unit,
    onOpen: (WatchItemEntity) -> Unit,
    onAddSimilar: (String) -> Unit,
    outings: List<TransactionDetailRow> = emptyList(),
    onWatchedWith: (() -> Unit)? = null,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val facts = remember(item.trivia) { WatchExtras.read(item.trivia) }
    Box(Modifier.fillMaxSize().background(cs.surface)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(380.dp)) {
                PosterArt(item, Modifier.matchParentSize(), maxSide = 1000, title = false)
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.35f), 0.25f to Color.Transparent, 0.45f to Color.Transparent, 0.8f to cs.surface.copy(alpha = 0.92f), 1f to cs.surface)))
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.title, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 36.sp), color = cs.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(
                            item.kind.label, item.year.takeIf { it > 0 }?.toString(),
                            item.runtimeMinutes.takeIf { it > 0 }?.let { WatchFacts.runtime(it) + if (item.kind == WatchKind.SERIES) " an episode" else "" },
                            item.language.ifBlank { null }, item.ageRating.ifBlank { null }, item.format.ifBlank { null },
                        ).joinToString("  ·  "),
                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 40.dp).navigationBarsPadding()) {
                facts.firstOrNull { it.label == WatchExtras.HOOK }?.let { Text(it.text, style = MaterialTheme.typography.titleMedium.copy(lineHeight = 24.sp)) }
                NextStep(item, onSave, onFinish)
                if (item.whereTo.isNotBlank() || item.url.isNotBlank()) WhereRow(item) { openLink(context, item.url) }
                Progress(item, onSave)
                if (item.scores.isNotBlank()) Scores(item.scores)
                facts.firstOrNull { it.label == WatchExtras.FOR_YOU }?.let { ForYou(it.text) }
                val genres = WatchFacts.list(item.genres)
                val vibe = WatchFacts.list(item.vibe)
                if (item.synopsis.isNotBlank() || genres.isNotEmpty() || vibe.isNotEmpty()) Part(if (item.synopsis.isBlank()) "Feels like" else "The story") {
                    if (item.synopsis.isNotBlank()) Text(item.synopsis, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        genres.forEach { Tag(it, cs.secondaryContainer, cs.onSecondaryContainer) }
                        vibe.forEach { Tag(it, cs.tertiaryContainer, cs.onTertiaryContainer) }
                    }
                }
                val know = facts.filter { it.label != WatchExtras.HOOK && it.label != WatchExtras.FOR_YOU && it.label != WatchExtras.FUN }
                if (know.isNotEmpty()) Part("Before you ${when (item.kind) { WatchKind.BOOK -> "read"; WatchKind.GAME -> "play"; else -> "watch" }}") {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cs.surfaceContainerLow)) {
                        know.forEachIndexed { i, f ->
                            if (i > 0) HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(f.label, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.width(112.dp))
                                Text(f.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                val people = listOfNotNull(item.creator.trim().ifBlank { null }?.let { it to makerWord(item.kind) }) + WatchFacts.list(item.castNames).map { it to if (item.kind == WatchKind.BOOK) "Narrator" else "" }
                if (people.isNotEmpty()) Part("People") {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        people.forEach { (name, role) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.width(76.dp)) {
                                FriendAvatar(name, 56.dp)
                                Text(name, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (role.isNotEmpty()) Text(role, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
                val similar = WatchFacts.list(item.similar)
                if (similar.isNotEmpty()) Part("More like this") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        similar.forEach { name ->
                            val mine = Watchlist.sameTitle(all, name, item.kind)
                            PosterArt(
                                mine ?: WatchItemEntity(title = name, kind = item.kind, createdAtMillis = 0L),
                                Modifier.width(112.dp).aspectRatio(0.72f).clip(RoundedCornerShape(16.dp))
                                    .clickable(onClickLabel = if (mine != null) "Open" else "Add to your list") { if (mine != null) onOpen(mine) else onAddSimilar(name) },
                                maxSide = 300, text = 14.sp,
                            ) {
                                Icon(
                                    if (mine != null) Icons.Rounded.Check else Icons.Rounded.Add, contentDescription = if (mine != null) "On your list" else "Add $name", tint = Color.Black,
                                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).clip(CircleShape).background(Color.White).padding(4.dp).size(16.dp),
                                )
                            }
                        }
                    }
                }
                if (item.awards.isNotBlank()) Told(Icons.Rounded.EmojiEvents, Color(0xFFE0A100), item.awards)
                facts.filter { it.label == WatchExtras.FUN }.forEach { Told(Icons.Rounded.Lightbulb, cs.primary, it.text) }
                Yours(item)
                CatchUp(item)
                FillIn(item, all, onSave)
                if (onWatchedWith != null && (item.kind == WatchKind.MOVIE || outings.isNotEmpty())) Part("At the cinema") {
                    if (outings.isEmpty()) Text("Went with friends? Split the tickets and snacks here, and their shares go to Settle up.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    outings.forEach { OutingRow(it) }
                    FilledTonalButton(onClick = onWatchedWith) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Watched with…")
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp)) {
            RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
            Spacer(Modifier.weight(1f))
            RoundIcon(Icons.Rounded.Share, "Recommend") { recommend(context, item) }
            Box {
                RoundIcon(Icons.Rounded.MoreVert, "More") { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; onEdit() })
                    if (item.status != WatchStatus.WAITING) DropdownMenuItem(text = { Text("Move back to Up next") }, leadingIcon = { Icon(Icons.Rounded.Replay, null) }, onClick = { menu = false; onSave(Watchlist.moved(item, item.status, WatchStatus.WAITING, today())) })
                    if (onWatchedWith != null) DropdownMenuItem(text = { Text("Watched with… (split)") }, leadingIcon = { Icon(Icons.Rounded.Groups, null) }, onClick = { menu = false; onWatchedWith() })
                    DropdownMenuItem(text = { Text("Delete", color = cs.error) }, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = cs.error) }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

private fun makerWord(kind: WatchKind) = when (kind) { WatchKind.MOVIE -> "Director"; WatchKind.SERIES -> "Creator"; WatchKind.BOOK -> "Author"; WatchKind.GAME -> "Studio" }

private val WatchKind.isWatched get() = this == WatchKind.MOVIE || this == WatchKind.SERIES

@Composable
private fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit) = IconButton(onClick = onClick) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.42f))) { Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp)) }
}

@Composable
private fun Part(title: String, content: @Composable ColumnScope.() -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
    Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
    content()
}

@Composable
private fun Tag(text: String, bg: Color, fg: Color) = Text(text, style = MaterialTheme.typography.labelLarge, color = fg, modifier = Modifier.clip(CircleShape).background(bg).padding(horizontal = 12.dp, vertical = 6.dp))

/** The one thing to do now, wide, with the other beside it. */
@Composable
private fun NextStep(item: WatchItemEntity, onSave: (WatchItemEntity) -> Unit, onFinish: () -> Unit) {
    if (item.status == WatchStatus.FINISHED) {
        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(item.finishedEpochDay?.let { "${item.kind.done} ${dayText(it)}. Your rating:" } ?: "Your rating:", style = MaterialTheme.typography.bodyMedium)
            Stars(item.rating) { onSave(item.copy(rating = it)) }
            TextButton(onClick = { onSave(Watchlist.again(item, today())) }, contentPadding = PaddingValues(0.dp)) {
                Icon(Icons.Rounded.Replay, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                Text(when (item.kind) { WatchKind.BOOK -> "Read it again"; WatchKind.GAME -> "Play it again"; else -> "Watch it again" })
            }
        }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        val wide = Modifier.weight(1f).height(52.dp)
        val beside = Modifier.height(52.dp)
        when {
            item.status == WatchStatus.WAITING -> {
                Button(onClick = { onSave(Watchlist.start(item, today())) }, modifier = wide) { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)); Text("Start ${item.kind.doing}") }
                FilledTonalButton(onClick = onFinish, modifier = beside) { Text(if (item.kind.isWatched) "Seen it" else item.kind.done + " it") }
            }
            item.kind == WatchKind.SERIES && Watchlist.caughtUp(item) -> {
                Button(onClick = onFinish, modifier = wide) { Text("Finished the show") }
                FilledTonalButton(onClick = { onSave(Watchlist.nextSeason(item, today())) }, modifier = beside) { Text("New season") }
            }
            item.kind == WatchKind.MOVIE -> Button(onClick = onFinish, modifier = wide) { Text("Finished") }
            else -> {
                Button(onClick = { onSave(Watchlist.step(item, today())) }, modifier = wide) {
                    Text(if (item.kind != WatchKind.SERIES) Watchlist.stepLabel(item) else if (Watchlist.seasonDone(item)) "Seen S${item.season + 1} E1" else "Seen episode ${item.episode + 1}")
                }
                FilledTonalButton(onClick = onFinish, modifier = beside) { Text("Finished") }
            }
        }
    }
}

@Composable
private fun WhereRow(item: WatchItemEntity, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val link = item.url.isNotBlank()
    Row(
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainerLow).clickable(enabled = link, onClick = onOpen).padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        brandLogoFor(item.whereTo, item.url)?.let { BrandLogoImage(it, 32.dp) }
        Column(Modifier.weight(1f)) {
            Text(item.whereTo.trim().ifBlank { "Saved link" }, style = MaterialTheme.typography.bodyLarge)
            Text(if (link) "Open the link" else if (item.kind.isWatched) "Where to watch it" else "Where you have it", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        if (link) Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

/** How far you are. A season is its episodes laid out: tap one to say it's the last you've seen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Progress(item: WatchItemEntity, onSave: (WatchItemEntity) -> Unit) {
    if (item.status != WatchStatus.STARTED || item.kind == WatchKind.MOVIE) return
    val cs = MaterialTheme.colorScheme
    val series = item.kind == WatchKind.SERIES
    Part(if (series) "Season ${item.season}" else Watchlist.bookOrGameProgress(item) ?: if (item.kind == WatchKind.BOOK) "Just started" else "No hours yet") {
        val total = Watchlist.lengthOf(item)
        if (series && total in 1..60) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..total).forEach { n ->
                val seen = n <= item.episode
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(if (seen) cs.primary else cs.surfaceContainerHigh)
                        .clickable { onSave(Watchlist.start(item, today()).copy(episode = if (n == item.episode) n - 1 else n)) }
                        .semantics { contentDescription = if (seen) "Episode $n, seen" else "Episode $n" },
                ) { Text("$n", style = MaterialTheme.typography.labelLarge, color = if (seen) cs.onPrimary else cs.onSurfaceVariant) }
            }
        }
        val share = if (series) Watchlist.overall(item)?.let { (seen, all) -> seen.toFloat() / all } else Watchlist.fraction(item)
        if (share != null) LinearProgressIndicator(progress = { share }, drawStopIndicator = {}, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape))
        Text(
            when {
                series && Watchlist.caughtUp(item) -> "All caught up"
                series -> Watchlist.overall(item)?.let { (seen, all) -> "$seen of $all episodes in all" }
                    ?: if (total > 0) "${(total - item.episode).coerceAtLeast(0)} left this season" else "${if (item.episode > 0) "On episode ${item.episode}. " else ""}Once the seasons are filled in, you can tick episodes here"
                share != null -> listOfNotNull("${(share * 100).toInt()}% done", Watchlist.leftText(item)).joinToString(", ")
                item.kind == WatchKind.BOOK -> "Add the last page in Edit to see how much is left"
                else -> "Add hours as you play"
            },
            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
        )
    }
}

/** Each score as a ring: 8.4 out of 10, 96%, 4.2 out of 5. */
@Composable
private fun Scores(text: String) {
    val cs = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        WatchExtras.scores(text).forEach { s ->
            val share = s.share
            if (share == null) Text(s.value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.align(Alignment.CenterVertically))
            else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(68.dp)) {
                    CircularProgressIndicator(
                        progress = { share }, strokeWidth = 5.dp, strokeCap = StrokeCap.Round, trackColor = cs.surfaceContainerHighest, gapSize = 0.dp, modifier = Modifier.fillMaxSize(),
                        color = if (share >= 0.7f) cs.primary else if (share >= 0.5f) Gold else cs.error,
                    )
                    Text(s.value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
                Text(s.from, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ForYou(text: String) {
    val cs = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cs.primaryContainer).padding(16.dp)) {
        Icon(Icons.Rounded.ThumbUp, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Would you like it?", style = MaterialTheme.typography.titleSmall, color = cs.onPrimaryContainer)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = cs.onPrimaryContainer)
        }
    }
}

@Composable
private fun Told(icon: ImageVector, tint: Color, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
}

@Composable
private fun Yours(item: WatchItemEntity) {
    val who = item.recommendedBy.trim()
    Part("On your list") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (who.isNotEmpty()) FriendAvatar(who, 36.dp)
            Text(if (who.isNotEmpty()) "$who told you about it ${agoText(item.createdAtMillis)}" else "You added it ${agoText(item.createdAtMillis)}", style = MaterialTheme.typography.bodyMedium)
        }
        if (item.notes.isNotBlank()) Text(item.notes.trim(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(14.dp))
    }
}

/** Only once there's something behind you to be reminded of. */
@Composable
private fun CatchUp(item: WatchItemEntity) {
    if (item.status != WatchStatus.STARTED) return
    val at = WatchAi.upTo(item) ?: return
    Part("Forgot what happened?") {
        Text("Ask for the story so far, up to $at and no further.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AskAi(prompt = { WatchAi.catchUpPrompt(item).orEmpty() }, toast = "Asked. Send it, and read the recap there")
    }
}

/** Fills the page in without opening the editor. */
@Composable
private fun FillIn(item: WatchItemEntity, all: List<WatchItemEntity>, onSave: (WatchItemEntity) -> Unit) {
    var note by remember(item.id) { mutableStateOf<String?>(null) }
    val filled = WatchFacts.any(item)
    var open by remember(item.id) { mutableStateOf(!filled) }
    if (!open) TextButton(onClick = { open = true }, contentPadding = PaddingValues(0.dp)) {
        Icon(Icons.Rounded.Forum, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Ask an AI again")
    } else Part(if (filled) "Ask again" else "Fill this page in") {
        if (!filled) Text("One question to an AI app brings back the story, scores, who's in it, what to know before you start, and whether you'd like it.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AskAi(prompt = { WatchAi.prompt(item.title, item.kind, loved = WatchAi.loved(all, item)) }, onAsked = { note = null }, note = note) { copied ->
            val got = WatchAi.apply(item, copied)
            if (got == null) note = "Couldn't read that. Copy the AI's whole answer, then tap Paste again" else { note = null; open = false; onSave(got) }
        }
    }
}

/** Each app things are on, with what it costs you and what's still waiting there. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WatchAppsPage(items: List<WatchItemEntity>, services: List<ServiceUse>, onBack: () -> Unit, onOpen: (WatchItemEntity) -> Unit, onOpenBills: () -> Unit) {
    BackHandler(onBack = onBack)
    val cs = MaterialTheme.colorScheme
    val masked = LocalPrivacyBlur.current
    val apps = remember(items, services) { Watchlist.apps(items, services) }
    Scaffold(topBar = { TopAppBar(title = { Text("Your apps") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }) }) { pad ->
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.fillMaxSize().padding(pad)) {
            if (apps.isEmpty()) item { EmptyNote(Icons.Rounded.PlayArrow, "No apps yet", "Say where a title is, like Netflix or Kindle, and it's grouped here.") }
            items(apps.size) { i ->
                val app = apps[i]
                val use = app.use
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(enabled = use != null, onClickLabel = "Open Bills & subscriptions", onClick = onOpenBills).padding(4.dp),
                    ) {
                        val logo = brandLogoFor(app.name)
                        if (logo != null) BrandLogoImage(logo, 40.dp)
                        else Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(cs.surfaceContainerHigh)) { Text(app.name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium) }
                        Column(Modifier.weight(1f)) {
                            Text(app.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                when {
                                    use == null -> if (app.waiting.size == 1) "1 title to go" else "${app.waiting.size} titles to go"
                                    use.isIdle -> use.lastUsedEpochDay?.let { "Nothing on it since ${dayText(it)}" } ?: "Nothing on it in two months"
                                    use.finished == 0 -> "Nothing finished lately"
                                    use.finished == 1 -> "1 title in three months"
                                    else -> "${use.finished} titles in three months"
                                },
                                style = MaterialTheme.typography.bodySmall, color = if (use?.isIdle == true) LocalTrackerColors.current.expense else cs.onSurfaceVariant,
                            )
                        }
                        if (use != null) Column(horizontalAlignment = Alignment.End) {
                            fun money(minor: Long) = MoneyFormat.format(minor, use.currency, masked = masked)
                            Text("${money(use.monthlyMinor)} a month", style = MaterialTheme.typography.bodyMedium)
                            use.perTitleMinor?.let { Text("${money(it)} a title", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant) }
                        }
                    }
                    if (app.waiting.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        app.waiting.forEach { t -> PosterArt(t, Modifier.width(96.dp).aspectRatio(0.7f).clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "Open") { onOpen(t) }, maxSide = 300, text = 13.sp) }
                    }
                }
            }
        }
    }
}
