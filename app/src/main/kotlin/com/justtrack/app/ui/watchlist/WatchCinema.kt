package com.justtrack.app.ui.watchlist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.WatchStatus
import com.justtrack.app.domain.WatchAi
import com.justtrack.app.domain.WatchTonight
import com.justtrack.app.domain.Watchlist
import com.justtrack.app.ui.bills.clipboard
import com.justtrack.app.ui.components.BrandLogoImage
import com.justtrack.app.ui.components.brandLogoFor
import com.justtrack.app.ui.sections.AskAi
import com.justtrack.app.ui.sections.Choices
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.sections.dayText

internal val Gold = Color(0xFFF5B400)

/**
 * A title's poster: the picture picked for it, or one printed for it here, with its own colours, pattern and
 * lettering that always come out the same for the same title.
 */
@Composable
internal fun PosterArt(item: WatchItemEntity, modifier: Modifier = Modifier, maxSide: Int = 500, text: TextUnit = 17.sp, title: Boolean = true, content: @Composable BoxScope.() -> Unit = {}) {
    val poster = rememberPoster(item, maxSide)
    val seed = item.title.trim().lowercase().hashCode() and 0x7FFFFFFF
    Box(modifier.background(posterBrush(item.title))) {
        if (poster != null) {
            Image(poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        } else {
            Canvas(Modifier.matchParentSize()) { clipRect { pattern(seed) } }
        }
        if (title) Text(
            item.title,
            fontSize = text, lineHeight = text * 1.12f, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 4, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                .padding(start = 10.dp, end = 10.dp, top = 26.dp, bottom = 10.dp),
        )
        content()
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.pattern(seed: Int) {
    val ink = Color.White.copy(alpha = 0.16f)
    val w = size.width
    val h = size.height
    when (seed / 13 % 5) {
        0 -> { // A sun with the horizon cut out of it.
            drawCircle(Color.White.copy(alpha = 0.26f), w * 0.34f, Offset(w * 0.5f, h * 0.36f))
            repeat(5) { i -> drawRect(Color.Black.copy(alpha = 0.22f), Offset(0f, h * (0.38f + i * 0.055f)), Size(w, h * (0.008f + i * 0.005f))) }
        }
        1 -> repeat(9) { i -> // Slanting light.
            val x = w * (-0.6f + i * 0.24f)
            drawPath(Path().apply { moveTo(x, h); lineTo(x + w * 0.1f, h); lineTo(x + w * 0.75f, 0f); lineTo(x + w * 0.65f, 0f); close() }, ink)
        }
        2 -> repeat(6) { i -> drawCircle(ink, w * (0.16f + i * 0.17f), Offset(w * 0.82f, h * 0.2f), style = Stroke(w * 0.045f)) }
        3 -> { // A block at night, some windows lit.
            val tops = listOf(0.42f, 0.28f, 0.5f, 0.34f, 0.46f)
            tops.forEachIndexed { i, top ->
                drawRect(Color.Black.copy(alpha = 0.26f), Offset(w * i / 5f, h * top), Size(w / 5f - w * 0.012f, h))
                repeat(12) { k -> if ((seed shr (k + i) and 1) == 1) drawRect(Color(0xFFFFE2A0).copy(alpha = 0.5f), Offset(w * (i / 5f + 0.035f + (k % 2) * 0.075f), h * (top + 0.04f + k / 2 * 0.06f)), Size(w * 0.04f, h * 0.026f)) }
            }
        }
        else -> { // A road or a mountain, whichever you see.
            drawCircle(Color.White.copy(alpha = 0.3f), w * 0.09f, Offset(w * 0.74f, h * 0.2f))
            drawPath(Path().apply { moveTo(-w * 0.1f, h); lineTo(w * 0.38f, h * 0.3f); lineTo(w * 0.86f, h); close() }, ink)
            drawPath(Path().apply { moveTo(w * 0.3f, h); lineTo(w * 0.74f, h * 0.42f); lineTo(w * 1.2f, h); close() }, Color.Black.copy(alpha = 0.2f))
        }
    }
}

/** One title on the shelf: all poster, and one line under it. */
@Composable
internal fun PosterTile(item: WatchItemEntity, showFriend: Boolean, modifier: Modifier, label: String? = null, onOpen: () -> Unit) {
    val who = item.recommendedBy.trim()
    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Open", onClick = onOpen)) {
        PosterArt(item, Modifier.fillMaxWidth().aspectRatio(0.68f).clip(RoundedCornerShape(16.dp)), maxSide = 400, text = 15.sp) {
            if (item.status == WatchStatus.FINISHED && item.rating > 0) Text(
                "${item.rating}★", color = Color.Black, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.align(Alignment.TopStart).padding(7.dp).clip(RoundedCornerShape(8.dp)).background(Gold).padding(horizontal = 6.dp, vertical = 1.dp),
            ) else if (item.kind != WatchKind.MOVIE) Icon(
                item.kind.icon, contentDescription = item.kind.label, tint = Color.White,
                modifier = Modifier.align(Alignment.TopStart).padding(7.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).padding(5.dp).size(14.dp),
            )
            brandLogoFor(item.whereTo, item.url)?.let { BrandLogoImage(it, 24.dp, Modifier.align(Alignment.TopEnd).padding(7.dp)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(horizontal = 4.dp).padding(bottom = 6.dp)) {
            if (who.isNotEmpty() && showFriend) FriendAvatar(who, 18.dp)
            Text(
                when {
                    label != null -> label
                    item.status == WatchStatus.FINISHED -> item.finishedEpochDay?.let { dayText(it) } ?: item.kind.done
                    who.isNotEmpty() && showFriend -> who
                    item.runtimeMinutes > 0 && item.kind == WatchKind.MOVIE -> WatchTonight.lengthText(item.runtimeMinutes)
                    else -> agoText(item.createdAtMillis).replaceFirstChar { it.uppercase() }
                },
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Share of it done, 0..1, for anything whose length is known. */
private fun done(item: WatchItemEntity): Float? = when (item.kind) {
    WatchKind.SERIES -> Watchlist.overall(item)?.let { (seen, all) -> seen.toFloat() / all }
        ?: Watchlist.lengthOf(item).takeIf { it > 0 }?.let { (item.episode.toFloat() / it).coerceAtMost(1f) }
    else -> Watchlist.fraction(item)
}

/** Something you're in the middle of, small, for the row above what's next. The plus moves it on. */
@Composable
internal fun ContinueTile(item: WatchItemEntity, onOpen: () -> Unit, onNext: () -> Unit) {
    PosterArt(item, Modifier.width(132.dp).aspectRatio(0.78f).clip(RoundedCornerShape(18.dp)).clickable(onClickLabel = "Open", onClick = onOpen), text = 15.sp) {
        Text(
            if (item.kind == WatchKind.MOVIE) "Halfway" else Watchlist.progress(item), color = Color.White, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1,
            modifier = Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 7.dp, vertical = 3.dp),
        )
        if (item.kind != WatchKind.MOVIE && !Watchlist.caughtUp(item)) Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.align(Alignment.TopEnd).size(48.dp).clickable(onClickLabel = "One more", role = Role.Button, onClick = onNext),
        ) { Icon(Icons.Rounded.Add, contentDescription = "One more of ${item.title}", tint = Color.Black, modifier = Modifier.clip(CircleShape).background(Color.White).padding(5.dp).size(18.dp)) }
        done(item)?.let { Bar(it, Modifier.align(Alignment.BottomStart).fillMaxWidth().height(5.dp)) }
    }
}

@Composable
private fun Bar(share: Float, modifier: Modifier) = Box(modifier.drawBehind {
    drawRect(Color.White.copy(alpha = 0.28f))
    drawRect(Color(0xFFFF4B4B), size = Size(size.width * share, size.height))
})

/** Something you're in the middle of, with where you are said large and the next step one tap away. */
@Composable
internal fun NowCard(item: WatchItemEntity, onOpen: () -> Unit, onLink: () -> Unit, onNext: () -> Unit, onFinish: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onOpen, shape = RoundedCornerShape(24.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            PosterArt(item, Modifier.width(116.dp).heightIn(min = 164.dp).fillMaxHeight(), text = 16.sp) {
                brandLogoFor(item.whereTo, item.url)?.let { BrandLogoImage(it, 24.dp, Modifier.align(Alignment.TopStart).padding(8.dp)) }
                done(item)?.let { Bar(it, Modifier.align(Alignment.BottomStart).fillMaxWidth().height(5.dp)) }
            }
            Column(Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (item.url.isNotBlank()) Icon(
                        Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open link", tint = cs.onSurfaceVariant,
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onLink).padding(6.dp).size(18.dp),
                    )
                }
                Text(
                    if (item.kind == WatchKind.MOVIE) "Partway in" else Watchlist.bookOrGameProgress(item) ?: if (item.kind == WatchKind.SERIES) Watchlist.progress(item) else "Just started",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        when {
                            Watchlist.caughtUp(item) -> "All caught up"
                            item.kind == WatchKind.SERIES -> Watchlist.overall(item)?.let { (seen, all) -> "${all - seen} to go" }
                            else -> Watchlist.leftText(item)
                        },
                        item.touchedEpochDay?.let { "last ${if (item.kind == WatchKind.BOOK) "read" else if (item.kind == WatchKind.GAME) "played" else "watched"} ${dayText(it)}" },
                    ).joinToString(" · ").replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.kind == WatchKind.SERIES && !Watchlist.caughtUp(item)) SmallButton("+1 episode", onClick = onNext)
                    if (item.kind == WatchKind.BOOK || item.kind == WatchKind.GAME) SmallButton(Watchlist.stepLabel(item), onClick = onNext)
                    SmallButton("Finished", filled = item.kind == WatchKind.MOVIE || Watchlist.caughtUp(item), onClick = onFinish)
                }
            }
        }
    }
}

/** What kind of thing, always in sight. Tapping the one you're on goes back to everything. */
@Composable
internal fun KindTabs(counts: Map<WatchKind, Int>, selected: WatchKind?, onPick: (WatchKind?) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        WatchKind.entries.forEach { kind ->
            val on = kind == selected
            Surface(selected = on, onClick = { onPick(if (on) null else kind) }, shape = RoundedCornerShape(18.dp), color = if (on) cs.primaryContainer else cs.surfaceContainerLow, contentColor = if (on) cs.onPrimaryContainer else cs.onSurface, modifier = Modifier.weight(1f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                    Icon(kind.icon, contentDescription = null, modifier = Modifier.size(22.dp))
                    Text(kind.plural, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    Text("${counts[kind] ?: 0} to go", style = MaterialTheme.typography.labelSmall, color = if (on) cs.onPrimaryContainer else cs.onSurfaceVariant)
                }
            }
        }
    }
}

/** The three shelves, as one bar. */
@Composable
internal fun ShelfTabs(counts: Map<WatchStatus, Int>, selected: WatchStatus, onPick: (WatchStatus) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(cs.surfaceContainerHigh).padding(4.dp)) {
        WatchStatus.entries.forEach { status ->
            val on = status == selected
            Surface(selected = on, onClick = { onPick(status) }, shape = CircleShape, color = if (on) cs.inverseSurface else Color.Transparent, contentColor = if (on) cs.inverseOnSurface else cs.onSurfaceVariant, modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 11.dp)) {
                    Text(status.label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                    Spacer(Modifier.width(5.dp))
                    Text("${counts[status] ?: 0}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 1.dp))
                }
            }
        }
    }
}

