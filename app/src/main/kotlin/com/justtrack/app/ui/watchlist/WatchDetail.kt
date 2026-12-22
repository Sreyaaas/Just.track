package com.justtrack.app.ui.watchlist

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.WatchStatus
import com.justtrack.app.domain.RecommendMessages
import com.justtrack.app.domain.Watchlist
import com.justtrack.app.ui.components.BrandLogoImage
import com.justtrack.app.ui.components.brandLogoFor
import com.justtrack.app.ui.places.openLink
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.today
import kotlin.random.Random

/** The title being recommended, from anywhere on the page; [RecommendHost] shows the sheet for it. */
internal object RecommendTarget {
    var item by mutableStateOf<WatchItemEntity?>(null)
}

/** Opens the recommend sheet: pick a tone, shuffle, edit, then send to WhatsApp or anywhere else. */
internal fun recommend(@Suppress("UNUSED_PARAMETER") context: Context, item: WatchItemEntity) {
    RecommendTarget.item = item
}

private fun send(context: Context, text: String, whatsApp: Boolean, card: WatchItemEntity? = null) {
    if (card != null) {
        val picture = runCatching { WatchPicture.draw(context, card) }.getOrNull()
        if (picture != null) return com.justtrack.app.ui.ShareCards.share(context, picture, "recommend", caption = text, title = "Recommend", pkg = if (whatsApp) "com.whatsapp" else null)
    }
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    val opened = whatsApp && runCatching { context.startActivity(Intent(intent).setPackage("com.whatsapp")) }.isSuccess
    if (!opened) runCatching { context.startActivity(Intent.createChooser(intent, "Recommend")) }
}

private val toneEmoji = mapOf(
    RecommendMessages.Tone.SIMPLE to "💬", RecommendMessages.Tone.FUNNY to "😂", RecommendMessages.Tone.FILMY to "🎬",
    RecommendMessages.Tone.DRAMA to "🎭", RecommendMessages.Tone.HYPE to "🔥", RecommendMessages.Tone.CRITIC to "🧐",
)

