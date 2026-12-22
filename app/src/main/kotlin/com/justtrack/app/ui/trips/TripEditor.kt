package com.justtrack.app.ui.trips

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.TripPlace
import com.justtrack.app.ui.sections.OnOff
import com.justtrack.app.ui.sections.parseMinor
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

private val faces = listOf(
    Color(0xFF5C6BC0), Color(0xFF00897B), Color(0xFFD84F00), Color(0xFFAB47BC), Color(0xFF8D6E63), Color(0xFF1976D2), Color(0xFFC2185B), Color(0xFF558B2F),
)

internal fun faceColor(name: String): Color = faces[(name.trim().lowercase().hashCode() and 0x7fffffff) % faces.size]

/** Someone as a coloured circle with their initial. The same name always gets the same colour. An empty name is you. */
@Composable
internal fun Face(name: String, size: Dp, modifier: Modifier = Modifier) {
    val you = name.isBlank()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size).clip(CircleShape).background(if (you) MaterialTheme.colorScheme.primary else faceColor(name)),
    ) {
        Text(
            if (you) "You" else name.trim().take(1).uppercase(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = (size.value * if (you) 0.32f else 0.42f).sp),
            color = if (you) MaterialTheme.colorScheme.onPrimary else Color.White, maxLines = 1,
        )
    }
}

/** People your trip expenses were shared with, the most frequent first. */
internal fun peopleFromTrips(rows: List<com.justtrack.app.data.local.TransactionDetailRow>): List<String> =
    rows.filter { !it.tripTag.isNullOrBlank() }.flatMap { (it.tripSplitWith.orEmpty().split(",") + it.tripPaidBy.orEmpty()).map(String::trim) }
        .filter { it.isNotEmpty() }.groupBy { it.lowercase() }.values.sortedByDescending { it.size }.map { it.first() }

/** Planning a trip, or changing one: the cover draws itself as the name is typed. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun TripEditorDialog(
    initial: TripEntity?,
    currency: String,
    /** People from other trips, offered as one-tap adds. */
    known: List<String>,
    onDismiss: () -> Unit,
    onSave: (TripEntity, previousName: String?, activateTripMode: Boolean, cover: String?) -> Unit,
    /** Puts the trip away. Deleting it for good is only in the archive. */
    onArchive: (TripEntity) -> Unit,
) {
    val savedCover = initial?.let { LocalTripCovers.current[it.name.trim().lowercase()] }
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var cover by rememberSaveable { mutableStateOf(savedCover) }
    var people by rememberSaveable { mutableStateOf(initial?.membersCsv.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }) }
    var person by rememberSaveable { mutableStateOf("") }
    var budget by rememberSaveable { mutableStateOf(initial?.budgetMinor?.let { MoneyFormat.formatPlainNumber(it) }.orEmpty()) }
    var start by rememberSaveable { mutableStateOf(initial?.startDateEpochDay) }
    var end by rememberSaveable { mutableStateOf(initial?.endDateEpochDay) }
    var activate by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var picking by remember { mutableStateOf(false) }

    val today = LocalDate.now()
    val notes = initial?.notes.orEmpty()
    val guess = remember(name, notes) { TripPlace.of(name, notes) }
    val place = TripPlace.entries.firstOrNull { it.name == cover } ?: guess
    val days = start?.let { s -> end?.let { (it - s + 1).toInt() } }
    val onNow = start?.let { today.toEpochDay() in it..(end ?: it) } == true
    val canSave = name.isNotBlank()

    fun addPerson(raw: String) {
        people = (people + raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }).distinctBy { it.lowercase() }
        person = ""
    }

    if (picking) {
        fun millis(day: Long?) = day?.let { LocalDate.ofEpochDay(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
        fun day(millis: Long?) = millis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
        val range = rememberDateRangePickerState(millis(start), millis(end))
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(enabled = range.selectedStartDateMillis != null, onClick = {
                    start = day(range.selectedStartDateMillis); end = day(range.selectedEndDateMillis); picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { DateRangePicker(state = range, title = null, modifier = Modifier.heightIn(max = 480.dp)) }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().imePadding()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Box(Modifier.fillMaxWidth().height(272.dp).clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))) {
                        TripScene(name.ifBlank { "trip" }, notes, Modifier.matchParentSize(), moving = true, chosen = place)
                        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            RoundIcon(Icons.Rounded.Close, "Close", onDismiss)
                            if (initial != null && initial.id > 0L) RoundIcon(Icons.Rounded.Archive, "Move to archive") { onArchive(initial) }
                        }
                        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
                            val big = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold, color = Color.White)
                            BasicTextField(
                                value = name, onValueChange = { name = it.take(60) }, textStyle = big, cursorBrush = SolidColor(Color.White), maxLines = 2,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Trip name" },
                                decorationBox = { field -> Box { if (name.isEmpty()) Text("Where to?", style = big.copy(color = Color.White.copy(alpha = 0.72f))); field() } },
                            )
                            Text(
                                listOfNotNull(
                                    days?.let { if (it == 1) "1 day" else "$it days" },
                                    if (people.isEmpty()) "Just you" else "${people.size + 1} people",
                                    tripMoment(start?.let(LocalDate::ofEpochDay), end?.let(LocalDate::ofEpochDay))?.takeIf { it != "What a trip" },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.titleSmall, color = Color.White,
                            )
                        }
                    }

                    Column(Modifier.padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        Part("Cover", inset = false) {
                            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CoverPick("From the name", guess, cover == null) { cover = null }
                                TripPlace.entries.forEach { option -> CoverPick(option.label, option, cover == option.name) { cover = option.name } }
                            }
                        }

                        Part("When") {
                            val fmt = DateTimeFormatter.ofPattern("EEE d MMM")
                            Surface(onClick = { picking = true }, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(18.dp)) {
                                    DateHalf("Leaving", start?.let { LocalDate.ofEpochDay(it).format(fmt) } ?: "Pick a day", start != null, Modifier.weight(1f))
                                    DateHalf("Back", end?.let { LocalDate.ofEpochDay(it).format(fmt) } ?: "Pick a day", end != null, Modifier.weight(1f))
                                }
                            }
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val saturday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY)).toEpochDay()
                                listOf("This weekend" to (saturday to saturday + 1), "Next weekend" to (saturday + 7 to saturday + 8)).forEach { (label, dates) ->
                                    FilterChip(selected = start == dates.first && end == dates.second, onClick = { start = dates.first; end = dates.second }, label = { Text(label) })
                                }
                                FilterChip(selected = start == null && end == null, onClick = { start = null; end = null }, label = { Text("Not sure yet") })
                            }
                        }

                        Part("Who's coming") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PersonChip("", "You", null)
                                people.forEach { who -> PersonChip(who, who) { people = people - who } }
                            }
                            OutlinedTextField(
                                value = person, onValueChange = { person = it }, singleLine = true, shape = RoundedCornerShape(18.dp),
                                placeholder = { Text("Add a friend") },
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { addPerson(person) }),
                                trailingIcon = { IconButton(enabled = person.isNotBlank(), onClick = { addPerson(person) }) { Icon(Icons.Rounded.Add, contentDescription = "Add friend") } },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            val more = known.filter { k -> people.none { it.equals(k, ignoreCase = true) } && k.contains(person.trim(), ignoreCase = true) }.take(8)
                            if (more.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                more.forEach { who ->
                                    Surface(onClick = { addPerson(who) }, shape = CircleShape, color = Color.Transparent, modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.heightIn(min = 40.dp).padding(horizontal = 12.dp)) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text(who, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }

                        Part("Your budget") {
                            val minor = parseMinor(budget)?.takeIf { it > 0L }
                            OutlinedTextField(
                                value = budget, onValueChange = { budget = it }, singleLine = true, shape = RoundedCornerShape(18.dp),
                                prefix = { Text(MoneyFormat.symbolFor(currency)) }, placeholder = { Text("Optional") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                supportingText = if (minor != null && days != null && days > 1) ({ Text("${MoneyFormat.formatCompact(minor / days, currency)} a day for $days days") }) else null,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (initial == null) OnOff("Tag new spending to this trip from now", activate ?: onNow) { activate = it }
                        }
                    }
                }
                Button(
                    enabled = canSave, shape = RoundedCornerShape(18.dp),
                    onClick = {
                        val everyone = (people + person.split(",").map { it.trim() }.filter { it.isNotEmpty() }).distinctBy { it.lowercase() }
                        onSave(
                            (initial ?: TripEntity(name = name.trim())).copy(
                                name = name.trim(), startDateEpochDay = start, endDateEpochDay = end, membersCsv = everyone.joinToString(","),
                                budgetMinor = parseMinor(budget)?.takeIf { it > 0L },
                            ),
                            initial?.name, initial == null && (activate ?: onNow), cover,
                        )
                    },
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp).height(56.dp),
                ) { Text(if (initial == null) "Create trip" else "Save", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

@Composable
private fun Part(title: String, inset: Boolean = true, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = if (inset) Modifier.padding(horizontal = 20.dp) else Modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = if (inset) Modifier else Modifier.padding(horizontal = 20.dp))
        content()
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = Color.Black.copy(alpha = 0.38f), contentColor = Color.White, modifier = Modifier.size(44.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label) }
    }
}

