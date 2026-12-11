package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The numbers here are the ones card networks publish for testing. */
class CardNumberTest {
    private val id = "A0000000031010"
    private val fine = bytes("9000")
    private fun bytes(text: String) = text.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun part(tag: String, value: ByteArray) = bytes(tag) + value.size.toByte() + value
    private fun text(bytes: ByteArray) = bytes.joinToString("") { "%02X".format(it) }

    @Test
    fun `reads the records a card points to`() {
        val asked = mutableListOf<String>()
        val found = CardNumberReader.read(id) { ask ->
            asked += text(ask)
            when {
                // It wants a country and an amount first.
                asked.last().startsWith("00A4") -> part("6F", part("A5", part("9F38", bytes("9F1A02 9F0206")))) + fine
                asked.last().startsWith("80A8") -> part("77", part("82", bytes("1980")) + part("94", bytes("08010100 10010200"))) + fine
                asked.last() == "00B2010C00" -> part("70", part("5F20", "A NAME".encodeToByteArray())) + fine
                asked.last() == "00B2011400" -> part("70", part("5A", bytes("4111111111111111")) + part("5F24", bytes("290831"))) + fine
                else -> bytes("6A82")
            }
        }!!
        assertEquals("4111111111111111", found.number)
        assertEquals("08/29", found.expiry)
        assertEquals("the country is India and the amount is zero", "80A800000A83080356000000000000" + "00", asked[1])
        assertFalse("stops once it has what it needs", asked.any { it.startsWith("00B202") })
    }

    @Test
    fun `reads the copy of the magnetic stripe`() {
        val found = CardNumberReader.read(id) { ask ->
            if (ask[1] == 0xA4.toByte()) part("6F", part("84", bytes(id))) + fine
            else part("77", part("57", bytes("378282246310005D3012201000000F"))) + fine
        }!!
        assertEquals("3782 822463 10005", found.grouped)
        assertEquals("12/30", found.expiry)
    }

    @Test
    fun `asks again as another machine, with today's date, then looks in the usual places`() {
        val asked = mutableListOf<String>()
        val found = CardNumberReader.read(id, kotlinx.datetime.LocalDate(2026, 12, 11)) { ask ->
            asked += text(ask)
            when {
                asked.last().startsWith("00A4") -> part("6F", part("A5", part("9F38", bytes("9F6604 9A03")))) + fine
                asked.last() == "00B2010C00" -> part("70", part("5A", bytes("4111111111111111")) + part("5F24", bytes("290831"))) + fine
                else -> bytes("6985")
            }
        }!!
        assertEquals("08/29", found.expiry)
        assertEquals(listOf("80A800000983073680400026121100", "80A80000098307B6A0C00026121100"), asked.filter { it.startsWith("80A8") })
    }

    @Test
    fun `a metro card can have any printed number`() {
        assertTrue(CardSecrets.isPrintedNumber("10023456"))
        assertFalse(CardSecrets.isPrintedNumber("123"))
    }

    @Test
    fun `gives up quietly when the card says no`() {
        assertNull(CardNumberReader.read(id) { bytes("6985") })
        assertNull(CardNumberReader.read(id) { if (it[1] == 0xA4.toByte()) part("6F", bytes("")) + fine else bytes("80 02 1980 9000") })
    }

    @Test
    fun `knows a mistyped number and the ways to write a date`() {
        assertTrue(CardSecrets.isNumber("4111111111111111"))
        assertFalse(CardSecrets.isNumber("4111111111111112"))
        assertFalse(CardSecrets.isNumber("0000000000000000"))
        assertEquals(listOf("08/29", "08/29", "08/29", null, null), listOf("0829", "8/29", "08/2029", "13/29", "8").map(CardSecrets::expiryOf))
    }

    @Test
    fun `never prints itself`() {
        assertFalse("4111" in TappedCard(com.justtrack.app.data.local.CardKind.BANK, "", "", CardSecrets("4111111111111111", "08/29", "123")).toString())
    }
}
