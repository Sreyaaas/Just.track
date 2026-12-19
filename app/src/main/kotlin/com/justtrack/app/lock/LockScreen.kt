package com.justtrack.app.lock

import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Covers the app until it's unlocked. */
@Composable
internal fun LockScreen() {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() } ?: return
    val code = remember(context) { LockCode(context) }
    var kind by remember { mutableStateOf(code.kind) }
    // The app's own code was set but its stored check is damaged: the phone's lock stands in, and must really check.
    var broken by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    // Nobody can record or mirror the code being typed.
    DisposableEffect(activity) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    val own = kind
    if (own == null) {
        val ask = { PhoneLock.ask(activity, "Unlock just.track", "Use your fingerprint or the phone's lock", { message = it }, mustCheck = broken) { AppLock.open() } }
        LaunchedEffect(Unit) { ask() }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(32.dp),
        ) {
            LockHeader(Icons.Rounded.Fingerprint, "just.track", message.ifEmpty { "Locked" })
            Spacer(Modifier.height(24.dp))
            Button(onClick = ask, shape = RoundedCornerShape(16.dp)) { Text("Unlock") }
        }
    } else {
        val finger = remember { code.fingerprint && Fingerprint.isReady(context) }
        val ask = { Fingerprint.ask(activity, "Unlock just.track", "Use ${own.label}", { message = it }) { AppLock.open() } }
        LaunchedEffect(Unit) { if (finger) ask() }
        CodeEntry(
            kind = own,
            title = "just.track",
            message = message.ifEmpty { "Enter your ${own.label}" },
            button = "Unlock",
            waitMillis = code::waitMillis,
            onFingerprint = if (finger) ask else null,
        ) { typed ->
            when (code.checkAndTrust(context, typed)) {
                LockCode.Answer.RIGHT -> null.also { AppLock.open() }
                LockCode.Answer.BROKEN -> "".also { broken = true; kind = null }
                LockCode.Answer.WRONG -> "That's not it"
                LockCode.Answer.WAIT -> ""
            }
        }
    }
}

/** Checks the code away from the main thread. A right one also trusts the phone's current fingerprints. */
internal suspend fun LockCode.checkAndTrust(context: android.content.Context, typed: String): LockCode.Answer = withContext(Dispatchers.Default) {
    check(typed).also { if (it == LockCode.Answer.RIGHT && fingerprint) Fingerprint.trust(context) }
}

@Composable
private fun LockHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, message: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
    ) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp)) }
    Spacer(Modifier.height(14.dp))
    Text(title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
    Spacer(Modifier.height(4.dp))
    Text(
        message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/**
 * Asks for a PIN on the app's own keypad, so no keyboard app sees it, or for a password. [onCode] answers with what
 * went wrong, or null. The typed code is only ever held in memory.
 */
@Composable
internal fun CodeEntry(
    kind: CodeKind,
    title: String,
    message: String,
    button: String,
    waitMillis: () -> Long = { 0L },
    onFingerprint: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    onCode: suspend (String) -> String?,
) {
    val scope = rememberCoroutineScope()
    var typed by remember { mutableStateOf("") }
    var problem by remember(title, message) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var waiting by remember { mutableLongStateOf(waitMillis()) }
    LaunchedEffect(busy) {
        while (true) {
            waiting = waitMillis()
            if (waiting <= 0L) break
            delay(1_000)
        }
    }
    val ready = typed.isNotEmpty() && !busy && waiting <= 0L
    val submit = {
        if (ready) {
            busy = true
            val sent = typed
            typed = ""
            scope.launch {
                problem = onCode(sent)
                busy = false
            }
        }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 24.dp),
    ) {
        LockHeader(
            Icons.Rounded.Lock,
            title,
            when {
                waiting > 0L -> "Too many wrong tries. Wait ${waitText(waiting)}."
                busy -> "Checking…"
                else -> problem?.ifEmpty { null } ?: message
            },
        )
        Spacer(Modifier.height(22.dp))
        if (kind == CodeKind.PIN) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(16.dp).clearAndSetSemantics { contentDescription = "${typed.length} numbers entered" },
            ) {
                repeat(typed.length.coerceAtMost(12)) { Box(Modifier.size(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)) }
            }
            Spacer(Modifier.height(18.dp))
            PinPad(
                enabled = !busy && waiting <= 0L,
                onDigit = { if (typed.length < 12) typed += it },
                onErase = { typed = typed.dropLast(1) },
                onFingerprint = onFingerprint,
            )
        } else {
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it.take(64) },
                enabled = !busy && waiting <= 0L,
                singleLine = true,
                label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(18.dp))
        Button(onClick = submit, enabled = ready, shape = RoundedCornerShape(16.dp), modifier = Modifier.widthIn(max = 280.dp).fillMaxWidth()) { Text(button) }
        if (onFingerprint != null && kind == CodeKind.PASSWORD) TextButton(onClick = onFingerprint) { Text("Use fingerprint") }
        if (onCancel != null) TextButton(onClick = onCancel) { Text("Cancel") }
    }
}

private fun waitText(millis: Long): String {
    val seconds = (millis + 999) / 1_000
    return if (seconds < 60) "$seconds s" else "${seconds / 60} min ${seconds % 60} s"
}

@Composable
private fun PinPad(enabled: Boolean, onDigit: (Char) -> Unit, onErase: () -> Unit, onFingerprint: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("123", "456", "789").forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) { row.forEach { Digit(it, enabled, onDigit) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            if (onFingerprint != null) {
                IconButton(onClick = onFingerprint, modifier = Modifier.size(68.dp)) { Icon(Icons.Rounded.Fingerprint, contentDescription = "Use fingerprint", modifier = Modifier.size(30.dp)) }
            } else {
                Spacer(Modifier.size(68.dp))
            }
            Digit('0', enabled, onDigit)
            IconButton(onClick = onErase, enabled = enabled, modifier = Modifier.size(68.dp)) { Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Erase") }
        }
    }
}

@Composable
private fun Digit(digit: Char, enabled: Boolean, onDigit: (Char) -> Unit) {
    Surface(
        onClick = { onDigit(digit) },
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(68.dp),
    ) { Box(contentAlignment = Alignment.Center) { Text("$digit", style = MaterialTheme.typography.headlineSmall) } }
}
