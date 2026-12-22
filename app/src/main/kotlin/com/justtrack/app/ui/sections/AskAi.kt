package com.justtrack.app.ui.sections

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.justtrack.app.ui.bills.Assistant
import com.justtrack.app.ui.bills.clipboard
import com.justtrack.app.ui.bills.openAssistant
import com.justtrack.app.ui.chats.AiAppLogo

/**
 * The app stays offline, so anything that needs looking up goes out as a prompt to an AI app and comes back by
 * Paste. [prompt] is only built when an AI is tapped. No [onAnswer] means the answer is for reading over there.
 */
@Composable
internal fun AskAi(
    prompt: () -> String,
    onAsked: () -> Unit = {},
    enabled: Boolean = true,
    toast: String = "Prompt's in. Send it, copy the whole answer, then come back and tap Paste",
    note: String? = null,
    /** Lets photos be picked here and go along with the question. */
    photos: Boolean = false,
    /** Photos that came with a share. */
    given: List<Uri> = emptyList(),
    onAnswer: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    var picked by remember(given) { mutableStateOf(given) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (photos) PhotosRow(picked) { picked = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Assistant.entries.forEach { ai ->
                Surface(
                    onClick = {
                        onAsked()
                        openAssistant(context, ai, prompt(), toast = if (picked.isEmpty()) toast else null, photos = picked)
                    },
                    enabled = enabled,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 12.dp),
                    ) {
                        AiAppLogo(ai.app, 28.dp)
                        Text(ai.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
        if (onAnswer != null) {
            Button(onClick = { onAnswer(clipboard(context)) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Paste its answer")
            }
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}
