package com.justtrack.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.unit.ColorProvider
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.TransactionType
import java.time.LocalDate

/** What's left to spend per day, over a dot for each day of the month. */
internal class PaceWidget : SnapshotGlanceWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val placedSize = DpSize(250.dp, 80.dp)

    @Composable
    override fun Content(context: Context, snapshot: WidgetSnapshot) {
        val ink = widgetInk(snapshot.widgetStyle)
        val size = LocalSize.current
        val pace = snapshot.pace
        val over = pace != null && pace.remainingMinor < 0L
        val tall = size.height >= 166.dp
        val tiny = size.width < TINY
        val inside = size.width - 32.dp
        val today = LocalDate.now()

        val label = when {
            pace == null -> "Spent today"
            over -> if (tiny) "Over by" else "Over budget by"
            else -> if (tiny) "Per day" else "You can spend"
        }
        val number = when {
            pace == null -> widgetMoney(snapshot.todayExpenseMinor, snapshot.currency, snapshot.hideAmounts)
            over -> widgetMoney(-pace.remainingMinor, snapshot.currency, snapshot.hideAmounts)
            else -> widgetMoney(pace.safePerDayMinor, snapshot.currency, snapshot.hideAmounts) + if (tiny) "" else " a day"
        }
        val left = when {
            pace == null -> if (tiny) "No budget" else "No monthly budget set"
            tiny -> "${dayCount(pace.daysRemaining)} left"
            over -> "${dayCount(pace.daysRemaining)} left this month"
            pace.daysRemaining == 1 -> "Last day of the month"
            else -> "for the next ${pace.daysRemaining} days"
        }
        val color = if (over) ink.over else ink.accent

        if (tall) {
            Column(modifier = cardModifier(ink, openAppIntent(context))) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        WidgetText(label, ink.muted, 12.sp, FontWeight.Medium)
                        WidgetText(number, if (over) ink.over else ink.text, fitText(number, 24f, inside - 48.dp), FontWeight.Bold)
                        WidgetText(left, ink.muted, 12.sp)
                    }
                    AddButton(context, ink, TransactionType.EXPENSE)
                }
                Spacer(GlanceModifier.defaultWeight())
                val days = today.lengthOfMonth()
                val perRow = if (inside >= 190.dp) 11 else 8
                val rows = (days + perRow - 1) / perRow
                val room = size.height - 24.dp - textHeight(context, 48) - 10.dp
                MonthDots(context, today.dayOfMonth, days, ink.track, color, if (over) ink.track else ink.ahead, inside, minOf(room, inside / perRow * rows), perRow, "Day ${today.dayOfMonth} of $days")
            }
            return
        }
        Row(modifier = cardModifier(ink, openAppIntent(context), vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                val room = if (tiny) inside else inside - 52.dp
                WidgetText(label, ink.muted, 12.sp, FontWeight.Medium)
                WidgetText(number, if (over) ink.over else ink.text, fitText(number, if (size.height < 8.dp + textHeight(context, 44)) 18f else 21f, room), FontWeight.Bold)
                // Too narrow for a month of dots: say it instead.
                if (pace == null || room < 140.dp) WidgetText(left, ink.muted, 12.sp)
                else {
                    Spacer(GlanceModifier.height(5.dp))
                    MonthDots(context, today.dayOfMonth, today.lengthOfMonth(), ink.track, color, if (over) ink.track else ink.ahead, room, 8.dp, today.lengthOfMonth(), left)
                }
            }
            if (!tiny) {
                Spacer(GlanceModifier.width(12.dp))
                AddButton(context, ink, TransactionType.EXPENSE)
            }
        }
    }
}

