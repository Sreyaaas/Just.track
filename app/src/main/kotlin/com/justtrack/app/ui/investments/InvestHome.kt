package com.justtrack.app.ui.investments

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.domain.InvestAhead
import com.justtrack.app.domain.InvestAi
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.sections.AskAi
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.GroupTitle
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** How much you'd like to put in every month. */
internal object InvestGoal {
    private fun prefs(context: Context) = context.getSharedPreferences("just_track_investing", Context.MODE_PRIVATE)
    fun get(context: Context, currency: String): Long? = prefs(context).getLong("goal_$currency", 0L).takeIf { it > 0L }
    fun set(context: Context, currency: String, minor: Long?) = prefs(context).edit().putLong("goal_$currency", minor ?: 0L).apply()
}

/** The app's logo when it's in one, else the kind's icon on its colour. */
@Composable
internal fun HoldingIcon(item: InvestmentEntity, shade: Color, size: Dp = 38.dp) {
    val p = Platform.of(item.platform ?: "")
    if (p != null && p != Platform.OTHER) PlatformBadge(p, size)
    else Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(shade.copy(alpha = 0.16f))) {
        Icon(item.kind.icon, contentDescription = null, tint = shade, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
internal fun HoldingRow(item: InvestmentEntity, about: String, amount: String, shade: Color, below: String? = null, belowColor: Color = Color.Unspecified, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onOpen, shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            HoldingIcon(item, shade)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(item.name.ifBlank { item.kind.label }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(about, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(amount, style = MaterialTheme.typography.bodyLarge)
                below?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = belowColor) }
            }
        }
    }
}

/** The split by kind: a thin bar, and each kind's share under it. */
@Composable
private fun Split(kinds: List<Pair<InvestmentKind, Long>>, money: (Long) -> String) {
    if (kinds.size < 2) return
    val shades = kindShades()
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 14.dp).fillMaxWidth().height(8.dp).clip(CircleShape)) {
        kinds.forEach { (kind, value) -> Box(Modifier.weight(value.toFloat()).height(8.dp).background(shades[kind.ordinal])) }
    }
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        kinds.sortedByDescending { it.second }.forEach { (kind, value) -> Share(kind.label, money(value), shades[kind.ordinal]) }
    }
}

/** One month: how much went in, against the goal and the months before it, and into what. Tap a bar to go to its month. */
@Composable
internal fun MonthPage(putIns: List<PutIn>, currency: String, masked: Boolean, goal: Long?, onGoal: () -> Unit, onOpen: (Long) -> Unit) {
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    val cs = MaterialTheme.colorScheme
    val now = LocalDate.now().withDayOfMonth(1)
    val first = remember(putIns) { putIns.minOfOrNull { it.month } ?: now }
    var back by rememberSaveable { mutableStateOf(0) }
    val month = now.minusMonths(back.toLong())
    val byMonth = remember(putIns) { putIns.groupBy { it.month }.mapValues { (_, l) -> l.sumOf { it.amountMinor } } }
    val rows = putIns.filter { it.month == month }
    val total = rows.sumOf { it.amountMinor }
    val before = byMonth[month.minusMonths(1)] ?: 0L
    val shades = kindShades()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.padding(horizontal = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                IconButton(onClick = { back++ }, enabled = month > first) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month") }
                IconButton(onClick = { back-- }, enabled = back > 0) { Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month") }
            }
            Text(money(total), style = MaterialTheme.typography.headlineLarge, maxLines = 1)
            Text(
                when {
                    total == 0L -> "Nothing put in" + if (back == 0) " yet this month" else ""
                    before == 0L -> "Put in"
                    total == before -> "Put in, the same as the month before"
                    total > before -> "Put in, ${money(total - before)} more than the month before"
                    else -> "Put in, ${money(before - total)} less than the month before"
                },
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
            )
            if (goal != null) {
                LinearProgressIndicator(progress = { (total.toFloat() / goal).coerceIn(0f, 1f) }, drawStopIndicator = {}, modifier = Modifier.padding(top = 12.dp).fillMaxWidth().height(6.dp).clip(CircleShape))
                Text(
                    if (total >= goal) "Past your ${money(goal)} a month" else "${money(goal - total)} to go to your ${money(goal)} a month",
                    style = MaterialTheme.typography.bodyMedium, color = cs.primary, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Change the goal", onClick = onGoal).padding(vertical = 6.dp),
                )
            } else TextButton(onClick = onGoal, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("Set a monthly goal") }
            Bars(byMonth, now, first, month) { back = java.time.temporal.ChronoUnit.MONTHS.between(it, now).toInt() }
            Split(InvestmentKind.entries.map { k -> k to rows.filter { it.item.kind == k }.sumOf { it.amountMinor } }.filter { it.second > 0L }, ::money)
        }
        rows.groupBy { it.item.id }.values.sortedByDescending { l -> l.sumOf { it.amountMinor } }.forEach { list ->
            val item = list.first().item
            HoldingRow(item, listOfNotNull(item.kind.label, if (item.sipAmountMinor != null) "SIP" else null, if (list.size > 1) "${list.size} times" else null).joinToString(" · "), money(list.sumOf { it.amountMinor }), shades[item.kind.ordinal]) { onOpen(item.id) }
        }
    }
}

