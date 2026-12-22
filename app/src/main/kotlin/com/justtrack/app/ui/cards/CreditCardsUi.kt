package com.justtrack.app.ui.cards

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.Cards
import com.justtrack.app.domain.CardReminders
import com.justtrack.app.domain.CreditCards
import com.justtrack.app.domain.CreditDesign
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.todayLocal
import com.justtrack.app.ui.sections.AmountDialog
import com.justtrack.app.ui.sections.Choices
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors

/** What the credit cards need from the rest of the app. */
data class CreditActions(
    val accounts: List<AccountBalanceRow> = emptyList(),
    /** The card and what's owed on it, which only counts for a new one. */
    val onSave: (CardEntity, Long) -> Unit = { _, _ -> },
    val onSetOwed: (CardEntity, Long) -> Unit = { _, _ -> },
    /** The card, the account to pay from and how much. */
    val onPay: (CardEntity, Long, Long) -> Unit = { _, _, _ -> },
    val onDelete: (CardEntity) -> Unit = {},
    val onAddExpense: (CardEntity) -> Unit = {},
    val onOpenEntry: (TransactionDetailRow) -> Unit = {},
    /** Friends' shares on each card, a setting. */
    val showShares: Boolean = false,
    /** Change where friends' paybacks on an expense came in. */
    val onChangePayback: (TransactionDetailRow) -> Unit = {},
)

@Composable
private fun standingOf(held: Cards.WithBalance, transactions: List<TransactionDetailRow>) =
    remember(held, transactions) { CreditCards.standing(held.card, held.balanceMinor, transactions, todayLocal()) }

@Composable
private fun Face(held: Cards.WithBalance, standing: CreditCards.Standing, spentMinor: Long? = null) {
    val masked = LocalPrivacyBlur.current
    val extra = standing.owedMinor < 0L
    CreditFace(
        CreditDesign.of(held.card) ?: CreditDesign.PLAIN, held.card.name,
        if (spentMinor != null) "Spent this month" else if (extra) "Paid extra" else "Outstanding",
        MoneyFormat.format(if (spentMinor != null) spentMinor else if (extra) -standing.owedMinor else standing.owedMinor, held.card.currency, masked = masked),
        arrive = held.balanceMinor,
    )
}

