package com.justtrack.app.lock

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.justtrack.app.ui.settings.ChoiceChips
import com.justtrack.app.ui.settings.FieldLabel
import com.justtrack.app.ui.settings.SettingSwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class Way(val label: String, val kind: CodeKind?) {
    PHONE("Phone's lock", null),
    PIN("Its own PIN", CodeKind.PIN),
    PASSWORD("Its own password", CodeKind.PASSWORD),
}

private enum class Away(val label: String, val millis: Long) {
    NOW("Right away", 0L),
    MINUTE("After 1 minute", 60_000L),
    FIVE("After 5 minutes", 300_000L),
}

/** The app lock's settings. Every change that could weaken it asks who's there first. */
@Composable
internal fun LockSettings(on: Boolean, onToggle: (Boolean) -> Unit) {
    val context = LocalContext.current
    val code = remember(context) { LockCode(context) }
    var changes by remember { mutableIntStateOf(0) }
    val kind = remember(changes) { code.kind }
    var finger by remember { mutableStateOf(code.fingerprint) }
    var away by remember { mutableLongStateOf(code.awayMillis) }
    var confirming by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var choosing by remember { mutableStateOf<CodeKind?>(null) }

    fun confirm(title: String, then: () -> Unit) {
        val activity = context.findFragmentActivity() ?: return
        if (code.kind == null) PhoneLock.ask(activity, title, "Confirm it's you", onDone = then) else confirming = title to then
    }

    SettingSwitchRow(
        title = "Lock the app",
        subtitle = "Asks who you are before it shows anything",
        checked = on,
        onCheckedChange = { turnOn ->
            if (turnOn) {
                AppLock.open()
                onToggle(true)
            } else {
                confirm("Turn off app lock") {
                    code.clear()
                    Fingerprint.forget()
                    changes++
                    onToggle(false)
                }
            }
        },
    )
    if (on) {
        FieldLabel("Open it with")
        ChoiceChips(
            options = Way.entries,
            selected = Way.entries.first { it.kind == kind },
            label = { it.label },
            onSelect = { way ->
                if (way.kind != kind) {
                    confirm("Change app lock") {
                        if (way.kind != null) {
                            choosing = way.kind
                        } else {
                            code.clear()
                            Fingerprint.forget()
                            changes++
                        }
                    }
                }
            },
        )
        Text(
            if (kind == null) "Fingerprint, or the PIN, pattern or password you unlock the phone with" else "Different from the phone's, so someone who knows that still can't open this. If you forget it, it can't be recovered: keep a backup.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (kind != null) {
            TextButton(onClick = { confirm("Change your ${kind.label}") { choosing = kind } }) { Text("Change ${kind.label}") }
            if (Fingerprint.isOnPhone(context)) {
                SettingSwitchRow(
                    title = "Fingerprint too",
                    subtitle = "If a new fingerprint is added to the phone, it asks for your ${kind.label} first",
                    checked = finger,
                    onCheckedChange = { use ->
                        fun apply() {
                            code.fingerprint = use
                            finger = use
                            if (use) Fingerprint.trust(context) else Fingerprint.forget()
                        }
                        if (use) confirm("Open with a fingerprint") { apply() } else apply()
                    },
                )
            }
        }
        FieldLabel("Lock again when you leave")
        ChoiceChips(
            options = Away.entries,
            selected = Away.entries.firstOrNull { it.millis == away } ?: Away.MINUTE,
            label = { it.label },
            onSelect = { choice ->
                code.awayMillis = choice.millis
                away = choice.millis
            },
        )
    }

    confirming?.let { (title, then) ->
        val now = code.kind ?: return@let
        val activity = context.findFragmentActivity()
        val ready = remember { code.fingerprint && Fingerprint.isReady(context) }
        fun done() {
            confirming = null
            then()
        }
        FullScreen({ confirming = null }) {
            var message by remember { mutableStateOf("Enter your ${now.label}") }
            CodeEntry(
                kind = now, title = title, message = message, button = "Continue", waitMillis = code::waitMillis,
                onFingerprint = if (ready && activity != null) ({ Fingerprint.ask(activity, title, "Use ${now.label}", { if (it.isNotEmpty()) message = it }, ::done) }) else null,
                onCancel = { confirming = null },
            ) { typed ->
                when (code.checkAndTrust(context, typed)) {
                    LockCode.Answer.RIGHT -> null.also { done() }
                    LockCode.Answer.WRONG -> "That's not it"
                    LockCode.Answer.WAIT -> ""
                    LockCode.Answer.BROKEN -> "Close the app and open it again"
                }
            }
        }
    }
    choosing?.let { picked ->
        var first by remember(picked) { mutableStateOf<String?>(null) }
        var mismatch by remember(picked) { mutableStateOf(false) }
        FullScreen({ choosing = null }) {
            CodeEntry(
                kind = picked,
                title = if (first == null) "Choose a ${picked.label}" else "Type it again",
                message = when {
                    mismatch -> "Those two didn't match. Start again."
                    first != null -> "So you know it's right"
                    picked == CodeKind.PIN -> "At least 6 numbers"
                    else -> "At least 8 characters"
                },
                button = if (first == null) "Next" else "Save",
                onCancel = { choosing = null },
            ) { typed ->
                val before = first
                when {
                    before == null -> LockCode.problemWith(picked, typed) ?: null.also {
                        mismatch = false
                        first = typed
                    }
                    before != typed -> null.also {
                        first = null
                        mismatch = true
                    }
                    else -> {
                        withContext(Dispatchers.Default) {
                            code.set(picked, typed)
                            if (code.fingerprint) Fingerprint.trust(context)
                        }
                        changes++
                        choosing = null
                        null
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreen(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, securePolicy = SecureFlagPolicy.SecureOn)) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().padding(0.dp), content = content)
    }
}
