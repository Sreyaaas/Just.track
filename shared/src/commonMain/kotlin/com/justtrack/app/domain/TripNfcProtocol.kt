package com.justtrack.app.domain

/**
 * Chunked ISO 7816-4 APDU protocol for sending a trip snapshot between two phones over NFC
 * (Android Host Card Emulation on the sender, IsoDep reader mode on the receiver).
 *
 * Every APDU stays well under 240 bytes so short-APDU hardware works without extended framing.
 */
object TripNfcProtocol {
    const val AID_HEX = "F04A54524B54524950"

    val AID = byteArrayOf(
        0xF0.toByte(), 0x4A, 0x54, 0x52, 0x4B, 0x54, 0x52, 0x49, 0x50,
    )

    const val VERSION: Int = 1
    const val FLAG_GZIP: Int = 0x01
    /** 240 bytes plus the status word stays inside a short APDU response (256). */
    const val DEFAULT_CHUNK_SIZE: Int = 240
    const val MAX_PAYLOAD_BYTES: Int = 512 * 1024

    /**
     * The most the sender offers by tap: about 256 exchanges, a few seconds of holding the phones
     * together. Bigger trips go by Send update instead.
     */
    const val TAP_LIMIT_BYTES: Int = 60 * 1024

    private const val CLA_ISO: Byte = 0x00
    private const val INS_SELECT: Byte = 0xA4.toByte()
    private const val CLA_PROP: Byte = 0x80.toByte()
    private const val INS_GET_CHUNK: Byte = 0xB0.toByte()
    private const val INS_ACK: Byte = 0xD0.toByte()

    val SW_OK = byteArrayOf(0x90.toByte(), 0x00)
    val SW_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
    val SW_WRONG_PARAMS = byteArrayOf(0x6A, 0x86.toByte())
    val SW_UNKNOWN_INS = byteArrayOf(0x6D, 0x00)

    private const val HEADER_LEN = 12

    fun buildSelectAidApdu(): ByteArray = byteArrayOf(
        CLA_ISO, INS_SELECT, 0x04, 0x00, AID.size.toByte(),
    ) + AID + byteArrayOf(0x00)

    fun buildGetChunkApdu(index: Int): ByteArray {
        require(index in 0..0xFFFF) { "Chunk index out of range: $index" }
        return byteArrayOf(
            CLA_PROP,
            INS_GET_CHUNK,
            ((index ushr 8) and 0xFF).toByte(),
            (index and 0xFF).toByte(),
            0x00,
        )
    }

    fun buildAckApdu(): ByteArray = byteArrayOf(CLA_PROP, INS_ACK, 0x00, 0x00, 0x00)

    fun isSelectAid(apdu: ByteArray): Boolean {
        val minLen = 5 + AID.size
        if (apdu.size != minLen && apdu.size != minLen + 1) return false
        if (apdu[0] != CLA_ISO || apdu[1] != INS_SELECT || apdu[2] != 0x04.toByte() || apdu[3] != 0x00.toByte()) {
            return false
        }
        val lc = apdu[4].toInt() and 0xFF
        if (lc != AID.size) return false
        for (i in AID.indices) {
            if (apdu[5 + i] != AID[i]) return false
        }
        return true
    }

    fun parseGetChunkIndex(apdu: ByteArray): Int? {
        if (apdu.size != 4 && apdu.size != 5) return null
        if (apdu[0] != CLA_PROP || apdu[1] != INS_GET_CHUNK) return null
        return ((apdu[2].toInt() and 0xFF) shl 8) or (apdu[3].toInt() and 0xFF)
    }

    fun isAck(apdu: ByteArray): Boolean =
        (apdu.size == 4 || apdu.size == 5) && apdu[0] == CLA_PROP && apdu[1] == INS_ACK

    fun isSuccess(response: ByteArray): Boolean =
        response.size >= 2 &&
            response[response.size - 2] == SW_OK[0] &&
            response[response.size - 1] == SW_OK[1]

    fun isNotFound(response: ByteArray): Boolean =
        response.size == 2 && response[0] == SW_NOT_FOUND[0] && response[1] == SW_NOT_FOUND[1]

    fun stripSw(response: ByteArray): ByteArray =
        if (response.size >= 2) response.copyOfRange(0, response.size - 2) else ByteArray(0)

    fun encodeHeader(
        gzipped: Boolean,
        totalLength: Int,
        crc32: Int,
        chunkSize: Int,
    ): ByteArray {
        val flags = if (gzipped) FLAG_GZIP else 0
        return byteArrayOf(
            VERSION.toByte(),
            flags.toByte(),
            ((totalLength ushr 24) and 0xFF).toByte(),
            ((totalLength ushr 16) and 0xFF).toByte(),
            ((totalLength ushr 8) and 0xFF).toByte(),
            (totalLength and 0xFF).toByte(),
            ((crc32 ushr 24) and 0xFF).toByte(),
            ((crc32 ushr 16) and 0xFF).toByte(),
            ((crc32 ushr 8) and 0xFF).toByte(),
            (crc32 and 0xFF).toByte(),
            ((chunkSize ushr 8) and 0xFF).toByte(),
            (chunkSize and 0xFF).toByte(),
        )
    }

