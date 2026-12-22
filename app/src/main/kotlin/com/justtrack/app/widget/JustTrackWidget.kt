package com.justtrack.app.widget

import com.justtrack.app.domain.moneyIn
import com.justtrack.app.domain.mySpendIn
import com.justtrack.app.data.local.getInstance
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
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
import androidx.glance.appwidget.PreviewSizeMode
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
import com.justtrack.app.data.local.UserPreferences
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PeriodFilter
import com.justtrack.app.domain.PeriodWindow
import com.justtrack.app.domain.SpendAnalysisHelper
import com.justtrack.app.domain.mySpendMinor
import java.time.LocalDate
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinDayOfWeek
import kotlinx.datetime.toKotlinLocalDate
import java.time.YearMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Bumped on every refresh; widgets watch it so a still-running Glance session reloads its data. */
internal val WidgetRefreshKey = longPreferencesKey("just_track_widget_refresh_stamp")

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
        // Widgets keep showing your own numbers while show mode is on.
        if (com.justtrack.app.DemoMode.isOn(appContext)) return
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
                    ChatsWidget(),
                    TripWidget(),
                    ListWidget(),
                    MetroWidget(),
                    TicketWidget(),
                )
                // Side by side, so the last one doesn't wait for all the others.
                coroutineScope {
                    widgets.forEach { widget ->
                        runCatching { manager.getGlanceIds(widget.javaClass) }.getOrDefault(emptyList()).forEach { glanceId ->
                            launch {
                                runCatching {
                                    updateAppWidgetState(appContext, glanceId) { it[WidgetRefreshKey] = stamp }
                                    widget.update(appContext, glanceId)
                                }
                            }
                        }
                    }
                }
            }
            runCatching { WidgetPickerPreviews.publish(appContext) }
        }
    }
}

/**
 * Glance only calls provideGlance() when a session starts; later update() calls just recompose the
 * running session. Loading data once outside the composition therefore showed stale numbers whenever a
 * refresh landed while the session was alive (e.g. logging two expenses in a row). Data now reloads
 * inside the composition, keyed on a refresh stamp stored in the widget's Glance state.
 */
internal abstract class LiveWidget<T : Any> : GlanceAppWidget() {
    abstract suspend fun load(context: Context): T

    /** Made-up data for the widget picker, which shows it before anything is placed. */
    abstract fun sample(context: Context): T

    /** The size it has when first placed. */
    abstract val placedSize: DpSize

    override val previewSizeMode: PreviewSizeMode get() = SizeMode.Responsive(setOf(placedSize))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = load(context)
        provideContent {
            val stamp = currentState(WidgetRefreshKey) ?: 0L
            val snapshot by produceState(initialValue = initial, stamp) {
                value = load(context)
            }
            GlanceTheme {
                Content(context, snapshot)
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val sample = sample(context)
        provideContent { GlanceTheme { Content(context, sample) } }
    }

    @Composable
    abstract fun Content(context: Context, snapshot: T)
}

internal abstract class SnapshotGlanceWidget : LiveWidget<WidgetSnapshot>() {
    override suspend fun load(context: Context) = loadWidgetSnapshot(context)
    override fun sample(context: Context) = WidgetSamples.money(context)
}

/**
 * Rounded background that works on every Android version: Glance's cornerRadius() only applies on
 * Android 12+, so older phones got square, edge-to-edge blocks. There we draw a tinted rounded shape.
 */
internal fun GlanceModifier.roundedBg(color: ColorProvider, radius: Dp): GlanceModifier =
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

/** How this month's budget is going, or null without one. */
internal suspend fun monthPace(context: Context, prefs: UserPreferences, accountId: Long?, today: LocalDate = LocalDate.now()): WidgetPaceInfo? {
    if (prefs.monthlyBudgetMinor <= 0L) return null
    val month = YearMonth.from(today)
    val spent = JustTrackDatabase.getInstance(context).transactionDao()
        .observeInPeriod(month.atDay(1).toEpochDay(), today.toEpochDay(), accountId)
        .first()
        .filter {
            it.type == TransactionType.EXPENSE &&
                !it.excludeFromBudget &&
                (!prefs.excludeOutliersFromDailyAvg || !SpendAnalysisHelper.isFixedCategoryName(it.categoryName))
        }
        .sumOf { it.mySpendIn(prefs.defaultCurrency) }
    val remaining = prefs.monthlyBudgetMinor - spent
    val daysRemaining = (month.lengthOfMonth() - today.dayOfMonth + 1).coerceAtLeast(1)
    return WidgetPaceInfo(
        budgetMinor = prefs.monthlyBudgetMinor,
        spentMinor = spent,
        remainingMinor = remaining,
        safePerDayMinor = if (remaining > 0L) remaining / daysRemaining else 0L,
        daysRemaining = daysRemaining,
    )
}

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
    /** The last seven days, today last. */
    val recentDaysMinor: List<Long> = emptyList(),
    /** More shortcuts than [quickCategories], for widgets with room for them. */
    val moreCategories: List<CategoryEntity> = quickCategories,
)

