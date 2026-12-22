package com.justtrack.app.ui.home

import com.justtrack.app.ui.components.sheetScroll
import com.justtrack.app.ui.components.ModalBottomSheet
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.MonthRecap
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.mySpendIn
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private const val PREFS = "just_track_recap"

/**
 * Last month in a few numbers, on Home for the first week of a month until it's closed.
 * Everything is worked out on the phone from the entries already there.
 */
@Composable
internal fun MonthRecapCard(rows: List<TransactionDetailRow>, currency: String, today: LocalDate = LocalDate.now()) {
    if (today.dayOfMonth > 7) return
    val context = LocalContext.current
    val month = YearMonth.from(today).minusMonths(1)
    val key = "closed_$month"
    var closed by remember(key) { mutableStateOf(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(key, false)) }
    if (closed) return
    val recap = remember(rows, currency, month) { recapFor(rows, month, currency) } ?: return
    var open by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val masked = LocalPrivacyBlur.current
    val monthName = month.format(DateTimeFormatter.ofPattern("MMMM"))

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cs.secondaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { open = true },
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(cs.secondary.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.CalendarMonth, null, tint = cs.secondary, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Your $monthName recap", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "${MoneyFormat.format(recap.spentMinor, currency, masked = masked)} spent" + (recap.changePercent?.let { " · ${changeText(it)}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            IconButton(onClick = {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(key, true).apply()
                closed = true
            }) { Icon(Icons.Rounded.Close, "Hide the recap", modifier = Modifier.size(18.dp)) }
        }
    }
    if (open) MonthRecapSheet(recap, monthName, masked) { open = false }
}

private fun recapFor(rows: List<TransactionDetailRow>, month: YearMonth, currency: String): MonthRecap? {
    val before = month.minusMonths(1)
    return MonthRecap.build(
        rows,
        month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay(),
        before.atDay(1).toEpochDay(), before.atEndOfMonth().toEpochDay(),
        currency,
    )
}

private fun changeText(percent: Int): String = when {
    percent > 0 -> "$percent% more than the month before"
    percent < 0 -> "${abs(percent)}% less than the month before"
    else -> "same as the month before"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthRecapSheet(recap: MonthRecap, monthName: String, masked: Boolean, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val cur = recap.currency
    fun money(m: Long) = MoneyFormat.format(m, cur, masked = masked)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().sheetScroll().padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text("$monthName recap", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                Text(money(recap.spentMinor), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    recap.changePercent?.let { changeText(it).replaceFirstChar(Char::uppercase) } ?: "Spent this month",
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        (recap.changePercent ?: 0) > 0 -> cs.error
                        (recap.changePercent ?: 0) < 0 -> Color(0xFF2E9E5B)
                        else -> cs.onSurfaceVariant
                    },
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Entries", recap.entries.toString(), Modifier.weight(1f))
                Stat("No-spend days", "${recap.noSpendDays} of ${recap.days}", Modifier.weight(1f))
                if (recap.incomeMinor > 0L) Stat(if (recap.savedMinor >= 0) "Kept" else "Over income", money(abs(recap.savedMinor)), Modifier.weight(1f))
            }

            if (recap.top.isNotEmpty()) {
                Text("Where it went", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                recap.top.forEach { c ->
                    val share = if (recap.spentMinor > 0) c.amountMinor.toFloat() / recap.spentMinor else 0f
                    val tint = c.colorHex?.let { Color(it) } ?: cs.primary
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(money(c.amountMinor), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        }
                        LinearProgressIndicator(
                            progress = { share.coerceIn(0f, 1f) },
                            color = tint,
                            trackColor = tint.copy(alpha = 0.15f),
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                        )
                        if (c.previousMinor > 0L) {
                            val d = c.amountMinor - c.previousMinor
                            Text(
                                if (d >= 0) "${money(d)} more than the month before" else "${money(-d)} less than the month before",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            recap.biggest?.let { b ->
                Fact("Biggest spend", "${money(b.mySpendIn(cur))} · ${b.description.ifBlank { b.categoryName ?: "" }} · ${day(b.dateEpochDay)}")
            }
            recap.busiestDay?.let { Fact("Busiest day", "${day(it)} · ${money(recap.busiestDayMinor)}") }

            if (com.justtrack.app.Experiments.ON) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("What could I change?", style = MaterialTheme.typography.titleSmall)
                Text("Ask an AI app. Only the totals above go with the question: no names, shops or accounts.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                com.justtrack.app.ui.sections.AskAi(prompt = { com.justtrack.app.domain.HelpAi.monthPrompt(recap, monthName) }, toast = "Your totals are in. Send it, and read the answer there")
            }

            FilledTonalButton(onClick = { share(context, recap, monthName) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                Text("Share as text", modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun day(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("EEE d MMM"))

private fun share(context: Context, r: MonthRecap, monthName: String) {
    val cur = r.currency
    val text = buildString {
        appendLine("My $monthName: ${MoneyFormat.format(r.spentMinor, cur)} spent")
        r.changePercent?.let { appendLine(changeText(it).replaceFirstChar(Char::uppercase)) }
        r.top.forEach { appendLine("• ${it.name}: ${MoneyFormat.format(it.amountMinor, cur)}") }
        appendLine("${r.noSpendDays} no-spend days")
        append("— just.track")
    }
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Share recap"))
}