/** The recommend sheet: the title up top, a tone, the message as it'll look in the chat, and where to send it. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun RecommendHost() {
    val item = RecommendTarget.item ?: return
    val context = LocalContext.current
    var tone by remember(item.id) { mutableStateOf(RecommendMessages.Tone.FUNNY) }
    var pick by remember(item.id) { mutableIntStateOf(Random.nextInt(100)) }
    var typed by remember(item.id) { mutableStateOf<String?>(null) }
    var editing by remember(item.id) { mutableStateOf(false) }
    var withCard by remember { mutableStateOf(true) }
    val message = typed ?: RecommendMessages.message(item, tone, pick)
    val close = { RecommendTarget.item = null }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            // Header: what's being recommended.
            Row(verticalAlignment = Alignment.CenterVertically) {
                val poster = rememberPoster(item, maxSide = 300)
                Box(
                    Modifier.width(52.dp).aspectRatio(0.7f).clip(RoundedCornerShape(10.dp)).background(posterBrush(item.title)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (poster != null) Image(poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                    else Text(item.title.trim().take(1).uppercase(), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Recommend", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(item.title.trim(), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (item.whereTo.isNotBlank() || item.rating > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            brandLogoFor(item.whereTo, item.url)?.let { BrandLogoImage(it, 16.dp); Spacer(Modifier.width(6.dp)) }
                            Text(
                                listOfNotNull(item.whereTo.trim().ifBlank { null }, item.rating.takeIf { it > 0 }?.let { "★".repeat(it) }).joinToString("  ·  "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Tone: wraps onto a second line instead of hiding off the edge.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tone", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RecommendMessages.Tone.entries.forEach { option ->
                        FilterChip(
                            selected = typed == null && option == tone,
                            onClick = { tone = option; pick = Random.nextInt(100); typed = null; editing = false },
                            label = { Text("${toneEmoji[option].orEmpty()}  ${option.label}") },
                        )
                    }
                }
            }

            // The message, the way the friend will see it.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Message", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    if (!editing && RecommendMessages.count(tone) > 1) {
                        TextButton(onClick = { pick++; typed = null }) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Another")
                        }
                    }
                    TextButton(onClick = { if (editing) editing = false else { typed = message; editing = true } }) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (editing) "Done" else "Edit")
                    }
                }
                if (editing) {
                    OutlinedTextField(
                        value = message,
                        onValueChange = { typed = it.take(1000) },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .padding(16.dp),
                    ) {
                        Box(
                            Modifier
                                .align(Alignment.CenterEnd)
                                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp))
                                .background(Color(0xFF005C4B))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(message, style = MaterialTheme.typography.bodyLarge, color = Color.White)
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("With a picture card", style = MaterialTheme.typography.bodyLarge)
                    Text("The poster, where it's on and your stars", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                androidx.compose.material3.Switch(checked = withCard, onCheckedChange = { withCard = it })
            }
            Button(
                onClick = { send(context, message, whatsApp = true, card = item.takeIf { withCard }); close() },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366), contentColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Send on WhatsApp", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            }
            OutlinedButton(
                onClick = { send(context, message, whatsApp = false, card = item.takeIf { withCard }); close() },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Other apps")
            }
        }
    }
}

/** What you see when you tap a title: the poster big, everything about it, and the next step. Changes are in the ⋮ menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WatchDetail(
    item: WatchItemEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSave: (WatchItemEntity) -> Unit,
    onFinish: () -> Unit,
    outings: List<com.justtrack.app.data.local.TransactionDetailRow> = emptyList(),
    onWatchedWith: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                PosterArt(item, Modifier.width(128.dp).aspectRatio(0.7f).clip(RoundedCornerShape(18.dp)))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(item.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "More") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; onEdit() })
                                if (onWatchedWith != null) DropdownMenuItem(text = { Text("Watched with… (split)") }, leadingIcon = { Icon(Icons.Rounded.Groups, null) }, onClick = { menu = false; onWatchedWith() })
                                DropdownMenuItem(text = { Text("Recommend") }, leadingIcon = { Icon(Icons.Rounded.Share, null) }, onClick = { menu = false; recommend(context, item) })
                                if (item.url.isNotBlank()) DropdownMenuItem(text = { Text("Open link") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) }, onClick = { menu = false; openLink(context, item.url) })
                                DropdownMenuItem(
                                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = { menu = false; onDelete() },
                                )
                            }
                        }
                    }
                    Text(
                        listOfNotNull(
                            if (item.status == WatchStatus.STARTED) Watchlist.progress(item) else item.kind.label,
                            item.creator.ifBlank { null }?.let { (if (item.kind == WatchKind.BOOK) "by " else "") + it },
                            item.format.ifBlank { null },
                            when (item.status) {
                                WatchStatus.WAITING -> "Up next"
                                WatchStatus.STARTED -> "In progress"
                                WatchStatus.FINISHED -> item.finishedEpochDay?.let { "Finished ${dayText(it)}" } ?: "Finished"
                            },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (item.whereTo.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            brandLogoFor(item.whereTo, item.url)?.let { BrandLogoImage(it, 22.dp); Spacer(Modifier.width(8.dp)) }
                            Text(item.whereTo.trim(), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (item.rating > 0) Text("★".repeat(item.rating) + "☆".repeat(5 - item.rating), color = Color(0xFFF5B400), style = MaterialTheme.typography.titleMedium)
                }
            }
            val who = item.recommendedBy.trim()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp),
            ) {
                Text(
                    if (who.isNotEmpty()) "$who recommended it ${agoText(item.createdAtMillis)}" else "You added it ${agoText(item.createdAtMillis)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    modifier = Modifier.weight(1f),
                )
                Text(dayText(java.time.Instant.ofEpochMilli(item.createdAtMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FactsBlock(item)
            if (item.notes.isNotBlank()) {
                Text("“${item.notes.trim()}”", style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic))
            }
            if ((item.kind == WatchKind.BOOK || item.kind == WatchKind.GAME) && item.status == WatchStatus.STARTED) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        Watchlist.bookOrGameProgress(item) ?: (if (item.kind == WatchKind.BOOK) "Set the page you're on in Edit" else "Log hours as you play"),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Watchlist.fraction(item)?.let { f ->
                        androidx.compose.material3.LinearProgressIndicator(progress = { f }, drawStopIndicator = {}, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)))
                        Text(
                            listOfNotNull("${(f * 100).toInt()}%", Watchlist.leftText(item)).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (item.kind == WatchKind.SERIES && item.status == WatchStatus.STARTED) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(Watchlist.progress(item), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        val len = Watchlist.lengthOf(item)
                        val all = Watchlist.overall(item)
                        Text(
                            when {
                                Watchlist.caughtUp(item) -> "All caught up · ${Watchlist.seasonCount(item)} seasons"
                                Watchlist.seasonDone(item) -> "Season ${item.season} done"
                                len > 0 -> "${len - item.episode} left this season" + (all?.let { " · ${it.first} of ${it.second} in all" } ?: "")
                                else -> "Add each season's episodes in Edit, and +1 moves on by itself"
                            },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    androidx.compose.material3.TextButton(onClick = { onSave(Watchlist.nextSeason(item, today())) }) { Text("Next season") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                when (item.status) {
                    WatchStatus.WAITING -> Button(onClick = { onSave(Watchlist.start(item, today())); onDismiss() }, modifier = Modifier.weight(1f)) { Text("Start") }
                    WatchStatus.STARTED -> {
                        if (item.kind == WatchKind.SERIES) Button(onClick = { onSave(Watchlist.nextEpisode(item, today())) }, modifier = Modifier.weight(1f)) {
                            Text(if (Watchlist.seasonDone(item) && !Watchlist.caughtUp(item)) "+1 · season ${item.season + 1}" else "+1 episode")
                        }
                        if (item.kind == WatchKind.BOOK || item.kind == WatchKind.GAME) Button(onClick = { onSave(Watchlist.step(item, today())) }, modifier = Modifier.weight(1f)) {
                            Text(Watchlist.stepLabel(item))
                        }
                        FilledTonalButton(onClick = onFinish, modifier = Modifier.weight(1f)) { Text("Finished") }
                    }
                    WatchStatus.FINISHED -> Button(onClick = { recommend(context, item) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Recommend")
                    }
                }
                if (item.status != WatchStatus.FINISHED) {
                    OutlinedButton(onClick = { recommend(context, item) }) { Icon(Icons.Rounded.Share, contentDescription = "Recommend", modifier = Modifier.size(18.dp)) }
                }
            }
            // Only once there's something behind you to be reminded of.
            if (item.status == WatchStatus.STARTED) com.justtrack.app.domain.WatchAi.upTo(item)?.let { at ->
                var asking by remember(item.id) { mutableStateOf(false) }
                androidx.compose.material3.Surface(onClick = { asking = !asking }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                        Text("Where was I?", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text("The story so far, up to $at and not a word further.", style = MaterialTheme.typography.bodyMedium)
                        if (asking) com.justtrack.app.ui.sections.AskAi(prompt = { com.justtrack.app.domain.WatchAi.catchUpPrompt(item).orEmpty() }, toast = "Asked. Send it, and read the recap there")
                    }
                }
            }
            if (onWatchedWith != null && (item.kind == WatchKind.MOVIE || outings.isNotEmpty())) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (outings.isEmpty()) "At the cinema" else "Cinema trips · ${outings.size}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onWatchedWith) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Watched with…")
                        }
                    }
                    if (outings.isEmpty()) {
                        Text(
                            "Went with friends? Split the tickets, snacks and fees from District, BookMyShow or PVR. Their shares go to Settle up.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    outings.forEach { OutingRow(it) }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

