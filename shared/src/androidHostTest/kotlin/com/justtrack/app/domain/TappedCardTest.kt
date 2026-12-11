package com.justtrack.app.domain

import com.justtrack.app.data.local.CardKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TappedCardTest {
    private fun hex(text: String) = text.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun part(tag: String, value: ByteArray) = hex(tag) + value.size.toByte() + value
    private fun label(text: String) = part("50", text.encodeToByteArray())
    private val fine = hex("9000")

    private fun card(vararg uses: Pair<String, String>): TappedCard? {
        val entries = uses.map { (id, label) -> part("61", part("4F", hex(id)) + label(label) + part("87", hex("01"))) }.reduce(ByteArray::plus)
        val answer = part("6F", part("84", "2PAY.SYS.DDF01".encodeToByteArray()) + part("A5", part("BF0C", entries))) + fine
        return TappedCard.of(TappedCard.usesIn(answer))
    }

    @Test
    fun `asks a card only what it is`() {
        assertEquals("00A404000E325041592E5359532E444446303100", TappedCard.askForUses.joinToString("") { "%02X".format(it) })
        assertEquals("00A4040007A000000524101000", TappedCard.askForLabel("A0000005241010").joinToString("") { "%02X".format(it) })
    }

    @Test
    fun `a prepaid RuPay card is a travel card`() {
        assertEquals(CardKind.METRO, card("A0000005241010" to "RuPay Prepaid")!!.kind)
        assertEquals("", card("A0000005241010" to "RuPay Prepaid")!!.name)
        assertEquals("Bharat Yatra", card("A0000005241010" to "RUPAY BHARAT YATRA")!!.name)
        assertEquals(CardKind.METRO, card("A0000005241010" to "RuPay NCMC")!!.kind)
    }

    @Test
    fun `bank cards are named by what they are`() {
        assertEquals("Visa credit card", card("A0000000031010" to "VISA CREDIT")!!.name)
        assertEquals("Mastercard debit card", card("A0000000041010" to "Debit Mastercard")!!.name)
        assertEquals("RuPay debit card", card("A0000005241010" to "RuPay Debit")!!.name)
        assertEquals("RuPay card", card("A0000005241010" to "RuPay")!!.name)
        assertEquals(CardKind.BANK, card("A0000000031010" to "VISA PREPAID")!!.kind)
        assertEquals("", Cards.wordsFor(CardKind.BANK, "Visa credit card"))
        assertEquals("hdfc", Cards.wordsFor(CardKind.BANK, "HDFC Visa credit card"))
    }

    @Test
    fun `a label can come from the card's own answer`() {
        val answer = part("6F", part("84", hex("A0000005241010")) + part("A5", label("RuPay") + part("9F12", "RuPay Prepaid".encodeToByteArray()))) + fine
        assertEquals("RuPay RuPay Prepaid", TappedCard.labelIn(answer))
    }

    @Test
    fun `anything else is left alone`() {
        assertNull(card("F0010203040506" to "Office"))
        assertEquals(emptyList<TappedCard.Use>(), TappedCard.usesIn(hex("6A82")))
        assertEquals(emptyList<TappedCard.Use>(), TappedCard.usesIn(hex("6F 7F 84 02 9000")))
        assertEquals(emptyList<TappedCard.Use>(), TappedCard.usesIn(hex("6F 83 FF FF FF 9000")))
        assertEquals(emptyList<TappedCard.Use>(), TappedCard.usesIn(ByteArray(0)))
    }
}
