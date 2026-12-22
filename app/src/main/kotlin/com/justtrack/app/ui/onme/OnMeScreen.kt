package com.justtrack.app.ui.onme

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Surface
import androidx.compose.runtime.saveable.rememberSaveable
import com.justtrack.app.domain.OnMeAi
import kotlinx.coroutines.delay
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
import androidx.compose.material3.ModalBottomSheet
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

    /** Ticked off; [waiting] keeps it open as "waiting on them" with a follow-up in a few days. */
    fun done(context: Context, id: Long, waiting: Boolean = false) {
        val item = find(context, id) ?: return
        val today = LocalDate.now().toEpochDay()
        put(
            context,
            if (waiting) item.copy(state = OnMeState.WAITING, followUpDay = today + OnMe.FOLLOW_UP_DAYS, snoozedUntilMillis = null)
            else item.copy(state = OnMeState.DONE, doneAtMillis = System.currentTimeMillis(), snoozedUntilMillis = null),
        )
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
private enum class Bucket(val label: String) { LATE("Late"), TODAY("Today"), TOMORROW("Tomorrow"), WEEK("This week"), LATER("Later"), NO_DAY("No day yet") }

private fun bucket(item: OnMeItem, today: Long): Bucket {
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

/**
 * Two lists, what's on you and what's on them, each in the order it's due. You type at the bottom, a tap on the
 * circle finishes one, and whatever just happened can be undone or told to them from the bar above the keyboard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnMeScreen(people: List<String>, onBack: () -> Unit) {
    val context = LocalContext.current
    val items by remember { OnMeStore.flow(context) }.collectAsState()
    val list = items.orEmpty()
    val today = LocalDate.now().toEpochDay()
    var mine by rememberSaveable { mutableStateOf(true) }
    var person by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<OnMeItem?>(null) }
    var fromChat by rememberSaveable { mutableStateOf(false) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    /** The one just ticked, as it was before. */
    var finished by remember { mutableStateOf<OnMeItem?>(null) }

    LaunchedEffect(Unit) { runCatching { com.justtrack.app.notifications.OnMeReminders.syncAll(context) } }
    // Shared in from another app, or opened from a reminder. A whole chat goes to the AI helper.
    LaunchedEffect(OnMeTarget.incoming) {
        val text = OnMeTarget.incoming ?: return@LaunchedEffect
        OnMeTarget.incoming = null
        editing = OnMeStore.from(OnMe.read(text, today, people)).copy(note = text.takeIf { it.length > 60 }.orEmpty())
    }
    LaunchedEffect(OnMeTarget.openId, items) {
        val id = OnMeTarget.openId ?: return@LaunchedEffect
        val found = list.firstOrNull { it.id == id } ?: return@LaunchedEffect
        OnMeTarget.openId = null
        mine = found.way == OnMeWay.ON_ME && found.state != OnMeState.WAITING
        editing = found
    }
    LaunchedEffect(finished) { if (finished != null) { delay(8_000); finished = null } }

    val onYou = list.filter { it.state == OnMeState.OPEN && it.way == OnMeWay.ON_ME }
    val onThem = list.filter { it.state == OnMeState.WAITING || (it.state == OnMeState.OPEN && it.way == OnMeWay.ON_THEM) }
    val side = if (mine) onYou else onThem
    val names = side.map { it.who.trim() }.filter { it.isNotBlank() }.groupBy { it.lowercase() }.values.sortedByDescending { it.size }.map { it.first() }
    val who = person?.takeIf { p -> names.any { it.equals(p, ignoreCase = true) } }
    val shown = if (who == null) side else side.filter { it.who.trim().equals(who, ignoreCase = true) }
    val groups = shown.groupBy { bucket(it, today) }.toSortedMap()
    val done = list.filter { it.state == OnMeState.DONE }.sortedByDescending { it.doneAtMillis ?: 0L }

    fun finish(item: OnMeItem) { finished = item; OnMeStore.done(context, item.id) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("On me") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
                actions = { TextButton(onClick = { fromChat = true }) { Text("Find in a chat") } },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    finished?.let { item ->
                        FinishedBar(
                            item,
                            onUndo = { OnMeStore.put(context, item); finished = null },
                            onTell = { tellThem(context, item); finished = null },
                            onWait = { OnMeStore.done(context, item.id, waiting = true); finished = null },
                        )
                    }
                    Composer(mine, today, people) { OnMeStore.put(context, it); mine = it.way == OnMeWay.ON_ME; person = null }
                }
            }
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "sides") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(IntrinsicSize.Max)) {
                    val late = onYou.count { bucket(it, today) == Bucket.LATE }
                    val now = onYou.count { bucket(it, today) == Bucket.TODAY }
                    val chase = onThem.count { bucket(it, today) <= Bucket.TODAY }
                    Side("You said you'd", onYou.size, if (late > 0) "$late late" else if (now > 0) "$now today" else if (onYou.isEmpty()) "All clear" else "Nothing today", late > 0, mine, Modifier.weight(1f)) { mine = true }
                    Side("They said they'd", onThem.size, if (chase > 0) "$chase to ask about" else if (onThem.isEmpty()) "All clear" else "Nothing to ask yet", false, !mine, Modifier.weight(1f)) { mine = false }
                }
            }
            if (names.size > 1) item(key = "people") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterChip(selected = who == null, onClick = { person = null }, label = { Text("Everyone") })
                    names.forEach { name -> FilterChip(selected = who.equals(name, ignoreCase = true), onClick = { person = if (who.equals(name, ignoreCase = true)) null else name }, label = { Text(name) }) }
                }
            }
            if (shown.isEmpty()) item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (mine) "Nothing on you" else "Nobody owes you an answer", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                    Text(
                        if (mine) "Next time you say yes to something, type it below the way you'd say it: \"Vishal asked me to send the form by Friday 5pm\". You'll be reminded before it's due."
                        else "When someone says they'll do something, note it here: \"Ravi will send the photos tomorrow\". You'll be reminded to ask.",
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            groups.forEach { (bucket, rows) ->
                item(key = "h" + bucket.name) {
                    Text(
                        if (!mine && bucket <= Bucket.TODAY) "Ask today" + (if (bucket == Bucket.LATE) ", overdue" else "") else bucket.label,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (bucket == Bucket.LATE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.animateItem().padding(top = 14.dp, bottom = 2.dp),
                    )
                }
                items(rows.sortedWith(compareBy({ it.dueDay ?: it.followUpDay }, { it.dueMinute ?: 24 * 60 }, { it.createdAtMillis })), key = { it.id }) { item ->
                    PromiseRow(
                        item, today, Modifier.animateItem(),
                        onOpen = { editing = item },
                        onTick = { finish(item) },
                        action = when {
                            !mine -> "Ask" to {
                                sendAsk(context, item)
                                OnMeStore.put(context, item.copy(followUpDay = today + OnMe.FOLLOW_UP_DAYS, snoozedUntilMillis = null))
                            }
                            bucket <= Bucket.TODAY -> "Tomorrow" to { OnMeStore.put(context, item.copy(dueDay = today + 1, nudgedAtMillis = null, snoozedUntilMillis = null)) }
                            else -> null
                        },
                    )
                }
            }
            if (done.isNotEmpty()) {
                item(key = "doneh") { TextButton(onClick = { showDone = !showDone }) { Text(if (showDone) "Hide done" else "Show ${done.size} done") } }
                if (showDone) items(done.take(50), key = { "d" + it.id }) { item ->
                    PromiseRow(item, today, Modifier.animateItem(), onOpen = { editing = item }, onTick = { OnMeStore.reopen(context, item.id) }, action = null)
                }
            }
        }
    }

    editing?.let { start ->
        OnMeEditor(
            start = start,
            isNew = list.none { it.id == start.id },
            people = people,
            onDismiss = { editing = null },
            onSave = { OnMeStore.put(context, it); editing = null },
            onDelete = { OnMeStore.remove(context, start.id); editing = null },
            onDone = { finish(start); editing = null },
        )
    }
    if (fromChat) ChatSheet(today, onDismiss = { fromChat = false }) { found ->
        val base = OnMeStore.newId()
        // Ids are the time they were made, so several at once each get their own.
        OnMeStore.save(context, OnMeStore.all(context) + found.mapIndexed { i, d -> OnMeStore.from(d).copy(id = base + i) })
        fromChat = false
    }
}

