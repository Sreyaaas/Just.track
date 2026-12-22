package com.justtrack.app.ui.insights

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.PayWay
import com.justtrack.app.data.local.PaymentStore
import com.justtrack.app.domain.PayService

/** The names of your bank accounts, to say which one an ID pays into. */
val LocalBankNames = compositionLocalOf<List<String>> { emptyList() }

/** Every way friends can pay you, a slim row each: tap one to change it, or add another. [onChange] runs after any change. */
@Composable
fun PayWaysList(currency: String, onChange: () -> Unit = {}) {
    val context = LocalContext.current
    var ways by remember { mutableStateOf(PaymentStore.ways(context)) }
    var editing by remember { mutableStateOf<PayWay?>(null) }
    var adding by remember { mutableStateOf(false) }
    fun reread() { ways = PaymentStore.ways(context); onChange() }
    val main = PaymentStore.main(context)
    Column {
        ways.forEach { way ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { editing = way }.heightIn(min = 48.dp).padding(vertical = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(way.shown, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(way.bank, way.service.label).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (ways.size > 1) {
                    if (way == main) Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                        Text("Main", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    } else TextButton(onClick = { PaymentStore.setMain(context, way); reread() }) { Text("Make main") }
                }
            }
        }
        if (ways.isEmpty()) PayWayForm(currency, null) { PaymentStore.saveWay(context, null, it); reread() }
        else TextButton(onClick = { adding = true }) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Text("Add another", modifier = Modifier.padding(start = 6.dp))
        }
    }
    val open = editing
    if (adding || open != null) AlertDialog(
        onDismissRequest = { adding = false; editing = null },
        title = { Text(if (open == null) "Add another way to be paid" else "Change this one") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PayWayForm(currency, open) { PaymentStore.saveWay(context, open, it); adding = false; editing = null; reread() }
                if (open != null) TextButton(onClick = { PaymentStore.removeWay(context, open); editing = null; reread() }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { adding = false; editing = null }) { Text("Cancel") } },
    )
}

/** The bank it pays into, if you want to say, then the ID or link itself. */
@Composable
internal fun PayWayForm(currency: String, start: PayWay?, onSave: (PayWay) -> Unit) {
    var bank by remember { mutableStateOf(start?.bank) }
    // A bank that's since been renamed or removed stays to pick from.
    val banks = (LocalBankNames.current + listOfNotNull(start?.bank)).distinct()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (banks.isNotEmpty()) {
            Text("Pays into", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                banks.forEach { name -> FilterChip(selected = name == bank, onClick = { bank = if (name == bank) null else name }, label = { Text(name) }) }
            }
        }
        PayMethodEditor(currency, start?.service, start?.handle.orEmpty()) { service: PayService, handle: String -> onSave(PayWay(service, handle, bank)) }
    }
}

/** The ways to choose between for this one payment, by bank when it's known. */
@Composable
fun PayWayChips(ways: List<PayWay>, chosen: PayWay?, onPick: (PayWay) -> Unit, modifier: Modifier = Modifier) {
    if (ways.size < 2) return
    // Two IDs into one bank are told apart by the ID.
    fun label(way: PayWay) = way.bank?.takeIf { b -> ways.count { it.bank == b } == 1 } ?: way.shown
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        ways.forEach { way -> FilterChip(selected = way == chosen, onClick = { onPick(way) }, label = { Text(label(way), maxLines = 1) }) }
    }
}