private val Theatre = Color(0xFF15101F)

/** "What tonight?": how long you have and what you're in the mood for, answered from your own list. */
@Composable
internal fun TonightCard(items: List<WatchItemEntity>, onOpen: (WatchItemEntity) -> Unit, onPlay: (WatchItemEntity) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    if (!open) {
        // One line till it's wanted, so your own shelf is what you see first.
        Surface(onClick = { open = true }, shape = RoundedCornerShape(20.dp), color = Theatre, contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.drawBehind {
                drawRect(Brush.radialGradient(listOf(Color(0xFFFFE9B8).copy(alpha = 0.3f), Color.Transparent), Offset(size.width, 0f), size.width * 0.6f))
            }.padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("What tonight?", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text("Say how long you have, and it picks one", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                }
                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Gold)
            }
        }
        return
    }
    var minutes by rememberSaveable { mutableStateOf<Int?>(null) }
    var mood by rememberSaveable { mutableStateOf<WatchTonight.Mood?>(null) }
    // A different one each day, until you ask for another.
    var turn by rememberSaveable { mutableIntStateOf((com.justtrack.app.ui.sections.today() % 1_000).toInt()) }
    val picks = remember(items, minutes, mood) { WatchTonight.picks(items, minutes, mood) }
    // Guesses are only offered when nothing is a sure fit.
    val pool = picks.filter { it.sure }.ifEmpty { picks }
    val pick = pool.takeIf { it.isNotEmpty() }?.let { it[turn % it.size] }
    Surface(shape = RoundedCornerShape(28.dp), color = Theatre, contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.drawBehind {
                // The projector, from the corner down to the picture.
                drawPath(
                    Path().apply { moveTo(size.width * 0.97f, 0f); lineTo(-size.width * 0.1f, size.height * 0.62f); lineTo(size.width * 0.42f, size.height * 1.05f); close() },
                    Brush.radialGradient(listOf(Color(0xFFFFE9B8).copy(alpha = 0.34f), Color.Transparent), Offset(size.width * 0.97f, 0f), size.width * 1.1f),
                )
            }.padding(vertical = 18.dp),
        ) {
            Text("What tonight?", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(horizontal = 18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ChipLine {
                    listOf(30 to "30 min", 60 to "1 hour", 120 to "2 hours", 180 to "3 hours").forEach { (m, label) -> NightChip(label, minutes == m) { minutes = if (minutes == m) null else m } }
                }
                ChipLine { WatchTonight.Mood.entries.forEach { m -> NightChip(m.label, mood == m) { mood = if (mood == m) null else m } } }
            }
            if (pick == null) {
                Text(
                    "Nothing on your list fits that. Try more time or another mood.",
                    style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                )
            } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(horizontal = 18.dp)) {
                PosterArt(pick.item, Modifier.padding(vertical = 6.dp).rotate(-3f).width(108.dp).aspectRatio(0.68f).clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "Open") { onOpen(pick.item) }, text = 15.sp) {
                    brandLogoFor(pick.item.whereTo, pick.item.url)?.let { BrandLogoImage(it, 24.dp, Modifier.align(Alignment.TopEnd).padding(7.dp)) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    Text(pick.item.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), maxLines = 3, overflow = TextOverflow.Ellipsis)
                    val who = pick.item.recommendedBy.trim()
                    Text(
                        listOfNotNull(pick.why.ifBlank { null } ?: pick.item.kind.label, who.ifBlank { null }?.let { "$it told you ${agoText(pick.item.createdAtMillis)}" }).joinToString("\n"),
                        style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f),
                    )
                    if (!pick.sure) Text("A guess: its length or mood isn't filled in", style = MaterialTheme.typography.labelMedium, color = Gold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { onPlay(pick.item) }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Theatre), contentPadding = PaddingValues(start = 14.dp, end = 18.dp)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (pick.item.status == WatchStatus.STARTED) "Carry on" else "Start")
                        }
                        if (pool.size > 1) IconButton(onClick = { turn = (turn + 1 + (0 until pool.size - 1).random()) % 1_000_000 }) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = "Another one", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChipLine(content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp)) { content() }
}

