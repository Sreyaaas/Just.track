package com.justtrack.app.ui

import com.justtrack.app.Experiments
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.MainActivity
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.notifications.ChatReminders
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class SavedChatsTest {
    @get:Rule(order = 0)
    val fresh = FreshDatabase()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val dao get() = JustTrackDatabase.getInstance(context).savedChatDao()

    @Before
    fun noChatsYet() {
        runBlocking { dao.deleteAll() }
        // New installs start with these off; these tests are about them.
        com.justtrack.app.data.local.AppPreferences(context).apply {
            setFeatureShown(com.justtrack.app.data.local.Feature.CHATS, true)
            setFeatureShown(com.justtrack.app.data.local.Feature.WISHLIST, true)
        }
    }

    private fun share(text: String, subject: String? = null, from: String? = null) = ActivityScenario.launch<MainActivity>(
        Intent(context, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .apply { from?.let { putExtra(Intent.EXTRA_REFERRER, android.net.Uri.parse("android-app://$it")) } },
    )

    private fun waitFor(text: String) = compose.waitUntil(10_000) {
        shadowOf(Looper.getMainLooper()).idle()
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `a link nobody knows is still a chat when Gemini shares it`() {
        share("https://brand-new.example/abc", "Plan my week", from = "com.google.android.apps.bard").use {
            waitFor("Plan my week")
            compose.onNodeWithText("Save").performScrollTo().performClick()
            compose.waitUntil(10_000) {
                shadowOf(Looper.getMainLooper()).idle()
                runBlocking { dao.getAll().size == 1 }
            }
        }
        assertEquals("https://brand-new.example/abc", runBlocking { dao.getAll().single().url })
    }

    @Test
    fun `an answer shared as text never lands in the wishlist`() {
        share("Heat pumps move heat instead of making it.", from = "com.google.android.apps.bard").use {
            waitFor("There's no link in that. Share the whole chat from the AI app instead")
        }
    }

    @Test
    fun `Saved chats comes before Wishlist in the share sheet`() {
        com.justtrack.app.ShareTargets.publish(context)
        val targets = androidx.core.content.pm.ShortcutManagerCompat.getDynamicShortcuts(context).sortedBy { it.rank }
        // Places, Lists and Watchlist are beta, off until turned on, so every build starts with these.
        val expected = listOf("Saved chats", "Wishlist", "Gift card", "New expense")
        assertEquals(expected, targets.map { it.shortLabel.toString() })
    }

    @Test
    fun `a shared chat is saved in one tap and opens again`() {
        share("https://claude.ai/share/8f1c", "Spiti in five days").use {
            waitFor("Opens in Claude")
            compose.onNodeWithText("Note (optional)").performTextInput("Day 3 needs a rest stop")
            compose.onNodeWithText("Tomorrow morning").performScrollTo().performClick()
            compose.onNodeWithText("Save").performScrollTo().performClick()
            waitFor("today") // The row shows the app and when it was saved apart now.

            val saved = runBlocking { dao.getAll() }.single()
            assertEquals("Spiti in five days", saved.title)
            assertEquals("https://claude.ai/share/8f1c", saved.url)
            assertNotNull(saved.remindAtMillis)
            while (shadowOf(context).nextStartedActivity != null) Unit
            compose.onNodeWithText("Spiti in five days").performClick()
            val opened = shadowOf(context).nextStartedActivity
            assertEquals("https://claude.ai/share/8f1c", opened.dataString)
            assertEquals("com.anthropic.claude", opened.`package`)
        }
    }

    @Test
    fun `sharing the same chat again offers to edit it`() {
        runBlocking { dao.upsert(SavedChatEntity(title = "Old title", url = "https://chatgpt.com/share/1")) }
        share("https://chatgpt.com/share/1?utm_source=x").use {
            waitFor("Edit chat")
            compose.onNode(hasText("Old title") and hasSetTextAction()).assertExists()
        }
    }

    @Test
    fun `a product link still goes to the wishlist`() {
        share("Headphones https://www.amazon.in/dp/B0").use { waitFor("Add to wishlist") }
    }

    @Test
    fun `the alarm follows the reminder`() {
        val alarms = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
        val at = System.currentTimeMillis() + 3_600_000L
        val chat = SavedChatEntity(id = 7, title = "A", url = "https://claude.ai/share/1", remindAtMillis = at)
        fun armed(time: Long) = alarms.scheduledAlarms.count { it.triggerAtMs == time }
        ChatReminders.sync(context, chat)
        assertEquals(1, armed(at))
        ChatReminders.sync(context, chat.copy(remindAtMillis = at + 1_000))
        assertEquals(0, armed(at))
        assertEquals(1, armed(at + 1_000))
        ChatReminders.sync(context, chat.copy(remindAtMillis = null))
        assertEquals(0, armed(at + 1_000))
    }

    @Test
    fun `a reminder shows once and stays marked until the chat is opened`() = runBlocking {
        val id = dao.upsert(SavedChatEntity(title = "Tax slabs", url = "https://gemini.google.com/share/1", remindAtMillis = 1_000))
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val alarm = Intent().putExtra("extra_chat_id", id)
        ChatReminders.fire(context, alarm)
        ChatReminders.fire(context, alarm)
        assertEquals(1, shadowOf(manager).allNotifications.size)
        assertNotNull(dao.findById(id)!!.remindedAtMillis)
        assertEquals(0, dao.waitingForReminder().size)

        dao.markOpened(id, 2_000)
        assertNull(dao.findById(id)!!.remindAtMillis)
        assertNull(dao.findById(id)!!.remindedAtMillis)
    }
}
