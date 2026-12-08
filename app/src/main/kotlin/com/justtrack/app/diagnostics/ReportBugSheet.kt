package com.justtrack.app.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.data.local.UserPreferences
import com.justtrack.app.domain.BugReportFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Report a bug: the user describes the problem, can see exactly what diagnostics are attached, then
 * the app opens a pre-filled GitHub issue in the browser. Nothing is sent by the app itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportBugSheet(
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    initialDescription: String = "",
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var description by remember { mutableStateOf(initialDescription) }
    var includeDiagnostics by remember { mutableStateOf(true) }
    var showPreview by remember { mutableStateOf(false) }
    var diagnostics by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        diagnostics = withContext(Dispatchers.IO) {
            runCatching { DiagnosticsReport.build(context, preferences) }
                .getOrElse { "Diagnostics unavailable: ${it.javaClass.simpleName}" }
        }
    }

    fun fullReport(): String =
        BugReportFormatter.body(description, if (includeDiagnostics) diagnostics else null)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Report a bug", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            }
            Text(
                "This opens a new issue on the app's GitHub page with your report filled in. You review it there and press Submit; the app itself sends nothing. You need a GitHub account.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("What went wrong?") },
                placeholder = { Text("e.g. The widget still shows yesterday's total") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Attach diagnostics", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(
                        "App and Android version, phone model, display settings, the last crash and recent app log. No amounts, notes or names.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = includeDiagnostics, onCheckedChange = { includeDiagnostics = it })
            }
            if (includeDiagnostics) {
                TextButton(onClick = { showPreview = !showPreview }) {
                    Text(if (showPreview) "Hide what's attached" else "See what's attached")
                }
                if (showPreview) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = diagnostics ?: "Collecting…",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
                            softWrap = false,
                            modifier = Modifier
                                .heightIn(max = 280.dp)
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(10.dp),
                        )
                    }
                }
            }

            Button(
                enabled = !includeDiagnostics || diagnostics != null,
                onClick = {
                    val (url, shortened) = BugReportFormatter.fittedIssueUrl(
                        description,
                        if (includeDiagnostics) diagnostics else null,
                    )
                    if (shortened) copyToClipboard(context, fullReport())
                    val opened = runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.isSuccess
                    when {
                        !opened -> {
                            copyToClipboard(context, fullReport())
                            Toast.makeText(context, "No browser found. The report was copied instead.", Toast.LENGTH_LONG).show()
                        }
                        shortened -> Toast.makeText(
                            context,
                            "The log was shortened to fit. The full report is on your clipboard if you want to paste it.",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                    if (opened) {
                        CrashLog.markSeen(context)
                        AppLog.i("Report", "Opened GitHub issue form")
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Open on GitHub") }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    enabled = !includeDiagnostics || diagnostics != null,
                    onClick = {
                        copyToClipboard(context, fullReport())
                        Toast.makeText(context, "Report copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Copy") }
                OutlinedButton(
                    enabled = !includeDiagnostics || diagnostics != null,
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, BugReportFormatter.title(description))
                            putExtra(Intent.EXTRA_TEXT, fullReport())
                        }
                        runCatching { context.startActivity(Intent.createChooser(send, "Share bug report")) }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Share") }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("just.track bug report", text))
}

/** Shown once after the app restarts from a crash. */
@Composable
fun CrashFollowUpDialog(onReport: () -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(24.dp)) },
        title = { Text("just.track closed unexpectedly") },
        text = { Text("Entries you saved are kept. Would you like to report what happened so it can be fixed?") },
        confirmButton = { TextButton(onClick = onReport) { Text("Report") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}
