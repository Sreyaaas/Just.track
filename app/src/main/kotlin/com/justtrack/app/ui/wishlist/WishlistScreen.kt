package com.justtrack.app.ui.wishlist

import android.content.Intent
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.background
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import com.justtrack.app.data.local.Feature
import com.justtrack.app.ui.sections.SaveTo
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.WishlistStatus
import com.justtrack.app.domain.LifeHoursHelper
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.ParsedWishlistShare
import com.justtrack.app.domain.WishlistHints
import com.justtrack.app.domain.WishlistShareParser
import com.justtrack.app.domain.todayLocal
import com.justtrack.app.ui.sections.Choices
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.EmptyNote
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.SectionPage
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.launch

@Composable
fun WishlistScreen(
    items: List<WishlistItemEntity>,
    pendingShared: ParsedWishlistShare?,
    currency: String,
    monthlyIncomeMinor: Long,
    monthlyWorkHours: Int,
    onBack: () -> Unit,
    onClearPendingShared: () -> Unit,
    onSaveItem: (WishlistItemEntity) -> Unit,
    onMoveItem: (WishlistItemEntity, WishlistStatus) -> Unit,
    onLogItem: (WishlistItemEntity) -> Unit,
    onDeleteItem: (Long) -> Unit,
    transactions: List<TransactionDetailRow> = emptyList(),
    /** Where something shared can go, the wishlist included. */
    shareTo: List<Feature> = emptyList(),
    onMoveShared: (Feature) -> Unit = {},
) {
    val habits = remember(transactions, currency, monthlyIncomeMinor) {
        WishlistHints.learn(transactions, todayLocal(), currency, monthlyIncomeMinor)
    }
    val masked = LocalPrivacyBlur.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var shown by remember { mutableStateOf(WishlistStatus.WAITING) }
    var editing by remember { mutableStateOf<WishlistItemEntity?>(null) }
    var openId by remember { mutableStateOf<Long?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var prefill by remember { mutableStateOf<ParsedWishlistShare?>(null) }
    var playing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<WishlistItemEntity?>(null) }
    var celebrating by remember { mutableStateOf<WishlistItemEntity?>(null) }
    LaunchedEffect(pendingShared) {
        if (pendingShared != null) {
            editing = null
            prefill = pendingShared
            showEditor = true
            onClearPendingShared()
        }
    }

    fun move(item: WishlistItemEntity, to: WishlistStatus) {
        onMoveItem(item, to)
        if (to == WishlistStatus.BOUGHT) celebrating = item
        else scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val said = if (to == WishlistStatus.SKIPPED) "Skipped ${item.title.take(30)}" else "${item.title.take(30)} is back on your list"
            // Put back exactly as it was, whichever list it came from.
            if (snackbar.showSnackbar(said, actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) onMoveItem(item, item.status)
        }
    }

    fun delete(item: WishlistItemEntity) {
        onDeleteItem(item.id)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar("Deleted ${item.title.take(30)}", actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) onMoveItem(item, item.status)
        }
    }
    deleting?.let { item ->
        com.justtrack.app.ui.sections.ConfirmDelete(
            "Delete ${item.title.take(40)}?", "It goes from your wishlist for good. To keep a record of what you didn't buy, skip it instead.", { deleting = null }, confirm = "Delete",
        ) { showEditor = false; prefill = null; delete(item) }
    }
    if (playing) ThisOrThat(items.filter { it.status == WishlistStatus.WAITING }, { playing = false }) { winner ->
        playing = false
        if (winner.coolDownDays != 1) onSaveItem(winner.copy(coolDownDays = 1))
    }

    celebrating?.let { item ->
        Bought(
            item,
            onAdd = { celebrating = null; onLogItem(item) },
            onUndo = { celebrating = null; onMoveItem(item, item.status) },
            onDismiss = { celebrating = null },
        )
    }
    items.firstOrNull { it.id == openId }?.let { item ->
        WishSheet(
            item,
            ideas = if (item.status == WishlistStatus.WAITING) remember(habits, item.priceMinor, item.currency, masked) { habits.hints(item.priceMinor, item.currency, masked).map { it.title } } else emptyList(),
            hours = LifeHoursHelper.formatWorkHours(item.priceMinor, monthlyIncomeMinor, monthlyWorkHours),
            onMove = { openId = null; move(item, it) },
            onSave = onSaveItem,
            onDismiss = { openId = null },
        )
    }
    if (showEditor) {
        WishEditor(
            initial = editing, sharedPrefill = prefill, currency = currency, monthlyIncomeMinor = monthlyIncomeMinor, monthlyWorkHours = monthlyWorkHours,
            habits = habits,
            shareTo = shareTo,
            onMoveShared = { showEditor = false; prefill = null; onMoveShared(it) },
            onDismiss = { showEditor = false; prefill = null },
            onSave = { onSaveItem(it); showEditor = false; prefill = null },
            onDelete = { id -> deleting = items.firstOrNull { it.id == id } },
        )
    }

    val list = remember(items, shown) {
        items.filter { it.status == shown }.sortedWith(
            if (shown == WishlistStatus.WAITING) {
                compareBy<WishlistItemEntity> { when (it.coolDownDays) { 1 -> 0; 3 -> 2; else -> 1 } }.thenByDescending { it.createdAtEpochDay }.thenByDescending { it.id }
            } else {
                compareByDescending<WishlistItemEntity> { it.resolvedAtEpochDay ?: 0L }.thenByDescending { it.id }
            },
        )
    }
    SectionPage("Wishlist", onBack, "Add", { editing = null; prefill = null; showEditor = true }, snackbar = snackbar) {
        item(key = "tabs") { WishTabs(WishlistStatus.entries.associateWith { s -> items.count { it.status == s } }, shown) { shown = it } }
        if (list.isEmpty()) {
            item {
                when (shown) {
                    WishlistStatus.WAITING -> EmptyNote(Icons.Rounded.FavoriteBorder, "What do you want?", "Tap Add, or share a product to just.track from any shopping app.")
                    WishlistStatus.BOUGHT -> EmptyNote(Icons.Rounded.Celebration, "Nothing bought yet", "Things you tick off go here.")
                    WishlistStatus.SKIPPED -> EmptyNote(Icons.Rounded.FavoriteBorder, "Nothing skipped", "Changed your mind about something? Skip it and see what you kept.")
                }
            }
        } else {
            item(key = "hero") {
                val total = MoneyFormat.format(list.filter { it.currency == currency }.sumOf { it.priceMinor }, currency, masked = masked)
                WishHero(shown, list.size, total, onPlay = { playing = true }.takeIf { shown == WishlistStatus.WAITING && list.size > 1 })
            }
            items(list, key = { it.id }) { item ->
                WishCard(
                    item,
                    idea = if (item.status == WishlistStatus.WAITING) remember(habits, item.priceMinor, item.currency, masked) { habits.oneLine(item.priceMinor, item.currency, masked) } else null,
                    onOpen = { openId = item.id },
                    onEdit = { editing = item; prefill = null; showEditor = true },
                    onMove = { move(item, it) },
                    onLog = { onLogItem(item) },
                    onDelete = { deleting = item },
                )
            }
        }
    }
}

