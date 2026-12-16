package com.justtrack.app.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripNfcProtocolTest {

    @Test
    fun `transfers multi-chunk payload with progress and ack`() {
        val payload = ByteArray(1000) { ((it * 31) xor 0x5A).toByte() }
        val session = TripNfcHostSession(payload = payload, gzipped = true, chunkSize = 180)
        var acked = false
        val sentProgress = mutableListOf<Pair<Int, Int>>()
        val receivedProgress = mutableListOf<Pair<Int, Int>>()

        val result = TripNfcProtocol.receive(
            transceive = { cmd ->
                session.handleApdu(
                    apdu = cmd,
                    onProgress = { sent, total -> sentProgress += sent to total },
                    onAck = { acked = true },
                )
            },
            onProgress = { got, total -> receivedProgress += got to total },
        )

        assertTrue(result is TripNfcReceiveResult.Success)
        val ok = result as TripNfcReceiveResult.Success
        assertTrue(ok.gzipped)
        assertArrayEquals(payload, ok.bytes)
        assertTrue(acked)
        assertEquals(6, sentProgress.size)
        assertEquals(1000 to 1000, sentProgress.last())
        assertEquals(1000 to 1000, receivedProgress.last())
    }

    @Test
    fun `select apdu without trailing Le is accepted`() {
        val payload = "hello trip".encodeToByteArray()
        val session = TripNfcHostSession(payload = payload, gzipped = false)
        val withoutLe = TripNfcProtocol.buildSelectAidApdu().dropLast(1).toByteArray()
        val resp = session.handleApdu(withoutLe)
        val header = TripNfcProtocol.parseHeader(resp)!!
        assertFalse(header.gzipped)
        assertEquals(payload.size, header.totalLength)
    }

    @Test
    fun `returns NotReady when host returns SW_NOT_FOUND`() {
        val result = TripNfcProtocol.receive(transceive = { TripNfcProtocol.SW_NOT_FOUND })
        assertEquals(TripNfcReceiveResult.NotReady, result)
    }

    @Test
    fun `returns NotTripPhone on unrelated card response`() {
        val result = TripNfcProtocol.receive(transceive = { byteArrayOf(0x6D, 0x00) })
        assertEquals(TripNfcReceiveResult.NotTripPhone, result)
    }

    @Test
    fun `rejects corrupted payload via crc32`() {
        val payload = ByteArray(300) { it.toByte() }
        val session = TripNfcHostSession(payload = payload, gzipped = false, chunkSize = 120)
        var calls = 0
        val result = TripNfcProtocol.receive(transceive = { cmd ->
            val resp = session.handleApdu(cmd)
            calls++
            if (calls == 2) resp.clone().also { it[0] = (it[0].toInt() xor 0xFF).toByte() } else resp
        })
        assertEquals(TripNfcReceiveResult.Interrupted, result)
    }

    @Test
    fun `succeeds even if phone moves away right before ACK`() {
        val payload = ByteArray(250) { it.toByte() }
        val session = TripNfcHostSession(payload = payload, gzipped = false, chunkSize = 180)
        val result = TripNfcProtocol.receive(transceive = { cmd ->
            if (TripNfcProtocol.isAck(cmd)) throw RuntimeException("Tag lost")
            session.handleApdu(cmd)
        })
        assertTrue(result is TripNfcReceiveResult.Success)
        assertArrayEquals(payload, (result as TripNfcReceiveResult.Success).bytes)
    }

    @Test
    fun `rejects out of range chunk index`() {
        val session = TripNfcHostSession(payload = ByteArray(50) { 1 }, gzipped = false)
        val resp = session.handleApdu(TripNfcProtocol.buildGetChunkApdu(1))
        assertArrayEquals(TripNfcProtocol.SW_WRONG_PARAMS, resp)
    }
}
