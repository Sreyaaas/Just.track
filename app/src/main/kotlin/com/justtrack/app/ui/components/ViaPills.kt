package com.justtrack.app.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.mySpendMinor

/** How much of [transactions] went through each app, biggest first. */
fun spendByApp(transactions: List<TransactionDetailRow>): List<Pair<Via, Long>> =
    transactions.filter { it.via != null }
        .groupBy { it.via!! }
        .mapNotNull { (key, rows) -> SpendVia.of(key)?.let { it to rows.sumOf { r -> r.mySpendMinor } } }
        .filter { it.second > 0L }
        .sortedByDescending { it.second }

/** Little logo pills, one per app, with what went through it. Nothing when no entry has an app. */
@Composable
fun ViaPills(
    transactions: List<TransactionDetailRow>,
    currency: String,
    masked: Boolean,
    modifier: Modifier = Modifier,
    /** The app key being shown alone, if any. */
    picked: String? = null,
    /** Given, the pills can be tapped: an app's key to show only it, null to show all again. */
    onPick: ((String?) -> Unit)? = null,
) {
    val byApp = remember(transactions) {
        transactions.filter { it.via != null }.groupBy { it.via!! }
            .mapNotNull { (key, rows) -> SpendVia.of(key)?.let { Triple(key, it, rows.sumOf { r -> r.mySpendMinor }) } }
            .filter { it.third > 0L }.sortedByDescending { it.third }
    }
    if (byApp.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.horizontalScroll(rememberScrollState()),
    ) {
        byApp.forEach { (key, via, total) ->
            val on = picked == key
            val content: @Composable () -> Unit = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                ) {
                    ViaMark(via, 20.dp)
                    Text(MoneyFormat.format(total, currency, masked = masked), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                }
            }
            val color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
            val faded = Modifier.alpha(if (picked == null || on) 1f else 0.5f)
            if (onPick == null) Surface(shape = RoundedCornerShape(12.dp), color = color, content = content)
            else Surface(
                onClick = { onPick(if (on) null else key) },
                shape = RoundedCornerShape(12.dp),
                color = color,
                border = if (on) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                modifier = faded,
                content = content,
            )
        }
    }
}
