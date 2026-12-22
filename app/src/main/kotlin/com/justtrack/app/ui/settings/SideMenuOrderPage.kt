package com.justtrack.app.ui.settings

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.justtrack.app.data.local.Feature
import com.justtrack.app.ui.icon
import com.justtrack.app.ui.components.DragGrip
import com.justtrack.app.ui.components.ReorderableColumn

/** The order of the trackers in the side menu, set in Settings → Home screen. */
object MenuOrder {
    var names by mutableStateOf<List<String>>(emptyList())
        private set

    private fun prefs(context: Context) = context.getSharedPreferences("just_track_drawer", Context.MODE_PRIVATE)

    fun load(context: Context) {
        names = prefs(context).getString("menu_order", "").orEmpty().split(',').filter { it.isNotBlank() }
    }

    fun save(context: Context, order: List<String>) {
        prefs(context).edit().putString("menu_order", order.joinToString(",")).apply()
        names = order
    }

    fun sorted(features: List<Feature>): List<Feature> =
        features.sortedBy { f -> names.indexOf(f.name).let { if (it < 0) Int.MAX_VALUE else it } }
}

@Composable
internal fun SideMenuOrderRow(onOpen: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().findable("Side menu order").clickable(onClick = onOpen).padding(vertical = 6.dp),
    ) {
        Icon(Icons.AutoMirrored.Rounded.MenuOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Side menu order", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text("Put your trackers in the order you use them", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SideMenuOrderPage(shows: (Feature) -> Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Side menu order") },
                    navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) { padding ->
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            ) {
                Text(
                    "Drag ≡ to move a tracker. The side menu lists them in this order. Turn trackers on or off in Features.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val all = MenuOrder.sorted(Feature.inMenu)
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    ReorderableColumn(
                        items = all.filter(shows),
                        keyOf = { it.name },
                        onPickUp = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                        onOrder = { now ->
                            val names = now.map { it.name }
                            MenuOrder.save(context, names + all.map { it.name }.filterNot { it in names })
                        },
                        modifier = Modifier.padding(vertical = 6.dp),
                    ) { f, handle, lifted ->
                        Surface(color = if (lifted) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(52.dp).padding(start = 4.dp, end = 16.dp)) {
                                DragGrip(handle)
                                Icon(f.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(14.dp))
                                Text(f.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
