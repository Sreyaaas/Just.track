package com.justtrack.app.ui.chats

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.justtrack.app.OpenChat
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.domain.AiApp
import com.justtrack.app.domain.ChatLink
import com.justtrack.app.domain.ChatLinkParser
import com.justtrack.app.domain.SettleReminderTimes
import com.justtrack.app.ui.components.ReminderPicker
import com.justtrack.app.ui.components.sheetScroll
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

private fun AiApp.accentColor(fallback: Color): Color = when (this) {
    AiApp.CHATGPT -> Color(0xFF10A37F)
    AiApp.CLAUDE -> Color(0xFFD97757)
    AiApp.GEMINI -> Color(0xFF6E6BF5)
    AiApp.GOOGLE_AI_MODE -> Color(0xFF4285F4)
    AiApp.DEEPSEEK -> Color(0xFF4D6BFE)
    AiApp.KIMI -> Color(0xFFE84C88)
    AiApp.GROK -> Color(0xFF4B5563)
    AiApp.PERPLEXITY -> Color(0xFF1FB8CD)
    AiApp.COPILOT -> Color(0xFF0078D4)
    AiApp.META_AI -> Color(0xFF0866FF)
    AiApp.MISTRAL -> Color(0xFFFA520F)
    AiApp.QWEN -> Color(0xFF7C3AED)
    AiApp.ZAI -> Color(0xFF2563EB)
    AiApp.MINIMAX -> Color(0xFFE11D48)
    AiApp.DOUBAO -> Color(0xFF0EA5E9)
    AiApp.MANUS -> Color(0xFF111827)
    AiApp.POE -> Color(0xFF9333EA)
    AiApp.NOTEBOOKLM -> Color(0xFF25A56A)
    AiApp.AI_STUDIO -> Color(0xFF2B7FFF)
    AiApp.HUGGING_CHAT -> Color(0xFFF59E0B)
    AiApp.PI -> Color(0xFF0D9488)
    AiApp.YUANBAO -> Color(0xFF10B981)
    AiApp.OTHER -> fallback
}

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
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var draft by remember { mutableStateOf<Draft?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var appFilter by rememberSaveable { mutableStateOf<AiApp?>(null) }
    var deleted by remember { mutableStateOf(DeletedChatsStore.load(context)) }
    var showDeleted by remember { mutableStateOf(false) }
    var topMenu by remember { mutableStateOf(false) }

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
    val pinnedCount = remember(all) { all.count { it.isPinned } }
    val activeFilter = appFilter?.takeIf { wanted -> apps.any { it.key == wanted } }
    val shown = remember(all, activeFilter, query) {
        val words = query.trim()
        all.filter { activeFilter == null || AiApp.fromUrl(it.url) == activeFilter }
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Saved chats", fontWeight = FontWeight.Bold)
                    }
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
            if (all.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { draft = Draft() },
                    shape = CircleShape,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Drop a link", fontWeight = FontWeight.SemiBold) },
                )
            }
        },
    ) { padding ->
        if (chats == null) return@Scaffold
        if (all.isEmpty()) {
            EmptyChats(
                onPaste = { draft = Draft(link = clipboardLink(context)) },
                modifier = Modifier.padding(padding).fillMaxSize(),
            )
            return@Scaffold
        }
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 104.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "hero") {
                ChatsHeroCard(
                    total = all.size,
                    appCount = apps.size,
                    pinnedCount = pinnedCount,
                    topApps = apps.take(4).map { it.key },
                )
            }

            if (all.size > 3) {
                item(key = "search") {
                    val cs = MaterialTheme.colorScheme
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Dig through your chats...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        } else {
                            null
                        },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = cs.surfaceContainerLow,
                            unfocusedContainerColor = cs.surfaceContainerLow,
                            focusedBorderColor = cs.primary,
                            unfocusedBorderColor = cs.outlineVariant.copy(alpha = 0.4f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (apps.size > 1) {
                item(key = "apps") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        AppFilterPill(
                            label = "All",
                            count = all.size,
                            selected = activeFilter == null,
                            accent = MaterialTheme.colorScheme.primary,
                            app = null,
                            onClick = { appFilter = null },
                        )
                        apps.forEach { (app, count) ->
                            AppFilterPill(
                                label = if (app == AiApp.OTHER) "Other" else app.label,
                                count = count,
                                selected = activeFilter == app,
                                accent = app.accentColor(MaterialTheme.colorScheme.primary),
                                app = app,
                                onClick = { appFilter = if (activeFilter == app) null else app },
                            )
                        }
                    }
                }
            }

            if (shown.isEmpty()) {
                item(key = "none") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Text(
                                "Nothing matched \"${query.trim()}\".",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                "Try a shorter word or switch the app filter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            items(shown, key = { it.id }) { chat ->
                ChatCard(
                    chat = chat,
                    onOpen = { open(chat) },
                    onEdit = { draft = Draft(editing = chat) },
                    onTogglePin = { onSave(chat.copy(isPinned = !chat.isPinned)) },
                    onShare = { shareLink(context, chat) },
                    onDelete = { delete(chat) },
                )
            }
        }
    }
}

