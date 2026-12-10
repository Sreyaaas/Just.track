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

/** What's left to spend per day, with the month's budget as a ring around the − button. */
internal class PaceWidget : SnapshotGlanceWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val placedSize = DpSize(250.dp, 80.dp)

    @Composable
    override fun Content(context: Context, snapshot: WidgetSnapshot) {
        val ink = widgetInk(snapshot.widgetStyle)
        val size = LocalSize.current
        val pace = snapshot.pace
        val over = pace != null && pace.remainingMinor < 0L
        // Below this the ring would be smaller on top of the words than beside them.
        val tall = size.height >= 166.dp
        val ringSize = if (tall) minOf(size.height - 106.dp, size.width - 32.dp, 120.dp) else minOf(60.dp, size.height - 16.dp)
        val room = if (tall) size.width - 32.dp else size.width - ringSize - 44.dp

        val label = when {
            pace == null -> "Spent today"
            over -> "Over budget by"
            else -> "You can spend"
        }
        val number = when {
            pace == null -> widgetMoney(snapshot.todayExpenseMinor, snapshot.currency, snapshot.hideAmounts)
            over -> widgetMoney(-pace.remainingMinor, snapshot.currency, snapshot.hideAmounts)
            else -> widgetMoney(pace.safePerDayMinor, snapshot.currency, snapshot.hideAmounts) + " a day"
        }
        val below = when {
            pace == null -> "No monthly budget set"
            over -> "${dayCount(pace.daysRemaining)} left this month"
            pace.daysRemaining == 1 -> "Last day of the month"
            else -> "for the next ${pace.daysRemaining} days"
        }

        @Composable
        fun words() {
            WidgetText(label, ink.muted, 12.sp, FontWeight.Medium)
            WidgetText(number, if (over) ink.over else ink.text, fitText(number, if (size.height >= 220.dp) 30f else if (tall) 22f else if (size.height < 8.dp + textHeight(context, 44)) 17f else 20f, room), FontWeight.Bold)
            WidgetText(below, ink.muted, 12.sp)
        }

        @Composable
        fun ring() {
            val used = if (pace == null || pace.budgetMinor <= 0L) 0f else pace.spentMinor.toFloat() / pace.budgetMinor
            Ring(
                context, used, if (over) ink.over else ink.accent, ink.track, ringSize, ringSize / 12,
                describe = if (pace == null) "No budget set" else "${(used * 100).toInt()}% of this month's budget used",
            ) {
                AddButton(context, ink, TransactionType.EXPENSE, ringSize * 0.68f)
            }
        }

        if (tall) {
            Column(modifier = cardModifier(ink, openAppIntent(context))) {
                ring()
                Spacer(GlanceModifier.defaultWeight())
                words()
            }
        } else {
            Row(
                modifier = cardModifier(ink, openAppIntent(context), vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) { words() }
                ring()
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
        val disc = (rowHeight - 24.dp).coerceIn(28.dp, 52.dp)

        Column(
            modifier = cardModifier(ink, openAppIntent(context), horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            shown.chunked(perRow).forEach { line ->
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    line.forEach { category -> CategoryButton(context, ink, category, disc) }
                    // Keeps a short last row lined up with the one above.
                    repeat(perRow - line.size) { Spacer(GlanceModifier.defaultWeight()) }
                }
            }
        }
    }

    @Composable
    private fun androidx.glance.layout.RowScope.CategoryButton(
        context: Context, ink: WidgetInk, category: CategoryEntity, disc: androidx.compose.ui.unit.Dp,
    ) {
        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .clickable(actionStartActivity(categoryIntent(context, category))),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconDisc(context, CategoryIconCatalog.iconFor(category.iconKey), categoryColor(category), disc)
            Spacer(GlanceModifier.height(4.dp))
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
        val month = widgetMoney(snapshot.monthExpenseMinor, snapshot.currency, snapshot.hideAmounts) + if (size.width >= 220.dp) " this month" else " in ${monthName()}"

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
                WeekOfBars(context, ink, snapshot, size.width - 32.dp, (size.height - 106.dp).coerceIn(28.dp, 96.dp))
            }
            return
        }

        val bars = if (size.width >= 290.dp) 84.dp else 0.dp
        val buttons = if (size.width >= 250.dp) 88.dp else 40.dp
        Row(
            modifier = cardModifier(ink, openAppIntent(context), vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetText("Spent today", ink.muted, 12.sp, FontWeight.Medium)
                WidgetText(number, ink.text, fitText(number, if (size.height < 8.dp + textHeight(context, 44)) 17f else 20f, size.width - 44.dp - bars - buttons), FontWeight.Bold)
                WidgetText(month, ink.muted, 12.sp)
            }
            if (bars > 0.dp) {
                DayBars(context, barAmounts(snapshot), ink.accent, ink.track, 72.dp, 36.dp)
                Spacer(GlanceModifier.width(12.dp))
            }
            AddButton(context, ink, TransactionType.EXPENSE)
            if (buttons > 40.dp) {
                Spacer(GlanceModifier.width(8.dp))
                AddButton(context, ink, TransactionType.INCOME)
            }
        }
    }
}

