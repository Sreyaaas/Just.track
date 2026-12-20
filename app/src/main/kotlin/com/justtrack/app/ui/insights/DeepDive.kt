package com.justtrack.app.ui.insights

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.SpendDeepDive
import com.justtrack.app.domain.mySpendMinor
import com.justtrack.app.ui.components.SpendVia
import com.justtrack.app.ui.components.Via
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private enum class DiveTab(val label: String) { WHERE("Apps & shops"), PEAKS("Peaks"), PAID("Paid with") }

/**
 * The deep dive: every app and shop the money went through, with how often, how much each time and the change on
 * the period before; the peaks; and what it was paid with. Tap any row for its entries.
 */
@Composable
internal fun DeepDive(
    current: List<TransactionDetailRow>,
    before: List<TransactionDetailRow>,
    start: kotlinx.datetime.LocalDate,
    countedEnd: kotlinx.datetime.LocalDate,
    previousName: String,
    currency: String,
    masked: Boolean,
    onEditTransaction: (TransactionDetailRow) -> Unit,
) {
    fun money(m: Long) = MoneyFormat.format(m, currency, masked = masked)
    fun compact(m: Long) = MoneyFormat.formatCompact(m, currency, masked = masked)
    var tab by remember { mutableStateOf(DiveTab.WHERE) }
    val colors = LocalTrackerColors.current

    val places = remember(current, before) { SpendDeepDive.places(current, before) { it.via } }
    val channels = remember(current) {
        SpendDeepDive.channels(current) { tx ->
            val via = SpendVia.of(tx.via)
            when {
                via == null -> SpendDeepDive.Channel.UNSAID
                SpendVia.isOffline(via) -> SpendDeepDive.Channel.IN_STORE
                else -> SpendDeepDive.Channel.ONLINE
            }
        }
    }
    val accounts = remember(current, before) { SpendDeepDive.places(current, before) { it.accountName } }
    val peaks = remember(current, start, countedEnd) { SpendDeepDive.peaks(current, start, countedEnd) }
    val times = remember(current) { SpendDeepDive.timesOfDay(current, kotlinx.datetime.TimeZone.currentSystemDefault()) }

    Section(title = "Deep dive", subtitle = "Where, how and when it went, against $previousName") {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DiveTab.entries.forEach { t -> FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t.label) }) }
        }
        when (tab) {
            DiveTab.WHERE -> {
                if (channels.isNotEmpty()) ChannelBar(channels, ::compact)
                if (places.isEmpty()) {
                    Hint("Pick the app or shop when you add an expense (Swiggy, Rapido, Zudio, DMart…) and each one shows up here with how often and how much.")
                } else {
                    PlaceList(places, current, { SpendVia.of(it) }, ::money, ::compact, onEditTransaction, masked, currency)
                    val unsaid = channels.firstOrNull { it.channel == SpendDeepDive.Channel.UNSAID }
                    if (unsaid != null && unsaid.percent >= 20) Hint("${unsaid.percent}% isn't marked with an app or shop yet, so it's left out of this list.")
                }
            }
            DiveTab.PEAKS -> Peaks(peaks, times, ::money, ::compact, onEditTransaction, colors.expense)
            DiveTab.PAID -> {
                if (accounts.isEmpty()) Hint("Nothing spent in this stretch.")
                else PlaceList(accounts, current, { null }, ::money, ::compact, onEditTransaction, masked, currency, byAccount = true)
            }
        }
    }
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Online, in a shop, or not marked, as one bar. */
@Composable
private fun ChannelBar(channels: List<SpendDeepDive.ChannelShare>, compact: (Long) -> String) {
    val tints = mapOf(
        SpendDeepDive.Channel.ONLINE to MaterialTheme.colorScheme.primary,
        SpendDeepDive.Channel.IN_STORE to MaterialTheme.colorScheme.tertiary,
        SpendDeepDive.Channel.UNSAID to MaterialTheme.colorScheme.outlineVariant,
    )
    Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))) {
        channels.forEach { c -> Box(Modifier.weight(c.totalMinor.toFloat().coerceAtLeast(1f)).fillMaxHeight().background(tints.getValue(c.channel))) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        channels.forEach { c ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(tints.getValue(c.channel)))
                Spacer(Modifier.width(5.dp))
                Column {
                    Text(c.channel.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Text("${compact(c.totalMinor)} · ${c.percent}%", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

private fun dayName(d: kotlinx.datetime.DayOfWeek) =
    java.time.DayOfWeek.of(d.ordinal + 1).getDisplayName(TextStyle.SHORT, Locale.getDefault()) + "s"

/** A leaderboard: each app, shop or account, its bar, how often and how much each time, and the change. */
@Composable
private fun PlaceList(
    places: List<SpendDeepDive.Place>,
    current: List<TransactionDetailRow>,
    viaOf: (String) -> Via?,
    money: (Long) -> String,
    compact: (Long) -> String,
    onEditTransaction: (TransactionDetailRow) -> Unit,
    masked: Boolean,
    currency: String,
    byAccount: Boolean = false,
) {
    var open by remember { mutableStateOf<String?>(null) }
    var all by remember { mutableStateOf(false) }
    val top = places.first().totalMinor.toFloat()
    val colors = LocalTrackerColors.current
    (if (all) places else places.take(8)).forEach { p ->
        val via = viaOf(p.key)
        val isOpen = open == p.key
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = if (isOpen) null else p.key }.padding(horizontal = 4.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (via != null) com.justtrack.app.ui.components.ViaMark(via, 32.dp)
                else Box(contentAlignment = Alignment.Center, modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    Icon(if (byAccount) Icons.Rounded.AccountBalanceWallet else Icons.Rounded.Storefront, null, Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(via?.label ?: p.key, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        p.changePercent?.takeIf { kotlin.math.abs(it) >= 5 }?.let { c ->
                            Spacer(Modifier.width(6.dp))
                            Text(
                                (if (c > 0) "▲ " else "▼ ") + "${kotlin.math.abs(c)}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (c > 0) colors.expense else colors.income,
                            )
                        }
                        if (p.changePercent == null && p.beforeMinor == 0L) {
                            Spacer(Modifier.width(6.dp))
                            Text("new", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        Box(Modifier.fillMaxWidth((p.totalMinor / top).coerceIn(0.02f, 1f)).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                    }
                    Text(
                        listOfNotNull(
                            "${p.count} ${if (p.count == 1) "time" else "times"}",
                            "avg ${compact(p.averageMinor)}".takeIf { p.count > 1 },
                            p.usualDay?.let { "mostly ${dayName(it)}" },
                            p.topCategory?.takeIf { !byAccount || true },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(money(p.totalMinor), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                    Text("${p.percent}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            AnimatedVisibility(isOpen) {
                Column(Modifier.padding(start = 42.dp, top = 6.dp)) {
                    Text(
                        "Biggest ${compact(p.biggestMinor)} · last on ${LocalDate.ofEpochDay(p.lastDay).format(DateTimeFormatter.ofPattern("d MMM"))}" +
                            (if (p.beforeMinor > 0L) " · ${compact(p.beforeMinor)} before" else ""),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DrillDownTransactionList(
                        title = null,
                        transactions = current.filter { (if (byAccount) it.accountName else it.via) == p.key }.sortedByDescending { it.dateEpochDay }.take(15),
                        currency = currency, privacyBlur = masked, onEditTransaction = onEditTransaction,
                    )
                }
            }
        }
    }
    if (places.size > 8) TextButton(onClick = { all = !all }) { Text(if (all) "Show fewer" else "Show all ${places.size}") }
}

/** The biggest day and week, the busiest day, the time of day it goes, and the days nothing did. */
@Composable
private fun Peaks(
    peaks: SpendDeepDive.Peaks,
    times: List<SpendDeepDive.TimeShare>,
    money: (Long) -> String,
    compact: (Long) -> String,
    onEditTransaction: (TransactionDetailRow) -> Unit,
    hot: Color,
) {
    val day = DateTimeFormatter.ofPattern("EEE, d MMM")
    val short = DateTimeFormatter.ofPattern("d MMM")
    val big = peaks.day ?: run { Hint("Nothing spent in this stretch."); return }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        PeakTile("Biggest day", money(big.totalMinor), LocalDate.ofEpochDay(big.day).format(day), Modifier.weight(1f), hot)
        peaks.week?.let { w ->
            val a = LocalDate.ofEpochDay(w.day)
            PeakTile("Costliest week", money(w.totalMinor), "${a.format(short)} – ${a.plusDays(6).format(short)}", Modifier.weight(1f), hot)
        }
    }
    if (peaks.dayTop.isNotEmpty()) {
        Text("On the biggest day", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(top = 4.dp))
        peaks.dayTop.forEach { tx ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onEditTransaction(tx) }.padding(vertical = 4.dp)) {
                Text(tx.description.ifBlank { tx.categoryName ?: "Expense" }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(money(tx.mySpendMinor), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        PeakTile("No-spend days", "${peaks.noSpendDays} of ${peaks.countedDays}", "Longest run: ${peaks.longestNoSpend} ${if (peaks.longestNoSpend == 1) "day" else "days"}", Modifier.weight(1f), MaterialTheme.colorScheme.primary)
        PeakTile("Spent every day", "${peaks.longestSpending} ${if (peaks.longestSpending == 1) "day" else "days"}", "Longest run in a row", Modifier.weight(1f), MaterialTheme.colorScheme.tertiary)
    }
    peaks.busiestDay?.let { b ->
        Hint("Busiest day: ${LocalDate.ofEpochDay(b.day).format(day)}, ${b.count} spends adding up to ${compact(b.totalMinor)}.")
    }
    if (times.isNotEmpty()) {
        Text("Time of day", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(top = 6.dp))
        val most = times.maxOf { it.totalMinor }.coerceAtLeast(1L).toFloat()
        val peak = times.maxByOrNull { it.totalMinor }?.time
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth().height(110.dp)) {
            times.forEach { t ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom, modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Text(compact(t.totalMinor), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    Box(
                        Modifier.fillMaxWidth(0.7f).height((70 * (t.totalMinor / most)).coerceAtLeast(3f).dp).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(if (t.time == peak) hot else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    )
                    Text(t.time.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
        Hint("From entries added the same day they happened.")
    }
}

@Composable
private fun PeakTile(label: String, value: String, detail: String, modifier: Modifier, accent: Color) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = accent, maxLines = 1)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
