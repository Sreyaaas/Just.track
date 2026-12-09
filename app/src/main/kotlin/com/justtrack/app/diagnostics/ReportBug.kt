package com.justtrack.app.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.UserPreferences
import com.justtrack.app.domain.BugReport
import com.justtrack.app.domain.BugReportFormatter
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Report a bug in one tap: collects the phone details and the log, writes the issue, and opens it on
 * GitHub ready to send. The app itself sends nothing.
 */
object ReportBug {
    private val busy = AtomicBoolean(false)

    fun openOnGitHub(context: Context, scope: CoroutineScope, prefs: UserPreferences, aboutCrash: Boolean = false) =
        withReport(context, scope, prefs, aboutCrash) { report ->
            val (url, cut) = BugReportFormatter.issueLink(report)
            if (cut) copy(context, BugReportFormatter.body(report))
            val opened = runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            if (opened) {
                CrashLog.markSeen(context)
                Toast.makeText(context, "Filled in for you. Press Create on GitHub to send it.", Toast.LENGTH_LONG).show()
            } else {
                shareReport(context, report)
            }
        }

    /** For anyone without a GitHub account: the same report through WhatsApp, email and so on. */
    fun share(context: Context, scope: CoroutineScope, prefs: UserPreferences) =
        withReport(context, scope, prefs, aboutCrash = false) { shareReport(context, it) }

    private fun withReport(
        context: Context,
        scope: CoroutineScope,
        prefs: UserPreferences,
        aboutCrash: Boolean,
        use: (BugReport) -> Unit,
    ) {
        // A second tap while the log is being read would open GitHub twice.
        if (!busy.compareAndSet(false, true)) return
        scope.launch(Dispatchers.Main) {
            try {
                use(withContext(Dispatchers.IO) { DiagnosticsReport.collect(context.applicationContext, prefs, aboutCrash) })
            } finally {
                busy.set(false)
            }
        }
    }

    private fun shareReport(context: Context, report: BugReport) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "just.track: " + BugReportFormatter.title(report))
            putExtra(Intent.EXTRA_TEXT, BugReportFormatter.body(report))
        }
        val shown = runCatching {
            context.startActivity(Intent.createChooser(send, "Send bug report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (!shown) {
            copy(context, BugReportFormatter.body(report))
            Toast.makeText(context, "Report copied", Toast.LENGTH_LONG).show()
        }
    }

    private fun copy(context: Context, text: String) {
        runCatching {
            (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                ?.setPrimaryClip(ClipData.newPlainText("just.track bug report", text))
        }
    }
}

/** Shown once after the app restarts from a crash. */
@Composable
fun CrashFollowUpDialog(onReport: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(24.dp)) },
        title = { Text("just.track closed by itself") },
        text = {
            Text(
                "Your entries are safe. Report opens GitHub with the crash log already filled in. " +
                    "Amounts, notes and names are never included.",
            )
        },
        confirmButton = { TextButton(onClick = onReport) { Text("Report") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}
