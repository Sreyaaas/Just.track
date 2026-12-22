package com.justtrack.app.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Something put away. [lost] says what goes with it when it's deleted for good. */
internal class Archived(
    val key: Any,
    val title: String,
    val about: String,
    val lost: String,
    val onRestore: () -> Unit,
    val onDelete: () -> Unit,
    val picture: (@Composable () -> Unit)? = null,
)

/** The last question before something is gone. */
@Composable
internal fun ConfirmDelete(title: String, text: String, onDismiss: () -> Unit, confirm: String = "Delete for good", onDelete: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton(onClick = { onDismiss(); onDelete() }) { Text(confirm, color = MaterialTheme.colorScheme.error) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Keep it") } },
)

/** What was put away: bring it back, or delete it for good after one more question. */
@Composable
internal fun ArchiveSheet(items: List<Archived>, onDismiss: () -> Unit) {
    var deleting by remember { mutableStateOf<Archived?>(null) }
    deleting?.let { item -> ConfirmDelete("Delete ${item.title}?", "${item.lost} This can't be undone.", { deleting = null }, onDelete = item.onDelete) }
    EditorSheet("Archive", onDismiss) {
        if (items.isEmpty()) Text("Nothing in here.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        items.forEach { item ->
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)) {
                    item.picture?.let { Box { it() } }
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (item.about.isNotEmpty()) Text(item.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = item.onRestore) { Text("Bring back") }
                    IconButton(onClick = { deleting = item }) { Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete ${item.title} for good", tint = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

/** The quiet way into the archive at the end of a page. */
@Composable
internal fun ArchiveLink(count: Int, onOpen: () -> Unit) {
    if (count > 0) TextButton(onClick = onOpen) { Text("Archive ($count)") }
}
