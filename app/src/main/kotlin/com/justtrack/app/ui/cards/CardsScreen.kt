package com.justtrack.app.ui.cards

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material.icons.rounded.EvStation
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Toll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.data.local.CardMoveEntity
import com.justtrack.app.data.local.CardMoveKind
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryType
import com.justtrack.app.data.local.CouponEntity
import com.justtrack.app.data.local.CouponKind
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.Cards
import com.justtrack.app.domain.CreditDesign
import com.justtrack.app.lock.CardSafe
import android.widget.Toast
import com.justtrack.app.domain.MetroDesign
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.sections.AmountDialog
import com.justtrack.app.ui.sections.Choices
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.EmptyNote
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.GroupTitle
import com.justtrack.app.ui.sections.ItemCard
import com.justtrack.app.ui.sections.SectionPage
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors

internal val CardKind.icon: ImageVector
    get() = when (this) {
        CardKind.METRO -> Icons.Rounded.DirectionsSubway
        CardKind.FASTAG -> Icons.Rounded.Toll
        CardKind.EV -> Icons.Rounded.EvStation
        CardKind.WALLET -> Icons.Rounded.AccountBalanceWallet
        CardKind.GIFT -> Icons.Rounded.CardGiftcard
        CardKind.BANK, CardKind.CREDIT -> Icons.Rounded.CreditCard
    }

private val CouponKind.icon: ImageVector
    get() = when (this) {
        CouponKind.COUPON -> Icons.Rounded.ConfirmationNumber
        CouponKind.VOUCHER -> Icons.Rounded.CardGiftcard
        CouponKind.CASHBACK -> Icons.Rounded.Savings
    }

private enum class Tab(val label: String) { CREDIT("Credit cards"), OTHER("Other cards"), COUPONS("Coupons") }

/** What the quick top-up buttons add: 100, 200 and 500. */
internal val TOP_UPS = listOf(10_000L, 20_000L, 50_000L)

