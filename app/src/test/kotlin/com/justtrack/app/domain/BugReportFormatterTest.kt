package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder

class BugReportFormatterTest {

    private fun decodedBody(url: String): String {
        val raw = url.substringAfter("&body=")
        return URLDecoder.decode(raw, "UTF-8")
    }

    @Test
    fun titleUsesFirstLine() {
        assertEquals("Bug: Widget shows old total", BugReportFormatter.title("  \nWidget shows old total\nmore"))
        assertEquals("Bug report", BugReportFormatter.title("   "))
        assertTrue(BugReportFormatter.title("x".repeat(200)).length <= 75)
    }

    @Test
    fun shortReportIsNotCut() {
        val (url, cut) = BugReportFormatter.fittedIssueUrl("Crash on save", "App: 1.0\n--- Log ---\nline")
        assertFalse(cut)
        assertTrue(url.startsWith(BugReportFormatter.REPO_ISSUES_URL))
        val body = decodedBody(url)
        assertTrue(body.contains("Crash on save"))
        assertTrue(body.contains("--- Log ---"))
    }

    @Test
    fun longLogKeepsHeaderAndLatestLines() {
        val head = "App: 1.2.3\nAndroid: 14"
        val log = (1..2_000).joinToString("\n") { "line $it something happened here" }
        val (url, cut) = BugReportFormatter.fittedIssueUrl("Crash", "$head\n--- Recent log ---\n$log")
        assertTrue(cut)
        assertTrue(url.length <= BugReportFormatter.MAX_URL_LENGTH)
        val body = decodedBody(url)
        assertTrue(body.contains("App: 1.2.3"))
        assertTrue(body.contains("line 2000 "))
        assertFalse(body.contains("line 1 something"))
    }

    @Test
    fun hugeDescriptionStillFits() {
        val (url, cut) = BugReportFormatter.fittedIssueUrl("word ".repeat(5_000), null)
        assertTrue(cut)
        assertTrue(url.length <= BugReportFormatter.MAX_URL_LENGTH)
    }

    @Test
    fun spacesAreEncodedAsPercent20() {
        assertEquals("a%20b%26c", BugReportFormatter.encode("a b&c"))
    }
}
