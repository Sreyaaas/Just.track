package com.justtrack.app.ui.onme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.OnMe
import com.justtrack.app.domain.OnMeAi
import com.justtrack.app.domain.OnMeItem
import com.justtrack.app.domain.OnMeState
import com.justtrack.app.domain.OnMeWay
import com.justtrack.app.ui.sections.AskAi
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.trips.Face
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * What you said you'd do and what they said they'd do. The next one stands on its own at the top, the week shows
 * where the rest fall, and you type new ones at the bottom the way you'd say them.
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
    var day by rememberSaveable { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<OnMeItem?>(null) }
    var fromChat by rememberSaveable { mutableStateOf(false) }
    var planning by rememberSaveable { mutableStateOf(false) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    /** The one just ticked, as it was before, and the next one it made if it repeats. */
    var finished by remember { mutableStateOf<Pair<OnMeItem, Long?>?>(null) }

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
    val ofWho = if (who == null) side else side.filter { it.who.trim().equals(who, ignoreCase = true) }
    val onDay = day?.takeIf { d -> ofWho.any { OnMe.shownDay(it, today) == d } }
    val shown = (if (onDay == null) ofWho else ofWho.filter { OnMe.shownDay(it, today) == onDay })
        .sortedWith(compareBy<OnMeItem> { bucket(it, today) }.thenBy { it.dueDay ?: it.followUpDay }.thenBy { it.dueMinute ?: (24 * 60) }.thenBy { it.createdAtMillis })
    val next = shown.firstOrNull()?.takeIf { mine && onDay == null && bucket(it, today) <= Bucket.TOMORROW }
    val groups = shown.filter { it != next }.groupBy { bucket(it, today) }.toSortedMap()
    val done = list.filter { it.state == OnMeState.DONE }.sortedByDescending { it.doneAtMillis ?: 0L }

    fun finish(item: OnMeItem) { finished = item to OnMeStore.done(context, item.id) }
    fun later(item: OnMeItem) = OnMeStore.put(context, item.copy(dueDay = today + 1, nudgedAtMillis = null, snoozedUntilMillis = null))
    fun ask(item: OnMeItem) {
        sendAsk(context, item)
        OnMeStore.put(context, item.copy(followUpDay = today + OnMe.FOLLOW_UP_DAYS, snoozedUntilMillis = null))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("On me") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
                actions = {
                    var open by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.AutoAwesome, contentDescription = "Ask an AI") }
                        DropdownMenu(open, { open = false }) {
                            DropdownMenuItem(text = { Text("Find promises in a chat") }, onClick = { open = false; fromChat = true })
                            DropdownMenuItem(text = { Text("Plan my day") }, enabled = onYou.isNotEmpty(), onClick = { open = false; planning = true })
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    finished?.let { (item, made) ->
                        FinishedBar(
                            item,
                            onUndo = { made?.let { OnMeStore.remove(context, it) }; OnMeStore.put(context, item); finished = null },
                            onTell = { tellThem(context, item); finished = null },
                            onWait = { made?.let { OnMeStore.remove(context, it) }; OnMeStore.done(context, item.id, waiting = true); finished = null },
                        )
                    }
                    Composer(mine, today, people) { OnMeStore.put(context, it); mine = it.way == OnMeWay.ON_ME; person = null; day = null }
                }
            }
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "head") {
                val late = onYou.count { bucket(it, today) == Bucket.LATE }
                val now = onYou.count { bucket(it, today) == Bucket.TODAY }
                val (kept, of) = OnMe.kept(done) { millis -> java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay() }
                Column(Modifier.padding(horizontal = 4.dp).padding(bottom = 6.dp)) {
                    val ask = onThem.count { bucket(it, today) <= Bucket.TODAY }
                    Text(
                        when {
                            !mine -> if (ask > 0) (if (ask == 1) "One to ask about" else "$ask to ask about") else if (onThem.isEmpty()) "Nobody owes you anything" else "Nobody to chase today"
                            late > 0 && now > 0 -> "$late late, $now for today"
                            late > 0 -> if (late == 1) "One is late" else "$late are late"
                            now > 0 -> if (now == 1) "One thing today" else "$now things today"
                            onYou.isEmpty() -> "Nothing on you"
                            else -> "Today is clear"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (mine && late > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                    if (mine && of >= 3) Text("You kept $kept of your last $of on time", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item(key = "sides") {
                val chase = onThem.count { bucket(it, today) <= Bucket.TODAY }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(true to "You said you'd · ${onYou.size}", false to "They said they'd · ${onThem.size}" + if (chase > 0) " •" else "").forEachIndexed { i, (yours, label) ->
                        SegmentedButton(selected = mine == yours, onClick = { mine = yours; day = null }, shape = SegmentedButtonDefaults.itemShape(i, 2), icon = {}) { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge) }
                    }
                }
            }
            if (side.isNotEmpty()) item(key = "week") { Week(ofWho, today, onDay) { day = if (onDay == it) null else it } }
            if (names.size > 1) item(key = "people") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    names.forEach { name ->
                        val on = who.equals(name, ignoreCase = true)
                        FilterChip(selected = on, onClick = { person = if (on) null else name }, label = { Text(name) }, leadingIcon = { Face(name, 20.dp) })
                    }
                }
            }
            if (shown.isEmpty()) item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (mine) "Said yes to something?" else "Someone promised you something?", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (mine) "Type it below the way you'd say it: \"Vishal asked me to send the form by Friday 5pm\", or \"Pay the maid every month on the 1st\". You'll be reminded before it's due."
                        else "Note it below: \"Ravi will send the photos tomorrow\". You'll be reminded to ask.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            next?.let { item ->
                item(key = "next") {
                    NextUp(
                        item, today, Modifier.animateItem(),
                        onOpen = { editing = item }, onTick = { finish(item) }, onLater = { later(item) },
                        onStep = { i -> OnMeStore.put(context, item.copy(steps = item.steps.mapIndexed { at, s -> if (at == i) s.copy(done = !s.done) else s })) },
                    )
                }
            }
            groups.forEach { (bucket, rows) ->
                item(key = "h" + bucket.name) {
                    Text(
                        if (!mine && bucket <= Bucket.TODAY) "Ask today" + (if (bucket == Bucket.LATE) ", overdue" else "") else bucket.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (bucket == Bucket.LATE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.animateItem().padding(start = 4.dp, top = 12.dp, bottom = 2.dp),
                    )
                }
                items(rows, key = { it.id }) { item ->
                    Swipe(Modifier.animateItem(), onRight = { finish(item) }, onLeft = if (mine) ({ later(item) }) else ({ ask(item) }), leftLabel = if (mine) "Tomorrow" else "Ask") {
                        PromiseRow(
                            item, today,
                            onOpen = { editing = item },
                            onTick = { finish(item) },
                            action = if (!mine) "Ask" to { ask(item) } else null,
                        )
                    }
                }
            }
            if (done.isNotEmpty()) {
                item(key = "doneh") { TextButton(onClick = { showDone = !showDone }) { Text(if (showDone) "Hide done" else "Show ${done.size} done") } }
                if (showDone) items(done.take(50), key = { "d" + it.id }) { item ->
                    PromiseRow(item, today, onOpen = { editing = item }, onTick = { OnMeStore.reopen(context, item.id) }, action = null)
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
            onDone = { finish(OnMeStore.find(context, start.id) ?: start); editing = null },
        )
    }
    if (fromChat) ChatSheet(today, onDismiss = { fromChat = false }) { found ->
        val base = OnMeStore.newId()
        // Ids are the time they were made, so several at once each get their own.
        OnMeStore.save(context, OnMeStore.all(context) + found.mapIndexed { i, d -> OnMeStore.from(d).copy(id = base + i) })
        fromChat = false
    }
    if (planning) PlanSheet(onYou.filter { bucket(it, today) <= Bucket.TODAY }.ifEmpty { onYou }.take(15), today, { planning = false }) { times ->
        OnMeStore.save(context, OnMeStore.all(context).map { item -> times[item.id]?.let { item.copy(dueDay = today, dueMinute = it, nudgedAtMillis = null, snoozedUntilMillis = null) } ?: item })
        planning = false
    }
}

/** Seven days from today with a dot for each promise. A tap shows only that day. */
@Composable
private fun Week(items: List<OnMeItem>, today: Long, picked: Long?, onPick: (Long) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val byDay = items.groupBy { OnMe.shownDay(it, today) }
    Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(Modifier.padding(6.dp)) {
            (today..today + 6).forEach { day ->
                val d = LocalDate.ofEpochDay(day)
                val here = byDay[day].orEmpty()
                val on = picked == day
                val name = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) cs.primary else Color.Transparent)
                        .clickable(enabled = here.isNotEmpty(), onClickLabel = "Show only $name") { onPick(day) }
                        .semantics(mergeDescendants = true) { contentDescription = "$name, ${here.size}" }.padding(vertical = 8.dp),
                ) {
                    val ink = if (on) cs.onPrimary else cs.onSurface
                    Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), style = MaterialTheme.typography.labelSmall, color = if (on) ink else cs.onSurfaceVariant)
                    Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (day == today) FontWeight.Bold else FontWeight.Medium), color = if (day == today && !on) cs.primary else ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.height(5.dp)) {
                        here.take(3).forEach { Box(Modifier.size(5.dp).clip(CircleShape).background(if (on) ink else if (OnMe.isDueBy(it, today - 1)) cs.error else cs.primary)) }
                    }
                }
            }
        }
    }
}

