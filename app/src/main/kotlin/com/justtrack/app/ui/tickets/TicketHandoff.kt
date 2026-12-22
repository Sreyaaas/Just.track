package com.justtrack.app.ui.tickets

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.Ticket
import com.justtrack.app.domain.Tickets
import com.justtrack.app.ui.components.ModalBottomSheet
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** A ticket as a friend gets it: its QR goes along; the screenshot it came from and this phone's trip don't. */
internal fun Ticket.toSend(): Ticket = copy(original = "", tripId = null, raw = raw.take(4000))

/** Puts tickets from a friend in the wallet, skipping ones already there. Gives back the ones added. */
internal fun TicketStore.takeIn(context: Context, came: List<Ticket>, tripFor: (Ticket) -> Long?): List<Ticket> {
    val now = System.currentTimeMillis()
    val before = flow(context).value.orEmpty()
    val added = mutableListOf<Ticket>()
    came.forEachIndexed { i, t ->
        val mine = t.copy(id = now + i, createdAtMillis = now + i, original = "", tripId = tripFor(t))
        if (Tickets.duplicateOf(mine, before + added) == null) added += mine
    }
    if (added.isNotEmpty()) save(context, before + added)
    return added
}

/** Tickets to tick, one line each. */
@Composable
internal fun TicketTicks(tickets: List<Ticket>, picked: Set<Long>, onPicked: (Set<Long>) -> Unit) {
    val fmt = remember { DateTimeFormatter.ofPattern("d MMM") }
    Column {
        tickets.forEach { t ->
            fun flip() = onPicked(if (t.id in picked) picked - t.id else picked + t.id)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Checkbox) { flip() }.padding(vertical = 2.dp),
            ) {
                Checkbox(checked = t.id in picked, onCheckedChange = { flip() })
                Icon(kindStyle(t.kind).first, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 12.dp).size(20.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        t.title.ifBlank { t.kind.label }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    val detail = listOfNotNull(
                        t.startDay?.let { LocalDate.ofEpochDay(it).format(fmt) },
                        listOf(t.from, t.to).filter { it.isNotBlank() }.joinToString(" to ").ifBlank { null },
                    ).joinToString(" · ")
                    if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** On sending a trip: its tickets can go too. Off until asked for, as they have names, seats and booking numbers. */
@Composable
internal fun TripTicketsToo(tickets: List<Ticket>, picked: Set<Long>, onPicked: (Set<Long>) -> Unit) {
    if (tickets.isEmpty()) return
    val on = picked.isNotEmpty()
    Column(Modifier.fillMaxWidth()) {
        fun flip() = onPicked(if (on) emptySet() else tickets.map { it.id }.toSet())
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Switch) { flip() }.padding(vertical = 4.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Send tickets too", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    if (on) "${picked.size} of ${tickets.size}, with names, seats and QR codes" else "This trip has ${tickets.size}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = on, onCheckedChange = { flip() })
        }
        if (on && tickets.size > 1) Column(Modifier.heightIn(max = 190.dp).verticalScroll(rememberScrollState())) { TicketTicks(tickets, picked, onPicked) }
    }
}

/** Which tickets go across in one tap. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickTicketsSheet(tickets: List<Ticket>, today: Long, onSend: (List<Ticket>) -> Unit, onDismiss: () -> Unit) {
    val (up, past) = remember(tickets) { Tickets.sorted(tickets, today) }
    val order = up + past
    var picked by remember { mutableStateOf(emptySet<Long>()) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Send tickets", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                val target = (up.ifEmpty { past }).map { it.id }.toSet()
                TextButton(onClick = { picked = if (picked == target) emptySet() else target }) {
                    Text(if (picked == target) "Clear" else if (up.isNotEmpty() && past.isNotEmpty()) "All coming up" else "All")
                }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { TicketTicks(order, picked) { picked = it } }
            Button(enabled = picked.isNotEmpty(), onClick = { onSend(order.filter { it.id in picked }) }, modifier = Modifier.fillMaxWidth()) {
                Text(when (picked.size) { 0 -> "Pick tickets to send"; 1 -> "Send 1 ticket"; else -> "Send ${picked.size} tickets" })
            }
        }
    }
}
