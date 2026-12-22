package com.justtrack.app.ui.trips

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.TripBills
import com.justtrack.app.domain.TripChatAi
import com.justtrack.app.ui.sections.AskAi
import com.justtrack.app.ui.sections.Choices
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.OnOff
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.sections.today
import kotlinx.datetime.LocalDate

/** An account to pay from: its id and name. */
data class PayFrom(val id: Long, val name: String)

typealias SaveTripBills = (bills: List<TripBills.Bill>, gave: List<TripBills.Gave>, newPeople: List<String>, accountId: Long?) -> Unit

private val kinds = listOf("Food", "Stay", "Transport", "Activities", "Shopping")

private fun who(name: String) = name.ifEmpty { "You" }

private fun plain(minor: Long) = if (minor % 100L == 0L) "${minor / 100}" else "${minor / 100}.${(minor % 100).toString().padStart(2, '0')}"

/** Everyone in a row; the picked ones keep their colour. */
@Composable
private fun Faces(people: List<String>, picked: (String) -> Boolean, what: String, onTap: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        people.forEach { name ->
            val on = picked(name)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(68.dp).clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = what) { onTap(name) }.padding(vertical = 6.dp)
                    .semantics { stateDescription = if (on) "Picked" else "Not picked"; contentDescription = "$what ${who(name)}" },
            ) {
                Box {
                    Face(name, 44.dp, Modifier.alpha(if (on) 1f else 0.35f))
                    if (on) Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.align(Alignment.BottomEnd).size(18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                    ) { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(12.dp)) }
                }
                Text(who(name), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** Log a bill or money handed over between anyone on the trip, whether or not you were part of it. */
@Composable
internal fun TripBetweenSheet(
    members: List<String>,
    left: List<String>,
    currency: String,
    accounts: List<PayFrom>,
    onDismiss: () -> Unit,
    onChat: () -> Unit,
    onSave: SaveTripBills,
) {
    val people = remember(members) { listOf(TripBills.ME) + members }
    var gave by rememberSaveable { mutableStateOf(false) }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf(today()) }
    val total = parseMinor(amount) ?: 0L
    fun money(minor: Long) = MoneyFormat.format(minor, currency)

    // A bill
    var payers by remember { mutableStateOf(listOfNotNull(members.firstOrNull())) }
    val paidText = remember { mutableStateMapOf<String, String>() }
    // How many parts each person takes; someone who left early starts out of it.
    val parts = remember { mutableStateMapOf<String, Int>().apply { people.forEach { p -> put(p, if (left.any { it.equals(p, true) }) 0 else 1) } } }
    var exact by rememberSaveable { mutableStateOf(false) }
    val exactText = remember { mutableStateMapOf<String, String>() }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var account by rememberSaveable { mutableStateOf(accounts.firstOrNull()?.id) }

    val paid: Map<String, Long> = if (payers.size == 1) mapOf(payers.single() to total) else payers.associateWith { parseMinor(paidText[it].orEmpty()) ?: 0L }
    val shares: Map<String, Long> = if (exact) people.associateWith { parseMinor(exactText[it].orEmpty()) ?: 0L }.filterValues { it > 0L } else TripBills.byParts(total, people.associateWith { parts[it] ?: 0 })
    val paidLeft = total - paid.values.sum()
    val sharesLeft = total - shares.values.sum()
    val bill = TripBills.Bill(note.trim(), currency, day, category, paid, shares)

    // Money handed over
    var from by rememberSaveable { mutableStateOf(members.getOrNull(0) ?: TripBills.ME) }
    var to by rememberSaveable { mutableStateOf(members.getOrNull(1) ?: TripBills.ME) }

    val ready = total > 0L && if (gave) !from.equals(to, true) else bill.isComplete
    EditorSheet(
        "Between people", onDismiss, canSave = ready,
        onSave = {
            if (gave) onSave(emptyList(), listOf(TripBills.Gave(from, to, total, currency, day, note.trim())), emptyList(), null)
            else onSave(listOf(bill), emptyList(), emptyList(), account.takeIf { TripBills.ME in payers })
            onDismiss()
        },
    ) {
        Surface(onClick = onChat, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f)) {
                    Text("From the group chat", style = MaterialTheme.typography.bodyLarge)
                    Text("Paste the chat, an AI finds every bill in it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Choices(listOf(false, true), gave, { if (it) "Gave money" else "A bill" }) { gave = it }
        Field(amount, { amount = it }, "Amount", number = true)

        if (gave) {
            FieldLabel("Who gave it")
            Faces(people, { it == from }, "From") { from = it; if (to == it) to = people.first { p -> p != it } }
            FieldLabel("Who got it")
            Faces(people, { it == to }, "To") { to = it; if (from == it) from = people.first { p -> p != it } }
            if (total > 0L) Text(
                "${who(from)} gave ${if (to.isEmpty()) "you" else to} ${money(total)}. It comes off what ${if (from.isEmpty()) "you owe" else "$from owes"}, or counts as owed back.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Field(note, { note = it }, "Note", placeholder = "Cash for the cab")
        } else {
            Field(note, { note = it }, "What for", placeholder = "Dinner at the dhaba")
            FieldLabel("Who paid")
            Faces(people, { it in payers }, "Paid by") { name ->
                payers = if (name in payers) (payers - name).ifEmpty { payers } else payers + name
            }
            if (payers.size > 1) {
                payers.forEach { p -> Field(paidText[p].orEmpty(), { paidText[p] = it }, if (p.isEmpty()) "You paid" else "$p paid", number = true) }
                Left(paidLeft, total, ::money, "Adds up")
            }
            if (TripBills.ME in payers && accounts.size > 1) {
                FieldLabel("Your part came from")
                Choices(accounts, accounts.firstOrNull { it.id == account }, { it.name }) { account = it.id }
            }

            FieldLabel("Who it was for")
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    people.forEach { p ->
                        val n = parts[p] ?: 0
                        val mine = shares[p] ?: 0L
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)) {
                            Face(p, 32.dp, Modifier.alpha(if (exact || n > 0) 1f else 0.35f))
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(who(p), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (!exact) Text(
                                    if (n == 0) "Not in it" else if (total > 0L) money(mine) else if (n == 1) "1 part" else "$n parts",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (exact) Field(exactText[p].orEmpty(), { exactText[p] = it }, "Amount", modifier = Modifier.width(130.dp), number = true)
                            else {
                                IconButton(onClick = { parts[p] = (n - 1).coerceAtLeast(0) }, enabled = n > 0) { Icon(Icons.Rounded.Remove, contentDescription = "Fewer parts for ${who(p)}", modifier = Modifier.size(20.dp)) }
                                Text("$n", style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, modifier = Modifier.width(20.dp))
                                IconButton(onClick = { parts[p] = (n + 1).coerceAtMost(20) }) { Icon(Icons.Rounded.Add, contentDescription = "More parts for ${who(p)}", modifier = Modifier.size(20.dp)) }
                            }
                        }
                    }
                }
            }
            if (exact) Left(sharesLeft, total, ::money, "Adds up")
            else Text("Someone paying for two people takes 2 parts.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OnOff("Type exact amounts", exact) { on ->
                if (on) people.forEach { p -> exactText[p] = shares[p]?.takeIf { it > 0L }?.let(::plain).orEmpty() }
                exact = on
            }
            FieldLabel("Category")
            Choices(kinds, category, { it }) { category = if (category == it) null else it }
        }
        DayField("When", day, quick = listOf("Today" to today(), "Yesterday" to today() - 1)) { day = it ?: today() }
    }
}

