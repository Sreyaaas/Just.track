package com.justtrack.app.ui.chats

import androidx.compose.material.icons.rounded.Forum
import com.justtrack.app.ui.components.ModalBottomSheet
import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.justtrack.app.OpenChat
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.domain.AiApp
import com.justtrack.app.domain.ChatGist
import com.justtrack.app.domain.ChatLink
import com.justtrack.app.domain.ChatLinkParser
import com.justtrack.app.domain.SettleReminderTimes
import com.justtrack.app.ui.components.ReminderPicker
import com.justtrack.app.ui.components.sheetScroll
import com.justtrack.app.ui.sections.EmptyNote
import com.justtrack.app.ui.sections.GroupTitle
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toKotlinLocalDateTime

/** What the editor opens with: a chat being changed, a link that was shared in, or nothing yet. */
private data class Draft(val editing: SavedChatEntity? = null, val link: ChatLink? = null)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedChatsScreen(
    chats: List<SavedChatEntity>?,
    pendingShared: ChatLink?,
    onClearPendingShared: () -> Unit,
    onBack: () -> Unit,
    onSave: (SavedChatEntity) -> Unit,
    onOpened: (Long) -> Unit,
    onDelete: (SavedChatEntity) -> Unit,
    /** Things a chat left to do, for a list named after it. */
    onTodos: (String, List<String>) -> Unit = { _, _ -> },
    /** Prompts worth trying today, given the ones you've made. */
    promptIdeas: (List<com.justtrack.app.domain.PromptTemplate>) -> List<com.justtrack.app.domain.PromptIdea> = { emptyList() },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var draft by remember { mutableStateOf<Draft?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var appFilter by rememberSaveable { mutableStateOf<AiApp?>(null) }
    var deleted by remember { mutableStateOf(DeletedChatsStore.load(context)) }
    var showDeleted by remember { mutableStateOf(false) }
    var summing by rememberSaveable { mutableStateOf<Long?>(null) }
    var topicFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var topMenu by remember { mutableStateOf(false) }
    var showing by rememberSaveable { mutableStateOf<Long?>(null) }
    var asking by rememberSaveable { mutableStateOf(false) }
    var onPrompts by rememberSaveable { mutableStateOf(false) }
    var making by rememberSaveable { mutableStateOf(false) }
    var unopened by rememberSaveable { mutableStateOf(false) }

    // Wait for the list, so a chat that's already saved opens for editing instead of doubling up.
    LaunchedEffect(pendingShared, chats) {
        if (pendingShared != null && chats != null) {
            val known = chats.firstOrNull { ChatLinkParser.sameChat(it.url, pendingShared.url) }
            draft = Draft(editing = known, link = pendingShared)
            onClearPendingShared()
        }
    }

    fun open(chat: SavedChatEntity) {
        if (OpenChat.open(context, chat.url)) onOpened(chat.id)
    }

    fun delete(chat: SavedChatEntity) {
        deleted = DeletedChatsStore.record(context, chat)
        onDelete(chat)
        scope.launch {
            val result = snackbar.showSnackbar("Deleted \"${chat.title.take(36)}\"", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) {
                deleted = DeletedChatsStore.removeMatching(context, chat)
                onSave(chat)
            }
        }
    }

    fun restore(record: DeletedChatRecord) {
        deleted = DeletedChatsStore.remove(context, record)
        onSave(record.chat)
        scope.launch { snackbar.showSnackbar("Restored \"${record.chat.title.take(36)}\"", duration = SnackbarDuration.Short) }
    }

    draft?.let { current ->
        ChatEditorSheet(
            draft = current,
            saved = chats.orEmpty(),
            onDismiss = { draft = null },
            onSave = {
                onSave(it)
                draft = null
            },
            onDelete = {
                draft = null
                delete(it)
            },
        )
    }

    chats?.firstOrNull { it.id == summing }?.let { chat ->
        SumUpSheet(chat, onOpen = { open(chat) }, onDismiss = { summing = null }) { changed, todos ->
            // Opening the chat may have settled its reminder meanwhile, so only the note is changed.
            val now = chats.orEmpty().firstOrNull { it.id == chat.id } ?: chat
            onSave(now.copy(notes = changed.notes))
            if (todos.isNotEmpty()) onTodos(chat.title, todos)
            summing = null
            scope.launch { snackbar.showSnackbar(if (todos.isEmpty()) "Note saved" else "Note saved, ${todos.size} to do in Lists", duration = SnackbarDuration.Short) }
        }
    }

    chats?.firstOrNull { it.id == showing }?.let { chat ->
        ChatSheet(
            chat = chat,
            onOpen = { open(chat) },
            onSumUp = { summing = chat.id },
            onEdit = { draft = Draft(editing = chat) },
            onTogglePin = { onSave(chat.copy(isPinned = !chat.isPinned)) },
            onShare = { shareLink(context, chat) },
            onDelete = { delete(chat) },
            onRemind = { onSave(chat.copy(remindAtMillis = it, remindedAtMillis = null)) },
            onDismiss = { showing = null },
        )
    }
    if (asking) AskAllSheet(chats.orEmpty()) { asking = false }

    if (showDeleted) {
        DeletedHistorySheet(
            items = deleted,
            onDismiss = { showDeleted = false },
            onRestore = ::restore,
            onRemoveForever = { record -> deleted = DeletedChatsStore.remove(context, record) },
            onClearAll = { deleted = DeletedChatsStore.clear(context) },
        )
    }

    val all = chats.orEmpty()
    val apps = remember(all) { all.groupingBy { AiApp.fromUrl(it.url) }.eachCount().entries.sortedByDescending { it.value } }
    val topics = remember(all) { all.flatMap { ChatGist.topicsIn(it.notes) }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }.take(12) }
    val activeTopic = topicFilter?.takeIf { it in topics }
    val activeFilter = appFilter?.takeIf { wanted -> apps.any { it.key == wanted } }
    val onlyNew = unopened && all.any { it.lastOpenedAtMillis == null }
    val shown = remember(all, activeFilter, activeTopic, query, onlyNew) {
        val words = query.trim()
        all.filter { (!onlyNew || it.lastOpenedAtMillis == null) && (activeFilter == null || AiApp.fromUrl(it.url) == activeFilter) && (activeTopic == null || activeTopic in ChatGist.topicsIn(it.notes)) }
            .filter {
                words.isEmpty() || it.title.contains(words, ignoreCase = true) || it.notes.contains(words, ignoreCase = true) ||
                    AiApp.fromUrl(it.url).label.contains(words, ignoreCase = true)
            }
            .inReadingOrder()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Text("Saved chats")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Discreet overflow menu for Recently deleted (no loud badge or banner).
                    Box {
                        IconButton(onClick = { topMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(expanded = topMenu, onDismissRequest = { topMenu = false }) {
                            if (all.size > 3) DropdownMenuItem(
                                text = { Text("Ask your chats") },
                                leadingIcon = { Icon(Icons.Rounded.Forum, contentDescription = null) },
                                onClick = { topMenu = false; asking = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Paste a link") },
                                leadingIcon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null) },
                                onClick = { topMenu = false; draft = Draft(link = clipboardLink(context)) },
                            )
                            DropdownMenuItem(
                                text = { Text("Recently deleted") },
                                leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                                onClick = { topMenu = false; deleted = DeletedChatsStore.load(context); showDeleted = true },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (onPrompts) {
                FloatingActionButton(onClick = { making = true }) { Icon(Icons.Rounded.Add, contentDescription = "Make a prompt") }
            } else if (all.isNotEmpty()) {
                FloatingActionButton(onClick = { draft = Draft() }) { Icon(Icons.Rounded.Add, contentDescription = "Save a chat") }
            }
        },
    ) { padding ->
        if (chats == null) return@Scaffold
        Column(Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()) {
            if (com.justtrack.app.ComingLater.PROMPTS) PageTabs(onPrompts) { onPrompts = it }
            if (onPrompts) {
                PromptsPage(promptIdeas, making, onMade = { making = false }, padding = padding)
                return@Column
            }
            if (all.isEmpty()) {
                EmptyChats(
                    onPaste = { draft = Draft(link = clipboardLink(context)) },
                    modifier = Modifier.padding(bottom = padding.calculateBottomPadding()).fillMaxSize(),
                )
                return@Column
            }
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = padding.calculateBottomPadding() + 104.dp,
                ),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (all.size > 3) {
                    item(key = "search") {
                        com.justtrack.app.ui.components.SlimSearch(query, { query = it }, "Search your chats")
                    }
                }

                if (apps.size > 1) item(key = "apps") { Box(Modifier.padding(top = 10.dp)) { AppBubbles(apps.map { it.key to it.value }, activeFilter) { appFilter = it } } }

                val fresh = all.count { it.lastOpenedAtMillis == null }
                if (topics.isNotEmpty() || (fresh > 0 && fresh < all.size)) item(key = "topics") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp).horizontalScroll(rememberScrollState())) {
                        if (fresh > 0 && fresh < all.size) FilterChip(selected = onlyNew, onClick = { unopened = !unopened }, label = { Text("Not opened yet") })
                        topics.forEach { topic ->
                            FilterChip(selected = activeTopic == topic, onClick = { topicFilter = if (activeTopic == topic) null else topic }, label = { Text("#$topic") })
                        }
                    }
                }

                // The one to go back to, when you're not looking for something else.
                val next = if (query.isBlank() && activeFilter == null && activeTopic == null && !onlyNew && all.size > 3) all.toCarryOn() else null
                if (next != null) item(key = "next") { CarryOnCard(next) { open(next) } }

                if (shown.isEmpty()) item(key = "none") {
                    EmptyNote(Icons.Rounded.Search, "Nothing found", "Try a shorter word, or turn off the filter.")
                }

                ChatGroup.entries.forEach { group ->
                    val rows = shown.filter { groupOf(it) == group && it.id != next?.id }
                    if (rows.isEmpty()) return@forEach
                    item(key = group.name) { Box(Modifier.padding(top = 10.dp, bottom = 2.dp)) { GroupTitle(group.title) } }
                    items(rows, key = { it.id }) { chat ->
                        ChatRow(
                            chat = chat,
                            onOpen = { open(chat) },
                            onMore = { showing = chat.id },
                        )
                    }
                }
            }
        }
    }
}

