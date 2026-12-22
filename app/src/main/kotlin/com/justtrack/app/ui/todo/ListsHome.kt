package com.justtrack.app.ui.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.data.local.TodoItemEntity
import com.justtrack.app.data.local.TodoListEntity
import com.justtrack.app.domain.ListAi
import com.justtrack.app.domain.ListStarter
import com.justtrack.app.ui.sections.AskAi
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.GroupTitle

/** One list in one row: its emoji in a ring that fills as things are ticked, and what's next on it. */
@Composable
internal fun ListRow(list: TodoListEntity, items: List<TodoItemEntity>, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}, onOpen: () -> Unit) {
    val accent = accentOf(list)
    val cs = MaterialTheme.colorScheme
    val left = items.filter { !it.isDone }.sortedBy { it.sortOrder }
    Surface(onClick = onOpen, shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow, modifier = modifier.fillMaxWidth().alpha(if (list.isArchived) 0.7f else 1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, end = 14.dp, top = 10.dp, bottom = 10.dp)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp)) {
                CircularProgressIndicator(
                    progress = { if (items.isEmpty()) 0f else (items.size - left.size) / items.size.toFloat() },
                    color = accent, trackColor = accent.copy(alpha = 0.18f), strokeWidth = 3.dp, strokeCap = StrokeCap.Round, modifier = Modifier.size(44.dp),
                )
                Text(list.emoji.ifEmpty { "✨" }, fontSize = 20.sp)
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(list.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (list.isPinned) Icon(Icons.Rounded.PushPin, contentDescription = "On Home", tint = cs.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp).size(14.dp))
                }
                Text(
                    listOfNotNull(
                        list.tripName,
                        if (items.isEmpty()) "Empty" else if (left.isEmpty()) "All done" else left.take(3).joinToString(", ") { it.text },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (left.isNotEmpty()) Text("${left.size}", style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant)
            else if (items.isNotEmpty()) Icon(Icons.Rounded.Check, contentDescription = "All done", tint = accent, modifier = Modifier.size(20.dp))
            trailing()
        }
    }
}

/** What's to be reminded about soonest, from every list. */
internal fun LazyListScope.comingUp(lists: List<TodoListEntity>, items: List<TodoItemEntity>, onTick: (TodoItemEntity) -> Unit, onOpen: (Long) -> Unit) {
    val byId = lists.filter { !it.isArchived }.associateBy { it.id }
    val soon = items.filter { !it.isDone && it.remindAtMillis != null && it.listId in byId }.sortedBy { it.remindAtMillis }.take(4)
    if (soon.isEmpty()) return
    item(key = "soon-head") { GroupTitle("Coming up") }
    items(soon, key = { "soon-${it.id}" }) { ItemLine(it, byId[it.listId], onTick = { onTick(it) }) { onOpen(it.listId) } }
}

