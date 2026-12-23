package com.justtrack.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onRoot
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import com.justtrack.app.data.saveCreditCard
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.MainActivity
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.PaymentStore
import com.justtrack.app.data.local.ThemeAppearanceMode
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.domain.SharedDeletion
import com.justtrack.app.domain.SharedPayment
import com.justtrack.app.domain.TripShare
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the main screens with made-up data, for the website and for looking at a change.
 * Off unless SCREENSHOT_DIR is set:
 * SCREENSHOT_DIR=/some/folder ./gradlew :app:testDebugUnitTest --tests "*ScreenshotsTest*"
 */
private const val CHAT_ANSWER = """
What: Cab to the monastery
Kind: Bill
Amount: 1200
Currency: INR
Paid by: Asha
For: everyone
Date: 2026-05-02
Category: Transport

What: Chai stop
Kind: Bill
Amount: 300
Paid by: Zoya
For: Ravi, me

What: Cash for tickets
Kind: Gave money
Amount: 500
Paid by: Ravi
For: Asha
"""

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h866dp-xxhdpi")
class ScreenshotsTest {
    @get:Rule(order = 0)
    val fresh = FreshDatabase()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val folder = System.getenv("SCREENSHOT_DIR")?.let(::File)
    private var activity: ActivityScenario<MainActivity>? = null
    private val dark = System.getenv("SCREENSHOT_DARK") == "1"

    @Before
    fun sampleData() {
        assumeTrue(folder != null)
        folder!!.mkdirs()
        AppPreferences(app).setAppearanceMode(if (dark) ThemeAppearanceMode.DARK else ThemeAppearanceMode.LIGHT)
        runBlocking { SampleData.fill(app) }
    }

    @Test
    fun home() = screen("home") {}

    @Test
    fun list() = screen("list") { tap("records") }

    @Test
    fun sidebar() = screen("sidebar") { tapIcon("Open menu") }

    @Test
    fun chats() = screen("chats") { open("Saved chats") }

    @Test
    fun chatMore() = screen("chat-more") { open("Saved chats"); tapIcon("More for Explain my salary slip"); settle(); tap("Carry on with another AI"); settle() }

    @Test
    fun prompts() = screen("prompts") { open("Saved chats"); tap("Prompts"); settle() }

    @Test
    fun promptAsk() = screen("prompt-ask") { open("Saved chats"); tap("Prompts"); settle(); tap("Plan Goa"); settle() }

    @Test
    fun promptMake() = screen("prompt-make") { open("Saved chats"); tap("Prompts"); settle(); tapIcon("Make a prompt"); settle() }

    @Test
    fun chatAskAll() = screen("chat-ask-all") { open("Saved chats"); tapIcon("More options"); tap("Ask your chats"); settle() }

    @Test
    fun chatEditor() = screen("chat-editor") {
        open("Saved chats")
        tapIcon("Save a chat")
    }

