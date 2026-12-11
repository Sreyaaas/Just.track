package com.justtrack.app.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.fragment.app.FragmentActivity
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.domain.CardSecrets
import com.justtrack.app.lock.CardSafe
import com.justtrack.app.ui.cards.SecretsPanel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35])
class CardSecretsTest {
    @get:Rule(order = 0)
    val register = object : org.junit.rules.ExternalResource() {
        override fun before() {
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
            org.robolectric.Shadows.shadowOf(app.packageManager).addActivityIfNotPresent(android.content.ComponentName(app, FragmentActivity::class.java))
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<FragmentActivity>()

    /** Stands in for the phone's secure hardware. [allowed] is whether the fingerprint matched. */
    private class FakeBox(var locked: Boolean = true, var allowed: Boolean = true) : CardSafe.Box {
        override fun canLock(context: Context) = locked
        private fun flip(data: ByteArray) = data.map { (it.toInt() xor 0x55).toByte() }.toByteArray()
        override fun lock(data: ByteArray) = flip(data)
        override fun unlock(activity: FragmentActivity, data: ByteArray, onError: (String) -> Unit, onDone: (ByteArray) -> Unit) =
            if (allowed) onDone(flip(data)) else onError("")
    }

    private val real = CardSafe.phoneBox
    private val box = FakeBox()
    private val card = CardEntity(id = 1, name = "Axis", kind = CardKind.CREDIT, createdAtMillis = 5)
    private val secrets = CardSecrets("4111111111111111", "08/29", "123")

    @Before fun fake() { CardSafe.phoneBox = box }
    @After fun restore() { CardSafe.phoneBox = real }

    @Test
    fun `stays hidden until the owner unlocks it, then hides again`() {
        CardSafe(compose.activity).put(card, secrets)
        compose.mainClock.autoAdvance = false
        compose.setContent { MaterialTheme { SecretsPanel(card) } }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        box.allowed = false
        compose.onNodeWithContentDescription("Show card details").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        compose.onNodeWithText("4111 1111 1111 1111").assertDoesNotExist()
        compose.onNodeWithText("123").assertDoesNotExist()
        box.allowed = true
        compose.onNodeWithContentDescription("Show card details").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        compose.onNodeWithText("4111 1111 1111 1111").assertExists()
        compose.onNodeWithText("123").assertExists()
        compose.mainClock.advanceTimeBy(31_000)
        compose.waitForIdle()
        compose.onNodeWithText("4111 1111 1111 1111").assertDoesNotExist()
        compose.onNodeWithText("•••• •••• •••• 1111").assertExists()
    }

    @Test
    fun `only the last four are kept in the open, and only on a phone with a lock`() {
        val safe = CardSafe(compose.activity)
        safe.put(card, secrets)
        val saved = compose.activity.getSharedPreferences(CardSafe.PREFS, Context.MODE_PRIVATE).all.toString()
        assertEquals("1111", safe.lastFour(card))
        assertFalse("4111111" in saved || "08/29" in saved)
        assertNull("another card with the same number in the database", safe.lastFour(card.copy(createdAtMillis = 6)))
        safe.remove(card)
        assertNull(safe.lastFour(card))
        box.locked = false
        assertFalse(safe.put(card, secrets))
        assertNull(safe.lastFour(card))
    }
}
