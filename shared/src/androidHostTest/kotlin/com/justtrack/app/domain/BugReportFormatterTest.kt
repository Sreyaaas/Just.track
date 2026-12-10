package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder

class BugReportFormatterTest {

    private val crash = buildString {
        appendLine("=== Crash 2026-12-09T22:14:03 on thread main, just.track 1.2.0 (37)")
        appendLine("java.lang.NullPointerException: Attempt to read from field 'a.b' on a null object reference")
        repeat(40) { appendLine("\tat androidx.compose.ui.node.LayoutNode.frame$it(LayoutNode.kt:$it)") }
        appendLine("\tat com.justtrack.app.ui.home.HomeScreenKt.HomeScreen(HomeScreen.kt:210)")
        appendLine("Caused by: java.lang.NumberFormatException: For input string: \"Rent to Asha 11500\"")
        appendLine("\tat java.lang.Long.parseLong(Long.java:1)")
        appendLine("--- Before the crash ---")
        appendLine("12-09 22:13:58 I/App: Started")
        appendLine("12-09 22:13:59 I/Nav: Open Main")
        append("12-09 22:14:02 I/Do: Tapped Spent on the chart")
    }

    private val phone = BugReport(
        appVersion = "1.2.0 (37)",
        android = "13 (API 33)",
        device = "Xiaomi 2201117TI",
        setup = listOf("Screen 393 x 873 dp, text x1.0"),
    )

    private fun body(url: String) = URLDecoder.decode(url.substringAfter("&body="), "UTF-8")
    private fun title(url: String) = URLDecoder.decode(url.substringAfter("&title=").substringBefore("&body="), "UTF-8")

    @Test
    fun `a crash report fills itself in`() {
        val (url, _) = BugReportFormatter.issueLink(phone.copy(crash = crash, aboutCrash = true))
        assertEquals("Crash on Home: NullPointerException (1.2.0, Android 13)", title(url))
        val body = body(url)
        assertTrue(body.contains("just.track closed by itself on Home."))
        assertTrue(body.contains("1. Opened Home\n2. Tapped Spent on the chart"))
        assertTrue(body.contains("Xiaomi 2201117TI"))
        assertTrue(body.contains("NullPointerException: Attempt to read from field 'a.b'"))
        assertTrue(body.contains("HomeScreen.kt:210"))
    }

    @Test
    fun `a plain report names the screen before Settings`() {
        val log = listOf(
            "12-09 22:00:00 I/Nav: Open Main",
            "12-09 22:00:05 I/Nav: Open SettleUp",
            "12-09 22:00:09 I/Nav: Open Settings",
        )
        val (url, cut) = BugReportFormatter.issueLink(phone.copy(appLog = log))
        assertFalse(cut)
        assertEquals("Problem on Settle Up (1.2.0, Android 13)", title(url))
        assertTrue(body(url).contains("3. Opened Settings"))
    }

    @Test
    fun `nothing at all in the log still gives a report`() {
        val (url, cut) = BugReportFormatter.issueLink(phone)
        assertFalse(cut)
        assertEquals("Problem (1.2.0, Android 13)", title(url))
    }

    @Test
    fun `typed text and links are never sent`() {
        val (url, _) = BugReportFormatter.issueLink(
            phone.copy(
                crash = crash,
                aboutCrash = true,
                systemLog = listOf("W/Activity: No app for https://chatgpt.com/share/abc-123 found"),
            ),
        )
        val body = body(url)
        assertFalse(body.contains("Asha"))
        assertFalse(body.contains("chatgpt.com"))
    }

    @Test
    fun `a huge log still fits through the GitHub sign-in page`() {
        val log = (1..2_000).map { "12-09 22:00:00 W/Thing: line $it, something (odd) happened & was logged" }
        val (url, cut) = BugReportFormatter.issueLink(phone.copy(crash = crash, aboutCrash = true, appLog = log, systemLog = log))
        assertTrue(cut)
        assertTrue(BugReportFormatter.signInLength(url) <= BugReportFormatter.MAX_SIGN_IN_LENGTH)
        val body = body(url)
        assertTrue(body.contains("NullPointerException"))
        assertTrue(body.contains("HomeScreen.kt:210"))
        assertTrue(body.contains("line 2000,"))
        assertFalse(body.contains("line 1,"))
    }

    @Test
    fun `one enormous line can't break the link`() {
        val (url, cut) = BugReportFormatter.issueLink(phone.copy(appLog = listOf("12-09 22:00:00 I/Do: " + "अ".repeat(9_000))))
        assertTrue(cut)
        assertTrue(BugReportFormatter.signInLength(url) <= BugReportFormatter.MAX_SIGN_IN_LENGTH)
    }
}