@Composable
private fun CoverPick(label: String, place: TripPlace, on: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick)) {
        Box(
            Modifier.size(width = 104.dp, height = 72.dp)
                .border(3.dp, if (on) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(18.dp))
                .padding(5.dp).clip(RoundedCornerShape(14.dp)),
        ) { TripScene(label, "", Modifier.fillMaxSize(), chosen = place, shaded = false) }
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium), maxLines = 1)
    }
}

@Composable
private fun DateHalf(label: String, value: String, set: Boolean, modifier: Modifier) = Column(modifier) {
    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
        value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis,
        color = if (set) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun PersonChip(name: String, label: String, onRemove: (() -> Unit)?) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 44.dp).padding(start = 6.dp, end = if (onRemove == null) 16.dp else 2.dp)) {
            Face(name, 32.dp)
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
            if (onRemove != null) IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove $label", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun TripArchive(trips: List<com.justtrack.app.domain.TripSummary>, onRestore: (TripEntity) -> Unit, onDelete: (TripEntity) -> Unit, onDismiss: () -> Unit) {
    val fmt = remember { DateTimeFormatter.ofPattern("d MMM yyyy") }
    com.justtrack.app.ui.sections.ArchiveSheet(
        trips.map { trip ->
            val count = trip.entryCount
            com.justtrack.app.ui.sections.Archived(
                key = trip.tripName, title = trip.tripName,
                about = listOfNotNull(trip.tripEntity.startDateEpochDay?.let { LocalDate.ofEpochDay(it).format(fmt) }, "$count ${if (count == 1) "expense" else "expenses"}").joinToString(" · "),
                lost = (if (count == 0) "The trip and its people go." else "The trip, its split and who paid whom go. Its $count ${if (count == 1) "expense stays" else "expenses stay"} in your records, without the trip.") +
                    if (trip.totalOwedToYouMinor > 0L) " You still have money to collect on it." else "",
                onRestore = { onRestore(trip.tripEntity) }, onDelete = { onDelete(trip.tripEntity) },
                picture = { TripScene(trip.tripName, trip.tripEntity.notes, Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)), shaded = false) },
            )
        },
        onDismiss,
    )
}
