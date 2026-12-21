package com.justtrack.app.ui.metro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.Metro

/** Settings → Metro: one row that opens which end of each line is shown on top. */
@Composable
fun MetroSettings(startCity: String = Metro.CITIES.first()) {
    var open by remember { mutableStateOf(false) }
    val turned = MetroPrefs.flipped?.size ?: MetroPrefs.load(LocalContext.current).size
    Column(
        Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("Which end is on top", style = MaterialTheme.typography.bodyLarge)
        Text(
            if (turned == 0) "Each line's stations, top to bottom, on its page and when picking a station"
            else "$turned ${if (turned == 1) "line turned" else "lines turned"} round",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (open) LineEndsSheet(startCity) { open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LineEndsSheet(startCity: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var city by remember { mutableStateOf(startCity) }
    val net = rememberMetro(city)
    MetroPrefs.flipped // redraw when flipped
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Which end is on top", style = MaterialTheme.typography.titleLarge)
            Text("Tap a line to turn it round, so the end you start from comes first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                Metro.CITIES.forEach { c -> FilterChip(selected = c == city, onClick = { city = c }, label = { Text(cityLabel(c)) }) }
            }
            net?.lines?.forEach { line ->
                val (top, bottom) = MetroPrefs.ends(context, city, line) { net.station(it)?.name ?: it }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().clickable { MetroPrefs.flip(context, city, line.id) }.padding(vertical = 6.dp),
                ) {
                    Box(Modifier.size(14.dp).background(line.tint, CircleShape))
                    Column(Modifier.weight(1f)) {
                        Text(line.name, style = MaterialTheme.typography.bodyLarge)
                        Text("$top first · $bottom last", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { MetroPrefs.flip(context, city, line.id) }) { Icon(Icons.Rounded.SwapVert, contentDescription = "Turn ${line.name} round") }
                }
            }
        }
    }
}
