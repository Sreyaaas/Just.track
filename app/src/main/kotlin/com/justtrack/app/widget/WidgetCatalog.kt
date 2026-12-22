package com.justtrack.app.widget

import android.content.Context
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.datastore.preferences.core.emptyPreferences
import androidx.glance.GlanceId
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.PresetCatalog
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.WidgetDisplayMetric
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.diagnostics.AppLog
import com.justtrack.app.domain.TripTotals
import java.time.LocalDate
import kotlin.reflect.KClass
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Every widget, in the order the app lists them. */
internal enum class WidgetCatalog(
    val title: String,
    val about: String,
    val cells: String,
    val widget: LiveWidget<*>,
    val receiver: KClass<out GlanceAppWidgetReceiver>,
) {
    SPENT("Spent and quick add", "Your total, − and +, and five categories", "4 × 2", JustTrackWidget(), JustTrackWidgetReceiver::class),
    BUDGET("Monthly budget", "What's left, and whether you're ahead of today", "4 × 2", BudgetBarWidget(), BudgetBarWidgetReceiver::class),
    CHATS("Saved chats", "Open a chat in its own app", "4 × 2", ChatsWidget(), ChatsWidgetReceiver::class),
    LISTS("List", "Tick things off right on your home screen", "4 × 2", ListWidget(), ListWidgetReceiver::class),
    TRIP("Trip", "Countdown, your share and what friends owe", "4 × 2", TripWidget(), TripWidgetReceiver::class),
    TICKETS("Next ticket", "Your next train, flight, stay or show, and the seat", "4 × 2", TicketWidget(), TicketWidgetReceiver::class),
    METRO("Next metro", "The next trains on your usual ride, and your card's balance", "4 × 2", MetroWidget(), MetroWidgetReceiver::class),
    TODAY("Today", "Today's spending next to the past week", "4 × 1", TodayPulseWidget(), TodayPulseWidgetReceiver::class),
    QUICK_ADD("Quick add", "One tap for each category", "4 × 1", QuickCategoriesWidget(), QuickCategoriesWidgetReceiver::class),
    PACE("Daily allowance", "What you can spend each day", "3 × 1", PaceWidget(), PaceWidgetReceiver::class),
    ;

    /** Only on the personal build, like the sections they belong to. */
    val isPersonal: Boolean get() = this == LISTS || this == METRO || this == TICKETS

    /**
     * Draws the widget exactly as a launcher would, with the data and look it would have there, or null
     * if it can't. Glance can throw or never finish now and then, so a failed one gets another go.
     * Nothing is drawn again while its numbers are the same.
     */
    suspend fun draw(context: Context, size: DpSize = widget.placedSize, money: WidgetSnapshot? = null): RemoteViews? {
        val data: Any = if (money != null && widget is SnapshotGlanceWidget) money else withContext(Dispatchers.IO) { widget.load(context) }
        val key = key(context, size)
        drawn[key]?.takeIf { it.first == data }?.let { return it.second }
        val ready = holding(widget, data)
        repeat(DRAW_TRIES) {
            var problem = "took too long"
            val views = withTimeoutOrNull(DRAW_MILLIS) {
                try {
                    // On the main thread, as Android's own widget drawing does: elsewhere Glance sometimes hung.
                    // An empty state is given, or Glance makes and saves one in a file for each drawing.
                    withContext(Dispatchers.Main) { ready.compose(context, size = size, state = emptyPreferences()) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    problem = "${e.javaClass.simpleName} ${e.stackTrace.take(8).joinToString(" < ")}"
                    null
                }
            }
            if (views != null) {
                drawn[key] = data to views
                return views
            }
            AppLog.i("Widget", "Drawing $name failed: $problem")
        }
        AppLog.i("Widget", "Couldn't draw $name")
        return null
    }

    /** What was drawn last at this size, to show right away while [draw] checks whether anything changed. */
    fun lastDrawn(context: Context, size: DpSize): RemoteViews? = drawn[key(context, size)]?.second

    private fun key(context: Context, size: DpSize): String =
        context.resources.configuration.let { "$name $size ${it.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK} ${it.fontScale}" }

    private fun <T : Any> holding(widget: LiveWidget<T>, data: Any): GlanceAppWidget = object : GlanceAppWidget() {
        override val sizeMode: SizeMode = SizeMode.Exact

        @Suppress("UNCHECKED_CAST")
        override suspend fun provideGlance(context: Context, id: GlanceId) =
            provideContent { GlanceTheme { WidgetContent(widget, context, data as T) } }
    }

    companion object {
        private val drawn = java.util.concurrent.ConcurrentHashMap<String, Pair<Any, RemoteViews>>()

        /** The ones this build has. */
        val shown: List<WidgetCatalog> get() = entries.filter { !it.isPersonal || com.justtrack.app.Experiments.PERSONAL }

        /** Draws them all side by side, reading the money only once, and hands over each as it's done. */
        suspend fun drawAll(context: Context, width: androidx.compose.ui.unit.Dp, onDrawn: (WidgetCatalog, RemoteViews?) -> Unit = { _, _ -> }) {
            val money = withContext(Dispatchers.IO) { loadWidgetSnapshot(context) }
            coroutineScope { shown.forEach { launch { onDrawn(it, it.draw(context, it.sizeIn(width), money)) } } }
        }
    }

    /** As placed, or narrower when the page is. */
    fun sizeIn(width: androidx.compose.ui.unit.Dp): DpSize = DpSize(minOf(widget.placedSize.width, width), widget.placedSize.height)
}

private const val DRAW_TRIES = 3
private const val DRAW_MILLIS = 4_000L

@Composable
private fun <T : Any> WidgetContent(widget: LiveWidget<T>, context: Context, data: T) = widget.Content(context, data)

/**
 * Android 15 and up let the app draw its own previews in the widget picker. Android only allows this a few
 * times an hour, so it's done once for each version of the app and each look.
 */
internal object WidgetPickerPreviews {
    suspend fun publish(context: Context) {
        if (Build.VERSION.SDK_INT >= 35) publishAll(context)
    }

    @RequiresApi(35)
    private suspend fun publishAll(context: Context) {
        val style = AppPreferences(context).state.value.widgetStyle
        val updated = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        val stamp = "$updated-$style"
        val done = context.getSharedPreferences("widget_previews", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (done.getString(TRIED, null) == stamp && now - done.getLong(TRIED_AT, 0L) < RETRY_MILLIS) return
        done.edit().putString(TRIED, stamp).putLong(TRIED_AT, now).apply()
        val manager = GlanceAppWidgetManager(context)
        WidgetCatalog.entries.filter { done.getString(it.name, null) != stamp }.forEach { entry ->
            runCatching { manager.setWidgetPreviews(entry.receiver) }
                .onSuccess { if (it == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS) done.edit().putString(entry.name, stamp).apply() }
                .onFailure {
                    // Right after installing, Android may not know the widgets yet. Try again at the next start.
                    done.edit().remove(TRIED).apply()
                    AppLog.i("Widget", "No picker preview for ${entry.name}: ${it.javaClass.simpleName}")
                }
        }
    }

    private const val TRIED = "tried"
    private const val TRIED_AT = "tried_at"
    private const val RETRY_MILLIS = 60 * 60 * 1000L
}

/** Made-up numbers for the widget picker, which can be open in front of anyone. */
internal object WidgetSamples {
    private fun style(context: Context): WidgetStyle = AppPreferences(context).state.value.widgetStyle

    fun money(context: Context) = WidgetSnapshot(
        accountLabel = "All",
        balanceMinor = 38_600_00,
        periodIncomeMinor = 52_000_00,
        periodExpenseMinor = 18_420_00,
        todayExpenseMinor = 340_00,
        monthExpenseMinor = 18_420_00,
        periodLabel = "Month",
        widgetStyle = style(context).takeIf { it != WidgetStyle.COMPACT } ?: WidgetStyle.CLASSIC,
        displayMetric = WidgetDisplayMetric.SPENT_AND_RECEIVED,
        hideAmounts = false,
        currency = "INR",
        quickCategories = PresetCatalog.defaultCategories.take(5),
        pace = LocalDate.now().let { today ->
            val left = today.lengthOfMonth() - today.dayOfMonth + 1
            val spent = 30_000_00L * today.dayOfMonth / today.lengthOfMonth() * 85 / 100
            WidgetPaceInfo(30_000_00, spent, 30_000_00 - spent, (30_000_00 - spent) / left / 10_00 * 10_00, left)
        },
        recentDaysMinor = listOf(420_00, 180_00, 760_00, 250_00, 910_00, 130_00, 340_00),
        moreCategories = PresetCatalog.defaultCategories.take(10),
    )

    fun chats(context: Context): ChatsWidgetData {
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        return ChatsWidgetData(
            chats = listOf(
                SavedChatEntity(id = -1, title = "Five days in Spiti without rushing", url = "https://chatgpt.com/share/1", createdAtMillis = now),
                SavedChatEntity(id = -2, title = "Explain my salary slip", url = "https://claude.ai/share/2", createdAtMillis = now - day),
                SavedChatEntity(id = -3, title = "Index funds or fixed deposits", url = "https://gemini.google.com/share/3", createdAtMillis = now - 2 * day),
                SavedChatEntity(id = -4, title = "Best phone under ₹25,000", url = "https://www.perplexity.ai/search/4", createdAtMillis = now - 4 * day),
            ),
            style = style(context),
        )
    }

    fun metro(context: Context) = MetroWidgetData(
        ride = "Majestic → Indiranagar", trains = listOf("09:14", "09:19", "09:24", "09:29", "09:34", "09:39"), note = "", at = "09:12",
        cardName = "Namma Metro", balanceMinor = 227_00, low = false, currency = "INR", hideAmounts = false, style = style(context),
    )

    fun list(context: Context): ListWidgetData {
        fun item(id: Long, text: String, price: Long? = null) = com.justtrack.app.data.local.TodoItemEntity(id = id, listId = -1, text = text, priceMinor = price, sortOrder = id.toInt())
        return ListWidgetData(
            list = com.justtrack.app.data.local.TodoListEntity(id = -1, name = "Manali trip", emoji = "✈️"),
            left = listOf(item(-1, "Thermals", 1_499_00), item(-2, "Power bank"), item(-3, "Sunscreen", 399_00), item(-4, "Book the cab"), item(-5, "Woollen socks")),
            done = 3,
            style = style(context),
        )
    }

    fun tickets(context: Context): TicketWidgetData {
        val today = LocalDate.now().toEpochDay()
        fun t(id: Long, kind: com.justtrack.app.domain.TicketKind, title: String, from: String, fromCode: String, to: String, toCode: String, day: Long, at: Int, till: Int?, seat: String) =
            com.justtrack.app.domain.Ticket(id = id, kind = kind, title = title, from = from, fromCode = fromCode, to = to, toCode = toCode, startDay = today + day, startMinute = at, endDay = today + day, endMinute = till, seat = seat)
        return TicketWidgetData(
            next = listOf(
                t(-1, com.justtrack.app.domain.TicketKind.TRAIN, "12613 Tippu Express", "Bengaluru", "SBC", "Mysuru", "MYS", 4, 15 * 60, 17 * 60 + 30, "C2 34"),
                t(-2, com.justtrack.app.domain.TicketKind.FLIGHT, "IndiGo 6E 2134", "Bengaluru", "BLR", "Delhi", "DEL", 12, 6 * 60 + 20, 9 * 60 + 5, "14A"),
                t(-3, com.justtrack.app.domain.TicketKind.EVENT, "Prateek Kuhad live", "", "", "", "", 19, 19 * 60, null, "Gold"),
            ),
            today = today,
            style = style(context),
        )
    }

    fun trip(context: Context): TripWidgetData {
        val today = LocalDate.now()
        val start = today.minusDays(2)
        val end = today.plusDays(3)
        return TripWidgetData(
            trip = TripEntity(
                name = "Spiti", startDateEpochDay = start.toEpochDay(), endDateEpochDay = end.toEpochDay(),
                membersCsv = "Asha,Ravi,Meera", budgetMinor = 12_000_00,
            ),
            totals = TripTotals(spentMinor = 19_280_00, yourShareMinor = 4_820_00, owedToYouMinor = 3_610_00),
            start = start,
            end = end,
            style = style(context),
            currency = "INR",
            hideAmounts = false,
        )
    }
}
