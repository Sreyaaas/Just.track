package com.justtrack.app.ui

import com.justtrack.app.domain.SettingsSearch
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/** A search result scrolls to the words it was given, so each has to be written on some settings page, letter for letter. */
class SettingsTargetsTest {
    @Test
    fun `every search result has somewhere to land`() {
        val src = File("src/main/kotlin/com/justtrack/app").let { if (it.exists()) it else File("app/src/main/kotlin/com/justtrack/app") }
        val text = listOf("ui/settings", "lock", "notifications", "ui/metro").flatMap { File(src, it).walk().filter { f -> f.extension == "kt" && f.name != "SettingsLook.kt" } }.joinToString { it.readText() }
        val pages = listOf("CATEGORIES")
        assertEquals(emptyList<String>(), SettingsSearch.ENTRIES.filter { it.pageKey !in pages && "\"${it.target}\"" !in text }.map { it.title })
    }
}