@Composable
fun CardsScreen(
    cards: List<Cards.WithBalance>,
    moves: List<CardMoveEntity>,
    coupons: List<CouponEntity>,
    transactions: List<TransactionDetailRow>,
    categories: List<CategoryEntity>,
    currency: String,
    onBack: () -> Unit,
    onAddCard: (CardEntity, Long) -> Unit,
    onUpdateCard: (CardEntity) -> Unit,
    onDeleteCard: (CardEntity) -> Unit,
    onTopUp: (CardEntity, Long) -> Unit,
    onCorrect: (CardEntity, Long) -> Unit,
    onRemoveMove: (CardMoveEntity) -> Unit,
    onSaveCoupon: (CouponEntity) -> Unit,
    onUseCoupon: (CouponEntity, Boolean) -> Unit,
    onDeleteCoupon: (CouponEntity) -> Unit,
    credit: CreditActions = CreditActions(),
    /** A card to show straight away. */
    showCard: Long? = null,
    onShownCard: () -> Unit = {},
    /** Opens the metro map, in the card's city when it has one; null on builds without it. */
    onMetroMap: ((city: String?) -> Unit)? = null,
) {
    // Opens on credit cards, unless the only cards are of the other kind.
    var chosen by rememberSaveable { mutableStateOf<Tab?>(null) }
    val tab = chosen ?: if (cards.isNotEmpty() && cards.none { it.card.kind == CardKind.CREDIT }) Tab.OTHER else Tab.CREDIT
    val onCoupons = tab == Tab.COUPONS
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<CardEntity?>(null) }
    var openCardId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingCoupon by remember { mutableStateOf<CouponEntity?>(null) }
    var payingQr by remember { mutableStateOf<CardEntity?>(null) }
    var pickingReminders by remember { mutableStateOf(false) }
    var payingBill by remember { mutableStateOf<Long?>(null) }
    androidx.compose.runtime.LaunchedEffect(showCard, cards) {
        val found = cards.firstOrNull { it.card.id == showCard }
        if (found != null) {
            chosen = if (found.card.kind == CardKind.CREDIT) Tab.CREDIT else Tab.OTHER
            openCardId = showCard
            onShownCard()
        }
    }
    val masked = LocalPrivacyBlur.current
    val now = today()

    SectionPage("Cards & coupons", onBack, if (onCoupons) "Add coupon" else "Add card", { adding = true }) {
        item { Choices(Tab.entries, tab, { it.label }) { chosen = it } }
        if (!onCoupons) {
            val (creditCards, others) = cards.partition { it.card.kind == CardKind.CREDIT }
            val (withMoney, bank) = others.partition { it.card.kind.hasBalance }
            if (tab == Tab.OTHER && others.isEmpty()) {
                item {
                    EmptyNote(
                        Icons.Rounded.CreditCard,
                        "No cards yet",
                        "Metro cards, FASTag, wallets and gift cards keep their balance here.",
                    )
                }
            }
            if (tab == Tab.CREDIT) {
                if (creditCards.isEmpty()) {
                    item { EmptyNote(Icons.Rounded.CreditCard, "No credit cards yet", "Add yours to see what you owe, how much of the limit is left and when the bill is due.") }
                } else {
                    item {
                        CreditOverview(creditCards.filter { it.card.currency == currency }.ifEmpty { creditCards.take(1) }, transactions, currency)
                    }
                }
                item { SmallButton("Reminders", filled = false) { pickingReminders = true } }
                items(creditCards, key = { "card${it.card.id}" }) { held ->
                    CreditCardItem(held, transactions, onOpen = { openCardId = held.card.id }, onPay = { payingBill = held.card.id }, onAddExpense = { credit.onAddExpense(held.card) })
                }
                return@SectionPage
            }
            items(withMoney, key = { "card${it.card.id}" }) { held ->
                BalanceCard(
                    held, transactions, onOpen = { openCardId = held.card.id }, onTopUp = { onTopUp(held.card, it) }, onOther = { onTopUp(held.card, 0L) }, onPayNow = { payingQr = held.card },
                    // Every metro card gets the map; one with no city of its own (Bharat Yatra) opens where you last rode.
                    onMap = if (held.card.kind == CardKind.METRO) onMetroMap?.let { open -> { open(com.justtrack.app.domain.Metro.cityFor(MetroDesign.of(held.card))) } } else null,
                )
            }
            if (bank.isNotEmpty()) {
                item { GroupTitle("Worth remembering") }
                items(bank, key = { "card${it.card.id}" }) { held ->
                    ItemCard(
                        held.card.kind.icon,
                        held.card.name,
                        held.card.tip.ifEmpty { if (held.card.words.isEmpty()) held.card.kind.label else "For ${held.card.words}" },
                        onOpen = { editingCard = held.card },
                    )
                }
            }
        } else {
            val (live, over) = coupons.partition { Cards.isUsable(it, now) }
            if (coupons.isEmpty()) {
                item {
                    EmptyNote(
                        Icons.Rounded.ConfirmationNumber,
                        "No coupons yet",
                        "Keep codes, vouchers and promised cashback here. You'll be reminded before they expire, and when you log something from that shop.",
                    )
                }
            }
            items(live, key = { "coupon${it.id}" }) { coupon ->
                CouponRow(coupon, masked, now, { editingCoupon = coupon }, { onUseCoupon(coupon, true) })
            }
            if (over.isNotEmpty()) {
                item { GroupTitle("Used or expired") }
                items(over, key = { "coupon${it.id}" }) { coupon ->
                    CouponRow(coupon, masked, now, { editingCoupon = coupon }, null)
                }
            }
        }
    }

    val card = editingCard
    val coupon = editingCoupon
    when {
        card != null -> CardEditor(
            card, currency, categories,
            onDismiss = { editingCard = null },
            onSave = { edited, _ -> if (edited.kind == CardKind.CREDIT) credit.onSave(edited, 0L) else onUpdateCard(edited); editingCard = null },
            onDelete = { if (card.kind == CardKind.CREDIT) credit.onDelete(card) else onDeleteCard(card); editingCard = null; openCardId = null },
        )
        coupon != null -> CouponEditor(
            coupon, currency,
            onDismiss = { editingCoupon = null },
            onSave = { onSaveCoupon(it); editingCoupon = null },
            onDelete = { onDeleteCoupon(coupon); editingCoupon = null },
            onUnuse = if (coupon.usedEpochDay != null) ({ onUseCoupon(coupon, false); editingCoupon = null }) else null,
        )
        adding && onCoupons -> CouponEditor(null, currency, { adding = false }, { onSaveCoupon(it); adding = false }, null, null)
        adding -> CardEditor(null, currency, categories, { adding = false }, { added, balance -> chosen = if (added.kind == CardKind.CREDIT) Tab.CREDIT else Tab.OTHER; if (added.kind == CardKind.CREDIT) credit.onSave(added, balance) else onAddCard(added, balance); adding = false }, null, startAs = if (tab == Tab.CREDIT) CardKind.CREDIT else CardKind.METRO)
        else -> cards.firstOrNull { it.card.id == openCardId }?.let { open ->
            if (open.card.kind == CardKind.CREDIT) CreditSheet(
                open, transactions, credit,
                onDismiss = { openCardId = null },
                onEdit = { editingCard = open.card },
                onPay = { payingBill = open.card.id },
            ) else CardSheet(
                open, moves.filter { it.cardId == open.card.id }, transactions.filter { it.cardId == open.card.id },
                onDismiss = { openCardId = null },
                onEdit = { editingCard = open.card },
                onCorrect = { onCorrect(open.card, it) },
                onRemoveMove = onRemoveMove,
                onSetTopUpLink = { onUpdateCard(open.card.copy(topUpLink = it)) },
                onTopUp = { onTopUp(open.card, it) },
            )
        }
    }
    cards.firstOrNull { it.card.id == payingBill }?.let { held ->
        PayBillDialog(held, transactions, credit.accounts, { payingBill = null }) { from, amount -> credit.onPay(held.card, from, amount); payingBill = null }
    }
    if (pickingReminders) CardReminderSheet(cards.map { it.card }.filter { it.kind == CardKind.CREDIT }) { pickingReminders = false }
    payingQr?.let { card -> PayTopUpDialog(card, { payingQr = null }) { onTopUp(card, it); payingQr = null } }
}