    private fun copied(text: String) = app.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("", text))

    @Test
    fun chatSumUp() = screen("chat-sum") {
        open("Saved chats"); tapIcon("More for Explain my salary slip"); tap("Sum it up"); settle()
        copied("Gist: PF is 12% of basic, and the new tax regime saves you about 14,000 a year. Ask HR to move the food card to meal vouchers.\nTopic: money\nTodo: Tell HR to switch to the new regime\nTodo: Download Form 16 by June")
        tap("Paste its answer"); settle()
    }

    @org.junit.After
    fun shutScan() { com.justtrack.app.ui.bills.SnapTarget.close(); com.justtrack.app.ui.bills.BillScanTarget.open = false }

    @Test
    fun wishWorth() = screen("wish-worth") { open("Wishlist"); compose.onAllNodes(hasClickAction() and hasText("₹", substring = true)).onFirst().performClick(); settle(); compose.onAllNodes(hasText("Is it worth it?")).onFirst().performScrollTo().performClick(); settle() }

    private fun openScan() { com.justtrack.app.ui.bills.BillScanTarget.open = true; settle() }

    @Test
    fun scan() = screen("scan") { openScan() }

    @Test
    fun scanSplit() = screen("scan-split") { openScan(); tap("Split with friends"); settle() }

    @Test
    fun scanBill() = screen("scan-bill") {
        openScan()
        copied("""{"merchant":"DMart","date":null,"currency":"INR","items":[{"name":"Atta 5 kg","quantity":1,"amount":285,"category":"Groceries"},{"name":"Milk","quantity":2,"amount":56,"category":"Groceries"},{"name":"Dish soap","quantity":1,"amount":110,"category":"Household"},{"name":"Chips","quantity":2,"amount":40,"category":"Food"}],"tax":12,"discount":0,"other_charges":0,"total":503,"payment_method":"UPI","notes":""}""")
        compose.onAllNodes(hasText("Paste the answer")).onFirst().performScrollTo().performClick(); settle()
    }

    @Test
    fun scanAnything() = screen("scan-anything") {
        openScan()
        compose.onAllNodes(hasText("Anything")).onFirst().performScrollTo().performClick(); settle()
        copied("Kind: paid\nName: Swiggy\nAmount: 412\nCategory: Food\n\nKind: bill\nName: Airtel\nAmount: 599\nEvery: month\n\nKind: promise\nName: RSVP to the wedding\nWho: Asha\n\nKind: coupon\nName: 20% off\nWho: Myntra\nCode: NEW20")
        tap("Paste its answer"); settle()
    }

    @Test
    fun trips() = screen("trips") { open("Trips") }

    @Test
    fun trip() = screen("trip") {
        open("Trips")
        tap("Spiti")
    }

    /** Further down the trip's first page. */
    @Test
    fun tripLower() = screen("trip-lower") { openTrip(); toText("Day by day") }

    @Test
    fun tripLast() = screen("trip-last") { openTrip(); toText("Trip awards, for the whole group") }

    @Test
    fun tripByCategory() = screen("trip-by-category") { openTrip(); tap("Expenses"); settle(); tap("By category") }

    @Test
    fun tripCategoryOpen() = screen("trip-category-open") { openTrip(); tap("Expenses"); settle(); tap("By category"); settle(); compose.onAllNodes(hasText("Food")).onFirst().performClick() }

    @Test
    fun tripPeople() = screen("trip-people") { openTrip(); tap("Members"); settle(); toText("Who spent what") }

    @Test
    fun tripNew() = screen("trip-new") { open("Trips"); tap("New trip"); settle(); compose.onNode(hasContentDescription("Trip name")).performTextInput("Himachal") }

    @Test
    fun tripWhoShared() = screen("trip-who-shared") {
        openTrip()
        compose.onNode(hasText("need who shared them", substring = true)).performScrollTo().performClick()
    }

    @Test
    fun tripExpenses() = screen("trip-expenses") {
        openTrip()
        tap("Expenses")
    }

    @Test
    fun tripFriendPaid() = screen("trip-friend-paid") {
        openTrip()
        tap("Expenses")
        settle()
        compose.onAllNodes(hasText("Jeep to", substring = true)).onFirst().performScrollTo().performClick()
    }

    @Test
    fun tripBetween() = screen("trip-between") {
        openTrip()
        tapIcon("Someone else paid, or gave money")
        compose.onNode(hasSetTextAction() and hasText("Amount")).performTextInput("1200")
        compose.onNode(hasSetTextAction() and hasText("What for")).performTextInput("Momos")
    }

    @Test
    fun tripGave() = screen("trip-gave") {
        openTrip()
        tapIcon("Someone else paid, or gave money")
        tap("Gave money")
        settle()
        compose.onNode(hasSetTextAction() and hasText("Amount")).performTextInput("500")
    }

    @Test
    fun tripChat() = screen("trip-chat") {
        openTrip()
        tapIcon("Someone else paid, or gave money")
        tap("From the group chat")
        settle()
        app.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("", CHAT_ANSWER))
        compose.onAllNodes(hasText("Paste its answer")).onFirst().performScrollTo().performClick()
    }

    @Test
    fun tripMembers() = screen("trip-members") {
        openTrip()
        tap("Members")
    }

    @Test
    fun tripMarkPaid() = screen("trip-mark-paid") {
        openTrip()
        tap("Members")
        settle()
        compose.onAllNodes(hasText("Mark paid")).onFirst().performScrollTo().performClick()
    }

    @Test
    fun tripSend() = screen("trip-send") {
        openTrip()
        tapIcon("More")
        tap("Send update")
    }

    /** Asha sends her copy back with a new expense, a change, a deletion and a payment. */
    @Test
    fun tripUpdate() {
        PaymentStore.setSelfName(app, "Sreyas")
        val file = runBlocking { TrackerRepository(app).exportTripShare("Spiti", "Sreyas")!! }
        val pottery = file.expenses.single { it.note == "Pottery class" }
        val lunch = file.expenses.single { it.note == "Lunch at Losar" }
        val now = System.currentTimeMillis()
        val update = file.copy(
            senderName = "Asha",
            expenses = file.expenses - pottery - lunch +
                lunch.copy(totalMinor = 960_00, shares = listOf("Asha", "Ravi", "Meera", "Sreyas").associateWith { 240_00L }, editedAtMillis = now) +
                lunch.copy(key = now, note = "Prayer flags", totalMinor = 400_00, paidBy = "Asha", shares = mapOf("Asha" to 200_00L, "Sreyas" to 200_00L)),
            payments = listOf(SharedPayment(now, "Asha", "Ravi", 2_090_00, "INR", pottery.dateEpochDay + 2)),
            deletedExpenses = listOf(SharedDeletion(pottery.key, now)),
        )
        val saved = File(app.cacheDir, "update.json").apply { writeText(TripShare.encode(update)) }
        screen("trip-update") {
            activity!!.onActivity { ViewModelProvider(it)[TrackerViewModel::class.java].openTripFile(android.net.Uri.fromFile(saved)) }
            settle()
        }
    }

    @Test
    fun bills() = screen("bills") { open("Bills & subscriptions") }

    @Test
    fun billAdd() = screen("bill-add") { open("Bills & subscriptions"); tapIcon("Add") }

    @Test
    fun billNew() = screen("bill-new") { open("Bills & subscriptions"); tapIcon("Add"); tap("Rent") }

    @Test
    fun billOpen() = screen("bill-open") { open("Bills & subscriptions"); tap("In 6 days") }

    @Test
    fun billLess() = screen("bill-less") { open("Bills & subscriptions"); tapIcon("Could I pay less?") }

    @Test
    fun refunds() = screen("refunds") { open("Bills & subscriptions"); tap("Refunds") }

    @Test
    fun newTrial() = screen("new-trial") { open("Bills & subscriptions"); tapIcon("Add"); compose.onAllNodes(hasText("Free trial")).onFirst().performClick(); settle() }

    @Test
    fun newRefund() = screen("new-refund") { open("Bills & subscriptions"); tapIcon("Add"); tap("Refund I'm waiting for"); settle() }

    @Test
    fun places() = screen("places") { open("Places") }

    @Test
    fun placesBeen() = screen("places-been") { open("Places"); tap("Been") }

    @Test
    fun bucketList() = screen("bucket-list") { open("Places"); tap("Bucket list") }

    @Test
    fun placeOpen() = screen("place-open") { open("Places"); tap("Been"); tap("Blue Tokai") }

    @Test
    fun placeShared() = screen("place-shared", share("Check out this reel by @wander https://www.instagram.com/reel/xyz/")) { settle() }

    @Test
    fun appLock() {
        AppPreferences(app).setBiometricLockEnabled(true)
        com.justtrack.app.lock.AppLock.open()
        screen("app-lock") { open("Settings"); tap("Reminders & lock") }
    }

    @Test
    fun features() = screen("features") { open("Settings"); tap("Features") }

    private fun share(text: String) = Intent(app, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)

    @Test
    fun watchUpNext() = screen("watch-next") { open("Watchlist") }

    @Test
    fun watchStarted() = screen("watch-started") { open("Watchlist"); tap("In progress") }

    @Test
    fun watchFinished() = screen("watch-finished") { open("Watchlist"); tap("Finished") }

    @Test
    fun watchEpisode() = screen("watch-episode") { open("Watchlist"); tap("In progress"); tap("+1 episode"); tap("Severance") }

    @Test
    fun watchShared() = screen("watch-shared", share("Check out \"Severance\" on Netflix https://www.netflix.com/title/80211234")) { settle() }

    @Test
    fun sideIncome() = screen("side-income") { open("Side income") }

    @Test
    fun sideClients() = screen("side-clients") { open("Side income"); tap("Clients") }

    @Test
    fun sideJob() = screen("side-job") { open("Side income"); openJob() }

    @Test
    fun sideAsk() = screen("side-ask") {
        com.justtrack.app.data.local.PaymentStore.setMethod(app, com.justtrack.app.domain.PayService.UPI, "name@okaxis")
        open("Side income")
        openJob(); settle()
        compose.onAllNodes(hasText("Payment request")).onFirst().performScrollTo().performClick()
    }

    @Test
    fun sidePaid() = screen("side-paid") { open("Side income"); compose.onAllNodes(hasText("Got paid")).onFirst().performClick() }

    @Test
    fun sideAdd() = screen("side-add") { open("Side income"); tapIcon("Add job") }

    private fun copyText(text: String) = (app.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
        .setPrimaryClip(android.content.ClipData.newPlainText("answer", text))

    private val reelAnswer = """
        1. **Place:** Subko Coffee
        Type: Cafe
        City: Bengaluru
        Area: Indiranagar
        Cost: ₹900 for two

        2. **Place:** Nandi Hills
        Type: Sight
        City: Chikkaballapur
        Cost: ₹20 a person
        Why: Sunrise above the clouds, an hour and a half from the city.
    """.trimIndent()

    /** A reel shared in, the AI's answer copied, and both places kept. */
    @Test
    fun reelFound() {
        assumeTrue(com.justtrack.app.Experiments.PERSONAL) // Places isn't in the others.
        screen("reel-found", share("https://www.instagram.com/reel/xyz/")) {
            settle()
            copyText(reelAnswer)
            compose.onAllNodes(hasText("Paste its answer")).onFirst().performScrollTo().performClick()
            settle()
            compose.onAllNodes(hasText("Found 2 places")).onFirst().assertExists()
            compose.onAllNodes(hasText("Already saved", substring = true)).onFirst().assertExists()
        }
    }

    @Test
    fun reelSaved() {
        assumeTrue(com.justtrack.app.Experiments.PERSONAL) // Places isn't in the others.
        screen("reel-saved", share(reelAnswer)) {
            settle()
            compose.onAllNodes(hasText("Save 2 places")).onFirst().performScrollTo().performClick()
            settle(); Thread.sleep(500); settle()
            val saved = runBlocking { com.justtrack.app.data.local.JustTrackDatabase.getInstance(app).placeDao().getAll() }
            org.junit.Assert.assertEquals(1, saved.count { it.name == "Subko Coffee" })
            org.junit.Assert.assertEquals(1, saved.count { it.name == "Nandi Hills" })
        }
    }

    @Test
    fun placeSheet() = screen("place-sheet") { open("Places"); compose.onAllNodes(hasText("Naru Noodle Bar")).onFirst().performClick() }

    @Test
    fun sidePrice() = screen("side-price") { open("Side income"); compose.onAllNodes(hasText("What should I charge?")).onFirst().performScrollTo().performClick() }

    @Test
    fun invoice() {
        val job = runBlocking { com.justtrack.app.data.local.JustTrackDatabase.getInstance(app).sideJobDao().getAll().first() }
        val file = com.justtrack.app.ui.sideincome.InvoicePdf.write(app, com.justtrack.app.domain.SideJobs.build(listOf(job), emptyList()).single())
        org.junit.Assert.assertTrue(file.length() > 0)
    }

    private fun promises() {
        val today = java.time.LocalDate.now().toEpochDay()
        val now = System.currentTimeMillis()
        fun p(i: Long, what: String, who: String, day: Long?, way: com.justtrack.app.domain.OnMeWay = com.justtrack.app.domain.OnMeWay.ON_ME) =
            com.justtrack.app.domain.OnMeItem(id = i, what = what, who = who, way = way, dueDay = day?.let { today + it }, createdAtMillis = now)
        com.justtrack.app.ui.onme.OnMeStore.save(app, listOf(
            p(1, "Fill the form and send it on the portal", "Vishal", -1).copy(link = "https://example.com"), p(2, "Call the landlord", "", 0).copy(dueMinute = 17 * 60),
            p(3, "Send the wedding photos", "Asha", 1), p(4, "Return the drill", "Ravi", 4), p(5, "Look at Meera's CV", "Meera", null),
            p(6, "Send the trip photos", "Ravi", 0, com.justtrack.app.domain.OnMeWay.ON_THEM),
        ))
    }

    @Test
    fun onMe() { promises(); screen("on-me") { open("On me") } }

    @Test
    fun onMeDone() {
        promises()
        screen("on-me-done") {
            open("On me")
            compose.onAllNodes(hasContentDescription("Done")).onFirst().performClick(); settle()
            org.junit.Assert.assertEquals(com.justtrack.app.domain.OnMeState.DONE, com.justtrack.app.ui.onme.OnMeStore.find(app, 1)?.state)
            compose.onAllNodes(hasSetTextAction()).onLast().performTextInput("Asha asked me to book the cab tomorrow 6am")
        }
    }

    @Test
    fun onMeEdit() { promises(); screen("on-me-edit") { open("On me"); compose.onAllNodes(hasText("Send the trip photos", substring = true)); compose.onAllNodes(hasText("Vishal", substring = true) and hasClickAction()).onLast().performClick() } }

    @Test
    fun onThem() { promises(); screen("on-them") { open("On me"); tap("They said they'd") } }

    /** The middle of the card is a button, so this uses the card's own click. */
    private fun openJob() {
        compose.onAllNodes(hasText("Logo design") and hasClickAction()).onFirst().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    }

    @Test
    fun cards() = screen("cards") { open("Cards & coupons") }

    @Test
    fun severalCards() {
        kotlinx.coroutines.runBlocking {
            val repository = com.justtrack.app.data.TrackerRepository(app)
            listOf("HDFC Millennia" to 4_300_00L, "Amex Platinum Travel" to 21_900_00L).forEachIndexed { i, (name, owed) ->
                repository.saveCreditCard(com.justtrack.app.data.local.CardEntity(name = name, kind = com.justtrack.app.data.local.CardKind.CREDIT, limitMinor = 200_000_00, billDay = 10 + i, dueDay = 24 + i), owedMinor = owed)
            }
        }
        screen("several-cards") { open("Cards & coupons") }
    }

    @Test
    fun coupons() = screen("coupons") { open("Cards & coupons"); tap("Gifts & coupons") }

    @Test
    fun cardHistory() = screen("card-history") { open("Cards & coupons"); tap("Other cards"); settle(); tap("Metro card"); settle() }

    @Test
    fun metroCardMore() = screen("metro-card-more") { open("Cards & coupons"); tap("Other cards"); settle(); tap("Metro card"); settle(); compose.onAllNodes(hasText("Edit card")).onFirst().performScrollTo(); settle() }

    @Test
    fun couponAtCounter() = screen("coupon-counter") { open("Cards & coupons"); tap("Gifts & coupons"); settle(); tap("Myntra, until"); settle() }

    @Test
    fun cardTurned() = screen("card-turned") { open("Cards & coupons"); tap("Swiggy Ornge"); settle() }

    @Test
    fun otherCards() = screen("other-cards") { open("Cards & coupons"); tap("Other cards") }

    @Test
    fun newCard() = screen("new-card") {
        shadowOf(app.packageManager).setSystemFeature(android.content.pm.PackageManager.FEATURE_NFC, true)
        shadowOf(android.nfc.NfcAdapter.getDefaultAdapter(app)).setEnabled(true)
        open("Cards & coupons"); tapIcon("Add card")
    }

    @Test
    fun creditCard() = screen("credit-card") { open("Cards & coupons"); compose.onAllNodes(hasText("Details")).onFirst().performScrollTo(); tap("Details") }

    @Test
    fun cardReminders() = screen("card-reminders") { open("Cards & coupons"); compose.onAllNodes(hasText("Reminders")).onFirst().performScrollTo(); tap("Reminders") }

    @Test
    fun swiggyOrder() = screen("swiggy-order") { spend("Swiggy dinner", "450") }

    @Test
    fun metroPage() = screen("metro-page") { open("Metro") }

    @Test
    fun metroRoute() = screen("metro-route") { open("Metro"); settle(); tap("Your usual ride") }

    @Test
    fun metroLine() = screen("metro-line") { open("Metro"); settle(); compose.onAllNodes(hasText("Green Line")).onFirst().performScrollTo(); tap("Green Line") }

    @Test
    fun metroPick() = screen("metro-pick") { open("Metro"); settle(); tap("Where to?") }

    @Test
    fun metroRide() = screen("metro-ride") { spend("Metro", "45") }

    @Test
    fun metroSaved() = screen("metro-saved") {
        spend("Metro", "45")
        compose.onAllNodes(hasText("ADD", substring = true) and hasClickAction()).onLast().performClick()
    }

    @Test
    fun amazonOrder() = screen("amazon-order") { spend("Amazon order", "45") }

    /** Types a note and an amount into the expense sheet. */
    private fun spend(note: String, amount: String) {
        tapIcon("Add Expense")
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput(note)
        amount.forEach { key -> compose.onAllNodes(hasText(key.toString()) and hasClickAction()).onLast().performClick() }
        settle()
    }

    private fun someLists() = kotlinx.coroutines.runBlocking {
        val dao = com.justtrack.app.data.local.JustTrackDatabase.getInstance(app).todoDao()
        val soon = System.currentTimeMillis() + 5 * 3_600_000
        suspend fun list(name: String, emoji: String, things: List<Triple<String, Long?, Boolean>>, trip: String? = null, pin: Boolean = false) {
            val id = dao.upsertList(com.justtrack.app.data.local.TodoListEntity(name = name, emoji = emoji, tripName = trip, isPinned = pin))
            things.forEachIndexed { i, (t, price, done) -> dao.upsertItem(com.justtrack.app.data.local.TodoItemEntity(listId = id, text = t, priceMinor = price, isDone = done, doneAtMillis = if (done) 1L else null, sortOrder = i, remindAtMillis = if (t == "Call the plumber") soon else null)) }
        }
        list("Groceries", "🛒", listOf(Triple("Basmati rice, 1 kg", 14_000L, false), Triple("Curd", 6_000L, false), Triple("Onions, 2 kg", 8_000L, true), Triple("Coffee", 32_000L, false)), pin = true)
        list("Spiti packing", "🎒", listOf(Triple("Thermals", null, true), Triple("Power bank", null, false), Triple("Medicines", null, false)), trip = "Spiti")
        list("Room", "🏠", listOf(Triple("Call the plumber", null, false), Triple("Change the bulb", 12_000L, false)))
    }

    @Test
    fun listsHome() { someLists(); screen("lists") { open("Lists") } }

    @Test
    fun listOpen() { someLists(); screen("list-open") { open("Lists"); tap("Groceries") } }

    @Test
    fun listShopping() { someLists(); screen("list-shopping") { open("Lists"); tap("Groceries"); settle(); tapIcon("Go shopping") } }

    @Test
    fun listAsk() { someLists(); screen("list-ask") { open("Lists"); tap("Groceries"); settle(); tapIcon("Ask an AI about this list") } }

    @Test
    fun investments() = screen("investments") { open("Investments") }

    @Test
    fun investment() = screen("investment") { open("Investments"); tap("Nifty 50 index") }

    @Test
    fun newInvestment() = screen("new-investment") { open("Investments"); tapIcon("Add") }

    @Test
    fun investAll() = screen("invest-all") { open("Investments"); tap("Everything") }

    @Test
    fun investSwiped() = screen("invest-swiped") {
        open("Investments")
        val month = java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy")
        val now = java.time.LocalDate.now()
        compose.onAllNodes(hasText(now.format(month))).onFirst().assertExists()
        compose.onRoot().performTouchInput { swipe(Offset(width * 0.2f, height * 0.7f), Offset(width * 0.9f, height * 0.7f), 200) }
        settle()
        compose.onAllNodes(hasText(now.minusMonths(1).format(month))).onFirst().assertExists()
    }

    @Test
    fun investFund() = screen("invest-fund") { open("Investments"); tapIcon("Add"); compose.onAllNodes(hasText("Mutual fund")).onFirst().performClick() }

    @Test
    fun investGrow() = screen("invest-grow") { open("Investments"); tapIcon("What could it grow to?") }

    @Test
    fun wishlist() = screen("wishlist") { open("Wishlist") }

    @Test
    fun wishlistBought() = screen("wishlist-bought") {
        open("Wishlist")
        compose.onAllNodes(hasText("Bought it")).onFirst().performClick()
    }

    @Test
    fun wishlistPaid() = screen("wishlist-paid") { open("Wishlist"); compose.onAllNodes(hasText("Bought it")).onFirst().performClick(); settle(); tap("I already logged it"); settle() }

    @Test
    fun wishlistLinked() = screen("wishlist-linked") {
        open("Wishlist"); compose.onAllNodes(hasText("Bought it")).onFirst().performClick(); settle(); tap("I already logged it"); settle()
        compose.onAllNodes(hasText("Movie tickets")).onLast().performClick(); settle()
        tap("Bought"); settle()
        compose.onAllNodes(hasText("Trekking shoes")).onFirst().performClick(); settle()
    }

    @Test
    fun homeFunky() {
        AppPreferences(app).setHomeBackdropStyle(com.justtrack.app.data.local.HomeBackdropStyle.FUNKY)
        screen("home-funky") { settle() }
    }

    @Test
    fun wishlistGame() = screen("wishlist-game") { open("Wishlist"); tap("This or that?"); settle() }

    @Test
    fun watchReel() = screen("watch-reel") { open("Watchlist"); tapIcon("Add with an AI"); settle() }

    @Test
    fun watchPage() = screen("watch-page") { open("Watchlist"); tap("Films"); settle(); compose.onAllNodes(hasText("Arrival") and androidx.compose.ui.test.hasClickAction()).onFirst().performClick(); settle() }

    @Test
    fun watchPageMore() = screen("watch-page-more") { open("Watchlist"); tap("Films"); settle(); compose.onAllNodes(hasText("Arrival") and androidx.compose.ui.test.hasClickAction()).onFirst().performClick(); settle(); compose.onNode(hasText("More like this")).performScrollTo(); settle() }

    @Test
    fun watchTonight() = screen("watch-tonight") { open("Watchlist"); tap("What tonight?"); settle() }

    @Test
    fun watchBooks() = screen("watch-books") { open("Watchlist"); tap("Books"); settle() }

    @Test
    fun watchApps() = screen("watch-apps") { open("Watchlist"); tapIcon("Your apps"); settle() }

    @Test
    fun tripArchive() = screen("trip-archive") { open("Trips"); tapIcon("More"); settle() }

    @Test
    fun wishlistHints() = screen("wishlist-hints") {
        open("Wishlist")
        tap("Trekking shoes")
    }

    @Test
    fun hiddenFeatures() = screen("hidden-features") {
        open("Settings")
        compose.onAllNodes(hasText("Features", substring = true)).onFirst().performScrollTo().performClick()
        settle()
        compose.onAllNodes(hasText("Investments", substring = true)).onFirst().performScrollTo().performClick()
        compose.onAllNodes(hasText("Saved chats", substring = true)).onFirst().performScrollTo().performClick()
        settle()
    }

    @Test
    fun eveningNotifications() = screen("evening-notifications") {
        open("Settings")
        compose.onAllNodes(hasText("Reminders & lock", substring = true)).onFirst().performScrollTo().performClick()
        settle()
        compose.onAllNodes(hasText("Last month")).onFirst().performScrollTo()
    }

    @Test
    fun widgets() = screen("widgets") {
        open("Settings")
        compose.onAllNodes(hasText("Widget", substring = true)).onFirst().performScrollTo().performClick()
        // The previews are drawn in the background.
        Thread.sleep(6_000)
    }

    @Test
    fun settleUp() = screen("settle-up") { open("Settle up") }

    @Test
    fun askToPay() = screen("ask-to-pay") {
        com.justtrack.app.data.local.PaymentStore.setMethod(app, com.justtrack.app.domain.PayService.UPI, "asha@okaxis")
        open("Settle up")
        tapIcon("Ask Swedha to pay")
        settle()
    }

    @Test
    fun askWithTwoIds() = screen("ask-two-ids") {
        val upi = com.justtrack.app.domain.PayService.UPI
        PaymentStore.saveWay(app, null, com.justtrack.app.data.local.PayWay(upi, "asha@okaxis", "Axis Bank"))
        PaymentStore.saveWay(app, null, com.justtrack.app.data.local.PayWay(upi, "asha@ybl", "HDFC Bank"))
        open("Settle up")
        tapIcon("Ask Swedha to pay")
        settle()
        compose.onAllNodes(hasText("HDFC Bank")).onLast().performScrollTo().performClick()
        settle()
    }

    @Test
    fun payWays() = screen("pay-ways") {
        val upi = com.justtrack.app.domain.PayService.UPI
        PaymentStore.saveWay(app, null, com.justtrack.app.data.local.PayWay(upi, "asha@okaxis", "Axis Bank"))
        PaymentStore.saveWay(app, null, com.justtrack.app.data.local.PayWay(upi, "asha@ybl", "HDFC Bank"))
        open("Settings"); tap("Budget & money"); settle()
        compose.onAllNodes(hasText("Add another")).onFirst().performScrollTo()
        settle()
    }

    @Test
    fun askQr() = screen("ask-qr") {
        com.justtrack.app.data.local.PaymentStore.setMethod(app, com.justtrack.app.domain.PayService.UPI, "asha@okaxis")
        open("Settle up")
        tapIcon("Ask Swedha to pay")
        settle()
        tap("Show my QR")
        settle()
    }

    @Test
    fun askForOne() = screen("ask-for-one") {
        com.justtrack.app.data.local.PaymentStore.setMethod(app, com.justtrack.app.domain.PayService.UPI, "asha@okaxis")
        open("Settle up")
        tap("Swedha")
        settle()
        compose.onAllNodes(hasText("Movie tickets", substring = true)).onLast().performClick()
        settle()
        tapIcon("Ask for only Movie tickets")
        settle()
    }

    @Test
    fun settleUpOpen() = screen("settle-up-open") { open("Settle up"); tap("Swedha") }

    @Test
    fun settleTrips() = screen("settle-trips") { open("Settle up"); tap("By trip"); settle() }

    @Test
    fun settleAdd() = screen("settle-add") { open("Settle up"); tapIcon("Add Friend Entry"); settle(); compose.onAllNodes(hasText("Swedha")).onLast().performClick(); settle(); compose.onNode(hasContentDescription("Amount")).performTextInput("450"); settle() }

    @Test
    fun settlePaid() = screen("settle-paid") { open("Settle up"); tapIcon("Add Friend Entry"); settle(); tap("Paid back"); settle() }

    @Test
    fun reminder() = screen("reminder") {
        open("Settle up"); tap("Swedha"); settle()
        tapIcon("Remind me")
    }

    @Test
    fun analysis() = screen("analysis") { tapIcon("Spend Analysis") }

    @Test
    fun settings() = screen("settings") { open("Settings") }

    @Test
    fun settingsMain() = screen("settings-main") { open("Settings"); settle() }

    @Test
    fun settingsHome() = screen("settings-home") { open("Settings"); tap("Home screen"); settle() }

    @Test
    fun settingsHomeDown() = screen("settings-home-down") { open("Settings"); tap("Home screen"); settle(); compose.onNode(hasText("App icon")).performScrollTo(); settle() }

    @Test
    fun settingsMoney() = screen("settings-money") { open("Settings"); tap("Budget & money"); settle() }

    @Test
    fun settingsLogging() = screen("settings-logging") { open("Settings"); tap("Keypad & vibration"); settle() }

    @Test
    fun settingsData() = screen("settings-data") { open("Settings"); tap("Backup & import"); settle() }

    @Test
    fun settingsSearch() = screen("settings-search") {
        open("Settings")
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Search settings")).performTextInput("autmatic bakup")
        settle()
    }

    @Test
    fun settingsJump() = screen("settings-jump") {
        open("Settings")
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Search settings")).performTextInput("sunday")
        settle()
        tap("Weeks start on")
        settle()
    }

    @Test
    fun liquidOnHome() {
        com.justtrack.app.data.local.LiquidStore.save(app, true)
        AppPreferences(app).setMonthlyBudgetMinor(60_000_00L)
        screen("liquid-home") { settle() }
    }

    @Test
    fun entry() = screen("entry") {
        compose.onNode(hasContentDescription("Add Expense")).performClick()
        settle()
        listOf("1", "8", "0").forEach { compose.onAllNodes(hasText(it) and androidx.compose.ui.test.hasClickAction()).onFirst().performClick() }
    }

    @Test
    fun shared() {
        val intent = Intent(app, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "https://claude.ai/share/8f1c").putExtra(Intent.EXTRA_SUBJECT, "Learn Rust in 30 days")
        screen("chat-shared", intent) { settle() }
    }

    private fun screen(name: String, intent: Intent = Intent(app, MainActivity::class.java), go: () -> Unit) {
        ActivityScenario.launch<MainActivity>(intent).use { launched ->
            activity = launched
            compose.waitUntil(20_000) {
                shadowOf(Looper.getMainLooper()).idle()
                compose.onAllNodes(hasText("records", substring = true)).fetchSemanticsNodes().isNotEmpty() ||
                    compose.onAllNodes(hasText("Saved chats")).fetchSemanticsNodes().isNotEmpty()
            }
            settle()
            go()
            settle()
            // A sheet is a second window, so draw every window on top of each other.
            val manager = Class.forName("android.view.WindowManagerGlobal")
            val views = manager.getDeclaredField("mViews").apply { isAccessible = true }
                .get(manager.getMethod("getInstance").invoke(null)) as List<*>
            val windows = views.filterIsInstance<View>().filter { it.width > 0 && it.height > 0 }
            val base = Bitmap.createBitmap(windows[0].width, windows[0].height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(base)
            windows.forEachIndexed { index, window ->
                canvas.save()
                canvas.translate((base.width - window.width) / 2f, if (index == 0) 0f else (base.height - window.height).toFloat())
                window.draw(canvas)
                canvas.restore()
            }
            File(folder, "$name.png").outputStream().use { base.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun settle() {
        repeat(6) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.mainClock.advanceTimeBy(600)
            Thread.sleep(80)
        }
        // A dialog with a text field never counts as idle here, but it is drawn by now.
        runCatching { compose.waitForIdle() }
    }

    private fun toText(text: String) {
        compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onLast().performScrollToNode(hasText(text))
        settle()
    }

    private fun openTrip() {
        open("Trips")
        tap("Spiti")
        settle()
    }

    private fun tap(text: String) {
        compose.onAllNodes(hasText(text, substring = true)).onFirst().performClick()
    }

    private fun tapIcon(label: String) {
        compose.onAllNodes(hasContentDescription(label)).onFirst().performClick()
        settle()
    }

    private fun open(page: String) {
        // Pages kept to the personal build aren't in the menu of the others.
        assumeTrue(com.justtrack.app.data.local.Feature.entries.none { it.title == page && it in com.justtrack.app.Experiments.PERSONAL_ONLY } || com.justtrack.app.Experiments.PERSONAL)
        tapIcon("Open menu")
        compose.onAllNodes(hasText(page)).onLast().performScrollTo().performClick()
        settle()
    }
}