    fun parseHeader(selectResponse: ByteArray): TripNfcHeader? {
        if (!isSuccess(selectResponse)) return null
        val data = stripSw(selectResponse)
        if (data.size != HEADER_LEN) return null
        val version = data[0].toInt() and 0xFF
        if (version != VERSION) return null
        val flags = data[1].toInt() and 0xFF
        val totalLength = readIntBE(data, 2)
        val crc = readIntBE(data, 6)
        val chunkSize = ((data[10].toInt() and 0xFF) shl 8) or (data[11].toInt() and 0xFF)
        if (totalLength !in 1..MAX_PAYLOAD_BYTES) return null
        if (chunkSize !in 32..240) return null
        return TripNfcHeader(
            version = version,
            gzipped = (flags and FLAG_GZIP) != 0,
            totalLength = totalLength,
            crc32 = crc,
            chunkSize = chunkSize,
        )
    }

    fun receive(
        transceive: (ByteArray) -> ByteArray,
        onProgress: (receivedBytes: Int, totalBytes: Int) -> Unit = { _, _ -> },
    ): TripNfcReceiveResult {
        val selectResp = transceive(buildSelectAidApdu())
        if (isNotFound(selectResp)) return TripNfcReceiveResult.NotReady
        val header = parseHeader(selectResp) ?: return TripNfcReceiveResult.NotTripPhone

        val chunkCount = (header.totalLength + header.chunkSize - 1) / header.chunkSize
        if (chunkCount > 0xFFFF) return TripNfcReceiveResult.Interrupted

        val out = ByteArray(header.totalLength)
        var offset = 0
        for (i in 0 until chunkCount) {
            val resp = transceive(buildGetChunkApdu(i))
            if (!isSuccess(resp)) return TripNfcReceiveResult.Interrupted
            val chunk = stripSw(resp)
            val expectedLen = minOf(header.chunkSize, header.totalLength - offset)
            if (chunk.size != expectedLen) return TripNfcReceiveResult.Interrupted
            chunk.copyInto(out, destinationOffset = offset)
            offset += chunk.size
            onProgress(offset, header.totalLength)
        }
        if (crc32(out) != header.crc32) return TripNfcReceiveResult.Interrupted

        // Let the sender know everything landed cleanly; don't fail if the phone moved right after the last chunk.
        runCatching { transceive(buildAckApdu()) }
        return TripNfcReceiveResult.Success(bytes = out, gzipped = header.gzipped)
    }

    fun crc32(bytes: ByteArray): Int {
        var crc = 0xFFFF_FFFFu
        for (b in bytes) {
            crc = crc xor (b.toUInt() and 0xFFu)
            repeat(8) {
                crc = if ((crc and 1u) != 0u) (crc shr 1) xor 0xEDB8_8320u else crc shr 1
            }
        }
        return (crc xor 0xFFFF_FFFFu).toInt()
    }

    private fun readIntBE(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
}

data class TripNfcHeader(
    val version: Int,
    val gzipped: Boolean,
    val totalLength: Int,
    val crc32: Int,
    val chunkSize: Int,
)

sealed interface TripNfcReceiveResult {
    class Success(val bytes: ByteArray, val gzipped: Boolean) : TripNfcReceiveResult
    data object NotReady : TripNfcReceiveResult
    data object NotTripPhone : TripNfcReceiveResult
    data object Interrupted : TripNfcReceiveResult
}

/** Serves a single prepared trip payload over ISO 7816-4 APDUs while the Send sheet is open. */
class TripNfcHostSession(
    private val payload: ByteArray,
    private val gzipped: Boolean,
    private val chunkSize: Int = TripNfcProtocol.DEFAULT_CHUNK_SIZE,
) {
    init {
        require(payload.size in 1..TripNfcProtocol.MAX_PAYLOAD_BYTES) {
            "Payload size ${payload.size} out of bounds"
        }
        require(chunkSize in 32..240) { "Chunk size $chunkSize out of bounds" }
    }

    private val crc = TripNfcProtocol.crc32(payload)
    val chunkCount: Int = (payload.size + chunkSize - 1) / chunkSize

    fun handleApdu(
        apdu: ByteArray,
        onStarted: (totalBytes: Int) -> Unit = {},
        onProgress: (sentBytes: Int, totalBytes: Int) -> Unit = { _, _ -> },
        onAck: () -> Unit = {},
    ): ByteArray {
        if (TripNfcProtocol.isSelectAid(apdu)) {
            onStarted(payload.size)
            val header = TripNfcProtocol.encodeHeader(
                gzipped = gzipped,
                totalLength = payload.size,
                crc32 = crc,
                chunkSize = chunkSize,
            )
            return header + TripNfcProtocol.SW_OK
        }
        val chunkIndex = TripNfcProtocol.parseGetChunkIndex(apdu)
        if (chunkIndex != null) {
            if (chunkIndex !in 0 until chunkCount) return TripNfcProtocol.SW_WRONG_PARAMS
            val start = chunkIndex * chunkSize
            val end = minOf(payload.size, start + chunkSize)
            onProgress(end, payload.size)
            return payload.copyOfRange(start, end) + TripNfcProtocol.SW_OK
        }
        if (TripNfcProtocol.isAck(apdu)) {
            onAck()
            return TripNfcProtocol.SW_OK
        }
        return TripNfcProtocol.SW_UNKNOWN_INS
    }
}
