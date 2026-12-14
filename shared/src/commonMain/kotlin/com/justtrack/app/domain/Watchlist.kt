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

    private fun monthly(bill: RecurringBillEntity): Long = when (bill.billingCycle) {
        BillingCycle.WEEKLY -> bill.amountMinor * 52 / 12
        BillingCycle.MONTHLY -> bill.amountMinor
        BillingCycle.QUARTERLY -> bill.amountMinor / 3
        BillingCycle.YEARLY -> bill.amountMinor / 12
    }

    fun start(item: WatchItemEntity, today: Long): WatchItemEntity =
        item.copy(status = WatchStatus.STARTED, finishedEpochDay = null, touchedEpochDay = today)

    fun nextEpisode(item: WatchItemEntity, today: Long): WatchItemEntity = start(item, today).copy(episode = item.episode + 1)

    fun finish(item: WatchItemEntity, rating: Int, today: Long): WatchItemEntity =
        item.copy(status = WatchStatus.FINISHED, rating = rating.coerceIn(0, 5), finishedEpochDay = today, touchedEpochDay = today)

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

    fun progress(item: WatchItemEntity): String = when {
        item.kind == WatchKind.SERIES && item.episode > 0 -> "S${item.season} E${item.episode}"
        item.kind == WatchKind.SERIES -> "Season ${item.season}"
        else -> item.kind.label
    }
}
