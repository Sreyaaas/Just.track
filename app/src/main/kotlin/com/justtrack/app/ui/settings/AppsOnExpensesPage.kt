package com.justtrack.app.ui.settings

import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.justtrack.app.ui.components.SpendVia
import com.justtrack.app.ui.components.ViaGroup
import com.justtrack.app.ui.components.ViaMark

/** The Settings row that opens [AppsOnExpensesPage], with how many apps are on. */
@Composable
internal fun AppsOnExpensesRow(hidden: Set<String>, onOpen: () -> Unit) {
    val total = ViaGroup.entries.sumOf { SpendVia.options(it).size }
    val shown = ViaGroup.entries.sumOf { g -> SpendVia.options(g).count { "${g.name}:${it.key}" !in hidden } }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().findable("Apps on expenses").clickable(onClick = onOpen).padding(vertical = 6.dp),
    ) {
        Icon(Icons.Rounded.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Apps on expenses", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text("$shown of $total shown · Swiggy, Uber, MakeMyTrip…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Its own page: each group of apps, with a tick for whether it's offered when adding an expense. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppsOnExpensesPage(hidden: Set<String>, onSetShown: (String, Boolean) -> Unit, onCustom: (String, String, Boolean) -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Apps on expenses") },
                    navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) { padding ->
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Text(
                        "Ticked apps show as small chips when you add an expense in that kind of category, in this order. Drag ≡ to move one, untick the ones you never use, or add your own at the bottom of a group.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(ViaGroup.entries) { group ->
                    val options = SpendVia.options(group)
                    val ids = options.map { "${group.name}:${it.key}" }
                    val allOn = ids.none { it in hidden }
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp)) {
                                Text(group.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                TextButton(onClick = { ids.forEach { onSetShown(it, !allOn) } }) { Text(if (allOn) "None" else "All") }
                            }
                            val context = androidx.compose.ui.platform.LocalContext.current
                            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                            com.justtrack.app.ui.components.ReorderableColumn(
                                items = options,
                                keyOf = { it.key },
                                onPickUp = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) },
                                onOrder = { now -> SpendVia.saveOrder(context, group, now.map { it.key }) },
                            ) { via, handle, lifted ->
                                val id = "${group.name}:${via.key}"
                                val on = id !in hidden
                                Surface(color = if (lifted) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().clickable { onSetShown(id, !on) }.padding(start = 4.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                                    ) {
                                        com.justtrack.app.ui.components.DragGrip(handle)
                                        ViaMark(via, 28.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(via.label, style = MaterialTheme.typography.bodyMedium)
                                            if (via.store) Text("Shop · shows when it's not online", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (via.key.startsWith("c_")) {
                                            IconButton(onClick = { onCustom(group.name, (if (via.store) com.justtrack.app.ui.components.SpendVia.SHOP_MARK else "") + via.label, false) }) {
                                                Icon(androidx.compose.material.icons.Icons.Rounded.Close, contentDescription = "Remove ${via.label}")
                                            }
                                        } else {
                                            Checkbox(checked = on, onCheckedChange = { onSetShown(id, it) })
                                        }
                                    }
                                }
                            }
                            var draft by androidx.compose.runtime.saveable.rememberSaveable(group) { androidx.compose.runtime.mutableStateOf("") }
                            val hasShops = group in setOf(ViaGroup.SHOPPING, ViaGroup.GROCERIES, ViaGroup.TECH, ViaGroup.MEDICINE)
                            var asShop by androidx.compose.runtime.saveable.rememberSaveable(group) { androidx.compose.runtime.mutableStateOf(false) }
                            fun add() { if (draft.isNotBlank()) onCustom(group.name, (if (asShop && hasShops) com.justtrack.app.ui.components.SpendVia.SHOP_MARK else "") + draft.trim(), true); draft = "" }
                            if (hasShops) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(start = 16.dp, top = 6.dp)) {
                                androidx.compose.material3.FilterChip(selected = !asShop, onClick = { asShop = false }, label = { Text("An app") })
                                androidx.compose.material3.FilterChip(selected = asShop, onClick = { asShop = true }, label = { Text("A shop") })
                            }
                            androidx.compose.material3.OutlinedTextField(
                                value = draft,
                                onValueChange = { draft = it.take(30) },
                                placeholder = { Text(if (asShop && hasShops) "Add a shop you walk into" else "Add an app") },
                                singleLine = true,
                                trailingIcon = {
                                    if (draft.isNotBlank()) IconButton(onClick = { add() }) {
                                        Icon(androidx.compose.material.icons.Icons.Rounded.Add, contentDescription = "Add")
                                    }
                                },
                                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { add() }),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