private class WidgetTotals(val incomeMinor: Long, val expenseMinor: Long)

/** What came in and what you spent, each entry turned into [currency] first. Money held for a friend isn't income. */
private suspend fun totalsIn(db: JustTrackDatabase, startEpochDay: Long, endEpochDay: Long, accountId: Long?, currency: String): WidgetTotals {
    val rows = db.transactionDao().observeInPeriod(startEpochDay, endEpochDay, accountId).first()
        .filter { accountId == null || it.accountId == accountId }
    return WidgetTotals(
        incomeMinor = rows.filter { it.type == TransactionType.INCOME && it.via != "held" }.sumOf { moneyIn(it.amountMinor, it.currency, currency) },
        expenseMinor = rows.filter { it.type == TransactionType.EXPENSE }.sumOf { it.mySpendIn(currency) },
    )
}

internal suspend fun loadWidgetSnapshot(context: Context): WidgetSnapshot = withContext(Dispatchers.IO) {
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
        val shownCurrency = targetAcc?.currency ?: prefs.defaultCurrency
        val totalBalance = targetAcc?.currentBalanceMinor
            ?: balances.sumOf { moneyIn(it.currentBalanceMinor, it.currency, shownCurrency) }
        val periodFilter = PeriodFilter.entries.firstOrNull { it.name == prefs.widgetPeriod }
            ?: PeriodFilter.MONTH
        val window = PeriodWindow(periodFilter, today.toKotlinLocalDate(), weekStart = prefs.weekStart.toKotlinDayOfWeek())
        val cappedPeriodEnd = minOf(window.endEpochDay, todayEpochDay)
        val totals = totalsIn(
            db = db,
            startEpochDay = window.startEpochDay,
            endEpochDay = cappedPeriodEnd,
            accountId = targetAcc?.accountId,
            currency = shownCurrency,
        )
        val todayTotals = totalsIn(
            db = db,
            startEpochDay = todayEpochDay,
            endEpochDay = todayEpochDay,
            accountId = targetAcc?.accountId,
            currency = shownCurrency,
        )
        val ym = YearMonth.from(today)
        val monthStart = ym.atDay(1).toEpochDay()
        val monthEnd = minOf(ym.atEndOfMonth().toEpochDay(), todayEpochDay)
        val monthTotals = totalsIn(
            db = db,
            startEpochDay = monthStart,
            endEpochDay = monthEnd,
            accountId = targetAcc?.accountId,
            currency = shownCurrency,
        )
        val recentDays = db.transactionDao()
            .observeInPeriod(todayEpochDay - 6, todayEpochDay, targetAcc?.accountId)
            .first()
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.dateEpochDay }
        var quickCategories = db.categoryDao().getWidgetCategories(limit = 5)
        if (quickCategories.isEmpty()) {
            quickCategories = PresetCatalog.defaultCategories
                .filter { !it.isArchived }
                .take(5)
        }
        val currency = shownCurrency

        val pace = monthPace(context, prefs, targetAcc?.accountId)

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
            recentDaysMinor = (todayEpochDay - 6..todayEpochDay).map { day -> recentDays[day].orEmpty().sumOf { it.mySpendIn(shownCurrency) } },
            moreCategories = db.categoryDao().getWidgetCategories(limit = 10).ifEmpty { quickCategories },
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

internal fun openAppIntent(context: Context): Intent = Intent(context, MainActivity::class.java).apply {
    setPackage(context.packageName)
    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
}

internal fun entryIntent(context: Context, type: TransactionType, categoryId: Long? = null, tripName: String? = null): Intent {
    val uriStr = if (categoryId != null && categoryId > 0L) {
        "justtrack://entry?type=${type.name}&categoryId=$categoryId"
    } else {
        "justtrack://entry?type=${type.name}"
    }
    return Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = uriStr.toUri().let { uri ->
            if (tripName == null) uri else uri.buildUpon().appendQueryParameter("trip", tripName).build()
        }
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
internal fun resolveWidgetColors(style: WidgetStyle): WidgetColors {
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
    override val placedSize = DpSize(340.dp, 150.dp)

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
    val showFlows = snapshot.displayMetric != WidgetDisplayMetric.SPENT_ONLY && size.height >= 16.dp + textHeight(context, 39)
    val header = maxOf(40.dp, textHeight(context, if (showFlows) 39 else 28))
    val showShortcuts = snapshot.widgetStyle != WidgetStyle.COMPACT && size.height >= header + 59.dp + textHeight(context, 10)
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
                if (showFlows) {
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
