package com.justtrack.app.ui.onme

import com.justtrack.app.ui.components.sheetScroll
import com.justtrack.app.ui.components.ModalBottomSheet
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Surface
import androidx.compose.runtime.saveable.rememberSaveable
import com.justtrack.app.domain.OnMeAi
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Close
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.OnMe
import com.justtrack.app.domain.OnMeDraft
import com.justtrack.app.domain.OnMeItem
import com.justtrack.app.domain.OnMeState
import com.justtrack.app.domain.OnMeWay
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Promises kept in a file of their own, like the tickets wallet; every change re-arms the reminders. */
object OnMeStore {
    private val state = MutableStateFlow<List<OnMeItem>?>(null)
    private fun file(context: Context) = File(context.applicationContext.filesDir, "on_me.json")

    @Synchronized
    fun flow(context: Context): StateFlow<List<OnMeItem>?> {
        if (state.value == null) state.value = com.justtrack.app.data.local.SafeFile.read(file(context), emptyList()) { OnMe.decodeOrNull(it) }
        return state
    }

    fun all(context: Context): List<OnMeItem> = flow(context).value.orEmpty()

    fun find(context: Context, id: Long): OnMeItem? = all(context).firstOrNull { it.id == id }

    @Synchronized
    fun save(context: Context, list: List<OnMeItem>) {
        state.value = list
        com.justtrack.app.data.local.SafeFile.write(file(context), OnMe.encode(list))
        runCatching { com.justtrack.app.notifications.OnMeReminders.syncAll(context) }
    }

    fun put(context: Context, item: OnMeItem) {
        val now = all(context)
        save(context, if (now.any { it.id == item.id }) now.map { if (it.id == item.id) item else it } else now + item)
    }

    fun remove(context: Context, id: Long) {
        com.justtrack.app.notifications.OnMeReminders.cancel(context, id)
        save(context, all(context).filterNot { it.id == id })
    }

    /**
     * Ticked off; [waiting] keeps it open as "waiting on them" with a follow-up in a few days. One that repeats leaves
     * its next one behind: gives that one's id, so Undo can take it away again.
     */
    @Synchronized
    fun done(context: Context, id: Long, waiting: Boolean = false): Long? {
        val item = find(context, id)?.takeIf { it.state != OnMeState.DONE } ?: return null
        val today = LocalDate.now().toEpochDay()
        val now = System.currentTimeMillis()
        val list = all(context)
        val next = OnMe.nextTime(item, today, generateSequence(now) { it + 1 }.first { n -> list.none { it.id == n } }, now)
        val closed = if (waiting) item.copy(state = OnMeState.WAITING, followUpDay = today + OnMe.FOLLOW_UP_DAYS, snoozedUntilMillis = null, every = null)
        else item.copy(state = OnMeState.DONE, doneAtMillis = now, snoozedUntilMillis = null, every = null)
        save(context, list.map { if (it.id == id) closed else it } + listOfNotNull(next))
        return next?.id
    }

    fun reopen(context: Context, id: Long) {
        val item = find(context, id) ?: return
        put(context, item.copy(state = OnMeState.OPEN, doneAtMillis = null, nudgedAtMillis = System.currentTimeMillis()))
    }

    fun newId(): Long = System.currentTimeMillis()

    fun from(draft: OnMeDraft): OnMeItem = OnMeItem(
        id = newId(),
        what = draft.what,
        who = draft.who,
        way = draft.way,
        dueDay = draft.dueDay,
        dueMinute = draft.dueMinute,
        link = draft.link,
        every = draft.every,
        createdAtMillis = System.currentTimeMillis(),
    )
}

/** Something shared into the app, or a reminder's item, waiting for the page to open. */
object OnMeTarget {
    var incoming by mutableStateOf<String?>(null)
    var openId by mutableStateOf<Long?>(null)
}

/** The phone's clock for [OnMe.nextNudge]. */
val phoneClock: (Long, Int) -> Long = { day, minute ->
    LocalDate.ofEpochDay(day).atStartOfDay(ZoneId.systemDefault()).plusMinutes(minute.toLong()).toInstant().toEpochMilli()
}

/** Opens the share sheet with "Done ✅ …" for whoever asked. */
fun tellThem(context: Context, item: OnMeItem) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, OnMe.doneMessage(item))
    val chooser = Intent.createChooser(send, if (item.who.isNotBlank()) "Tell ${item.who}" else "Tell them").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}