/** How much of the limit is used, what's left of it and the bill. */
@Composable
private fun Details(card: CardEntity, standing: CreditCards.Standing, modifier: Modifier = Modifier) {
    val masked = LocalPrivacyBlur.current
    val colors = LocalTrackerColors.current
    fun money(minor: Long) = MoneyFormat.format(minor, card.currency, masked = masked)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val limit = card.limitMinor
        val left = standing.availableMinor
        if (limit != null && left != null) {
            standing.used?.let { used ->
                LinearProgressIndicator(
                    progress = { used },
                    color = if (used > 0.8f) colors.expense else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (left >= 0L) "${money(left)} left" else "${money(-left)} over",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (left < 0L) colors.expense else MaterialTheme.colorScheme.onSurface,
                )
                Text("${money(limit)} limit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val due = standing.dueEpochDay
        val bill = when {
            standing.billLeftMinor <= 0L -> null
            // What was owed when the card was added may not have been billed yet, so this isn't called late.
            due == null || due < today() -> "${money(standing.billLeftMinor)} left from the last bill"
            due == today() -> "${money(standing.billLeftMinor)} due today"
            else -> "${money(standing.billLeftMinor)} due by ${dayText(due)}"
        }
        if (bill != null) {
            Text(
                bill,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (due != null && due - today() in 0L..3L) colors.expense else MaterialTheme.colorScheme.onSurface,
            )
        }
        standing.nextBillEpochDay?.let { next ->
            Text("${money(standing.sinceMinor)} on the next bill, ${dayText(next)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The card's own picture, with what's owed on it. The [only] card has that written above it, so it says what was spent instead. */
@Composable
internal fun CreditFaceOf(held: Cards.WithBalance, transactions: List<TransactionDetailRow>, only: Boolean = false) =
    Face(held, standingOf(held, transactions), if (only) remember(held, transactions) { CreditCards.overview(listOf(held), transactions, todayLocal()).spentMinor } else null)

/** The last few things on the card, and a way to the rest. */
@Composable
internal fun CreditRecent(card: CardEntity, transactions: List<TransactionDetailRow>, onOpenEntry: (TransactionDetailRow) -> Unit, onAll: () -> Unit) {
    val history = remember(transactions, card.accountId) { historyOf(card, transactions) }
    if (history.isEmpty()) return
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            history.take(4).forEach { HistoryRow(card, it, onOpenEntry) }
            if (history.size > 4) TextButton(onClick = onAll) { Text("See all ${history.size}") }
        }
    }
}

/** Everything on the card, newest first: what went on it and what was paid off. */
private fun historyOf(card: CardEntity, transactions: List<TransactionDetailRow>) =
    transactions.filter { card.accountId != null && (it.accountId == card.accountId || it.transferAccountId == card.accountId) }
        .filter { it.tripPaidBy == null }
        .sortedWith(compareByDescending<TransactionDetailRow> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })

@Composable
private fun HistoryRow(card: CardEntity, row: TransactionDetailRow, onOpenEntry: (TransactionDetailRow) -> Unit) {
    val masked = LocalPrivacyBlur.current
    fun money(minor: Long) = MoneyFormat.format(minor, card.currency, masked = masked)
    val spent = if (row.accountId == card.accountId) CreditCards.spentOn(row) else 0L
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onOpenEntry(row) }.padding(vertical = 8.dp)) {
        val via = com.justtrack.app.ui.components.SpendVia.of(row.via)
        if (via != null) com.justtrack.app.ui.components.ViaMark(via, 32.dp) else com.justtrack.app.ui.trips.CategoryDisc(row, 32)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(row.description.ifBlank { row.categoryName ?: "Entry" }, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(dayText(row.dateEpochDay), row.accountName.takeIf { row.transferAccountId == card.accountId }?.let { "from $it" }).joinToString(", "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            if (spent > 0L) money(spent) else "−${money(row.amountMinor)}",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = if (spent > 0L) MaterialTheme.colorScheme.onSurface else LocalTrackerColors.current.income,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CreditSheet(
    held: Cards.WithBalance,
    transactions: List<TransactionDetailRow>,
    actions: CreditActions,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onPay: () -> Unit,
) {
    val card = held.card
    val masked = LocalPrivacyBlur.current
    val standing = standingOf(held, transactions)
    var correcting by remember { mutableStateOf(false) }
    fun money(minor: Long) = MoneyFormat.format(minor, card.currency, masked = masked)
    if (correcting) {
        AmountDialog(
            "What do you owe now?", "Outstanding (${MoneyFormat.symbolFor(card.currency).trim()})", "Save",
            initial = if (masked) "" else MoneyFormat.formatPlainNumber(standing.owedMinor.coerceAtLeast(0L)),
            allowZero = true,
            onDismiss = { correcting = false },
        ) { actions.onSetOwed(card, it); correcting = false }
    }
    EditorSheet(card.name, onDismiss, secure = true) {
        Face(held, standing)
        SecretsPanel(card)
        Details(card, standing)
        card.accountId?.takeIf { actions.showShares && com.justtrack.app.Experiments.ON }?.let { acc ->
            val payoff = remember(transactions, acc) { com.justtrack.app.domain.CardPayoff.of(acc, transactions) }
            if (payoff.bills.isNotEmpty()) FriendsShares(payoff, standing.owedMinor, card.currency, masked, actions.onChangePayback) { actions.onOpenEntry(it) }
        }
        remember(card, transactions) { CardReminders.fee(card, transactions, todayLocal()) }?.let { fee ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldLabel("Yearly fee")
                Text("${money(fee.amountMinor)} on ${dayText(fee.epochDay)}", style = MaterialTheme.typography.bodyMedium)
                val toGo = fee.toGoMinor
                val goal = card.feeWaivedAtMinor
                if (toGo != null && goal != null) {
                    LinearProgressIndicator(
                        progress = { (fee.spentMinor.toFloat() / goal).coerceIn(0f, 1f) },
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {},
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                    )
                    Text(if (toGo == 0L) "You've spent enough to skip it" else "Spend ${money(toGo)} more by then to skip it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (card.tip.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FieldLabel("Benefits")
                Text(card.tip, style = MaterialTheme.typography.bodyMedium)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (standing.owedMinor > 0L) SmallButton("Pay bill", onClick = onPay)
            SmallButton("Add expense", onClick = { actions.onAddExpense(card) })
            SmallButton("Correct the amount", filled = false, onClick = { correcting = true })
            SmallButton("Edit card", filled = false, onClick = onEdit)
        }
        val history = remember(transactions, card.accountId) { historyOf(card, transactions) }
        if (history.isNotEmpty()) Column { history.take(60).forEach { HistoryRow(card, it, actions.onOpenEntry) } }
    }
}

/** Notes a payment that was made. The app moves no money itself. */
@Composable
internal fun PayBillDialog(held: Cards.WithBalance, transactions: List<TransactionDetailRow>, accounts: List<AccountBalanceRow>, onDismiss: () -> Unit, onPaid: (Long, Long) -> Unit) {
    val card = held.card
    val masked = LocalPrivacyBlur.current
    val standing = standingOf(held, transactions)
    val banks = accounts.filter { it.cardId == null && it.currency.equals(card.currency, ignoreCase = true) }
    var from by remember { mutableStateOf(banks.firstOrNull()) }
    var text by remember { mutableStateOf(MoneyFormat.formatPlainNumber(if (standing.billLeftMinor > 0L) standing.billLeftMinor else standing.owedMinor)) }
    val amount = parseMinor(text)?.takeIf { it > 0L }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paid ${card.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(text, { text = it }, "Amount (${MoneyFormat.symbolFor(card.currency).trim()})", number = true)
                if (standing.billLeftMinor in 1 until standing.owedMinor) {
                    Choices(
                        listOf(standing.billLeftMinor, standing.owedMinor), amount,
                        { (if (it == standing.owedMinor) "Everything " else "Last bill ") + MoneyFormat.format(it, card.currency, masked = masked) },
                    ) { text = MoneyFormat.formatPlainNumber(it) }
                }
                FieldLabel(if (banks.isEmpty()) "Add a bank account first, to pay from" else "From")
                Choices(banks, from, { it.name }) { from = it }
                Text("Noted as a transfer, so it isn't counted as spending twice.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { Button(enabled = amount != null && from != null, onClick = { onPaid(from!!.accountId, amount!!) }) { Text("Note it") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The one thing to know at the top of each kind of card: a sum, a word about it, and what's next. */
@Composable
internal fun TopSum(label: String, sum: String, note: String?, side: (@Composable () -> Unit)? = null, next: (@Composable () -> Unit)? = null) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelLarge)
                    Text(sum, style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                    if (note != null) Text(note, style = MaterialTheme.typography.bodySmall)
                }
                side?.invoke()
            }
            if (next != null) Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) { next() }
            }
        }
    }
}

/** Split bills on the card since you last paid it: who has paid back and who hasn't. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FriendsShares(
    payoff: com.justtrack.app.domain.CardPayoff.Summary,
    owedMinor: Long,
    currency: String,
    masked: Boolean,
    onChangePayback: (TransactionDetailRow) -> Unit,
    onOpen: (TransactionDetailRow) -> Unit,
) {
    val colors = LocalTrackerColors.current
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FieldLabel(payoff.sinceEpochDay?.let { "Friends' shares since you last paid (${dayText(it)})" } ?: "Friends' shares")
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SumLine("Owed on the card", money(owedMinor), bold = true)
                SumLine("✓ Friends paid back, in your bank", money(payoff.backInBankMinor), color = colors.income)
                SumLine("⏳ Still to come from friends", money(payoff.waitingMinor), color = if (payoff.waitingMinor > 0L) colors.expense else null)
                SumLine("➜ Your own part", money(payoff.yoursMinor(owedMinor)), bold = true)
            }
        }
        payoff.bills.forEach { bill ->
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().clickable { onOpen(bill.row) }.padding(vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(bill.row.description.ifBlank { bill.row.categoryName ?: "Entry" }, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(dayText(bill.row.dateEpochDay), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(money(bill.totalMinor), style = MaterialTheme.typography.bodyMedium)
                }
                if (bill.shares.any { it.paidMinor > 0L }) {
                    Text(
                        if (bill.shares.first().toCard) "Paid back to the card · Change" else "Paid back to your bank · Change",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onChangePayback(bill.row) },
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    bill.shares.forEach { share ->
                        val done = share.leftMinor <= 0L
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (done) colors.income.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                when {
                                    done && share.toCard -> "✓ ${share.person} ${money(share.shareMinor)} · to card"
                                    done -> "✓ ${share.person} ${money(share.shareMinor)}"
                                    share.paidMinor > 0L -> "${share.person} ${money(share.paidMinor)} of ${money(share.shareMinor)}"
                                    else -> "⏳ ${share.person} ${money(share.shareMinor)}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (done) colors.income else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SumLine(label: String, value: String, bold: Boolean = false, color: androidx.compose.ui.graphics.Color? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium), color = color ?: MaterialTheme.colorScheme.onSurface)
    }
}
