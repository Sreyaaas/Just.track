package com.justtrack.app.ui.home

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Said once: the weekly backup in Downloads can be read by anyone with the file until it has a password. */
@Composable
internal fun BackupLockCard(show: Boolean, onLock: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("backup_lock_hint", Context.MODE_PRIVATE) }
    var said by remember { mutableStateOf(prefs.getBoolean("said", false)) }
    if (!show || said) return
    fun done() { prefs.edit().putBoolean("said", true).apply(); said = true }
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(20.dp), color = cs.tertiaryContainer, contentColor = cs.onTertiaryContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp)) {
            Text("Your weekly backup isn't locked", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            Text("Anyone who gets the file from Downloads can read it. A password fixes that.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(end = 8.dp))
            Row {
                TextButton(onClick = { done(); onLock() }) { Text("Set a password") }
                TextButton(onClick = { done() }) { Text("Not now") }
            }
        }
    }
}
