package com.justtrack.app.widget

import com.justtrack.app.data.local.getInstance
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.justtrack.app.MainActivity
import com.justtrack.app.R
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.PresetCatalog
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.WidgetDisplayMetric
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PeriodFilter
import com.justtrack.app.domain.PeriodWindow
import com.justtrack.app.domain.SpendAnalysisHelper
import java.time.LocalDate
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinDayOfWeek
import kotlinx.datetime.toKotlinLocalDate
import java.time.YearMonth
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Bumped on every refresh; widgets watch it so a still-running Glance session reloads its data. */
private val WidgetRefreshKey = longPreferencesKey("just_track_widget_refresh_stamp")

object JustTrackWidgetUpdater {
    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()

    fun refreshAllAsync(context: Context) {
        val appContext = context.applicationContext
        widgetScope.launch {
            refreshAll(appContext)
        }
    }

    suspend fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        withContext(NonCancellable + Dispatchers.IO) {
            refreshMutex.withLock {
                val manager = GlanceAppWidgetManager(appContext)
                val stamp = System.currentTimeMillis()
                val widgets: List<GlanceAppWidget> = listOf(
                    JustTrackWidget(),
                    PaceWidget(),
                    QuickCategoriesWidget(),
                    TodayPulseWidget(),
                    BudgetBarWidget(),
                )
                widgets.forEach { widget ->
                    runCatching {
                        manager.getGlanceIds(widget.javaClass).forEach { glanceId ->
                            runCatching {
                                updateAppWidgetState(appContext, glanceId) { it[WidgetRefreshKey] = stamp }
                                widget.update(appContext, glanceId)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Glance only calls provideGlance() when a session starts; later update() calls just recompose the
 * running session. Loading data once outside the composition therefore showed stale numbers whenever a
 * refresh landed while the session was alive (e.g. logging two expenses in a row). Data now reloads
 * inside the composition, keyed on a refresh stamp stored in the widget's Glance state.
 */
internal abstract class SnapshotGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = loadWidgetSnapshot(context)
        provideContent {
            val stamp = currentState(WidgetRefreshKey) ?: 0L
            val snapshot by produceState(initialValue = initial, stamp) {
                value = loadWidgetSnapshot(context)
            }
            GlanceTheme {
                Content(context, snapshot)
            }
        }
    }

    @Composable
    abstract fun Content(context: Context, snapshot: WidgetSnapshot)
}

/**
 * Rounded background that works on every Android version: Glance's cornerRadius() only applies on
 * Android 12+, so older phones got square, edge-to-edge blocks. There we draw a tinted rounded shape.
 */
private fun GlanceModifier.roundedBg(color: ColorProvider, radius: Dp): GlanceModifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        background(color).cornerRadius(radius)
    } else {
        val shapeRes = when {
            radius.value >= 18f -> R.drawable.widget_shape_r22
            radius.value >= 10f -> R.drawable.widget_shape_r14
            radius.value >= 6f -> R.drawable.widget_shape_r8
            else -> R.drawable.widget_shape_r4
        }
        background(ImageProvider(shapeRes), colorFilter = ColorFilter.tint(color))
    }

internal data class WidgetPaceInfo(
    val budgetMinor: Long,
    val spentMinor: Long,
    val remainingMinor: Long,
    val safePerDayMinor: Long,
    val daysRemaining: Int,
)

internal data class WidgetSnapshot(
    val accountLabel: String,
    val balanceMinor: Long,
    val periodIncomeMinor: Long,
    val periodExpenseMinor: Long,
    val todayExpenseMinor: Long,
    val monthExpenseMinor: Long,
    val periodLabel: String,
    val widgetStyle: WidgetStyle,
    val displayMetric: WidgetDisplayMetric,
    val hideAmounts: Boolean,
    val currency: String,
    val quickCategories: List<CategoryEntity>,
    val pace: WidgetPaceInfo?,
)

private suspend fun loadWidgetSnapshot(context: Context): WidgetSnapshot = withContext(Dispatchers.IO) {
    val prefs = runCatching { AppPreferences(context).state.value }.getOrNull()
        ?: return@withContext fallbackSnapshot()

    runCatching {
        val db = JustTrackDatabase.getInstance(context)
        val today = LocalDate.now()
        val todayEpochDay = today.toEpochDay()
        val balances = db.accountDao().getAccountBalancesOnce(todayEpochDay)
        val targetAcc = prefs.widgetAccountId?.let { idFilter ->
            balances.firstOrNull { it.accountId == idFilter }
        }
        val totalBalance = targetAcc?.currentBalanceMinor
            ?: balances.sumOf { it.currentBalanceMinor }
        val periodFilter = PeriodFilter.entries.firstOrNull { it.name == prefs.widgetPeriod }
            ?: PeriodFilter.MONTH
        val window = PeriodWindow(periodFilter, today.toKotlinLocalDate(), weekStart = prefs.weekStart.toKotlinDayOfWeek())
        val cappedPeriodEnd = minOf(window.endEpochDay, todayEpochDay)
        val totals = db.transactionDao().getPeriodTotalsOnce(
            startEpochDay = window.startEpochDay,
            endEpochDay = cappedPeriodEnd,
            accountId = targetAcc?.accountId,
        )
        val todayTotals = db.transactionDao().getPeriodTotalsOnce(
            startEpochDay = todayEpochDay,
            endEpochDay = todayEpochDay,
            accountId = targetAcc?.accountId,
        )
        val ym = YearMonth.from(today)
        val monthStart = ym.atDay(1).toEpochDay()
        val monthEnd = minOf(ym.atEndOfMonth().toEpochDay(), todayEpochDay)
        val monthTotals = db.transactionDao().getPeriodTotalsOnce(
            startEpochDay = monthStart,
            endEpochDay = monthEnd,
            accountId = targetAcc?.accountId,
        )
        var quickCategories = db.categoryDao().getWidgetCategories(limit = 5)
        if (quickCategories.isEmpty()) {
            quickCategories = PresetCatalog.defaultCategories
                .filter { !it.isArchived }
                .take(5)
        }
        val currency = targetAcc?.currency
            ?: balances.firstOrNull()?.currency
            ?: prefs.defaultCurrency

        val pace = if (prefs.monthlyBudgetMinor > 0L) {
            val monthTxs = db.transactionDao()
                .observeInPeriod(monthStart, monthEnd, targetAcc?.accountId)
                .first()
            val regularSpent = monthTxs
                .filter {
                    it.type == TransactionType.EXPENSE &&
                        !it.excludeFromBudget &&
                        (!prefs.excludeOutliersFromDailyAvg || !SpendAnalysisHelper.isFixedCategoryName(it.categoryName))
                }
                .sumOf { it.amountMinor }
            val remaining = prefs.monthlyBudgetMinor - regularSpent
            val daysRemaining = (ym.lengthOfMonth() - today.dayOfMonth + 1).coerceAtLeast(1)
            val safePerDay = if (remaining > 0L) remaining / daysRemaining else 0L
            WidgetPaceInfo(
                budgetMinor = prefs.monthlyBudgetMinor,
                spentMinor = regularSpent,
                remainingMinor = remaining,
                safePerDayMinor = safePerDay,
                daysRemaining = daysRemaining,
            )
        } else {
            null
        }

        WidgetSnapshot(
            accountLabel = targetAcc?.name ?: "All",
            balanceMinor = totalBalance,
            periodIncomeMinor = totals.incomeMinor,
            periodExpenseMinor = totals.expenseMinor,
            todayExpenseMinor = todayTotals.expenseMinor,
            monthExpenseMinor = monthTotals.expenseMinor,
            periodLabel = periodFilter.label,
            widgetStyle = prefs.widgetStyle,
            displayMetric = prefs.widgetDisplayMetric,
            hideAmounts = prefs.widgetHideAmounts,
            currency = currency,
            quickCategories = quickCategories,
            pace = pace,
        )
    }.getOrElse {
        fallbackSnapshot(
            widgetStyle = prefs.widgetStyle,
            displayMetric = prefs.widgetDisplayMetric,
            hideAmounts = prefs.widgetHideAmounts,
            currency = prefs.defaultCurrency,
        )
    }
}

private fun fallbackSnapshot(
    widgetStyle: WidgetStyle = WidgetStyle.CLASSIC,
    displayMetric: WidgetDisplayMetric = WidgetDisplayMetric.SPENT_AND_RECEIVED,
    hideAmounts: Boolean = false,
    currency: String = "INR",
): WidgetSnapshot = WidgetSnapshot(
    accountLabel = "All",
    balanceMinor = 0L,
    periodIncomeMinor = 0L,
    periodExpenseMinor = 0L,
    todayExpenseMinor = 0L,
    monthExpenseMinor = 0L,
    periodLabel = "Month",
    widgetStyle = widgetStyle,
    displayMetric = displayMetric,
    hideAmounts = hideAmounts,
    currency = currency,
    quickCategories = PresetCatalog.defaultCategories.take(5),
    pace = null,
)

private fun openAppIntent(context: Context): Intent = Intent(context, MainActivity::class.java).apply {
    setPackage(context.packageName)
    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
}

private fun entryIntent(context: Context, type: TransactionType, categoryId: Long? = null): Intent {
    val uriStr = if (categoryId != null && categoryId > 0L) {
        "justtrack://entry?type=${type.name}&categoryId=$categoryId"
    } else {
        "justtrack://entry?type=${type.name}"
    }
    return Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = uriStr.toUri()
        setPackage(context.packageName)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
}

internal data class WidgetColors(
    val cardBg: ColorProvider,
    val pillBg: ColorProvider,
    val textPrimary: ColorProvider,
    val textMuted: ColorProvider,
    val expenseColor: ColorProvider,
    val incomeColor: ColorProvider,
)

@Composable
private fun resolveWidgetColors(style: WidgetStyle): WidgetColors {
    val cardBg = when (style) {
        WidgetStyle.TINTED -> DayNightColorProvider(day = Color(0xFFD8F3E8), night = Color(0xFF16382C))
        WidgetStyle.DARK_AMOLED -> ColorProvider(Color(0xFF0A0C0E))
        WidgetStyle.MINIMAL_GLASS -> DayNightColorProvider(day = Color(0xE6F4F6F8), night = Color(0xCC1E2329))
        WidgetStyle.CLASSIC, WidgetStyle.COMPACT -> DayNightColorProvider(day = Color(0xFFFCFCFD), night = Color(0xFF181C20))
    }
    val pillBg = when (style) {
        WidgetStyle.TINTED -> DayNightColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF214A3B))
        WidgetStyle.DARK_AMOLED -> ColorProvider(Color(0xFF1A1E24))
        WidgetStyle.MINIMAL_GLASS -> DayNightColorProvider(day = Color(0xFFE5EAEF), night = Color(0xFF2B3139))
        WidgetStyle.CLASSIC, WidgetStyle.COMPACT -> DayNightColorProvider(day = Color(0xFFF0F3F5), night = Color(0xFF23282E))
    }
    val textPrimary = when (style) {
        WidgetStyle.TINTED -> DayNightColorProvider(day = Color(0xFF0B291E), night = Color(0xFFE6F7F0))
        WidgetStyle.DARK_AMOLED -> ColorProvider(Color(0xFFF1F3F4))
        WidgetStyle.MINIMAL_GLASS -> DayNightColorProvider(day = Color(0xFF121518), night = Color(0xFFF1F3F4))
        WidgetStyle.CLASSIC, WidgetStyle.COMPACT -> DayNightColorProvider(day = Color(0xFF121518), night = Color(0xFFF1F3F4))
    }
    val textMuted = when (style) {
        WidgetStyle.TINTED -> DayNightColorProvider(day = Color(0xFF2E5C4A), night = Color(0xFFAAD8C5))
        WidgetStyle.DARK_AMOLED -> ColorProvider(Color(0xFFB5BDC4))
        WidgetStyle.MINIMAL_GLASS -> DayNightColorProvider(day = Color(0xFF5A636E), night = Color(0xFFB5BDC4))
        WidgetStyle.CLASSIC, WidgetStyle.COMPACT -> DayNightColorProvider(day = Color(0xFF5A636E), night = Color(0xFFAAB2BC))
    }
    return WidgetColors(
        cardBg = cardBg,
        pillBg = pillBg,
        textPrimary = textPrimary,
        textMuted = textMuted,
        expenseColor = ColorProvider(Color(0xFFE05252)),
        incomeColor = ColorProvider(Color(0xFF1F9D5A)),
    )
}

internal class JustTrackWidget : SnapshotGlanceWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    @Composable
    override fun Content(context: Context, snapshot: WidgetSnapshot) {
        JustTrackWidgetContent(context = context, snapshot = snapshot)
    }
}

@Composable
private fun JustTrackWidgetContent(
    context: Context,
    snapshot: WidgetSnapshot,
) {
    val size = LocalSize.current
    val showShortcuts = snapshot.widgetStyle != WidgetStyle.COMPACT && size.height >= 96.dp
    val colors = resolveWidgetColors(snapshot.widgetStyle)

    val expenseIntent = entryIntent(context, TransactionType.EXPENSE)
    val incomeIntent = entryIntent(context, TransactionType.INCOME)
    val appIntent = openAppIntent(context)

    val headlineValue = when (snapshot.displayMetric) {
        WidgetDisplayMetric.SPENT_AND_RECEIVED, WidgetDisplayMetric.SPENT_ONLY ->
            if (snapshot.hideAmounts) "Spent ••••"
            else "Spent ${MoneyFormat.format(snapshot.periodExpenseMinor, snapshot.currency)}"
        WidgetDisplayMetric.NET_BALANCE ->
            if (snapshot.hideAmounts) "••••"
            else MoneyFormat.format(snapshot.balanceMinor, snapshot.currency)
        WidgetDisplayMetric.DAILY_PACE -> {
            val pace = snapshot.pace
            if (pace == null) {
                if (snapshot.hideAmounts) "Spent ••••"
                else "Spent ${MoneyFormat.format(snapshot.periodExpenseMinor, snapshot.currency)}"
            } else if (snapshot.hideAmounts) {
                "Pace ••••/day"
            } else if (pace.remainingMinor < 0L) {
                "Over ${MoneyFormat.formatCompact(-pace.remainingMinor, snapshot.currency)}"
            } else {
                "${MoneyFormat.formatCompact(pace.safePerDayMinor, snapshot.currency)}/day left"
            }
        }
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .roundedBg(colors.cardBg, 22.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(appIntent)),
            ) {
                Text(
                    text = "just.track • ${snapshot.periodLabel}",
                    style = TextStyle(color = colors.textMuted, fontSize = 11.sp),
                )
                Text(
                    text = headlineValue,
                    style = TextStyle(
                        color = colors.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                if (size.height >= 64.dp && snapshot.displayMetric != WidgetDisplayMetric.SPENT_ONLY) {
                    val incStr = if (snapshot.hideAmounts) "••••" else "+${MoneyFormat.formatCompact(snapshot.periodIncomeMinor, snapshot.currency)}"
                    val expStr = if (snapshot.hideAmounts) "••••" else "-${MoneyFormat.formatCompact(snapshot.periodExpenseMinor, snapshot.currency)}"
                    val paceStr = snapshot.pace?.let { p ->
                        if (snapshot.hideAmounts) null
                        else if (p.remainingMinor < 0L) "Over pace"
                        else "Pace ${MoneyFormat.formatCompact(p.safePerDayMinor, snapshot.currency)}/d (${p.daysRemaining}d)"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = incStr,
                            style = TextStyle(color = colors.incomeColor, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        )
                        Spacer(GlanceModifier.width(6.dp))
                        Text(
                            text = expStr,
                            style = TextStyle(color = colors.expenseColor, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        )
                        if (paceStr != null) {
                            Spacer(GlanceModifier.width(6.dp))
                            Text(
                                text = "• $paceStr",
                                style = TextStyle(color = colors.textMuted, fontSize = 10.sp),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Box(
                modifier = GlanceModifier
                    .size(40.dp)
                    .roundedBg(colors.expenseColor, 20.dp)
                    .clickable(actionStartActivity(expenseIntent)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_minus),
                    contentDescription = "Add Expense",
                    modifier = GlanceModifier.size(22.dp),
                )
            }
            Spacer(GlanceModifier.width(8.dp))
            Box(
                modifier = GlanceModifier
                    .size(40.dp)
                    .roundedBg(colors.incomeColor, 20.dp)
                    .clickable(actionStartActivity(incomeIntent)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_add),
                    contentDescription = "Add Income",
                    modifier = GlanceModifier.size(22.dp),
                )
            }
        }

        if (showShortcuts && snapshot.quickCategories.isNotEmpty()) {
            Spacer(GlanceModifier.height(8.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                snapshot.quickCategories.take(5).forEachIndexed { idx, cat ->
                    if (idx > 0) Spacer(GlanceModifier.width(6.dp))
                    val catIntent = entryIntent(context, TransactionType.EXPENSE, cat.id.takeIf { it > 0L })
                    val catColor = ColorProvider(Color(cat.colorHex or 0xFF000000L))
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .roundedBg(colors.pillBg, 14.dp)
                            .clickable(actionStartActivity(catIntent))
                            .padding(vertical = 5.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .size(22.dp)
                                .roundedBg(catColor, 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cat.name.take(1).uppercase(),
                                style = TextStyle(
                                    color = ColorProvider(Color.White),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                        Spacer(GlanceModifier.height(3.dp))
                        Text(
                            text = cat.name.take(7),
                            style = TextStyle(color = colors.textPrimary, fontSize = 10.sp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

class JustTrackWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = JustTrackWidget()
}

internal class PaceWidget : SnapshotGlanceWidget() {
    override val sizeMode: SizeMode = SizeMode.Single

    @Composable
    override fun Content(context: Context, snapshot: WidgetSnapshot) {
                val colors = resolveWidgetColors(snapshot.widgetStyle)
                val appIntent = openAppIntent(context)
                val expenseIntent = entryIntent(context, TransactionType.EXPENSE)
                val pace = snapshot.pace

                Row(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .roundedBg(colors.cardBg, 20.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(appIntent)),
                    ) {
                        Text(
                            text = "Daily Pace",
                            style = TextStyle(color = colors.textMuted, fontSize = 11.sp),
                        )
                        if (pace == null) {
                            Text(
                                text = if (snapshot.hideAmounts) "Today ••••" else "Today ${MoneyFormat.formatCompact(snapshot.todayExpenseMinor, snapshot.currency)}",
                                style = TextStyle(color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Set monthly budget in Settings",
                                style = TextStyle(color = colors.textMuted, fontSize = 10.sp),
                            )
                        } else {
                            val title = when {
                                snapshot.hideAmounts -> "••••/day"
                                pace.remainingMinor < 0L -> "Over ${MoneyFormat.formatCompact(-pace.remainingMinor, snapshot.currency)}"
                                else -> "${MoneyFormat.formatCompact(pace.safePerDayMinor, snapshot.currency)}/day"
                            }
                            Text(
                                text = title,
                                style = TextStyle(
                                    color = if (pace.remainingMinor < 0L) colors.expenseColor else colors.incomeColor,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            val sub = if (snapshot.hideAmounts) {
                                "${pace.daysRemaining}d left"
                            } else {
                                "${MoneyFormat.formatCompact(pace.spentMinor, snapshot.currency)} / ${MoneyFormat.formatCompact(pace.budgetMinor, snapshot.currency)} • ${pace.daysRemaining}d left"
                            }
                            Text(
                                text = sub,
                                style = TextStyle(color = colors.textMuted, fontSize = 10.sp),
                                maxLines = 1,
                            )
                        }
                    }
                    Box(
                        modifier = GlanceModifier
                            .size(38.dp)
                            .roundedBg(colors.expenseColor, 19.dp)
                            .clickable(actionStartActivity(expenseIntent)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_minus),
                            contentDescription = "Add Expense",
                            modifier = GlanceModifier.size(20.dp),
                        )
                    }
                }
    }
}

class PaceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PaceWidget()
}

internal class QuickCategoriesWidget : SnapshotGlanceWidget() {
    override val sizeMode: SizeMode = SizeMode.Single

    @Composable
    override fun Content(context: Context, snapshot: WidgetSnapshot) {
                val colors = resolveWidgetColors(snapshot.widgetStyle)
                val cats = snapshot.quickCategories.take(4)
                Row(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .roundedBg(colors.cardBg, 20.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (cats.isEmpty()) {
                        Text(
                            text = "just.track • Quick Categories",
                            style = TextStyle(color = colors.textMuted, fontSize = 12.sp),
                            modifier = GlanceModifier.clickable(actionStartActivity(openAppIntent(context))),
                        )
                    } else {
                        cats.forEach { cat ->
                            val catIntent = entryIntent(context, TransactionType.EXPENSE, cat.id.takeIf { it > 0L })
                            val catColor = ColorProvider(Color(cat.colorHex or 0xFF000000L))
                            Box(
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .padding(horizontal = 3.dp),
                            ) {
                                Column(
                                    modifier = GlanceModifier
                                        .fillMaxWidth()
                                        .roundedBg(colors.pillBg, 14.dp)
                                        .clickable(actionStartActivity(catIntent))
                                        .padding(vertical = 5.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        modifier = GlanceModifier
                                            .size(22.dp)
                                            .roundedBg(catColor, 11.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = cat.name.take(1).uppercase(),
                                            style = TextStyle(
                                                color = ColorProvider(Color.White),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                    Spacer(GlanceModifier.height(3.dp))
                                    Text(
                                        text = cat.name.take(8),
                                        style = TextStyle(color = colors.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
    }
}

class QuickCategoriesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickCategoriesWidget()
}

internal class TodayPulseWidget : SnapshotGlanceWidget() {
    override val sizeMode: SizeMode = SizeMode.Single

    @Composable
    override fun Content(context: Context, snapshot: WidgetSnapshot) {
                val colors = resolveWidgetColors(snapshot.widgetStyle)
                val appIntent = openAppIntent(context)
                val expenseIntent = entryIntent(context, TransactionType.EXPENSE)
                val incomeIntent = entryIntent(context, TransactionType.INCOME)

                Row(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .roundedBg(colors.cardBg, 20.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(appIntent)),
                    ) {
                        Text(
                            text = "Today",
                            style = TextStyle(color = colors.textMuted, fontSize = 10.sp),
                        )
                        Text(
                            text = if (snapshot.hideAmounts) "••••" else MoneyFormat.formatCompact(snapshot.todayExpenseMinor, snapshot.currency),
                            style = TextStyle(color = colors.expenseColor, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    }
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(appIntent)),
                    ) {
                        Text(
                            text = "This Month",
                            style = TextStyle(color = colors.textMuted, fontSize = 10.sp),
                        )
                        Text(
                            text = if (snapshot.hideAmounts) "••••" else MoneyFormat.formatCompact(snapshot.monthExpenseMinor, snapshot.currency),
                            style = TextStyle(color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    }
                    Box(
                        modifier = GlanceModifier
                            .size(36.dp)
                            .roundedBg(colors.expenseColor, 18.dp)
                            .clickable(actionStartActivity(expenseIntent)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_minus),
                            contentDescription = "Add Expense",
                            modifier = GlanceModifier.size(18.dp),
                        )
                    }
                    Spacer(GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(36.dp)
                            .roundedBg(colors.incomeColor, 18.dp)
                            .clickable(actionStartActivity(incomeIntent)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_add),
                            contentDescription = "Add Income",
                            modifier = GlanceModifier.size(18.dp),
                        )
                    }
                }
    }
}

class TodayPulseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayPulseWidget()
}

internal class BudgetBarWidget : SnapshotGlanceWidget() {
    override val sizeMode: SizeMode = SizeMode.Single

    @Composable
    override fun Content(context: Context, snapshot: WidgetSnapshot) {
                val colors = resolveWidgetColors(snapshot.widgetStyle)
                val appIntent = openAppIntent(context)
                val pace = snapshot.pace
                val progress = if (pace != null && pace.budgetMinor > 0L) {
                    (pace.spentMinor.toFloat() / pace.budgetMinor.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val pct = (progress * 100f).roundToInt()

                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .roundedBg(colors.cardBg, 22.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(actionStartActivity(appIntent)),
                    ) {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (pace != null) {
                                    if (snapshot.hideAmounts) "Monthly Budget ($pct%)"
                                    else "Budget • ${MoneyFormat.formatCompact(pace.spentMinor, snapshot.currency)} / ${MoneyFormat.formatCompact(pace.budgetMinor, snapshot.currency)}"
                                } else {
                                    "Monthly Spend • ${MoneyFormat.formatCompact(snapshot.monthExpenseMinor, snapshot.currency)}"
                                },
                                style = TextStyle(color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                modifier = GlanceModifier.defaultWeight(),
                                maxLines = 1,
                            )
                            if (pace != null) {
                                Text(
                                    text = "$pct%",
                                    style = TextStyle(
                                        color = if (pace.remainingMinor < 0L) colors.expenseColor else colors.incomeColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        }
                        if (pace != null) {
                            Spacer(GlanceModifier.height(6.dp))
                            val barColor = if (pace.remainingMinor < 0L) colors.expenseColor else colors.incomeColor
                            val filledSegments = (progress * 8f).roundToInt().coerceIn(0, 8)
                            Row(
                                modifier = GlanceModifier.fillMaxWidth().height(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                for (seg in 0 until 8) {
                                    Box(
                                        modifier = GlanceModifier
                                            .defaultWeight()
                                            .height(8.dp)
                                            .padding(end = if (seg < 7) 3.dp else 0.dp),
                                    ) {
                                        Box(
                                            modifier = GlanceModifier
                                                .fillMaxSize()
                                                .roundedBg(if (seg < filledSegments) barColor else colors.pillBg, 4.dp),
                                        ) {}
                                    }
                                }
                            }
                        }
                    }
                    Spacer(GlanceModifier.height(8.dp))
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        snapshot.quickCategories.take(3).forEach { cat ->
                            val catIntent = entryIntent(context, TransactionType.EXPENSE, cat.id.takeIf { it > 0L })
                            val catColor = ColorProvider(Color(cat.colorHex or 0xFF000000L))
                            Box(
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .padding(horizontal = 3.dp),
                            ) {
                                Row(
                                    modifier = GlanceModifier
                                        .fillMaxWidth()
                                        .roundedBg(colors.pillBg, 12.dp)
                                        .clickable(actionStartActivity(catIntent))
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = GlanceModifier
                                            .size(16.dp)
                                            .roundedBg(catColor, 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = cat.name.take(1).uppercase(),
                                            style = TextStyle(color = ColorProvider(Color.White), fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                        )
                                    }
                                    Spacer(GlanceModifier.width(4.dp))
                                    Text(
                                        text = cat.name.take(7),
                                        style = TextStyle(color = colors.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
    }
}

class BudgetBarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BudgetBarWidget()
}
