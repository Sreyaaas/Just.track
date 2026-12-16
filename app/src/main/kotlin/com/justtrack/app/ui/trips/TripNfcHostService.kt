package com.justtrack.app.ui.trips

import android.nfc.Tag
import android.nfc.cardemulation.HostApduService
import android.nfc.tech.IsoDep
import android.os.Bundle
import com.justtrack.app.domain.TripNfcHostSession
import com.justtrack.app.domain.TripNfcProtocol
import com.justtrack.app.domain.TripNfcReceiveResult
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Compresses a trip JSON string for NFC transfer and unpacks it on the receiving phone. */
object TripNfcPayload {
    private const val MAX_UNCOMPRESSED_BYTES = 5 * 1024 * 1024

    fun encode(json: String): Pair<ByteArray, Boolean> {
        val raw = json.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(raw) }
        val gzipped = out.toByteArray()
        return if (gzipped.size < raw.size && gzipped.size <= TripNfcProtocol.MAX_PAYLOAD_BYTES) {
            gzipped to true
        } else {
            raw to false
        }
    }

    fun decode(bytes: ByteArray, gzipped: Boolean, maxBytes: Int = MAX_UNCOMPRESSED_BYTES): String? {
        if (!gzipped) {
            return if (bytes.size > maxBytes) null else String(bytes, Charsets.UTF_8)
        }
        return runCatching {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { gzip ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                while (out.size() <= maxBytes) {
                    val read = gzip.read(buf, 0, minOf(buf.size, (maxBytes + 1) - out.size()))
                    if (read < 0) break
                    out.write(buf, 0, read)
                }
                if (out.size() > maxBytes) null else String(out.toByteArray(), Charsets.UTF_8)
            }
        }.getOrNull()
    }
}

/**
 * Serves a prepared trip snapshot via Host Card Emulation while the Tap-to-sync sender sheet
 * is open. Outside that sheet, all APDUs return SW_NOT_FOUND so nothing is exposed passively.
 */
class TripNfcHostService : HostApduService() {

    sealed interface HostState {
        data object Idle : HostState
        data object Waiting : HostState
        data class Sending(val sentBytes: Int, val totalBytes: Int) : HostState
        data object Sent : HostState
        data object Interrupted : HostState
    }

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        val active = session ?: return TripNfcProtocol.SW_NOT_FOUND
        val apdu = commandApdu ?: return TripNfcProtocol.SW_UNKNOWN_INS
        return active.handleApdu(
            apdu = apdu,
            onStarted = { total ->
                completedThisTap = false
                _hostState.value = HostState.Sending(0, total)
            },
            onProgress = { sent, total ->
                _hostState.value = HostState.Sending(sent, total)
            },
            onAck = {
                completedThisTap = true
                _hostState.value = HostState.Sent
            },
        )
    }

    override fun onDeactivated(reason: Int) {
        if (session != null && !completedThisTap && _hostState.value is HostState.Sending) {
            _hostState.value = HostState.Interrupted
        }
        completedThisTap = false
    }

    companion object {
        private val _hostState = MutableStateFlow<HostState>(HostState.Idle)
        val hostState: StateFlow<HostState> = _hostState.asStateFlow()

        @Volatile
        private var session: TripNfcHostSession? = null

        @Volatile
        private var completedThisTap = false

        fun arm(payload: ByteArray, gzipped: Boolean) {
            completedThisTap = false
            session = TripNfcHostSession(payload = payload, gzipped = gzipped)
            _hostState.value = HostState.Waiting
        }

        fun disarm() {
            session = null
            completedThisTap = false
            _hostState.value = HostState.Idle
        }
    }
}

sealed interface TripNfcReadOutcome {
    class Success(val json: String) : TripNfcReadOutcome
    data object NotReady : TripNfcReadOutcome
    data object NotTripPhone : TripNfcReadOutcome
    data object Interrupted : TripNfcReadOutcome
    data object Invalid : TripNfcReadOutcome
}

/** Reads a trip snapshot from a phone running [TripNfcHostService]. */
object TripNfcReader {
    fun read(
        tag: Tag,
        onProgress: (receivedBytes: Int, totalBytes: Int) -> Unit = { _, _ -> },
    ): TripNfcReadOutcome {
        val iso = IsoDep.get(tag) ?: return TripNfcReadOutcome.NotTripPhone
        return try {
            iso.use { chip ->
                chip.connect()
                chip.timeout = 2_000
                when (val result = TripNfcProtocol.receive({ chip.transceive(it) }, onProgress)) {
                    is TripNfcReceiveResult.Success -> {
                        val json = TripNfcPayload.decode(result.bytes, result.gzipped)
                        if (json != null) TripNfcReadOutcome.Success(json) else TripNfcReadOutcome.Invalid
                    }
                    TripNfcReceiveResult.NotReady -> TripNfcReadOutcome.NotReady
                    TripNfcReceiveResult.NotTripPhone -> TripNfcReadOutcome.NotTripPhone
                    TripNfcReceiveResult.Interrupted -> TripNfcReadOutcome.Interrupted
                }
            }
        } catch (_: IOException) {
            TripNfcReadOutcome.Interrupted
        } catch (_: SecurityException) {
            TripNfcReadOutcome.Interrupted
        } catch (_: IllegalStateException) {
            TripNfcReadOutcome.Interrupted
        }
    }
}
