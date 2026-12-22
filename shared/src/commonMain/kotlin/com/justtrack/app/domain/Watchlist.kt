package com.justtrack.app.domain

import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RecurringBillKind
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.WatchStatus

/** What a subscription gave you, going by the watchlist. */
data class ServiceUse(
    val billId: Long,
    val name: String,
    val currency: String,
    val monthlyMinor: Long,
    /** Finished in the last three months. */
    val finished: Int,
    /** Null when nothing was finished. */
    val perTitleMinor: Long?,
    /** The last day anything on it was watched; null if never. */
    val lastUsedEpochDay: Long?,
    /** Nothing from it for two months. */
    val isIdle: Boolean,
)

object Watchlist {
    const val IDLE_DAYS = 60
    private const val WINDOW_DAYS = 90

    private val streaming = listOf("netflix", "prime", "hotstar", "sonyliv", "zee5", "apple tv", "crunchyroll", "mubi", "kindle", "audible", "game pass", "playstation plus")

    fun isStreaming(name: String): Boolean = streaming.any { it in name.lowercase() }

    private fun plain(name: String) = name.lowercase().filter { it.isLetterOrDigit() }

    fun sameService(a: String, b: String): Boolean {
        val x = plain(a)
        val y = plain(b)
        return x.length > 2 && y.length > 2 && (x in y || y in x)
    }

    /** Every active subscription that the watchlist says something about. */
    fun services(items: List<WatchItemEntity>, bills: List<RecurringBillEntity>, today: Long): List<ServiceUse> {
        // Until the list is two months old, an unused service may just not have been written down.
        val since = items.minOfOrNull { localDateOfMillis(it.createdAtMillis).toEpochDay() } ?: return emptyList()
        return bills.filter { it.isActive && !it.isTrial && it.kind == RecurringBillKind.SUBSCRIPTION }.mapNotNull { bill ->
            val mine = items.filter { sameService(it.whereTo, bill.name) }
            if (mine.isEmpty() && !isStreaming(bill.name)) return@mapNotNull null
            val monthly = monthly(bill)
            val finished = mine.count { it.status == WatchStatus.FINISHED && (it.finishedEpochDay ?: 0L) in (today - WINDOW_DAYS + 1)..today }
            val months = ((today - since) / 30 + 1).coerceIn(1, 3)
            val last = mine.mapNotNull { it.touchedEpochDay ?: it.finishedEpochDay }.maxOrNull()
            ServiceUse(
                billId = bill.id,
                name = bill.name,
                currency = bill.currency,
                monthlyMinor = monthly,
                finished = finished,
                perTitleMinor = if (finished == 0) null else monthly * months / finished,
                lastUsedEpochDay = last,
                isIdle = today - maxOf(last ?: since, localDateOfMillis(bill.createdAtMillis).toEpochDay()) >= IDLE_DAYS,
            )
        }
    }

    private fun monthly(bill: RecurringBillEntity): Long = if (bill.validityDays != null) BillingCycleHelper.monthlyEquivalentMinor(bill) else when (bill.billingCycle) {
        BillingCycle.WEEKLY -> bill.amountMinor * 52 / 12
        BillingCycle.MONTHLY -> bill.amountMinor
        BillingCycle.QUARTERLY -> bill.amountMinor / 3
        BillingCycle.YEARLY -> bill.amountMinor / 12
    }

    fun start(item: WatchItemEntity, today: Long): WatchItemEntity =
        item.copy(status = WatchStatus.STARTED, finishedEpochDay = null, touchedEpochDay = today)

    /** Episodes in each season, first first; 0 where not known. */
    fun lengths(item: WatchItemEntity): List<Int> =
        if (item.seasonLengths.isBlank()) emptyList() else item.seasonLengths.split(',').map { it.trim().toIntOrNull()?.coerceIn(0, 9_999) ?: 0 }

    fun withLengths(item: WatchItemEntity, lengths: List<Int>): WatchItemEntity =
        item.copy(seasonLengths = lengths.dropLastWhile { it <= 0 }.joinToString(",") { it.coerceAtLeast(0).toString() })

    /** How many episodes [season] has; 0 when not known. */
    fun lengthOf(item: WatchItemEntity, season: Int = item.season): Int = lengths(item).getOrNull(season - 1) ?: 0