internal fun tabName(status: WishlistStatus) = when (status) {
    WishlistStatus.WAITING -> "Want"
    WishlistStatus.BOUGHT -> "Bought"
    WishlistStatus.SKIPPED -> "Skipped"
}

@Composable
private fun WishCard(
    item: WishlistItemEntity,
    idea: String?,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onMove: (WishlistStatus) -> Unit,
    onLog: () -> Unit,
    onDelete: () -> Unit,
) {
    val masked = LocalPrivacyBlur.current
    var menu by remember { mutableStateOf(false) }
    val waiting = item.status == WishlistStatus.WAITING
    val skipped = item.status == WishlistStatus.SKIPPED
    // Hung a little crooked, each its own way.
    Surface(
        onClick = onOpen, shape = TagShape, color = if (skipped) MaterialTheme.colorScheme.surfaceContainerHigh else paperOf(item),
        contentColor = if (skipped) MaterialTheme.colorScheme.onSurface else TagInk,
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).rotate(if (skipped) 0f else if (item.id % 2 == 0L) -0.8f else 0.8f),
    ) {
        Column(Modifier.padding(start = 42.dp, top = 10.dp, end = 6.dp, bottom = 14.dp)) {
            Row {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    ShopBadge(item.storeName, item.url, size = 30.dp)
                    val about = if (waiting) item.storeName else listOfNotNull(item.storeName.ifBlank { null }, item.resolvedAtEpochDay?.let(::dayText)).joinToString(" · ")
                    Text(about, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (item.status == WishlistStatus.BOUGHT) Stamp("Got it") else if (waiting && item.coolDownDays == 1) Stamp("Must have")
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "More for ${item.title}") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        @Composable
                        fun choice(label: String, run: () -> Unit) = DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; run() })
                        if (!waiting) choice("Put back on the list") { onMove(WishlistStatus.WAITING) }
                        if (item.status != WishlistStatus.BOUGHT && !waiting) choice("I bought it") { onMove(WishlistStatus.BOUGHT) }
                        if (item.status == WishlistStatus.BOUGHT) {
                            choice("I skipped it") { onMove(WishlistStatus.SKIPPED) }
                            choice("Add to expenses") { onLog() }
                        }
                        choice("Edit") { onEdit() }
                        choice("Delete") { onDelete() }
                    }
                }
            }
            Column(Modifier.padding(end = 12.dp)) {
                Text(
                    item.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, textDecoration = if (skipped) TextDecoration.LineThrough else null),
                )
                Text(
                    (if (skipped) "+" else "") + MoneyFormat.format(item.priceMinor, item.currency, masked = masked),
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold), maxLines = 1,
                    color = if (skipped) LocalTrackerColors.current.income else TagInk,
                )
                if (idea != null) Text(idea, style = MaterialTheme.typography.bodyMedium)
                if (waiting || item.url.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        if (waiting) {
                            Button(onClick = { onMove(WishlistStatus.BOUGHT) }, colors = ButtonDefaults.buttonColors(containerColor = TagInk, contentColor = Color.White)) { Text("Bought it") }
                            TextButton(onClick = { onMove(WishlistStatus.SKIPPED) }, colors = ButtonDefaults.textButtonColors(contentColor = TagInk)) { Text("Skip") }
                        }
                        Spacer(Modifier.weight(1f))
                        if (item.url.isNotBlank()) IconButton(onClick = openLink(item)) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open the link for ${item.title}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun openLink(item: WishlistItemEntity): () -> Unit {
    val context = LocalContext.current
    return {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, item.url.toUri())) }
            .onFailure { Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show() }
    }
}

