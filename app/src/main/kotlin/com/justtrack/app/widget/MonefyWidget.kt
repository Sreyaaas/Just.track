package com.justtrack.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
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
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.WidgetDisplayMetric
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PeriodFilter
import com.justtrack.app.domain.PeriodWindow
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MonefyWidgetUpdater {
    suspend fun refreshAll(context: Context) {
        runCatching {
            MonefyWidget().updateAll(context.applicationContext)
        }
    }
}

private data class WidgetSnapshot(
    val accountLabel: String,
    val balanceMinor: Long,
    val periodIncomeMinor: Long,
    val periodExpenseMinor: Long,
    val periodLabel: String,
    val widgetStyle: WidgetStyle,
    val displayMetric: WidgetDisplayMetric,
    val hideAmounts: Boolean,
    val currency: String,
    val quickCategories: List<CategoryEntity>,
)

class MonefyWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(220.dp, 56.dp),
            DpSize(260.dp, 120.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = withContext(Dispatchers.IO) {
            val db = JustTrackDatabase.getInstance(context)
            val prefs = AppPreferences(context).state.value
            val balances = db.accountDao().getAccountBalancesOnce()
            val targetAcc = prefs.widgetAccountId?.let { idFilter ->
                balances.firstOrNull { it.accountId == idFilter }
            }
            val totalBalance = targetAcc?.currentBalanceMinor
                ?: balances.sumOf { it.currentBalanceMinor }
            val periodFilter = PeriodFilter.entries.firstOrNull { it.name == prefs.widgetPeriod }
                ?: PeriodFilter.MONTH
            val window = PeriodWindow(periodFilter, LocalDate.now())
            val totals = db.transactionDao().getPeriodTotalsOnce(
                startEpochDay = window.startEpochDay,
                endEpochDay = window.endEpochDay,
                accountId = targetAcc?.accountId,
            )
            val quickCategories = db.categoryDao().getWidgetCategories(limit = 5)
            val currency = targetAcc?.currency
                ?: balances.firstOrNull()?.currency
                ?: prefs.defaultCurrency
            WidgetSnapshot(
                accountLabel = targetAcc?.name ?: "All",
                balanceMinor = totalBalance,
                periodIncomeMinor = totals.incomeMinor,
                periodExpenseMinor = totals.expenseMinor,
                periodLabel = periodFilter.label,
                widgetStyle = prefs.widgetStyle,
                displayMetric = prefs.widgetDisplayMetric,
                hideAmounts = prefs.widgetHideAmounts,
                currency = currency,
                quickCategories = quickCategories,
            )
        }

        provideContent {
            GlanceTheme {
                MonefyWidgetContent(context = context, snapshot = snapshot)
            }
        }
    }
}

