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

private fun send(context: Context, text: String, whatsApp: Boolean) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    val opened = whatsApp && runCatching { context.startActivity(Intent(intent).setPackage("com.whatsapp")) }.isSuccess
    if (!opened) runCatching { context.startActivity(Intent.createChooser(intent, "Recommend")) }
}

@Composable
internal fun RecommendHost() {
    val item = RecommendTarget.item ?: return
    val context = LocalContext.current
    var tone by remember(item.id) { mutableStateOf(RecommendMessages.Tone.FUNNY) }
    var pick by remember(item.id) { mutableIntStateOf(Random.nextInt(100)) }
    var typed by remember(item.id) { mutableStateOf<String?>(null) }
    val message = typed ?: RecommendMessages.message(item, tone, pick)
    AlertDialog(
        onDismissRequest = { RecommendTarget.item = null },
        title = { Text("Recommend ${item.title.trim()}", maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                        RecommendMessages.Tone.entries.forEach { option ->
                            FilterChip(
                                selected = typed == null && option == tone,
                                onClick = { tone = option; pick = Random.nextInt(100); typed = null },
                                label = { Text(option.label) },
                            )
                        }
                    }
                    if (RecommendMessages.count(tone) > 1) {
                        FilledTonalIconButton(onClick = { pick++; typed = null }) { Icon(Icons.Rounded.Shuffle, contentDescription = "Another message") }
                    }
                }
                OutlinedTextField(
                    value = message,
                    onValueChange = { typed = it.take(1000) },
                    label = { Text("Message") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { send(context, message, whatsApp = true); RecommendTarget.item = null }) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("WhatsApp")
            }
        },
        dismissButton = {
            TextButton(onClick = { send(context, message, whatsApp = false); RecommendTarget.item = null }) { Text("Other apps") }
        },
    )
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
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                val poster = rememberPoster(item)
                Box(
                    Modifier.width(120.dp).aspectRatio(0.7f).clip(RoundedCornerShape(16.dp)).background(posterBrush(item.title)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (poster != null) Image(poster, contentDescription = "Poster", contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                    else Text(item.title.trim().take(1).uppercase(), style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Black), color = Color.White.copy(alpha = 0.9f))
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(item.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "More") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; onEdit() })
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
            if (item.notes.isNotBlank()) {
                Text("“${item.notes.trim()}”", style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                when (item.status) {
                    WatchStatus.WAITING -> Button(onClick = { onSave(Watchlist.start(item, today())); onDismiss() }, modifier = Modifier.weight(1f)) { Text("Start") }
                    WatchStatus.STARTED -> {
                        if (item.kind == WatchKind.SERIES) Button(onClick = { onSave(Watchlist.nextEpisode(item, today())) }, modifier = Modifier.weight(1f)) { Text("+1 episode") }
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
            Spacer(Modifier.height(4.dp))
        }
    }
}

