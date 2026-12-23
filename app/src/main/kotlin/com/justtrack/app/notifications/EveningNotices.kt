package com.justtrack.app.notifications

import com.justtrack.app.domain.mySpendIn
import android.content.Context
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.NudgeStore
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.data.local.NudgeStore.Extra
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.NoticeText
import com.justtrack.app.domain.TripGroup
import com.justtrack.app.domain.TripSummaries
import com.justtrack.app.domain.tripShareMinor
import com.justtrack.app.domain.mySpendMinor
import com.justtrack.app.domain.atDay
import com.justtrack.app.domain.atEndOfMonth
import com.justtrack.app.domain.isoText
import com.justtrack.app.domain.minusMonths
import com.justtrack.app.domain.toEpochDay
import com.justtrack.app.domain.todayLocal
import com.justtrack.app.domain.yearMonthOf
import com.justtrack.app.widget.monthPace
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

/** The once-in-a-while notifications, checked every evening. */
internal object EveningNotices {
    private const val BUDGET_ID = 4310
    private const val MONTH_ID = 4311
    private const val TRIP_DAY_ID = 4312
    private const val PACKING_ID = 4313
    private const val TRIP_OVER_ID = NoticeIds.TRIP_OVER

    suspend fun check(context: Context, today: LocalDate = todayLocal()) {
        budget(context, today)
        trips(context, today)
        lastMonth(context, today)
    }

    private suspend fun budget(context: Context, today: LocalDate) {
        val month = yearMonthOf(today).isoText()
        if (!NudgeStore.enabled(context, Extra.BUDGET) || month in NudgeStore.shownFor(context, Extra.BUDGET)) return
        val prefs = AppPreferences(context).state.value
        val pace = monthPace(context, prefs, accountId = null) ?: return
        val notice = NoticeText.budget(
            pace.spentMinor, pace.budgetMinor, pace.safePerDayMinor, pace.daysRemaining, prefs.defaultCurrency, prefs.privacyBlurEnabled,
        ) ?: return
        val shown = Notices.post(
            context, Notices.Channel.MONEY, BUDGET_ID,
            Notices.builder(context, Notices.Channel.MONEY, notice.title, notice.text, "Budget")
                .setContentIntent(Notices.open(context, ANALYSIS_LINK))
                .addAction(Notices.openAction("See where it went", Notices.open(context, ANALYSIS_LINK)))
                .build(),
        )
        if (shown) NudgeStore.setShownFor(context, Extra.BUDGET, month)
    }