/** Asks whoever is waiting for one more day, before it's late rather than after. */
fun askMoreTime(context: Context, item: OnMeItem) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, OnMe.moreTimeMessage(item))
    runCatching { context.startActivity(Intent.createChooser(send, "Ask ${item.who}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

fun openLink(context: Context, link: String) {
    val uri = Uri.parse(if (link.startsWith("http", ignoreCase = true)) link else "https://$link")
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** "Today", "Tomorrow 5 pm", "Fri", "25 Dec", "2 days late". */
fun whenLabel(item: OnMeItem, today: Long = LocalDate.now().toEpochDay()): String? {
    val day = item.dueDay ?: return null
    val time = item.dueMinute?.let { " " + LocalTime.of(it / 60, it % 60).format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)).replace(":00", "").lowercase() } ?: ""
    val d = LocalDate.ofEpochDay(day)
    return when (val gap = day - today) {
        in Long.MIN_VALUE..-2L -> "${-gap} days late"
        -1L -> "Since yesterday"
        0L -> "Today$time"
        1L -> "Tomorrow$time"
        in 2L..6L -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + time
        else -> "${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}$time"
    }
}

/** The heading a promise sits under, soonest first. */
internal enum class Bucket(val label: String) { LATE("Late"), TODAY("Today"), TOMORROW("Tomorrow"), WEEK("This week"), LATER("Later"), NO_DAY("No day yet") }

internal fun bucket(item: OnMeItem, today: Long): Bucket {
    val theirs = item.way == OnMeWay.ON_THEM || item.state == OnMeState.WAITING
    val day = (if (theirs) item.followUpDay ?: item.dueDay else item.dueDay) ?: return Bucket.NO_DAY
    return when (day - today) {
        in Long.MIN_VALUE..-1L -> Bucket.LATE
        0L -> Bucket.TODAY
        1L -> Bucket.TOMORROW
        in 2L..6L -> Bucket.WEEK
        else -> Bucket.LATER
    }
}

internal fun sendAsk(context: Context, item: OnMeItem) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, OnMe.askMessage(item))
    runCatching { context.startActivity(Intent.createChooser(send, if (item.who.isNotBlank()) "Ask ${item.who}" else "Ask them").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Type it as you'd say it. What was understood shows above, and the day can be changed with a tap. */
@Composable
internal fun Composer(mine: Boolean, today: Long, people: List<String>, onAdd: (OnMeItem) -> Unit) {
    var typed by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf<Long?>(null) }
    val draft = remember(typed, mine, picked, today) {
        typed.takeIf { it.isNotBlank() }?.let { OnMe.read(it, today, people) }?.let { d ->
            d.copy(way = if (mine) d.way else OnMeWay.ON_THEM, dueDay = picked ?: d.dueDay)
        }
    }
    fun add() {
        val d = draft ?: return
        onAdd(OnMeStore.from(d).let { if (d.way == OnMeWay.ON_THEM && d.dueDay == null) it.copy(followUpDay = today + OnMe.FOLLOW_UP_DAYS) else it })
        typed = ""; picked = null
    }
    if (draft != null) {
        Text(
            listOfNotNull(
                if (draft.way == OnMeWay.ON_THEM) "${draft.who.ifBlank { "They" }} will" else if (draft.who.isNotBlank()) "For ${draft.who}" else "On you",
                whenLabel(OnMeStore.from(draft), today) ?: if (draft.way == OnMeWay.ON_THEM) "ask in ${OnMe.FOLLOW_UP_DAYS} days" else "no day",
                draft.every?.label?.lowercase(),
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Today" to today, "Tomorrow" to today + 1, "Weekend" to OnMe.nextWeekday(today, 5, sameDayCounts = true), "Next week" to OnMe.nextWeekday(today, 0, sameDayCounts = false)).forEach { (label, day) ->
                FilterChip(selected = draft.dueDay == day, onClick = { picked = if (picked == day) null else day }, label = { Text(label) })
            }
        }
    }
    OutlinedTextField(
        value = typed,
        onValueChange = { typed = it },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        placeholder = { Text(if (mine) "What did you say yes to?" else "Who will do what?") },
        trailingIcon = { IconButton(onClick = ::add, enabled = draft != null) { Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Add") } },
        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { add() }),
    )
}

@Composable
internal fun FinishedBar(item: OnMeItem, onUndo: () -> Unit, onTell: () -> Unit, onWait: () -> Unit) {
    val mine = item.way == OnMeWay.ON_ME && item.state == OnMeState.OPEN
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Text("Done: ${item.what}", style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row {
                val color = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.inversePrimary)
                if (mine) {
                    TextButton(onClick = onTell, colors = color) { Text(if (item.who.isNotBlank()) "Tell ${item.who.substringBefore(' ')}" else "Tell them") }
                    TextButton(onClick = onWait, colors = color) { Text("Await reply") }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onUndo, colors = color) { Text("Undo") }
            }
        }
    }
}

/** A long chat in, every open promise out. */
@Composable
internal fun ChatSheet(today: Long, onDismiss: () -> Unit, onSave: (List<OnMeDraft>) -> Unit) {
    var chat by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf(emptyList<OnMeDraft>()) }
    var skip by remember { mutableStateOf(emptySet<Int>()) }
    var note by remember { mutableStateOf<String?>(null) }
    com.justtrack.app.ui.sections.EditorSheet(if (found.isEmpty()) "Find promises in a chat" else "Found ${found.size}", onDismiss) {
        if (found.isEmpty()) {
            OutlinedTextField(chat, { chat = it }, label = { Text("Paste the messages") }, minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
            Text("The chat goes to the AI you pick, so leave out anything private.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            com.justtrack.app.ui.sections.AskAi(prompt = { OnMeAi.prompt(chat, LocalDate.ofEpochDay(today).toString()) }, enabled = chat.isNotBlank(), note = note) { answer ->
                found = OnMeAi.read(answer)
                note = if (found.isEmpty()) "No promises in what you copied. Copy the AI's whole answer and try again" else null
            }
        } else {
            found.forEachIndexed { i, d ->
                val on = i !in skip
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().toggleable(on, role = androidx.compose.ui.semantics.Role.Checkbox) { skip = if (on) skip + i else skip - i }.padding(vertical = 8.dp)) {
                    androidx.compose.material3.Checkbox(checked = on, onCheckedChange = null)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(d.what, style = MaterialTheme.typography.titleMedium)
                        Text(
                            listOfNotNull(if (d.way == OnMeWay.ON_THEM) "On ${d.who.ifBlank { "them" }}" else "On you" + (if (d.who.isNotBlank()) " for ${d.who}" else ""), whenLabel(OnMeStore.from(d), today)).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            val count = found.size - skip.size
            Button(enabled = count > 0, onClick = { onSave(found.filterIndexed { i, _ -> i !in skip }) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Add $count") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OnMeEditor(
    start: OnMeItem,
    isNew: Boolean,
    people: List<String>,
    onDismiss: () -> Unit,
    onSave: (OnMeItem) -> Unit,
    onDelete: () -> Unit,
    onDone: () -> Unit,
) {
    var deleting by remember { mutableStateOf(false) }
    if (deleting) com.justtrack.app.ui.sections.ConfirmDelete("Delete this?", "Its note and reminder go too. This can't be undone.", { deleting = false }, onDelete = onDelete)
    val context = LocalContext.current
    var item by remember(start) { mutableStateOf(start) }
    var pickDay by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val today = LocalDate.now().toEpochDay()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.sheetScroll().imePadding().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(OnMeWay.ON_ME to "On me", OnMeWay.ON_THEM to "On them").forEachIndexed { i, (way, label) ->
                    SegmentedButton(
                        selected = item.way == way,
                        onClick = { item = item.copy(way = way) },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                    ) { Text(label) }
                }
            }
            OutlinedTextField(
                value = item.what,
                onValueChange = { item = item.copy(what = it) },
                label = { Text(if (item.way == OnMeWay.ON_ME) "What you said you'd do" else "What they said they'd do") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = item.who,
                onValueChange = { item = item.copy(who = it) },
                label = { Text(if (item.way == OnMeWay.ON_ME) "Who asked" else "Who") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val suggestions = people.filter { it.isNotBlank() && it != item.who && (item.who.isBlank() || it.contains(item.who, ignoreCase = true)) }.take(6)
            if (suggestions.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                suggestions.forEach { name -> FilterChip(selected = false, onClick = { item = item.copy(who = name) }, label = { Text(name) }) }
            }
            Text("When", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                val weekend = OnMe.nextWeekday(today, 5, sameDayCounts = true)
                val choices = listOf(
                    "Today" to (today to null), "Tonight" to (today to OnMe.TONIGHT), "Tomorrow" to (today + 1 to null),
                    "Weekend" to (weekend to null), "Next week" to (OnMe.nextWeekday(today, 0, false) to null), "No day" to (null to null),
                )
                choices.forEach { (label, pair) ->
                    val (day, minute) = pair
                    FilterChip(
                        selected = item.dueDay == day && (label != "Tonight" || item.dueMinute == OnMe.TONIGHT) && (label != "Today" || item.dueMinute != OnMe.TONIGHT),
                        onClick = {
                            val time = when {
                                minute != null -> minute
                                day == null || item.dueMinute == OnMe.TONIGHT -> null
                                else -> item.dueMinute
                            }
                            item = item.copy(dueDay = day, dueMinute = time, nudgedAtMillis = null, snoozedUntilMillis = null)
                        },
                        label = { Text(label) },
                    )
                }
                FilterChip(selected = false, onClick = { pickDay = true }, label = { Text("Pick a day") })
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(whenLabel(item, today) ?: "No day: one nudge tomorrow morning", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (item.dueDay != null) TextButton(onClick = { pickTime = true }) { Text(if (item.dueMinute == null) "Add a time" else "Change time") }
                if (item.dueMinute != null) TextButton(onClick = { item = item.copy(dueMinute = null) }) { Text("Any time") }
            }
            Text("Again", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                (listOf(null) + com.justtrack.app.domain.OnMeEvery.entries).forEach { every ->
                    FilterChip(selected = item.every == every, onClick = { item = item.copy(every = every, dueDay = if (every != null) item.dueDay ?: today else item.dueDay) }, label = { Text(every?.label ?: "Just once") })
                }
            }
            Steps(item) { item = it }
            OutlinedTextField(
                value = item.link,
                onValueChange = { item = item.copy(link = it.trim()) },
                label = { Text("Link (the portal, the form)") },
                singleLine = true,
                trailingIcon = { if (item.link.isNotBlank()) IconButton(onClick = { openLink(context, item.link) }) { Icon(Icons.Rounded.Link, contentDescription = "Open") } },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = item.note,
                onValueChange = { item = item.copy(note = it) },
                label = { Text("Note") },
                minLines = 1,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isNew) TextButton(onClick = { deleting = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.weight(1f))
                if (!isNew && item.state != OnMeState.DONE) OutlinedButton(onClick = { onSave(item); onDone() }) { Text("Done") }
                Button(
                    onClick = { onSave(item.copy(what = item.what.trim(), who = item.who.trim())) },
                    enabled = item.what.isNotBlank(),
                ) { Text(if (isNew) "Add" else "Save") }
            }
        }
    }
    if (pickDay) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (item.dueDay ?: today) * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { pickDay = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { item = item.copy(dueDay = Math.floorDiv(it, 86_400_000L), nudgedAtMillis = null, snoozedUntilMillis = null) }
                    pickDay = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDay = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
    if (pickTime) {
        val m = item.dueMinute ?: 17 * 60
        val state = rememberTimePickerState(initialHour = m / 60, initialMinute = m % 60)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton(onClick = { item = item.copy(dueMinute = state.hour * 60 + state.minute, nudgedAtMillis = null); pickTime = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancel") } },
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state) } },
        )
    }
}

/** The small steps of a promise: typed, or written by an AI and pasted back. */
@Composable
private fun Steps(item: OnMeItem, onChange: (OnMeItem) -> Unit) {
    var adding by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    fun add() { if (adding.isNotBlank()) onChange(item.copy(steps = item.steps + com.justtrack.app.domain.OnMeStep(adding.trim()))); adding = "" }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Steps", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = { asking = !asking }, enabled = item.what.isNotBlank()) { Text(if (asking) "Close" else "Break it down with an AI") }
    }
    if (asking) com.justtrack.app.ui.sections.AskAi(prompt = { OnMeAi.stepsPrompt(item) }, note = note) { answer ->
        val steps = OnMeAi.readSteps(answer)
        if (steps.isEmpty()) note = "No steps in what you copied. Copy the AI's whole answer and try again."
        else { onChange(item.copy(steps = (item.steps + steps).distinctBy { it.text.lowercase() })); asking = false; note = null }
    }
    item.steps.forEachIndexed { i, step ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Checkbox(step.done, { on -> onChange(item.copy(steps = item.steps.mapIndexed { at, s -> if (at == i) s.copy(done = on) else s })) })
            Text(step.text, style = MaterialTheme.typography.bodyMedium, textDecoration = if (step.done) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f))
            IconButton(onClick = { onChange(item.copy(steps = item.steps.filterIndexed { at, _ -> at != i })) }) { Icon(androidx.compose.material.icons.Icons.Rounded.Close, contentDescription = "Remove step", modifier = Modifier.size(18.dp)) }
        }
    }
    OutlinedTextField(
        adding, { adding = it }, placeholder = { Text("Add a step") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        trailingIcon = { if (adding.isNotBlank()) TextButton(onClick = ::add) { Text("Add") } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }),
    )
}

/** How many are on you today or late, for the chip on Home. */
fun onMeDueCount(items: List<OnMeItem>?, today: Long = LocalDate.now().toEpochDay()): Int =
    items.orEmpty().count { OnMe.isDueBy(it, today) }
