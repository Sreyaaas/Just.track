package com.justtrack.app.ui.watchlist

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * A series' seasons, one line each with how many episodes it has. While watching, tap a season to say you're
 * on it, and set the last episode seen with − and +. With the lengths in, +1 episode moves on by itself.
 */
@Composable
internal fun SeasonsEditor(
    lengths: SnapshotStateList<String>,
    current: Int,
    onCurrent: (Int) -> Unit,
    episode: String,
    onEpisode: (String) -> Unit,
    watching: Boolean,
) {
    val count = maxOf(lengths.size, current, 1)
    while (lengths.size < count) lengths.add("")
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Seasons", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        Text(
            if (watching) "Tap the season you're on. Add how many episodes each has, and +1 episode moves to the next season by itself."
            else "How many episodes each has, if you know. Optional.",
            style = MaterialTheme.typography.bodySmall, color = muted,
        )
        lengths.forEachIndexed { i, len ->
            val n = i + 1
            val on = watching && n == current
            val seen = watching && n < current
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (on) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .then(if (on) Modifier.border(1.5.dp, accent, RoundedCornerShape(16.dp)) else Modifier)
                    .clickable(enabled = watching) { onCurrent(n) }
                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp).clip(CircleShape).background(if (on || seen) accent else MaterialTheme.colorScheme.surfaceContainerHighest)) {
                    if (seen) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                    else Text("S$n", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = if (on) MaterialTheme.colorScheme.onPrimary else muted)
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("Season $n", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                    val episodes = len.toIntOrNull() ?: 0
                    Text(
                        when {
                            on && episodes > 0 -> "Watching · ${(episode.toIntOrNull() ?: 0).coerceAtMost(episodes)} of $episodes seen"
                            on -> "Watching"
                            seen -> "Seen"
                            episodes > 0 -> "$episodes episodes"
                            else -> "Episodes not known"
                        },
                        style = MaterialTheme.typography.bodySmall, color = if (on) accent else muted,
                    )
                }
                OutlinedTextField(
                    value = len,
                    onValueChange = { v -> lengths[i] = v.filter { it.isDigit() }.take(4) },
                    placeholder = { Text("–", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                    label = { Text("Eps") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
                    modifier = Modifier.width(84.dp),
                )
                if (n == lengths.size && n > 1 && n > current) {
                    IconButton(onClick = { lengths.removeAt(i) }) { Icon(Icons.Rounded.Close, contentDescription = "Remove season $n", tint = muted) }
                } else Spacer(Modifier.width(8.dp))
            }
        }
        TextButton(onClick = { lengths.add("") }) {
            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Add season")
        }
        if (watching) {
            val total = lengths.getOrNull(current - 1)?.toIntOrNull() ?: 0
            val seen = episode.toIntOrNull() ?: 0
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Last episode seen", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                    Text("In season $current" + if (total > 0) ", of $total" else "", style = MaterialTheme.typography.bodySmall, color = muted)
                }
                FilledTonalIconButton(onClick = { onEpisode((seen - 1).coerceAtLeast(0).let { if (it == 0) "" else it.toString() }) }, enabled = seen > 0) {
                    Icon(Icons.Rounded.Remove, contentDescription = "One less")
                }
                Text(if (seen == 0) "–" else seen.toString(), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.width(56.dp))
                FilledTonalIconButton(onClick = { onEpisode((seen + 1).let { if (total > 0) it.coerceAtMost(total) else it }.toString()) }) {
                    Icon(Icons.Rounded.Add, contentDescription = "One more")
                }
            }
        }
    }
}
