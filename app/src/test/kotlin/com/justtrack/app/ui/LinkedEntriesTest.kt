package com.justtrack.app.ui

import com.justtrack.app.Experiments
import org.junit.Assume.assumeTrue
import android.app.Application
import android.os.Looper
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.MainActivity
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.addCard
import com.justtrack.app.data.cardBalance
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.data.local.TransactionType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Expenses that come off a card, and income that belongs to a job, entered the way a person would. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h866dp-xxhdpi")
class LinkedEntriesTest {
    @get:Rule(order = 0)
    val fresh = FreshDatabase()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val repository by lazy { TrackerRepository(app) }
    private val db get() = repository.db

    private fun settle() {
        repeat(4) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.waitForIdle()
        }
    }

    private fun waitFor(text: String) = compose.waitUntil(30_000) {
        shadowOf(Looper.getMainLooper()).idle()
        compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    /** Saving finishes on the main thread, so that has to be let run while waiting. */
    private fun untilSaved(done: () -> Boolean) = compose.waitUntil(30_000) {
        shadowOf(Looper.getMainLooper()).idle()
        done()
    }

    private fun tapIcon(label: String) {
        compose.waitUntil(20_000) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodes(hasContentDescription(label)).onFirst().performClick()
        settle()
    }

    private fun type(note: String, amount: String) {
        waitFor("New Expense")
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput(note)
        amount.forEach { compose.onAllNodes(hasText(it.toString()) and hasClickAction()).onLast().performClick() }
        settle()
    }

    private fun saveWith(category: String) {
        val chosen = compose.onAllNodes(hasText("ADD", substring = true) and hasText(category.uppercase(), substring = true))
        if (chosen.fetchSemanticsNodes().isNotEmpty()) {
            chosen.onFirst().performClick()
        } else {
            compose.onAllNodes(hasText("CHOOSE CATEGORY")).onFirst().performClick()
            settle()
            compose.onAllNodes(hasText(category)).onLast().performClick()
            settle()
            // Picking one doesn't save by itself. On a slow machine the suggestion isn't in yet, so this is the way there.
            compose.onAllNodes(hasText("ADD", substring = true) and hasText(category.uppercase(), substring = true)).onFirst().performClick()
        }
        settle()
    }

    @Test
    fun `a metro ride is a normal expense and comes off the card`() {
        val card = runBlocking {
            repository.ensureSeeded()
            repository.addCard(CardEntity(name = "Metro card", kind = CardKind.METRO, words = "metro", lowMinor = 10_000), 50_000)
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            tapIcon("Add Expense")
            type("Metro", "45")
            // A note that says metro ticks the metro card already; tick it if not.
            if (compose.onAllNodes(hasText("₹455 left", substring = true)).fetchSemanticsNodes().isEmpty()) {
                compose.onAllNodes(hasText("Metro card", substring = true) and androidx.compose.ui.test.isToggleable()).onFirst().performClick()
                settle()
            }
            waitFor("₹455 left")
            saveWith("Transport")
            untilSaved { runBlocking { repository.cardBalance(card) } == 45_500L }
            runBlocking {
                val ride = db.transactionDao().getAll().single()
                assertEquals(4_500L, ride.amountMinor)
                assertEquals(TransactionType.EXPENSE, ride.type)
                assertEquals(card, ride.cardId)
            }

            compose.waitUntil(30_000) {
                shadowOf(Looper.getMainLooper()).idle()
                compose.onAllNodes(hasText("New Expense")).fetchSemanticsNodes().isEmpty()
            }

            // Anything else never mentions the card.
            tapIcon("Add Expense")
            type("Lunch", "80")
            assertEquals(0, compose.onAllNodes(hasText("Deduct from", substring = true)).fetchSemanticsNodes().size)
            saveWith("Food")
            untilSaved { runBlocking { db.transactionDao().getAll().size } == 2 }
            runBlocking {
                assertNull(db.transactionDao().getAll().first { it.description == "Lunch" }.cardId)
                assertEquals(45_500L, repository.cardBalance(card))
            }
        }
    }

    @Test
    fun `being paid for a job is logged as income for it`() {
        assumeTrue("Side income is on the personal build only", Experiments.PERSONAL)
        val job = runBlocking {
            repository.ensureSeeded()
            db.sideJobDao().upsert(SideJobEntity(client = "Asha", work = "Logo", amountMinor = 500_000))
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            tapIcon("Open menu")
            compose.onAllNodes(hasText("Side income")).onLast().performScrollTo().performClick()
            settle()
            waitFor("Got paid")
            settle()
            compose.onAllNodes(hasText("Got paid")).onFirst().performClick()
            settle()
            waitFor("CHOOSE CATEGORY")
            compose.onAllNodes(hasText("CHOOSE CATEGORY")).onFirst().performClick()
            waitFor("Salary")
            compose.onAllNodes(hasText("Salary")).onLast().performClick()
            settle()
            // Picking the category arms the button; the entry is kept on its tap.
            waitFor("ADD • SALARY")
            compose.onAllNodes(hasText("ADD • SALARY")).onLast().performClick()
            settle()
            untilSaved { runBlocking { db.transactionDao().getAll().singleOrNull()?.jobId != null } }
            runBlocking {
                val paid = db.transactionDao().getAll().single()
                assertEquals(TransactionType.INCOME, paid.type)
                assertEquals(500_000L, paid.amountMinor)
                assertEquals("Logo, Asha", paid.description)
                assertEquals(job, paid.jobId)
            }
        }
    }
}