/** The one to do now, with everything needed to do it. */
@Composable
private fun NextUp(item: OnMeItem, today: Long, modifier: Modifier, onOpen: () -> Unit, onTick: () -> Unit, onLater: () -> Unit, onStep: (Int) -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val late = OnMe.isDueBy(item, today - 1)
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = if (late) cs.errorContainer else cs.primaryContainer, contentColor = if (late) cs.onErrorContainer else cs.onPrimaryContainer, modifier = modifier.fillMaxWidth().padding(top = 6.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (item.who.isNotBlank()) Face(item.who, 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(listOfNotNull(whenLabel(item, today), item.who.takeIf { it.isNotBlank() }?.let { "for $it" }, OnMe.everyLabel(item)).joinToString(" · "), style = MaterialTheme.typography.labelLarge)
                    Text(item.what, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            if (item.steps.isNotEmpty()) {
                item.steps.forEachIndexed { i, step ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onStep(i) }.padding(vertical = 4.dp)) {
                        Icon(if (step.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, contentDescription = if (step.done) "Step done" else "Step to do", modifier = Modifier.size(20.dp))
                        Text(step.text, style = MaterialTheme.typography.bodyMedium, textDecoration = if (step.done) TextDecoration.LineThrough else null, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            } else item.note.trim().lines().firstOrNull()?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(onClick = onTick, modifier = Modifier.semantics { contentDescription = "Done" }) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Done", modifier = Modifier.padding(start = 6.dp))
                }
                val ink = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = if (late) cs.onErrorContainer else cs.onPrimaryContainer)
                TextButton(onClick = onLater, colors = ink) { Text("Tomorrow") }
                if (item.who.isNotBlank()) TextButton(onClick = { askMoreTime(context, item); onLater() }, colors = ink) { Text("Ask for a day") }
                Spacer(Modifier.weight(1f))
                if (item.link.isNotBlank()) IconButton(onClick = { openLink(context, item.link) }) { Icon(Icons.Rounded.Link, contentDescription = "Open the link") }
            }
        }
    }
}

