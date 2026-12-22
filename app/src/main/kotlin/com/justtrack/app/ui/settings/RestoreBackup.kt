package com.justtrack.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.transfer.JustTrackBackupPayload
import com.justtrack.app.domain.BackupCrypto
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Restoring a backup, from Settings and from the first screen: picks the file, asks for its password if it has one,
 * says what's in it, and hands it over only on a yes. Call what this returns to start.
 * [fresh]: nothing on this phone yet, so there's nothing to warn about replacing.
 */
@Composable
internal fun rememberBackupRestore(
    onDecrypt: (content: String, password: String, (Result<String>) -> Unit) -> Unit,
    fresh: Boolean = false,
    onRestore: (content: String, backup: JustTrackBackupPayload) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lockedRestoreContent by remember { mutableStateOf<String?>(null) }
    var pendingRestoreContent by remember { mutableStateOf<String?>(null) }
    var restoreError by remember { mutableStateOf<String?>(null) }

    val jsonRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) scope.launch {
            val content = readTextFrom(context, uri)
            when {
                content == null -> tell(context, "Couldn't open that file. Copy it to this phone and try again")
                BackupCrypto.isEncrypted(content) -> {
                    restoreError = null
                    lockedRestoreContent = content
                }
                else -> pendingRestoreContent = content
            }
        }
    }

    lockedRestoreContent?.let { content ->
        var password by remember(content) { mutableStateOf("") }
        var busy by remember(content) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!busy) lockedRestoreContent = null },
            title = { Text("This backup is locked") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter the password it was saved with.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            restoreError = null
                        },
                        label = { Text("Password") },
                        singleLine = true,
                        isError = restoreError != null,
                        supportingText = restoreError?.let { msg -> { Text(msg) } },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = password.isNotEmpty() && !busy,
                    onClick = {
                        busy = true
                        onDecrypt(content, password) { result ->
                            busy = false
                            result.onSuccess { plain ->
                                lockedRestoreContent = null
                                pendingRestoreContent = plain
                            }.onFailure { err ->
                                restoreError = if (err is BackupCrypto.WrongPasswordException) {
                                    "Wrong password"
                                } else {
                                    err.localizedMessage ?: "Couldn't open this backup"
                                }
                            }
                        }
                    },
                ) { Text(if (busy) "Unlocking…" else "Unlock") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { lockedRestoreContent = null }) { Text("Cancel") }
            },
        )
    }

    pendingRestoreContent?.let { content ->
        // Read away from the screen: a backup with ticket files in it can be 20 MB.
        val read by androidx.compose.runtime.produceState<Result<com.justtrack.app.data.transfer.JustTrackBackupPayload>?>(null, content) {
            value = withContext(Dispatchers.Default) { runCatching { com.justtrack.app.data.transfer.JsonBackupManager.decodeBackup(content) } }
        }
        val summary = read?.getOrNull()
        if (read != null) AlertDialog(
            onDismissRequest = { pendingRestoreContent = null },
            title = { Text(if (summary != null) (if (fresh) "Restore this backup?" else "Replace everything with this backup?") else "Can't restore this file") },
            text = {
                if (summary == null || summary.accounts.isEmpty()) {
                    Text("This file isn't a just.track backup, or it's damaged. Nothing was changed.")
                } else {
                    val saved = java.time.Instant.ofEpochMilli(summary.exportedAtMillis)
                        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                        .format(DateTimeFormatter.ofPattern("d MMM yyyy"))
                    val extras = buildList {
                        summary.recurringBills?.let { add("${it.size} bills") }
                        summary.wishlist?.let { add("${it.size} wishlist items") }
                        summary.savedChats?.let { add("${it.size} saved chats") }
                        add("${summary.trips.size} trips")
                    }.joinToString(", ")
                    Text(
                        "Saved on $saved, with ${summary.transactions.size} records, $extras." + if (fresh) "" else "\n\n" +
                            "Everything currently on this phone is replaced. This can't be undone, so save a backup of the current data first if you might need it.",
                    )
                }
            },
            confirmButton = {
                if (summary != null && summary.accounts.isNotEmpty()) {
                    Button(onClick = {
                        pendingRestoreContent = null
                        onRestore(content, summary)
                    }) { Text(if (fresh) "Restore" else "Replace") }
                } else {
                    TextButton(onClick = { pendingRestoreContent = null }) { Text("OK") }
                }
            },
            dismissButton = if (summary != null && summary.accounts.isNotEmpty()) {
                { TextButton(onClick = { pendingRestoreContent = null }) { Text("Cancel") } }
            } else {
                null
            },
        )
    }

    return { jsonRestoreLauncher.launch(arrayOf("application/json", "*/*")) }
}

/** The sections [backup] has something in, for a backup from before the choice of sections was saved with it. */
internal fun sectionsIn(backup: JustTrackBackupPayload): Set<Feature> = buildSet {
    if (backup.investments.isNotEmpty()) add(Feature.INVESTMENTS)
    if (backup.trips.isNotEmpty()) add(Feature.TRIPS)
    if (!backup.recurringBills.isNullOrEmpty() || !backup.refunds.isNullOrEmpty()) add(Feature.BILLS)
    if (!backup.wishlist.isNullOrEmpty()) add(Feature.WISHLIST)
    if (!backup.savedChats.isNullOrEmpty()) add(Feature.CHATS)
    if (!backup.cards.isNullOrEmpty() || !backup.coupons.isNullOrEmpty()) add(Feature.CARDS)
    if (!backup.places.isNullOrEmpty()) add(Feature.PLACES)
    if (!backup.watchlist.isNullOrEmpty()) add(Feature.WATCHLIST)
    if (!backup.sideJobs.isNullOrEmpty()) add(Feature.SIDE_INCOME)
    if (!backup.todoLists.isNullOrEmpty()) add(Feature.LISTS)
}