    /** Seasons known: the ones given a length, or up to the one you're on. */
    fun seasonCount(item: WatchItemEntity): Int = maxOf(lengths(item).size, item.season)

    /** One more episode seen; after a season's last one, that's the next season's first. */
    fun nextEpisode(item: WatchItemEntity, today: Long): WatchItemEntity =
        // Nothing left to see: a season that isn't out isn't made up.
        if (caughtUp(item)) start(item, today)
        else if (seasonDone(item)) start(item, today).copy(season = item.season + 1, episode = 1)
        else start(item, today).copy(episode = item.episode + 1)

    /** On to the next season, nothing of it seen yet. */
    fun nextSeason(item: WatchItemEntity, today: Long): WatchItemEntity = start(item, today).copy(season = item.season + 1, episode = 0)

    /** Every episode of this season seen. */
    fun seasonDone(item: WatchItemEntity): Boolean = lengthOf(item).let { it > 0 && item.episode >= it }

    /** Every season known has a length, and the last one is done: nothing more to watch till a new season. */
    fun caughtUp(item: WatchItemEntity): Boolean {
        val l = lengths(item)
        return l.isNotEmpty() && l.all { it > 0 } && item.season >= l.size && seasonDone(item)
    }

    /** Episodes seen and in all, when every season's length is known: 23 of 30. */
    fun overall(item: WatchItemEntity): Pair<Int, Int>? {
        val l = lengths(item)
        if (l.isEmpty() || l.any { it <= 0 } || item.season > l.size) return null
        return l.take(item.season - 1).sum() + item.episode.coerceAtMost(l[item.season - 1]) to l.sum()
    }


    fun finish(item: WatchItemEntity, rating: Int, today: Long): WatchItemEntity =
        item.copy(status = WatchStatus.FINISHED, rating = rating.coerceIn(0, 5), finishedEpochDay = today, touchedEpochDay = today)

    /** From the start again; the rating stays till it's finished once more. */
    fun again(item: WatchItemEntity, today: Long): WatchItemEntity = start(item, today).copy(season = 1, episode = 0, progress = 0)

    /** An app things are on: what's still to see there, and what it costs when it's a subscription of yours. */
    data class App(val name: String, val waiting: List<WatchItemEntity>, val use: ServiceUse?)

    /** Every app with something on it or a cost, the paid ones first. */
    fun apps(items: List<WatchItemEntity>, services: List<ServiceUse>): List<App> {
        val open = items.filter { it.status != WatchStatus.FINISHED && it.whereTo.isNotBlank() }
        val paid = services.map { s -> App(s.name, open.filter { sameService(it.whereTo, s.name) }, s) }
        val rest = open.filter { i -> services.none { sameService(i.whereTo, it.name) } }.groupBy { plain(it.whereTo) }.values
            .map { App(it.first().whereTo.trim(), it, null) }.sortedByDescending { it.waiting.size }
        return paid.sortedByDescending { it.waiting.size } + rest
    }

    /** [item] after being moved between lists by hand. */
    fun moved(item: WatchItemEntity, from: WatchStatus, to: WatchStatus, today: Long): WatchItemEntity = when {
        from == to -> item.copy(status = to)
        to == WatchStatus.STARTED -> start(item, today)
        to == WatchStatus.FINISHED -> finish(item, item.rating, today)
        else -> item.copy(status = to, finishedEpochDay = null)
    }

    /**
     * A message recommending [item] to a friend: "Watch Past Lives (Netflix), 5★ from me." What it says
     * follows how far you got, and the link goes on its own line so chat apps show a preview.
     */
    fun recommendText(item: WatchItemEntity): String {
        val name = cleanTitle(item.title)
        val where = item.whereTo.trim().ifBlank { null }?.let { " ($it)" }.orEmpty()
        val verb = when (item.kind) {
            WatchKind.BOOK -> "Read"
            WatchKind.GAME -> "Play"
            else -> "Watch"
        }
        val line = when (item.status) {
            WatchStatus.FINISHED -> if (item.rating > 0) "$verb $name$where, ${item.rating}★ from me." else "$verb $name$where. I finished it, worth it."
            WatchStatus.STARTED -> if (item.kind == WatchKind.SERIES && item.episode > 0) "I'm watching $name$where, on S${item.season} E${item.episode}. You should start it." else "I'm into $name$where right now. You should try it."
            WatchStatus.WAITING -> "$name$where is on my list. Want to watch it together?".let { if (item.kind == WatchKind.MOVIE || item.kind == WatchKind.SERIES) it else "$name$where is on my list." }
        }
        return listOfNotNull(line, item.url.trim().ifBlank { null }).joinToString("\n")
    }

