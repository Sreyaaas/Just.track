package com.justtrack.app.ui.watchlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.domain.WatchAi
import com.justtrack.app.ui.bills.Assistant
import com.justtrack.app.ui.bills.openAssistant
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel

internal object WatchFacts {
    fun any(i: WatchItemEntity) = i.year > 0 || i.runtimeMinutes > 0 || listOf(i.genres, i.language, i.castNames, i.synopsis, i.scores, i.ageRating, i.vibe, i.similar, i.awards, i.trivia).any { it.isNotBlank() }
    fun list(text: String) = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    fun runtime(min: Int) = if (min >= 60) "${min / 60}h ${min % 60}m".removeSuffix(" 0m") else "${min}m"
}

/** Type a name, pick an AI: it answers with the year, cast, scores and the rest, and Paste fills them in. */
@Composable
internal fun AskAiCard(name: String, kind: WatchKind, filled: Boolean, note: String?, onPaste: () -> Unit) {
    val context = LocalContext.current
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (filled) "Filled in by AI. Ask again to refresh" else "Fill the rest in with an AI", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
            }
            if (name.isBlank()) {
                Text("Type the name above, then pick an AI. It answers with the year, cast, scores, where to watch, the mood, what's like it and a fun fact.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Assistant.entries.forEach { ai ->
                        Surface(
                            onClick = { openAssistant(context, ai, WatchAi.prompt(name, kind), toast = "Asked ${ai.label}. Copy its whole answer, then come back and tap Paste") },
                            shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.weight(1f),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                                com.justtrack.app.ui.chats.AiAppLogo(ai.app, 22.dp)
                                Spacer(Modifier.width(6.dp))
                                Text(ai.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                        }
                    }
                }
                FilledTonalButton(onClick = onPaste, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.ContentPaste, null, Modifier.size(16.dp)); Spacer(Modifier.width(8.dp)); Text("Paste its answer")
                }
            }
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
    }
}

/** The details, folded away until there's something in them. */
@Composable
internal fun MoreAboutIt(item: WatchItemEntity, kind: WatchKind, open: Boolean, onToggle: () -> Unit, onChange: (WatchItemEntity) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onToggle).padding(vertical = 6.dp)) {
            Text("More about it", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
            Text(if (open) "" else "Year, cast, scores…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
        }
        if (!open) return@Column
        val watchable = kind == WatchKind.MOVIE || kind == WatchKind.SERIES
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(if (item.year > 0) item.year.toString() else "", { v -> onChange(item.copy(year = v.filter { it.isDigit() }.take(4).toIntOrNull() ?: 0)) }, "Year", number = true, modifier = Modifier.weight(1f))
            if (watchable) Field(if (item.runtimeMinutes > 0) item.runtimeMinutes.toString() else "", { v -> onChange(item.copy(runtimeMinutes = v.filter { it.isDigit() }.take(3).toIntOrNull() ?: 0)) },
                if (kind == WatchKind.SERIES) "Minutes an episode" else "Minutes", number = true, modifier = Modifier.weight(1f))
            Field(item.ageRating, { onChange(item.copy(ageRating = it.take(30))) }, "Age rating", placeholder = "U/A 13+", modifier = Modifier.weight(1f))
        }
        Field(item.genres, { onChange(item.copy(genres = it.take(80))) }, "Genres", capitals = KeyboardCapitalization.Words, placeholder = "Drama, Romance")
        Field(item.language, { onChange(item.copy(language = it.take(40))) }, "Language", capitals = KeyboardCapitalization.Words)
        Field(item.castNames, { onChange(item.copy(castNames = it.take(200))) }, when (kind) { WatchKind.BOOK -> "Narrator"; WatchKind.GAME -> "Voice cast"; else -> "Cast" }, capitals = KeyboardCapitalization.Words)
        Field(item.synopsis, { onChange(item.copy(synopsis = it.take(600))) }, "What it's about", singleLine = false)
        Field(item.scores, { onChange(item.copy(scores = it.take(120))) }, "Scores", placeholder = "IMDb 8.4 · RT 96%")
        Field(item.vibe, { onChange(item.copy(vibe = it.take(80))) }, "Vibe", placeholder = "slow, tender, bittersweet")
        Field(item.similar, { onChange(item.copy(similar = it.take(160))) }, "If you liked", capitals = KeyboardCapitalization.Words)
        Field(item.awards, { onChange(item.copy(awards = it.take(160))) }, "Awards")
        Field(item.trivia, { onChange(item.copy(trivia = it.take(300))) }, "Fun fact", singleLine = false)
    }
}

/** On the detail page: the facts as a strip, the vibe as chips, then the story, cast and the fun fact. */
@Composable
internal fun FactsBlock(item: WatchItemEntity) {
    if (!WatchFacts.any(item)) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        val strip = listOfNotNull(
            item.year.takeIf { it > 0 }?.toString(),
            item.runtimeMinutes.takeIf { it > 0 }?.let { WatchFacts.runtime(it) + if (item.kind == WatchKind.SERIES) " an episode" else "" },
            item.language.ifBlank { null },
            item.ageRating.ifBlank { null },
        )
        if (strip.isNotEmpty()) Text(strip.joinToString("  ·  "), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val chips = WatchFacts.list(item.genres) + WatchFacts.list(item.vibe)
        if (chips.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            WatchFacts.list(item.genres).forEach { Pill(it, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer) }
            WatchFacts.list(item.vibe).forEach { Pill(it, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer) }
        }
        if (item.scores.isNotBlank()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            item.scores.split('·', '|', ';').map { it.trim() }.filter { it.isNotEmpty() }.forEach { score ->
                val num = Regex("[\\d.]+%?(/\\d+)?$").find(score)?.value
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(num ?: score, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black))
                        if (num != null) Text(score.removeSuffix(num).trim(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (item.synopsis.isNotBlank()) Text(item.synopsis, style = MaterialTheme.typography.bodyMedium)
        if (item.castNames.isNotBlank()) Labelled(if (item.kind == WatchKind.BOOK) "Narrated by" else "With", item.castNames)
        if (item.similar.isNotBlank()) Labelled("If you liked", item.similar)
        if (item.awards.isNotBlank()) Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.EmojiEvents, null, tint = androidx.compose.ui.graphics.Color(0xFFE0A100), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp)); Text(item.awards, style = MaterialTheme.typography.bodySmall)
        }
        if (item.trivia.isNotBlank()) Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)).padding(12.dp),
        ) {
            Icon(Icons.Rounded.Lightbulb, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(item.trivia, style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic))
        }
    }
}

@Composable
private fun Pill(text: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color) =
    Text(text, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp))

@Composable
private fun Labelled(label: String, value: String) = Column {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.bodyMedium)
}