/** One tap per category, with the same icons as in the app. Fills whatever size it's given. */
internal class QuickCategoriesWidget : SnapshotGlanceWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val placedSize = DpSize(340.dp, 84.dp)

    @Composable
    override fun Content(context: Context, snapshot: WidgetSnapshot) {
        val ink = widgetInk(snapshot.widgetStyle)
        val size = LocalSize.current
        val rows = if (size.height >= 150.dp) 2 else 1
        val perRow = ((size.width - 16.dp) / 62.dp).toInt().coerceIn(2, 5)
        val shown = snapshot.moreCategories.take(perRow * rows)
        val rowHeight = (size.height - 16.dp) / rows
        val icon = (rowHeight - 8.dp - textHeight(context, 12) - 12.dp).coerceIn(16.dp, 30.dp)

        Column(
            modifier = cardModifier(ink, openAppIntent(context), horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            shown.chunked(perRow).forEachIndexed { n, line ->
                if (n > 0) Spacer(GlanceModifier.height(6.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    line.forEachIndexed { i, category ->
                        if (i > 0) Spacer(GlanceModifier.width(6.dp))
                        CategoryButton(context, ink, category, icon, GlanceModifier.defaultWeight())
                    }
                    // Keeps a short last row lined up with the one above.
                    repeat(perRow - line.size) { Spacer(GlanceModifier.width(6.dp)); Spacer(GlanceModifier.defaultWeight()) }
                }
            }
        }
    }

    @Composable
    private fun CategoryButton(context: Context, ink: WidgetInk, category: CategoryEntity, icon: androidx.compose.ui.unit.Dp, modifier: GlanceModifier) {
        Column(
            modifier = modifier
                .fillMaxHeight()
                .roundedBg(washOf(category, ink), 16.dp)
                .clickable(actionStartActivity(categoryIntent(context, category)))
                .padding(horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlainIcon(context, CategoryIconCatalog.iconFor(category.iconKey), markOf(category, ink), icon)
            Spacer(GlanceModifier.height(3.dp))
            WidgetText(category.name, ink.text, 12.sp, FontWeight.Medium)
        }
    }
}

/** Today's spending next to the week it belongs to. */
internal class TodayPulseWidget : SnapshotGlanceWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val placedSize = DpSize(340.dp, 84.dp)

    @Composable
    override fun Content(context: Context, snapshot: WidgetSnapshot) {
        val ink = widgetInk(snapshot.widgetStyle)
        val size = LocalSize.current
        val tall = size.height >= 130.dp
        val number = widgetMoney(snapshot.todayExpenseMinor, snapshot.currency, snapshot.hideAmounts)
        val month = widgetMoney(snapshot.monthExpenseMinor, snapshot.currency, snapshot.hideAmounts) + if (size.width >= 220.dp) " this month" else if (size.width >= TINY) " in ${monthName()}" else ""

        if (tall) {
            Column(modifier = cardModifier(ink, openAppIntent(context))) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        WidgetText("Spent today", ink.muted, 12.sp, FontWeight.Medium)
                        WidgetText(number, ink.text, fitText(number, 26f, size.width - if (size.width >= 220.dp) 130.dp else 80.dp), FontWeight.Bold)
                        WidgetText(month, ink.muted, 12.sp)
                    }
                    AddButton(context, ink, TransactionType.EXPENSE)
                    if (size.width >= 220.dp) {
                        Spacer(GlanceModifier.width(8.dp))
                        AddButton(context, ink, TransactionType.INCOME)
                    }
                }
                Spacer(GlanceModifier.defaultWeight())
                WeekOfBars(context, ink, snapshot, size.width - 32.dp, (size.height - 106.dp).coerceIn(28.dp, 190.dp))
            }
            return
        }

        val bars = if (size.width >= 290.dp) 96.dp else 0.dp
        val buttons = if (size.width >= 250.dp) 88.dp else if (size.width >= TINY) 40.dp else 0.dp
        Row(
            modifier = cardModifier(ink, openAppIntent(context), vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetText("Spent today", ink.muted, 12.sp, FontWeight.Medium)
                WidgetText(number, ink.text, fitText(number, if (size.height < 8.dp + textHeight(context, 44)) 17f else 20f, size.width - (if (buttons > 0.dp) 44.dp else 32.dp) - bars - buttons), FontWeight.Bold)
                WidgetText(month, ink.muted, 12.sp)
            }
            if (bars > 0.dp) {
                DayBars(context, barAmounts(snapshot), ink.accent, ink.track, ink.tile, 84.dp, (size.height - 28.dp).coerceIn(36.dp, 64.dp))
                Spacer(GlanceModifier.width(12.dp))
            }
            if (buttons > 0.dp) AddButton(context, ink, TransactionType.EXPENSE)
            if (buttons > 40.dp) {
                Spacer(GlanceModifier.width(8.dp))
                AddButton(context, ink, TransactionType.INCOME)
            }
        }
    }
}