/** Right finishes it, left moves it on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Swipe(modifier: Modifier, onRight: () -> Unit, onLeft: () -> Unit, leftLabel: String, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    val cs = MaterialTheme.colorScheme
    LaunchedEffect(state.currentValue) {
        when (state.currentValue) {
            SwipeToDismissBoxValue.StartToEnd -> onRight()
            SwipeToDismissBoxValue.EndToStart -> onLeft()
            SwipeToDismissBoxValue.Settled -> return@LaunchedEffect
        }
        // It can stay on the page (moved to tomorrow, asked again), so the row slides back.
        state.reset()
    }
    SwipeToDismissBox(
        state = state, modifier = modifier,
        backgroundContent = {
            val right = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            if (state.dismissDirection != SwipeToDismissBoxValue.Settled) Row(
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (right) Arrangement.Start else Arrangement.End,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(if (right) cs.primary else cs.secondaryContainer).padding(horizontal = 18.dp),
            ) { Text(if (right) "Done" else leftLabel, style = MaterialTheme.typography.labelLarge, color = if (right) cs.onPrimary else cs.onSecondaryContainer) }
        },
    ) { content() }
}

@Composable
private fun PromiseRow(item: OnMeItem, today: Long, modifier: Modifier = Modifier, onOpen: () -> Unit, onTick: () -> Unit, action: Pair<String, () -> Unit>?) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val done = item.state == OnMeState.DONE
    val late = OnMe.isDueBy(item, today - 1)
    Surface(onClick = onOpen, shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 2.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)) {
            IconButton(onClick = onTick) {
                Icon(
                    if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (done) "Not done" else "Done",
                    tint = if (late) cs.error else cs.primary, modifier = Modifier.size(24.dp),
                )
            }
            Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                Text(item.what, style = MaterialTheme.typography.bodyLarge, textDecoration = if (done) TextDecoration.LineThrough else null, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(
                    item.who.ifBlank { null },
                    if (item.state == OnMeState.WAITING) "you did your part" else null,
                    if (item.state == OnMeState.OPEN) whenLabel(item, today) else null,
                    item.steps.takeIf { it.isNotEmpty() && !done }?.let { s -> "${s.count { it.done }} of ${s.size} steps" },
                ).joinToString(" · ")
                if (sub.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (item.every != null) Icon(Icons.Rounded.Repeat, contentDescription = OnMe.everyLabel(item), tint = cs.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = if (late) cs.error else cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (item.link.isNotBlank() && !done) IconButton(onClick = { openLink(context, item.link) }) { Icon(Icons.Rounded.Link, contentDescription = "Open the link", tint = cs.primary, modifier = Modifier.size(20.dp)) }
            action?.let { (label, run) -> TextButton(onClick = run) { Text(label) } }
        }
    }
}

/** Today's promises go to an AI, a time for each comes back. */
@Composable
private fun PlanSheet(items: List<OnMeItem>, today: Long, onDismiss: () -> Unit, onSave: (Map<Long, Int>) -> Unit) {
    var free by rememberSaveable { mutableStateOf("") }
    var plan by remember { mutableStateOf<List<OnMeAi.Slot>>(emptyList()) }
    var note by remember { mutableStateOf<String?>(null) }
    val now = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
    EditorSheet("Plan my day", onDismiss, onSave = if (plan.isEmpty()) null else ({ onSave(plan.associate { it.id to it.minute }) })) {
        if (plan.isEmpty()) {
            Text("An AI puts these in a sensible order and gives each a time. You'll be reminded an hour before each one.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column { items.forEach { Text("•  ${it.what}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) } }
            com.justtrack.app.ui.sections.Field(free, { free = it }, "Anything fixed today?", placeholder = "Class till 1, gym at 6")
            AskAi(prompt = { OnMeAi.planPrompt(items, free, LocalDate.ofEpochDay(today).toString(), now) }, note = note) { answer ->
                plan = OnMeAi.readPlan(answer, items)
                note = if (plan.isEmpty()) "No times in what you copied. Copy the AI's whole answer and try again." else null
            }
        } else plan.sortedBy { it.minute }.forEach { slot ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(items.first { it.id == slot.id }.what, style = MaterialTheme.typography.bodyLarge)
                    if (slot.why.isNotBlank()) Text(slot.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(java.time.LocalTime.of(slot.minute / 60, slot.minute % 60).format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)).lowercase(), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
