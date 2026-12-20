package com.justtrack.app.ui.todo

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.data.local.TodoItemEntity
import com.justtrack.app.data.local.TodoListEntity
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.linkTitle
import com.justtrack.app.ui.theme.rememberJustTrackHaptics
import com.justtrack.app.ui.wishlist.ShopBadge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Unarchive
import com.justtrack.app.domain.ListParser
import kotlinx.coroutines.launch

class ListActions(
    val saveList: (TodoListEntity, (Long) -> Unit) -> Unit,
    val deleteList: (TodoListEntity) -> Unit,
    val addItems: (Long, String) -> Unit,
    val saveItem: (TodoItemEntity) -> Unit,
    val setDone: (TodoItemEntity, Boolean) -> Unit,
    val deleteItem: (TodoItemEntity) -> Unit,
    val restoreItem: (TodoItemEntity) -> Unit,
    val clearDone: (Long) -> Unit,
    val duplicateList: (TodoListEntity, (Long) -> Unit) -> Unit,
    /** Opens a new expense for something bought off a list, on the list's trip if it has one. */
    val logExpense: (TodoItemEntity, String?) -> Unit,
    /** Puts back a deleted list with its items, for undo. */
    val restoreList: (TodoListEntity, List<TodoItemEntity>) -> Unit = { _, _ -> },
)

/** A trip a list can be for. */
class TripChoice(val name: String, val startEpochDay: Long?, val endEpochDay: Long?)

/** When ticking something with a price: ask, always log, or leave the money side alone. */
internal enum class LogMode(val label: String, val about: String) {
    ASK("Ask me", "A quick \"Log it?\" at the bottom"),
    ALWAYS("Always log", "Opens the expense, filled in"),
    NEVER("Don't ask", "Ticking only ticks"),
    ;

    companion object {
        fun of(list: TodoListEntity) = entries.getOrElse(list.logMode) { ASK }
    }
}

/** "Tomorrow, 9 AM", "Sat, 6 PM", "14 Dec, 8 PM". */
internal fun whenText(millis: Long): String {
    val zone = java.time.ZoneId.systemDefault()
    val at = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()
    val today = java.time.LocalDate.now()
    val day = when (at.toLocalDate()) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        today.minusDays(1) -> "Yesterday"
        in today..today.plusDays(6) -> at.format(java.time.format.DateTimeFormatter.ofPattern("EEE"))
        else -> at.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))
    }
    val time = at.format(java.time.format.DateTimeFormatter.ofPattern(if (at.minute == 0) "h a" else "h:mm a"))
    return "$day, $time"
}

/** The list as plain text, to send on WhatsApp. */
internal fun listAsText(list: TodoListEntity, items: List<TodoItemEntity>): String = buildString {
    append(list.emoji.ifEmpty { "📝" }).append(' ').append(list.name).append('\n')
    items.filter { !it.isDone }.sortedBy { it.sortOrder }.forEach { item ->
        append("☐ ").append(item.text)
        item.priceMinor?.let { append(" – ").append(rupees(it)) }
        if (item.url.isNotBlank()) append("\n   ").append(item.url)
        append('\n')
    }
    items.filter { it.isDone }.forEach { append("☑ ").append(it.text).append('\n') }
}.trimEnd()

internal fun rupees(minor: Long) = com.justtrack.app.domain.MoneyFormat.format(minor, "INR")

/** Each list gets its own colour, by its id. */
private val accents = listOf(
    Color(0xFF7C5CFF), Color(0xFF00B894), Color(0xFFFF7A59), Color(0xFF2D9CDB),
    Color(0xFFE84393), Color(0xFFF2A900), Color(0xFF00A8A8), Color(0xFF6C7A89),
)
private fun accentOf(list: TodoListEntity) = accents[(list.id % accents.size).toInt()]