@Composable
private fun ChatsHeroCard(
    total: Int,
    appCount: Int,
    pinnedCount: Int,
    topApps: List<AiApp>,
) {
    val cs = MaterialTheme.colorScheme
    val gradient = Brush.linearGradient(
        listOf(
            cs.primaryContainer,
            cs.tertiaryContainer.copy(alpha = 0.85f),
        ),
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(gradient)
            .border(1.dp, cs.primary.copy(alpha = 0.14f), RoundedCornerShape(26.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(
                    "YOUR AI VAULT",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                    color = cs.onPrimaryContainer.copy(alpha = 0.72f),
                )
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "$total",
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = cs.onPrimaryContainer,
                    )
                    Text(
                        if (total == 1) "saved thread" else "saved threads",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onPrimaryContainer.copy(alpha = 0.82f),
                        modifier = Modifier.padding(bottom = 7.dp),
                    )
                }
                val meta = buildList {
                    add("$appCount ${if (appCount == 1) "app" else "apps"}")
                    if (pinnedCount > 0) add("$pinnedCount pinned")
                }.joinToString(" · ")
                Text(
                    meta,
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onPrimaryContainer.copy(alpha = 0.72f),
                )
            }
            // Playful slightly fanned stack of AI app badges.
            Box(contentAlignment = Alignment.CenterEnd, modifier = Modifier.width(100.dp).height(52.dp)) {
                topApps.reversed().forEachIndexed { idx, app ->
                    val offsetX = -(idx * 20).dp
                    val tilt = when (idx % 3) {
                        0 -> 8f
                        1 -> -7f
                        else -> 4f
                    }
                    Box(
                        modifier = Modifier
                            .offset(x = offsetX)
                            .rotate(tilt)
                            .clip(RoundedCornerShape(14.dp))
                            .border(2.dp, cs.surface, RoundedCornerShape(14.dp)),
                    ) {
                        AiAppLogo(app, 38.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppFilterPill(
    label: String,
    count: Int,
    selected: Boolean,
    accent: Color,
    app: AiApp?,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) accent.copy(alpha = 0.16f) else cs.surfaceContainerLow,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else cs.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = if (app != null) 6.dp else 12.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
        ) {
            if (app != null) AiAppLogo(app, 20.dp)
            Text(
                label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                color = if (selected) cs.onSurface else cs.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                "$count",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selected) accent else cs.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatCard(
    chat: SavedChatEntity,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val app = AiApp.fromUrl(chat.url)
    val brand = app.accentColor(cs.primary)
    val due = chat.remindAtMillis != null && chat.remindedAtMillis != null
    var menu by remember { mutableStateOf(false) }
    val onCard = if (due) cs.onPrimaryContainer else cs.onSurface
    val quiet = if (due) onCard.copy(alpha = 0.78f) else cs.onSurfaceVariant
    val bg = if (due) cs.primaryContainer else cs.surfaceContainerLow
    val borderColor = if (due) cs.primary.copy(alpha = 0.5f) else brand.copy(alpha = 0.22f)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = bg,
        border = BorderStroke(if (due) 1.5.dp else 1.dp, borderColor),
        contentColor = onCard,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .combinedClickable(
                    onClick = onOpen,
                    onLongClick = onEdit,
                    onClickLabel = "Open in ${sourceName(chat)}",
                    onLongClickLabel = "Edit",
                )
                .padding(start = 10.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        ) {
            // Bold vertical color accent stripe giving each AI app instant personality.
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(if (due) cs.primary else brand),
            )
            Spacer(Modifier.width(10.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(brand.copy(alpha = 0.14f)),
            ) {
                AiAppLogo(app, 36.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = brand.copy(alpha = 0.14f),
                    ) {
                        Text(
                            sourceName(chat),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (due) onCard else brand,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        savedAgo(chat.createdAtMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = quiet,
                        maxLines = 1,
                    )
                    if (chat.isPinned) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = if (due) onCard else brand,
                            modifier = Modifier.rotate(20f).size(13.dp),
                        )
                    }
                }
                Text(
                    text = chat.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (chat.notes.isNotBlank()) {
                    Text(
                        text = chat.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = quiet,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                chat.remindAtMillis?.let { at ->
                    Surface(
                        shape = CircleShape,
                        color = if (due) cs.surface.copy(alpha = 0.45f) else cs.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Icon(
                                if (due) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                contentDescription = null,
                                tint = if (due) onCard else cs.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (due) "Time to revisit this" else describeReminder(localTime(at), LocalDateTime.now()),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (due) onCard else cs.primary,
                            )
                        }
                    }
                }
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More for ${chat.title}", tint = quiet)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    MenuAction("Open", Icons.AutoMirrored.Rounded.OpenInNew) { menu = false; onOpen() }
                    MenuAction("Edit", Icons.Rounded.Edit) { menu = false; onEdit() }
                    MenuAction(if (chat.isPinned) "Unpin" else "Pin to top", Icons.Rounded.PushPin) { menu = false; onTogglePin() }
                    MenuAction("Share link", Icons.Rounded.Share) { menu = false; onShare() }
                    MenuAction("Delete", Icons.Rounded.DeleteOutline) { menu = false; onDelete() }
                }
            }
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
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        "Kept privately on this device. Restore anything anytime.",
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
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(28.dp))
                        Text(
                            "Nothing here right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items.forEach { record ->
                        val app = AiApp.fromUrl(record.chat.url)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surfaceContainerLow,
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            ) {
                                AiAppLogo(app, 32.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        record.chat.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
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
}

@Composable
private fun MenuAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, leadingIcon = { Icon(icon, contentDescription = null) }, onClick = onClick)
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
            "Your AI rabbit-hole vault",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Share any chat from ChatGPT, Claude, Gemini or Perplexity straight to just.track — or paste the link below.",
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onPaste, shape = CircleShape) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Paste a link", fontWeight = FontWeight.SemiBold)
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
    var pickingDate by remember { mutableStateOf(false) }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    val parsed = remember(linkText) { ChatLinkParser.parse(linkText) }
    val app = parsed?.app
    val duplicate = remember(parsed, saved) {
        parsed?.let { link -> saved.firstOrNull { it.id != editing?.id && ChatLinkParser.sameChat(it.url, link.url) } }
    }
    val fallbackTitle = "${if (app == null || app == AiApp.OTHER) "Chat" else "${app.label} chat"}, " +
        LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM", Locale.US))

    fun remind(at: LocalDateTime) {
        remindAt = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    if (pickingDate) {
        ReminderPicker(
            title = "Remind me about this chat",
            current = remindAt?.let(::localTime),
            onPick = {
                remind(it)
                pickingDate = false
            },
            onRemove = null,
            onDismiss = { pickingDate = false },
        )
    }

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
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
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
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Remind me", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val now = remember { LocalDateTime.now() }
                val chosen = remindAt?.let(::localTime)
                val choices = remember { SettleReminderTimes.choices(now.toKotlinLocalDateTime()).map { it.label to it.at.toJavaLocalDateTime() } }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach { (label, at) ->
                        val selected = chosen == at
                        FilterChip(
                            selected = selected,
                            onClick = { if (selected) remindAt = null else remind(at) },
                            label = { Text(label) },
                        )
                    }
                    val custom = chosen?.takeIf { at -> choices.none { it.second == at } }
                    FilterChip(
                        selected = custom != null,
                        onClick = { pickingDate = true },
                        label = { Text(custom?.let { describeReminder(it, now) } ?: "Pick a time") },
                        trailingIcon = if (custom == null) null else {
                            {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Remove reminder",
                                    modifier = Modifier.size(18.dp).clickable { remindAt = null },
                                )
                            }
                        },
                    )
                }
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
            ) { Text("Save", fontWeight = FontWeight.SemiBold) }
        }
    }
}

private fun describeReminder(at: LocalDateTime, now: LocalDateTime): String =
    SettleReminderTimes.describe(at.toKotlinLocalDateTime(), now.toKotlinLocalDateTime())

private fun localTime(millis: Long): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())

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
