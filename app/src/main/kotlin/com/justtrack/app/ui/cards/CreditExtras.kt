package com.justtrack.app.ui.cards

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.CouponKind
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.BillDates
import com.justtrack.app.domain.CardReminders
import com.justtrack.app.domain.Cards
import com.justtrack.app.domain.CreditCards
import com.justtrack.app.domain.CreditDesign
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.todayLocal
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalAnimationsEnabled
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors

/** The card's own picture with what's owed. Tapping turns it over, to its limit, dates, fee and benefits. */
@Composable
internal fun CreditFlip(held: Cards.WithBalance, transactions: List<TransactionDetailRow>, only: Boolean = false) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("cards_ui", Context.MODE_PRIVATE) }
    var learnt by remember { mutableStateOf(prefs.getBoolean("card_turned", false)) }
    var over by rememberSaveable(held.card.id) { mutableStateOf(false) }
    val turn by animateFloatAsState(if (over) 180f else 0f, if (LocalAnimationsEnabled.current) tween(500) else snap(), label = "turn")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.graphicsLayer { rotationY = turn; cameraDistance = 14f * density }
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClickLabel = if (over) "Turn ${held.card.name} back" else "Turn ${held.card.name} over") {
                    over = !over
                    if (!learnt) { learnt = true; prefs.edit().putBoolean("card_turned", true).apply() }
                },
        ) {
            if (turn <= 90f) CreditFaceOf(held, transactions, only) else Box(Modifier.graphicsLayer { rotationY = 180f }) { Back(held, transactions) }
        }
        if (!learnt) Text("Tap the card to turn it over", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Back(held: Cards.WithBalance, transactions: List<TransactionDetailRow>) {
    val card = held.card
    val masked = LocalPrivacyBlur.current
    val look = (CreditDesign.of(card) ?: CreditDesign.PLAIN).look
    val fee = remember(card, transactions) { CardReminders.fee(card, transactions, todayLocal()) }
    fun money(minor: Long) = MoneyFormat.format(minor, card.currency, masked = masked)
    val facts = listOfNotNull(
        card.limitMinor?.let { "Limit" to money(it) },
        card.billDay?.let { "Bill made on" to "day $it" + (card.dueDay?.let { due -> ", pay by day $due" } ?: "") },
        fee?.let { f ->
            "Yearly fee" to "${money(f.amountMinor)}, ${dayText(f.epochDay)}" + when (val toGo = f.toGoMinor) { null -> ""; 0L -> ". You've skipped it"; else -> ". Spend ${money(toGo)} more to skip it" }
        },
        card.tip.takeIf { it.isNotBlank() }?.let { "Benefits" to it },
    )
    Box(Modifier.fillMaxWidth().aspectRatio(1.586f).background(Brush.linearGradient(listOf(look.to, look.from)))) {
        Column {
            Box(Modifier.fillMaxWidth().padding(top = 18.dp).height(34.dp).background(Color(0xFF141416)))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp)) {
                if (facts.isEmpty()) Text("Add its limit, bill dates and benefits from Details, then Edit card", style = MaterialTheme.typography.bodyMedium, color = look.ink)
                facts.forEach { (label, value) ->
                    Row {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = look.ink, modifier = Modifier.width(92.dp).alignByBaseline())
                        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = look.ink, modifier = Modifier.weight(1f).alignByBaseline())
                    }
                }
            }
        }
    }
}

/** What this bill is made of: one bar split by category, and the biggest three by name. */
@Composable
internal fun ColumnScope.BillSplitBar(card: CardEntity, transactions: List<TransactionDetailRow>) {
    val parts = remember(card, transactions) { BillDates.spentByCategory(card, transactions, todayLocal()) }
    if (parts.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    val masked = LocalPrivacyBlur.current
    val total = parts.sumOf { it.amountMinor }
    // The rest together, so every part is wide enough to see.
    val shown = if (parts.size > 4) parts.take(3) + BillDates.Part("Everything else", null, parts.drop(3).sumOf { it.amountMinor }) else parts
    fun tint(part: BillDates.Part) = part.colorHex?.let { Color(it or 0xFF000000L) } ?: cs.outline
    if (shown.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 14.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).clearAndSetSemantics {}) {
        shown.forEach { Box(Modifier.weight((it.amountMinor.toFloat() / total).coerceAtLeast(0.03f)).fillMaxSize().background(tint(it))) }
    }
    Column(Modifier.padding(top = 6.dp, bottom = 6.dp)) {
        shown.forEach { part ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Box(Modifier.size(10.dp).background(tint(part), RoundedCornerShape(3.dp)))
                Text(part.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                Text(MoneyFormat.format(part.amountMinor, card.currency, masked = masked), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** A coupon's code across the whole screen, on white with the screen turned up, to show at the counter. */
@Composable
internal fun CouponAtCounter(coupon: CouponEntity, onCopy: () -> Unit, onUse: (() -> Unit)?, onEdit: () -> Unit, onClose: () -> Unit) {
    val ink = Color(0xFF141414)
    val soft = Color(0xFF5A5A5A)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        // The dialog's own window, so the brightness goes back by itself when it closes.
        DisposableEffect(window) {
            window?.attributes = window?.attributes?.apply { screenBrightness = 1f }
            onDispose { }
        }
        Surface(color = Color.White, contentColor = ink, modifier = Modifier.fillMaxSize()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
                IconButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ink) }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    if (coupon.store.isNotBlank()) Text(coupon.store, style = MaterialTheme.typography.titleMedium, color = soft)
                    Text(coupon.title, style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
                    val big = when (coupon.code.length) { in 0..6 -> 64; in 7..9 -> 48; in 10..13 -> 36; else -> 28 }
                    Text(
                        coupon.code, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = big.sp, lineHeight = (big * 1.2f).sp, letterSpacing = 2.sp,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp).background(Color(0xFFF1F1F1), RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 28.dp),
                    )
                    coupon.expiryEpochDay?.let { Text("Until ${dayText(it)}", style = MaterialTheme.typography.bodyLarge, color = soft) }
                    if (coupon.notes.isNotBlank()) Text(coupon.notes, style = MaterialTheme.typography.bodyMedium, color = soft, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                }
                if (onUse != null) Button(onClick = onUse, colors = ButtonDefaults.buttonColors(ink, Color.White), modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(if (coupon.kind == CouponKind.CASHBACK) "Got it" else "Used it") }
                Row {
                    TextButton(onClick = onCopy, colors = ButtonDefaults.textButtonColors(contentColor = ink)) { Text("Copy code") }
                    TextButton(onClick = onEdit, colors = ButtonDefaults.textButtonColors(contentColor = ink)) { Text("Edit") }
                }
            }
        }
    }
}
