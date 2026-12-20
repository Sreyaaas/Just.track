package com.justtrack.app.ui.onme

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.HourglassTop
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
        if (state.value == null) state.value = runCatching { OnMe.decode(file(context).readText()) }.getOrDefault(emptyList())
        return state
    }

    fun all(context: Context): List<OnMeItem> = flow(context).value.orEmpty()

    fun find(context: Context, id: Long): OnMeItem? = all(context).firstOrNull { it.id == id }

    @Synchronized
    fun save(context: Context, list: List<OnMeItem>) {
        state.value = list
        val f = file(context)
        val tmp = File(f.parentFile, f.name + ".tmp")
        runCatching { tmp.writeText(OnMe.encode(list)); if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) } }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnMeScreen(people: List<String>, onBack: () -> Unit) {
    val context = LocalContext.current
    val items by remember { OnMeStore.flow(context) }.collectAsState()
    val list = items.orEmpty()
    val today = LocalDate.now().toEpochDay()
    var typed by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<OnMeItem?>(null) }
    var justDone by remember { mutableStateOf<OnMeItem?>(null) }
    var showAllDone by remember { mutableStateOf(false) }

    // Shared in from another app, or opened from a reminder.
    LaunchedEffect(OnMeTarget.incoming) {
        val text = OnMeTarget.incoming ?: return@LaunchedEffect
        OnMeTarget.incoming = null
        editing = OnMeStore.from(OnMe.read(text, today, people)).copy(note = text.takeIf { it.length > 60 }.orEmpty())
    }
    LaunchedEffect(OnMeTarget.openId, items) {
        val id = OnMeTarget.openId ?: return@LaunchedEffect
        val found = list.firstOrNull { it.id == id } ?: return@LaunchedEffect
        OnMeTarget.openId = null
        editing = found
    }

    val draft = remember(typed) { typed.takeIf { it.isNotBlank() }?.let { OnMe.read(it, today, people) } }
    fun add() {
        val d = draft ?: return
        OnMeStore.put(context, OnMeStore.from(d))
        typed = ""
    }

    val open = list.filter { it.state == OnMeState.OPEN && it.way == OnMeWay.ON_ME }
    val dueNow = open.filter { it.dueDay != null && it.dueDay!! <= today }.sortedWith(compareBy({ it.dueDay }, { it.dueMinute ?: 24 * 60 }))
    val later = open.filter { it.dueDay != null && it.dueDay!! > today }.sortedWith(compareBy({ it.dueDay }, { it.dueMinute ?: 24 * 60 }))
    val noDay = open.filter { it.dueDay == null }.sortedBy { it.createdAtMillis }
    val onThem = list.filter { it.state == OnMeState.WAITING || (it.state == OnMeState.OPEN && it.way == OnMeWay.ON_THEM) }
        .sortedBy { it.followUpDay ?: it.dueDay ?: Long.MAX_VALUE }
    val done = list.filter { it.state == OnMeState.DONE }.sortedByDescending { it.doneAtMillis ?: 0L }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("On me") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("What did you say yes to?") },
                    supportingText = {
                        val d = draft
                        Text(
                            if (d == null) "Like: Vishal asked me to send the form on the portal by tomorrow"
                            else listOfNotNull(
                                if (d.way == OnMeWay.ON_THEM) "On ${d.who.ifBlank { "them" }}" else d.who.takeIf { it.isNotBlank() }?.let { "For $it" },
                                whenLabel(OnMeStore.from(d), today) ?: "No day",
                                "link".takeIf { d.link.isNotBlank() },
                            ).joinToString(" · "),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = ::add, enabled = draft != null) { Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Add") }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { add() }),
                )
            }
            if (list.isEmpty()) item {
                Text(
                    "Things people ask you to do, and things they said they'd do for you. Share a WhatsApp message here, or type it above. You'll get a nudge the night before, the morning of, and before it's due, and one tap tells them it's done.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
            section("Due now", dueNow, today, { editing = it }) { justDone = it; OnMeStore.done(context, it.id) }
            section("Coming up", later, today, { editing = it }) { justDone = it; OnMeStore.done(context, it.id) }
            section("Some day", noDay, today, { editing = it }) { justDone = it; OnMeStore.done(context, it.id) }
            section("Waiting on them", onThem, today, { editing = it }) { OnMeStore.done(context, it.id) }
            if (done.isNotEmpty()) {
                item {
                    TextButton(onClick = { showAllDone = !showAllDone }, modifier = Modifier.padding(top = 8.dp)) {
                        Text(if (showAllDone) "Hide done" else "Done · ${done.size}")
                    }
                }
                if (showAllDone) items(done.take(50), key = { "d" + it.id }) { item ->
                    Row_(item, today, onOpen = { editing = item }, onTick = { OnMeStore.reopen(context, item.id) })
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
            onDone = { justDone = start; OnMeStore.done(context, start.id); editing = null },
        )
    }
    justDone?.let { item ->
        AlertDialog(
            onDismissRequest = { justDone = null },
            title = { Text("Done ✅") },
            text = { Text(if (item.who.isNotBlank()) "Let ${item.who} know?" else "Want to let them know?") },
            confirmButton = {
                Button(onClick = { tellThem(context, item); justDone = null }) { Text(if (item.who.isNotBlank()) "Tell ${item.who}" else "Tell them") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { OnMeStore.done(context, item.id, waiting = true); justDone = null }) { Text("Wait for a reply") }
                    TextButton(onClick = { justDone = null }) { Text("Just done") }
                }
            },
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: String,
    rows: List<OnMeItem>,
    today: Long,
    onOpen: (OnMeItem) -> Unit,
    onTick: (OnMeItem) -> Unit,
) {
    if (rows.isEmpty()) return
    item(key = "h$title") {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp))
    }
    items(rows, key = { it.id }) { item -> Row_(item, today, onOpen = { onOpen(item) }, onTick = { onTick(item) }) }
}

@Composable
private fun Row_(item: OnMeItem, today: Long, onOpen: () -> Unit, onTick: () -> Unit) {
    val context = LocalContext.current
    val done = item.state == OnMeState.DONE
    val late = OnMe.isDueBy(item, today - 1)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onOpen),
    ) {
        IconButton(onClick = onTick) {
            Icon(
                when {
                    done -> Icons.Rounded.CheckCircle
                    item.state == OnMeState.WAITING || item.way == OnMeWay.ON_THEM -> Icons.Rounded.HourglassTop
                    else -> Icons.Rounded.RadioButtonUnchecked
                },
                contentDescription = if (done) "Not done" else "Done",
                tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(
                item.what,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (done) FontWeight.Normal else FontWeight.Medium,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = listOfNotNull(
                when {
                    item.state == OnMeState.WAITING -> "Waiting on ${item.who.ifBlank { "them" }}" + (item.followUpDay?.let { " · ask " + (whenLabel(item.copy(dueDay = it, dueMinute = null), today) ?: "") } ?: "")
                    item.way == OnMeWay.ON_THEM -> "On ${item.who.ifBlank { "them" }}"
                    item.who.isNotBlank() -> "For ${item.who}"
                    else -> null
                },
                if (item.state == OnMeState.OPEN) whenLabel(item, today) else null,
            ).joinToString(" · ")
            if (sub.isNotEmpty()) Text(
                sub,
                style = MaterialTheme.typography.bodySmall,
                color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.link.isNotBlank() && !done) IconButton(onClick = { openLink(context, item.link) }) {
            Icon(Icons.Rounded.Link, contentDescription = "Open the link", tint = MaterialTheme.colorScheme.primary)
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
                if (!isNew) TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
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