/** Chats you kept, or prompts to start a new one. */
@Composable
private fun PageTabs(onPrompts: Boolean, onPick: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
        listOf(false to "Chats", true to "Prompts").forEach { (which, name) ->
            val on = which == onPrompts
            Surface(
                selected = on, onClick = { onPick(which) }, shape = CircleShape,
                color = if (on) cs.secondaryContainer else Color.Transparent, contentColor = if (on) cs.onSecondaryContainer else cs.onSurfaceVariant,
            ) { Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeletedHistorySheet(
    items: List<DeletedChatRecord>,
    onDismiss: () -> Unit,
    onRestore: (DeletedChatRecord) -> Unit,
    onRemoveForever: (DeletedChatRecord) -> Unit,
    onClearAll: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .sheetScroll()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Recently deleted",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        "Kept on this phone only. Bring back anything, any time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                if (items.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text("Clear all", color = cs.error)
                    }
                }
            }

            if (items.isEmpty()) {
                EmptyNote(Icons.Rounded.History, "Nothing here", "Chats you delete wait here, on this phone only.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items.forEach { record ->
                        val app = AiApp.fromUrl(record.chat.url)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                AiAppLogo(app, 32.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        record.chat.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${sourceName(record.chat)} · removed ${savedAgo(record.deletedAtMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                IconButton(onClick = { onRestore(record) }) {
                                    Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore", tint = cs.primary)
                                }
                                IconButton(onClick = { onRemoveForever(record) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete forever", tint = cs.onSurfaceVariant)
                                }
                            }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChats(onPaste: () -> Unit, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 24.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
            listOf(AiApp.CHATGPT to -8f, AiApp.CLAUDE to 5f, AiApp.GEMINI to -4f, AiApp.DEEPSEEK to 7f, AiApp.KIMI to -5f).forEach { (app, tilt) ->
                Box(
                    modifier = Modifier
                        .rotate(tilt)
                        .clip(RoundedCornerShape(16.dp))
                        .border(2.dp, cs.surface, RoundedCornerShape(16.dp)),
                ) {
                    AiAppLogo(app, 48.dp)
                }
            }
        }
        Spacer(Modifier.height(26.dp))
        Text(
            "Good answers, kept",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Share any chat from ChatGPT, Claude, Gemini or Perplexity to just.track, or paste its link. Get a nudge to come back to it, and a short note of what it said.",
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onPaste, shape = CircleShape) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Paste a link")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ChatEditorSheet(
    draft: Draft,
    saved: List<SavedChatEntity>,
    onDismiss: () -> Unit,
    onSave: (SavedChatEntity) -> Unit,
    onDelete: (SavedChatEntity) -> Unit,
) {
    val context = LocalContext.current
    val editing = draft.editing
    var linkText by remember { mutableStateOf(editing?.url ?: draft.link?.url.orEmpty()) }
    var title by remember { mutableStateOf(editing?.title ?: draft.link?.title.orEmpty()) }
    var notes by remember { mutableStateOf(editing?.notes.orEmpty()) }
    // A reminder that has already come up counts as done once the chat is edited.
    var remindAt by remember { mutableStateOf(editing?.remindAtMillis?.takeIf { editing.remindedAtMillis == null }) }

    val parsed = remember(linkText) { ChatLinkParser.parse(linkText) }
    val app = parsed?.app
    val duplicate = remember(parsed, saved) {
        parsed?.let { link -> saved.firstOrNull { it.id != editing?.id && ChatLinkParser.sameChat(it.url, link.url) } }
    }
    val fallbackTitle = "${if (app == null || app == AiApp.OTHER) "Chat" else "${app.label} chat"}, " +
        LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM", Locale.US))

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .sheetScroll()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AiAppLogo(app ?: AiApp.OTHER, 46.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (editing == null) "Save a chat" else "Edit chat",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = when {
                            parsed == null -> "ChatGPT, Claude, Gemini and ${AiApp.entries.size - 4} more"
                            app == AiApp.OTHER -> hostOf(parsed.url)
                            else -> "Opens in ${app?.label}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (editing != null) {
                    IconButton(onClick = { onDelete(editing) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            val linkProblem = when {
                duplicate != null -> "Already saved as \"${duplicate.title}\""
                linkText.isNotBlank() && parsed == null -> "That doesn't look like a link"
                else -> null
            }
            OutlinedTextField(
                value = linkText,
                onValueChange = { typed ->
                    val link = ChatLinkParser.parse(typed)
                    // Pasting a whole share message: keep the link here and move the words to the title.
                    if (link != null && typed.trim().any { it.isWhitespace() }) {
                        linkText = link.url
                        if (title.isBlank()) title = link.title
                    } else {
                        linkText = typed
                    }
                },
                label = { Text("Link") },
                placeholder = { Text("https://") },
                singleLine = true,
                isError = linkProblem != null,
                supportingText = linkProblem?.let { problem -> { Text(problem) } },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val copied = clipboardLink(context)
                            if (copied == null) {
                                Toast.makeText(context, "No link copied yet", Toast.LENGTH_SHORT).show()
                            } else {
                                linkText = copied.url
                                if (title.isBlank()) title = copied.title
                            }
                        },
                    ) { Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste link") }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(160) },
                label = { Text("Title") },
                placeholder = { Text(fallbackTitle) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Note (optional)") },
                supportingText = { Text("Add a #topic to find it by") },
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Remind me", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                RemindChips(remindAt) { remindAt = it }
            }

            Button(
                enabled = parsed != null && duplicate == null,
                shape = CircleShape,
                onClick = {
                    parsed?.let { link ->
                        onSave(
                            (editing ?: SavedChatEntity(title = "", url = "")).copy(
                                title = title.trim().ifEmpty { fallbackTitle },
                                url = link.url,
                                notes = notes.trim(),
                                remindAtMillis = remindAt,
                                remindedAtMillis = null,
                            ),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            ) { Text("Save") }
        }
    }
}

internal fun describeReminder(at: LocalDateTime, now: LocalDateTime): String =
    SettleReminderTimes.describe(at.toKotlinLocalDateTime(), now.toKotlinLocalDateTime())

internal fun localTime(millis: Long): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())

private fun hostOf(url: String) = url.substringAfter("://").substringBefore("/").removePrefix("www.")

/** Reminders that have come up go first, then pinned chats, then the newest. */
internal fun List<SavedChatEntity>.inReadingOrder(): List<SavedChatEntity> = sortedWith(
    compareByDescending<SavedChatEntity> { it.remindedAtMillis != null && it.remindAtMillis != null }
        .thenByDescending { it.isPinned }
        .thenByDescending { it.createdAtMillis },
)

internal fun sourceName(chat: SavedChatEntity): String {
    val app = AiApp.fromUrl(chat.url)
    return if (app == AiApp.OTHER) hostOf(chat.url) else app.label
}

internal fun savedAgo(millis: Long): String {
    val day = localTime(millis).toLocalDate()
    val today = LocalDate.now()
    val days = today.toEpochDay() - day.toEpochDay()
    return when {
        days <= 0L -> "today"
        days == 1L -> "yesterday"
        days < 7L -> "$days days ago"
        day.year == today.year -> day.format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
        else -> day.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US))
    }
}

/** Only read when someone taps Paste. */
private fun clipboardLink(context: Context): ChatLink? = runCatching {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
    text?.take(4_000)?.let { ChatLinkParser.parse(it) }
}.getOrNull()

private fun shareLink(context: Context, chat: SavedChatEntity) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, chat.title)
        putExtra(Intent.EXTRA_TEXT, "${chat.title}\n${chat.url}")
    }
    runCatching { context.startActivity(Intent.createChooser(send, "Share chat link")) }
}