private val emojis = listOf("✈️", "🛒", "🧹", "💻", "👟", "🏋️", "📚", "🎁", "🏠", "🌱", "💡", "✨")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListsScreen(
    lists: List<TodoListEntity>,
    items: List<TodoItemEntity>,
    onBack: () -> Unit,
    actions: ListActions,
    trips: List<TripChoice> = emptyList(),
    /** Open this list straight away (from a reminder or the widget). */
    openListId: Long? = null,
    onOpenedList: () -> Unit = {},
    onOpenTrip: (String) -> Unit = {},
    /** Expenses bought for a trip, shown on that trip's lists as bought off the list. */
    boughtForTrips: List<com.justtrack.app.data.local.TransactionDetailRow> = emptyList(),
    onOpenExpense: (com.justtrack.app.data.local.TransactionDetailRow) -> Unit = {},
) {
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(openListId) {
        if (openListId != null) {
            openId = openListId
            onOpenedList()
        }
    }
    var editing by remember { mutableStateOf<TodoListEntity?>(null) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val homeSnackbar = remember { SnackbarHostState() }
    val homeScope = androidx.compose.runtime.rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf<TodoListEntity?>(null) }
    val undoable: (String, () -> Unit) -> Unit = { said, undo ->
        homeScope.launch {
            homeSnackbar.currentSnackbarData?.dismiss()
            if (homeSnackbar.showSnackbar(said, actionLabel = "Undo", duration = androidx.compose.material3.SnackbarDuration.Long) == SnackbarResult.ActionPerformed) undo()
        }
    }
    val deleteWithUndo: (TodoListEntity) -> Unit = { list ->
        val kept = items.filter { it.listId == list.id }
        actions.deleteList(list)
        undoable("Deleted ${list.name}") { actions.restoreList(list, kept) }
    }
    confirmDelete?.let { list ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete ${list.name}?") },
            text = { Text("The list and its ${items.count { it.listId == list.id }} things go. You can undo for a few seconds.") },
            confirmButton = { TextButton(onClick = { deleteWithUndo(list); confirmDelete = null }) { Text("Delete", color = Color(0xFFE5484D)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
    val open = lists.firstOrNull { it.id == openId }
    val archived = lists.filter { it.isArchived }
    val shown = lists.filter { !it.isArchived }.sortedByDescending { it.isPinned }

    editing?.let { list ->
        ListSheet(
            list = list,
            trips = trips,
            onDismiss = { editing = null },
            onSave = {
                actions.saveList(it) { id -> openId = id }
                editing = null
            },
            onDelete = if (list.id == 0L) null else ({
                deleteWithUndo(list)
                editing = null
                openId = null
            }),
        )
    }

    if (open != null) {
        BackHandler { openId = null }
        ListPage(
            list = open,
            items = items.filter { it.listId == open.id },
            otherLists = lists.filter { it.id != open.id && !it.isArchived },
            onBack = { openId = null },
            onEdit = { editing = open },
            onDuplicate = { actions.duplicateList(open) { id -> openId = id } },
            actions = actions,
            trip = trips.firstOrNull { it.name.equals(open.tripName, ignoreCase = true) },
            onOpenTrip = onOpenTrip,
            boughtOff = open.tripName?.let { name ->
                val logged = items.mapNotNull { it.expenseTxId }.toSet()
                boughtForTrips.filter { it.boughtForTrip.equals(name, ignoreCase = true) && it.id !in logged }.sortedByDescending { it.dateEpochDay }
            }.orEmpty(),
            onOpenExpense = onOpenExpense,
            onUndoable = undoable,
            onDelete = { confirmDelete = open },
        )
        return
    }

    val open0 = items.count { !it.isDone }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Lists", fontWeight = FontWeight.Bold)
                        if (shown.isNotEmpty()) {
                            Text(
                                if (open0 == 0) "Nothing left to do" else "$open0 thing${if (open0 == 1) "" else "s"} left across ${lists.size} list${if (lists.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
            )
        },
        snackbarHost = { SnackbarHost(homeSnackbar) },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            if (lists.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)) {
                        Text("📝", fontSize = 48.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Your lists live here", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "A trip to pack for, a room to clean, things to buy. One list per thought.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, start = 16.dp, end = 16.dp),
                        )
                    }
                }
            }
            items(shown, key = { it.id }) { list ->
                ListCard(list, items.filter { it.listId == list.id }) { openId = list.id }
            }
            item(key = "new") {
                NewListCard { editing = TodoListEntity(name = "") }
            }
            if (archived.isNotEmpty()) {
                item(key = "archived-head", span = { GridItemSpan(maxLineSpan) }) {
                    TextButton(onClick = { showArchived = !showArchived }) {
                        Text(if (showArchived) "Hide archived" else "Archived · ${archived.size}")
                    }
                }
                if (showArchived) {
                    items(archived, key = { it.id }) { list ->
                        Box {
                            Box(Modifier.graphicsLayer { alpha = 0.6f }) {
                                ListCard(list, items.filter { it.listId == list.id }) { openId = list.id }
                            }
                            Row(Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                                IconButton(onClick = {
                                    actions.saveList(list.copy(isArchived = false)) {}
                                    undoable("${list.name} is back") { actions.saveList(list) {} }
                                }) { Icon(Icons.Rounded.Unarchive, contentDescription = "Bring back ${list.name}") }
                                IconButton(onClick = { confirmDelete = list }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${list.name}", tint = Color(0xFFE5484D))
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
private fun ListCard(list: TodoListEntity, items: List<TodoItemEntity>, onOpen: () -> Unit) {
    val accent = accentOf(list)
    val done = items.count { it.isDone }
    val total = items.size
    val progress by animateFloatAsState(if (total == 0) 0f else done / total.toFloat(), tween(600), label = "progress")
    val left = items.filter { !it.isDone }.take(3)
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().aspectRatio(0.92f),
    ) {
        Box(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.06f)))),
        ) {
            Column(Modifier.padding(16.dp).fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(list.emoji.ifEmpty { "✨" }, fontSize = 28.sp)
                    if (list.isPinned) Text("  📌", fontSize = 13.sp)
                    Spacer(Modifier.weight(1f))
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { progress },
                            color = accent,
                            trackColor = accent.copy(alpha = 0.18f),
                            strokeWidth = 4.dp,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier.size(38.dp),
                        )
                        if (total > 0 && done == total) {
                            Icon(Icons.Rounded.Check, contentDescription = "All done", tint = accent, modifier = Modifier.size(18.dp))
                        } else {
                            Text("$done/$total", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(list.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val reminders = items.count { !it.isDone && it.remindAtMillis != null }
                if (list.tripName != null || reminders > 0) {
                    Text(
                        listOfNotNull(list.tripName?.let { "✈️ $it" }, if (reminders > 0) "⏰ $reminders" else null).joinToString("  "),
                        style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(6.dp))
                if (total > 0 && left.isEmpty()) {
                    Text("All done 🎉", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                left.forEach {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(accent))
                        Spacer(Modifier.width(6.dp))
                        Text(it.text, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (total == 0) Text("Empty for now", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun NewListCard(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.92f)
            .clip(RoundedCornerShape(24.dp))
            .border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(8.dp))
            Text("New list", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListPage(
    list: TodoListEntity,
    items: List<TodoItemEntity>,
    otherLists: List<TodoListEntity>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    actions: ListActions,
    trip: TripChoice? = null,
    onOpenTrip: (String) -> Unit = {},
    boughtOff: List<com.justtrack.app.data.local.TransactionDetailRow> = emptyList(),
    onOpenExpense: (com.justtrack.app.data.local.TransactionDetailRow) -> Unit = {},
    onUndoable: (String, () -> Unit) -> Unit = { _, _ -> },
    onDelete: () -> Unit = {},
) {
    val accent = accentOf(list)
    val context = androidx.compose.ui.platform.LocalContext.current
    var filter by rememberSaveable { mutableStateOf(0) }
    val haptics = rememberJustTrackHaptics()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var showDone by rememberSaveable { mutableStateOf(true) }
    var openItem by remember { mutableStateOf<TodoItemEntity?>(null) }
    var found by remember { mutableStateOf<List<String>?>(null) }
    // Ticked a moment ago: shown ticked here first, so the tick can be seen before it moves.
    val settling = remember { androidx.compose.runtime.mutableStateMapOf<Long, Boolean>() }
    var confetti by remember { mutableStateOf(0) }

    fun deleteWithUndo(item: TodoItemEntity) {
        haptics.heavy()
        actions.deleteItem(item)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar("Deleted ${item.text}", actionLabel = "Undo", duration = androidx.compose.material3.SnackbarDuration.Short) == SnackbarResult.ActionPerformed) actions.restoreItem(item)
        }
    }

    fun toggle(item: TodoItemEntity) {
        val toDone = !(settling[item.id] ?: item.isDone)
        if (toDone) haptics.click() else haptics.tick()
        settling[item.id] = toDone
        val willFinish = toDone && items.count { !(settling[it.id] ?: it.isDone) } == 0
        if (willFinish) {
            confetti++
            haptics.heavy()
        }
        scope.launch {
            kotlinx.coroutines.delay(550)
            actions.setDone(item, toDone)
            kotlinx.coroutines.delay(400)
            settling.remove(item.id)
        }
        // Something bought: put it in the money side, as the list says.
        val bought = toDone && !item.repeatDaily && item.expenseTxId == null && (item.priceMinor != null || item.url.isNotBlank())
        val mode = LogMode.of(list)
        if (bought && mode == LogMode.ALWAYS) {
            scope.launch {
                kotlinx.coroutines.delay(650)
                actions.logExpense(item, list.tripName)
            }
        } else if (bought && mode == LogMode.ASK) {
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                val label = item.priceMinor?.let { "Log ${rupees(it)}" } ?: "Log it"
                if (snackbar.showSnackbar("Bought ${item.text}?", actionLabel = label, duration = androidx.compose.material3.SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                    actions.logExpense(item, list.tripName)
                }
            }
        }
    }

    found?.let { parsed ->
        FoundSheet(parsed, accent, onDismiss = { found = null }) { picked ->
            haptics.click()
            actions.addItems(list.id, picked.joinToString("\n"))
            found = null
        }
    }
    val reminders = items.count { !it.isDone && it.remindAtMillis != null }
    val priced = items.count { !it.isDone && it.priceMinor != null }
    val todo = items.filter { !it.isDone }.filter {
        when (filter) {
            1 -> it.priceMinor != null || it.url.isNotBlank()
            2 -> it.remindAtMillis != null
            else -> true
        }
    }.let { if (filter == 2) it.sortedBy { i -> i.remindAtMillis } else it }
    val done = items.filter { it.isDone }.sortedByDescending { it.doneAtMillis ?: 0L }
    val doneCount = items.count { settling[it.id] ?: it.isDone }
    val progress by animateFloatAsState(if (items.isEmpty()) 0f else doneCount / items.size.toFloat(), spring(dampingRatio = 0.7f, stiffness = 120f), label = "progress")
    val startOfDay = remember { java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val doneToday = items.count { it.isDone && (it.doneAtMillis ?: 0L) >= startOfDay }
    val links = items.count { it.url.isNotBlank() && !it.isDone }
    val toBuyMinor = items.filter { !it.isDone }.sumOf { it.priceMinor ?: 0L }
    val bestStreak = items.filter { it.repeatDaily }.maxOfOrNull { it.streak } ?: 0

    openItem?.let { item ->
        ItemSheet(
            item = item,
            accent = accent,
            onDismiss = { openItem = null },
            onSave = {
                if (it != item) actions.saveItem(it)
                openItem = null
            },
            onDelete = {
                openItem = null
                deleteWithUndo(item)
            },
        )
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    title = {},
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
                    actions = {
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "More") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Edit list (name, trip, logging)") }, onClick = { menu = false; onEdit() })
                                DropdownMenuItem(
                                    text = { Text("Share as text") },
                                    onClick = {
                                        menu = false
                                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, listAsText(list, items))
                                        runCatching { context.startActivity(android.content.Intent.createChooser(send, "Share ${list.name}")) }
                                    },
                                )
                                if (done.isNotEmpty()) DropdownMenuItem(text = { Text("Clear ${done.size} done") }, onClick = {
                                    menu = false
                                    val cleared = done.toList()
                                    actions.clearDone(list.id)
                                    scope.launch {
                                        snackbar.currentSnackbarData?.dismiss()
                                        if (snackbar.showSnackbar("Cleared ${cleared.size} done", actionLabel = "Undo", duration = androidx.compose.material3.SnackbarDuration.Long) == SnackbarResult.ActionPerformed) cleared.forEach { actions.restoreItem(it) }
                                    }
                                })
                                if (todo.isNotEmpty()) DropdownMenuItem(text = { Text("Tick everything") }, onClick = { menu = false; todo.forEach { toggle(it) } })
                                DropdownMenuItem(text = { Text(if (list.isPinned) "Unpin from Home" else "Pin to Home") }, onClick = { menu = false; actions.saveList(list.copy(isPinned = !list.isPinned)) {} })
                                DropdownMenuItem(text = { Text("Duplicate (reuse as a template)") }, onClick = { menu = false; onDuplicate() })
                                DropdownMenuItem(
                                    text = { Text(if (list.isArchived) "Bring back from archive" else "Archive") },
                                    onClick = {
                                        menu = false
                                        actions.saveList(list.copy(isArchived = !list.isArchived, isPinned = false)) {}
                                        if (!list.isArchived) {
                                            onUndoable("Archived ${list.name}") { actions.saveList(list) {} }
                                            onBack()
                                        }
                                    },
                                )
                                DropdownMenuItem(text = { Text("Delete list", color = Color(0xFFE5484D)) }, onClick = { menu = false; onDelete() })
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            },
            bottomBar = {
                AddBar(accent) { text ->
                    val parsed = ListParser.parse(text)
                    when {
                        parsed.size > 1 -> found = parsed
                        parsed.size == 1 -> {
                            haptics.tick()
                            actions.addItems(list.id, parsed.first())
                        }
                        text.isNotBlank() -> {
                            haptics.tick()
                            actions.addItems(list.id, text.trim())
                        }
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        ) { padding ->
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0f to accent.copy(alpha = 0.22f), 0.3f to Color.Transparent))
                    .padding(padding),
            ) {
                item(key = "head") {
                    ListHeader(list, accent, progress, doneCount, items.size, doneToday, links, toBuyMinor, bestStreak, onEdit, trip, reminders, onOpenTrip)
                }
                if (priced > 0 || reminders > 0) {
                    item(key = "filters") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 4.dp).horizontalScroll(rememberScrollState())) {
                            FilterChip(selected = filter == 0, onClick = { filter = 0 }, label = { Text("All · ${items.count { !it.isDone }}") })
                            if (priced > 0 || links > 0) FilterChip(selected = filter == 1, onClick = { filter = if (filter == 1) 0 else 1 }, label = { Text("🛍️ To buy") })
                            if (reminders > 0) FilterChip(selected = filter == 2, onClick = { filter = if (filter == 2) 0 else 2 }, label = { Text("⏰ Reminders · $reminders") })
                        }
                    }
                }
                if (items.isEmpty()) {
                    item(key = "empty") {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp)) {
                            Text("🫙", fontSize = 40.sp)
                            Text("Nothing here yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                            Text(
                                "Type below, or paste a whole WhatsApp message.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(todo, key = { it.id }) { item ->
                    SwipeRow(
                        item = item,
                        shownDone = settling[item.id] ?: false,
                        accent = accent,
                        otherLists = otherLists,
                        modifier = Modifier.animateItem(),
                        onOpen = { openItem = item },
                        onToggle = { toggle(item) },
                        onDelete = { deleteWithUndo(item) },
                        onTop = { actions.saveItem(item.copy(sortOrder = (items.minOfOrNull { it.sortOrder } ?: 0) - 1)) },
                        onMove = { to ->
                            actions.saveItem(item.copy(listId = to.id))
                            scope.launch { snackbar.showSnackbar("Moved to ${to.name}") }
                        },
                    )
                }
                if (done.isNotEmpty()) {
                    item(key = "done-head") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.animateItem().fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).clickable { showDone = !showDone }.padding(start = 4.dp, top = 2.dp, bottom = 2.dp),
                        ) {
                            Text("Done", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.clip(CircleShape).background(accent.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 1.dp)) {
                                Text("${done.size}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent)
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { actions.clearDone(list.id) }) { Text("Clear") }
                            Icon(if (showDone) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = if (showDone) "Hide done" else "Show done", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (showDone) {
                        items(done, key = { it.id }) { item ->
                            SwipeRow(
                                item = item,
                                shownDone = settling[item.id] ?: true,
                                accent = accent,
                                otherLists = otherLists,
                                modifier = Modifier.animateItem(),
                                onOpen = { openItem = item },
                                onToggle = { toggle(item) },
                                onDelete = { deleteWithUndo(item) },
                                onTop = null,
                                onMove = null,
                            )
                        }
                    }
                }
                if (boughtOff.isNotEmpty()) {
                    item(key = "bought-off") { BoughtOffList(boughtOff, accent, onOpenExpense) }
                }
            }
        }
        Confetti(trigger = confetti, accent = accent)
    }
}

@Composable
private fun ListHeader(
    list: TodoListEntity, accent: Color, progress: Float, done: Int, total: Int, doneToday: Int, links: Int, toBuyMinor: Long, bestStreak: Int, onEdit: () -> Unit,
    trip: TripChoice? = null, reminders: Int = 0, onOpenTrip: (String) -> Unit = {},
) {
    Column(Modifier.padding(bottom = 10.dp)) {
        if (trip != null) {
            val today = java.time.LocalDate.now().toEpochDay()
            val whenTrip = when {
                trip.startEpochDay == null -> null
                trip.startEpochDay > today -> (trip.startEpochDay - today).let { if (it == 1L) "tomorrow" else "in $it days" }
                trip.endEpochDay == null || trip.endEpochDay >= today -> "on now"
                else -> "done"
            }
            Surface(
                onClick = { onOpenTrip(trip.name) },
                shape = CircleShape,
                color = accent.copy(alpha = 0.16f),
                modifier = Modifier.padding(bottom = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text("✈️ ${trip.name}" + (whenTrip?.let { " · $it" } ?: ""), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open the trip", modifier = Modifier.padding(start = 6.dp).size(14.dp))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), accent.copy(alpha = 0.2f))))
                    .clickable(onClick = onEdit),
            ) { Text(list.emoji.ifEmpty { "✨" }, fontSize = 28.sp) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(list.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        total == 0 -> "Empty"
                        done == total -> "All $total done 🎉"
                        else -> "$done of $total done · ${total - done} to go"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = accent,
            )
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f))) {
            Box(
                Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.7f), accent))),
            )
        }
        if (doneToday > 0 || links > 0 || toBuyMinor > 0 || bestStreak > 1 || reminders > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState())) {
                if (toBuyMinor > 0) StatPill("🛍️ ${rupees(toBuyMinor)} still to buy", accent)
                if (bestStreak > 1) StatPill("🔥 $bestStreak-day streak", accent)
                if (doneToday > 0) StatPill("✓ $doneToday done today", accent)
                if (reminders > 0) StatPill("⏰ $reminders reminder${if (reminders == 1) "" else "s"}", accent)
                if (links > 0) StatPill("🔗 $links with links", accent)
            }
        }
    }
}

@Composable
private fun StatPill(text: String, accent: Color) {
    Box(Modifier.clip(CircleShape).background(accent.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** Swipe right to tick (or untick), left to delete. Hold for more. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SwipeRow(
    item: TodoItemEntity,
    shownDone: Boolean,
    accent: Color,
    otherLists: List<TodoListEntity>,
    modifier: Modifier,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onTop: (() -> Unit)?,
    onMove: ((TodoListEntity) -> Unit)?,
) {
    val state = androidx.compose.material3.rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> { onToggle(); false }
                androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> { onDelete(); true }
                else -> false
            }
        },
        positionalThreshold = { it * 0.35f },
    )
    var holdMenu by remember { mutableStateOf(false) }
    var moveMenu by remember { mutableStateOf(false) }
    androidx.compose.material3.SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {
            val dir = state.dismissDirection
            val toDelete = dir == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart
            val bg = when (dir) {
                androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> accent
                androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> Color(0xFFE5484D)
                else -> Color.Transparent
            }
            Box(
                contentAlignment = if (toDelete) Alignment.CenterEnd else Alignment.CenterStart,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(bg).padding(horizontal = 22.dp),
            ) {
                if (dir != androidx.compose.material3.SwipeToDismissBoxValue.Settled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (toDelete) Icons.Rounded.DeleteOutline else if (item.isDone) Icons.AutoMirrored.Rounded.Undo else Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (toDelete) "Delete" else if (item.isDone) "Not done" else "Done", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
    ) {
        Box {
            ItemRow(item, shownDone, accent, onOpen = onOpen, onLongPress = { holdMenu = true }, onToggle = onToggle)
            DropdownMenu(expanded = holdMenu, onDismissRequest = { holdMenu = false }) {
                DropdownMenuItem(text = { Text(if (item.isDone) "Not done" else "Done") }, onClick = { holdMenu = false; onToggle() })
                DropdownMenuItem(text = { Text("Details") }, onClick = { holdMenu = false; onOpen() })
                if (onTop != null) DropdownMenuItem(text = { Text("Move to top") }, onClick = { holdMenu = false; onTop() })
                if (onMove != null && otherLists.isNotEmpty()) DropdownMenuItem(text = { Text("Move to another list…") }, onClick = { holdMenu = false; moveMenu = true })
                DropdownMenuItem(text = { Text("Delete", color = Color(0xFFE5484D)) }, onClick = { holdMenu = false; onDelete() })
            }
            DropdownMenu(expanded = moveMenu, onDismissRequest = { moveMenu = false }) {
                otherLists.forEach { other ->
                    DropdownMenuItem(text = { Text("${other.emoji.ifEmpty { "✨" }}  ${other.name}") }, onClick = { moveMenu = false; onMove?.invoke(other) })
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ItemRow(item: TodoItemEntity, shownDone: Boolean, accent: Color, onOpen: () -> Unit, onLongPress: () -> Unit, onToggle: () -> Unit) {
    val uri = LocalUriHandler.current
    val fill by animateColorAsState(if (shownDone) accent else Color.Transparent, tween(220), label = "fill")
    val pop by animateFloatAsState(if (shownDone) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "pop")
    val ring by animateFloatAsState(if (shownDone) 1.18f else 1f, spring(dampingRatio = 0.35f, stiffness = 600f), label = "ring")
    val fade by animateFloatAsState(if (shownDone) 0.55f else 1f, tween(300), label = "fade")
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
                .heightIn(min = 52.dp)
                .padding(start = 4.dp, end = 10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onToggle),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(22.dp).scale(ring).clip(CircleShape).background(fill).border(2.dp, accent.copy(alpha = if (shownDone) 1f else 0.7f), CircleShape),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = if (shownDone) "Done" else "Not done", tint = Color.White, modifier = Modifier.size(15.dp).scale(pop))
                }
            }
            Column(Modifier.weight(1f).padding(vertical = 8.dp).graphicsLayer { alpha = fade }) {
                Text(
                    item.text,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (shownDone) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val remind = item.remindAtMillis?.takeIf { !item.isDone }
                if (remind != null) {
                    val late = remind < System.currentTimeMillis()
                    Text(
                        "⏰ " + whenText(remind),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (late) Color(0xFFE5484D) else accent,
                    )
                }
                val sub = listOfNotNull(
                    if (item.repeatDaily) (if (item.streak > 0) "🔥 ${item.streak} day${if (item.streak == 1) "" else "s"}" else "↻ Every day") else null,
                    item.note.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (sub.isNotEmpty()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            item.priceMinor?.let {
                Text(
                    rupees(it),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 6.dp).graphicsLayer { alpha = fade },
                )
            }
            if (item.url.isNotBlank()) {
                Box(Modifier.clip(RoundedCornerShape(10.dp)).clickable { runCatching { uri.openUri(item.url) } }.padding(4.dp).graphicsLayer { alpha = fade }) {
                    ShopBadge(storeName = "", url = item.url, size = 28.dp)
                }
            }
        }
    }
}

/** A burst of confetti each time [trigger] goes up. */
@Composable
private fun Confetti(trigger: Int, accent: Color) {
    if (trigger == 0) return
    val t = remember(trigger) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(trigger) { t.animateTo(1f, tween(2200, easing = androidx.compose.animation.core.LinearEasing)) }
    val colors = remember(accent) { listOf(accent, Color(0xFFFFC53D), Color(0xFFFF6B6B), Color(0xFF4DABF7), Color(0xFF51CF66), Color(0xFFCC5DE8)) }
    val bits = remember(trigger) {
        val r = kotlin.random.Random(trigger)
        List(110) {
            floatArrayOf(
                r.nextFloat() * 1.6f - 0.8f, // sideways speed
                -(0.9f + r.nextFloat() * 0.9f), // upwards speed
                r.nextFloat() * 360f, // spin
                (r.nextFloat() - 0.5f) * 900f, // spin speed
                (8 + r.nextInt(9)).toFloat(), // size
                r.nextInt(colors.size).toFloat(),
                if (r.nextBoolean()) 0f else 1f, // strip or dot
            )
        }
    }
    if (t.value >= 1f) return
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val p = t.value
        val alpha = if (p > 0.75f) (1f - p) / 0.25f else 1f
        bits.forEach { b ->
            val x = size.width / 2 + b[0] * size.width * p
            val y = size.height * 0.42f + (b[1] * p + 1.6f * p * p) * size.height * 0.6f
            val c = colors[b[5].toInt()].copy(alpha = alpha)
            val s = b[4] * density / 2
            rotate(b[2] + b[3] * p, androidx.compose.ui.geometry.Offset(x, y)) {
                if (b[6] == 0f) {
                    drawRect(c, topLeft = androidx.compose.ui.geometry.Offset(x - s, y - s / 2.5f), size = androidx.compose.ui.geometry.Size(s * 2, s / 1.25f))
                } else {
                    drawCircle(c, radius = s / 1.6f, center = androidx.compose.ui.geometry.Offset(x, y))
                }
            }
        }
    }
}

/** Always at the bottom: type, press enter, type the next one. Pasting several lines adds them all. */
@Composable
private fun AddBar(accent: Color, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    fun add() {
        if (text.isNotBlank()) onAdd(text)
        text = ""
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            TextField(
                value = text,
                onValueChange = { new ->
                    // A paste with several lines adds them at once.
                    if (new.contains('\n') && new.lines().count { it.isNotBlank() } > 1) {
                        onAdd(new)
                        text = ""
                    } else {
                        text = new.replace("\n", "")
                    }
                },
                placeholder = { Text("Add a thing…") },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { add() }),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
            Spacer(Modifier.width(8.dp))
            AnimatedVisibility(text.isNotBlank(), enter = fadeIn(), exit = fadeOut()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(accent).clickable { add() },
                ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Add", tint = Color.White)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListSheet(list: TodoListEntity, trips: List<TripChoice>, onDismiss: () -> Unit, onSave: (TodoListEntity) -> Unit, onDelete: (() -> Unit)?) {
    var name by remember { mutableStateOf(list.name) }
    var emoji by remember { mutableStateOf(list.emoji.ifEmpty { "✨" }) }
    var trip by remember { mutableStateOf(list.tripName) }
    var mode by remember { mutableStateOf(LogMode.of(list)) }
    // Ones still to come or going on first: those are the ones a list is for.
    val today = java.time.LocalDate.now().toEpochDay()
    val tripsShown = trips.sortedWith(compareBy({ (it.endEpochDay ?: Long.MAX_VALUE) < today }, { it.startEpochDay ?: Long.MAX_VALUE })).take(8)
    EditorSheet(
        title = if (list.id == 0L) "New list" else "Edit list",
        onDismiss = onDismiss,
        canSave = name.isNotBlank(),
        onSave = { onSave(list.copy(name = name.trim(), emoji = emoji, tripName = trip, logMode = mode.ordinal)) },
        deleteNote = "The list and everything on it goes.",
        onDelete = onDelete,
    ) {
        Field(name, { name = it }, "Name", placeholder = "Goa trip, Room & laptop…")
        FieldLabel("Emoji")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            emojis.forEach { e ->
                FilterChip(selected = e == emoji, onClick = { emoji = e }, label = { Text(e, fontSize = 20.sp) })
            }
        }
        if (tripsShown.isNotEmpty() || trip != null) {
            FieldLabel("For a trip?")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = trip == null, onClick = { trip = null }, label = { Text("No trip") })
                (tripsShown.map { it.name } + listOfNotNull(trip).filter { t -> tripsShown.none { it.name == t } }).forEach { t ->
                    FilterChip(selected = trip == t, onClick = { trip = t; if (emoji == "✨") emoji = "✈️" }, label = { Text("✈️ $t") })
                }
            }
            if (trip != null) Text("What you log from this list goes on the trip.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FieldLabel("When I tick something with a price")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LogMode.entries.forEach { m ->
                Surface(
                    onClick = { mode = m },
                    shape = RoundedCornerShape(14.dp),
                    color = if (m == mode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = if (m == mode) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        androidx.compose.material3.RadioButton(selected = m == mode, onClick = { mode = m })
                        Column(Modifier.padding(start = 6.dp)) {
                            Text(m.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(m.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemSheet(item: TodoItemEntity, accent: Color, onDismiss: () -> Unit, onSave: (TodoItemEntity) -> Unit, onDelete: () -> Unit) {
    var text by remember { mutableStateOf(item.text) }
    var note by remember { mutableStateOf(item.note) }
    var url by remember { mutableStateOf(item.url) }
    var price by remember { mutableStateOf(item.priceMinor?.let { if (it % 100 == 0L) "${it / 100}" else "${it / 100.0}" }.orEmpty()) }
    var daily by remember { mutableStateOf(item.repeatDaily) }
    var remindAt by remember { mutableStateOf(item.remindAtMillis) }
    fun edited() = item.copy(
        remindAtMillis = remindAt,
        text = text.trim(), note = note.trim(), url = url.trim(),
        priceMinor = price.replace(",", "").toDoubleOrNull()?.takeIf { it > 0 }?.let { Math.round(it * 100) },
        repeatDaily = daily,
    )
    val clipboard = LocalClipboardManager.current
    val uri = LocalUriHandler.current
    EditorSheet(
        title = "Details",
        // Closing it keeps what was typed.
        onDismiss = { if (text.isNotBlank()) onSave(edited()) else onDismiss() },
        canSave = text.isNotBlank(),
        onSave = { onSave(edited()) },
        onDelete = onDelete,
    ) {
        Field(text, { text = it }, "What")
        Field(
            note, { note = it }, "Note",
            placeholder = "Which one, size, colour…",
            singleLine = false,
            leading = { Icon(Icons.AutoMirrored.Rounded.Notes, contentDescription = null) },
        )
        Field(
            url, { url = it }, "Link",
            placeholder = "Paste an Amazon, Myntra… link",
            capitals = KeyboardCapitalization.None,
            leading = {
                if (url.isBlank()) Icon(Icons.Rounded.Link, contentDescription = null) else ShopBadge(storeName = "", url = url, size = 24.dp)
            },
        )
        Field(
            price, { price = it.filter { c -> c.isDigit() || c == '.' || c == ',' } }, "Price (optional)",
            placeholder = "Roughly what it costs",
            number = true,
            leading = { Text("₹", style = MaterialTheme.typography.titleMedium) },
        )
        ReminderPicker(remindAt) { remindAt = it }
        com.justtrack.app.ui.sections.OnOff("Repeat every day (a habit)", daily) { daily = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (url.isBlank()) {
                OutlinedButton(onClick = { clipboard.getText()?.text?.trim()?.let { url = it } }, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Paste link")
                }
            } else {
                OutlinedButton(onClick = { runCatching { uri.openUri(url.trim()) } }, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open ${linkTitle(url.trim())}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Quick times, or any day and time. Tap the picked one again to take the reminder off. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderPicker(at: Long?, onPick: (Long?) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val zone = java.time.ZoneId.systemDefault()
    val now = java.time.LocalDateTime.now()
    fun millis(t: java.time.LocalDateTime) = t.atZone(zone).toInstant().toEpochMilli()
    val tonight = now.toLocalDate().atTime(20, 0).let { if (it.isAfter(now.plusMinutes(10))) it else null }
    val saturday = now.toLocalDate().with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.SATURDAY)).atTime(10, 0)
    val quick = listOfNotNull(
        "In 1 hour" to millis(now.plusHours(1).withSecond(0).withNano(0)),
        tonight?.let { "Tonight, 8 PM" to millis(it) },
        "Tomorrow, 9 AM" to millis(now.toLocalDate().plusDays(1).atTime(9, 0)),
        "Sat, 10 AM" to millis(saturday),
    )
    fun pickAny() {
        val start = at?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() } ?: now.plusHours(1)
        android.app.DatePickerDialog(context, { _, y, m, d ->
            android.app.TimePickerDialog(context, { _, h, min ->
                onPick(millis(java.time.LocalDateTime.of(y, m + 1, d, h, min)))
            }, start.hour, start.minute, android.text.format.DateFormat.is24HourFormat(context)).show()
        }, start.year, start.monthValue - 1, start.dayOfMonth).apply { datePicker.minDate = System.currentTimeMillis() - 1000 }.show()
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                if (at == null) "Remind me" else "Reminder: ${whenText(at)}",
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp).weight(1f),
            )
            if (at != null) TextButton(onClick = { onPick(null) }) { Text("Remove") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            quick.forEach { (label, time) ->
                FilterChip(selected = at == time, onClick = { onPick(if (at == time) null else time) }, label = { Text(label) })
            }
            FilterChip(selected = at != null && quick.none { it.second == at }, onClick = { pickAny() }, label = { Text("Pick a day…") })
        }
    }
}

/** On a trip's page: the lists made for it. */
@Composable
fun TripListsCard(lists: List<PinnedList>, onOpen: (Long) -> Unit, onMakePacking: (() -> Unit)? = null) {
    val packing = onMakePacking?.takeIf { lists.none { it.list.name.contains("pack", ignoreCase = true) } }
    if (lists.isEmpty() && packing == null) return
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Lists for this trip", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            lists.forEach { p ->
                val accent = accentOf(p.list)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpen(p.list.id) }.padding(vertical = 4.dp),
                ) {
                    Text(p.list.emoji.ifEmpty { "📝" }, fontSize = 22.sp)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(p.list.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(p.next?.let { "Next: $it" } ?: if (p.total == 0) "Empty" else "All done 🎉", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("${p.done}/${p.total}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accent)
                }
            }
            if (packing != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { packing() }.padding(vertical = 4.dp),
                ) {
                    Text("🎒", fontSize = 22.sp)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text("Make a packing list", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                        Text("Started from your tickets and nights away, reminded the evening before", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** What was found in a paste: tap one to leave it out, then add the rest. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoundSheet(found: List<String>, accent: Color, onDismiss: () -> Unit, onAdd: (List<String>) -> Unit) {
    var off by remember(found) { mutableStateOf(emptySet<String>()) }
    val picked = found.filter { it !in off }
    EditorSheet(title = "Found ${found.size} things", onDismiss = onDismiss) {
        Text(
            "Tap any to leave it out.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            found.forEach { thing ->
                val on = thing !in off
                Surface(
                    onClick = { off = if (on) off + thing else off - thing },
                    shape = RoundedCornerShape(14.dp),
                    color = if (on) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, if (on) accent else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        if (on) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            if (thing.startsWith("http")) linkTitle(thing) else thing,
                            style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (on) null else TextDecoration.LineThrough,
                            color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        androidx.compose.material3.Button(
            enabled = picked.isNotEmpty(),
            onClick = { onAdd(picked) },
            shape = RoundedCornerShape(14.dp),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) { Text(if (picked.isEmpty()) "Nothing picked" else "Add ${picked.size}") }
    }
}

/** Something shared from another app (a WhatsApp message, a link): which things, and to which list. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShareToListSheet(
    text: String,
    lists: List<TodoListEntity>,
    onDismiss: () -> Unit,
    onAdd: (Long?, String, List<String>) -> Unit,
    header: @Composable () -> Unit,
) {
    val found = remember(text) { ListParser.parse(text).ifEmpty { listOf(text.trim()).filter { it.isNotEmpty() } } }
    var off by remember(text) { mutableStateOf(emptySet<String>()) }
    // The list used last comes first; else a new one.
    var target by remember { mutableStateOf(lists.firstOrNull { it.isPinned }?.id ?: lists.lastOrNull()?.id) }
    var newName by remember { mutableStateOf("") }
    val picked = found.filter { it !in off }
    val accent = lists.firstOrNull { it.id == target }?.let(::accentOf) ?: accents.first()
    EditorSheet(title = if (found.size == 1) "Add to a list" else "Found ${found.size} things", onDismiss = onDismiss) {
        header()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            found.forEach { thing ->
                val on = thing !in off
                Surface(
                    onClick = { off = if (on) off + thing else off - thing },
                    shape = RoundedCornerShape(14.dp),
                    color = if (on) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, if (on) accent else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        if (thing.startsWith("http")) linkTitle(thing) else thing,
                        textDecoration = if (on) null else TextDecoration.LineThrough,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
        FieldLabel("To")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            lists.forEach { l ->
                FilterChip(selected = target == l.id, onClick = { target = l.id }, label = { Text("${l.emoji.ifEmpty { "✨" }} ${l.name}") })
            }
            FilterChip(selected = target == null, onClick = { target = null }, label = { Text("＋ New list") })
        }
        if (target == null) Field(newName, { newName = it }, "New list's name", placeholder = "Goa trip, Groceries…")
        androidx.compose.material3.Button(
            enabled = picked.isNotEmpty() && (target != null || newName.isNotBlank()),
            onClick = { onAdd(target, newName.trim(), picked) },
            shape = RoundedCornerShape(14.dp),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) { Text("Add ${picked.size}") }
    }
}

/** A list pinned to Home. */
class PinnedList(val list: TodoListEntity, val done: Int, val total: Int, val next: String?) {
    companion object {
        fun of(lists: List<TodoListEntity>, items: List<TodoItemEntity>): List<PinnedList> =
            lists.filter { it.isPinned && !it.isArchived }.map { l ->
                val mine = items.filter { it.listId == l.id }
                PinnedList(l, mine.count { it.isDone }, mine.size, mine.firstOrNull { !it.isDone }?.text)
            }
    }
}

/** Pinned lists, as small cards under the month on Home. */
@Composable
fun PinnedListsStrip(pinned: List<PinnedList>, onMeDue: Int = 0, onOpenOnMe: () -> Unit = {}, onOpen: () -> Unit) {
    if (pinned.isEmpty() && onMeDue <= 0) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        // What's on you today sits with the pinned lists, in the same kind of pill.
        if (onMeDue > 0) {
            val accent = MaterialTheme.colorScheme.tertiary
            Surface(onClick = onOpenOnMe, shape = RoundedCornerShape(16.dp), color = accent.copy(alpha = 0.14f)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(30.dp).clip(CircleShape).background(accent.copy(alpha = 0.2f))) {
                        androidx.compose.material3.Icon(com.justtrack.app.ui.onMeIcon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("On me", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            if (onMeDue == 1) "1 thing today" else "$onMeDue things today",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        )
                    }
                }
            }
        }
        pinned.forEach { p ->
            val accent = accentOf(p.list)
            Surface(onClick = onOpen, shape = RoundedCornerShape(16.dp), color = accent.copy(alpha = 0.14f)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { if (p.total == 0) 0f else p.done / p.total.toFloat() },
                            color = accent,
                            trackColor = accent.copy(alpha = 0.2f),
                            strokeWidth = 3.dp,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier.size(30.dp),
                        )
                        Text(p.list.emoji.ifEmpty { "✨" }, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(p.list.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            if (p.total > 0 && p.done == p.total) "All done 🎉" else p.next?.let { "Next: $it" } ?: "${p.done}/${p.total}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 160.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Things bought for this list's trip without being on the list, like trekking shoes: tagged
 * "Bought for" the trip when they were logged. Your own spending, apart from the trip's total.
 */
@Composable
private fun BoughtOffList(rows: List<com.justtrack.app.data.local.TransactionDetailRow>, accent: Color, onOpen: (com.justtrack.app.data.local.TransactionDetailRow) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)) {
            Text("Bought off the list", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            val currency = rows.first().currency
            Text(
                com.justtrack.app.domain.MoneyFormat.format(rows.filter { it.currency == currency }.sumOf { it.amountMinor }, currency, masked = false),
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accent,
            )
        }
        rows.forEach { tx ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpen(tx) }.padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Text("🛍️", modifier = Modifier.padding(end = 10.dp))
                Column(Modifier.weight(1f)) {
                    Text(tx.description.ifBlank { tx.categoryName ?: "Expense" }, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Text(
                        java.time.LocalDate.ofEpochDay(tx.dateEpochDay).format(java.time.format.DateTimeFormatter.ofPattern("d MMM")),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(com.justtrack.app.domain.MoneyFormat.format(tx.amountMinor, tx.currency, masked = false), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
