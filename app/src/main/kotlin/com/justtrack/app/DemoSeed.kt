package com.justtrack.app

import android.content.Context
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CardMoveEntity
import com.justtrack.app.data.local.CardMoveKind
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.CouponKind
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.local.IpoStatus
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceKind
import com.justtrack.app.data.local.PlaceVisitEntity
import com.justtrack.app.data.local.PresetCatalog
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RecurringBillKind
import com.justtrack.app.data.local.RefundEntity
import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.data.local.TodoItemEntity
import com.justtrack.app.data.local.TodoListEntity
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.WatchStatus
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.domain.OnMeItem
import com.justtrack.app.domain.OnMeState
import com.justtrack.app.domain.OnMeWay
import com.justtrack.app.domain.Ticket
import com.justtrack.app.domain.TicketKind
import com.justtrack.app.domain.TripSplitCodec
import com.justtrack.app.ui.onme.OnMeStore
import com.justtrack.app.ui.tickets.TicketStore
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

/**
 * The made-up life show mode opens on: three months of a young professional in Bengaluru, with friends, a Goa trip,
 * cards, tickets and the rest, so every screen has something to show. Days are counted back from today, so it's
 * always current. Nothing here is anyone real.
 */
object DemoSeed {
    private const val DONE = "demo_seeded"
    private val FRIENDS = listOf("Aarav", "Meera", "Kabir", "Zoya")
    private const val TRIP = "Goa with the gang"

    /** Fills the sample set the first time show mode opens. Runs before any screen reads it. */
    fun ensure(context: Context) {
        val app = context.applicationContext
        val done = File(app.filesDir, DONE) // the sample set's own folder while show mode is on
        if (done.exists()) return
        settings(app)
        kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { data(app) }
        TicketStore.save(app, tickets())
        OnMeStore.save(app, onMe())
        done.writeText("1")
    }