@Composable
private fun MonefyWidgetContent(
    context: Context,
    snapshot: WidgetSnapshot,
) {
    val size = LocalSize.current
    val showShortcuts = snapshot.widgetStyle != WidgetStyle.COMPACT && size.height >= 100.dp

    val expenseIntent = Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = "justtrack://entry?type=${TransactionType.EXPENSE.name}".toUri()
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val incomeIntent = Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = "justtrack://entry?type=${TransactionType.INCOME.name}".toUri()
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }

    val cardBg = when (snapshot.widgetStyle) {
        WidgetStyle.TINTED -> GlanceTheme.colors.primaryContainer
        WidgetStyle.DARK_AMOLED -> ColorProvider(Color(0xFF0A0C0E))
        WidgetStyle.MINIMAL_GLASS -> ColorProvider(Color(0xCC1E2329))
        WidgetStyle.CLASSIC, WidgetStyle.COMPACT -> GlanceTheme.colors.surface
    }
    val pillBg = when (snapshot.widgetStyle) {
        WidgetStyle.TINTED -> GlanceTheme.colors.surface
        WidgetStyle.DARK_AMOLED -> ColorProvider(Color(0xFF1A1E24))
        WidgetStyle.MINIMAL_GLASS -> ColorProvider(Color(0x33FFFFFF))
        WidgetStyle.CLASSIC, WidgetStyle.COMPACT -> GlanceTheme.colors.secondaryContainer
    }
    val textPrimary = when (snapshot.widgetStyle) {
        WidgetStyle.TINTED -> GlanceTheme.colors.onPrimaryContainer
        WidgetStyle.DARK_AMOLED, WidgetStyle.MINIMAL_GLASS -> ColorProvider(Color(0xFFF1F3F4))
        WidgetStyle.CLASSIC, WidgetStyle.COMPACT -> GlanceTheme.colors.onSurface
    }
    val textMuted = when (snapshot.widgetStyle) {
        WidgetStyle.TINTED -> GlanceTheme.colors.onPrimaryContainer
        WidgetStyle.DARK_AMOLED, WidgetStyle.MINIMAL_GLASS -> ColorProvider(Color(0xFFB5BDC4))
        WidgetStyle.CLASSIC, WidgetStyle.COMPACT -> GlanceTheme.colors.onSurfaceVariant
    }
    val expenseColor = ColorProvider(Color(0xFFE05252))
    val incomeColor = ColorProvider(Color(0xFF1F9D5A))

    val headlineValue = when (snapshot.displayMetric) {
        WidgetDisplayMetric.SPENT_AND_RECEIVED, WidgetDisplayMetric.SPENT_ONLY ->
            if (snapshot.hideAmounts) "Spent ••••"
            else "Spent ${MoneyFormat.format(snapshot.periodExpenseMinor, snapshot.currency)}"
        WidgetDisplayMetric.NET_BALANCE ->
            if (snapshot.hideAmounts) "••••"
            else MoneyFormat.format(snapshot.balanceMinor, snapshot.currency)
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(cardBg)
            .cornerRadius(22.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(openAppIntent)),
            ) {
                Text(
                    text = "${snapshot.periodLabel} • ${snapshot.accountLabel}",
                    style = TextStyle(color = textMuted, fontSize = 11.sp),
                )
                Text(
                    text = headlineValue,
                    style = TextStyle(
                        color = textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                if (size.height >= 85.dp && snapshot.displayMetric != WidgetDisplayMetric.SPENT_ONLY) {
                    val incStr = if (snapshot.hideAmounts) "••••" else "+${MoneyFormat.formatCompact(snapshot.periodIncomeMinor, snapshot.currency)}"
                    val expStr = if (snapshot.hideAmounts) "••••" else "-${MoneyFormat.formatCompact(snapshot.periodExpenseMinor, snapshot.currency)}"
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = incStr,
                            style = TextStyle(color = incomeColor, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        )
                        Spacer(GlanceModifier.width(8.dp))
                        Text(
                            text = expStr,
                            style = TextStyle(color = expenseColor, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }

            Box(
                modifier = GlanceModifier
                    .size(40.dp)
                    .background(expenseColor)
                    .cornerRadius(20.dp)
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
                    .background(incomeColor)
                    .cornerRadius(20.dp)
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
            Spacer(GlanceModifier.height(10.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                snapshot.quickCategories.take(5).forEachIndexed { idx, cat ->
                    if (idx > 0) Spacer(GlanceModifier.width(6.dp))
                    val catIntent = Intent(context, MainActivity::class.java).apply {
                        action = Intent.ACTION_VIEW
                        data = "justtrack://entry?type=${TransactionType.EXPENSE.name}&categoryId=${cat.id}".toUri()
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    val catColor = ColorProvider(Color(cat.colorHex))
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(pillBg)
                            .cornerRadius(14.dp)
                            .clickable(actionStartActivity(catIntent))
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .size(24.dp)
                                .background(catColor)
                                .cornerRadius(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cat.name.take(1).uppercase(),
                                style = TextStyle(
                                    color = ColorProvider(Color.White),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                        Spacer(GlanceModifier.height(3.dp))
                        Text(
                            text = cat.name.take(7),
                            style = TextStyle(color = textPrimary, fontSize = 10.sp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

class MonefyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MonefyWidget()
}