    private suspend fun trips(context: Context, today: LocalDate) {
        val prefs = AppPreferences(context).state.value
        if (!prefs.shows(Feature.TRIPS)) return
        val repository = TrackerRepository(context)
        val day = today.toEpochDay()
        val extras = repository.observeTripExtras().first()
        val trips = TripSummaries.build(repository.observeTrips().first().filterNot { extras.isArchived(it.name) }, repository.observeAllTransactions(null).first(), repository.observeTripPayments().first(), prefs.defaultCurrency)
        if (NudgeStore.enabled(context, Extra.TRIP_DAY)) {
            trips.firstOrNull { trip ->
                val start = trip.tripEntity.startDateEpochDay
                val end = trip.tripEntity.endDateEpochDay
                start != null && end != null && day in start..end
            }?.let { trip ->
                val logged = trip.transactions.filter { it.type == TransactionType.EXPENSE && it.dateEpochDay == day }
                val spent = logged.sumOf { com.justtrack.app.domain.moneyIn(it.tripShareMinor, it.currency, prefs.defaultCurrency) }
                val notice = NoticeText.tripDay(trip.tripName, day - trip.tripEntity.startDateEpochDay!! + 1, spent, prefs.defaultCurrency, prefs.privacyBlurEnabled, logged = logged.isNotEmpty())
                val add = Notices.open(context, link("justtrack://entry", "type" to "EXPENSE", "trip" to trip.tripName))
                Notices.post(
                    context, Notices.Channel.TRIPS, TRIP_DAY_ID,
                    Notices.builder(context, Notices.Channel.TRIPS, notice.title, notice.text, "Your trip today")
                        .setContentIntent(Notices.open(context, link("justtrack://trip", "name" to trip.tripName)))
                        .addAction(Notices.openAction("Add expense", add))
                        .setSilent(logged.isNotEmpty())
                        .build(),
                )
            }
        }
        if (NudgeStore.enabled(context, Extra.PACKING) && prefs.shows(Feature.LISTS)) {
            // The evening before a trip: what's still to pack, or a nudge to make the list.
            trips.filter { it.tripEntity.startDateEpochDay == day + 1 }.forEach { trip ->
                val key = "${trip.tripEntity.id}:${day + 1}"
                if (key in NudgeStore.shownFor(context, Extra.PACKING)) return@forEach
                val dao = com.justtrack.app.data.local.JustTrackDatabase.getInstance(context).todoDao()
                val lists = dao.getLists().filter { it.tripName.equals(trip.tripName, ignoreCase = true) && !it.isArchived }
                val items = dao.getItems().filter { i -> lists.any { it.id == i.listId } }
                val left = items.filterNot { it.isDone }
                if (lists.isNotEmpty() && left.isEmpty()) return@forEach
                val title = if (lists.isEmpty()) "${trip.tripName} starts tomorrow" else "Still to pack for ${trip.tripName}: ${left.size}"
                val text = if (lists.isEmpty()) "Make a packing list, started from your tickets" else left.take(4).joinToString(", ") { it.text } + if (left.size > 4) " and ${left.size - 4} more" else ""
                val target = lists.firstOrNull { l -> left.any { it.listId == l.id } }
                val open = Notices.open(context, if (target != null) "justtrack://list?id=${target.id}" else link("justtrack://trip", "name" to trip.tripName))
                val shown = Notices.post(
                    context, Notices.Channel.TRIPS, PACKING_ID,
                    Notices.builder(context, Notices.Channel.TRIPS, title, text, "Packing")
                        .setContentIntent(open)
                        .addAction(Notices.openAction(if (target != null) "Open the list" else "Open the trip", open))
                        .build(),
                )
                if (shown) NudgeStore.setShownFor(context, Extra.PACKING, key)
            }
        }
        if (NudgeStore.enabled(context, Extra.TRIP_OVER)) {
            trips.forEach { trip ->
                // Only trips that just ended, so old ones don't all turn up at once.
                val ended = trip.tripEntity.endDateEpochDay?.let { day - it } ?: return@forEach
                val key = trip.tripEntity.id.toString()
                if (ended !in 1L..7L || key in NudgeStore.shownFor(context, Extra.TRIP_OVER)) return@forEach
                val owed = trip.group.transfers().filter { it.to == TripGroup.YOU }.associate { it.from to it.amountMinor }
                val notice = NoticeText.tripOver(trip.tripName, owed, prefs.defaultCurrency, prefs.privacyBlurEnabled) ?: return@forEach
                val open = Notices.open(context, link("justtrack://trip", "name" to trip.tripName))
                val shown = Notices.post(
                    context, Notices.Channel.TRIPS, TRIP_OVER_ID + (trip.tripEntity.id % 1_000_000).toInt(),
                    Notices.builder(context, Notices.Channel.TRIPS, notice.title, notice.text, "Your trip is over")
                        .setContentIntent(open)
                        .addAction(Notices.openAction("Settle up", open))
                        .build(),
                )
                if (shown) NudgeStore.setShownFor(context, Extra.TRIP_OVER, key)
            }
        }
    }

    /** On the 1st, or the next evening or two if the phone was off. */
    private suspend fun lastMonth(context: Context, today: LocalDate) {
        val month = yearMonthOf(today).minusMonths(1)
        if (today.day > 3 || !NudgeStore.enabled(context, Extra.MONTH) || month.isoText() in NudgeStore.shownFor(context, Extra.MONTH)) return
        val prefs = AppPreferences(context).state.value
        val rows = TrackerRepository(context).observeAllTransactions(null).first().filter { it.type == TransactionType.EXPENSE }
        fun inMonth(m: YearMonth) = rows.filter { it.dateEpochDay in m.atDay(1).toEpochDay()..m.atEndOfMonth().toEpochDay() }
        val spent = inMonth(month)
        val top = spent.filter { it.categoryName != null }.groupBy { it.categoryName }.maxByOrNull { (_, list) -> list.sumOf { it.mySpendIn(prefs.defaultCurrency) } }?.key
        val notice = NoticeText.month(
            month, spent.sumOf { it.mySpendIn(prefs.defaultCurrency) }, inMonth(month.minusMonths(1)).sumOf { it.mySpendIn(prefs.defaultCurrency) }, top, prefs.defaultCurrency, prefs.privacyBlurEnabled,
        ) ?: return
        val shown = Notices.post(
            context, Notices.Channel.MONEY, MONTH_ID,
            Notices.builder(context, Notices.Channel.MONEY, notice.title, notice.text.ifEmpty { null }, "Last month's summary")
                .setContentIntent(Notices.open(context, ANALYSIS_LINK))
                .addAction(Notices.openAction("See the details", Notices.open(context, ANALYSIS_LINK)))
                .build(),
        )
        if (shown) NudgeStore.setShownFor(context, Extra.MONTH, month.isoText())
    }

    private const val ANALYSIS_LINK = "justtrack://analysis"
}
