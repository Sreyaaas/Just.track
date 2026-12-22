package com.justtrack.app.ui

import com.justtrack.app.domain.with
import android.app.Application
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RefundEntity
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.WatchStatus
import com.justtrack.app.data.local.PlaceKind
import com.justtrack.app.data.local.PlaceVisitEntity
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.moveInvestmentMoney
import com.justtrack.app.data.saveCreditCard
import com.justtrack.app.data.startInvestment
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CardMoveEntity
import com.justtrack.app.data.local.CardMoveKind
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.CouponKind
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.getInstance
import java.time.LocalDate

/** A believable month for someone made up. Nothing here comes from a real person. */
internal object SampleData {
    suspend fun fill(app: Application) {
        TrackerRepository(app).ensureSeeded()
        val db = JustTrackDatabase.getInstance(app)
        val account = db.accountDao().getAll().first().id
        val categories = db.categoryDao().getAll().associateBy { it.name }
        val today = LocalDate.now()
        val month = today.withDayOfMonth(1)

        suspend fun add(
            type: TransactionType, category: String, rupees: Int, day: LocalDate, note: String,
            trip: String? = null, shares: Map<String, Int> = emptyMap(), paidBy: String? = null, mine: Int = 0, via: String? = null,
        ) {
            if (day.isAfter(today)) return
            db.transactionDao().insert(
                TransactionEntity(
                    accountId = account,
                    categoryId = categories[category]?.id,
                    type = type,
                    amountMinor = rupees * 100L,
                    dateEpochDay = day.toEpochDay(),
                    createdAtMillis = day.toEpochDay() * 86_400_000L + 36_000_000L + rupees,
                    description = note,
                    via = via,
                    tripTag = trip,
                    tripPaidBy = paidBy,
                    tripSplitWith = shares.keys.joinToString(",").ifEmpty { paidBy },
                    tripOwedMinor = (if (paidBy == null) shares.values.sum() else mine) * 100L,
                    tripSplitShares = if (shares.isEmpty()) null else com.justtrack.app.domain.TripSplitCodec.encodeShares(shares.mapValues { it.value * 100L }),
                ),
            )
        }
        val expense = TransactionType.EXPENSE
        val habits = listOf("Food" to "Lunch", "Transport" to "Metro", "Food" to "Chai", "Petrol" to "Petrol", "Food" to "Groceries", "Entertainment" to "Movie", "Sports" to "Badminton court", "Health" to "Pharmacy")
        val amounts = listOf(160, 60, 20, 600, 740, 350, 250, 180)
        for (back in 0..5) {
            val start = month.minusMonths(back.toLong())
            add(TransactionType.INCOME, "Salary", 52_000, start, "Salary")
            add(expense, "House", 12_000, start, "Rent")
            for (d in 0 until start.lengthOfMonth()) {
                val i = (d * 5 + back * 3) % habits.size
                add(expense, habits[i].first, amounts[i] + (d * 37 + back * 53) % 90, start.plusDays(d.toLong()), habits[i].second)
                if (d % 3 == 0) add(expense, "Food", 90 + d * 11, start.plusDays(d.toLong()), "Dinner")
            }
        }
        val spiti = today.minusDays(9)
        db.tripDao().insert(TripEntity(name = "Spiti", startDateEpochDay = spiti.toEpochDay(), endDateEpochDay = spiti.plusDays(5).toEpochDay(), membersCsv = "Asha,Ravi,Meera", budgetMinor = 25_000_00))
        db.tripDao().insert(TripEntity(name = "Goa", startDateEpochDay = today.plusDays(40).toEpochDay(), endDateEpochDay = today.plusDays(44).toEpochDay(), membersCsv = "Asha,Dev", savingsGoalMinor = 18_000_00, savedMinor = 7_500_00))
        add(expense, "Transport", 4_800, spiti, "Cab from Manali", "Spiti", mapOf("Asha" to 1_200, "Ravi" to 1_200, "Meera" to 1_200))
        add(expense, "House", 3_600, spiti.plusDays(1), "Homestay in Kaza", "Spiti", mapOf("Asha" to 900, "Ravi" to 900, "Meera" to 900))
        add(expense, "Food", 1_240, spiti.plusDays(2), "Dinner at Kaza", "Spiti", mapOf("Asha" to 310, "Ravi" to 310, "Meera" to 310), via = "swiggy")
        add(expense, "Transport", 6_000, spiti.plusDays(3), "Jeep to Chandratal", "Spiti", mapOf("Asha" to 1_500, "Ravi" to 1_500, "Meera" to 1_500), "Ravi", 1_500)
        add(expense, "Entertainment", 1_400, spiti.plusDays(4), "Pottery class", "Spiti", mapOf("Asha" to 700, "Meera" to 700), "Asha")
        add(expense, "Food", 880, spiti.plusDays(4), "Lunch at Losar", "Spiti", paidBy = "Meera", mine = 220, via = "zomato")
        add(expense, "Food", 320, spiti.plusDays(5), "Chai and momos", "Spiti", paidBy = "Asha", mine = 80)

        add(expense, "Food", 1_860, today.minusDays(3), "Biryani night", shares = mapOf("Swedha" to 620, "Arjun" to 620))
        add(expense, "Entertainment", 900, today.minusDays(1), "Movie tickets", shares = mapOf("Swedha" to 450))

        suspend fun bill(name: String, rupees: Int, inDays: Long) = db.recurringBillDao().upsert(
            RecurringBillEntity(name = name, amountMinor = rupees * 100L, accountId = account, nextDueEpochDay = today.plusDays(inDays).toEpochDay()),
        )
        bill("Netflix", 199, 2)
        bill("Spotify", 119, 6)
        bill("iCloud+", 75, 11)
        bill("Wi-Fi", 590, 15)
        db.recurringBillDao().upsert(RecurringBillEntity(name = "Prime Video", amountMinor = 299_00, accountId = account, nextDueEpochDay = today.plusDays(1).toEpochDay(), isTrial = true))
        db.refundDao().upsert(RefundEntity(title = "Shoes from Myntra", amountMinor = 2_499_00, expectedEpochDay = today.minusDays(2).toEpochDay()))

        val metro = db.cardDao().upsert(CardEntity(name = "Metro card", design = "BHARAT_YATRA", kind = CardKind.METRO, words = "metro", lowMinor = 100_00))
        db.cardDao().addMove(CardMoveEntity(cardId = metro, kind = CardMoveKind.TOP_UP, amountMinor = 500_00, dateEpochDay = today.minusDays(9).toEpochDay()))
        db.transactionDao().getAll().filter { it.description == "Metro" && it.dateEpochDay > today.minusDays(40).toEpochDay() }.take(3)
            .forEach { db.cardDao().payWith(it.id, metro); db.transactionDao().setStops(it.id, "bengaluru:majestic", "bengaluru:indiranagar") }
        val tag = db.cardDao().upsert(CardEntity(name = "FASTag", kind = CardKind.FASTAG, words = "toll", lowMinor = 200_00))
        db.cardDao().addMove(CardMoveEntity(cardId = tag, kind = CardMoveKind.TOP_UP, amountMinor = 85_00, dateEpochDay = today.minusDays(3).toEpochDay()))
        val swiggy = TrackerRepository(app).saveCreditCard(
            CardEntity(name = "Swiggy Ornge", kind = CardKind.CREDIT, limitMinor = 150_000_00, billDay = 14, dueDay = 3, tip = "Cashback on Swiggy orders", feeMinor = 500_00, feeEpochDay = today.plusDays(120).toEpochDay(), feeWaivedAtMinor = 200_000_00),
            owedMinor = 12_270_00,
        )
        TrackerRepository(app).saveTransaction(accountId = db.cardDao().getAll().single { it.id == swiggy }.accountId!!, categoryId = null, type = TransactionType.EXPENSE, amountMinor = 438_00, dateEpochDay = java.time.LocalDate.now().toEpochDay(), description = "Swiggy dinner")
        db.cardDao().upsert(CardEntity(name = "Amazon Pay ICICI", kind = CardKind.BANK, words = "amazon", tip = "5% back on Amazon"))
        db.cardDao().upsertCoupon(CouponEntity(title = "20% off shoes", store = "Myntra", code = "STEP20", expiryEpochDay = today.plusDays(2).toEpochDay()))
        db.cardDao().upsertCoupon(CouponEntity(title = "Birthday voucher", kind = CouponKind.VOUCHER, store = "Crossword", valueMinor = 500_00, expiryEpochDay = today.plusDays(40).toEpochDay()))

        Feature.entries.forEach { AppPreferences(app).setFeatureShown(it, true) }
        val cafe = db.placeDao().upsert(PlaceEntity(name = "Blue Tokai", kind = PlaceKind.CAFE, city = "Bengaluru", isDone = true, isFavourite = true, note = "Get the cold brew"))
        listOf(4L, 11L, 25L).forEach { db.placeDao().addVisit(PlaceVisitEntity(placeId = cafe, dateEpochDay = today.minusDays(it).toEpochDay())) }
        db.placeDao().upsert(PlaceEntity(name = "Naru Noodle Bar", kind = PlaceKind.FOOD, city = "Bengaluru", recommendedBy = "Asha", note = "Book on Monday at 8 pm").with(com.justtrack.app.domain.PlaceFacts(area = "Shanthala Nagar", cost = "₹1,800 for two", mustTry = "Tonkotsu ramen, karaage", bestTime = "Weekday lunch", hours = "12:30 to 10:30 PM", vibe = "tiny, loud, warm", why = "An eight-seat ramen counter that sells out within minutes.", tip = "Bookings open on Monday night and go fast", planDay = today.plusDays(1).toEpochDay())))
        db.placeDao().upsert(PlaceEntity(name = "Subko Coffee", kind = PlaceKind.CAFE, city = "Bengaluru").with(com.justtrack.app.domain.PlaceFacts(area = "Indiranagar", cost = "₹900 for two", mustTry = "Pour over, sourdough croissant")))
        db.placeDao().upsert(PlaceEntity(name = "Champaca Bookstore", kind = PlaceKind.SHOP, city = "Bengaluru").with(com.justtrack.app.domain.PlaceFacts(area = "Vasanth Nagar", mustTry = "The café on the terrace")))
        db.placeDao().upsert(PlaceEntity(name = "Key Monastery", city = "Spiti", url = "https://www.instagram.com/reel/abc").with(com.justtrack.app.domain.PlaceFacts(area = "Kaza", cost = "Free", bestTime = "Early morning")))
        db.placeDao().upsert(PlaceEntity(name = "Cafe Piti", kind = PlaceKind.CAFE, city = "Spiti", isDone = true))
        db.placeDao().upsert(PlaceEntity(name = "See the northern lights", kind = PlaceKind.THING, city = "Tromsø", isBucket = true))
        db.placeDao().upsert(PlaceEntity(name = "Scuba dive", kind = PlaceKind.THING, city = "Havelock", isBucket = true, isDone = true))

        val old = System.currentTimeMillis() - 90L * 86_400_000
        fun ago(days: Long) = today.minusDays(days).toEpochDay()
        listOf(
            WatchItemEntity(title = "Past Lives", recommendedBy = "Meera", whereTo = "Prime Video"),
            WatchItemEntity(title = "Project Hail Mary", kind = WatchKind.BOOK),
            WatchItemEntity(title = "Arrival", year = 2016, runtimeMinutes = 116, language = "English", ageRating = "U/A 13+", creator = "Denis Villeneuve", genres = "Sci-fi, Drama", vibe = "quiet, tense, moving", castNames = "Amy Adams, Jeremy Renner, Forest Whitaker", synopsis = "Twelve ships land around the world. A linguist has days to learn how to talk to them before someone fires.", scores = "IMDb 7.9 · Rotten Tomatoes 94%", similar = "Dune: Part Two, Interstellar, Contact", awards = "Oscar for sound editing", trivia = "Hook: First contact, except the hero is a translator.\nFor you: You gave Dune five stars. Same director, slower and sadder.\nBest watched: Alone, late, no phone\nSkip if: You want battles\nAfter credits: No\nFun fact: A real language was drawn for the film.", recommendedBy = "Meera", whereTo = "Netflix"),
            WatchItemEntity(title = "Severance", kind = WatchKind.SERIES, seasonLengths = "9,10", status = WatchStatus.STARTED, season = 2, episode = 4, whereTo = "Apple TV", touchedEpochDay = ago(1)),
            WatchItemEntity(title = "Hades II", kind = WatchKind.GAME, status = WatchStatus.STARTED, whereTo = "Steam", touchedEpochDay = ago(6)),
            WatchItemEntity(title = "Dune: Part Two", status = WatchStatus.FINISHED, rating = 5, whereTo = "Netflix", finishedEpochDay = ago(20), touchedEpochDay = ago(20), createdAtMillis = old),
            WatchItemEntity(title = "Dark", kind = WatchKind.SERIES, status = WatchStatus.FINISHED, rating = 4, whereTo = "Netflix", finishedEpochDay = ago(40), touchedEpochDay = ago(40), createdAtMillis = old),
        ).forEach { db.watchDao().upsert(it) }

        val logo = db.sideJobDao().upsert(SideJobEntity(client = "Studio Kite", work = "Logo design", amountMinor = 18_000_00, dueEpochDay = ago(2), doneEpochDay = ago(9)).with(com.justtrack.app.domain.JobFacts(workedMinutes = 900)))
        db.sideJobDao().upsert(SideJobEntity(client = "Farah", work = "Wedding photos", amountMinor = 25_000_00, dueEpochDay = ago(-12)).with(com.justtrack.app.domain.JobFacts(workedMinutes = 740, clockSinceMillis = System.currentTimeMillis() - 25 * 60_000L)))
        val website = db.sideJobDao().upsert(SideJobEntity(client = "Studio Kite", work = "Website text", amountMinor = 6_000_00, doneEpochDay = ago(30)))
        suspend fun logged(type: TransactionType, amount: Long, note: String, day: Long, job: Long) = db.transactionDao().insert(
            TransactionEntity(accountId = account, type = type, amountMinor = amount, currency = "INR", dateEpochDay = day, description = note, jobId = job),
        )
        logged(TransactionType.INCOME, 8_000_00, "Logo, first half", ago(9), logo)
        logged(TransactionType.INCOME, 6_000_00, "Website text", ago(25), website)
        logged(TransactionType.EXPENSE, 900_00, "Font licence", ago(14), logo)

        val repository = TrackerRepository(app)
        val fund = repository.startInvestment(
            InvestmentEntity(name = "Nifty 50 index", kind = InvestmentKind.MUTUAL_FUND, investedMinor = 40_000_00, currentValueMinor = 43_200_00, dateEpochDay = today.minusMonths(5).toEpochDay()), null,
        )
        repository.moveInvestmentMoney(fund, 5_000_00, account, today.minusMonths(1).toEpochDay())
        repository.moveInvestmentMoney(fund, 5_000_00, account, today.toEpochDay())
        repository.startInvestment(
            InvestmentEntity(name = "Tata Motors", kind = InvestmentKind.STOCK, investedMinor = 12_000_00, currentValueMinor = 11_050_00, dateEpochDay = today.minusMonths(3).toEpochDay()), null,
        )
        db.wishlistDao().upsert(WishlistItemEntity(title = "Noise cancelling headphones", storeName = "Amazon", url = "https://amazon.in/dp/1", priceMinor = 7_999_00, coolDownDays = 2, createdAtEpochDay = today.minusDays(6).toEpochDay()))
        db.wishlistDao().upsert(WishlistItemEntity(title = "Trekking shoes", storeName = "Decathlon", url = "https://decathlon.in/1", priceMinor = 3_499_00, coolDownDays = 1, createdAtEpochDay = today.minusDays(2).toEpochDay()))

        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val tomorrow = today.plusDays(1).atTime(10, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        listOf(
            SavedChatEntity(title = "Spiti in five days, without rushing", url = "https://chatgpt.com/share/1", notes = "Check the Kunzum pass dates", isPinned = true, createdAtMillis = now - 2 * day, remindAtMillis = tomorrow),
            SavedChatEntity(title = "Explain my salary slip", url = "https://claude.ai/share/2", createdAtMillis = now),
            SavedChatEntity(title = "Index funds vs fixed deposits", url = "https://gemini.google.com/share/3", notes = "Compare after tax", createdAtMillis = now - day),
            SavedChatEntity(title = "Meal plan for two, ₹4,000 a month", url = "https://chat.deepseek.com/share/4", createdAtMillis = now - 3 * day),
            SavedChatEntity(title = "Shorten my resume to one page", url = "https://www.kimi.com/share/5", createdAtMillis = now - 5 * day),
            SavedChatEntity(title = "Best phone under ₹25,000", url = "https://www.perplexity.ai/search/6", createdAtMillis = now - 8 * day),
            SavedChatEntity(title = "Grok on the new tax slabs", url = "https://grok.com/share/7", createdAtMillis = now - 12 * day),
        ).forEach { db.savedChatDao().upsert(it) }
    }
}
