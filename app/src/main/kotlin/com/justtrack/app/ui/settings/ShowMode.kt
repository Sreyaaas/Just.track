package com.justtrack.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.justtrack.app.DemoMode

/** Settings' switch for show mode, with what it does said before it does it. */
@Composable
fun ShowModeRow() {
    val context = LocalContext.current
    val on = remember { DemoMode.isOn(context) }
    var asking by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().findable("Show mode").clickable { asking = true }.padding(vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Show mode", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(
                if (on) "On: showing sample data" else "Show the app on sample data, yours out of sight",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = on, onCheckedChange = { asking = true })
    }
    if (asking) ShowModeAsk(on) { asking = false }
}

/**
 * Stays on screen while show mode is on, as a thin frame round the edge, so it's never mistaken for your own data
 * and covers nothing. Show mode is turned off from the top of Settings.
 */
@Composable
fun ShowModePill(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier.then(Modifier.fillMaxSize())
            .border(3.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f), RoundedCornerShape(28.dp)),
    )
}

@Composable
private fun ShowModeAsk(on: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Slideshow, contentDescription = null) },
        title = { Text(if (on) "Leave show mode?" else "Turn on show mode?") },
        text = {
            Text(
                if (on) {
                    "Your own data comes back and the sample data is deleted. The app opens again, behind your app lock if you use one."
                } else {
                    "The app opens again on sample data: a Goa trip, friends to settle up with, tickets, cards and three months of spends. " +
                        "Your own data is kept as it is and out of sight. Reminders, backups and widgets stay on your data. A thin frame shows while it's on; turn it off in Settings › Reminders & lock."
                },
            )
        },
        confirmButton = { Button(onClick = { DemoMode.set(context, !on) }) { Text(if (on) "Leave" else "Turn on") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
