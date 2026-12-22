package com.justtrack.app.ui.start

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.Feature
import com.justtrack.app.onThisBuild
import com.justtrack.app.ui.icon

/**
 * First launch: pick the parts of the app you want. Spending, income and accounts are always there;
 * everything here can be changed later in Settings → Features.
 */
@Composable
fun FeaturePicker(
    startingOn: Set<Feature>,
    /** Changing phones: brings everything over instead. Null once it has. */
    onRestore: (() -> Unit)? = null,
    onDone: (Set<Feature>) -> Unit,
) {
    val choices = remember { Feature.entries.filter { it.onThisBuild && it != Feature.TRENDS } }
    val picked = remember(startingOn) { mutableStateListOf<Feature>().apply { addAll(startingOn.filter { it in choices }) } }
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 8.dp)) {
                Text("What do you want to track?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Spending, income and your accounts are always here. Pick anything else you'd use. You can change this any time in Settings → Features.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (onRestore != null) TextButton(onClick = onRestore, contentPadding = PaddingValues(vertical = 8.dp)) { Text("Changing phones? Restore a backup") }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(choices, key = { it.name }) { f ->
                    val on = f in picked
                    val border by animateColorAsState(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label = "border")
                    Surface(
                        onClick = { if (on) picked.remove(f) else picked.add(f) },
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(if (on) 2.dp else 1.dp, border),
                        color = if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(f.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(f.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(f.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(
                                if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (on) "${f.title} on" else "${f.title} off",
                                tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
            }
            Column(Modifier.padding(16.dp)) {
                Button(onClick = { onDone(picked.toSet()) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(if (picked.isEmpty()) "Start with just spending" else "Start tracking")
                }
                TextButton(onClick = { onDone(startingOn) }, modifier = Modifier.fillMaxWidth()) { Text("Skip, use the usual set") }
            }
        }
    }
}