@Composable
internal fun TopUpDialog(card: CardEntity, onDismiss: () -> Unit, onDone: (Long) -> Unit) =
    AmountDialog("Top up ${card.name}", "Amount (${MoneyFormat.symbolFor(card.currency).trim()})", "Add", onDismiss = onDismiss, onDone = onDone)

/** "About 6 rides left", from what the last few cost. */
private fun ridesLeft(held: Cards.WithBalance, transactions: List<TransactionDetailRow>): String? {
    if (held.card.kind != CardKind.METRO) return null
    val fares = transactions.filter { it.cardId == held.card.id }.map(Cards::takenBy).filter { it > 0L }.take(10)
    if (fares.size < 3) return null
    return when (val rides = (held.balanceMinor / (fares.sum() / fares.size)).coerceAtLeast(0)) {
        0L -> "Not enough for a usual ride"
        1L -> "About 1 ride left"
        else -> "About $rides rides left"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BalanceCard(held: Cards.WithBalance, transactions: List<TransactionDetailRow>, onOpen: () -> Unit, onTopUp: (Long) -> Unit, onOther: () -> Unit, onPayNow: () -> Unit = {}, onMap: (() -> Unit)? = null) {
    val card = held.card
    val colors = LocalTrackerColors.current
    val ink = if (held.isLow) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSecondaryContainer
    val masked = LocalPrivacyBlur.current
    val rides = remember(held, transactions) { ridesLeft(held, transactions) }
    val design = MetroDesign.of(card)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = when {
            held.isLow -> colors.expenseContainer.copy(alpha = 0.55f)
            design != null -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.secondaryContainer
        },
        contentColor = ink,
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(if (design == null) 18.dp else 10.dp)) {
            if (design != null) {
                MetroFace(design, card.name, MoneyFormat.format(held.balanceMinor, card.currency, masked = masked), arrive = held.balanceMinor)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(card.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Icon(card.kind.icon, contentDescription = card.kind.label, modifier = Modifier.size(24.dp))
                }
                Text(
                    MoneyFormat.format(held.balanceMinor, card.currency, masked = masked),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            val inset = if (design == null) Modifier else Modifier.padding(horizontal = 8.dp)
            val lines = listOfNotNull(
                if (held.isLow) "Running low" else null,
                rides,
                card.expiryEpochDay?.let { if (it < today()) "Expired ${dayText(it)}" else "Use by ${dayText(it)}" },
            )
            if (lines.isNotEmpty()) {
                Text(lines.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = if (held.isLow) colors.expense else if (design != null) MaterialTheme.colorScheme.onSurfaceVariant else ink, modifier = inset.padding(top = if (design == null) 0.dp else 10.dp))
            }
            if (card.kind != CardKind.GIFT) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = inset.padding(top = 8.dp)) {
                    val padding = PaddingValues(horizontal = 12.dp)
                    // Running low, with the card's QR saved: recharge it straight from a UPI app.
                    if (held.isLow && card.topUpLink != null) {
                        Button(onClick = onPayNow, contentPadding = padding) { Text("Pay now") }
                    }
                    TOP_UPS.forEach { amount ->
                        OutlinedButton(onClick = { onTopUp(amount) }, contentPadding = padding) { Text("+${MoneyFormat.format(amount, card.currency)}", color = ink) }
                    }
                    OutlinedButton(onClick = onOther, contentPadding = padding) { Text("Other", color = ink) }
                    if (onMap != null) {
                        androidx.compose.material3.TextButton(onClick = onMap, contentPadding = padding) {
                            Icon(androidx.compose.material.icons.Icons.Rounded.DirectionsSubway, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Map", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

/** A metro card's face: the picture, with its name and balance up in the sky. */
@Composable
internal fun MetroFace(design: MetroDesign, name: String, balance: String, modifier: Modifier = Modifier, arrive: Any? = null) {
    Box(modifier.fillMaxWidth().aspectRatio(1.586f).clip(RoundedCornerShape(16.dp))) {
        MetroPicture(design, Modifier.fillMaxSize(), moving = true, arrive = arrive)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth(0.72f)) {
            Text(name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = design.look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(balance, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = design.look.ink, maxLines = 1)
        }
    }
}

/** Every metro card, side by side. */
@Composable
private fun MetroDesigns(picked: MetroDesign, onPick: (MetroDesign) -> Unit) =
    Designs(remember { listOf(MetroDesign.PLAIN) + (MetroDesign.entries - MetroDesign.PLAIN) }, picked, { it.label }, { it.city }, onPick) { design, modifier -> MetroPicture(design, modifier) }

@Composable
private fun CreditDesigns(picked: CreditDesign, onPick: (CreditDesign) -> Unit) =
    Designs(remember { listOf(CreditDesign.PLAIN) + (CreditDesign.entries - CreditDesign.PLAIN) }, picked, { it.label }, { it.bank }, onPick) { design, modifier -> CreditPicture(design, modifier) }

/** Cards to pick from, with the picked one outlined. */
@Composable
private fun <T : Enum<T>> Designs(
    designs: List<T>,
    picked: T,
    label: (T) -> String,
    about: (T) -> String,
    onPick: (T) -> Unit,
    picture: @Composable (T, Modifier) -> Unit,
) {
    val list = rememberLazyListState(initialFirstVisibleItemIndex = designs.indexOf(picked))
    // Typing a name can pick one that's out of sight.
    LaunchedEffect(picked) {
        val index = designs.indexOf(picked)
        val shown = list.layoutInfo.visibleItemsInfo
        if (shown.isNotEmpty() && shown.none { it.index == index }) list.animateScrollToItem(index)
    }
    LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(designs, key = { it.name }) { design ->
            val chosen = design == picked
            Column(
                modifier = Modifier
                    .width(124.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .selectable(selected = chosen, role = Role.RadioButton) { onPick(design) }
                    .padding(5.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    border = if (chosen) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
                ) { picture(design, Modifier.fillMaxWidth().aspectRatio(1.586f)) }
                Text(
                    label(design),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp),
                )
                Text(about(design), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The kinds that are a card with a number on it, rather than a tag or an app. */
private val CardKind.hasNumber: Boolean get() = this == CardKind.CREDIT || this == CardKind.BANK || this == CardKind.METRO

private class HistoryLine(val day: Long, val at: Long, val text: String, val amount: Long, val move: CardMoveEntity?)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardSheet(
    held: Cards.WithBalance,
    moves: List<CardMoveEntity>,
    spends: List<TransactionDetailRow>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onCorrect: (Long) -> Unit,
    onRemoveMove: (CardMoveEntity) -> Unit,
    onSetTopUpLink: (String?) -> Unit = {},
    onTopUp: (Long) -> Unit = {},
) {
    val masked = LocalPrivacyBlur.current
    var correcting by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf(false) }
    var qrNote by remember { mutableStateOf<String?>(null) }
    val pickQr = rememberQrFromPhoto { read ->
        if (read != null && com.justtrack.app.domain.UpiLink.payeeOf(read) != null) { onSetTopUpLink(read); qrNote = null }
        else qrNote = if (read == null) "Couldn't find a QR in that photo. Try a closer, sharper one." else "That QR isn't a UPI payment QR."
    }
    if (paying) PayTopUpDialog(held.card, { paying = false }) { onTopUp(it); paying = false }
    fun money(minor: Long) = MoneyFormat.format(minor, held.card.currency, masked = masked)

    val history = remember(moves, spends) {
        (moves.map { HistoryLine(it.dateEpochDay, it.createdAtMillis, if (it.kind == CardMoveKind.TOP_UP) "Top-up" else "Balance set", it.amountMinor, it) } +
            spends.map { HistoryLine(it.dateEpochDay, it.createdAtMillis, it.description.ifBlank { it.categoryName ?: "Spend" }, -Cards.takenBy(it), null) })
            .sortedWith(compareByDescending<HistoryLine> { it.day }.thenByDescending { it.at })
    }

    if (correcting) {
        AmountDialog(
            "What's on it now?", "Balance (${MoneyFormat.symbolFor(held.card.currency).trim()})", "Save",
            initial = if (masked) "" else MoneyFormat.formatPlainNumber(held.balanceMinor.coerceAtLeast(0L)),
            allowZero = true,
            onDismiss = { correcting = false },
        ) { onCorrect(it); correcting = false }
    }
    EditorSheet(held.card.name, onDismiss, secure = true) {
        val design = MetroDesign.of(held.card)
        if (design != null) MetroFace(design, held.card.name, money(held.balanceMinor), arrive = held.balanceMinor)
        else Text(money(held.balanceMinor), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
        if (held.card.kind.hasNumber) SecretsPanel(held.card)
        if (held.card.kind.hasBalance) {
            val link = held.card.topUpLink
            if (link != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Top-up QR: ${com.justtrack.app.domain.UpiLink.payeeOf(link) ?: "saved"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = pickQr) { Text("Change") }
                    TextButton(onClick = { onSetTopUpLink(null) }) { Text("Remove") }
                }
            } else {
                Text(
                    "Has a QR on the back for recharging? Add a photo of it to top up from here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            qrNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (held.card.kind.hasBalance) {
                if (held.card.topUpLink != null) SmallButton("Pay now") { paying = true }
                else SmallButton("Add top-up QR") { pickQr() }
            }
            SmallButton("Correct the balance", filled = !held.card.kind.hasBalance) { correcting = true }
            SmallButton("Edit card", filled = false, onClick = onEdit)
        }
        Column {
            history.take(60).forEach { line ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                        Text(line.text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(dayText(line.day), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        (if (line.amount > 0L) "+" else "") + money(line.amount),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = if (line.amount > 0L) LocalTrackerColors.current.income else MaterialTheme.colorScheme.onSurface,
                    )
                    if (line.move != null) {
                        IconButton(onClick = { onRemoveMove(line.move) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove ${line.text.lowercase()}", modifier = Modifier.size(18.dp))
                        }
                    } else {
                        Box(Modifier.size(48.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CardEditor(
    initial: CardEntity?,
    currency: String,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (CardEntity, Long) -> Unit,
    onDelete: (() -> Unit)?,
    startAs: CardKind = CardKind.CREDIT,
) {
    var kind by remember { mutableStateOf(initial?.kind ?: startAs) }
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var balance by remember { mutableStateOf("") }
    var low by remember { mutableStateOf(if (initial == null) "100" else initial.lowMinor?.let(MoneyFormat::formatPlainNumber).orEmpty()) }
    var words by remember { mutableStateOf(initial?.words) }
    var categoryId by remember { mutableStateOf(initial?.categoryId) }
    var tip by remember { mutableStateOf(initial?.tip.orEmpty()) }
    var expiry by remember { mutableStateOf(initial?.expiryEpochDay) }
    var design by remember { mutableStateOf(initial?.design.orEmpty()) }
    var tappedName by remember { mutableStateOf("") }
    var fee by remember { mutableStateOf(initial?.feeMinor?.let(MoneyFormat::formatPlainNumber).orEmpty()) }
    var feeDay by remember { mutableStateOf(initial?.feeEpochDay) }
    var waivedAt by remember { mutableStateOf(initial?.feeWaivedAtMinor?.let(MoneyFormat::formatPlainNumber).orEmpty()) }
    var limit by remember { mutableStateOf(initial?.limitMinor?.let(MoneyFormat::formatPlainNumber).orEmpty()) }
    var billDay by remember { mutableStateOf(initial?.billDay?.toString().orEmpty()) }
    var dueDay by remember { mutableStateOf(initial?.dueDay?.toString().orEmpty()) }
    var picking by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val safe = remember { CardSafe(context) }
    val secrets = remember { SecretsDraft() }
    secrets.anyNumber = kind == CardKind.METRO
    val symbol = MoneyFormat.symbolFor(initial?.currency ?: currency).trim()
    val shownDesign = MetroDesign.entries.firstOrNull { it.name == design } ?: MetroDesign.fromName(name)
    val creditDesign = CreditDesign.entries.firstOrNull { it.name == design } ?: CreditDesign.fromName(name)
    fun dayOk(text: String) = text.isBlank() || text.trim().toIntOrNull() in 1..31
    val usedName = name.trim().ifEmpty {
        when (kind) {
            CardKind.METRO -> shownDesign.label
            CardKind.CREDIT -> creditDesign.fullName
            CardKind.FASTAG -> kind.label
            else -> ""
        }
    }
    val usedWords = words ?: if (kind == CardKind.METRO) shownDesign.noteWords else if (kind == CardKind.CREDIT) creditDesign.noteWords else Cards.wordsFor(kind, usedName)
    val balanceMinor = if (balance.isBlank()) 0L else parseMinor(balance)

    EditorSheet(
        title = if (initial == null) "Add a card" else "Edit card",
        onDismiss = onDismiss,
        canSave = usedName.isNotEmpty() && (initial != null || secrets.ok) && balanceMinor != null && (low.isBlank() || parseMinor(low) != null) &&
            (kind != CardKind.CREDIT || ((limit.isBlank() || parseMinor(limit) != null) && (fee.isBlank() || parseMinor(fee) != null) && (waivedAt.isBlank() || parseMinor(waivedAt) != null) && dayOk(billDay) && dayOk(dueDay))),
        onSave = {
            val saved = (initial ?: CardEntity(name = "", kind = kind, currency = currency)).copy(
                    name = usedName,
                    kind = kind,
                    lowMinor = if (kind.hasBalance) parseMinor(low)?.takeIf { it > 0L } else null,
                    words = usedWords.split(',').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", "),
                    categoryId = categoryId,
                    tip = if (kind.hasBalance) "" else tip.trim(),
                    expiryEpochDay = if (kind.hasBalance) expiry else null,
                    design = if (kind == CardKind.METRO || kind == CardKind.CREDIT) design else "",
                    limitMinor = if (kind == CardKind.CREDIT) parseMinor(limit)?.takeIf { it > 0L } else null,
                    billDay = if (kind == CardKind.CREDIT) billDay.trim().toIntOrNull() else null,
                    dueDay = if (kind == CardKind.CREDIT) dueDay.trim().toIntOrNull() else null,
                    feeMinor = if (kind == CardKind.CREDIT) parseMinor(fee)?.takeIf { it > 0L } else null,
                    feeEpochDay = if (kind == CardKind.CREDIT && fee.isNotBlank()) feeDay else null,
                    feeWaivedAtMinor = if (kind == CardKind.CREDIT && fee.isNotBlank()) parseMinor(waivedAt)?.takeIf { it > 0L } else null,
            )
            if (initial == null && kind.hasNumber) {
                secrets.toSecrets()?.let {
                    if (!safe.put(saved, it)) Toast.makeText(context, "The card was added, but its number couldn't be locked away", Toast.LENGTH_LONG).show()
                }
            }
            onSave(saved, balanceMinor ?: 0L)
        },
        deleteNote = if (kind == CardKind.CREDIT) "Its expenses stay in your records, under another account. That account's balance doesn't change." else "Expenses paid with it stay in your records.",
        onDelete = onDelete?.let { remove -> { safe.remove(initial!!); remove() } },
        secure = true,
    ) {
        if (initial == null) {
            TapToFill { card ->
                card.secrets?.let(secrets::fill)
                // A tap can't always tell a credit card from a debit card, so it doesn't undo that choice.
                kind = if (card.kind == CardKind.BANK && (kind == CardKind.CREDIT || "credit" in card.name.lowercase())) CardKind.CREDIT else card.kind
                // Leaves alone a name or design that was chosen by hand.
                if (name.isBlank() || name == tappedName) name = card.name
                if (card.name.isNotEmpty()) design = ""
                tappedName = card.name
            }
        }
        // What's owed on a credit card lives in its account, so a saved card can't turn into or out of one.
        if (initial?.kind != CardKind.CREDIT) {
            Choices(if (initial == null) CardKind.entries else CardKind.entries - CardKind.CREDIT, kind, { it.label }) { if (it != kind) design = ""; kind = it }
        }
        if (kind == CardKind.METRO) MetroDesigns(shownDesign) { design = it.name }
        if (kind == CardKind.CREDIT) CreditDesigns(creditDesign) { design = it.name }
        Field(
            name, { name = it }, "Name", capitals = KeyboardCapitalization.Words,
            placeholder = when (kind) {
                CardKind.METRO -> shownDesign.label
                CardKind.FASTAG -> "FASTag"
                CardKind.EV -> "Tata Power EZ Charge"
                CardKind.WALLET -> "Amazon Pay"
                CardKind.GIFT -> "Myntra gift card"
                CardKind.CREDIT -> creditDesign.fullName
                CardKind.BANK -> "Amazon Pay ICICI"
            },
        )
        if (kind.hasNumber) {
            if (initial == null) SecretsFields(secrets) else SecretsPanel(initial)
        }
        if (kind.hasBalance) {
            if (initial == null) Field(balance, { balance = it }, "On it now ($symbol)", number = true)
            Field(low, { low = it }, "Tell me when it's below ($symbol)", number = true, hint = "Leave empty for never")
        } else if (kind == CardKind.CREDIT) {
            if (initial == null) Field(balance, { balance = it }, "Outstanding now ($symbol)", number = true, hint = "What you owe on it today. Leave empty for nothing")
            Field(limit, { limit = it }, "Credit limit ($symbol)", number = true)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(billDay, { billDay = it }, "Bill day", Modifier.weight(1f), number = true, placeholder = "14", hint = if (dayOk(billDay)) "Of the month" else "From 1 to 31")
                Field(dueDay, { dueDay = it }, "Due day", Modifier.weight(1f), number = true, placeholder = "3", hint = if (dayOk(dueDay)) "Of the month" else "From 1 to 31")
            }
            Field(fee, { fee = it }, "Yearly fee ($symbol)", number = true, hint = "Leave empty if it's free for life")
            if (fee.isNotBlank()) {
                DayField("Next charged on", feeDay) { feeDay = it }
                Field(waivedAt, { waivedAt = it }, "Skipped if you spend ($symbol)", number = true, hint = "In the year before it's charged. Leave empty if it always is")
            }
            Field(tip, { tip = it }, "Benefits (optional)", placeholder = "Cashback, lounge visits, fee waiver", singleLine = false)
        } else {
            Field(tip, { tip = it }, "What's it good for", placeholder = "5% back on Amazon")
        }
        Field(
            usedWords, { words = it }, "Words in a note", capitals = KeyboardCapitalization.None, placeholder = "metro, namma metro",
            hint = if (kind.hasBalance) "Offers to deduct from this card when a note has one of these" else "Reminds you of this card when a note has one of these",
        )
        FieldLabel("And for everything in")
        Box {
            OutlinedButton(onClick = { picking = true }) { Text(categories.firstOrNull { it.id == categoryId }?.name ?: "No category") }
            DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                DropdownMenuItem(text = { Text("No category") }, onClick = { categoryId = null; picking = false })
                categories.filter { it.type == CategoryType.EXPENSE }.forEach { category ->
                    DropdownMenuItem(text = { Text(category.name) }, onClick = { categoryId = category.id; picking = false })
                }
            }
        }
        if (kind.hasBalance) DayField("Expires", expiry, none = "Doesn't") { expiry = it }
    }
}

@Composable
private fun CouponRow(coupon: CouponEntity, masked: Boolean, now: Long, onOpen: () -> Unit, onUse: (() -> Unit)?) {
    val context = LocalContext.current
    val expiry = coupon.expiryEpochDay
    val used = coupon.usedEpochDay
    val left = expiry?.minus(now)
    val cashback = coupon.kind == CouponKind.CASHBACK
    ItemCard(
        icon = coupon.kind.icon,
        title = coupon.title,
        subtitle = listOfNotNull(
            coupon.store.ifEmpty { null },
            when {
                used != null -> (if (cashback) "got it " else "used ") + dayText(used)
                left == null -> null
                left < 0L -> (if (cashback) "was due " else "expired ") + dayText(expiry)
                left == 0L -> if (cashback) "due today" else "last day today"
                left == 1L -> if (cashback) "due tomorrow" else "ends tomorrow"
                else -> (if (cashback) "due by " else "until ") + dayText(expiry)
            },
        ).joinToString(", ").replaceFirstChar { it.uppercase() },
        trailing = coupon.valueMinor?.let { MoneyFormat.format(it, coupon.currency, masked = masked) },
        urgent = onUse != null && left != null && left <= 3L,
        about = coupon.notes,
        onOpen = onOpen,
        buttons = if (onUse == null) null else ({
            if (coupon.code.isNotEmpty()) {
                SmallButton("Copy ${coupon.code.take(16)}") {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Coupon", coupon.code))
                }
            }
            SmallButton(if (cashback) "Got it" else "Used it", filled = coupon.code.isEmpty(), onClick = onUse)
        }),
    )
}

@Composable
private fun CouponEditor(
    initial: CouponEntity?,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (CouponEntity) -> Unit,
    onDelete: (() -> Unit)?,
    onUnuse: (() -> Unit)?,
) {
    var kind by remember { mutableStateOf(initial?.kind ?: CouponKind.COUPON) }
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var store by remember { mutableStateOf(initial?.store.orEmpty()) }
    var code by remember { mutableStateOf(initial?.code.orEmpty()) }
    var value by remember { mutableStateOf(initial?.valueMinor?.let(MoneyFormat::formatPlainNumber).orEmpty()) }
    var expiry by remember { mutableStateOf(initial?.expiryEpochDay) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    EditorSheet(
        title = if (initial == null) "Add a coupon" else "Edit coupon",
        onDismiss = onDismiss,
        canSave = title.isNotBlank() && (value.isBlank() || parseMinor(value) != null),
        onSave = {
            onSave(
                (initial ?: CouponEntity(title = "", currency = currency)).copy(
                    title = title.trim(), kind = kind, store = store.trim(), code = code.trim(),
                    valueMinor = parseMinor(value)?.takeIf { it > 0L }, expiryEpochDay = expiry, notes = notes.trim(),
                ),
            )
        },
        onDelete = onDelete,
    ) {
        Choices(CouponKind.entries, kind, { it.label }) { kind = it }
        Field(title, { title = it }, "What it gives", placeholder = if (kind == CouponKind.CASHBACK) "Cashback on the last order" else "20% off shoes")
        Field(store, { store = it }, "Shop", capitals = KeyboardCapitalization.Words, placeholder = "Myntra", hint = "You'll be reminded of it when a note names this shop")
        if (kind != CouponKind.CASHBACK) Field(code, { code = it }, "Code", capitals = KeyboardCapitalization.Characters)
        Field(value, { value = it }, "Worth (${MoneyFormat.symbolFor(initial?.currency ?: currency).trim()}), if you know", number = true)
        DayField(if (kind == CouponKind.CASHBACK) "Expected by" else "Expires", expiry, listOf("7 days" to 7L, "30 days" to 30L)) { expiry = it }
        Field(notes, { notes = it }, "Note (optional)", singleLine = false)
        if (onUnuse != null) SmallButton("Not used after all", filled = false, onClick = onUnuse)
    }
}
