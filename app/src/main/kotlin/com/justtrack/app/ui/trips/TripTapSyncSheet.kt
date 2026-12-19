package com.justtrack.app.ui.trips

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.nfc.cardemulation.CardEmulation
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.justtrack.app.domain.TripNfcProtocol
import com.justtrack.app.ui.theme.rememberJustTrackHaptics
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay

enum class TapSyncMode { SEND, RECEIVE }

private sealed interface ReceiveUiState {
    data object Waiting : ReceiveUiState
    data class Reading(val receivedBytes: Int, val totalBytes: Int) : ReceiveUiState
    data class Error(val message: String) : ReceiveUiState
}

/**
 * Bottom sheet for sending or receiving a trip snapshot by holding two NFC phones back-to-back.
 * When [tripName] is null (opened from the Trips list), it starts in Receive mode only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripTapSyncSheet(
    tripName: String?,
    initialSenderName: String,
    onBuildShare: (tripName: String, senderName: String, onReady: (String, String) -> Unit) -> Unit,
    onReceivedJson: (String) -> Boolean,
    onDismiss: () -> Unit,
    /** The same trip as a file (WhatsApp, Nearby Share...), for when either phone can't tap. */
    onSendFile: ((senderName: String) -> Unit)? = null,
    /** What's being sent, in the words shown: a trip, or a ticket. */
    thing: String = "trip",
    /** A trip is sent from your side, so it asks your name; a ticket needs none. */
    askName: Boolean = true,
) {
    val activity = LocalActivity.current ?: return
    val latestOnSendFile by rememberUpdatedState(onSendFile)
    val nfc = remember(activity) { runCatching { NfcAdapter.getDefaultAdapter(activity) }.getOrNull() }
    val canHost = remember(activity) {
        runCatching { activity.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION) }.getOrDefault(false)
    }
    val haptics = rememberJustTrackHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var mode by remember(tripName) {
        mutableStateOf(if (tripName != null) TapSyncMode.SEND else TapSyncMode.RECEIVE)
    }
    var nfcOn by remember(nfc) { mutableStateOf(nfc?.isOn() == true) }
    var senderName by remember(tripName, initialSenderName) { mutableStateOf(initialSenderName) }
    var preparing by remember { mutableStateOf(false) }
    var tooLarge by remember { mutableStateOf(false) }
    var buildFailed by remember { mutableStateOf(false) }
    var receiveState by remember { mutableStateOf<ReceiveUiState>(ReceiveUiState.Waiting) }

    // Monotonic guard so a slow async buildTripShare or late NFC read never fires after mode switch/dismiss.
    var sheetActive by remember { mutableStateOf(true) }
    var armGeneration by remember { mutableIntStateOf(0) }
    val readingInFlight = remember { AtomicBoolean(false) }

    val hostState by TripNfcHostService.hostState.collectAsStateWithLifecycle()
    val latestMode by rememberUpdatedState(mode)
    val latestOnReceived by rememberUpdatedState(onReceivedJson)
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    DisposableEffect(Unit) {
        onDispose {
            sheetActive = false
            armGeneration++
            TripNfcHostService.disarm()
        }
    }

    LaunchedEffect(hostState) {
        if (hostState == TripNfcHostService.HostState.Sent) {
            haptics.confirm()
        }
        // Your name is kept once a send actually starts, not while it's being typed.
        if (askName && hostState is TripNfcHostService.HostState.Sending && senderName.isNotBlank()) {
            com.justtrack.app.data.local.PaymentStore.setSelfName(activity, senderName.trim())
        }
    }

    LaunchedEffect(mode, nfcOn, canHost, senderName, tripName) {
        val gen = ++armGeneration
        if (tripName == null || mode != TapSyncMode.SEND || !nfcOn || !canHost || (askName && senderName.isBlank())) {
            preparing = false
            tooLarge = false
            buildFailed = false
            TripNfcHostService.disarm()
            return@LaunchedEffect
        }
        preparing = true
        tooLarge = false
        buildFailed = false
        TripNfcHostService.disarm()
        if (askName && senderName != initialSenderName) delay(450)
        onBuildShare(tripName, senderName.trim()) { _, json ->
            if (!sheetActive || gen != armGeneration || latestMode != TapSyncMode.SEND) return@onBuildShare
            preparing = false
            if (json.isBlank()) {
                buildFailed = true
                TripNfcHostService.disarm()
                return@onBuildShare
            }
            val (bytes, gzipped) = TripNfcPayload.encode(json)
            if (bytes.size > TripNfcProtocol.TAP_LIMIT_BYTES) {
                tooLarge = true
                TripNfcHostService.disarm()
            } else {
                tooLarge = false
                TripNfcHostService.arm(bytes, gzipped)
            }
        }
    }

    if (nfc != null) {
        LifecycleResumeEffect(nfc, mode, nfcOn, canHost) {
            nfcOn = nfc.isOn()
            if (nfcOn) {
                if (mode == TapSyncMode.RECEIVE) {
                    receiveState = ReceiveUiState.Waiting
                    runCatching {
                        nfc.enableReaderMode(
                            activity,
                            { tag ->
                                if (!readingInFlight.compareAndSet(false, true)) return@enableReaderMode
                                try {
                                    activity.runOnUiThread {
                                        if (sheetActive && latestMode == TapSyncMode.RECEIVE) {
                                            receiveState = ReceiveUiState.Reading(0, 0)
                                        }
                                    }
                                    val outcome = TripNfcReader.read(tag) { got, total ->
                                        activity.runOnUiThread {
                                            if (sheetActive && latestMode == TapSyncMode.RECEIVE) {
                                                receiveState = ReceiveUiState.Reading(got, total)
                                            }
                                        }
                                    }
                                    activity.runOnUiThread {
                                        if (!sheetActive || latestMode != TapSyncMode.RECEIVE) return@runOnUiThread
                                        when (outcome) {
                                            is TripNfcReadOutcome.Success -> {
                                                haptics.confirm()
                                                if (latestOnReceived(outcome.json)) {
                                                    latestOnDismiss()
                                                } else {
                                                    receiveState = ReceiveUiState.Error("That tap wasn't a valid just.track $thing.")
                                                }
                                            }
                                            TripNfcReadOutcome.NotReady ->
                                                receiveState = ReceiveUiState.Error("Ask your friend to open Tap to sync on their $thing first.")
                                            TripNfcReadOutcome.NotTripPhone ->
                                                receiveState = ReceiveUiState.Error("Couldn't read a $thing from that tap. Hold the backs of both phones together.")
                                            TripNfcReadOutcome.Interrupted ->
                                                receiveState = ReceiveUiState.Error("Hold the phones together a little longer until it finishes.")
                                            TripNfcReadOutcome.Invalid ->
                                                receiveState = ReceiveUiState.Error("The $thing came through incomplete. Tap again.")
                                        }
                                    }
                                } finally {
                                    readingInFlight.set(false)
                                }
                            },
                            NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,
                            null,
                        )
                    }.onFailure { nfcOn = false }
                } else if (canHost) {
                    runCatching {
                        CardEmulation.getInstance(nfc)?.setPreferredService(
                            activity,
                            ComponentName(activity, TripNfcHostService::class.java),
                        )
                    }
                    // Android 15+: while sending, only be read, don't look for tags too. Two phones both
                    // polling can miss each other; older phones skip this and still work.
                    if (android.os.Build.VERSION.SDK_INT >= 35) {
                        runCatching {
                            nfc.setDiscoveryTechnology(activity, NfcAdapter.FLAG_READER_DISABLE, NfcAdapter.FLAG_LISTEN_KEEP)
                        }
                    }
                }
            }
            onPauseOrDispose {
                if (!activity.isDestroyed) {
                    runCatching { nfc.disableReaderMode(activity) }
                    if (canHost) {
                        runCatching { CardEmulation.getInstance(nfc)?.unsetPreferredService(activity) }
                        if (android.os.Build.VERSION.SDK_INT >= 35) runCatching { nfc.resetDiscoveryTechnology(activity) }
                    }
                }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                text = if (tripName != null) "Tap to sync" else "Receive $thing by tap",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            if (tripName != null) {
                Text(
                    text = tripName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == TapSyncMode.SEND,
                        onClick = { mode = TapSyncMode.SEND },
                        label = { Text("Send") },
                    )
                    FilterChip(
                        selected = mode == TapSyncMode.RECEIVE,
                        onClick = { mode = TapSyncMode.RECEIVE },
                        label = { Text("Receive") },
                    )
                }
            }

            if (nfc == null) {
                TapStatusBox(
                    iconDone = false,
                    message = if (tripName != null) "This phone doesn't have NFC. Send the $thing as a file instead." else "This phone doesn't have NFC. Ask them to send the $thing as a file, and open it here.",
                )
            } else if (!nfcOn) {
                TapStatusBox(
                    iconDone = false,
                    message = "Turn on NFC to sync by tapping",
                    actionLabel = "Turn on",
                    onAction = { openNfcSettings(activity) },
                )
            } else if (mode == TapSyncMode.SEND) {
                if (!canHost) {
                    TapStatusBox(
                        iconDone = false,
                        message = "This phone can receive by tap, not send. Send the $thing as a file instead.",
                    )
                } else {
                    if (askName) OutlinedTextField(
                        value = senderName,
                        onValueChange = { senderName = it },
                        label = { Text("Your name in this trip") },
                        supportingText = { Text("As the others have you in their trip") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val progress = (hostState as? TripNfcHostService.HostState.Sending)?.let {
                        if (it.totalBytes > 0) it.sentBytes.toFloat() / it.totalBytes else null
                    }
                    val message = when {
                        askName && senderName.isBlank() -> "Enter your name above to get ready."
                        buildFailed -> "Couldn't get this $thing ready. Close and try again, or use Send update."
                        tooLarge -> "This $thing is too big to send by tap. Use Send update instead."
                        hostState is TripNfcHostService.HostState.Sending -> {
                            val s = hostState as TripNfcHostService.HostState.Sending
                            val pct = if (s.totalBytes > 0) (s.sentBytes * 100 / s.totalBytes) else 0
                            "Sending... $pct%"
                        }
                        hostState == TripNfcHostService.HostState.Sent -> "Sent $tripName. Tap another phone or close."
                        hostState == TripNfcHostService.HostState.Interrupted -> "Phone moved too soon. Hold them together a second longer."
                        preparing && hostState == TripNfcHostService.HostState.Idle -> "Preparing $thing..."
                        else -> "Ready. Hold the backs of both phones together while your friend opens Receive by tap."
                    }
                    TapStatusBox(
                        iconDone = hostState == TripNfcHostService.HostState.Sent,
                        message = message,
                        progress = progress,
                    )
                }
            } else {
                val progress = (receiveState as? ReceiveUiState.Reading)?.let {
                    if (it.totalBytes > 0) it.receivedBytes.toFloat() / it.totalBytes else 0f
                }
                val message = when (val st = receiveState) {
                    ReceiveUiState.Waiting -> "Hold your phone's back to your friend's phone while they have Tap to sync open."
                    is ReceiveUiState.Reading -> {
                        val pct = if (st.totalBytes > 0) (st.receivedBytes * 100 / st.totalBytes) else 0
                        if (st.totalBytes > 0) "Receiving... $pct%" else "Connected. Receiving $thing..."
                    }
                    is ReceiveUiState.Error -> st.message
                }
                TapStatusBox(
                    iconDone = false,
                    message = message,
                    progress = progress,
                )
            }

            if (mode == TapSyncMode.RECEIVE && nfc != null) {
                Text(
                    "No NFC on their phone? Ask them to send the $thing as a file, and open it here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Works the same with or without NFC on either phone: the file opens straight into the trip.
                val sendFile = latestOnSendFile
                if (tripName != null && mode == TapSyncMode.SEND && sendFile != null) {
                    TextButton(
                        onClick = {
                            sendFile(senderName.trim())
                            onDismiss()
                        },
                    ) { Text(if (nfc == null || !nfcOn || !canHost) "Send as a file" else "No NFC? Send as a file") }
                }
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    }
}

@Composable
private fun TapStatusBox(
    iconDone: Boolean,
    message: String,
    progress: Float? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = if (iconDone) Icons.Rounded.CheckCircle else Icons.Rounded.Contactless,
                    contentDescription = null,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (actionLabel != null && onAction != null) {
                    TextButton(onClick = onAction) { Text(actionLabel) }
                }
            }
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                )
            }
        }
    }
}

private fun NfcAdapter.isOn(): Boolean = runCatching { isEnabled }.getOrDefault(false)

private fun openNfcSettings(activity: Activity) {
    runCatching { activity.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
        .onFailure { runCatching { activity.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) } }
}