private fun sendAsk(context: Context, item: OnMeItem) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, OnMe.askMessage(item))
    runCatching { context.startActivity(Intent.createChooser(send, if (item.who.isNotBlank()) "Ask ${item.who}" else "Ask them").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
private fun Side(label: String, count: Int, about: String, urgent: Boolean, selected: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        selected = selected, onClick = onPick, shape = RoundedCornerShape(24.dp),
        color = if (selected) scheme.primary else scheme.surfaceContainerHigh, contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        modifier = modifier.fillMaxHeight(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text("$count", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold))
            Text(about, style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (urgent) FontWeight.Bold else FontWeight.Medium), color = if (urgent && !selected) scheme.error else androidx.compose.ui.graphics.Color.Unspecified)
        }
    }
}

/** Type it as you'd say it. What was understood shows above, and the day can be changed with a tap. */
@Composable
private fun Composer(mine: Boolean, today: Long, people: List<String>, onAdd: (OnMeItem) -> Unit) {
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
private fun FinishedBar(item: OnMeItem, onUndo: () -> Unit, onTell: () -> Unit, onWait: () -> Unit) {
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

@Composable
private fun PromiseRow(item: OnMeItem, today: Long, modifier: Modifier, onOpen: () -> Unit, onTick: () -> Unit, action: Pair<String, () -> Unit>?) {
    val context = LocalContext.current
    val done = item.state == OnMeState.DONE
    val late = OnMe.isDueBy(item, today - 1)
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)) {
            IconButton(onClick = onTick) {
                Icon(
                    if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (done) "Not done" else "Done",
                    tint = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    item.what,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                val sub = listOfNotNull(
                    item.who.ifBlank { null },
                    if (item.state == OnMeState.WAITING) "you did your part" else null,
                    if (item.state == OnMeState.OPEN) whenLabel(item, today) else null,
                ).joinToString(" · ")
                if (sub.isNotEmpty()) Text(
                    sub, style = MaterialTheme.typography.bodyMedium,
                    color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.link.isNotBlank() && !done) IconButton(onClick = { openLink(context, item.link) }) {
                Icon(Icons.Rounded.Link, contentDescription = "Open the link", tint = MaterialTheme.colorScheme.primary)
            }
            action?.let { (label, run) -> TextButton(onClick = run) { Text(label) } }
        }
    }
}

/** A long chat in, every open promise out. */
@Composable
private fun ChatSheet(today: Long, onDismiss: () -> Unit, onSave: (List<OnMeDraft>) -> Unit) {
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
private fun OnMeEditor(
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
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

/** How many are on you today or late, for the chip on Home. */
fun onMeDueCount(items: List<OnMeItem>?, today: Long = LocalDate.now().toEpochDay()): Int =
    items.orEmpty().count { OnMe.isDueBy(it, today) }