/** Something on a list, seen from outside it. */
@Composable
internal fun ItemLine(item: TodoItemEntity, list: TodoListEntity?, onTick: () -> Unit, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val late = !item.isDone && (item.remindAtMillis ?: Long.MAX_VALUE) < System.currentTimeMillis()
    Surface(onClick = onOpen, shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 2.dp, end = 14.dp, top = 2.dp, bottom = 2.dp)) {
            IconButton(onClick = onTick) {
                Icon(if (item.isDone) Icons.Rounded.Check else Icons.Rounded.RadioButtonUnchecked, contentDescription = if (item.isDone) "Not done" else "Done", tint = list?.let(::accentOf) ?: cs.primary, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(item.text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(list?.name.orEmpty(), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
            }
            item.remindAtMillis?.let {
                Icon(Icons.Rounded.Alarm, contentDescription = null, tint = if (late) cs.error else cs.onSurfaceVariant, modifier = Modifier.padding(end = 4.dp).size(14.dp))
                Text(whenText(it), style = MaterialTheme.typography.labelMedium, color = if (late) cs.error else cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun Starters(onPick: (ListStarter) -> Unit, onAi: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 12.dp)) {
        GroupTitle("Start from")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            AssistChip(onClick = onAi, label = { Text("A recipe, photo or idea") }, leadingIcon = { Text("✨") })
            ListStarter.entries.forEach { s -> AssistChip(onClick = { onPick(s) }, label = { Text(s.label) }, leadingIcon = { Text(s.emoji) }) }
        }
    }
}

/** What an AI came back with: each one can be left out before it's added. */
@Composable
private fun Things(things: List<ListAi.Thing>, off: Set<Int>, onOff: (Set<Int>) -> Unit) {
    Column {
        things.forEachIndexed { i, t ->
            val on = i !in off
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOff(if (on) off + i else off - i) }.padding(vertical = 7.dp).alpha(if (on) 1f else 0.5f)) {
                Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(horizontal = 8.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.text, style = MaterialTheme.typography.bodyLarge)
                    if (t.note.isNotBlank()) Text(t.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                t.priceMinor?.let { Text(rupees(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

/** Say what it's for, or attach a recipe over there: a whole list comes back. */
@Composable
internal fun MakeListSheet(onDismiss: () -> Unit, onMake: (ListAi.Made) -> Unit) {
    var about by rememberSaveable { mutableStateOf("") }
    var made by remember { mutableStateOf<ListAi.Made?>(null) }
    var off by remember { mutableStateOf(emptySet<Int>()) }
    var note by remember { mutableStateOf<String?>(null) }
    val got = made
    EditorSheet(
        if (got == null) "Make a list" else listOf(got.emoji, got.name.ifBlank { "New list" }).filter { it.isNotBlank() }.joinToString(" "), onDismiss,
        canSave = got != null && off.size < got.things.size,
        onSave = got?.let { g -> { onMake(g.copy(things = g.things.filterIndexed { i, _ -> i !in off })); onDismiss() } },
    ) {
        if (got == null) {
            Field(about, { about = it }, "What's it for?", placeholder = "Biryani for six, a week in Ladakh, a pooja at home…", singleLine = false)
            Text("Have a recipe, a screenshot or a photo of a note? Attach it over there with the question.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AskAi(prompt = { ListAi.makePrompt(about.ifBlank { "what's in the picture or message I attach" }) }, note = note, photos = true) { answer ->
                val read = ListAi.read(answer)
                if (read.things.isEmpty()) note = "No list in what you copied. Copy the AI's whole answer and try again." else made = read
            }
        } else {
            val total = got.things.filterIndexed { i, _ -> i !in off }.sumOf { it.priceMinor ?: 0L }
            if (total > 0L) Text("About ${rupees(total)} in all", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Things(got.things, off) { off = it }
        }
    }
}

/** Two things to ask about a list you have: what's missing from it, and getting it ready for the shop. */
@Composable
internal fun ListHelpSheet(list: TodoListEntity, items: List<TodoItemEntity>, onDismiss: () -> Unit, onAdd: (List<ListAi.Thing>) -> Unit, onShop: (List<TodoItemEntity>) -> Unit) {
    var shop by rememberSaveable { mutableStateOf(false) }
    var things by remember { mutableStateOf(emptyList<ListAi.Thing>()) }
    var off by remember { mutableStateOf(emptySet<Int>()) }
    var note by remember { mutableStateOf<String?>(null) }
    val open = items.filter { !it.isDone }.sortedBy { it.sortOrder }.take(100)
    EditorSheet(
        "Ask about ${list.name}", onDismiss, canSave = off.size < things.size,
        onSave = if (things.isEmpty()) null else ({ onAdd(things.filterIndexed { i, _ -> i !in off }); onDismiss() }),
    ) {
        if (things.isNotEmpty()) Things(things, off) { off = it }
        else {
            com.justtrack.app.ui.sections.Choices(listOf(false, true), shop, { if (it) "Get it shop-ready" else "What did I forget?" }) { shop = it; note = null }
            Text(
                if (shop) "Puts it in the order you'd walk the aisles and estimates the prices you haven't typed." else "Looks at what's on it and suggests what's missing. You pick what to add.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AskAi(
                prompt = { if (shop) ListAi.shopPrompt(open) else ListAi.missingPrompt(list.name, items.map { it.text }, list.tripName) },
                enabled = open.isNotEmpty() || (!shop && items.isNotEmpty()), note = note,
            ) { answer ->
                if (shop) {
                    val placed = ListAi.readShop(answer, open)
                    if (placed.isEmpty()) note = "Nothing to use in what you copied. Copy the AI's whole answer and try again."
                    else { onShop(ListAi.shopReady(open, placed)); onDismiss() }
                } else {
                    val had = items.map { it.text.lowercase() }.toSet()
                    things = ListAi.read(answer).things.filter { it.text.lowercase() !in had }
                    if (things.isEmpty()) note = "Nothing new in what you copied. Copy the AI's whole answer and try again."
                }
            }
        }
    }
}

/** While shopping: what's in the basket so far, and what's still to come. */
@Composable
internal fun BasketBar(items: List<TodoItemEntity>, onLeave: () -> Unit) {
    val got = items.filter { it.isDone }
    val cs = MaterialTheme.colorScheme
    val toGo = items.filter { !it.isDone }
    Surface(shape = RoundedCornerShape(20.dp), color = cs.primaryContainer, contentColor = cs.onPrimaryContainer, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)) {
            Column(Modifier.weight(1f)) {
                val spent = got.sumOf { it.priceMinor ?: 0L }
                val left = toGo.sumOf { it.priceMinor ?: 0L }
                Text(if (spent > 0L) "${rupees(spent)} in the basket" else "${got.size} in the basket", style = MaterialTheme.typography.titleLarge)
                Text(if (toGo.isEmpty()) "That's everything" else "${toGo.size} to go" + if (left > 0L) ", about ${rupees(left)}" else "", style = MaterialTheme.typography.bodyMedium)
            }
            androidx.compose.material3.TextButton(onClick = onLeave, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = cs.onPrimaryContainer)) { Text("Finish") }
        }
    }
}
