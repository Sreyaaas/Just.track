package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import javax.imageio.ImageIO

/**
 * receipts.json holds what ML Kit really read in 66 made-up receipts, mistakes included, with the pixels around
 * each number. Most have ₹ read as 7, 2, Z or {, or left out.
 */
class ReceiptReaderTest {
    private val today = LocalDate(2026, 12, 11).toEpochDays().toLong()

    private class Sample(val name: String, val amount: String, val who: String, val lines: List<SeenLine>, val picture: GrayPicture)

    private val samples: List<Sample> = run {
        val json = javaClass.getResource("/receipts.json")!!.readText()
        Json.parseToJsonElement(json).jsonArray.map { it.jsonObject }.map { r ->
            val crops = r.getValue("crops").jsonArray.map { c ->
                val (x, y, png) = c.jsonArray.map { it.jsonPrimitive }
                Triple(x.int, y.int, ImageIO.read(Base64.getDecoder().decode(png.content).inputStream()))
            }
            Sample(
                r.getValue("name").jsonPrimitive.content, r.getValue("amount").jsonPrimitive.content, r.getValue("who").jsonPrimitive.content,
                r.getValue("lines").jsonArray.map { l ->
                    val v = l.jsonArray.map { it.jsonPrimitive }
                    SeenLine(v[0].content, v[1].int, v[2].int, v[3].int, v[4].int, v[5].int)
                },
                object : GrayPicture {
                    override val width = 1080
                    override val height = 2200
                    override fun at(x: Int, y: Int): Int {
                        val (cx, cy, image) = crops.firstOrNull { (cx, cy, i) -> x - cx in 0 until i.width && y - cy in 0 until i.height } ?: return 255
                        val rgb = image.getRGB(x - cx, y - cy)
                        return ((rgb shr 16 and 255) * 299 + (rgb shr 8 and 255) * 587 + (rgb and 255) * 114) / 1000
                    }
                },
            )
        }
    }

    /** The reader itself never saw a number in these two, so there's nothing to fill in. */
    private val unseen = setOf("gpayx0", "gpayx5d")

    @Test
    fun readsTheRightAmount() {
        val wrong = samples.mapNotNull { s ->
            val got = ReceiptReader.read(s.lines, today, s.picture).amountMinor
            val want = ReceiptReader.minorOf(s.amount).takeIf { s.name !in unseen }
            if (got == want) null else "${s.name}: $got, not $want"
        }
        assertEquals(66, samples.size)
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun readsWhoAndWhen() {
        val wrong = samples.filter { !it.name.startsWith("order") }.mapNotNull { s ->
            val got = ReceiptReader.read(s.lines, today, s.picture)
            if (got.person.equals(s.who, ignoreCase = true) && got.epochDay == today && got.income == (s.name == "gpay_got") && !got.failed) null else "${s.name}: $got"
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun keepsTheNoteFromGPay() {
        val dinner = samples.first { it.name == "gpay1" }
        assertEquals("Dinner, Ravi Kumar", ReceiptReader.read(dinner.lines, today, dinner.picture).description)
        val plain = samples.first { it.name == "gpay2" }
        assertEquals("Anand Stores", ReceiptReader.read(plain.lines, today, plain.picture).description)
    }

    @Test
    fun takesTheTotalOfABillAndItsDay() {
        val bill = samples.first { it.name == "order0" }
        val got = ReceiptReader.read(bill.lines, today, bill.picture)
        assertEquals(49_600L, got.amountMinor)
        assertEquals(today - 1, got.epochDay)
    }

    @Test
    fun knowsAFailedPayment() {
        fun line(text: String, top: Int, height: Int = 40) = SeenLine(text, 100, top, 600, top + height)
        val lines = listOf(line("To Ravi Kumar", 300), line("₹450", 500, 120), line("Payment failed", 700))
        assertTrue(ReceiptReader.read(lines, today).failed)
        assertFalse(ReceiptReader.read(lines.dropLast(1) + line("If this failed, the money comes back", 700), today).failed)
    }

    @Test
    fun aPictureWithoutAPaymentGivesNothing() {
        val lines = listOf(SeenLine("Happy birthday", 100, 300, 600, 360), SeenLine("See you at 8", 100, 400, 600, 460))
        assertNull(ReceiptReader.read(lines, today).amountMinor)
        assertEquals(Receipt(), ReceiptReader.read(emptyList(), today))
    }

    @Test
    fun readsAMessage() {
        val sent = ReceiptReader.readText("Paid ₹1,250 to Anand Stores on 10 Dec 2026 via UPI", today)!!
        assertEquals(125_000L, sent.amountMinor)
        assertEquals("Anand Stores", sent.person)
        assertEquals(today - 1, sent.epochDay)
        val got = ReceiptReader.readText("You have received Rs. 500.50 from RAVI KUMAR in your account", today)!!
        assertTrue(got.income)
        assertEquals("Ravi Kumar" to 50_050L, got.person to got.amountMinor)
        assertNull(ReceiptReader.readText("Shoes for ₹2,999, paid delivery https://shop.example/1", today))
        assertNull(ReceiptReader.readText("Meet at 450 MG Road", today))
    }

    @Test
    fun readsDates() {
        fun day(y: Int, m: Int, d: Int) = LocalDate(y, m, d).toEpochDays().toLong()
        assertEquals(day(2026, 12, 9), ReceiptReader.dayIn("Dec 9, 2026 at 10:15 AM", today))
        assertEquals(day(2026, 12, 9), ReceiptReader.dayIn("09/12/2026", today))
        assertEquals(day(2026, 12, 9), ReceiptReader.dayIn("9 Dec, 10:15 AM", today))
        assertEquals(day(2025, 12, 28), ReceiptReader.dayIn("28 Dec, 10:15 AM", today))
        assertNull(ReceiptReader.dayIn("Valid till 31 Dec 2027", today))
        assertNull(ReceiptReader.dayIn("31 Feb 2026", today))
    }
}
