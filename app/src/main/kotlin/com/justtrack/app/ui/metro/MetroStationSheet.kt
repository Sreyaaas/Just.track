package com.justtrack.app.ui.metro

import com.justtrack.app.ui.components.ModalBottomSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Elevator
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.MetroNetwork

/**
 * A station picked as From or To while looking around the map: it stays picked across line pages, so you
 * can choose From on Purple, go to Green and choose To there.
 */
object MetroPick {
    var city by mutableStateOf<String?>(null)
    var from by mutableStateOf<String?>(null)
    var to by mutableStateOf<String?>(null)

    fun clear() { city = null; from = null; to = null }

    /** Sets one end; when both are there, hands them back as a route and starts over. */
    fun set(city: String, id: String, asFrom: Boolean, onRoute: (String, String) -> Unit) {
        if (this.city != city) clear()
        this.city = city
        if (asFrom) from = id else to = id
        val f = from
        val t = to
        if (f != null && t != null && f != t) { clear(); onRoute(f, t) }
        else if (f != null && f == t) { if (asFrom) to = null else from = null }
    }

    /** "From Cubbon Park · now pick where to" at the top of a line's page while one end is picked. */
    fun banner(scope: LazyListScope, net: MetroNetwork, city: String) {
        if (this.city != city || (from == null && to == null)) return
        scope.item(key = "pick") {
            val f = from?.let { net.station(it)?.name }
            val t = to?.let { net.station(it)?.name }
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp)) {
                    Text(
                        if (f != null) "From $f · now pick where to, on any line" else "To $t · now pick where from, on any line",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { clear() }) { Icon(Icons.Rounded.Close, contentDescription = "Clear") }
                }
            }
        }
    }
}

/** A station: its lines, its gates out and where each goes, and From here / To here. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StationSheet(net: MetroNetwork, id: String, onFrom: () -> Unit, onTo: () -> Unit, onDismiss: () -> Unit) {
    val station = net.station(id) ?: return
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(station.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                net.linesAt(id).forEach { line ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(12.dp).background(line.tint, CircleShape))
                        Text(line.name, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onFrom, modifier = Modifier.weight(1f)) { Text("From here") }
                OutlinedButton(onClick = onTo, modifier = Modifier.weight(1f)) { Text("To here") }
            }
            if (station.exits.isNotEmpty()) {
                Text("Exits", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                station.exits.forEach { exit ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(exit.gate, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(40.dp).padding(vertical = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                        Text(exit.towards ?: "—", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        if (exit.lift) Icon(Icons.Rounded.Elevator, contentDescription = "Lift", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                }
                Text("Exits are unofficial, from OpenStreetMap (as of Dec 2026). Check the signs at the station.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
