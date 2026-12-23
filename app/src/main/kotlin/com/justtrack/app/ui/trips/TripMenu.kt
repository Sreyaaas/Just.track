package com.justtrack.app.ui.trips

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.ui.sections.EditorSheet

/** Everything you can do with a trip, each with what it's for: sharing on top, the rest under it. */
@Composable
internal fun TripMenu(
    trip: TripSummary,
    canTap: Boolean,
    undoable: Int,
    onDismiss: () -> Unit,
    onSummary: () -> Unit,
    onSend: () -> Unit,
    onTap: () -> Unit,
    onEdit: () -> Unit,
    onPastPayments: () -> Unit,
    onSavings: () -> Unit,
    onUndo: () -> Unit,
    /** Who the last sync came from, while it can still be undone. */
    syncedFrom: String? = null,
    onUndoSync: () -> Unit = {},
    onGuide: () -> Unit = {},
) {
    val look = tripLook(trip.tripName, trip.tripEntity.notes)
    val cs = MaterialTheme.colorScheme
    fun then(run: () -> Unit): () -> Unit = { onDismiss(); run() }

    @Composable
    fun Line(icon: ImageVector, title: String, detail: String, tint: Color, run: () -> Unit) {
        Row(
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = then(run)).heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(detail, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    EditorSheet(trip.tripName, onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = look.deep, contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(6.dp)) {
                Line(Icons.Rounded.Share, "Share summary", "A message with totals and who owes what", look.pop, onSummary)
                Line(Icons.AutoMirrored.Rounded.Send, "Send update", "The whole trip, for a friend with just.track", look.pop, onSend)
                if (canTap) Line(Icons.Rounded.Contactless, "Tap to sync", "Hold two phones together", look.pop, onTap)
            }
        }
        Column {
            Line(Icons.AutoMirrored.Rounded.MenuBook, "How to run a trip's money", "Trip cash, two phones, friends without the app", cs.primary, onGuide)
            Line(Icons.Rounded.Edit, "Edit trip", "Name, dates, people, budget and cover", cs.primary, onEdit)
            Line(Icons.Rounded.History, "Add past payments", "Pick ones you already logged", cs.primary, onPastPayments)
            Line(Icons.Rounded.Savings, if ((trip.tripEntity.savingsGoalMinor ?: 0L) > 0L) "Edit savings goal" else "Save up for this trip", "Put money aside before you go", cs.primary, onSavings)
            if (undoable > 0) Line(Icons.AutoMirrored.Rounded.Undo, "Undo a settle", if (undoable == 1) "One from the last 24 hours" else "$undoable from the last 24 hours", cs.primary, onUndo)
            if (syncedFrom != null) Line(Icons.AutoMirrored.Rounded.Undo, "Undo last sync", "Puts the trip back as it was before $syncedFrom's update", cs.primary, onUndoSync)
        }
    }
}