@Composable
private fun Bars(byMonth: Map<LocalDate, Long>, now: LocalDate, first: LocalDate, picked: LocalDate, onPick: (LocalDate) -> Unit) {
    if (first == now) return
    // Six months that always hold the picked one.
    val last = maxOf(picked, now.minusMonths(((java.time.temporal.ChronoUnit.MONTHS.between(picked, now)) / 6) * 6))
    val months = (5 downTo 0).map { last.minusMonths(it.toLong()) }
    val top = months.maxOf { byMonth[it] ?: 0L }.coerceAtLeast(1L)
    val cs = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp).fillMaxWidth()) {
        months.forEach { m ->
            val on = m == picked
            val name = m.format(DateTimeFormatter.ofPattern("MMM"))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(enabled = m >= first) { onPick(m) }.semantics(mergeDescendants = true) { contentDescription = "Show $name" },
            ) {
                Box(contentAlignment = Alignment.BottomCenter, modifier = Modifier.height(56.dp).fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().fillMaxHeight(((byMonth[m] ?: 0L).toFloat() / top).coerceAtLeast(0.05f)).clip(RoundedCornerShape(8.dp)).background(if (on) cs.primary else cs.primary.copy(alpha = 0.22f)))
                }
                Text(name, style = MaterialTheme.typography.labelMedium, color = if (on) cs.onSurface else cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}

/** Everything held, by kind, with what's worth more or less only where you've said what it's worth. */
@Composable
internal fun AllPage(items: List<InvestmentEntity>, currency: String, masked: Boolean, onOpen: (Long) -> Unit, onScreenshot: () -> Unit) {
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    val held = items.filter { it.putInMinor > 0L }
    val shades = kindShades()
    val colors = LocalTrackerColors.current
    val putIn = held.sumOf { it.putInMinor }
    val worth = held.sumOf { it.currentValueMinor }
    val known = held.any { it.currentValueMinor != it.putInMinor }
    val kinds = InvestmentKind.entries.map { k -> k to held.filter { it.kind == k } }.filter { it.second.isNotEmpty() }.sortedByDescending { (_, l) -> l.sumOf { it.putInMinor } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.padding(horizontal = 4.dp)) {
            Text("Put in, all together", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
            Text(money(putIn), style = MaterialTheme.typography.headlineLarge, maxLines = 1)
            if (known) Text("Worth ${money(worth)}, going by what you last entered", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Split(kinds.map { (k, l) -> k to l.sumOf { it.putInMinor } }, ::money)
        }
        Surface(onClick = onScreenshot, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("Update from a screenshot", style = MaterialTheme.typography.bodyLarge)
                    Text("Of Kite, Coin, Groww or any other app", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        kinds.forEach { (kind, list) ->
            GroupTitle(kind.label)
            list.sortedByDescending { it.putInMinor }.forEach { item ->
                val up = item.currentValueMinor - item.putInMinor
                HoldingRow(
                    item,
                    listOfNotNull(
                        item.platform, item.sipAmountMinor?.let { "${money(it)} a month" }, item.ratePercent?.let { "${trimRate(it)}%" },
                        item.maturityEpochDay?.let { "till ${dayText(it)}" },
                    ).joinToString(" · ").ifEmpty { "Since ${dayText(item.dateEpochDay)}" },
                    money(item.putInMinor), shades[kind.ordinal],
                    below = if (up == 0L) null else (if (up > 0) "+" else "−") + percent(up, item.putInMinor), belowColor = if (up > 0) colors.income else colors.expense,
                ) { onOpen(item.id) }
            }
        }
    }
}

/** The next instalments and what's about to mature. */
@Composable
internal fun Ahead(next: List<InvestAhead.Next>, masked: Boolean, onOpen: (Long) -> Unit) {
    if (next.isEmpty()) return
    val shades = kindShades()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupTitle("Coming up")
        next.take(4).forEach { n ->
            val days = n.day - today()
            val whenText = if (days == 0L) "today" else if (days == 1L) "tomorrow" else dayText(n.day)
            HoldingRow(
                n.item,
                when (n.what) {
                    InvestAhead.What.SIP -> "Goes in $whenText"
                    InvestAhead.What.MATURES -> "Matures $whenText"
                    InvestAhead.What.UNLOCKS -> "Lock-in ends $whenText"
                },
                n.amountMinor?.let { MoneyFormat.format(it, n.item.currency, masked = masked) }.orEmpty(), shades[n.item.kind.ordinal],
            ) { onOpen(n.item.id) }
        }
    }
}

/** What a monthly amount could come to. Sums only: the rate is yours to pick. */
@Composable
internal fun GrowSheet(currency: String, monthlyNow: Long, onDismiss: () -> Unit) {
    fun plain(minor: Long) = "${minor / 100}"
    var monthly by rememberSaveable { mutableStateOf(plain(monthlyNow.takeIf { it > 0L } ?: 5_000_00L)) }
    var once by rememberSaveable { mutableStateOf("") }
    var years by rememberSaveable { mutableStateOf(10f) }
    var rate by rememberSaveable { mutableStateOf(10f) }
    val m = parseMinor(monthly) ?: 0L
    val o = parseMinor(once) ?: 0L
    val y = years.toInt()
    val end = InvestAhead.grows(m, o, rate.toDouble(), y)
    val putIn = m * 12 * y + o
    fun money(minor: Long) = MoneyFormat.format(minor / 100 * 100, currency)
    EditorSheet("What could it grow to?", onDismiss) {
        Column {
            Text(money(end), style = MaterialTheme.typography.headlineLarge, maxLines = 1)
            Text("${money(putIn)} put in, ${money((end - putIn).coerceAtLeast(0L))} from growth", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator(progress = { if (end > 0L) putIn.toFloat() / end else 0f }, drawStopIndicator = {}, modifier = Modifier.padding(top = 12.dp).fillMaxWidth().height(8.dp).clip(CircleShape))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(monthly, { monthly = it }, "Every month", number = true, modifier = Modifier.weight(1f))
            Field(once, { once = it }, "Once, now", number = true, modifier = Modifier.weight(1f))
        }
        Column {
            Text("$y ${if (y == 1) "year" else "years"}", style = MaterialTheme.typography.bodyLarge)
            Slider(years, { years = it }, valueRange = 1f..40f, modifier = Modifier.semantics { contentDescription = "Years" })
            Text("${"%.1f".format(rate)}% a year", style = MaterialTheme.typography.bodyLarge)
            Slider(rate, { rate = Math.round(it * 2) / 2f }, valueRange = 0f..20f, modifier = Modifier.semantics { contentDescription = "Growth a year" })
        }
        Text("A sum, not a promise. Funds and shares go up and down, and prices rise too.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A screenshot of a broker's app goes to an AI; the holdings come back to look over before anything changes. */
@Composable
internal fun HoldingsSheet(mine: List<InvestmentEntity>, currency: String, onDismiss: () -> Unit, onSave: (updated: List<InvestmentEntity>, added: List<InvestmentEntity>) -> Unit) {
    var changes by remember { mutableStateOf(emptyList<InvestAi.Change>()) }
    var off by remember { mutableStateOf(emptySet<Int>()) }
    var note by remember { mutableStateOf<String?>(null) }
    var since by remember { mutableStateOf<Long?>(null) }
    fun money(minor: Long) = MoneyFormat.format(minor, currency)
    EditorSheet(
        if (changes.isEmpty()) "Update from a screenshot" else "Look these over", onDismiss, canSave = off.size < changes.size,
        onSave = if (changes.isEmpty()) null else ({
            val on = changes.filterIndexed { i, _ -> i !in off }
            onSave(
                on.mapNotNull { c -> c.old?.let { old -> c.held.worthMinor?.let { old.copy(currentValueMinor = it) } } },
                on.filter { it.old == null }.map { (h, _) ->
                    InvestmentEntity(name = h.name, kind = h.kind, platform = h.platform?.let { Platform.of(it)?.label ?: it }, investedMinor = h.investedMinor, currentValueMinor = h.worthMinor ?: h.investedMinor, currency = currency, dateEpochDay = since ?: (today() - 365))
                },
            )
        }),
    ) {
        if (changes.isEmpty()) {
            Text("Take a screenshot of the holdings page in Kite, Coin, Groww or wherever you invest. Pick an AI, attach it to the question, send, copy the answer and paste it here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("The AI app will see what's in the picture, so crop out your name or client ID.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AskAi(prompt = { InvestAi.readPrompt }, note = note, photos = true) { answer ->
                changes = InvestAi.compare(InvestAi.read(answer), mine)
                if (changes.isEmpty()) note = "No holdings in what you copied. Copy the AI's whole answer and try again."
            }
        } else {
            Column {
                changes.forEachIndexed { i, (h, old) ->
                    val on = i !in off
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { off = if (on) off + i else off - i }.padding(vertical = 8.dp).alpha(if (on) 1f else 0.5f)) {
                        Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(horizontal = 8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(h.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (old != null) (h.worthMinor?.let { "Now worth ${money(it)}, was ${money(old.currentValueMinor)}" } ?: "Already here, nothing to change")
                                else listOfNotNull("New", h.kind.label, h.platform, h.worthMinor?.let { "worth ${money(it)}" }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(money(old?.putInMinor ?: h.investedMinor), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
            if (changes.any { it.old == null }) {
                DayField("New ones: when did you buy them?", since, none = "About a year ago") { since = it }
                Text("Nothing comes off your accounts: they're noted as already paid.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The first thing asked when adding: what is it? Grouped by what people keep it for. */
@Composable
internal fun PickType(onPick: (AddType) -> Unit, onScreenshot: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val groups = listOf(
        "To grow" to listOf(AddType.MUTUAL_FUND, AddType.STOCK, AddType.IPO, AddType.GOLD, AddType.BONDS, AddType.CRYPTO),
        "To keep safe" to listOf(AddType.FD, AddType.RD, AddType.PPF),
        "For retirement" to listOf(AddType.EPF, AddType.NPS),
        "Anything else" to listOf(AddType.OTHER),
    )
    Surface(onClick = onScreenshot, shape = RoundedCornerShape(16.dp), color = cs.primaryContainer, contentColor = cs.onPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(22.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text("Bring them all from a screenshot", style = MaterialTheme.typography.bodyLarge)
                Text("Your holdings in Kite, Coin, Groww or any app", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    groups.forEach { (title, types) ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GroupTitle(title)
            types.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { t -> TypeTile(t, Modifier.weight(1f)) { onPick(t) } }
                    repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun TypeTile(type: AddType, modifier: Modifier, onClick: () -> Unit) {
    val shade = kindShades()[type.kind.ordinal]
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)) {
            TypeIcon(type.icon, shade, 36.dp)
            Text(type.short, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
internal fun TypeIcon(icon: ImageVector, shade: Color, size: Dp) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(shade.copy(alpha = 0.16f))) {
        Icon(icon, contentDescription = null, tint = shade, modifier = Modifier.size(size * 0.58f))
    }
}