    private val today: Long get() = LocalDate.now().toEpochDay()
    private fun ago(days: Int) = today - days
    private fun rupees(r: Int) = r * 100L
    private fun at(day: Long, hour: Int) = LocalDate.ofEpochDay(day).atTime(hour, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Your look and feel carry over; everything personal is set for the show instead. */
    private fun settings(app: Context) {
        val data = File(app.applicationInfo.dataDir, "shared_prefs")
        val real = File(data, "just_track_prefs.xml")
        val demo = File(data, "demo_just_track_prefs.xml")
        if (real.exists() && !demo.exists()) real.copyTo(demo)
        app.getSharedPreferences("just_track_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("features_picked", true)
            .putStringSet("hidden_features", emptySet())
            .putStringSet("turned_on_features", Feature.entries.map { it.name }.toSet())
            .putString("active_trip_tag", null)
            .putBoolean("privacy_blur", false)
            .putBoolean("auto_backup_enabled", false)
            .putBoolean("reminder_enabled", false)
            .putLong("monthly_budget_minor", rupees(35_000))
            .putLong("monthly_income_minor", rupees(85_000))
            .remove("category_budgets")
            .remove("custom_via")
            .remove("hidden_via")
            .remove("widget_account_id")
            .commit()
    }

    private suspend fun data(app: Context) {
        val db = JustTrackDatabase.getInstance(app)
        val accounts = db.accountDao()
        val hdfc = accounts.insert(AccountEntity(name = "HDFC Bank", initialBalanceMinor = rupees(48_000), iconKey = "bank", colorHex = 0xFF1E4FA3L, sortOrder = 0))
        val sbi = accounts.insert(AccountEntity(name = "SBI Savings", initialBalanceMinor = rupees(1_25_000), iconKey = "savings", colorHex = 0xFF2E7DD1L, sortOrder = 1))
        val cash = accounts.insert(AccountEntity(name = "Cash", initialBalanceMinor = rupees(3_000), iconKey = "cash", colorHex = 0xFF43A047L, sortOrder = 2))
        val creditAcc = accounts.insert(AccountEntity(name = "HDFC Millennia", initialBalanceMinor = 0, iconKey = "card", colorHex = 0xFF263238L, sortOrder = 3))
        if (db.categoryDao().getAll().isEmpty()) db.categoryDao().insertAll(PresetCatalog.defaultCategories)
        val cats = db.categoryDao().getAll().associate { it.name to it.id }
        fun cat(name: String) = cats[name]

        // Cards first: some spends are paid with them.
        val cards = db.cardDao()
        val metro = cards.upsert(CardEntity(name = "Namma Metro", kind = CardKind.METRO, lowMinor = rupees(100), words = "metro"))
        cards.addMove(CardMoveEntity(cardId = metro, kind = CardMoveKind.TOP_UP, amountMinor = rupees(1_000), dateEpochDay = ago(60)))
        cards.addMove(CardMoveEntity(cardId = metro, kind = CardMoveKind.TOP_UP, amountMinor = rupees(500), dateEpochDay = ago(18)))
        val gift = cards.upsert(CardEntity(name = "Amazon Pay gift card", kind = CardKind.GIFT, expiryEpochDay = ago(-200), words = "amazon"))
        cards.addMove(CardMoveEntity(cardId = gift, kind = CardMoveKind.TOP_UP, amountMinor = rupees(2_000), dateEpochDay = ago(40)))
        val myntraGift = cards.upsert(CardEntity(name = "Myntra gift card", kind = CardKind.GIFT, expiryEpochDay = ago(-5), words = "myntra"))
        cards.addMove(CardMoveEntity(cardId = myntraGift, kind = CardMoveKind.TOP_UP, amountMinor = rupees(1_500), dateEpochDay = ago(80)))
        cards.upsert(CardEntity(name = "HDFC Millennia", kind = CardKind.CREDIT, accountId = creditAcc, limitMinor = rupees(1_50_000), billDay = 5, dueDay = 25, feeMinor = rupees(1_000), feeWaivedAtMinor = rupees(1_00_000)))
        cards.upsert(CardEntity(name = "FASTag", kind = CardKind.FASTAG, lowMinor = rupees(200)))
        cards.upsertCoupon(CouponEntity(title = "20% off up to ₹120", store = "Swiggy", code = "SWIGGYIT", expiryEpochDay = ago(-9)))
        cards.upsertCoupon(CouponEntity(title = "Flat ₹300 off on ₹1,499", kind = CouponKind.VOUCHER, store = "Myntra", code = "MYNTRA300", valueMinor = rupees(300), expiryEpochDay = ago(-21)))
        cards.upsertCoupon(CouponEntity(title = "₹75 cashback on 3 rides", kind = CouponKind.CASHBACK, store = "Rapido", valueMinor = rupees(75), expiryEpochDay = ago(-3)))
        cards.upsertCoupon(CouponEntity(title = "Free large fries", store = "McDonald's", code = "FRIES4U", expiryEpochDay = ago(10)))

        // Three months of everyday life, the same every time so the demo looks the same for every friend.
        val r = Random(7)
        val rows = mutableListOf<TransactionEntity>()
        fun spend(day: Long, rs: Int, note: String, c: String, via: String? = null, acc: Long = hdfc, hour: Int = 13, card: Long? = null) =
            rows.add(TransactionEntity(accountId = acc, categoryId = cat(c), type = TransactionType.EXPENSE, amountMinor = rupees(rs), dateEpochDay = day, createdAtMillis = at(day, hour), description = note, via = via, cardId = card))
        for (d in 0..92) {
            val day = ago(d)
            val dow = LocalDate.ofEpochDay(day).dayOfWeek.value
            val weekday = dow <= 5
            if (weekday && r.nextInt(10) < 7) {
                val trip = listOf("mg-road" to "indiranagar", "majestic" to "cubbon-park", "indiranagar" to "mg-road").random(r)
                rows.add(TransactionEntity(accountId = hdfc, categoryId = cat("Transport"), type = TransactionType.EXPENSE, amountMinor = rupees(listOf(22, 27, 32).random(r)), dateEpochDay = day, createdAtMillis = at(day, 9), description = "Metro", via = "metro", cardId = metro, fromStop = trip.first, toStop = trip.second))
            }
            if (r.nextInt(10) < 4) spend(day, listOf(189, 249, 320, 415, 560).random(r), listOf("Biryani", "Dosa and coffee", "Pizza night", "Momos", "Thali").random(r), "Eating out", listOf("swiggy", "zomato").random(r), hour = listOf(13, 20, 21).random(r))
            if (r.nextInt(10) < 3) spend(day, listOf(64, 92, 140, 210).random(r), listOf("Office", "Home", "Koramangala").random(r), "Taxi", listOf("rapido", "uber", "ola").random(r), hour = listOf(9, 19, 22).random(r))
            if (r.nextInt(10) < 3) spend(day, listOf(220, 340, 486, 612).random(r), listOf("Milk, bread, eggs", "Veggies", "Snacks", "Groceries").random(r), "Food", listOf("blinkit", "zepto", "instamart").random(r), hour = 19)
            if (!weekday && r.nextInt(10) < 4) spend(day, listOf(180, 240, 350).random(r), listOf("Coffee at Third Wave", "Chai and buns", "Brunch").random(r), "Eating out", acc = cash, hour = 11)
            if (d % 23 == 4) spend(day, listOf(1_299, 1_899, 2_499).random(r), listOf("Shirt", "Sneakers", "Kurta").random(r), "Clothes", listOf("myntra", "ajio", "zudio").random(r), acc = creditAcc, hour = 22)
            if (d % 17 == 6) spend(day, listOf(1_840, 2_310, 2_760).random(r), "Monthly groceries", "Food", "dmart", acc = creditAcc, hour = 18)
            if (d % 15 == 2) spend(day, listOf(800, 1_000).random(r), "Petrol", "Petrol", acc = cash, hour = 8)
            if (d % 30 == 1) {
                rows.add(TransactionEntity(accountId = hdfc, categoryId = cat("Salary"), type = TransactionType.INCOME, amountMinor = rupees(85_000), dateEpochDay = day, createdAtMillis = at(day, 10), description = "Salary"))
                spend(day, 18_000, "Rent", "House", hour = 10)
                spend(day, 649, "Netflix", "Entertainment", hour = 10)
                spend(day, 399, "Airtel postpaid", "Communications", hour = 10)
                rows.add(TransactionEntity(accountId = hdfc, type = TransactionType.TRANSFER, transferAccountId = sbi, amountMinor = rupees(15_000), dateEpochDay = day, createdAtMillis = at(day, 11), description = "Savings"))
            }
        }
        spend(ago(3), 4_999, "Noise cancelling earbuds", "Tech related", "amazon", acc = creditAcc, hour = 23)
        spend(ago(26), 1_200, "Movie and popcorn", "Entertainment", acc = hdfc, hour = 21)

        // Friends: a dinner you paid and split, one they paid, something you bought for one of them.
        fun split(day: Long, rs: Int, note: String, c: String, with: List<String>, via: String? = null) {
            val (owed, shares) = TripSplitCodec.computeEqualShares(rupees(rs), with, includeSelf = true)
            rows.add(TransactionEntity(accountId = hdfc, categoryId = cat(c), type = TransactionType.EXPENSE, amountMinor = rupees(rs), dateEpochDay = day, createdAtMillis = at(day, 21), description = note, via = via, tripSplitWith = with.joinToString(","), tripOwedMinor = owed, tripSplitShares = TripSplitCodec.encodeShares(shares)))
        }
        split(ago(2), 2_400, "Dinner at Toit", "Eating out", listOf("Aarav", "Meera"))
        split(ago(9), 1_350, "Bowling", "Entertainment", listOf("Kabir", "Zoya"))
        split(ago(33), 3_200, "Concert tickets", "Entertainment", listOf("Meera", "Zoya", "Aarav"))
        rows.add(TransactionEntity(accountId = hdfc, categoryId = cat("Gifts"), type = TransactionType.EXPENSE, amountMinor = rupees(1_299), dateEpochDay = ago(5), createdAtMillis = at(ago(5), 18), description = "Birthday gift", via = "nykaa", tripSplitWith = "Zoya", tripOwedMinor = rupees(1_299), tripSplitShares = TripSplitCodec.encodeShares(mapOf("Zoya" to rupees(1_299)))))
        rows.add(TransactionEntity(accountId = hdfc, categoryId = cat("Eating out"), type = TransactionType.EXPENSE, amountMinor = rupees(450), dateEpochDay = ago(6), createdAtMillis = at(ago(6), 20), description = "Pizza", tripSplitWith = "Kabir", tripPaidBy = "Kabir", tripOwedMinor = rupees(450)))

        // The Goa trip: four friends, split four ways, one bill paid by Kabir.
        db.tripDao().insert(TripEntity(name = TRIP, startDateEpochDay = ago(24), endDateEpochDay = ago(20), membersCsv = "Aarav,Meera,Kabir", budgetMinor = rupees(40_000), notes = "Anjuna, Palolem and a lot of fish curry"))
        db.tripDao().insert(TripEntity(name = "Coorg weekend", startDateEpochDay = ago(-16), endDateEpochDay = ago(-18), membersCsv = "Zoya,Aarav", budgetMinor = rupees(15_000), savingsGoalMinor = rupees(5_000), savedMinor = rupees(2_000), savingsByEpochDay = ago(-17)))
        val goaMates = listOf("Aarav", "Meera", "Kabir")
        listOf(
            Triple(ago(24), 6_400, "Flights to Goa" to "indigo"),
            Triple(ago(24), 9_600, "Villa in Anjuna" to "airbnb"),
            Triple(ago(23), 2_800, "Scooter rentals" to null),
            Triple(ago(22), 3_600, "Seafood at Fisherman's Wharf" to null),
            Triple(ago(21), 1_800, "Club entry" to null),
        ).forEach { (day, rs, nv) ->
            val (owed, shares) = TripSplitCodec.computeEqualShares(rupees(rs), goaMates, includeSelf = true)
            rows.add(TransactionEntity(accountId = hdfc, categoryId = cat("Trip"), type = TransactionType.EXPENSE, amountMinor = rupees(rs), dateEpochDay = day, createdAtMillis = at(day, 15), description = nv.first, via = nv.second, tripTag = TRIP, tripSplitWith = goaMates.joinToString(","), tripOwedMinor = owed, tripSplitShares = TripSplitCodec.encodeShares(shares)))
        }
        rows.add(TransactionEntity(accountId = hdfc, categoryId = cat("Trip"), type = TransactionType.EXPENSE, amountMinor = rupees(900), dateEpochDay = ago(22), createdAtMillis = at(ago(22), 13), description = "Beach shack lunch", tripTag = TRIP, tripSplitWith = "Kabir", tripPaidBy = "Kabir", tripOwedMinor = rupees(900)))
        rows.add(TransactionEntity(accountId = cash, categoryId = cat("Trip"), type = TransactionType.EXPENSE, amountMinor = rupees(650), dateEpochDay = ago(21), createdAtMillis = at(ago(21), 17), description = "Cashew feni and souvenirs", tripTag = TRIP))
        db.transactionDao().insertAll(rows)

        val bills = db.recurringBillDao()
        bills.upsert(RecurringBillEntity(name = "Netflix", amountMinor = rupees(649), categoryId = cat("Entertainment"), accountId = hdfc, nextDueEpochDay = ago(-12), anchorDayOfMonth = LocalDate.ofEpochDay(ago(-12)).dayOfMonth))
        bills.upsert(RecurringBillEntity(name = "Spotify", amountMinor = rupees(119), categoryId = cat("Entertainment"), accountId = hdfc, nextDueEpochDay = ago(-3)))
        bills.upsert(RecurringBillEntity(name = "Rent", kind = RecurringBillKind.RECURRING_BILL, amountMinor = rupees(18_000), categoryId = cat("House"), accountId = hdfc, nextDueEpochDay = ago(-8)))
        bills.upsert(RecurringBillEntity(name = "Jio · 98•••••210", kind = RecurringBillKind.RECHARGE, amountMinor = rupees(349), categoryId = cat("Bills"), accountId = hdfc, nextDueEpochDay = ago(-4), lastPaidEpochDay = ago(24), rechargeOperator = "JIO", rechargeNumber = "9876543210", validityDays = 28, dataPerDay = "2 GB/day"))
        bills.upsert(RecurringBillEntity(name = "Tata Play", kind = RecurringBillKind.RECHARGE, amountMinor = rupees(1_050), categoryId = cat("Entertainment"), accountId = hdfc, nextDueEpochDay = ago(-61), lastPaidEpochDay = ago(29), rechargeOperator = "TATA_PLAY", rechargeNumber = "1234567890", validityDays = 90))
        bills.upsert(RecurringBillEntity(name = "Airtel postpaid", kind = RecurringBillKind.RECURRING_BILL, amountMinor = rupees(399), categoryId = cat("Communications"), accountId = hdfc, nextDueEpochDay = ago(-14)))
        bills.upsert(RecurringBillEntity(name = "Gym", kind = RecurringBillKind.RECURRING_BILL, amountMinor = rupees(4_500), billingCycle = BillingCycle.QUARTERLY, accountId = hdfc, nextDueEpochDay = ago(-40)))

        val inv = db.investmentDao()
        inv.upsert(InvestmentEntity(name = "Nifty 50 Index Fund", kind = InvestmentKind.MUTUAL_FUND, investedMinor = rupees(60_000), currentValueMinor = rupees(67_450), dateEpochDay = ago(360), sipAmountMinor = rupees(5_000), sipDay = 5, sipAccountId = hdfc, platform = "Groww"))
        inv.upsert(InvestmentEntity(name = "Parag Parikh Flexi Cap", kind = InvestmentKind.MUTUAL_FUND, investedMinor = rupees(30_000), currentValueMinor = rupees(34_100), dateEpochDay = ago(300), platform = "Zerodha Coin"))
        inv.upsert(InvestmentEntity(name = "Tata Motors", kind = InvestmentKind.STOCK, investedMinor = rupees(18_000), currentValueMinor = rupees(16_750), dateEpochDay = ago(120), platform = "Zerodha"))
        inv.upsert(InvestmentEntity(name = "Brightline Tech IPO", kind = InvestmentKind.OTHER, investedMinor = rupees(14_800), currentValueMinor = rupees(14_800), dateEpochDay = ago(2), ipoStatus = IpoStatus.APPLIED, ipoListingEpochDay = ago(-4), ipoAppliedMinor = rupees(14_800)))

        inv.upsert(InvestmentEntity(name = "SBI FD", kind = InvestmentKind.FIXED_DEPOSIT, investedMinor = rupees(1_00_000), currentValueMinor = rupees(1_00_000), dateEpochDay = ago(200), ratePercent = 7.0, maturityEpochDay = ago(200 - 730)))
        inv.upsert(InvestmentEntity(name = "Post office RD", kind = InvestmentKind.RECURRING_DEPOSIT, investedMinor = rupees(15_000), currentValueMinor = rupees(15_000), dateEpochDay = ago(95), ratePercent = 6.7, maturityEpochDay = ago(95 - 1826), sipAmountMinor = rupees(5_000), sipDay = 10, sipAccountId = sbi, sipLastEpochDay = ago(5)))
        inv.upsert(InvestmentEntity(name = "PPF account", kind = InvestmentKind.PPF, investedMinor = rupees(1_50_000), currentValueMinor = rupees(1_71_300), dateEpochDay = ago(900), ratePercent = 7.1, maturityEpochDay = ago(900 - 5479)))
        inv.upsert(InvestmentEntity(name = "SGB 2023 Series II", kind = InvestmentKind.GOLD, investedMinor = rupees(30_000), currentValueMinor = rupees(41_200), dateEpochDay = ago(500)))
        db.wishlistDao().upsert(WishlistItemEntity(title = "Kindle Paperwhite", storeName = "Amazon", priceMinor = rupees(14_999), createdAtEpochDay = ago(4)))
        db.wishlistDao().upsert(WishlistItemEntity(title = "Running shoes", storeName = "Decathlon", priceMinor = rupees(4_999), createdAtEpochDay = ago(10)))
        db.refundDao().upsert(RefundEntity(title = "Myntra return: shirt", amountMinor = rupees(1_299), expectedEpochDay = ago(-4)))

        val places = db.placeDao()
        val third = places.upsert(PlaceEntity(name = "Third Wave Coffee", kind = PlaceKind.CAFE, city = "Bengaluru", isFavourite = true))
        places.addVisit(PlaceVisitEntity(placeId = third, dateEpochDay = ago(3)))
        places.addVisit(PlaceVisitEntity(placeId = third, dateEpochDay = ago(10)))
        places.upsert(PlaceEntity(name = "Toit", kind = PlaceKind.FOOD, city = "Bengaluru", recommendedBy = "Aarav", isFavourite = true))
        places.upsert(PlaceEntity(name = "Dudhsagar Falls", kind = PlaceKind.SIGHT, city = "Goa", isBucket = true, recommendedBy = "Meera"))
        places.upsert(PlaceEntity(name = "Nandi Hills sunrise", kind = PlaceKind.SIGHT, city = "Bengaluru", isBucket = true))

        val watch = db.watchDao()
        watch.upsert(WatchItemEntity(title = "Panchayat", kind = WatchKind.SERIES, status = WatchStatus.STARTED, season = 3, episode = 5, whereTo = "Prime Video", touchedEpochDay = ago(1)))
        watch.upsert(WatchItemEntity(title = "Dune: Part Two", kind = WatchKind.MOVIE, recommendedBy = "Kabir", whereTo = "Netflix"))
        watch.upsert(WatchItemEntity(title = "The Psychology of Money", kind = WatchKind.BOOK, status = WatchStatus.FINISHED, rating = 5, finishedEpochDay = ago(30)))

        db.sideJobDao().upsert(SideJobEntity(client = "Café Mocha", work = "Menu and logo design", amountMinor = rupees(12_000), dueEpochDay = ago(-6)))
        db.sideJobDao().upsert(SideJobEntity(client = "Riya's startup", work = "Landing page", amountMinor = rupees(8_000), doneEpochDay = ago(12)))

        val todo = db.todoDao()
        val pack = todo.upsertList(TodoListEntity(name = "Coorg packing", emoji = "🎒", tripName = "Coorg weekend"))
        listOf("Rain jacket" to false, "Power bank" to true, "Trek shoes" to false, "Snacks for the drive" to false).forEachIndexed { i, (t, done) ->
            todo.upsertItem(TodoItemEntity(listId = pack, text = t, isDone = done, sortOrder = i))
        }
        val home = todo.upsertList(TodoListEntity(name = "Home", emoji = "🏠", sortOrder = 1))
        listOf("Fix the tap", "Buy a plant", "Return library book").forEachIndexed { i, t -> todo.upsertItem(TodoItemEntity(listId = home, text = t, sortOrder = i)) }
    }

    private fun tickets(): List<Ticket> {
        val now = System.currentTimeMillis()
        return listOf(
            Ticket(id = now, kind = TicketKind.TRAIN, title = "12613 Tippu Express", from = "KSR Bengaluru", fromCode = "SBC", to = "Mysuru Jn", toCode = "MYS", startDay = ago(-5), startMinute = 15 * 60, endDay = ago(-5), endMinute = 17 * 60 + 45, ref = "4521837690", refLabel = "PNR", seat = "C2 · 34", travelClass = "CC", passengers = listOf("You", "Zoya"), amountMinor = rupees(980), provider = "IRCTC", createdAtMillis = now),
            Ticket(id = now + 1, kind = TicketKind.EVENT, title = "Prateek Kuhad live", from = "Phoenix Marketcity", startDay = ago(-12), startMinute = 19 * 60, ref = "BMS8KX2Q", refLabel = "Booking ID", seat = "Gold · 2 tickets", amountMinor = rupees(3_200), provider = "BookMyShow", createdAtMillis = now + 1),
            Ticket(id = now + 2, kind = TicketKind.STAY, title = "Misty Hills Homestay", from = "Madikeri, Coorg", startDay = ago(-16), startMinute = 13 * 60, endDay = ago(-18), endMinute = 11 * 60, ref = "HMXQ2K9P", refLabel = "Confirmation", amountMinor = rupees(7_400), provider = "Airbnb", createdAtMillis = now + 2),
            Ticket(id = now + 3, kind = TicketKind.FLIGHT, title = "IndiGo 6E 6213", from = "Bengaluru", fromCode = "BLR", to = "Goa (Mopa)", toCode = "GOX", startDay = ago(24), startMinute = 7 * 60 + 40, endDay = ago(24), endMinute = 8 * 60 + 55, ref = "K7QZ2M", refLabel = "PNR", seat = "14C", passengers = listOf("You", "Aarav", "Meera", "Kabir"), amountMinor = rupees(6_400), provider = "IndiGo", createdAtMillis = now + 3),
        )
    }

    private fun onMe(): List<OnMeItem> {
        val now = System.currentTimeMillis()
        return listOf(
            OnMeItem(id = now, what = "Send Aarav the Goa photos", who = "Aarav", dueDay = today, createdAtMillis = now),
            OnMeItem(id = now + 1, what = "Pay the electricity bill", dueDay = today, dueMinute = 18 * 60, createdAtMillis = now + 1),
            OnMeItem(id = now + 2, what = "Book the cab for Coorg", who = "Zoya", dueDay = ago(-2), createdAtMillis = now + 2),
            OnMeItem(id = now + 3, what = "Return my charger", who = "Kabir", way = OnMeWay.ON_THEM, followUpDay = ago(-1), createdAtMillis = now + 3),
            OnMeItem(id = now + 4, what = "Submit the reimbursement form", state = OnMeState.WAITING, followUpDay = ago(-3), createdAtMillis = now + 4),
        )
    }
}
