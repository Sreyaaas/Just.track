package com.justtrack.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI
import java.net.URLEncoder
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The shared helpers must give exactly what the java.* code they replaced gave. */
class CommonTextTest {

    @Test
    fun `url encoding matches URLEncoder`() {
        listOf("Dinner at Priya's", "a+b=c&d", "₹1,200.50 café", "100% sure?", "~tilde*star_under-dash.dot", "", "line\nbreak")
            .forEach { assertEquals(it, URLEncoder.encode(it, "UTF-8"), UrlEncoding.formEncode(it)) }
    }

    @Test
    fun `plain decimal text matches BigDecimal`() {
        listOf(0L, 5L, -5L, 120050L, 1200L, -123456789L).forEach {
            assertEquals(BigDecimal.valueOf(it, 2).toPlainString(), ExactDecimal(it, 2).plain())
        }
    }

    @Test
    fun `rate rounding matches BigDecimal`() {
        val rates = listOf(85.0, 1.0 / 85.0, 92.0 / 108.0, 23.15, 0.56 / 63.5, 2.5, 1.005, 0.125, 108.0 / 0.56)
        rates.forEach { rate ->
            val expected = BigDecimal.valueOf(rate).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
            assertEquals("rate $rate", expected, CurrencyConverter.formatRate(rate))
            listOf(1L, 99L, 12345L, 999999L).forEach { minor ->
                val converted = BigDecimal.valueOf(minor).multiply(BigDecimal.valueOf(rate))
                    .setScale(0, RoundingMode.HALF_UP).toLong().coerceAtLeast(1L)
                assertEquals("$minor x $rate", converted, CurrencyConverter.convertMinor(minor, rate))
            }
        }
    }

    @Test
    fun `fixed decimals match String format`() {
        listOf(1.25, 1.05, 1.15, 12.0, 0.04999, 99.95, 1234.5678, 0.0).forEach { v ->
            assertEquals("$v", String.format(Locale.US, "%.1f", v), ExactDecimal.formatFixed(v, 1))
            assertEquals("$v", String.format(Locale.US, "%.0f", v), ExactDecimal.formatFixed(v, 0))
        }
    }

    @Test
    fun `decimal parsing`() {
        assertEquals(ExactDecimal(120050, 2), ExactDecimal.parse("1,200.50"))
        assertEquals(ExactDecimal(-3, 0), ExactDecimal.parse("-3"))
        assertEquals(ExactDecimal(5, 1), ExactDecimal.parse(".5"))
        assertNull(ExactDecimal.parse("."))
        assertNull(ExactDecimal.parse("1.2.3"))
        assertNull(ExactDecimal.parse("abc"))
    }

    @Test
    fun `host and path match URI`() {
        listOf(
            "https://www.amazon.in/Some-Product-Name/dp/B0ABC?ref=x",
            "https://dl.flipkart.com/s/abc",
            "http://user@shop.example.com:8080/a/b-c#frag",
            "https://myntra.com",
        ).forEach { url ->
            val uri = URI(url)
            assertEquals(url, uri.host, WebLink.host(url))
            assertEquals(url, uri.path, WebLink.path(url))
        }
    }

    @Test
    fun `date text matches English java formatting`() {
        val dates = listOf(LocalDate(2026, 1, 5), LocalDate(2026, 12, 31), LocalDate(2027, 2, 28), LocalDate(2026, 6, 14))
        val us = Locale.US
        dates.forEach { d ->
            val j = d.toJavaLocalDate()
            assertEquals(j.format(DateTimeFormatter.ofPattern("d MMM", us)), DateText.dayMonth(d))
            assertEquals(j.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", us)), DateText.fullDay(d))
            assertEquals(j.format(DateTimeFormatter.ofPattern("EEE d MMM", us)), DateText.weekdayDayMonth(d))
            assertEquals(j.format(DateTimeFormatter.ofPattern("MMMM yyyy", us)), DateText.monthYear(yearMonthOf(d)))
            assertEquals(j.format(DateTimeFormatter.ofPattern("dd-MM-yyyy", us)), DateText.ddMMyyyy(d))
        }
    }

    @Test
    fun `calculator handles decimals and rejects overflow`() {
        assertEquals(3333L, CalculatorEngine.evaluateMinor("100/3"))
        assertEquals(200L, CalculatorEngine.evaluateMinor("2/3*3"))
        assertEquals(101L, CalculatorEngine.evaluateMinor("1.005"))
        assertEquals(30L, CalculatorEngine.evaluateMinor("0.1+0.2"))
        assertNull(CalculatorEngine.evaluateMinor("99999999999999999*99999999999999999"))
    }

    @Test
    fun `money format western grouping`() {
        assertEquals("$1,234,567.80", MoneyFormat.format(123456780L, "USD"))
        assertEquals("₹1.5L", MoneyFormat.formatCompact(15000000L, "INR"))
        assertEquals("₹12.3k", MoneyFormat.formatCompact(1234500L, "INR"))
    }
}
