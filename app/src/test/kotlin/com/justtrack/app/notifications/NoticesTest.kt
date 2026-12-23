package com.justtrack.app.notifications

import com.justtrack.app.Experiments
import org.junit.Assume.assumeTrue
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
import com.justtrack.app.data.local.RefundEntity
import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.setCardBalance
import com.justtrack.app.data.topUpCard
import com.justtrack.app.data.addCard
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.CouponKind
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CardEntity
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
        com.justtrack.app.data.local.AppPreferences(context).setFeatureShown(com.justtrack.app.data.local.Feature.CHATS, true)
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
    fun `a trial warns before it charges, and cancelling stops it`() = runBlocking {
        val dao = db.recurringBillDao()
        val id = dao.upsert(RecurringBillEntity(name = "Prime", amountMinor = 29_900, nextDueEpochDay = today + 1, isTrial = true))
        BillNotices.showDue(context)
        assertEquals("Prime charges ₹299 tomorrow", only().title)
        assertEquals(listOf("I cancelled it", "Keep it"), only().labels)
        only().press("I cancelled it")
        assertFalse(dao.findById(id)!!.isActive)
        assertEquals(0, entries().size)
        only().press("Undo")
        assertTrue(dao.findById(id)!!.isActive && dao.findById(id)!!.isTrial)
        BillNotices.showDue(context)
        only().press("Keep it")
        assertFalse(dao.findById(id)!!.isTrial)
        assertTrue(dao.findById(id)!!.isActive)
    }

    @Test
    fun `a trial that charged is logged once, and undo makes it a trial again`() = runBlocking {
        val dao = db.recurringBillDao()
        val id = dao.upsert(RecurringBillEntity(name = "Prime", amountMinor = 29_900, nextDueEpochDay = today - 1, isTrial = true))
        BillNotices.showDue(context)
        assertEquals("Did Prime charge you ₹299?", only().title)
        only().press("Yes, log it")
        assertEquals(1, entries().size)
        assertFalse(dao.findById(id)!!.isTrial)
        only().press("Undo")
        assertEquals(0, entries().size)
        assertTrue(dao.findById(id)!!.isTrial)
        assertEquals(today - 1, dao.findById(id)!!.nextDueEpochDay)
    }

    @Test
    fun `a refund asks on the day and every third day, and logs income once`() = runBlocking {
        val dao = db.refundDao()
        dao.upsert(RefundEntity(title = "Bag", amountMinor = 100, expectedEpochDay = today + 1))
        dao.upsert(RefundEntity(title = "Belt", amountMinor = 100, expectedEpochDay = today - 2))
        val id = dao.upsert(RefundEntity(title = "Shoes", amountMinor = 249_900, expectedEpochDay = today - 3))
        BillNotices.showRefunds(context)
        assertEquals("Has the ₹2,499 for Shoes come back?", only().title)
        val notice = only()
        notice.press("It came")
        assertEquals("Got ₹2,499 back", only().title)
        val income = entries().single()
        assertEquals(TransactionType.INCOME, income.type)
        assertEquals(today, dao.findById(id)!!.receivedEpochDay)
        only().press("Undo")
        assertEquals(0, entries().size)
        assertEquals(null, dao.findById(id)!!.receivedEpochDay)
        notice.press("It came")
        notice.press("It came")
        assertEquals(1, entries().size)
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

    private suspend fun spend(amount: Long, day: Long, trip: String? = null, splitWith: String? = null, owed: Long = 0L) = repository.saveTransaction(
        accountId = db.accountDao().getAll().first().id, categoryId = db.categoryDao().getAll().first { it.name == "Food" }.id,
        type = TransactionType.EXPENSE, amountMinor = amount, dateEpochDay = day, description = "Something", tripTag = trip, tripSplitWith = splitWith, tripOwedMinor = owed,
    )

    private val on15 = kotlinx.datetime.LocalDate(2026, 12, 15)

    @Test
    fun `the budget warning comes once a month`() = runBlocking {
        com.justtrack.app.data.local.AppPreferences(context).setMonthlyBudgetMinor(100_000)
        spend(50_000, today)
        EveningNotices.check(context, on15)
        assertEquals(0, shown.size())
        spend(35_000, today)
        EveningNotices.check(context, on15)
        assertEquals("85% of this month's budget is used", only().title)
        shown.cancelAllForTest()
        EveningNotices.check(context, on15)
        assertEquals(0, shown.size())
    }

    @Test
    fun `a trip gets an evening note, then who owes you`() = runBlocking {
        val day = on15.toEpochDays()
        db.tripDao().insert(com.justtrack.app.data.local.TripEntity(name = "Himachal", startDateEpochDay = day - 1, endDateEpochDay = day, membersCsv = "Asha"))
        spend(320_000, day, trip = "Himachal", splitWith = "Asha", owed = 160_000)
        EveningNotices.check(context, on15)
        // Your half of it.
        assertEquals("Himachal, day 2: ₹1,600 today", only().title)
        assertEquals(listOf("Add expense"), only().labels)
        shown.cancelAllForTest()

        EveningNotices.check(context, kotlinx.datetime.LocalDate(2026, 12, 16))
        assertEquals("Asha owes you ₹1,600 from Himachal", only().title)
        shown.cancelAllForTest()
        EveningNotices.check(context, kotlinx.datetime.LocalDate(2026, 12, 17))
        assertEquals(0, shown.size())
    }

    @Test
    fun `last month is summed up on the 1st, unless it's switched off`() = runBlocking {
        spend(4_230_000, kotlinx.datetime.LocalDate(2026, 11, 12).toEpochDays())
        spend(4_810_000, kotlinx.datetime.LocalDate(2026, 10, 12).toEpochDays())
        EveningNotices.check(context, on15)
        NudgeStore.setEnabled(context, NudgeStore.Extra.MONTH, false)
        EveningNotices.check(context, kotlinx.datetime.LocalDate(2026, 12, 1))
        assertEquals(0, shown.size())
        NudgeStore.setEnabled(context, NudgeStore.Extra.MONTH, true)
        EveningNotices.check(context, kotlinx.datetime.LocalDate(2026, 12, 1))
        assertEquals("November: ₹42,300 spent", only().title)
        assertEquals("₹5,800 less than October, most of it on Food", only().text)
    }

    private fun org.robolectric.shadows.ShadowNotificationManager.cancelAllForTest() =
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()

    @Test
    fun `a locked phone changes nothing`() = runBlocking {
        shadowOf(context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).setIsDeviceLocked(true)
        NoticeActionReceiver().onReceive(context, Intent().setData(Uri.parse("justtrack-do://nothing")))
        Thread.sleep(300)
        assertFalse(NudgeStore.nothingSpentOn(context, LocalDate.now()))
    }

    @Test
    fun `a card running low is mentioned once, until it's topped up`() = runBlocking {
        val card = repository.addCard(CardEntity(name = "Metro card", kind = CardKind.METRO, lowMinor = 10_000), 9_000)
        SectionNotices.check(context)
        assertEquals("Metro card is running low", only().title)
        assertEquals("₹90 left on it", only().text)
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
        SectionNotices.check(context)
        assertEquals(0, shown.size())
        repository.topUpCard(card, 5_000)
        SectionNotices.check(context)
        repository.setCardBalance(card, 0)
        SectionNotices.check(context)
        assertEquals("Nothing left on it", only().text)
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
        AppPreferences(context).setFeatureShown(Feature.CARDS, false)
        NudgeStore.forget(context, NudgeStore.Extra.CARD_LOW, card.toString())
        SectionNotices.check(context)
        assertEquals("hidden sections stay quiet", 0, shown.size())
    }

    @Test
    fun `coupons are mentioned three days before and on the last day`() = runBlocking {
        val dao = db.cardDao()
        val id = dao.upsertCoupon(CouponEntity(title = "20% off shoes", store = "Myntra", code = "STEP20", expiryEpochDay = today + 3))
        dao.upsertCoupon(CouponEntity(title = "Later", expiryEpochDay = today + 2))
        dao.upsertCoupon(CouponEntity(title = "Used", expiryEpochDay = today, usedEpochDay = today))
        SectionNotices.check(context)
        assertEquals("20% off shoes ends in 3 days", only().title)
        assertEquals("Myntra, code STEP20", only().text)
        dao.upsertCoupon(dao.getCoupons().first { it.id == id }.copy(kind = CouponKind.CASHBACK, valueMinor = 10_000, expiryEpochDay = today))
        SectionNotices.check(context)
        assertEquals("Did the cashback come?", only().title)
        assertEquals("20% off shoes, ₹100", only().text)
    }

    @Test
    fun `an unused subscription is mentioned once, and only with the watchlist on`() = runBlocking {
        val long = System.currentTimeMillis() - 100L * 86_400_000
        db.recurringBillDao().upsert(RecurringBillEntity(name = "Netflix", amountMinor = 64_900, nextDueEpochDay = today + 9, createdAtMillis = long))
        db.watchDao().upsert(WatchItemEntity(title = "Dark", whereTo = "Netflix", touchedEpochDay = today - 70, createdAtMillis = long))
        AppPreferences(context).setFeatureShown(Feature.WATCHLIST, false) // the personal build starts with it on
        SectionNotices.check(context)
        assertEquals(0, shown.size())
        AppPreferences(context).setFeatureShown(Feature.WATCHLIST, true)
        SectionNotices.check(context)
        assertEquals("Nothing on Netflix in two months", only().title)
        assertEquals("It's ₹649 a month. Still worth it?", only().text)
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
        SectionNotices.check(context)
        assertEquals(0, shown.size())
    }

    @Test
    fun `a late payment for side work is mentioned once`() = runBlocking {
        assumeTrue("Side income is on the personal build only", Experiments.PERSONAL)
        val id = db.sideJobDao().upsert(SideJobEntity(client = "Studio Kite", work = "Logo", amountMinor = 1_800_000, dueEpochDay = today))
        db.sideJobDao().upsert(SideJobEntity(client = "Old one", amountMinor = 100, dueEpochDay = today - 60))
        SectionNotices.check(context)
        assertEquals("not late yet", 0, shown.size())
        db.sideJobDao().upsert(db.sideJobDao().getAll().first { it.id == id }.copy(dueEpochDay = today - 1))
        SectionNotices.check(context)
        assertEquals("Studio Kite still owes ₹18,000", only().title)
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
        SectionNotices.check(context)
        assertEquals(0, shown.size())
    }
}
