package com.justtrack.app.domain

import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceKind
import com.justtrack.app.data.local.PlaceVisitEntity
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.WatchStatus
import com.justtrack.app.domain.SharedLinks.Goes
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionsTest {
    private val today = LocalDate(2026, 12, 11).toEpochDay()

    private fun row(
        note: String, amount: Long, day: Long = today, card: Long? = null, job: Long? = null,
        type: TransactionType = TransactionType.EXPENSE, paidBy: String? = null, settled: Long = 0L, currency: String = "INR",
    ) = TransactionDetailRow(
        id = 1, accountId = 1, accountName = "Cash", categoryId = 1, categoryName = "Transport", categoryIconKey = null, categoryColorHex = null,
        type = type, transferAccountId = null, transferAccountName = null, amountMinor = amount, currency = currency,
        dateEpochDay = day, createdAtMillis = day, description = note, tripPaidBy = paidBy, tripSettledMinor = settled, cardId = card, jobId = job,
    )

    private val metro = Cards.WithBalance(CardEntity(id = 1, name = "Namma Metro", kind = CardKind.METRO, words = "metro", lowMinor = 5_000), 12_000)
    private val transport = Cards.WithBalance(CardEntity(id = 2, name = "Bus pass", kind = CardKind.WALLET, words = "", categoryId = 7), 500)
    private val amazon = Cards.WithBalance(CardEntity(id = 3, name = "Amazon ICICI", kind = CardKind.BANK, words = "amazon", tip = "5% back"), 0)

    @Test
    fun `the metro card is offered on metro rides only`() {
        val cards = listOf(transport, metro, amazon)
        assertEquals(metro, Cards.toPayWith(cards, "Metro to Majestic", 7, "INR"))
        assertEquals(transport, Cards.toPayWith(cards, "Bus", 7, "INR"))
        assertNull(Cards.toPayWith(cards, "Petrol", 3, "INR"))
        assertNull(Cards.toPayWith(cards, "metropolis book", 3, "INR"))
        assertNull(Cards.toPayWith(cards, "metro", 3, "USD"))
        assertNull(Cards.toPayWith(cards, "amazon order", 3, "INR"))
        assertEquals(amazon.card, Cards.toRemember(cards, "Amazon order", 3))
        assertFalse(metro.isLow)
        assertTrue(metro.copy(balanceMinor = 4_999).isLow)
    }

    @Test
    fun `the box stays the way it was left`() {
        assertFalse(Cards.usedLastTime(metro.card, emptyList()))
        assertTrue(Cards.usedLastTime(metro.card, listOf(row("Metro", 100, today - 1), row("Metro", 100, today, card = 1), row("Lunch", 100, today + 1))))
        assertFalse(Cards.usedLastTime(metro.card, listOf(row("Metro", 100, today - 1, card = 1), row("Metro", 100, today))))
    }

    @Test
    fun `a card pays the whole price of a split, and nothing when a friend paid`() {
        assertEquals(30_000, Cards.takenBy(row("Metro", 20_000, card = 1, settled = 10_000)))
        assertEquals(0, Cards.takenBy(row("Metro", 20_000, card = 1, paidBy = "Asha")))
    }

    @Test
    fun `coupons turn up for their shop until they run out`() {
        val live = CouponEntity(id = 1, title = "10% off", store = "Myntra", expiryEpochDay = today)
        val gone = live.copy(id = 2, expiryEpochDay = today - 1)
        val used = live.copy(id = 3, usedEpochDay = today)
        assertEquals(listOf(live), Cards.couponsFor(listOf(live, gone, used, live.copy(id = 4, store = "")), "myntra shoes", today))
        assertTrue(Cards.couponsFor(listOf(live), "Shoes", today).isEmpty())
    }

    @Test
    fun `visits are days, from notes and by hand`() {
        val place = PlaceEntity(id = 5, name = "Blue Tokai")
        val rows = listOf(
            row("Blue Tokai", 40_000, today - 9), row("cake at blue tokai", 20_000, today - 9), row("Blue Tokai", 30_000, today - 2), row("Tokai", 999, today),
            row("Blue Tokai", 1_000, today, currency = "USD"),
        )
        val visits = listOf(PlaceVisitEntity(placeId = 5, dateEpochDay = today - 2), PlaceVisitEntity(placeId = 5, dateEpochDay = today - 1), PlaceVisitEntity(placeId = 6, dateEpochDay = today))
        assertEquals(PlaceStats(visits = 3, lastEpochDay = today - 1, spentMinor = 90_000, perVisitMinor = 45_000), Places.stats(place, visits, rows, "INR"))
        assertEquals(PlaceStats(0, null, 0, 0), Places.stats(place.copy(id = 9, name = "Hampi"), visits, rows, "INR"))
    }

    @Test
    fun `saved places show up in trips to their city`() {
        val goa = PlaceEntity(name = "Thalassa", city = "Goa")
        assertEquals(listOf(goa), Places.forTrip(listOf(goa, goa.copy(city = ""), goa.copy(city = "Pune")), "Goa with college", ""))
        assertEquals(listOf(goa), Places.forTrip(listOf(goa), "New year", "Goa, then Gokarna"))
    }

    @Test
    fun `links go to the right section`() {
        mapOf(
            "https://maps.app.goo.gl/AbC" to Goes.PLACES,
            "https://www.google.com/maps/place/X" to Goes.PLACES,
            "https://www.instagram.com/reel/abc/?igsh=1" to Goes.PLACES,
            "https://www.netflix.com/title/81" to Goes.WATCHLIST,
            "https://www.imdb.com/title/tt1/" to Goes.WATCHLIST,
            "https://boxd.it/abc" to Goes.WATCHLIST,
            "https://www.jiohotstar.com/in/movies/x/123" to Goes.WATCHLIST,
            "https://netflix.app.link/AbC" to Goes.WATCHLIST,
            "https://www.amazon.in/gp/video/detail/B0" to Goes.WATCHLIST,
            "Inception (2010) https://share.google/AbC" to Goes.WATCHLIST,
            "Dune trailer https://youtu.be/abc" to Goes.WATCHLIST,
            "https://youtu.be/abc" to null,
            "Movie screen protector film https://www.amazon.in/dp/B1" to null,
            "https://www.amazon.in/dp/B0" to null,
            "https://www.google.com/search?q=maps" to null,
            "https://notinstagram.com/x" to null,
            "just words" to null,
        ).forEach { (link, goes) -> assertEquals(link, goes, SharedLinks.sectionFor("Look $link")) }
    }

    @Test
    fun `recommending a title says what you thought and keeps the link`() {
        val film = WatchItemEntity(title = " Past  Lives ", kind = WatchKind.MOVIE, status = WatchStatus.FINISHED, rating = 5, whereTo = "Netflix", url = "https://www.netflix.com/title/81")
        assertEquals("Watch Past Lives (Netflix), 5★ from me.\nhttps://www.netflix.com/title/81", Watchlist.recommendText(film))
        assertEquals("Watch Past Lives. I finished it, worth it.", Watchlist.recommendText(film.copy(rating = 0, whereTo = "", url = "")))
        val show = WatchItemEntity(title = "Severance", kind = WatchKind.SERIES, status = WatchStatus.STARTED, season = 2, episode = 4)
        assertEquals("I'm watching Severance, on S2 E4. You should start it.", Watchlist.recommendText(show))
        assertEquals("Read Dune, 4★ from me.", Watchlist.recommendText(WatchItemEntity(title = "Dune", kind = WatchKind.BOOK, status = WatchStatus.FINISHED, rating = 4)))
    }

    @Test
    fun `every recommend tone names the title, keeps the link and never fails`() {
        val film = WatchItemEntity(title = "Past Lives", kind = WatchKind.MOVIE, status = WatchStatus.FINISHED, rating = 5, whereTo = "Netflix", url = "https://nf.lx/1")
        RecommendMessages.Tone.entries.forEach { tone ->
            (-3..30).forEach { pick ->
                val text = RecommendMessages.message(film, tone, pick)
                assertTrue("$tone $pick", "Past Lives" in text)
                assertTrue("$tone $pick", text.endsWith("\nhttps://nf.lx/1"))
            }
        }
        assertEquals(Watchlist.recommendText(film), RecommendMessages.message(film, RecommendMessages.Tone.SIMPLE, 0))
    }

    @Test
    fun `the same title twice is caught, whatever the spelling of spaces and case`() {
        val dune = com.justtrack.app.data.local.WatchItemEntity(id = 4, title = "Dune: Part Two", kind = com.justtrack.app.data.local.WatchKind.MOVIE)
        val list = listOf(dune)
        assertEquals(dune, Watchlist.sameTitle(list, "  dune part   two ", com.justtrack.app.data.local.WatchKind.MOVIE))
        assertEquals(null, Watchlist.sameTitle(list, "Dune Part Two", com.justtrack.app.data.local.WatchKind.SERIES))
        assertEquals(null, Watchlist.sameTitle(list, "Dune: Part Two", com.justtrack.app.data.local.WatchKind.MOVIE, except = 4))
        assertEquals(null, Watchlist.sameTitle(list, "  ", com.justtrack.app.data.local.WatchKind.MOVIE))
        assertEquals("A B", Watchlist.cleanTitle("  A \n  B "))
        assertEquals(120, Watchlist.cleanTitle("x".repeat(500)).length)
    }

    @Test
    fun `a film shared from Google keeps a clean title and where it streams`() {
        val got = SharedLinks.read("Inception (2010) - Google Search\nStreaming on Netflix\nhttps://share.google/AbC")
        assertEquals("Inception", got.title)
        assertEquals("Netflix", got.service)
        assertEquals(com.justtrack.app.data.local.WatchKind.MOVIE, SharedLinks.read("Inception (2010 film) https://g.co/kgs/x").watchKind)
    }

    @Test
    fun `a place from Maps keeps its name, address and city`() {
        val got = SharedLinks.read("Blue Tokai Coffee Roasters\n100 Feet Rd, Indiranagar, Bengaluru, Karnataka 560038\nhttps://maps.app.goo.gl/AbC")
        assertEquals("Blue Tokai Coffee Roasters", got.title)
        assertEquals("Bengaluru", got.city)
        assertEquals("https://maps.app.goo.gl/AbC", got.url)
        assertEquals("Café Azzure", SharedLinks.read("https://www.google.com/maps/place/Caf%C3%A9+Azzure/@12.9,77.6,17z").title)
    }

    @Test
    fun `an Instagram link on its own leaves the name to you`() {
        val got = SharedLinks.read("https://www.instagram.com/reel/DKabc123/?igsh=xyz")
        assertEquals("", got.title)
        assertEquals("https://www.instagram.com/reel/DKabc123/?igsh=xyz", got.url)
        assertEquals("", SharedLinks.read("Check out this reel by @foodie https://www.instagram.com/reel/DKabc123/").title)
    }

    @Test
    fun `film and book links keep the title and where it's on`() {
        val netflix = SharedLinks.read("Check out \"Past Lives\" on Netflix https://www.netflix.com/title/81")
        assertEquals("Past Lives", netflix.title)
        assertEquals("Netflix", netflix.service)
        assertEquals("Dune", SharedLinks.read("Watch Dune on Prime Video https://www.primevideo.com/detail/0ABC").title)
        val series = SharedLinks.read("Check out 'Severance' Season 2 on Apple TV https://tv.apple.com/show/1")
        assertEquals("Severance", series.title)
        assertEquals(WatchKind.SERIES, series.watchKind)
        val film = SharedLinks.read("https://letterboxd.com/film/past-lives/")
        assertEquals("Past lives", film.title)
        assertEquals(WatchKind.MOVIE, film.watchKind)
        assertEquals("", SharedLinks.read("https://www.netflix.com/title/81767635").title)
        assertEquals(WatchKind.BOOK, SharedLinks.read("https://www.goodreads.com/book/show/44767458-dune").watchKind)
        assertEquals("Dune", SharedLinks.read("https://www.goodreads.com/book/show/44767458-dune").title)
        assertEquals("The Godfather", SharedLinks.read("The Godfather (1972) https://www.imdb.com/title/tt0068646/").title)
        assertEquals(PlaceKind.STAY, SharedLinks.read("Cabin https://www.airbnb.co.in/rooms/1").placeKind)
    }

    private val start = LocalDate(2026, 9, 1).toEpochDay()
    private fun millis(day: Long) = day * 86_400_000L + 43_200_000L

    @Test
    fun `what each title cost, and what's going unused`() {
        val old = WatchItemEntity(title = "Dune", whereTo = "Netflix", status = WatchStatus.FINISHED, finishedEpochDay = today - 5, touchedEpochDay = today - 5, createdAtMillis = millis(start))
        val items = listOf(old, old.copy(title = "Dark", finishedEpochDay = today - 60), old.copy(title = "Older", finishedEpochDay = today - 95, touchedEpochDay = today - 95))
        fun bill(id: Long, name: String, created: Long = start) = RecurringBillEntity(id = id, name = name, amountMinor = 60_000, nextDueEpochDay = today, createdAtMillis = millis(created))
        val use = Watchlist.services(items, listOf(bill(1, "Netflix Premium"), bill(2, "Prime Video"), bill(3, "iCloud+"), bill(4, "Hotstar", today - 10), bill(5, "SonyLIV").copy(isTrial = true)), today).associateBy { it.name }
        assertEquals(setOf("Netflix Premium", "Prime Video", "Hotstar"), use.keys)
        assertEquals(2, use.getValue("Netflix Premium").finished)
        assertEquals(90_000L, use.getValue("Netflix Premium").perTitleMinor)
        assertFalse(use.getValue("Netflix Premium").isIdle)
        assertTrue(use.getValue("Prime Video").isIdle)
        assertFalse("too new to say", use.getValue("Hotstar").isIdle)
        assertTrue(Watchlist.services(emptyList(), listOf(bill(1, "Netflix")), today).isEmpty())
    }

    @Test
    fun `episodes move on and finishing keeps the rating`() {
        val item = WatchItemEntity(title = "Severance", kind = WatchKind.SERIES, season = 2, episode = 3)
        val next = Watchlist.nextEpisode(item, today)
        assertEquals("S2 E4", Watchlist.progress(next))
        assertEquals(WatchStatus.STARTED, next.status)
        assertEquals(4, Watchlist.finish(next, 4, today).rating)
    }

    @Test
    fun `jobs are paid by the income logged for them`() {
        val logo = SideJobEntity(id = 1, client = "Asha", work = "Logo", amountMinor = 500_000, dueEpochDay = today - 1)
        val site = SideJobEntity(id = 2, client = "asha ", work = "Site", amountMinor = 1_000_000, doneEpochDay = today)
        val rows = listOf(
            row("Logo", 500_000, job = 1, type = TransactionType.INCOME),
            row("Advance", 400_000, today - 400, job = 2, type = TransactionType.INCOME),
            row("Font", 50_000, job = 2),
            row("Salary", 9_000_000, type = TransactionType.INCOME),
        )
        val jobs = SideJobs.build(listOf(logo, site, logo.copy(id = 3, client = "Ravi")), rows)
        assertEquals(listOf(SideJob.Stage.PAID, SideJob.Stage.WAITING, SideJob.Stage.WORKING), jobs.map { it.stage })
        assertEquals(600_000, jobs[1].leftMinor)
        assertEquals(350_000, jobs[1].profitMinor)
        assertEquals(listOf(false, false, true), jobs.map { it.isLate(today) })
        assertEquals(listOf(SideJobs.Earned("Asha", 900_000, 50_000)), SideJobs.byClient(jobs))
        assertEquals(listOf("2026" to 450_000L, "2025" to 400_000L), SideJobs.byYear(jobs).map { it.label to it.profitMinor })
    }
}
