package com.justtrack.app.ui.trips

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.TripCategoryBreakdown
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.domain.tripShareMinor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.datetime.toJavaLocalDate

@Composable
internal fun TripPartTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp)) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

/** Your money on this trip, in the scene's colours. The bus drives along the budget as it's spent. */
@Composable
internal fun TripMoneyCard(trip: TripSummary, currency: String, masked: Boolean, onOpenMembers: () -> Unit) {
    val look = tripLook(trip.tripName, trip.tripEntity.notes)
    fun short(minor: Long) = MoneyFormat.formatCompact(minor, currency, masked = masked)
    Surface(shape = RoundedCornerShape(20.dp), color = look.deep, contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text("Your share", style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.85f))
                Text(MoneyFormat.format(trip.yourNetSpentMinor, currency, masked = masked), style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val budget = trip.budgetMinor?.takeIf { it > 0L }
            if (budget != null) {
                val used = trip.yourNetSpentMinor.toFloat() / budget
                val left = budget - trip.yourNetSpentMinor
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoxWithConstraints(Modifier.fillMaxWidth().height(26.dp).semantics { contentDescription = "${(used * 100).roundToInt()}% of the budget used" }) {
                        val at = (maxWidth - 26.dp) * used.coerceIn(0f, 1f)
                        Canvas(Modifier.matchParentSize()) {
                            val y = size.height / 2; val x = at.toPx() + 13.dp.toPx()
                            drawLine(Color.White.copy(alpha = 0.45f), Offset(x, y), Offset(size.width - 3.dp.toPx(), y), 3.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 8.dp.toPx())))
                            drawLine(look.pop, Offset(3.dp.toPx(), y), Offset(x, y), 5.dp.toPx(), StrokeCap.Round)
                        }
                        Box(Modifier.offset(x = at).size(26.dp).clip(CircleShape).background(look.pop), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.DirectionsBus, contentDescription = null, tint = look.ink, modifier = Modifier.size(15.dp))
                        }
                    }
                    Text(
                        if (left >= 0L) "${short(left)} left of ${short(budget)}" else "${short(-left)} over your ${short(budget)} budget",
                        style = MaterialTheme.typography.titleSmall, color = if (left >= 0L) Color.White else look.pop,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                listOf("Whole trip" to short(trip.totalSpentMinor), "A day" to short(trip.dailyAverageMinor)).forEach { (label, value) ->
                    Column {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                        Text(value, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            val owe = -trip.group.you.netMinor
            if (owe > 0L || trip.totalOwedToYouMinor > 0L) {
                Surface(onClick = onOpenMembers, shape = RoundedCornerShape(16.dp), color = look.pop, contentColor = look.ink, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(
                            listOfNotNull("${short(owe)} to pay".takeIf { owe > 0L }, "${short(trip.totalOwedToYouMinor)} to collect".takeIf { trip.totalOwedToYouMinor > 0L }).joinToString(" · "),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f),
                        )
                        Text("Settle up", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

/** Dark enough for white words on it, whatever colour the category has. */
internal fun forWhiteText(color: Color): Color {
    var c = color
    while (c.luminance() > 0.17f) c = lerp(c, Color.Black, 0.08f)
    return c
}

/** Where your part of the money went, as tiles: the more it took, the bigger it is. A tap opens those expenses. */
@Composable
internal fun TripCategoryTiles(categories: List<TripCategoryBreakdown>, currency: String, masked: Boolean, onOpen: (String) -> Unit) {
    val all = categories.sortedWith(compareByDescending<TripCategoryBreakdown> { it.yourMinor }.thenByDescending { it.amountMinor })
    @Composable
    fun Line(row: List<TripCategoryBreakdown>, height: Dp) {
        val total = row.sumOf { it.yourMinor }.coerceAtLeast(1L).toFloat()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { cat ->
                val share = if (row.size == 1) 1f else (cat.yourMinor / total).coerceIn(0.8f / row.size, 1.4f / row.size)
                val icon = CategoryIconCatalog.iconFor(cat.iconKey)
                Surface(onClick = { onOpen(cat.categoryName) }, shape = RoundedCornerShape(16.dp), color = forWhiteText(Color(cat.colorHex)), contentColor = Color.White, modifier = Modifier.weight(share).height(height)) {
                    Box {
                        Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.20f), modifier = Modifier.align(Alignment.TopEnd).offset(14.dp, (-10).dp).size(height * 0.72f))
                        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                            Text(MoneyFormat.formatCompact(cat.yourMinor, currency, masked = masked), style = (if (row.size < 3) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall).copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                            Text(cat.categoryName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (row.size < 3 && cat.amountMinor != cat.yourMinor) Text("of ${MoneyFormat.formatCompact(cat.amountMinor, currency, masked = masked)} in all", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Line(all.take(2), 88.dp)
        all.drop(2).chunked(3).forEach { Line(it, 66.dp) }
    }
}

/** The trip as a trail, a stop for each day: the higher and bigger the stop, the more that day cost you. */
@Composable
internal fun TripDayTrail(trip: TripSummary, currency: String, masked: Boolean, onOpenEntry: (TransactionDetailRow) -> Unit) {
    val yours = remember(trip, currency) {
        trip.transactions.filter { it.type == TransactionType.EXPENSE }.groupBy { it.dateEpochDay }
            .mapValues { (_, rows) -> rows.sumOf { com.justtrack.app.domain.moneyIn(it.tripShareMinor, it.currency, currency) } }
    }
    val days = trip.dailySpendBars.map { (date, _) -> date to (yours[date.toEpochDays().toLong()] ?: 0L) }
    if (days.isEmpty()) return
    val top = days.maxOf { it.second }.coerceAtLeast(1L)
    var at by remember(trip.tripName, days.size) { mutableIntStateOf(days.indexOfFirst { it.second == top }.coerceAtLeast(0)) }
    val cs = MaterialTheme.colorScheme
    val step = 60.dp; val tall = 100.dp
    fun radius(minor: Long) = 7.dp + 11.dp * (minor.toFloat() / top)
    fun centre(minor: Long) = tall - 22.dp - (tall - 46.dp) * (minor.toFloat() / top)
    val first = trip.startDate?.toEpochDays()
    fun dayName(day: LocalDate) = first?.let { day.toEpochDay() - it + 1 }?.takeIf { n -> n >= 1 && (trip.endDate == null || day.toEpochDay() <= trip.endDate!!.toEpochDays()) }?.let { "Day $it" }
    Surface(shape = RoundedCornerShape(20.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 14.dp)) {
            Box(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
                Canvas(Modifier.width(step * days.size).height(tall)) {
                    val path = Path()
                    days.forEachIndexed { i, (_, minor) ->
                        val x = (step * i + step / 2).toPx(); val y = centre(minor).toPx()
                        if (i == 0) path.moveTo(x, y) else {
                            val px = (step * (i - 1) + step / 2).toPx(); val py = centre(days[i - 1].second).toPx(); val mid = (px + x) / 2
                            path.cubicTo(mid, py, mid, y, x, y)
                        }
                    }
                    drawPath(path, cs.outline, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 9.dp.toPx()))))
                }
                Row {
                    days.forEachIndexed { i, (date, minor) ->
                        val day = date.toJavaLocalDate(); val on = i == at; val peak = minor == top; val r = radius(minor)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(step).clip(RoundedCornerShape(20.dp)).clickable { at = i }
                                .semantics { contentDescription = "${day.format(DateTimeFormatter.ofPattern("d MMMM"))}, ${MoneyFormat.format(minor, currency, masked = masked)}" },
                        ) {
                            Box(Modifier.height(tall).fillMaxWidth()) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.align(Alignment.TopCenter).offset(y = centre(minor) - r).size(r * 2).clip(CircleShape)
                                        .background(if (peak) Color(0xFFFFC928) else if (on) cs.primary else lerp(cs.primary, cs.surfaceContainerLow, 0.45f)),
                                ) { if (peak) Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFF2B2000), modifier = Modifier.size(18.dp)) }
                            }
                            Text(
                                day.format(DateTimeFormatter.ofPattern("d MMM")), maxLines = 1,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium), color = if (on) cs.onSurface else cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            val (date, minor) = days[at.coerceIn(days.indices)]
            val day = date.toJavaLocalDate()
            val rows = trip.transactions.filter { it.dateEpochDay == day.toEpochDay() && it.type == TransactionType.EXPENSE }.sortedByDescending { it.tripShareMinor }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(listOfNotNull(dayName(day), day.format(DateTimeFormatter.ofPattern("EEEE"))).joinToString(", "), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                    Text(MoneyFormat.format(minor, currency, masked = masked), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                }
                rows.take(3).forEach { tx ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onOpenEntry(tx) }.heightIn(min = 40.dp)) {
                        Text(tx.description.ifBlank { tx.categoryName ?: "Expense" }, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(MoneyFormat.format(tx.tripShareMinor, tx.currency, masked = masked), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                }
                if (rows.size > 3) Text("and ${rows.size - 3} more", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

/** Before there are enough expenses for awards: just the biggest one. */
@Composable
internal fun BiggestCard(tx: TransactionDetailRow, masked: Boolean, onOpen: () -> Unit) {
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = Color(0xFFFFC928), contentColor = Color(0xFF2B2000), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text("Biggest expense", style = MaterialTheme.typography.labelLarge)
            Text(MoneyFormat.format(tx.amountMinor, tx.currency, masked = masked), style = MaterialTheme.typography.titleLarge)
            Text(
                "${tx.description.ifBlank { tx.categoryName ?: "Expense" }}, ${LocalDate.ofEpochDay(tx.dateEpochDay).format(DateTimeFormatter.ofPattern("d MMM"))}",
                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** What you bought for the trip, like trekking shoes: one line until it's opened. Your own spending, apart from the trip's total. */
@Composable
internal fun TripBag(rows: List<TransactionDetailRow>, currency: String, masked: Boolean, onOpen: (TransactionDetailRow) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(20.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable(onClickLabel = if (open) "Close" else "Show what you bought") { open = !open }.padding(16.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFFFC928))) {
                    Icon(Icons.Rounded.Backpack, contentDescription = null, tint = Color(0xFF2B2000), modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text("Bought for this trip", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    Text("${rows.size} ${if (rows.size == 1) "thing" else "things"}, not in the trip's total", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
                Text(
                    MoneyFormat.formatCompact(rows.sumOf { com.justtrack.app.domain.moneyIn(it.amountMinor, it.currency, currency) }, currency, masked = masked),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1,
                )
                Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp).size(22.dp))
            }
            AnimatedVisibility(open) {
                Column(Modifier.padding(bottom = 8.dp)) {
                    rows.forEach { tx ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onOpen(tx) }.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
                            CategoryDisc(tx, 32)
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(tx.description.ifBlank { tx.categoryName ?: "Expense" }, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(LocalDate.ofEpochDay(tx.dateEpochDay).format(DateTimeFormatter.ofPattern("d MMM")), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            Text(MoneyFormat.format(tx.amountMinor, tx.currency, masked = masked), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
