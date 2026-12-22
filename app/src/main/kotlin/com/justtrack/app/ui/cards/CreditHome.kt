package com.justtrack.app.ui.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.BillDates
import com.justtrack.app.domain.Cards
import com.justtrack.app.domain.CreditCards
import com.justtrack.app.domain.CreditDesign
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.todayLocal
import com.justtrack.app.ui.sections.bleed
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import kotlin.math.absoluteValue

/** The card's own strongest colour, made dark or light enough to be seen on the page. */
@Composable
internal fun accentOf(card: CardEntity): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val design = CreditDesign.of(card) ?: CreditDesign.PLAIN
    return remember(design, dark) {
        // Its picture fades through several; the orange is the one it goes by.
        if (design == CreditDesign.SWIGGY_ORANGE) return@remember Color(0xFFF05A0A)
        fun strength(c: Color): Float {
            val top = maxOf(c.red, c.green, c.blue)
            return if (top <= 0f) 0f else (top - minOf(c.red, c.green, c.blue)) / top * (0.4f + 0.6f * top)
        }
        // What the card is painted in first: a bright mark on it, like a network's logo, isn't its colour.
        var c = listOf(design.look.from, design.look.to).maxBy(::strength).takeIf { strength(it) > 0.35f } ?: design.look.shades.maxBy(::strength)
        while (if (dark) c.luminance() < 0.17f else c.luminance() > 0.36f) c = lerp(c, if (dark) Color.White else Color.Black, 0.08f)
        c
    }
}

