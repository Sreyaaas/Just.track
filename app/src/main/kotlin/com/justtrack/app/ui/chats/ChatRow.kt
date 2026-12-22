package com.justtrack.app.ui.chats

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.domain.AiApp
import com.justtrack.app.domain.ChatGist
import com.justtrack.app.ui.bills.clipboard
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.GroupTitle
import java.time.LocalDate
import java.time.LocalDateTime

/** Where a chat sits on the page. */
internal enum class ChatGroup(val title: String) { DUE("Come back to these"), PINNED("Pinned"), WEEK("This week"), EARLIER("Earlier") }

internal fun groupOf(chat: SavedChatEntity, today: LocalDate = LocalDate.now()): ChatGroup = when {
    chat.remindAtMillis != null && chat.remindedAtMillis != null -> ChatGroup.DUE
    chat.isPinned -> ChatGroup.PINNED
    localTime(chat.createdAtMillis).toLocalDate() > today.minusDays(7) -> ChatGroup.WEEK
    else -> ChatGroup.EARLIER
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatRow(
    chat: SavedChatEntity, onOpen: () -> Unit, onEdit: () -> Unit, onSumUp: () -> Unit, onTogglePin: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val due = groupOf(chat) == ChatGroup.DUE
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onOpen, onLongClick = { menu = true }, onClickLabel = "Open in ${sourceName(chat)}", onLongClickLabel = "More")
            .padding(vertical = 10.dp),
    ) {
        AiAppLogo(AiApp.fromUrl(chat.url), 40.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(chat.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${sourceName(chat)}  ·  ", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
                Text(savedAgo(chat.createdAtMillis), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
            }
            if (chat.notes.isNotBlank()) Text(chat.notes.replace(Regex("\\s*\\n+\\s*"), " "), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            if (!due) chat.remindAtMillis?.let { at ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                    Icon(Icons.Rounded.NotificationsNone, contentDescription = null, tint = cs.primary, modifier = Modifier.size(14.dp))
                    Text(describeReminder(localTime(at), LocalDateTime.now()), style = MaterialTheme.typography.bodySmall, color = cs.primary, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "More for ${chat.title}", tint = cs.onSurfaceVariant) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                MenuAction("Open", Icons.AutoMirrored.Rounded.OpenInNew) { menu = false; onOpen() }
                MenuAction("Sum it up", Icons.Rounded.AutoAwesome) { menu = false; onSumUp() }
                MenuAction("Edit", Icons.Rounded.Edit) { menu = false; onEdit() }
                MenuAction(if (chat.isPinned) "Unpin" else "Pin to top", Icons.Rounded.PushPin) { menu = false; onTogglePin() }
                MenuAction("Share link", Icons.Rounded.Share) { menu = false; onShare() }
                MenuAction("Delete", Icons.Rounded.DeleteOutline) { menu = false; onDelete() }
            }
        }
    }
}

/** The chat sums itself up: the question is copied, the chat opens, and its answer comes back as a note and to-dos. */
@Composable
internal fun SumUpSheet(chat: SavedChatEntity, onOpen: () -> Unit, onDismiss: () -> Unit, onSave: (SavedChatEntity, List<String>) -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var found by remember { mutableStateOf<ChatGist?>(null) }
    var off by remember { mutableStateOf(emptySet<String>()) }
    var problem by remember { mutableStateOf<String?>(null) }
    EditorSheet(if (found == null) "Sum it up" else "What it came to", onDismiss, onSave = found?.let { g -> { onSave(chat.copy(notes = g.into(chat.notes)), g.todos.filter { it !in off }) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AiAppLogo(AiApp.fromUrl(chat.url), 36.dp)
            Text(chat.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp))
        }
        val g = found
        if (g == null) {
            Text(
                "The chat knows what was said, so ask it. The question gets copied and the chat opens: paste, send, copy the answer and come back. You get a short note here and your to-dos in Lists.",
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
            )
            FilledTonalButton(
                onClick = {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Sum up", ChatGist.prompt))
                    Toast.makeText(context, "Question copied. Paste it in the chat and send", Toast.LENGTH_LONG).show()
                    onOpen()
                },
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Copy the question and open the chat")
            }
            Button(
                onClick = {
                    found = ChatGist.read(clipboard(context))
                    problem = if (found == null) "That isn't the chat's answer yet. Copy the whole answer, then tap Paste." else null
                },
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Paste its answer")
            }
            problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error) }
            return@EditorSheet
        }
        Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(g.gist, style = MaterialTheme.typography.bodyLarge)
                if (g.topic.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("#${g.topic}", style = MaterialTheme.typography.bodyMedium, color = cs.primary)
                }
            }
        }
        if (g.todos.isNotEmpty()) Column {
            GroupTitle("Put these in Lists")
            g.todos.forEach { t ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { off = if (t in off) off - t else off + t }.padding(vertical = 8.dp)) {
                    Checkbox(checked = t !in off, onCheckedChange = null, modifier = Modifier.padding(horizontal = 8.dp))
                    Text(t, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}
