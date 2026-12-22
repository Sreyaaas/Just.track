package com.justtrack.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.getInstance
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class NoteWordsTest {
    @get:Rule
    val fresh = FreshDatabase()

    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    private fun categoryOf(note: String): String? = runBlocking {
        TrackerRepository(app).ensureSeeded()
        // Without the built-in guesser, which answers first: this is about the keywords.
        val repository = TrackerRepository(
            JustTrackDatabase.getInstance(app),
            object : RecurringIouStorage {
                override fun load() = emptyList<com.justtrack.app.domain.RecurringIou>()

                override fun save(rules: List<com.justtrack.app.domain.RecurringIou>) = Unit
            },
        )
        repository.suggestCategoryIdForNote(TransactionType.EXPENSE, note)?.let { id -> JustTrackDatabase.getInstance(app).categoryDao().getAll().first { it.id == id }.name }
    }

    @Test
    fun `a keyword inside another word doesn't count`() {
        assertNotEquals("Food", categoryOf("steam wallet"))
        assertNotEquals("Health", categoryOf("media kit"))
        assertNotEquals("Transport", categoryOf("busy bee"))
    }

    @Test
    fun `whole words and plurals still do`() {
        assertEquals("Food", categoryOf("evening tea"))
        assertEquals("Groceries", categoryOf("6 eggs"))
        assertEquals("Health", categoryOf("medicines"))
        assertEquals("Education", categoryOf("printouts"))
        assertEquals("Books", categoryOf("two books"))
    }
}
