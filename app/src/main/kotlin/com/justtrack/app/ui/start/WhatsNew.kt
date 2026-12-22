package com.justtrack.app.ui.start

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.justtrack.app.ComingLater
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.UserPreferences
import com.justtrack.app.onThisBuild
import com.justtrack.app.ui.icon

/** Goes up with each version that has something to say here. */
internal const val WHATS_NEW = 20

private class News(val icon: ImageVector, val title: String, val about: String)

private val news = listOfNotNull(
    News(Icons.Rounded.ContentPaste, "Sort out anything", "Give an AI app a photo or message, paste its answer back, and bills, coupons, tickets and spends go where they belong").takeIf { ComingLater.SORT_ANYTHING },
    News(Icons.Rounded.Insights, "Deep dive", "A closer look at where your money goes, in Spend analysis").takeIf { ComingLater.DEEP_DIVE },
    News(Icons.Rounded.CalendarMonth, "Monthly recap", "Your month on one page, to keep or share"),
    News(Icons.Rounded.Bluetooth, "Send a trip over Bluetooth", "To a friend's phone next to yours, with no internet"),
    News(Icons.Rounded.Widgets, "New widgets", "Next ticket and Next metro, and the others redrawn"),
    News(Icons.Rounded.LocationCity, "Your city", "A home background that grows as you spend. Settings → Home screen").takeIf { ComingLater.CITY },
)

/** Sections people who had the app before may not have met: they start switched off. */
private val sections = listOf(Feature.METRO, Feature.TICKETS, Feature.WATCHLIST)

/** Once after an update: what's new, with a switch for each new section. [onSet] null leaves the switches out. */
@Composable
internal fun WhatsNew(prefs: UserPreferences?, onSet: (Feature, Boolean) -> Unit, onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    // Only the ones that were off when it opened, so a row doesn't vanish as it's switched on.
    val offered = remember { sections.filter { it.onThisBuild && prefs?.shows(it) == false } }
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 32.dp, bottom = 12.dp)) {
                Text("What's new", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (offered.isNotEmpty()) {
                    Text("New sections", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
                    offered.forEach { f ->
                        val on = prefs?.shows(f) == true
                        Row(
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxWidth().toggleable(value = on, role = Role.Switch) { onSet(f, it) }.padding(vertical = 10.dp),
                        ) {
                            Line(f.icon, f.title, f.about, Modifier.weight(1f))
                            Switch(checked = on, onCheckedChange = null)
                        }
                    }
                    Text("You can change these any time in Settings → Features.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Text(if (offered.isEmpty()) "In this version" else "Also new", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
                if (prefs == null) sections.filter { it.onThisBuild }.forEach { Line(it.icon, it.title, it.about, Modifier.padding(vertical = 10.dp)) }
                news.forEach { Line(it.icon, it.title, it.about, Modifier.padding(vertical = 10.dp)) }
            }
            Button(onClick = onDone, modifier = Modifier.padding(16.dp).fillMaxWidth().height(52.dp)) { Text("Continue") }
        }
    }
}

@Composable
private fun Line(icon: ImageVector, title: String, about: String, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = modifier) {
        Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(24.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(about, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
    }
}

/** The same page, to read again from Settings → Help. */
@Composable
internal fun WhatsNewDialog(onDone: () -> Unit) {
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        WhatsNew(null, { _, _ -> }, onDone)
    }
}