    /** Spaces tidied and the length capped, so a pasted paragraph doesn't become a title. */
    fun cleanTitle(title: String): String = title.trim().replace(Regex("\\s+"), " ").take(120)

    private fun key(title: String) = cleanTitle(title).lowercase().filter { it.isLetterOrDigit() }

    /** Another entry with the same title and kind, ignoring case, spaces and punctuation. */
    fun sameTitle(items: List<WatchItemEntity>, title: String, kind: WatchKind, except: Long = 0L): WatchItemEntity? {
        val k = key(title)
        if (k.isEmpty()) return null
        return items.firstOrNull { it.id != except && it.kind == kind && key(it.title) == k }
    }

    /** What a book or game counts in: pages, an audiobook's chapters, a game's hours. */
    fun unit(item: WatchItemEntity): String = when {
        item.kind == WatchKind.GAME -> "h"
        item.format.equals("Audiobook", ignoreCase = true) -> "ch"
        else -> "p"
    }

    /** The jump the quick button makes: 10 pages, 1 chapter, 1 hour. */
    fun stepSize(item: WatchItemEntity): Int = if (item.kind == WatchKind.BOOK && unit(item) == "p") 10 else 1

    /** "+10 pages", "+1 chapter", "+1 hour". */
    fun stepLabel(item: WatchItemEntity): String = when (unit(item)) {
        "h" -> "+1 hour"
        "ch" -> "+1 chapter"
        else -> "+10 pages"
    }

    /** One step on: for a series the next episode, for a book ten pages (never past the last), for a game an hour. */
    fun step(item: WatchItemEntity, today: Long): WatchItemEntity = when (item.kind) {
        WatchKind.SERIES -> nextEpisode(item, today)
        WatchKind.BOOK, WatchKind.GAME -> start(item, today).copy(
            progress = (item.progress + stepSize(item)).let { if (item.kind == WatchKind.BOOK && item.progressTotal > 0) it.coerceAtMost(item.progressTotal) else it },
        )
        else -> start(item, today)
    }

    /** Share done, 0..1, when the total is known. */
    fun fraction(item: WatchItemEntity): Float? =
        item.progressTotal.takeIf { it > 0 && item.kind != WatchKind.SERIES }?.let { (item.progress.toFloat() / it).coerceIn(0f, 1f) }

    /** "p. 142 of 320", "Chapter 5 of 20", "12 h played". */
    fun bookOrGameProgress(item: WatchItemEntity): String? = when {
        item.kind == WatchKind.GAME && item.progress > 0 -> "${item.progress} h played" + (item.progressTotal.takeIf { it > 0 }?.let { " of ~$it" } ?: "")
        item.kind == WatchKind.BOOK && item.progress > 0 && unit(item) == "ch" -> "Chapter ${item.progress}" + (item.progressTotal.takeIf { it > 0 }?.let { " of $it" } ?: "")
        item.kind == WatchKind.BOOK && item.progress > 0 -> "p. ${item.progress}" + (item.progressTotal.takeIf { it > 0 }?.let { " of $it" } ?: "")
        else -> null
    }

    /** What's left: "178 pages to go", "6 chapters to go". */
    fun leftText(item: WatchItemEntity): String? {
        if (item.kind != WatchKind.BOOK || item.progressTotal <= 0) return null
        val left = item.progressTotal - item.progress
        if (left <= 0) return "On the last page"
        return if (unit(item) == "ch") "$left chapters to go" else "$left pages to go"
    }

    fun progress(item: WatchItemEntity): String = when {
        item.kind != WatchKind.SERIES -> bookOrGameProgress(item) ?: item.kind.label
        item.kind == WatchKind.SERIES && item.episode > 0 -> "S${item.season} E${item.episode}" + lengthOf(item).let { if (it > 0) "/$it" else "" }
        item.kind == WatchKind.SERIES -> "Season ${item.season}" + lengthOf(item).let { if (it > 0) " · $it eps" else "" }
        else -> item.kind.label
    }
}