@Composable
private fun Left(minor: Long, total: Long, money: (Long) -> String, done: String) {
    val cs = MaterialTheme.colorScheme
    Text(
        if (total <= 0L) "Type the amount first" else if (minor == 0L) done else if (minor > 0L) "${money(minor)} left to place" else "${money(-minor)} too much",
        style = MaterialTheme.typography.bodyMedium, color = if (minor == 0L) cs.primary else cs.error,
    )
}

/** The group's chat goes to an AI app, its answer comes back as bills to look over before they're saved. */
@Composable
internal fun TripChatSheet(members: List<String>, me: String, currency: String, initialAnswer: String? = null, onDismiss: () -> Unit, onSave: SaveTripBills) {
    var chat by rememberSaveable { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    fun read(answer: String) = TripChatAi.read(answer, members, me, today(), currency)
    var found by remember { mutableStateOf(initialAnswer?.let(::read).orEmpty()) }
    var skipped by remember { mutableStateOf(emptySet<Int>()) }
    /** What to do with a name nobody on the trip has: the person it is, or itself to add them. */
    val known = remember { mutableStateMapOf<String, String>() }

    val strangers = found.filterIndexed { i, _ -> i !in skipped }.flatMap { it.unknown }.distinctBy { it.lowercase() }
    fun fix(name: String) = strangers.firstOrNull { it.equals(name, true) }?.let { known[it.lowercase()] } ?: name
    fun fix(map: Map<String, Long>) = map.entries.groupBy({ fix(it.key) }, { it.value }).mapValues { it.value.sum() }
    val chosen = found.filterIndexed { i, _ -> i !in skipped }

    EditorSheet(
        "From the group chat", onDismiss, canSave = chosen.isNotEmpty(),
        onSave = if (found.isEmpty()) null else ({
            onSave(
                chosen.mapNotNull { it.bill }.map { it.copy(paid = fix(it.paid), shares = fix(it.shares)) },
                chosen.mapNotNull { it.gave }.map { it.copy(from = fix(it.from), to = fix(it.to)) }.filter { !it.from.equals(it.to, true) },
                strangers.filter { known[it.lowercase()] == null }, null,
            )
            onDismiss()
        }),
    ) {
        if (found.isEmpty()) {
            Text("Export or copy the chat, paste it here, and pick an AI. It finds who paid what and who gave whom money. You check it all before anything is saved.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Field(chat, { chat = it }, "The chat", placeholder = "Rayan: paid 1200 for the cab…", singleLine = false)
            AskAi(
                prompt = { TripChatAi.prompt(chat, members, me, LocalDate.fromEpochDays(today().toInt()), currency) },
                enabled = chat.isNotBlank(), note = note,
            ) { answer ->
                found = read(answer)
                note = if (found.isEmpty()) "No bills in what you copied. Copy the AI's whole answer and try again." else null
            }
            Text("The chat goes only to the AI you tap.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            strangers.forEach { name ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldLabel("Who is $name?")
                    Choices(listOf("") + members + TripChatAi.SELF, known[name.lowercase()]?.let { it.ifEmpty { TripChatAi.SELF } } ?: "", { if (it.isEmpty()) "Add $name" else if (it == TripChatAi.SELF) "Me" else it }) {
                        when (it) {
                            "" -> known.remove(name.lowercase())
                            TripChatAi.SELF -> known[name.lowercase()] = TripBills.ME
                            else -> known[name.lowercase()] = it
                        }
                    }
                }
            }
            Column {
                found.forEachIndexed { i, f ->
                    val on = i !in skipped
                    val (title, detail, minor, money) = f.bill?.let { b ->
                        val by = fix(b.paid).entries.joinToString(" and ") { (n, m) -> if (b.paid.size == 1) who(n) else "${who(n)} ${MoneyFormat.formatCompact(m, b.currency)}" }
                        val all = fix(b.shares).keys
                        val whom = if (all.size == members.size + 1) "everyone" else all.joinToString(", ") { if (it.isEmpty()) "you" else it }
                        Line(b.note, "$by paid, for $whom · ${dayText(b.dateEpochDay)}", b.totalMinor, b.currency)
                    } ?: f.gave!!.let { g -> Line(g.note, "${who(fix(g.from))} gave ${fix(g.to).ifEmpty { "you" }} · ${dayText(g.dateEpochDay)}", g.amountMinor, g.currency) }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { skipped = if (on) skipped + i else skipped - i }.padding(vertical = 8.dp).alpha(if (on) 1f else 0.5f),
                    ) {
                        Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(horizontal = 8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(MoneyFormat.format(minor, money), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
            AnimatedVisibility(skipped.isNotEmpty()) { Text("${skipped.size} left out", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

private data class Line(val title: String, val detail: String, val minor: Long, val currency: String)
