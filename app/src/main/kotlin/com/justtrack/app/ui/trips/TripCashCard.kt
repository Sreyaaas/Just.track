package com.justtrack.app.ui.trips

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.TripPaymentEntity
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.TripBills
import com.justtrack.app.domain.TripCash
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.OnOff
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.sections.today

private fun named(name: String) = name.ifEmpty { "You" }

private fun typed(minor: Long) = if (minor % 100L == 0L) "${minor / 100}" else "${minor / 100}.${(minor % 100).toString().padStart(2, '0')}"

/** Cash one person carries for everyone: what's left of it, and where it went. One quiet line until there is some. */
@Composable
internal fun TripCashCard(
    trip: TripSummary,
    pots: List<TripCash.Pot>,
    currency: String,
    masked: Boolean,
    actions: TripSettleActions,
    onGuide: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    var adding by rememberSaveable { mutableStateOf(false) }
    var addTo by rememberSaveable { mutableStateOf<String?>(null) }
    var openPot by rememberSaveable { mutableStateOf<String?>(null) }
    var backFrom by rememberSaveable { mutableStateOf<String?>(null) }
    fun pot(holder: String?) = pots.firstOrNull { it.holder.equals(holder, ignoreCase = true) }

    if (adding) PutInSheet(trip.members, addTo, currency, onDismiss = { adding = false }) { gave -> actions.onBetween(emptyList(), gave, emptyList(), null) }
    pot(backFrom)?.let { p ->
        HandBackSheet(p, trip, currency, onDismiss = { backFrom = null }) { gave -> actions.onBetween(emptyList(), gave, emptyList(), null) }
    }
    pot(openPot)?.let { p -> PotSheet(p, ::money, actions, onDismiss = { openPot = null }) }

    Surface(shape = RoundedCornerShape(20.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column {
            if (pots.isEmpty()) {
                CashLine("Trip cash", "Is one person carrying everyone's cash? See what's left of it") { addTo = null; adding = true }
            }
            pots.forEachIndexed { i, p ->
                if (i > 0) HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                Column(Modifier.clickable(onClickLabel = "Show where it went") { openPot = p.holder }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Face(p.holder, 40.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(if (p.holder.isEmpty()) "Trip cash with you" else "Trip cash with ${p.holder}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (p.leftMinor >= 0L) "${money(p.leftMinor)} left" else "${money(-p.leftMinor)} over",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = if (p.leftMinor < 0L) cs.error else cs.onSurface,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.onSurfaceVariant)
                    }
                    Text(
                        listOfNotNull("${money(p.inMinor)} put in", "${money(p.spentMinor)} spent", "${money(p.backMinor)} handed back".takeIf { p.backMinor > 0L }).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (p.leftMinor < 0L) Text("More was spent than put in. Add the cash that's missing, or tap here and untick bills paid another way.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(onClick = { addTo = p.holder; adding = true }, modifier = Modifier.weight(1f)) { Text("Add cash", maxLines = 1) }
                        OutlinedButton(onClick = { backFrom = p.holder }, enabled = p.leftMinor > 0L, modifier = Modifier.weight(1f)) { Text("Hand back", maxLines = 1) }
                    }
                }
            }
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onGuide).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("How to run a trip's money", style = MaterialTheme.typography.labelLarge, color = cs.primary, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun CashLine(title: String, detail: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp)) {
        Icon(Icons.Rounded.Payments, contentDescription = null, tint = cs.primary, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.onSurfaceVariant)
    }
}

/** Everyone's cash in one go: who carries it, who put in, and how much each. */
@Composable
private fun PutInSheet(members: List<String>, holder: String?, currency: String, onDismiss: () -> Unit, onSave: (List<TripBills.Gave>) -> Unit) {
    val people = remember(members) { listOf(TripBills.ME) + members }
    var to by rememberSaveable { mutableStateOf(holder ?: TripBills.ME) }
    var each by rememberSaveable { mutableStateOf("") }
    var differ by rememberSaveable { mutableStateOf(false) }
    val amounts = remember { mutableStateMapOf<String, String>() }
    var out by remember { mutableStateOf(emptySet<String>()) }
    var day by rememberSaveable { mutableStateOf(today()) }
    val gave = people.filter { it !in out }.mapNotNull { p ->
        (parseMinor(if (differ) amounts[p].orEmpty() else each) ?: 0L).takeIf { it > 0L }?.let { TripBills.Gave(p, to, it, currency, day, TripCash.PUT_IN) }
    }
    EditorSheet("Add trip cash", onDismiss, canSave = gave.isNotEmpty(), onSave = { onSave(gave); onDismiss() }) {
        FieldLabel("Who carries it")
        Faces(people, { it == to }, "Carried by") { to = it }
        FieldLabel("Who put in")
        Faces(people, { it !in out }, "Put in by") { out = if (it in out) out - it else out + it }
        if (differ) people.filter { it !in out }.forEach { p -> Field(amounts[p].orEmpty(), { amounts[p] = it }, "${named(p)} put in", number = true) }
        else Field(each, { each = it }, "Each put in", number = true)
        OnOff("Different amounts", differ) { on ->
            if (on) people.forEach { p -> amounts[p] = each }
            differ = on
        }
        if (gave.isNotEmpty()) Text(
            "${MoneyFormat.format(gave.sumOf { it.amountMinor }, currency)} with ${if (to.isEmpty()) "you" else to}. This isn't spending yet: only each person's share of the bills is.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DayField("When", day, quick = listOf("Today" to today(), "Yesterday" to today() - 1)) { day = it ?: today() }
    }
}

/** What's left goes back, filled in with what each person is owed. */
@Composable
private fun HandBackSheet(pot: TripCash.Pot, trip: TripSummary, currency: String, onDismiss: () -> Unit, onSave: (List<TripBills.Gave>) -> Unit) {
    val people = remember(trip.members) { listOf(TripBills.ME) + trip.members }
    val start = remember { TripCash.handBack(pot) }
    val amounts = remember { mutableStateMapOf<String, String>().apply { start.forEach { (name, minor) -> put(people.firstOrNull { it.equals(name, ignoreCase = true) } ?: name, typed(minor)) } } }
    var day by rememberSaveable { mutableStateOf(today()) }
    val gave = people.mapNotNull { p -> (parseMinor(amounts[p].orEmpty()) ?: 0L).takeIf { it > 0L }?.let { TripBills.Gave(pot.holder, p, it, currency, day, TripCash.HANDED_BACK) } }
    val rest = pot.leftMinor - gave.sumOf { it.amountMinor }
    EditorSheet("Hand back trip cash", onDismiss, canSave = gave.isNotEmpty() && rest >= 0L, onSave = { onSave(gave); onDismiss() }) {
        Text(
            "Filled in with what's left of each person's cash. Change it if you hand back something else. Other money owed stays in Members.",
            style = MaterialTheme.typography.bodyMedium,
        )
        people.forEach { p ->
            val own = p.equals(pot.holder, ignoreCase = true)
            Field(amounts[p].orEmpty(), { amounts[p] = it }, if (own) (if (p.isEmpty()) "You keep" else "$p keeps") else if (p.isEmpty()) "You get" else "$p gets", number = true)
        }
        Text(
            if (rest >= 0L) "${MoneyFormat.format(rest, currency)} still in the cash after this" else "${MoneyFormat.format(-rest, currency)} more than there is",
            style = MaterialTheme.typography.bodyMedium, color = if (rest >= 0L) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
        DayField("When", day, quick = listOf("Today" to today(), "Yesterday" to today() - 1)) { day = it ?: today() }
    }
}

/** Where the cash came from and where it went. Bills paid another way are unticked here. */
@Composable
private fun PotSheet(pot: TripCash.Pot, money: (Long) -> String, actions: TripSettleActions, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var removing by remember { mutableStateOf<TripPaymentEntity?>(null) }
    removing?.let { p ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove this?") },
            text = { Text("${money(p.amountMinor)}, ${dayText(p.dateEpochDay)}. Balances go back to how they were without it.") },
            confirmButton = { TextButton(onClick = { actions.onRemovePayment(p.createdAtMillis); removing = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }

    @Composable
    fun Moved(p: TripPaymentEntity, who: String) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Face(who, 32.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(named(who), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(dayText(p.dateEpochDay), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Text(money(p.amountMinor), style = MaterialTheme.typography.titleSmall)
            IconButton(onClick = { removing = p }) { Icon(Icons.Rounded.Close, contentDescription = "Remove ${named(who)}'s ${money(p.amountMinor)}", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
        }
    }

    EditorSheet(if (pot.holder.isEmpty()) "Trip cash with you" else "Trip cash with ${pot.holder}", onDismiss) {
        Text(if (pot.leftMinor >= 0L) "${money(pot.leftMinor)} left" else "${money(-pot.leftMinor)} over", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = if (pot.leftMinor < 0L) cs.error else cs.onSurface)
        FieldLabel("Put in, ${money(pot.inMinor)}")
        pot.putIn.forEach { Moved(it, it.fromName) }
        if (pot.handedBack.isNotEmpty()) {
            FieldLabel("Handed back, ${money(pot.backMinor)}")
            pot.handedBack.forEach { Moved(it, it.toName) }
        }
        FieldLabel("Spent from it, ${money(pot.spentMinor)}")
        Text(
            if (pot.bills.isEmpty()) "Nothing yet. Every trip bill ${if (pot.holder.isEmpty()) "you pay" else "${pot.holder} pays"} shows here."
            else "Untick a bill ${if (pot.holder.isEmpty()) "you" else pot.holder} paid another way, like UPI or a card.",
            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
        )
        Column {
            pot.bills.forEach { s ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().toggleable(value = s.fromCash, role = Role.Checkbox) { actions.onCashBill(s.tx.createdAtMillis, it) }.heightIn(min = 52.dp).padding(vertical = 4.dp),
                ) {
                    Checkbox(checked = s.fromCash, onCheckedChange = null)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(s.tx.description.ifBlank { s.tx.categoryName ?: "Expense" }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(dayText(s.tx.dateEpochDay), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    Text(money(s.minor), style = MaterialTheme.typography.titleSmall, color = if (s.fromCash) cs.onSurface else cs.onSurfaceVariant)
                }
            }
        }
    }
}