/** Where the month's budget stands, with a tick on the bar for today, and shortcuts underneath. */
internal class BudgetBarWidget : SnapshotGlanceWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val placedSize = DpSize(340.dp, 170.dp)

    @Composable
    override fun Content(context: Context, snapshot: WidgetSnapshot) {
        val ink = widgetInk(snapshot.widgetStyle)
        val size = LocalSize.current
        val pace = snapshot.pace
        val over = pace != null && pace.remainingMinor < 0L
        val inside = size.width - 32.dp
        val showShortcuts = size.height >= 156.dp
        val short = size.height < 112.dp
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

        Column(
            modifier = cardModifier(ink, openAppIntent(context), vertical = if (short) 8.dp else 12.dp),
            verticalAlignment = if (short) Alignment.CenterVertically else Alignment.Top,
        ) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    WidgetText(if (short && !narrow && pace != null) "$label · ${dayCount(pace.daysRemaining)} to go" else label, ink.muted, 12.sp, FontWeight.Medium)
                    WidgetText(number, if (over) ink.over else ink.text, fitText(number, if (short) 20f else 26f, inside - 52.dp), FontWeight.Bold)
                }
                AddButton(context, ink, TransactionType.EXPENSE)
            }
            if (short && pace == null) return@Column
            Spacer(GlanceModifier.defaultWeight())
            if (pace != null) {
                val used = pace.spentMinor.toFloat() / pace.budgetMinor
                Meter(
                    context, used, if (over) ink.over else ink.accent, ink.track, inside, thickness = if (short) 8.dp else 10.dp,
                    marker = today.dayOfMonth / today.lengthOfMonth().toFloat(), markerColor = ink.text,
                    describe = "${(used * 100).toInt()}% of the budget used",
                )
                if (!short) Spacer(GlanceModifier.height(4.dp))
                if (!short) Row(modifier = GlanceModifier.fillMaxWidth()) {
                    val spent = if (snapshot.hideAmounts) {
                        "${(used * 100).toInt()}% used"
                    } else {
                        "${widgetMoney(pace.spentMinor, snapshot.currency, false, compact = true)}${if (narrow) "" else " spent"} of ${widgetMoney(pace.budgetMinor, snapshot.currency, false, compact = true)}"
                    }
                    WidgetText(spent, ink.muted, 12.sp, modifier = GlanceModifier.defaultWeight())
                    if (!narrow) WidgetText("${dayCount(pace.daysRemaining)} to go", ink.muted, 12.sp)
                }
            } else {
                // Without a budget there's nothing to measure against, so show the week instead.
                val room = size.height - 78.dp - if (showShortcuts) 56.dp else 0.dp
                WeekOfBars(context, ink, snapshot, inside, room.coerceIn(18.dp, 96.dp))
            }
            if (showShortcuts) {
                Spacer(GlanceModifier.defaultWeight())
                val count = (inside / 56.dp).toInt().coerceIn(2, 5)
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    snapshot.moreCategories.take(count).forEachIndexed { i, category ->
                        if (i > 0) Spacer(GlanceModifier.width(8.dp))
                        Box(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .height(40.dp)
                                .roundedBg(ink.tile, 14.dp)
                                .clickable(actionStartActivity(categoryIntent(context, category))),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconDisc(context, CategoryIconCatalog.iconFor(category.iconKey), categoryColor(category), 28.dp)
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
        DayBars(context, barAmounts(snapshot), ink.accent, ink.track, width, if (labels) height - 18.dp else height)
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

private fun categoryColor(category: CategoryEntity) = ColorProvider(Color(category.colorHex or 0xFF000000L))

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