/** What's owed on every card, plainly, and how much of the limits that is, each card's part in its own colour. */
@Composable
internal fun CreditTotal(cards: List<Cards.WithBalance>, transactions: List<TransactionDetailRow>, currency: String) {
    val all = remember(cards, transactions) { CreditCards.overview(cards, transactions, todayLocal()) }
    val masked = LocalPrivacyBlur.current
    val cs = MaterialTheme.colorScheme
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(top = 8.dp)) {
        Text(if (cards.size > 1) "You owe on ${cards.size} cards" else "You owe", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
        Text(money(all.owedMinor), style = MaterialTheme.typography.headlineLarge, maxLines = 1)
        if (all.limitMinor > 0L) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(top = 10.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(cs.surfaceContainerHighest).clearAndSetSemantics {},
            ) {
                var filled = 0f
                cards.filter { (it.card.limitMinor ?: 0L) > 0L && it.balanceMinor < 0L }.forEach { held ->
                    val part = (-held.balanceMinor.toFloat() / all.limitMinor).coerceIn(0.012f, 1f)
                    filled += part
                    Box(Modifier.weight(part).fillMaxHeight().background(accentOf(held.card)))
                }
                if (filled < 1f) Box(Modifier.weight(1f - filled))
            }
            Text(
                "${money(all.leftMinor)} left of your ${money(all.limitMinor)} limit",
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** Each card, small, with what has to be paid on it and when. Tap one to bring it up. */
@Composable
internal fun CreditPicker(cards: List<Cards.WithBalance>, transactions: List<TransactionDetailRow>, showing: Int, onPick: (Int) -> Unit) {
    val masked = LocalPrivacyBlur.current
    val cs = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.bleed(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        cards.forEachIndexed { n, held ->
            val standing = remember(held, transactions) { CreditCards.standing(held.card, held.balanceMinor, transactions, todayLocal()) }
            val due = standing.dueEpochDay?.takeIf { it >= today() }
            val soon = due != null && due - today() <= 3L
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (n == showing) cs.surfaceContainerHigh else Color.Transparent)
                    .clickable(onClickLabel = "Show ${held.card.name}", role = Role.Tab) { onPick(n) }
                    .semantics(mergeDescendants = true) { contentDescription = held.card.name }.padding(8.dp),
            ) {
                CreditPicture(CreditDesign.of(held.card) ?: CreditDesign.PLAIN, Modifier.size(44.dp, 28.dp).clip(RoundedCornerShape(5.dp)))
                Column(Modifier.padding(start = 8.dp, end = 4.dp)) {
                    if (standing.billLeftMinor > 0L) {
                        Text(
                            MoneyFormat.format(standing.billLeftMinor, held.card.currency, masked = masked), style = MaterialTheme.typography.labelLarge,
                            color = if (soon) LocalTrackerColors.current.expense else cs.onSurface,
                        )
                        Text(due?.let { "by ${dayText(it)}" } ?: "last bill", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    } else Text(if (standing.owedMinor > 0L) "Not due yet" else "All paid", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

/** The cards themselves, one at a time, the next one leaning in from the side, each lit by its own colour. */
@Composable
internal fun CreditCarousel(cards: List<Cards.WithBalance>, transactions: List<TransactionDetailRow>, pager: PagerState) {
    if (cards.size == 1) {
        Box(Modifier.padding(top = 8.dp, bottom = 14.dp).glow(accentOf(cards.first().card))) { CreditFlip(cards.first(), transactions, only = true) }
        return
    }
    HorizontalPager(
        pager, contentPadding = PaddingValues(horizontal = 32.dp), pageSpacing = 8.dp, key = { cards.getOrNull(it)?.card?.id ?: it },
        verticalAlignment = Alignment.Top, modifier = Modifier.bleed(16.dp).padding(top = 4.dp),
    ) { page ->
        val held = cards.getOrNull(page) ?: return@HorizontalPager
        Box(
            Modifier.graphicsLayer {
                val off = (pager.currentPage - page + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
                val size = 1f - 0.08f * off.absoluteValue
                // It shrinks towards the card that's showing, so its edge stays in sight.
                transformOrigin = TransformOrigin(if (off < 0f) 0f else if (off > 0f) 1f else 0.5f, 0.5f)
                scaleX = size
                scaleY = size
                rotationY = off * 8f
                cameraDistance = 14f * density
                alpha = 1f - 0.35f * off.absoluteValue
            }.padding(top = 4.dp, bottom = 18.dp).glow(accentOf(held.card)),
        ) { CreditFlip(held, transactions, only = false) }
    }
}

/** A soft light under the card in its own colour. */
private fun Modifier.glow(color: Color) = drawBehind {
    for (i in 9 downTo 1) {
        val out = i * 1.8.dp.toPx()
        drawRoundRect(
            color.copy(alpha = 0.035f),
            Offset(8.dp.toPx() - out, 10.dp.toPx() - out),
            Size(size.width - 16.dp.toPx() + out * 2, size.width / 1.586f - 6.dp.toPx() + out * 2),
            CornerRadius(16.dp.toPx() + out),
        )
    }
}

/** The one thing to do about this card: the bill, with the days left counting down. */
@Composable
internal fun PayStrip(held: Cards.WithBalance, transactions: List<TransactionDetailRow>, onPay: () -> Unit) {
    val card = held.card
    val masked = LocalPrivacyBlur.current
    val cs = MaterialTheme.colorScheme
    val standing = remember(held, transactions) { CreditCards.standing(card, held.balanceMinor, transactions, todayLocal()) }
    fun money(minor: Long) = MoneyFormat.format(minor, card.currency, masked = masked)
    // What was owed when the card was added may not have been billed yet, so a day gone by isn't called late.
    val days = standing.dueEpochDay?.let { it - today() }?.takeIf { it >= 0L }
    val soon = days != null && days <= 3L
    val tint = if (soon) LocalTrackerColors.current.expense else accentOf(card)
    Surface(shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp).clearAndSetSemantics {}) {
                Canvas(Modifier.fillMaxSize().padding(2.dp)) {
                    val line = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(tint.copy(alpha = 0.18f), 0f, 360f, false, style = line)
                    if (days != null) drawArc(tint, -90f, 360f * (days / 30f).coerceIn(0.02f, 1f), false, style = line)
                    else if (standing.owedMinor <= 0L) drawArc(tint, 0f, 360f, false, style = line)
                }
                if (days != null) Text("$days", style = MaterialTheme.typography.titleMedium, color = if (soon) tint else cs.onSurface)
                else Icon(if (standing.owedMinor <= 0L) Icons.Rounded.Check else Icons.Rounded.CreditCard, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                val (title, note) = when {
                    standing.owedMinor <= 0L -> "All paid" to standing.nextBillEpochDay?.let { "Next bill on ${dayText(it)}" }
                    standing.billLeftMinor <= 0L -> "Nothing due yet" to standing.nextBillEpochDay?.let { "${money(standing.sinceMinor)} goes on the bill of ${dayText(it)}" }
                    days == null -> money(standing.billLeftMinor) to "Left from the last bill"
                    days == 0L -> money(standing.billLeftMinor) to "Pay today"
                    days == 1L -> money(standing.billLeftMinor) to "Pay by tomorrow"
                    else -> money(standing.billLeftMinor) to "Pay by ${dayText(today() + days)}, $days days left"
                }
                Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = if (soon) tint else cs.onSurfaceVariant)
            }
            if (standing.billLeftMinor > 0L) Button(onClick = onPay, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 18.dp)) { Text("Pay bill", maxLines = 1) }
            else if (standing.owedMinor > 0L) TextButton(onClick = onPay) { Text("Pay early", maxLines = 1) }
        }
    }
}

@Composable
internal fun CreditButtons(onAddExpense: () -> Unit, onReminders: () -> Unit, onDetails: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        CreditButton(Icons.Rounded.Add, "Add expense", Modifier.weight(1f), onAddExpense)
        CreditButton(Icons.Rounded.Notifications, "Reminders", Modifier.weight(1f), onReminders)
        CreditButton(Icons.Rounded.CreditCard, "Details", Modifier.weight(1f), onDetails)
    }
}

@Composable
private fun CreditButton(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(42.dp).background(cs.surfaceContainerHigh, CircleShape)) {
            Icon(icon, contentDescription = null, tint = cs.onSurface, modifier = Modifier.size(20.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

/** The bill being filled right now, a bar for each day up to the day it's made, and what it went on. Tap a day to see it. */
@Composable
internal fun BillNow(card: CardEntity, transactions: List<TransactionDetailRow>) {
    val cs = MaterialTheme.colorScheme
    val masked = LocalPrivacyBlur.current
    val now = today()
    val bill = remember(card, transactions, now) { BillDates.filling(card, transactions, todayLocal()) }
    var day by remember(card.id, bill) { mutableStateOf<Int?>(null) }
    val accent = accentOf(card)
    fun money(minor: Long) = MoneyFormat.format(minor, card.currency, masked = masked)
    val at = (now - bill.fromEpochDay).toInt()
    Surface(shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(
                        day?.let { dayText(bill.fromEpochDay + it) } ?: if (card.billDay == null) "This month so far" else "On this bill so far",
                        style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant,
                    )
                    Text(money(day?.let { bill.perDay[it] } ?: bill.perDay.sum()), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                }
                if (card.billDay != null) Text(
                    when (val left = bill.toEpochDay - now) { 0L -> "Bill made today"; 1L -> "Bill made tomorrow"; else -> "Bill made in $left days" },
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                )
            }
            val top = bill.perDay.max().coerceAtLeast(1L)
            Canvas(
                Modifier.padding(top = 14.dp).fillMaxWidth().height(60.dp)
                    .semantics { contentDescription = "Spending day by day, ${bill.perDay.count { it > 0L }} days with something on them" }
                    .pointerInput(bill) {
                        detectTapGestures { tap ->
                            val n = (tap.x / size.width * bill.perDay.size).toInt().coerceIn(bill.perDay.indices)
                            day = n.takeIf { it != day && bill.perDay[it] > 0L }
                        }
                    },
            ) {
                val step = size.width / bill.perDay.size
                val wide = step * 0.62f
                val dot = wide.coerceAtMost(5.dp.toPx())
                bill.perDay.forEachIndexed { n, amount ->
                    val tall = if (amount > 0L) (size.height * amount / top).coerceAtLeast(wide * 1.4f) else dot
                    val w = if (amount > 0L) wide else dot
                    val color = when {
                        amount > 0L -> if (day == null || day == n) accent else accent.copy(alpha = 0.3f)
                        n == at -> cs.onSurface
                        n < at -> accent.copy(alpha = 0.35f)
                        else -> cs.outlineVariant
                    }
                    drawRoundRect(color, Offset(step * n + (step - w) / 2, size.height - tall), Size(w, tall), CornerRadius(w / 2))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Text(dayText(bill.fromEpochDay), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(dayText(bill.toEpochDay), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
            BillSplitBar(card, transactions)
            bill.payByEpochDay?.let { pay ->
                Text(
                    "Anything you buy today is paid by ${dayText(pay)}, ${pay - now} days from now",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