/** Something on the list, to look at. Changing it is in the three dots on the list. */
@Composable
private fun WishSheet(item: WishlistItemEntity, ideas: List<String>, hours: String?, onMove: (WishlistStatus) -> Unit, onSave: (WishlistItemEntity) -> Unit, onDismiss: () -> Unit) {
    val waiting = item.status == WishlistStatus.WAITING
    val days = today() - item.createdAtEpochDay
    EditorSheet(item.title, onDismiss) {
        Surface(shape = TagShape, color = paperOf(item), contentColor = TagInk, modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(start = 42.dp, top = 22.dp, end = 20.dp, bottom = 22.dp)) {
                if (item.storeName.isNotBlank() || shopFor(item.storeName, item.url) != null || com.justtrack.app.ui.components.brandLogoFor(item.storeName, item.url) != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShopBadge(item.storeName, item.url, size = 24.dp)
                        if (item.storeName.isNotBlank()) Text(item.storeName, style = MaterialTheme.typography.titleSmall)
                    }
                }
                Text(
                    MoneyFormat.format(item.priceMinor, item.currency, masked = LocalPrivacyBlur.current),
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1,
                )
                Text(
                    when {
                        item.status == WishlistStatus.BOUGHT -> "Bought" + item.resolvedAtEpochDay?.let { " " + dayText(it) }.orEmpty()
                        item.status == WishlistStatus.SKIPPED -> "Skipped" + item.resolvedAtEpochDay?.let { " " + dayText(it) }.orEmpty()
                        days <= 0L -> "Added today"
                        days == 1L -> "Added yesterday"
                        else -> "On your list for $days days"
                    } + if (waiting && item.coolDownDays != 2) ", " + priorityLabel(item.coolDownDays).lowercase() else "",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (item.url.isNotBlank()) {
            Button(onClick = openLink(item), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(20.dp))
                Text(if (item.storeName.isBlank()) "Open link" else "Open in ${item.storeName.take(24)}")
            }
        }
        if (item.notes.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FieldLabel("Note")
                Text(item.notes, style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (waiting && (ideas.isNotEmpty() || hours != null)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ways to get there", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                (ideas + listOfNotNull(hours?.let { "It costs $it" })).forEachIndexed { i, way ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(14.dp),
                    ) {
                        Text("${i + 1}", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                        Text(way, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        if (waiting && com.justtrack.app.Experiments.ON) {
            var asking by androidx.compose.runtime.saveable.rememberSaveable(item.id) { mutableStateOf(false) }
            var note by remember { mutableStateOf<String?>(null) }
            if (!asking) SmallButton("Is it worth it?") { asking = true }
            else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldLabel("Is it worth it?")
                Text("An AI app looks up today's price, the next sale and what owners say. Its answer is kept in the note.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                com.justtrack.app.ui.sections.AskAi(prompt = { com.justtrack.app.domain.HelpAi.worthPrompt(item) }, note = note) { answer ->
                    val said = com.justtrack.app.domain.HelpAi.readWorth(answer)
                    if (said == null) note = "Couldn't find a verdict in what you copied. Copy the AI's whole answer and try again."
                    else { onSave(item.copy(notes = said.into(item.notes))); asking = false }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (waiting) {
                SmallButton("Bought it") { onMove(WishlistStatus.BOUGHT) }
                SmallButton("Skip", filled = false) { onMove(WishlistStatus.SKIPPED) }
            } else {
                SmallButton("Put back on the list", filled = false) { onMove(WishlistStatus.WAITING) }
            }
        }
    }
}

/** Confetti for getting what was wanted. A slip of the finger is undone here too, before anything is logged. */
@Composable
private fun Bought(item: WishlistItemEntity, onAdd: () -> Unit, onUndo: () -> Unit, onDismiss: () -> Unit) {
    val waited = today() - item.createdAtEpochDay
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.padding(horizontal = 32.dp).fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(24.dp)) {
                    Icon(Icons.Rounded.Celebration, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
                    Text("Hurray, it's yours!", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
                    Text(
                        item.title + if (waited >= 2) ", after $waited days of wanting it" else "",
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                    Button(onClick = onAdd, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        Text("Add ${MoneyFormat.format(item.priceMinor, item.currency, masked = LocalPrivacyBlur.current)} to expenses")
                    }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = onUndo) { Text("Undo") }
                        TextButton(onClick = onDismiss) { Text("Not now") }
                    }
                }
            }
            Confetti(Modifier.fillMaxSize())
        }
    }
}

private class Scrap(val x: Float, val delay: Float, val speed: Float, val sway: Float, val turns: Float, val size: Float, val color: Color)

@Composable
private fun Confetti(modifier: Modifier) {
    if (!LocalAnimationsEnabled.current) return
    val scraps = remember {
        val colors = listOf(0xFFFFC233, 0xFFEF5B5B, 0xFF3FB68B, 0xFF4D8DF7, 0xFFB56BF2, 0xFFFF8A3D).map(::Color)
        val random = Random(7)
        List(90) { Scrap(random.nextFloat(), random.nextFloat() * 0.35f, 0.8f + random.nextFloat() * 0.7f, random.nextFloat() * 2f - 1f, 1f + random.nextFloat() * 4f, 0.7f + random.nextFloat() * 0.7f, colors.random(random)) }
    }
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(3_200, easing = LinearEasing)) }
    Canvas(modifier) {
        scraps.forEach { scrap ->
            val t = (time.value - scrap.delay) * 1.6f * scrap.speed
            if (t <= 0f || time.value >= 1f) return@forEach
            val at = Offset(size.width * scrap.x + scrap.sway * 40.dp.toPx() * sin(t * 2 * PI.toFloat()), -20.dp.toPx() + t * (size.height + 40.dp.toPx()))
            val paper = Size(7.dp.toPx() * scrap.size, 12.dp.toPx() * scrap.size)
            rotate(scrap.turns * 360f * t, at) {
                drawRoundRect(scrap.color, at - Offset(paper.width / 2, paper.height / 2), paper, CornerRadius(2.dp.toPx()))
            }
        }
    }
}

@Composable
private fun WishEditor(
    initial: WishlistItemEntity?,
    sharedPrefill: ParsedWishlistShare?,
    currency: String,
    monthlyIncomeMinor: Long,
    monthlyWorkHours: Int,
    habits: WishlistHints.Habits,
    shareTo: List<Feature>,
    onMoveShared: (Feature) -> Unit,
    onDismiss: () -> Unit,
    onSave: (WishlistItemEntity) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var pasteInput by remember { mutableStateOf("") }
    var title by remember { mutableStateOf(initial?.title ?: sharedPrefill?.title ?: "") }
    var storeName by remember { mutableStateOf(initial?.storeName ?: sharedPrefill?.storeName ?: "") }
    var url by remember { mutableStateOf(initial?.url ?: sharedPrefill?.url ?: "") }
    var priorityCode by remember {
        mutableStateOf(
            when (initial?.coolDownDays) {
                1, 2, 3 -> initial.coolDownDays
                else -> 2
            },
        )
    }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var priceText by remember {
        mutableStateOf(
            initial?.let { MoneyFormat.formatPlainNumber(it.priceMinor) }
                ?: sharedPrefill?.priceMinor?.let { MoneyFormat.formatPlainNumber(it) }
                ?: "",
        )
    }

    val price = parseMinor(priceText) ?: 0L
    EditorSheet(
        if (initial == null) "Add to wishlist" else "Edit",
        onDismiss,
        canSave = title.isNotBlank() && price > 0L,
        onSave = {
            onSave(
                (initial ?: WishlistItemEntity(title = title.trim(), priceMinor = price, currency = currency, createdAtEpochDay = today())).copy(
                    title = title.trim(), storeName = storeName.trim(), url = url.trim(), priceMinor = price, coolDownDays = priorityCode, notes = notes.trim(),
                ),
            )
        },
        onDelete = initial?.let { { onDelete(it.id) } },
    ) {
        if (initial == null && sharedPrefill != null && (sharedPrefill.url.isNotBlank() || sharedPrefill.title.isNotBlank())) {
            SaveTo(Feature.WISHLIST, shareTo, onMoveShared)
        }
        if (initial == null && sharedPrefill?.url.isNullOrBlank()) {
            Field(pasteInput, { raw ->
                pasteInput = raw
                val parsed = WishlistShareParser.parse(raw)
                if (parsed.title.isNotBlank()) title = parsed.title
                if (parsed.storeName.isNotBlank()) storeName = parsed.storeName
                if (parsed.url.isNotBlank()) url = parsed.url
                parsed.priceMinor?.let { priceText = MoneyFormat.formatPlainNumber(it) }
            }, "Paste a link", hint = "Fills in what it can")
        }
        Field(title, { title = it }, "What is it")
        Field(priceText, { priceText = it }, "Price (${MoneyFormat.symbolFor(initial?.currency ?: currency).trim()})", number = true)
        // The shop's logo pops in as soon as its name (or link) is one we know.
        val knownShop = com.justtrack.app.ui.components.brandLogoFor(storeName, url) != null || shopFor(storeName, url) != null
        Field(
            storeName,
            { storeName = it },
            "Store",
            leading = if (knownShop) {
                { ShopBadge(storeName, url, size = 26.dp) }
            } else {
                null
            },
        )
        Choices(listOf(1, 2, 3), priorityCode, ::priorityLabel) { priorityCode = it }
        Field(notes, { notes = it }, "Note", singleLine = false)
        if (price > 0L && (initial == null || initial.status == WishlistStatus.WAITING)) {
            val masked = LocalPrivacyBlur.current
            val ideas = remember(habits, price, masked) { habits.hints(price, initial?.currency ?: currency, masked) }
            val hours = LifeHoursHelper.formatWorkHours(price, monthlyIncomeMinor, monthlyWorkHours)
            if (ideas.isNotEmpty() || hours != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FieldLabel("Ways to get there")
                    (ideas.map { it.title } + listOfNotNull(hours?.let { "It costs $it" })).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
}

private fun priorityLabel(code: Int): String = when (code) {
    1 -> "Must have"
    3 -> "Someday"
    else -> "Nice to have"
}
