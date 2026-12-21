package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {

    private fun top(query: String) = SettingsSearch.search(query).firstOrNull()?.entry?.title

    @Test
    fun findsBySynonym() {
        assertEquals("Light or dark", top("night mode"))
        assertEquals("App lock", top("fingerprint"))
        assertEquals("App lock", top("privacy password"))
        assertEquals("Import & export CSV", top("excel"))
        assertEquals("Currency", top("rupee"))
        assertEquals("Vibration feedback", top("vibrate"))
        assertEquals("Check for updates", top("upgrade"))
        assertEquals("App icon", top("logo"))
        assertEquals("App icon", top("app icon"))
        assertEquals("App icon", top("chart icon"))
        assertEquals("App icon", top("paper"))
        assertEquals("App icon", top("launcher icon"))
        assertEquals("Helpful hints", top("tips"))
        assertEquals("Lock auto-backups", top("encrypted backup"))
        assertEquals("Hide what you don't use", top("watchlist"))
    }

    @Test
    fun toleratesPrefixAndTypos() {
        assertEquals("Currency", top("curr"))
        assertEquals("Currency", top("currncy"))
        assertEquals("Keypad layout", top("calculator"))
        assertEquals("Weeks start on", top("week starts sunday"))
    }

    @Test
    fun emptyOrNonsenseReturnsNothing() {
        assertTrue(SettingsSearch.search("").isEmpty())
        assertTrue(SettingsSearch.search("   ").isEmpty())
        assertTrue(SettingsSearch.search("zzqxv").isEmpty())
    }

    @Test
    fun everyEntryFindsItself() {
        SettingsSearch.ENTRIES.forEach { entry ->
            val titles = SettingsSearch.search(entry.title, limit = 5).map { it.entry.title }
            assertTrue("${entry.title} not in $titles", entry.title in titles)
        }
    }

    @Test
    fun oneEdit() {
        assertTrue(SettingsSearch.withinOneEdit("budgt", "budget"))
        assertTrue(SettingsSearch.withinOneEdit("thme", "theme"))
        assertTrue(!SettingsSearch.withinOneEdit("thm", "theme"))
    }
}