@Composable
private fun NightChip(text: String, on: Boolean, onClick: () -> Unit) {
    Surface(
        selected = on, onClick = onClick, shape = CircleShape, color = if (on) Gold else Color.White.copy(alpha = 0.12f), contentColor = if (on) Color.Black else Color.White,
        border = if (on) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) }
}

/** Every title in a reel or a post at once: it goes to an AI as a prompt, and its answer comes back as a list to tick. */
@Composable
internal fun WatchReelSheet(
    link: String,
    known: List<WatchItemEntity>,
    onDismiss: () -> Unit,
    onSave: (List<WatchItemEntity>) -> Unit,
    answer: String? = null,
    onTypeIt: (() -> Unit)? = null,
    /** Offers "Picks for me" too, starting with this kind. */
    picksFor: WatchKind? = null,
    header: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    var url by rememberSaveable { mutableStateOf(link) }
    var caption by rememberSaveable { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf(answer?.let { WatchAi.readAll(it, link) }.orEmpty()) }
    // The ones you already have start unticked: nothing goes in twice.
    fun have(list: List<WatchItemEntity>) = list.indices.filter { Watchlist.sameTitle(known, list[it].title, list[it].kind) != null }.toSet()
    var skip by remember { mutableStateOf(have(found)) }

    if (found.isNotEmpty()) {
        EditorSheet(if (found.size == 1) "Found it" else "Found ${found.size} titles", onDismiss) {
            found.forEachIndexed { i, item ->
                val on = i !in skip
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.toggleable(on, role = Role.Checkbox) { skip = if (on) skip + i else skip - i }.padding(10.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.width(44.dp).aspectRatio(0.7f).clip(RoundedCornerShape(10.dp)).background(posterBrush(item.title))) {
                            Icon(item.kind.icon, contentDescription = item.kind.label, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull(item.year.takeIf { it > 0 }?.toString(), item.genres.ifBlank { null }, item.whereTo.ifBlank { null }).joinToString(" · ").ifEmpty { item.kind.label },
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            if (Watchlist.sameTitle(known, item.title, item.kind) != null) Text("Already on your list", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(8.dp))
                    }
                }
            }
            val count = found.size - skip.size
            Button(
                enabled = count > 0, onClick = { onSave(found.filterIndexed { i, _ -> i !in skip }) },
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text(if (count == 1) "Add this one" else "Add $count titles") }
        }
        return
    }
    var picks by rememberSaveable { mutableStateOf(false) }
    var kind by rememberSaveable { mutableStateOf(picksFor ?: WatchKind.MOVIE) }
    var mood by rememberSaveable { mutableStateOf("") }
    EditorSheet(if (picksFor == null) "Everything in a reel" else "Add with an AI", onDismiss) {
        header?.invoke()
        if (picksFor != null) Choices(listOf(false, true), picks, { if (it) "Picks for me" else "From a reel or post" }) { picks = it; note = null }
        if (picks) {
            Text("Five to try, going by what you've rated. You choose which ones to keep.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Choices(WatchKind.entries, kind, { it.plural }) { kind = it }
            Field(mood, { mood = it.take(200) }, "In the mood for (optional)", placeholder = "Something short and funny")
            FieldLabel("Send it to an AI, copy its whole answer, then paste it here")
            AskAi(prompt = { WatchAi.picksPrompt(known, kind, mood) }, onAsked = { note = null }, note = note) { copied ->
                val got = WatchAi.readAll(copied)
                if (got.isEmpty()) note = "No titles in what you copied. Copy the AI's whole answer, then tap Paste again." else { found = got; skip = have(got) }
            }
            return@EditorSheet
        }
        Text("\"10 thrillers you missed\" becomes ten posters on your list.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Field(url, { url = it.trim() }, "Link", placeholder = "https://www.instagram.com/reel/…")
        Field(caption, { caption = it }, "Caption (optional)", singleLine = false, hint = "Some AIs can't open Instagram. Pasting the caption helps.")
        FieldLabel("Send it to an AI, copy its whole answer, then paste it here")
        AskAi(
            prompt = { WatchAi.reelPrompt(url, caption) },
            onAsked = { note = null },
            enabled = url.isNotBlank() || caption.isNotBlank(),
            note = note,
        ) { copied ->
            val got = WatchAi.readAll(copied, url)
            if (got.isEmpty()) note = "No titles in what you copied. If the AI couldn't open the reel, send it a screenshot in the same chat, then copy the new answer."
            else { found = got; skip = have(got) }
        }
        onTypeIt?.let { SmallButton("Type one myself", filled = false, onClick = it) }
    }
}
