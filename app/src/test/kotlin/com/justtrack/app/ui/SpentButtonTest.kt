package com.justtrack.app.ui

import android.content.Context
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.MainActivity
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.getInstance
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The middle "Spent" button on Home, on narrow and wide phones, with normal and large text. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [26, 29, 33, 35])
class SpentButtonTest(private val qualifiers: String, private val fontScale: Float, private val entries: Int) {

    @get:Rule(order = 0)
    val fresh = FreshDatabase()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun opensTheListAndComesBack() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        RuntimeEnvironment.setQualifiers(qualifiers)
        RuntimeEnvironment.setFontScale(fontScale)
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Spent", substring = true).fetchSemanticsNodes().isNotEmpty() }
        val db = JustTrackDatabase.getInstance(context)
        // The starter account and categories are written in the background on first launch.
        compose.waitUntil(10_000) { runBlocking { db.accountDao().getAll().isNotEmpty() && db.categoryDao().getAll().size > 10 } }
        runBlocking {
            val account = db.accountDao().getAll().first()
            val categories = db.categoryDao().getAll()
            repeat(entries) { i ->
                val cat = categories[i % categories.size]
                db.transactionDao().insert(
                    TransactionEntity(
                        accountId = account.id,
                        categoryId = if (i % 7 == 6) null else cat.id,
                        type = if (cat.type.name == "INCOME") TransactionType.INCOME else TransactionType.EXPENSE,
                        amountMinor = 12_345L * (i + 1),
                        dateEpochDay = LocalDate.now().toEpochDay(),
                        description = "Entry $i",
                    ),
                )
            }
        }
        compose.waitForIdle()
        compose.onAllNodesWithText("records", substring = true)[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Chart View").assertExists()
        if (entries > 0) {
            compose.onNodeWithText("By Day").performClick()
            compose.waitForIdle()
        }
        compose.onNodeWithText("Chart View").performClick()
        compose.waitForIdle()
        compose.onNode(hasText("SPENT")).assertExists()

        // The chart's centre also says "Spent": it flips between spent and received.
        repeat(3) {
            compose.onNode(hasText("SPENT")).performClick()
            compose.mainClock.advanceTimeBy(120)
            compose.onNode(hasText("RECEIVED")).performClick()
            compose.waitForIdle()
        }

        // The button and the list follow the chart.
        compose.onNode(hasText("SPENT")).performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Received ", substring = true)[0].assertExists()
        compose.onNodeWithText("records", substring = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Both").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Spent").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Spent ", substring = true)[0].assertExists()
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} font {1} entries {2}")
        fun cases(): List<Array<Any>> = listOf("w320dp-h640dp-xhdpi", "w360dp-h800dp-xxhdpi", "w411dp-h891dp-xxhdpi")
            .flatMap { q -> listOf(1f, 1.3f, 2f).flatMap { f -> listOf(0, 40).map { arrayOf<Any>(q, f, it) } } }
    }
}
