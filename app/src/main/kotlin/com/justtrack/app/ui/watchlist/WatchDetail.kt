package com.justtrack.app.ui.watchlist

import com.justtrack.app.ui.components.sheetScroll
import com.justtrack.app.ui.components.ModalBottomSheet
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
            modifier = Modifier.sheetScroll().padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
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

