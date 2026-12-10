package com.justtrack.app.notifications

import android.app.Application
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.NudgeStore
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.domain.SettleUp
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class NoticesTest {
    @get:Rule
    val fresh = FreshDatabase()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val repository get() = TrackerRepository(context)
    private val db get() = JustTrackDatabase.getInstance(context)
    private val today = LocalDate.now().toEpochDay()
    private val shown get() = shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)

    @Before
    fun allow() = runBlocking {
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        repository.ensureSeeded()
    }

    private fun only(): Notification = shown.allNotifications.single()
    private val Notification.title get() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()
    private val Notification.text get() = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
    private val Notification.labels get() = actions.orEmpty().map { it.title.toString() }

    private fun Notification.press(label: String, reply: String? = null) = runBlocking {
        val action = actions.first { it.title == label }
        NoticeActions.run(context, shadowOf(action.actionIntent).savedIntent.data!!, reply)
    }

    private suspend fun balance(name: String) =
        SettleUp.people(repository.observeAllTransactions(null).first()).firstOrNull { it.personName == name }?.netOwedToYouMinor ?: 0L

    private suspend fun entries() = db.transactionDao().getAll()

    @Test
    fun `getting paid settles the friend, and undo brings it back`() = runBlocking {
        repository.addFriendEntry("Swedha K+M", 124_000, "INR", theyOweMe = true, note = "Dinner", dateEpochDay = today)
        SettleUpReminders.show(context, "Swedha K+M")
        assertEquals("Swedha K+M owes you ₹1,240", only().title)
        assertEquals("Dinner ₹1,240", only().text)
        assertEquals(listOf("Ask on WhatsApp", "Got paid", "Tomorrow"), only().labels)
        assertEquals("Settle up reminder", only().publicVersion.title)
        assertTrue(only().actions[1].isAuthenticationRequired)

        only().press("Got paid")
        assertEquals("Got ₹1,240 from Swedha K+M", only().title)
        assertEquals(0L, balance("Swedha K+M"))
        only().press("Undo")
        assertEquals(124_000L, balance("Swedha K+M"))
        assertEquals(0, shown.size())
    }

    @Test
    fun `a balance that changed since is shown again instead of settled`() = runBlocking {
        repository.addFriendEntry("Arjun", 60_000, "INR", theyOweMe = true, note = "Cab", dateEpochDay = today)
        SettleUpReminders.show(context, "Arjun")
        val old = only()
        repository.addFriendEntry("Arjun", 10_000, "INR", theyOweMe = true, note = "Tea", dateEpochDay = today)
        old.press("Got paid")
        assertEquals(70_000L, balance("Arjun"))
        assertEquals("Arjun owes you ₹700", only().title)
    }

    @Test
    fun `paying a friend back evens things out, and can be undone`() = runBlocking {
        repository.addFriendEntry("Arjun", 60_000, "INR", theyOweMe = false, note = "Petrol", dateEpochDay = today)
        SettleUpReminders.show(context, "Arjun")
        assertEquals("You owe Arjun ₹600", only().title)
        assertEquals(listOf("Pay", "Paid", "Tomorrow"), only().labels)
        only().press("Paid")
        assertEquals(0L, balance("Arjun"))
        only().press("Undo")
        assertEquals(-60_000L, balance("Arjun"))
    }

    @Test
    fun `nothing is shown once you're even, and tomorrow sets it again`() = runBlocking {
        SettleUpReminders.show(context, "Nobody")
        assertEquals(0, shown.size())
        repository.addFriendEntry("Arjun", 60_000, "INR", theyOweMe = true, note = "", dateEpochDay = today)
        SettleUpReminders.show(context, "Arjun")
        only().press("Tomorrow")
        assertEquals(0, shown.size())
        assertTrue(SettleUpReminders.timeFor(context, "Arjun")!! > System.currentTimeMillis() + 23 * 3_600_000L)
    }

    @Test
    fun `each bill gets its own, and paid logs it once`() = runBlocking {
        val dao = db.recurringBillDao()
        val netflix = dao.upsert(RecurringBillEntity(name = "Netflix", amountMinor = 64_900, nextDueEpochDay = today + 1))
        dao.upsert(RecurringBillEntity(name = "Rent", amountMinor = 1_200_000, nextDueEpochDay = today))
        dao.upsert(RecurringBillEntity(name = "Later", amountMinor = 100, nextDueEpochDay = today + 20))
        BillNotices.showDue(context)
        assertEquals(setOf("Netflix ₹649 is due tomorrow", "Rent ₹12,000 is due today"), shown.allNotifications.map { it.title }.toSet())

        val notice = shown.allNotifications.first { "Netflix" in it.title }
        notice.press("Paid")
        notice.press("Paid")
        assertEquals(1, entries().count { it.description == "Netflix" })
        assertTrue(dao.findById(netflix)!!.nextDueEpochDay > today + 1)
    }

    @Test
    fun `undoing a paid bill puts everything back`() = runBlocking {
        val dao = db.recurringBillDao()
        val id = dao.upsert(RecurringBillEntity(name = "Netflix", amountMinor = 64_900, nextDueEpochDay = today + 1))
        BillNotices.showDue(context)
        only().press("Paid")
        assertEquals("Paid Netflix", only().title)
        only().press("Undo")
        assertEquals(0, entries().size)
        assertEquals(today + 1, dao.findById(id)!!.nextDueEpochDay)
    }

    @Test
    fun `typing into the daily reminder logs it`() = runBlocking {
        ReminderScheduler.showNotification(context)
        assertEquals("Nothing logged today", only().title)
        assertEquals(listOf("Type it", "Nothing today"), only().labels)
        only().press("Type it", reply = "dunno")
        assertEquals("Couldn't read that", only().title)
        assertEquals(0, entries().size)

        only().press("Type it", reply = "auto 60, dinner 240")
        assertEquals("Logged 2 spends", only().title)
        assertEquals("auto ₹60 · dinner ₹240", only().text)
        assertEquals(setOf(6_000L, 24_000L), entries().map { it.amountMinor }.toSet())
        assertTrue(entries().all { it.type == TransactionType.EXPENSE && it.dateEpochDay == today })
        only().press("Undo")
        assertEquals(0, entries().size)
    }

    @Test
    fun `nothing today keeps it quiet for the rest of the day`() = runBlocking {
        ReminderScheduler.showNotification(context, onlyIfWanted = true)
        only().press("Nothing today")
        assertTrue(NudgeStore.nothingSpentOn(context, LocalDate.now()))
        ReminderScheduler.showNotification(context, onlyIfWanted = true)
        assertEquals(0, shown.size())
        assertFalse(NudgeStore.nothingSpentOn(context, LocalDate.now().plusDays(1)))
    }

    @Test
    fun `quiet days offer what you usually buy`() = runBlocking {
        val dayMillis = 86_400_000L
        (4L..7L).forEach { ago ->
            val id = repository.saveTransaction(
                accountId = db.accountDao().getAll().first().id, categoryId = null, type = TransactionType.EXPENSE,
                amountMinor = 2_000, dateEpochDay = today - ago, description = "Chai",
            )
            db.transactionDao().update(db.transactionDao().findById(id)!!.copy(createdAtMillis = System.currentTimeMillis() - ago * dayMillis))
        }
        DailyChecks.run(context)
        val notice = shown.allNotifications.first { it.title.startsWith("Nothing logged since") }
        assertEquals(listOf("Chai ₹20", "Nothing spent"), notice.labels)
        notice.press("Chai ₹20")
        assertEquals(5, entries().size)
        assertEquals("Logged Chai ₹20", only().title)
        only().press("Undo")
        assertEquals(4, entries().size)
    }

    @Test
    fun `a chat can be put off`() = runBlocking {
        val dao = db.savedChatDao()
        val id = dao.upsert(SavedChatEntity(title = "Tax slabs", url = "https://chatgpt.com/share/1", remindAtMillis = 1_000))
        ChatReminders.fire(context, Intent().putExtra("extra_chat_id", id))
        assertEquals(listOf("Open in ChatGPT", "Tonight", "Tomorrow"), only().labels)
        assertNull(only().text)
        only().press("Tomorrow")
        assertEquals(0, shown.size())
        assertTrue(dao.findById(id)!!.remindAtMillis!! > System.currentTimeMillis())
        assertNull(dao.findById(id)!!.remindedAtMillis)
    }

    @Test
    fun `a locked phone changes nothing`() = runBlocking {
        shadowOf(context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).setIsDeviceLocked(true)
        NoticeActionReceiver().onReceive(context, Intent().setData(Uri.parse("justtrack-do://nothing")))
        Thread.sleep(300)
        assertFalse(NudgeStore.nothingSpentOn(context, LocalDate.now()))
    }
}
