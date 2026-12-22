package com.justtrack.app.ui.chats

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.PromptStore
import com.justtrack.app.domain.PromptGap
import com.justtrack.app.domain.PromptIdea
import com.justtrack.app.domain.PromptLibrary
import com.justtrack.app.domain.PromptTemplate
import com.justtrack.app.domain.PromptTopic
import com.justtrack.app.domain.Prompts
import com.justtrack.app.ui.components.SlimSearch
import com.justtrack.app.ui.sections.AskAi
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.GroupTitle
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.sections.bleed

private fun look(topic: PromptTopic): Pair<ImageVector, Color> = when (topic) {
    PromptTopic.FOOD -> Icons.Rounded.Restaurant to Color(0xFF43A047)
    PromptTopic.TRAVEL -> Icons.Rounded.Flight to Color(0xFF1E88E5)
    PromptTopic.BUYING -> Icons.Rounded.ShoppingBag to Color(0xFFE91E63)
    PromptTopic.WRITING -> Icons.Rounded.Create to Color(0xFF8E5BD6)
    PromptTopic.WORK -> Icons.Rounded.Work to Color(0xFF8D6E63)
    PromptTopic.LEARNING -> Icons.AutoMirrored.Rounded.MenuBook to Color(0xFFEF8A17)
    PromptTopic.MONEY -> Icons.Rounded.AccountBalanceWallet to Color(0xFF00897B)
    PromptTopic.LIFE -> Icons.Rounded.Home to Color(0xFFE0524A)
    PromptTopic.MINE -> Icons.Rounded.Bookmark to Color(0xFF5C6BC0)
}

@Composable
private fun TopicIcon(topic: PromptTopic, size: Int, on: Boolean = false) {
    val (icon, color) = look(topic)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size.dp).clip(CircleShape).background(if (on) color else color.copy(alpha = 0.16f))) {
        Icon(icon, contentDescription = null, tint = if (on) Color.White else color, modifier = Modifier.size((size / 2).dp))
    }
}

/** What's open over the page: a prompt being asked, or one being made. */
private sealed interface Over {
    data class Ask(val prompt: PromptTemplate, val fill: Map<String, String> = emptyMap()) : Over
    data class Make(val prompt: PromptTemplate) : Over
}

