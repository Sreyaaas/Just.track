package com.justtrack.app.ui.trips

import com.justtrack.app.ui.components.ModalBottomSheet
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
import kotlinx.coroutines.launch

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
    /** What else goes along, chosen here while sending. [extraKey] changes with it, so what's sent is made again. */
    extraKey: Any? = null,
    extra: (@Composable () -> Unit)? = null,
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

    // Bluetooth, for phones without NFC: on whenever it's allowed and switched on, next to NFC.
    val bleSupported = remember(activity) { NearbyTap.isSupported(activity) }
    var blePermitted by remember { mutableStateOf(NearbyTap.hasPermissions(activity)) }
    var bleOn by remember { mutableStateOf(NearbyTap.isOn(activity)) }
    var needsLocation by remember { mutableStateOf(NearbyTap.needsLocationOn(activity)) }
    val bleUsable = bleSupported && blePermitted && bleOn
    // Switched on from the notification shade or Settings while this is open.
    LifecycleResumeEffect(Unit) {
        blePermitted = NearbyTap.hasPermissions(activity)
        bleOn = NearbyTap.isOn(activity)
        needsLocation = NearbyTap.needsLocationOn(activity)
        onPauseOrDispose { }
    }
    // Bluetooth going off and on ends what was running without a word, so start again when it's back.
    DisposableEffect(activity) {
        val watch = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: android.content.Context, intent: Intent) { bleOn = NearbyTap.isOn(activity) }
        }
        androidx.core.content.ContextCompat.registerReceiver(
            activity, watch, android.content.IntentFilter(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED),
            androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
        )
        onDispose { runCatching { activity.unregisterReceiver(watch) } }
    }
    val askBle = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) {
        blePermitted = NearbyTap.hasPermissions(activity)
        bleOn = NearbyTap.isOn(activity)
    }
    val turnOnBle = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) {
        bleOn = NearbyTap.isOn(activity)
    }
    var armed by remember { mutableStateOf<Pair<ByteArray, Boolean>?>(null) }
    var closeness by remember { mutableStateOf(0f) }
    var bleError by remember { mutableStateOf<String?>(null) }
    /** Sending: the code on the phone that's asking. Receiving: the code this phone is showing. */
    var bleCode by remember { mutableStateOf<String?>(null) }
    var bleSession by remember { mutableStateOf<NearbyTap.Session?>(null) }

    // The moment both phones play when they meet; what came through lands only once it has played.
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var momentAt by remember { mutableStateOf<Long?>(null) }
    var momentDone by remember { mutableStateOf(false) }
    var momentProgress by remember { mutableStateOf<Float?>(null) }
    var sentOnce by remember { mutableStateOf(false) }
    fun startMoment() {
        if (momentAt != null) return
        momentAt = System.currentTimeMillis()
        momentDone = false
        momentProgress = null
        TapFeel.meet(activity)
    }
    fun endMoment() { momentAt = null; momentDone = false; momentProgress = null }
    suspend fun letItPlay() {
        val started = momentAt ?: System.currentTimeMillis()
        delay((TAP_MOMENT_MILLIS - (System.currentTimeMillis() - started)).coerceAtLeast(0L))
    }

    val hostState by TripNfcHostService.hostState.collectAsStateWithLifecycle()
    val latestMode by rememberUpdatedState(mode)
    val latestOnReceived by rememberUpdatedState(onReceivedJson)
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    fun deliver(json: String?) {
        if (momentAt == null) startMoment()
        scope.launch {
            letItPlay()
            if (json == null) {
                endMoment()
                receiveState = ReceiveUiState.Error("The $thing came through incomplete. Try again.")
                return@launch
            }
            momentDone = true
            TapFeel.landed(activity)
            delay(750)
            if (latestOnReceived(json)) {
                latestOnDismiss()
            } else {
                endMoment()
                receiveState = ReceiveUiState.Error("That wasn't a valid just.track $thing.")
            }
        }
    }
    fun finishSend() {
        if (momentAt == null) return
        scope.launch {
            letItPlay()
            momentDone = true
            sentOnce = true
            TapFeel.landed(activity)
            delay(900)
            endMoment()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            sheetActive = false
            armGeneration++
            TripNfcHostService.disarm()
        }
    }

    LaunchedEffect(hostState) {
        when (val h = hostState) {
            is TripNfcHostService.HostState.Sending -> {
                startMoment()
                if (h.totalBytes > 0) momentProgress = h.sentBytes.toFloat() / h.totalBytes
            }
            TripNfcHostService.HostState.Sent -> finishSend()
            TripNfcHostService.HostState.Interrupted -> endMoment()
            else -> {}
        }
        // Your name is kept once a send actually starts, not while it's being typed.
        if (askName && hostState is TripNfcHostService.HostState.Sending && senderName.isNotBlank()) {
            com.justtrack.app.data.local.PaymentStore.setSelfName(activity, senderName.trim())
        }
    }

    LaunchedEffect(mode, nfcOn, canHost, senderName, tripName, bleUsable, extraKey) {
        val gen = ++armGeneration
        val nfcSends = nfcOn && canHost
        if (tripName == null || mode != TapSyncMode.SEND || !(nfcSends || bleUsable) || (askName && senderName.isBlank())) {
            armed = null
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
                armed = null
                TripNfcHostService.disarm()
            } else {
                tooLarge = false
                armed = bytes to gzipped
                if (nfcSends) TripNfcHostService.arm(bytes, gzipped)
            }
        }
    }

    // Bluetooth runs beside NFC: the sender shows up nearby, the receiver joins when the phones are held together.
    DisposableEffect(mode, armed, bleUsable) {
        bleError = null
        bleCode = null
        closeness = 0f
        var lastStep = 0
        val session = if (!bleUsable) null else when (mode) {
            TapSyncMode.SEND -> armed?.let { (bytes, gz) ->
                NearbyTap.send(activity, bytes, gz) { e ->
                    when (e) {
                        is NearbyTap.Event.Asking -> { bleError = null; bleCode = e.code; haptics.confirm() }
                        NearbyTap.Event.Gone -> { bleCode = null; bleError = "The other phone moved away before you answered." }
                        NearbyTap.Event.Joined -> {
                            bleCode = null
                            startMoment()
                            if (askName && senderName.isNotBlank()) com.justtrack.app.data.local.PaymentStore.setSelfName(activity, senderName.trim())
                        }
                        is NearbyTap.Event.Progress -> momentProgress = e.done.toFloat() / e.total.coerceAtLeast(1)
                        NearbyTap.Event.Sent -> finishSend()
                        is NearbyTap.Event.Failed -> { endMoment(); bleCode = null; bleError = e.message }
                        else -> {}
                    }
                }
            }
            TapSyncMode.RECEIVE -> NearbyTap.receive(activity) { e ->
                when (e) {
                    is NearbyTap.Event.Near -> {
                        closeness = e.closeness
                        val step = (e.closeness * 3).toInt()
                        if (step > lastStep) TapFeel.closer(activity, e.closeness)
                        lastStep = step
                    }
                    is NearbyTap.Event.Waiting -> { receiveState = ReceiveUiState.Waiting; bleCode = e.code; haptics.confirm() }
                    NearbyTap.Event.Joined -> { bleCode = null; startMoment() }
                    is NearbyTap.Event.Progress -> momentProgress = e.done.toFloat() / e.total.coerceAtLeast(1)
                    is NearbyTap.Event.Received -> deliver(TripNfcPayload.decode(e.bytes, e.gzipped))
                    is NearbyTap.Event.Failed -> { endMoment(); bleCode = null; closeness = 0f; receiveState = ReceiveUiState.Error(e.message) }
                    else -> {}
                }
            }
        }
        bleSession = session
        onDispose { session?.stop(); bleSession = null }
    }

    if (mode == TapSyncMode.SEND) bleCode?.let { code ->
        SendToThisPhone(tripName ?: "this $thing", code) { yes -> bleCode = null; bleSession?.answer(yes) }
    }

    momentAt?.let {
        TapMoment(
            title = tripName ?: "A $thing",
            sending = mode == TapSyncMode.SEND,
            progress = momentProgress,
            done = momentDone,
            thing = thing,
        )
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
                                            startMoment()
                                        }
                                    }
                                    val outcome = TripNfcReader.read(tag) { got, total ->
                                        activity.runOnUiThread {
                                            if (sheetActive && latestMode == TapSyncMode.RECEIVE) {
                                                receiveState = ReceiveUiState.Reading(got, total)
                                                if (total > 0) momentProgress = got.toFloat() / total
                                            }
                                        }
                                    }
                                    activity.runOnUiThread {
                                        if (!sheetActive || latestMode != TapSyncMode.RECEIVE) return@runOnUiThread
                                        if (outcome !is TripNfcReadOutcome.Success) endMoment()
                                        when (outcome) {
                                            is TripNfcReadOutcome.Success -> deliver(outcome.json)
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

            val nfcReady = nfc != null && nfcOn && (mode == TapSyncMode.RECEIVE || canHost)
            if (mode == TapSyncMode.RECEIVE && bleUsable) ApproachGlow(closeness)
            if (!nfcReady && !bleUsable) {
                TapStatusBox(
                    iconDone = false,
                    message = when {
                        nfc != null && !nfcOn -> "Turn on NFC, or Bluetooth below, to sync by bringing the phones together."
                        nfc != null && mode == TapSyncMode.SEND -> "This phone can receive by NFC, not send. Use Bluetooth below."
                        else -> "This phone has no NFC. Use Bluetooth below: bring the phones together and it goes across."
                    },
                    actionLabel = if (nfc != null && !nfcOn) "Turn on NFC" else null,
                    onAction = { openNfcSettings(activity) },
                )
            } else if (mode == TapSyncMode.SEND) {
                if (askName) OutlinedTextField(
                    value = senderName,
                    onValueChange = { senderName = it },
                    label = { Text("Your name in this trip") },
                    supportingText = { Text("As the others have you in their trip") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                val how = when {
                    nfcReady && bleUsable -> "Bring the tops of both phones together, or hold their backs together."
                    nfcReady -> "Hold the backs of both phones together."
                    else -> "Bring the tops of both phones together."
                }
                val message = when {
                    askName && senderName.isBlank() -> "Enter your name above to get ready."
                    buildFailed -> "Couldn't get this $thing ready. Close and try again, or send it as a file."
                    tooLarge -> if (onSendFile == null) "That's too much for one go. Send fewer at a time." else "This $thing is too big to send this way. Send it as a file instead."
                    bleError != null -> bleError!!
                    hostState == TripNfcHostService.HostState.Interrupted -> "Phone moved too soon. Hold them together a second longer."
                    sentOnce -> "Sent $tripName. Bring another phone or close."
                    preparing -> "Getting the $thing ready…"
                    else -> "Ready. Your friend opens Receive. $how"
                }
                extra?.invoke()
                TapStatusBox(iconDone = sentOnce, message = message)
            } else {
                val message = when (val st = receiveState) {
                    ReceiveUiState.Waiting -> when {
                        bleCode != null -> "Your code is $bleCode. They check it matches on their phone, then tap Send."
                        bleUsable && closeness > 0f -> if (closeness > 0.7f) "Almost… hold the tops together." else "Found their phone. Bring it closer."
                        nfcReady && bleUsable -> "Bring your phone's top to theirs, or hold the backs together, while they have Tap to sync open."
                        nfcReady -> "Hold your phone's back to your friend's phone while they have Tap to sync open."
                        else -> "Bring your phone's top to theirs while they have Tap to sync open."
                    }
                    is ReceiveUiState.Reading -> "Receiving $thing…"
                    is ReceiveUiState.Error -> st.message
                }
                TapStatusBox(iconDone = false, message = message)
            }

            if (bleUsable && needsLocation && mode == TapSyncMode.RECEIVE) TapStatusBox(
                iconDone = false,
                message = "This Android version finds nearby phones only while Location is on. It isn't used for anything else.",
                actionLabel = "Turn on",
                onAction = { runCatching { activity.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) } },
            )
            if (bleSupported && !bleUsable) {
                TapStatusBox(
                    iconDone = false,
                    message = if (!blePermitted) "Phone without NFC? Bluetooth works too. Allow nearby devices; it's only used while this is open." else "Phone without NFC? Turn on Bluetooth to use it.",
                    actionLabel = if (!blePermitted) "Allow" else "Turn on",
                    onAction = {
                        if (!blePermitted) askBle.launch(NearbyTap.permissions())
                        else runCatching { turnOnBle.launch(Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                    },
                )
            }

            // Side actions stack on the left; Close always sits on its own full-width line, so long labels never push it about.
            Column(modifier = Modifier.fillMaxWidth()) {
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
                // Show mode: the whole tap, played on this phone alone, to show a friend without a second phone.
                if (com.justtrack.app.DemoMode.isOn(activity) && momentAt == null) {
                    TextButton(onClick = {
                        scope.launch {
                            if (mode == TapSyncMode.RECEIVE) {
                                for (i in 1..12) { closeness = i / 12f; if (i % 4 == 0) TapFeel.closer(activity, closeness); delay(110) }
                            }
                            startMoment()
                            for (i in 1..10) { momentProgress = i / 10f; delay(110) }
                            letItPlay()
                            momentDone = true
                            TapFeel.landed(activity)
                            delay(1100)
                            endMoment()
                            closeness = 0f
                        }
                    }) { Text("Play the tap") }
                }
                androidx.compose.material3.OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) { Text("Close") }
            }
        }
    }
}

/** Asked on the sending phone before anything goes: the code has to be the one on the friend's phone. */
@Composable
internal fun SendToThisPhone(what: String, code: String, onAnswer: (Boolean) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { onAnswer(false) },
        title = { Text("Send $what?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Send only if your friend's phone shows this code.")
                Text(code, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
            }
        },
        confirmButton = { androidx.compose.material3.Button(onClick = { onAnswer(true) }) { Text("Send") } },
        dismissButton = { TextButton(onClick = { onAnswer(false) }) { Text("Don't send") } },
    )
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