/** The whole card is the month's budget, filling up from the left. A notch at the bottom marks today. */
internal class BudgetBarWidget : SnapshotGlanceWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val placedSize = DpSize(340.dp, 170.dp)

    @Composable
    override fun Content(context: Context, snapshot: WidgetSnapshot) {
        val ink = widgetInk(snapshot.widgetStyle)
        val size = LocalSize.current
        val pace = snapshot.pace?.takeIf { it.budgetMinor > 0L }
        val over = pace != null && pace.remainingMinor < 0L
        val inside = size.width - 32.dp
        val showShortcuts = size.height >= 156.dp
        val short = size.height < 28.dp + textHeight(context, 62)
        val narrow = size.width < 220.dp
        val today = LocalDate.now()

        val label = when {
            pace == null -> if (narrow) "Spent in ${monthName()}" else "Spent this month"
            over -> if (narrow) "Over by" else "Over budget by"
            else -> if (narrow) "Left in ${monthName()}" else "Left this month"
        }
        val number = widgetMoney(
            when {
                pace == null -> snapshot.monthExpenseMinor
                over -> -pace.remainingMinor
                else -> pace.remainingMinor
            },
            snapshot.currency, snapshot.hideAmounts,
        )

        Box(modifier = cardModifier(ink, openAppIntent(context), 0.dp, 0.dp)) {
            if (pace != null) {
                val used = pace.spentMinor.toFloat() / pace.budgetMinor
                CardFill(
                    context, used, if (over) ink.softOver else ink.soft, size.width, size.height, "${(used * 100).toInt()}% of the budget used",
                    marker = today.dayOfMonth / today.lengthOfMonth().toFloat(), markerColor = ink.muted,
                )
            }
            Column(
                modifier = GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = if (short) 8.dp else 14.dp),
                verticalAlignment = if (short) Alignment.CenterVertically else Alignment.Top,
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        WidgetText(if (!narrow && pace != null) "$label · ${dayCount(pace.daysRemaining)} to go" else label, ink.muted, 12.sp, FontWeight.Medium)
                        WidgetText(number, if (over) ink.over else ink.text, fitText(number, if (short) 24f else 32f, if (size.width < TINY) inside else inside - 52.dp), FontWeight.Bold)
                    }
                    if (size.width >= TINY) AddButton(context, ink, TransactionType.EXPENSE)
                }
                if (short) return@Column
                if (pace != null) {
                    WidgetText(
                        if (snapshot.hideAmounts) "${(pace.spentMinor * 100 / pace.budgetMinor)}% used"
                        else "${widgetMoney(pace.spentMinor, snapshot.currency, false, compact = true)}${if (narrow) "" else " spent"} of ${widgetMoney(pace.budgetMinor, snapshot.currency, false, compact = true)}",
                        ink.muted, 12.sp,
                    )
                } else {
                    // Without a budget there's nothing to fill, so show the week instead.
                    Spacer(GlanceModifier.defaultWeight())
                    val room = size.height - 28.dp - textHeight(context, 44) - 8.dp - if (showShortcuts) 48.dp else 0.dp
                    WeekOfBars(context, ink, snapshot, inside, room.coerceIn(18.dp, 96.dp))
                }
                if (showShortcuts) {
                    Spacer(GlanceModifier.defaultWeight())
                    val count = (inside / 56.dp).toInt().coerceIn(2, 5)
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        snapshot.moreCategories.take(count).forEachIndexed { i, category ->
                            if (i > 0) Spacer(GlanceModifier.width(8.dp))
                            Box(
                                modifier = GlanceModifier.defaultWeight().height(40.dp).roundedBg(washOf(category, ink), 14.dp).clickable(actionStartActivity(categoryIntent(context, category))),
                                contentAlignment = Alignment.Center,
                            ) {
                                PlainIcon(context, CategoryIconCatalog.iconFor(category.iconKey), markOf(category, ink), 20.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekOfBars(context: Context, ink: WidgetInk, snapshot: WidgetSnapshot, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp) {
    val today = LocalDate.now()
    val labels = height >= 44.dp
    Column {
        DayBars(context, barAmounts(snapshot), ink.accent, ink.track, ink.tile, width, if (labels) height - 18.dp else height)
        if (labels) {
            Spacer(GlanceModifier.height(3.dp))
            Row(modifier = GlanceModifier.width(width)) {
                (6L downTo 0L).forEach { back ->
                    Box(modifier = GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                        val day = today.minusDays(back).dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.US)
                        WidgetText(day, if (back == 0L) ink.text else ink.muted, 11.sp, if (back == 0L) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

private fun monthName(): String =
    LocalDate.now().month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.US)

/** Hidden amounts hide the shape of the week too. */
private fun barAmounts(snapshot: WidgetSnapshot): List<Long> =
    if (snapshot.hideAmounts) List(7) { 1L } else snapshot.recentDaysMinor.ifEmpty { List(7) { 0L } }

private fun washOf(category: CategoryEntity, ink: WidgetInk): ColorProvider = category.colorHex?.let { ink.wash(Color(it)) } ?: ink.tile

private fun markOf(category: CategoryEntity, ink: WidgetInk): ColorProvider = category.colorHex?.let { ink.mark(Color(it or 0xFF000000L)) } ?: ink.text

private fun categoryIntent(context: Context, category: CategoryEntity) =
    entryIntent(context, TransactionType.EXPENSE, category.id.takeIf { it > 0L })

class PaceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PaceWidget()
}

class QuickCategoriesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickCategoriesWidget()
}

class TodayPulseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayPulseWidget()
}

class BudgetBarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BudgetBarWidget()
}