/** Ready questions for everyday things: pick one, answer a couple of gaps, and it opens in your AI app. [making] is the + button. */
@Composable
internal fun PromptsPage(ideas: (List<PromptTemplate>) -> List<PromptIdea>, making: Boolean, onMade: () -> Unit, padding: PaddingValues) {
    val context = LocalContext.current
    var mine by remember { mutableStateOf(PromptStore.mine(context)) }
    var used by remember { mutableStateOf(PromptStore.used(context)) }
    var query by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf<PromptTopic?>(null) }
    var over by remember { mutableStateOf<Over?>(null) }
    val forYou = remember(ideas, mine) { ideas(mine) }
    fun keep(prompt: PromptTemplate) { mine = PromptStore.save(context, prompt); topic = null; query = "" }

    when (val o = over) {
        is Over.Ask -> AskSheet(
            o.prompt, o.fill,
            onAsked = { answers -> if (o.prompt.id != "plain") { PromptStore.asked(context, o.prompt.id, answers); used = PromptStore.used(context) } },
            onEdit = { over = Over.Make(if (o.prompt.topic == PromptTopic.MINE) o.prompt else o.prompt.copy(id = "", about = "", topic = PromptTopic.MINE)) },
            onDismiss = { over = null },
        )
        is Over.Make -> MakeSheet(
            o.prompt, onDismiss = { over = null }, onSave = { keep(it); over = null },
            onDelete = if (o.prompt.id.isEmpty()) null else ({ mine = PromptStore.delete(context, o.prompt.id); over = null }),
        )
        null -> if (making) MakeSheet(null, onDismiss = onMade, onSave = { keep(it); onMade() }, onDelete = null)
    }

    val all = mine + PromptLibrary.all
    val picked = topic?.takeIf { it != PromptTopic.MINE || mine.isNotEmpty() }
    val shown = Prompts.search(all, query).filter { picked == null || query.isNotBlank() || it.topic == picked }
    // What you reach for most comes first; the rest stay by topic.
    val often = if (query.isBlank() && picked == null) shown.filter { (used[it.id] ?: 0) >= 2 }.sortedByDescending { used[it.id] }.take(4) else emptyList()
    val groups = shown.filter { it !in often }.groupBy { it.topic }.entries.sortedBy { if (it.key == PromptTopic.MINE) -1 else it.key.ordinal }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = padding.calculateBottomPadding() + 104.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "search") { SlimSearch(query, { query = it.take(300) }, "What do you need help with?") }
        if (query.isNotBlank()) item(key = "plain") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { over = Over.Ask(PromptLibrary.plain(query)) }.padding(vertical = 10.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.padding(start = 14.dp)) {
                    Text("Ask \"${query.trim()}\"", style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("Worded to get a useful answer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            if (forYou.isNotEmpty() && picked == null) item(key = "ideas") {
                Column(Modifier.padding(top = 8.dp)) {
                    GroupTitle("For you today")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 8.dp).bleed(16.dp).horizontalScroll(rememberScrollState()).height(IntrinsicSize.Max).padding(horizontal = 16.dp),
                    ) {
                        forYou.forEach { idea -> IdeaCard(idea) { over = if (idea.isNew) Over.Make(idea.template) else Over.Ask(idea.template, idea.fill) } }
                    }
                }
            }
            item(key = "topics") {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 14.dp).bleed(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
                    PromptTopic.entries.filter { t -> all.any { it.topic == t } }.sortedBy { it != PromptTopic.MINE }.forEach { t ->
                        val on = picked == t
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(72.dp).clip(RoundedCornerShape(16.dp)).clickable { topic = if (on) null else t }.semantics { selected = on; role = Role.Tab }.padding(vertical = 8.dp),
                        ) {
                            TopicIcon(t, 46, on)
                            Text(
                                t.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.padding(top = 6.dp),
                                color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        if (often.isNotEmpty()) {
            item(key = "often") { Box(Modifier.padding(top = 6.dp)) { GroupTitle("You use these a lot") } }
            items(often, key = { "often-${it.id}" }) { p -> PromptRow(p) { over = Over.Ask(p) } }
        }
        groups.forEach { (t, rows) ->
            if (picked == null) item(key = "title-$t") { Box(Modifier.padding(top = 6.dp)) { GroupTitle(t.label) } }
            items(rows, key = { "row-${it.id}" }) { p -> PromptRow(p) { over = Over.Ask(p) } }
        }
    }
}

@Composable
private fun IdeaCard(idea: PromptIdea, onClick: () -> Unit) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Surface(
        onClick = onClick, shape = RoundedCornerShape(22.dp), color = look(idea.template.topic).second.copy(alpha = if (dark) 0.26f else 0.14f),
        modifier = Modifier.width(190.dp).fillMaxHeight(),
    ) {
        Column(Modifier.padding(16.dp)) {
            TopicIcon(idea.template.topic, 36, on = true)
            Text(
                idea.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp),
            )
            Text(idea.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun PromptRow(prompt: PromptTemplate, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 9.dp)) {
        TopicIcon(prompt.topic, 42)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(prompt.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val about = prompt.about.ifBlank { Prompts.gaps(prompt.text).joinToString(", ") { it.name } }
            if (about.isNotBlank()) Text(about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The gaps to answer, then the AI to ask. What will be sent can always be read and changed first. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AskSheet(prompt: PromptTemplate, fill: Map<String, String>, onAsked: (Map<String, String>) -> Unit, onEdit: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val answers = remember(prompt) { mutableStateMapOf<String, String>().apply { putAll(PromptStore.answers(context)); putAll(fill) } }
    var reading by remember { mutableStateOf(false) }
    var changed by remember { mutableStateOf<String?>(null) }
    val (extra, needed) = remember(prompt) { Prompts.gaps(prompt.text).partition { it.optional } }
    var more by remember { mutableStateOf(extra.size == 1 || extra.any { !answers[it.name].isNullOrBlank() }) }
    fun finished() = changed ?: Prompts.fill(prompt.text, answers)
    EditorSheet(prompt.title, onDismiss) {
        if (prompt.about.isNotBlank()) Text(prompt.about, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        // What has to be said first, then what helps.
        (needed + if (more) extra else emptyList()).forEach { g -> Gap(g, answers[g.name].orEmpty()) { answers[g.name] = it; changed = null } }
        if (!more && extra.isNotEmpty()) SmallButton("Add more detail", filled = false) { more = true }
        if (reading) Field(finished(), { changed = it.take(6_000) }, "What gets sent", singleLine = false)
        AskAi(
            prompt = { finished() }, onAsked = { onAsked(answers.toMap()) }, enabled = changed != null || Prompts.ready(prompt.text, answers),
            toast = "Your question's in. Send it", photos = prompt.photos,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SmallButton(if (reading) "Hide the prompt" else "See the prompt", filled = false) { reading = !reading }
            SmallButton("Copy", filled = false) {
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Prompt", finished()))
                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            }
            if (prompt.id != "plain") SmallButton(if (prompt.topic == PromptTopic.MINE) "Edit" else "Make it mine", filled = false, onClick = onEdit)
        }
        Text("Good answer? Share that chat to just.track and it's kept under Chats.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Gap(gap: PromptGap, value: String, onChange: (String) -> Unit) {
    if (gap.choices.isEmpty()) {
        Field(value, { onChange(it.take(2_000)) }, gap.name, singleLine = false)
        return
    }
    var own by remember { mutableStateOf(value.isNotBlank() && value !in gap.choices) }
    Column {
        FieldLabel(gap.name)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            gap.choices.forEach { c ->
                FilterChip(selected = !own && value == c, onClick = { own = false; onChange(if (value == c) "" else c) }, label = { Text(c.replaceFirstChar { it.uppercase() }) })
            }
            FilterChip(selected = own, onClick = { own = !own; onChange("") }, label = { Text("Other") })
        }
        if (own) Field(value, { onChange(it.take(200)) }, gap.name)
    }
}

/** Three plain questions make a prompt; an AI can write a fuller one. Editing skips straight to the words. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MakeSheet(start: PromptTemplate?, onDismiss: () -> Unit, onSave: (PromptTemplate) -> Unit, onDelete: (() -> Unit)?) {
    val cs = MaterialTheme.colorScheme
    var title by rememberSaveable { mutableStateOf(start?.title.orEmpty()) }
    var text by rememberSaveable { mutableStateOf(start?.text.orEmpty()) }
    var what by rememberSaveable { mutableStateOf("") }
    var changes by rememberSaveable { mutableStateOf("") }
    var shape by rememberSaveable { mutableStateOf<String?>(null) }
    var writing by rememberSaveable { mutableStateOf(start != null) }
    var note by remember { mutableStateOf<String?>(null) }
    EditorSheet(
        if (start == null) "Make a prompt" else if (start.id.isEmpty()) "Your new prompt" else "Edit prompt", onDismiss,
        canSave = title.isNotBlank() && text.isNotBlank(),
        onSave = if (writing) ({
            val base = start ?: PromptTemplate("", "", text = "")
            onSave(base.copy(id = base.id.ifEmpty { "mine-${System.currentTimeMillis()}" }, title = title.trim(), topic = PromptTopic.MINE, text = text.trim()))
        }) else null,
        deleteNote = "\"$title\" will be removed from your prompts.", onDelete = onDelete,
    ) {
        if (writing) {
            Field(title, { title = it.take(50) }, "Name")
            Field(
                text, { text = it.take(4_000) }, "Prompt", singleLine = false,
                hint = "Anything in {curly brackets} is asked each time. {Budget?} can stay empty, {Tone: warm|firm} gives choices.",
            )
            val gaps = Prompts.gaps(text)
            Text(
                if (gaps.isEmpty()) "It won't ask you anything first." else "It will ask for: " + gaps.joinToString(", ") { it.name },
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
            )
        } else {
            Field(what, { what = it.take(300) }, "What do you keep asking for?", placeholder = "A caption for my photos", singleLine = false)
            Field(changes, { changes = it.take(200) }, "What's different each time?", placeholder = "the place, the mood", hint = "Put commas between them. You'll be asked for these.", singleLine = false)
            Column {
                FieldLabel("How do you like the answer?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Prompts.shapes.forEach { (name, _) -> FilterChip(selected = shape == name, onClick = { shape = if (shape == name) null else name }, label = { Text(name) }) }
                }
            }
            Button(
                onClick = { title = what.trim().take(40); text = Prompts.make(what, changes, shape); writing = true }, enabled = what.isNotBlank(),
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
            ) { Text("Make it") }
            Text("Or have an AI write a fuller one, then paste its answer here", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            AskAi(prompt = { Prompts.askToWrite(what, changes, shape) }, enabled = what.isNotBlank(), note = note) { answer ->
                val made = Prompts.parse(answer)
                if (made == null) note = "That doesn't look like its answer. Copy the whole reply, then paste again."
                else { note = null; title = made.first.ifBlank { what.trim().take(40) }; text = made.second; writing = true }
            }
        }
    }
}
