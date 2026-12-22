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
    fun findsWhatPeopleActuallyType() {
        listOf(
            "how do i make it dark" to "Light or dark",
            "change the color" to "Colour theme",
            "fingr print" to "App lock",
            "lcok" to "App lock",
            "liquid" to "Budget liquid",
            "tilt" to "Budget liquid",
            "reorder menu" to "Side menu order",
            "demo" to "Show mode",
            "show mode" to "Show mode",
            "swiggy" to "Apps on expenses",
            "automatic backup" to "Weekly auto-backup",
            "bakcup" to "Backup & restore",
            "move to a new phone" to "Backup & restore",
            "monefy" to "Move from another app",
            "notfications" to "Daily reminder",
            "irctc" to "Ticket reminders",
            "gpay" to "Payment requests",
            "salary" to "Cost in hours of work",
            "too slow" to "Animations",
            "hide amounts" to "Hide amounts on widgets",
            "percent" to "Show percentages",
            "it crashed" to "Report a bug",
            "turn off" to "Hide what you don't use",
        ).forEach { (typed, wanted) ->
            val got = SettingsSearch.search(typed).map { it.entry.title }
            assertTrue("$typed: $wanted not in the first 3 of $got", wanted in got.take(3))
        }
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
