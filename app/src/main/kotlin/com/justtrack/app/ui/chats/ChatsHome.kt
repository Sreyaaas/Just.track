package com.justtrack.app.ui.chats

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.domain.AiApp
import com.justtrack.app.domain.ChatPrompts
import com.justtrack.app.domain.SettleReminderTimes
import com.justtrack.app.ui.components.ReminderPicker
import com.justtrack.app.ui.sections.AskAi
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.bleed
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toKotlinLocalDateTime

internal fun SavedChatEntity.kept() = ChatPrompts.Kept(title, notes, url, sourceName(this))

/** The chat worth going back to first: one whose reminder came, else the last one opened. */
internal fun List<SavedChatEntity>.toCarryOn(): SavedChatEntity? =
    filter { it.remindedAtMillis != null && it.remindAtMillis != null }.maxByOrNull { it.remindedAtMillis ?: 0L } ?: filter { it.lastOpenedAtMillis != null }.maxByOrNull { it.lastOpenedAtMillis ?: 0L }

/** Every AI you've kept a chat from, by its logo. Tap one to see only its chats. */
@Composable
internal fun AppBubbles(apps: List<Pair<AiApp, Int>>, on: AiApp?, onPick: (AiApp?) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.bleed(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        apps.forEach { (app, count) ->
            val picked = on == app
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(74.dp).clip(RoundedCornerShape(16.dp)).clickable { onPick(if (picked) null else app) }.semantics { selected = picked }.padding(vertical = 6.dp),
            ) {
                Box(Modifier.border(2.dp, if (picked) cs.primary else Color.Transparent, RoundedCornerShape(17.dp)).padding(4.dp)) { AiAppLogo(app, 44.dp) }
                Text(if (app == AiApp.OTHER) "Other" else app.label, style = MaterialTheme.typography.labelMedium, color = if (picked) cs.primary else cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                Text("$count", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun CarryOnCard(chat: SavedChatEntity, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val due = groupOf(chat) == ChatGroup.DUE
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = cs.surfaceContainerLow, modifier = Modifier.padding(top = 12.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
            AiAppLogo(AiApp.fromUrl(chat.url), 44.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(if (due) "You asked to be reminded" else "Carry on", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                Text(chat.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!due) chat.lastOpenedAtMillis?.let { Text("Opened ${savedAgo(it)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
            }
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** When to be reminded: a few usual times, or any other. Asks for notifications the first time. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RemindChips(remindAt: Long?, onChange: (Long?) -> Unit) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun remind(at: LocalDateTime) {
        onChange(at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    if (picking) ReminderPicker(
        title = "Remind me about this chat", current = remindAt?.let(::localTime), onRemove = null, onDismiss = { picking = false },
        onPick = { remind(it); picking = false },
    )
    val now = remember { LocalDateTime.now() }
    val chosen = remindAt?.let(::localTime)
    val choices = remember { SettleReminderTimes.choices(now.toKotlinLocalDateTime()).map { it.label to it.at.toJavaLocalDateTime() } }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { (label, at) ->
            val selected = chosen == at
            FilterChip(selected = selected, onClick = { if (selected) onChange(null) else remind(at) }, label = { Text(label) })
        }
        val custom = chosen?.takeIf { at -> choices.none { it.second == at } }
        FilterChip(
            selected = custom != null, onClick = { picking = true }, label = { Text(custom?.let { describeReminder(it, now) } ?: "Pick a time") },
            trailingIcon = if (custom == null) null else ({ Icon(Icons.Rounded.Close, contentDescription = "Remove reminder", modifier = Modifier.size(18.dp).clickable { onChange(null) }) }),
        )
    }
}

/** One chat: its whole note, and everything you can do with it, without leaving the app. */
@Composable
internal fun ChatSheet(
    chat: SavedChatEntity, onOpen: () -> Unit, onSumUp: () -> Unit, onEdit: () -> Unit, onTogglePin: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit,
    onRemind: (Long?) -> Unit, onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var reminding by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    val remindAt = chat.remindAtMillis?.takeIf { chat.remindedAtMillis == null }
    EditorSheet(chat.title, onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AiAppLogo(AiApp.fromUrl(chat.url), 32.dp)
            Column(Modifier.padding(start = 12.dp)) {
                Text(sourceName(chat), style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Saved ${savedAgo(chat.createdAtMillis)}, " + (chat.lastOpenedAtMillis?.let { "opened ${savedAgo(it)}" } ?: "not opened since"),
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                )
            }
        }
        if (chat.notes.isNotBlank()) SelectionContainer { Text(chat.notes.trim(), style = MaterialTheme.typography.bodyLarge) }
        Button(onClick = { onDismiss(); onOpen() }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("Open in ${sourceName(chat)}") }
        Column {
            Act(Icons.Rounded.Summarize, "Sum it up", "The chat writes a short note and your to-dos") { onDismiss(); onSumUp() }
            Act(Icons.Rounded.SwapHoriz, "Carry on with another AI", "Takes your note and the link along") { moving = !moving }
            if (moving) Box(Modifier.padding(vertical = 8.dp)) {
                AskAi(prompt = { ChatPrompts.carryOn(chat.kept()) }, toast = "It's in. Send it to carry on there")
            }
            Act(Icons.Rounded.NotificationsNone, "Remind me", remindAt?.let { describeReminder(localTime(it), LocalDateTime.now()) }) { reminding = !reminding }
            if (reminding) RemindChips(remindAt, onRemind)
            Act(Icons.Rounded.Edit, "Edit") { onDismiss(); onEdit() }
            Act(Icons.Rounded.PushPin, if (chat.isPinned) "Unpin" else "Pin to top") { onDismiss(); onTogglePin() }
            Act(Icons.Rounded.Share, "Share link") { onShare() }
            Act(Icons.Rounded.DeleteOutline, "Delete") { onDismiss(); onDelete() }
        }
    }
}

@Composable
private fun Act(icon: ImageVector, label: String, note: String? = null, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).heightIn(min = 50.dp).padding(vertical = 6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Column(Modifier.padding(start = 16.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
    }
}

/** One question over everything saved: the titles, notes and links go to an AI, which says which chat had it. */
@Composable
internal fun AskAllSheet(chats: List<SavedChatEntity>, onDismiss: () -> Unit) {
    var question by remember { mutableStateOf("") }
    EditorSheet("Ask your chats", onDismiss) {
        Text(
            "Can't remember which chat had it? Your titles, notes and links go along with the question.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Field(question, { question = it.take(300) }, "What are you looking for?", singleLine = false)
        AskAi(
            prompt = { ChatPrompts.askAll(question, chats.sortedByDescending { it.createdAtMillis }.map { it.kept() }) },
            enabled = question.isNotBlank(), toast = "Question's in. Send it to get your answer",
        )
    }
}
