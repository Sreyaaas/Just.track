package com.justtrack.app.ui.cards

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Toll
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.ui.text.font.FontFamily
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.justtrack.app.domain.CreditCards
import com.justtrack.app.domain.CreditDesign
import com.justtrack.app.domain.todayLocal
import com.justtrack.app.lock.CardSafe
import com.justtrack.app.lock.PhoneLock
import com.justtrack.app.lock.findFragmentActivity
import com.justtrack.app.ui.components.sheetScroll
import android.widget.Toast
import com.justtrack.app.domain.MetroDesign
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.components.BrandLogoImage
import com.justtrack.app.ui.components.brandLogoFor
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

private enum class Tab(val label: String) { CREDIT("Credit cards"), OTHER("Other cards"), COUPONS("Gifts & coupons") }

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
    /** Rides with stations, for the usual one on the metro card; and opening one. */
    metroRides: List<com.justtrack.app.domain.MetroHabits.Ride> = emptyList(),
    onMetroRide: (from: String, to: String) -> Unit = { _, _ -> },
    /** Logs a ride on this card in one tap. */
    onLogRide: (card: CardEntity, from: String, to: String, fareMinor: Long) -> Unit = { _, _, _, _ -> },
) {
    fun metroOn(card: CardEntity) = if (onMetroMap == null) MetroCardActions() else MetroCardActions(
        metroRides, onMetroRide,
        // One with no city of its own (Bharat Yatra) opens where you last rode.
        onMap = { onMetroMap(com.justtrack.app.domain.Metro.cityFor(MetroDesign.of(card))) },
        onLogRide = { f, t, fare -> onLogRide(card, f, t, fare) },
    )
    // Opens on credit cards, unless the only active cards are of the other kind.
    val activeCards = remember(cards) { cards.filter { !it.card.isArchived } }
    val archivedCards = remember(cards) { cards.filter { it.card.isArchived } }
    val activeCoupons = remember(coupons) { coupons.filter { !it.isArchived } }
    val archivedCoupons = remember(coupons) { coupons.filter { it.isArchived } }
    val context = LocalContext.current

    var chosen by rememberSaveable { mutableStateOf<Tab?>(null) }
    val tab = chosen ?: if (activeCards.isNotEmpty() && activeCards.none { it.card.kind == CardKind.CREDIT }) Tab.OTHER else Tab.CREDIT
    val onCoupons = tab == Tab.COUPONS
    var adding by rememberSaveable { mutableStateOf(false) }
    var giftPrefill by remember { mutableStateOf<ParsedGiftCard?>(null) }
    var editingCard by remember { mutableStateOf<CardEntity?>(null) }
    var openCardId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingCoupon by remember { mutableStateOf<CouponEntity?>(null) }
    var showingCoupon by remember { mutableStateOf<CouponEntity?>(null) }
    var payingQr by remember { mutableStateOf<CardEntity?>(null) }
    var pickingReminders by remember { mutableStateOf(false) }
    var payingBill by remember { mutableStateOf<Long?>(null) }
    var topMenu by remember { mutableStateOf(false) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var metroTileHidden by remember { mutableStateOf(context.getSharedPreferences("cards_ui", Context.MODE_PRIVATE).getBoolean("metro_tile_hidden", false)) }
    androidx.compose.runtime.LaunchedEffect(CardsTarget.incomingText) {
        val incoming = CardsTarget.incomingText ?: return@LaunchedEffect
        CardsTarget.incomingText = null
        chosen = Tab.COUPONS
        giftPrefill = parseGiftCardText(incoming, today())
        adding = true
    }
    androidx.compose.runtime.LaunchedEffect(showCard, cards) {
        val found = cards.firstOrNull { it.card.id == showCard }
        if (found != null) {
            if (found.card.isArchived) {
                showArchived = true
            } else {
                chosen = when (found.card.kind) {
                    CardKind.CREDIT -> Tab.CREDIT
                    CardKind.GIFT -> Tab.COUPONS
                    else -> Tab.OTHER
                }
                openCardId = showCard
            }
            onShownCard()
        }
    }
    val masked = LocalPrivacyBlur.current
    val now = today()

    val (creditCards, nonCredit) = activeCards.partition { it.card.kind == CardKind.CREDIT }
    val (giftCards, others) = nonCredit.partition { it.card.kind == CardKind.GIFT }
    val waiting = remember(activeCards, activeCoupons, transactions, now) { waitingTabs(activeCards, activeCoupons, transactions, now) }
    // The credit card that's showing; the numbers under it are this one's.
    val creditPager = androidx.compose.foundation.pager.rememberPagerState { creditCards.size }
    val pageScope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.runtime.LaunchedEffect(openCardId) {
        val page = creditCards.indexOfFirst { it.card.id == openCardId }
        if (page >= 0 && page != creditPager.currentPage) creditPager.scrollToPage(page)
    }

    SectionPage(
        title = "Cards & coupons",
        onBack = onBack,
        addLabel = if (onCoupons) "Add coupon" else "Add card",
        onAdd = { adding = true },
        actions = {
            // Discreet overflow menu for Archived items (no loud badge or banner).
            Box {
                IconButton(onClick = { topMenu = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(expanded = topMenu, onDismissRequest = { topMenu = false }) {
                    if (creditCards.isNotEmpty()) DropdownMenuItem(
                        text = { Text("Bill reminders") },
                        leadingIcon = { Icon(Icons.Rounded.Notifications, contentDescription = null) },
                        onClick = { topMenu = false; pickingReminders = true },
                    )
                    DropdownMenuItem(
                        text = { Text("Archived") },
                        leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                        onClick = { topMenu = false; showArchived = true },
                    )
                }
            }
        },
    ) {
        item { CardTabs(tab, waiting) { chosen = it } }
        if (!onCoupons) {
            val (withMoney, bank) = others.partition { it.card.kind.hasBalance }
            // Metro for anyone: no card needed. Shown until closed, and only when there's no metro card to open it from.
            if (tab == Tab.OTHER && onMetroMap != null && !metroTileHidden && others.none { it.card.kind == CardKind.METRO }) {
                item(key = "metro-no-card") {
                    MetroNoCardTile(onOpen = onMetroMap, onHide = {
                        context.getSharedPreferences("cards_ui", Context.MODE_PRIVATE).edit().putBoolean("metro_tile_hidden", true).apply()
                        metroTileHidden = true
                        Toast.makeText(context, "Hidden. Metro is still in the side menu", Toast.LENGTH_SHORT).show()
                    })
                }
            }
            if (tab == Tab.OTHER && others.isEmpty()) {
                item {
                    EmptyNote(
                        Icons.Rounded.CreditCard,
                        "No cards yet",
                        "Metro cards, FASTag, wallets and bank cards live here.",
                    )
                }
            }
            if (tab == Tab.CREDIT) {
                if (creditCards.isEmpty()) {
                    item { EmptyNote(Icons.Rounded.CreditCard, "No credit cards yet", "Add yours to see what you owe, how much of the limit is left and when the bill is due.") }
                }
                if (creditCards.isNotEmpty()) {
                    item(key = "credit-top") { CreditOverview(creditCards.filter { it.card.currency == currency }.ifEmpty { creditCards.take(1) }, transactions, currency) }
                    item(key = "credit-ahead") {
                        BillTimeline(creditCards, transactions) { picked ->
                            val page = creditCards.indexOfFirst { it.card.id == picked.id }
                            if (creditCards.size == 1 || page == creditPager.currentPage) openCardId = picked.id
                            else if (page >= 0) pageScope.launch { creditPager.animateScrollToPage(page) }
                        }
                    }
                    item(key = "credit-faces") {
                        if (creditCards.size == 1) CreditFlip(creditCards.first(), transactions)
                        else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            androidx.compose.foundation.pager.HorizontalPager(
                                creditPager, contentPadding = PaddingValues(end = 28.dp), pageSpacing = 10.dp, key = { creditCards.getOrNull(it)?.card?.id ?: it },
                            ) { page -> creditCards.getOrNull(page)?.let { held -> CreditFlip(held, transactions) } }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
                                creditCards.indices.forEach { n ->
                                    val on = n == creditPager.currentPage
                                    Box(Modifier.size(width = if (on) 18.dp else 6.dp, height = 6.dp).clip(RoundedCornerShape(3.dp)).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant))
                                }
                            }
                        }
                    }
                    val held = creditCards[creditPager.currentPage.coerceIn(creditCards.indices)]
                    item(key = "credit-facts") {
                        CreditFacts(held, transactions, only = creditCards.size == 1, onPay = { payingBill = held.card.id }, onAddExpense = { credit.onAddExpense(held.card) }, onOpen = { openCardId = held.card.id })
                    }
                    item(key = "credit-recent") { CreditRecent(held.card, transactions, credit.onOpenEntry) { openCardId = held.card.id } }
                    item { SmallButton("Reminders", filled = false) { pickingReminders = true } }
                }
                return@SectionPage
            }
            // One card already says its own balance.
            if (withMoney.size > 1) item(key = "other-top") {
                val mine = withMoney.filter { it.card.currency == currency }
                val low = withMoney.filter { it.isLow }.map { it.card.name }
                TopSum("On your cards", MoneyFormat.format(mine.sumOf { it.balanceMinor }, currency, masked = masked), if (low.isEmpty()) "Across ${withMoney.size} cards" else "Running low: ${low.joinToString(", ")}")
            }
            items(withMoney, key = { "card${it.card.id}" }) { held ->
                if (held.card.kind == CardKind.METRO) MetroCardTile(held, transactions, metroOn(held.card), onOpen = { openCardId = held.card.id }, onTopUp = { onTopUp(held.card, 0L) })
                else BalanceCard(held, transactions, onOpen = { openCardId = held.card.id }, onTopUp = { onTopUp(held.card, it) }, onOther = { onTopUp(held.card, 0L) }, onPayNow = { payingQr = held.card })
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
            val (live, over) = activeCoupons.partition { Cards.isUsable(it, now) }
            if (giftCards.isEmpty() && activeCoupons.isEmpty()) {
                item {
                    EmptyNote(
                        Icons.Rounded.CardGiftcard,
                        "No gift cards or coupons yet",
                        "Keep gift cards, codes, vouchers and promised cashback here. You'll be reminded before they expire, and when you log something from that shop.",
                    )
                }
            }
            val gifts = giftCards.filter { it.balanceMinor > 0L && (it.card.expiryEpochDay ?: Long.MAX_VALUE) >= now }
            if (live.isNotEmpty() || gifts.isNotEmpty()) item(key = "gift-top") {
                val worth = gifts.filter { it.card.currency == currency }.sumOf { it.balanceMinor } + live.filter { it.currency == currency }.sumOf { it.valueMinor ?: 0L }
                val count = gifts.size + live.size
                val first = (gifts.mapNotNull { g -> g.card.expiryEpochDay?.let { it to g.card.name } } + live.mapNotNull { c -> c.expiryEpochDay?.let { it to c.title } }).minByOrNull { it.first }
                val things = "$count ${if (count == 1) "thing" else "things"} to use"
                TopSum(
                    if (worth > 0L) "Waiting to be used" else "Ready for you", if (worth > 0L) MoneyFormat.format(worth, currency, masked = masked) else things,
                    if (worth > 0L) things else null,
                    next = first?.let { (day, name) -> {
                        Text(
                            "$name ends " + when (day - now) { 0L -> "today"; 1L -> "tomorrow"; else -> dayText(day) }, style = MaterialTheme.typography.titleSmall,
                            color = if (day - now <= 3L) LocalTrackerColors.current.expense else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    } },
                )
            }
            if (giftCards.isNotEmpty()) {
                item { GroupTitle("Gift cards") }
                items(giftCards, key = { "gift${it.card.id}" }) { held ->
                    BalanceCard(held, transactions, onOpen = { openCardId = held.card.id }, onTopUp = { onTopUp(held.card, it) }, onOther = { onTopUp(held.card, 0L) }, onPayNow = { payingQr = held.card })
                }
            }
            if (live.isNotEmpty()) {
                if (giftCards.isNotEmpty()) item { GroupTitle("Coupons & cashback") }
                items(live.sortedBy { it.expiryEpochDay ?: Long.MAX_VALUE }, key = { "coupon${it.id}" }) { coupon ->
                    CouponRow(coupon, masked, now, { if (coupon.code.isBlank()) editingCoupon = coupon else showingCoupon = coupon }, { onUseCoupon(coupon, true) })
                }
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
        card != null -> {
            val heldCard = cards.firstOrNull { it.card.id == card.id }
            val archiveWarning = when {
                card.kind == CardKind.CREDIT && heldCard != null -> {
                    val owed = CreditCards.standing(card, heldCard.balanceMinor, transactions, todayLocal()).owedMinor
                    if (owed > 0L) "You still owe ${MoneyFormat.format(owed, card.currency, masked = masked)} on this card. Archiving hides it from totals and bill reminders while keeping its account, expenses, and card details intact. Restore it anytime from ⋮ → Archived."
                    else "Archiving hides it from the list and bill reminders while keeping its account, expenses, and card details intact. Restore or permanently delete it from ⋮ → Archived."
                }
                card.kind.hasBalance && heldCard != null && heldCard.balanceMinor > 0L ->
                    "${MoneyFormat.format(heldCard.balanceMinor, card.currency, masked = masked)} is still on this card. Archiving hides it from active cards and reminders while keeping its balance, details, and history intact. Restore it anytime from ⋮ → Archived."
                else -> "Archiving hides it from the list and reminders while keeping its history and details intact. Restore or permanently delete it from ⋮ → Archived."
            }
            CardEditor(
                card, currency, categories,
                onDismiss = { editingCard = null },
                onSave = { edited, _ -> if (edited.kind == CardKind.CREDIT) credit.onSave(edited, 0L) else onUpdateCard(edited); editingCard = null },
                onArchive = {
                    onUpdateCard(card.copy(isArchived = true))
                    Toast.makeText(context, "${card.name} archived", Toast.LENGTH_SHORT).show()
                    editingCard = null
                    openCardId = null
                },
                archiveNote = archiveWarning,
            )
        }
        coupon != null -> CouponEditor(
            coupon, currency,
            onDismiss = { editingCoupon = null },
            onSave = { onSaveCoupon(it); editingCoupon = null },
            onArchive = {
                onSaveCoupon(coupon.copy(isArchived = true))
                Toast.makeText(context, "${coupon.title} archived", Toast.LENGTH_SHORT).show()
                editingCoupon = null
            },
            onUnuse = if (coupon.usedEpochDay != null) ({ onUseCoupon(coupon, false); editingCoupon = null }) else null,
        )
        adding && onCoupons && giftPrefill == null -> CouponEditor(null, currency, { adding = false }, { onSaveCoupon(it); adding = false }, null, null)
        adding -> CardEditor(
            null, currency, categories,
            onDismiss = { adding = false; giftPrefill = null },
            onSave = { added, balance ->
                chosen = when (added.kind) {
                    CardKind.CREDIT -> Tab.CREDIT
                    CardKind.GIFT -> Tab.COUPONS
                    else -> Tab.OTHER
                }
                if (added.kind == CardKind.CREDIT) credit.onSave(added, balance) else onAddCard(added, balance)
                adding = false
                giftPrefill = null
            },
            onArchive = null,
            startAs = if (giftPrefill != null) CardKind.GIFT else if (tab == Tab.CREDIT) CardKind.CREDIT else CardKind.METRO,
            prefill = giftPrefill,
        )
        else -> activeCards.firstOrNull { it.card.id == openCardId }?.let { open ->
            if (open.card.kind == CardKind.CREDIT) CreditSheet(
                open, transactions, credit,
                onDismiss = { openCardId = null },
                onEdit = { editingCard = open.card },
                onPay = { payingBill = open.card.id },
            ) else if (open.card.kind == CardKind.METRO) MetroCardSheet(
                open, moves.filter { it.cardId == open.card.id }, transactions.filter { it.cardId == open.card.id }, metroOn(open.card),
                onDismiss = { openCardId = null },
                onEdit = { editingCard = open.card },
                onCorrect = { onCorrect(open.card, it) },
                onRemoveMove = onRemoveMove,
                onSetTopUpLink = { onUpdateCard(open.card.copy(topUpLink = it)) },
                onTopUp = { onTopUp(open.card, it) },
                onOpenEntry = credit.onOpenEntry,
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
    showingCoupon?.let { shown ->
        CouponAtCounter(
            shown,
            onCopy = {
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Coupon", shown.code))
                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            },
            onUse = { onUseCoupon(shown, true); showingCoupon = null },
            onEdit = { showingCoupon = null; editingCoupon = shown },
            onClose = { showingCoupon = null },
        )
    }
    if (showArchived) {
        ArchivedCardsSheet(
            archivedCards = archivedCards,
            archivedCoupons = archivedCoupons,
            moves = moves,
            transactions = transactions,
            masked = masked,
            onDismiss = { showArchived = false },
            onRestoreCard = { card ->
                onUpdateCard(card.copy(isArchived = false))
                Toast.makeText(context, "${card.name} restored", Toast.LENGTH_SHORT).show()
            },
            onDeleteCardForever = { card ->
                CardSafe(context).remove(card)
                if (card.kind == CardKind.CREDIT) credit.onDelete(card) else onDeleteCard(card)
                if (openCardId == card.id) openCardId = null
            },
            onRestoreCoupon = { coupon ->
                onSaveCoupon(coupon.copy(isArchived = false))
                Toast.makeText(context, "${coupon.title} restored", Toast.LENGTH_SHORT).show()
            },
            onDeleteCouponForever = onDeleteCoupon,
        )
    }
    activeCards.firstOrNull { it.card.id == payingBill }?.let { held ->
        PayBillDialog(held, transactions, credit.accounts, { payingBill = null }) { from, amount -> credit.onPay(held.card, from, amount); payingBill = null }
    }
    if (pickingReminders) CardReminderSheet(activeCards.map { it.card }.filter { it.kind == CardKind.CREDIT }) { pickingReminders = false }
    payingQr?.let { card -> PayTopUpDialog(card, { payingQr = null }) { onTopUp(card, it); payingQr = null } }
}

/** The three kinds, sized to fit side by side, with a dot on one that needs a look; they scroll only when the phone's text is very large. */
@Composable
private fun CardTabs(selected: Tab, waiting: Set<Tab>, onPick: (Tab) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Tab.entries.forEach { tab ->
            val on = tab == selected
            Surface(
                selected = on,
                onClick = { onPick(tab) },
                shape = RoundedCornerShape(12.dp),
                color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Box {
                    Text(tab.label, style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp))
                    if (tab in waiting && !on) Box(
                        Modifier.align(Alignment.TopEnd).padding(5.dp).size(6.dp).clip(CircleShape).background(LocalTrackerColors.current.expense)
                            .semantics { contentDescription = "Needs a look" },
                    )
                }
            }
        }
    }
}

/** The tabs with something that can't wait: a bill due within 5 days, a gift card or coupon ending within 3, or a card running low. */
private fun waitingTabs(cards: List<Cards.WithBalance>, coupons: List<CouponEntity>, transactions: List<TransactionDetailRow>, now: Long): Set<Tab> = buildSet {
    cards.forEach { held ->
        val card = held.card
        when {
            card.kind == CardKind.CREDIT -> {
                val standing = CreditCards.standing(card, held.balanceMinor, transactions, todayLocal())
                if (standing.billLeftMinor > 0L && (standing.dueEpochDay ?: Long.MAX_VALUE) - now in 0L..5L) add(Tab.CREDIT)
            }
            card.kind == CardKind.GIFT -> if (held.balanceMinor > 0L && (card.expiryEpochDay ?: Long.MAX_VALUE) - now in 0L..3L) add(Tab.COUPONS)
            card.kind.hasBalance && held.isLow -> add(Tab.OTHER)
        }
    }
    if (coupons.any { Cards.isUsable(it, now) && (it.expiryEpochDay ?: Long.MAX_VALUE) - now in 0L..3L }) add(Tab.COUPONS)
}

@Composable
internal fun TopUpDialog(card: CardEntity, onDismiss: () -> Unit, onDone: (Long) -> Unit) =
    AmountDialog("Top up ${card.name}", "Amount (${MoneyFormat.symbolFor(card.currency).trim()})", "Add", onDismiss = onDismiss, onDone = onDone)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BalanceCard(held: Cards.WithBalance, transactions: List<TransactionDetailRow>, onOpen: () -> Unit, onTopUp: (Long) -> Unit, onOther: () -> Unit, onPayNow: () -> Unit = {}) {
    val card = held.card
    val colors = LocalTrackerColors.current
    val ink = MaterialTheme.colorScheme.onSurface
    val masked = LocalPrivacyBlur.current
    if (card.kind == CardKind.GIFT) {
        val details = remember(card.tip) { GiftCardDetails.parse(card.tip) }
        val logo = remember(card.name, card.words) { brandLogoFor(card.name, card.words) }
        val expiry = card.expiryEpochDay
        val now = today()
        GiftCardFace(
            name = card.name,
            balance = MoneyFormat.format(held.balanceMinor, card.currency, masked = masked),
            logo = logo,
            code = details.codeOrNumber.takeIf { it.isNotBlank() }?.let { maskGiftCode(it) },
            badge = when {
                held.balanceMinor <= 0L -> "Used"
                expiry != null && expiry < now -> "Expired"
                expiry != null && expiry - now <= 7 -> "${expiry - now}d left"
                else -> null
            },
            footer = expiry?.let { "Valid till ${dayText(it)}" },
            used = held.balanceMinor <= 0L || (expiry != null && expiry < now),
            onClick = onOpen,
        )
        return
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = ink,
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            val brandLogo = remember(card.name, card.words) { brandLogoFor(card.name, card.words) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (brandLogo != null) {
                    BrandLogoImage(brandLogo, 38.dp)
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(ink.copy(alpha = 0.12f)),
                    ) {
                        Icon(card.kind.icon, contentDescription = card.kind.label, modifier = Modifier.size(20.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(card.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!card.name.equals(card.kind.label, ignoreCase = true)) Text(card.kind.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    MoneyFormat.format(held.balanceMinor, card.currency, masked = masked),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (held.isLow) colors.expense else ink,
                    maxLines = 1,
                )
            }
            val lines = listOfNotNull(
                when {
                    card.kind == CardKind.GIFT && held.balanceMinor <= 0L -> "Used"
                    held.isLow && card.kind != CardKind.GIFT -> "Running low"
                    else -> null
                },
                card.expiryEpochDay?.let { if (it < today()) "Expired ${dayText(it)}" else "Use by ${dayText(it)}" },
            )
            if (lines.isNotEmpty()) {
                val warn = held.isLow && card.kind != CardKind.GIFT
                Text(lines.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = if (warn) colors.expense else ink)
            }
            if (card.kind != CardKind.GIFT) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    val padding = PaddingValues(horizontal = 12.dp)
                    // Running low, with the card's QR saved: recharge it straight from a UPI app.
                    if (held.isLow && card.topUpLink != null) {
                        Button(onClick = onPayNow, contentPadding = padding) { Text("Pay now (Beta)") }
                    }
                    TOP_UPS.forEach { amount ->
                        OutlinedButton(onClick = { onTopUp(amount) }, contentPadding = padding, modifier = Modifier.height(36.dp)) { Text("+${MoneyFormat.format(amount, card.currency)}", color = ink) }
                    }
                    OutlinedButton(onClick = onOther, contentPadding = padding, modifier = Modifier.height(36.dp)) { Text("Other", color = ink) }
                }
            }
        }
    }
}

/** A metro card's face: the picture, with its name and balance up in the sky. */
@Composable
internal fun MetroFace(design: MetroDesign, name: String, balance: String, modifier: Modifier = Modifier, arrive: Any? = null, near: Float? = null) {
    Box(modifier.fillMaxWidth().aspectRatio(1.586f).clip(RoundedCornerShape(16.dp))) {
        MetroPicture(design, Modifier.fillMaxSize(), moving = true, arrive = arrive, near = near)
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

private enum class HistoryTypeFilter(val label: String) { ALL("All"), SPENDS("Rides"), TOP_UPS("Top-ups") }
private enum class HistoryRangeFilter(val label: String) { ALL("All time"), WEEK("7 days"), MONTH("This month"), LAST_30("30 days") }

private class HistoryLine(
    val day: Long,
    val at: Long,
    val text: String,
    val amount: Long,
    val move: CardMoveEntity?,
) {
    val isTopUp: Boolean get() = move?.kind == CardMoveKind.TOP_UP
    val isAdjustment: Boolean get() = move != null && move.kind != CardMoveKind.TOP_UP
    val isSpend: Boolean get() = move == null
}

internal fun formatHistoryTime(millis: Long): String? =
    if (millis <= 0L) null
    else runCatching {
        Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
            .lowercase(Locale.getDefault())
    }.getOrNull()

private fun formatHistoryDayHeader(epochDay: Long, todayDay: Long): String {
    val date = LocalDate.ofEpochDay(epochDay)
    val todayDate = LocalDate.ofEpochDay(todayDay)
    return when {
        epochDay == todayDay -> "Today"
        epochDay == todayDay - 1 -> "Yesterday"
        date.year == todayDate.year -> date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
        else -> date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
    }
}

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
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val isGift = held.card.kind == CardKind.GIFT
    val isUsedGift = isGift && held.balanceMinor <= 0L
    EditorSheet(held.card.name, onDismiss, secure = true) {
        val design = MetroDesign.of(held.card)
        if (design != null) MetroFace(design, held.card.name, money(held.balanceMinor), arrive = held.balanceMinor)
        else {
            val brandLogo = remember(held.card.name, held.card.words) { brandLogoFor(held.card.name, held.card.words) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (brandLogo != null) BrandLogoImage(brandLogo, 44.dp)
                Column(Modifier.weight(1f)) {
                    Text(money(held.balanceMinor), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
                    val meta = listOfNotNull(
                        if (isUsedGift) "Used" else held.card.kind.label,
                        held.card.expiryEpochDay?.let { if (it < today()) "Expired ${dayText(it)}" else "Use by ${dayText(it)}" },
                    ).joinToString(" · ")
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }
        if (isGift) {
            val details = remember(held.card.tip) { GiftCardDetails.parse(held.card.tip) }
            val hasSecret = details.codeOrNumber.isNotBlank() || details.pin.isNotBlank()
            var revealed by remember(held.card.id) { mutableStateOf(false) }
            var authError by remember(held.card.id) { mutableStateOf("") }

            // Auto-hide after 30s and whenever the app leaves the foreground.
            LaunchedEffect(revealed) {
                if (revealed) {
                    delay(GIFT_REVEAL_MS)
                    revealed = false
                }
            }
            LifecycleResumeEffect(held.card.id) { onPauseOrDispose { revealed = false } }

            fun unlockThen(action: () -> Unit) {
                if (revealed) {
                    action()
                    return
                }
                authError = ""
                val activity = context.findFragmentActivity()
                if (activity == null) {
                    authError = "Couldn't open phone lock here."
                    return
                }
                PhoneLock.ask(
                    activity = activity,
                    title = "Show gift card details",
                    subtitle = "Use your fingerprint or phone lock",
                    onError = { authError = it },
                ) {
                    revealed = true
                    action()
                }
            }

            if (details.codeOrNumber.isNotBlank()) {
                val label = if (details.codeOrNumber.any { it.isLetter() }) "Claim code" else "Card number"
                GiftDetailRow(
                    label = label,
                    value = if (revealed) details.codeOrNumber else maskGiftCode(details.codeOrNumber),
                    masked = !revealed,
                    onToggleMask = {
                        if (revealed) revealed = false else unlockThen {}
                    },
                    onCopy = {
                        unlockThen {
                            copySensitive(context, "Gift card", details.codeOrNumber.replace(" ", ""))
                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
            if (details.pin.isNotBlank()) {
                GiftDetailRow(
                    label = "PIN",
                    value = if (revealed) details.pin else "••••••",
                    masked = !revealed,
                    onToggleMask = {
                        if (revealed) revealed = false else unlockThen {}
                    },
                    onCopy = {
                        unlockThen {
                            copySensitive(context, "Gift card PIN", details.pin)
                            Toast.makeText(context, "PIN copied", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
            if (authError.isNotEmpty()) {
                Text(
                    authError,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalTrackerColors.current.expense,
                )
            }
            if (hasSecret && !revealed) {
                Text(
                    "Use your fingerprint or phone lock to show or copy.",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
            if (details.note.isNotBlank()) {
                Text(
                    details.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        if (held.card.kind.hasNumber) SecretsPanel(held.card)
        if (!isGift && held.card.kind.hasBalance) {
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
            if (isGift) {
                val hasSecret = remember(held.card.tip) {
                    val d = GiftCardDetails.parse(held.card.tip)
                    d.codeOrNumber.isNotBlank() || d.pin.isNotBlank()
                }
                if (!isUsedGift) SmallButton("Mark as used") { onCorrect(0L); onDismiss() }
                SmallButton("Update balance", filled = isUsedGift) { correcting = true }
                SmallButton("Edit card", filled = false) {
                    if (!hasSecret) {
                        onEdit()
                    } else {
                        val activity = context.findFragmentActivity()
                        if (activity != null) {
                            PhoneLock.ask(
                                activity = activity,
                                title = "Edit gift card",
                                subtitle = "Use your fingerprint or phone lock",
                                onError = { msg -> if (msg.isNotEmpty()) Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
                            ) { onEdit() }
                        } else {
                            onEdit()
                        }
                    }
                }
            } else {
                if (held.card.kind.hasBalance) {
                    if (held.card.topUpLink != null) SmallButton("Pay now (Beta)") { paying = true }
                    else SmallButton("Add top-up QR (Beta)") { pickQr() }
                }
                SmallButton("Correct the balance", filled = !held.card.kind.hasBalance) { correcting = true }
                SmallButton("Edit card", filled = false, onClick = onEdit)
            }
        }
        if (!isGift) {
            CardHistorySection(
                card = held.card,
                history = history,
                money = ::money,
                onRemoveMove = onRemoveMove,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardHistorySection(
    card: CardEntity,
    history: List<HistoryLine>,
    money: (Long) -> String,
    onRemoveMove: (CardMoveEntity) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val trackerColors = LocalTrackerColors.current
    val isMetro = card.kind == CardKind.METRO
    val spendWord = if (isMetro) "Rides" else "Spends"
    val spendSingle = if (isMetro) "ride" else "spend"
    val todayDay = remember { today() }
    val monthStartDay = remember(todayDay) { LocalDate.ofEpochDay(todayDay).withDayOfMonth(1).toEpochDay() }

    var typeFilter by remember(card.id) { mutableStateOf(HistoryTypeFilter.ALL) }
    var rangeFilter by remember(card.id) { mutableStateOf(HistoryRangeFilter.ALL) }
    var showAll by remember(card.id) { mutableStateOf(false) }

    val inRange = remember(history, rangeFilter, todayDay, monthStartDay) {
        when (rangeFilter) {
            HistoryRangeFilter.ALL -> history
            HistoryRangeFilter.WEEK -> history.filter { it.day >= todayDay - 6 }
            HistoryRangeFilter.MONTH -> history.filter { it.day >= monthStartDay }
            HistoryRangeFilter.LAST_30 -> history.filter { it.day >= todayDay - 29 }
        }
    }
    val filtered = remember(inRange, typeFilter) {
        when (typeFilter) {
            HistoryTypeFilter.ALL -> inRange
            HistoryTypeFilter.SPENDS -> inRange.filter { it.isSpend }
            HistoryTypeFilter.TOP_UPS -> inRange.filter { it.isTopUp }
        }
    }
    val visible = remember(filtered, showAll) { if (showAll) filtered else filtered.take(60) }
    val grouped = remember(visible) { visible.groupBy { it.day }.toSortedMap(compareByDescending { it }) }

    val spendCount = remember(inRange) { inRange.count { it.isSpend } }
    val totalSpent = remember(inRange) { inRange.filter { it.isSpend }.sumOf { -it.amount } }
    val totalTopUp = remember(inRange) { inRange.filter { it.isTopUp }.sumOf { it.amount } }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        ) {
            Text(
                if (isMetro) "Ride history" else "History",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f),
            )
            if (filtered.isNotEmpty()) {
                Text(
                    "${filtered.size} ${if (filtered.size == 1) "entry" else "entries"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        if (history.isNotEmpty()) {
            // Compact summary card for the selected date range.
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(spendWord, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text(
                            "$spendCount",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("Spent", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text(
                            money(totalSpent),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("Topped up", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text(
                            money(totalTopUp),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = trackerColors.income,
                        )
                    }
                }
            }

            // Type + Date filter rows.
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            ) {
                HistoryTypeFilter.entries.forEach { option ->
                    val label = if (option == HistoryTypeFilter.SPENDS) spendWord else option.label
                    FilterChip(
                        selected = typeFilter == option,
                        onClick = { typeFilter = option },
                        label = { Text(label, maxLines = 1) },
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            ) {
                HistoryRangeFilter.entries.forEach { option ->
                    FilterChip(
                        selected = rangeFilter == option,
                        onClick = { rangeFilter = option },
                        label = { Text(option.label, maxLines = 1) },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                ) {
                    Text(
                        when {
                            history.isEmpty() -> "No $spendSingle history yet."
                            else -> "Nothing matches these filters."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                    if (history.isNotEmpty() && (typeFilter != HistoryTypeFilter.ALL || rangeFilter != HistoryRangeFilter.ALL)) {
                        TextButton(onClick = { typeFilter = HistoryTypeFilter.ALL; rangeFilter = HistoryRangeFilter.ALL }) {
                            Text("Clear filters")
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                grouped.forEach { (day, items) ->
                    val daySpent = items.filter { it.isSpend }.sumOf { -it.amount }
                    val dayTopUp = items.filter { it.isTopUp }.sumOf { it.amount }
                    val daySpendCount = items.count { it.isSpend }
                    val daySummary = buildList {
                        if (daySpendCount > 0) add("$daySpendCount ${if (daySpendCount == 1) spendSingle else "${spendSingle}s"}")
                        if (daySpent > 0L) add("−${money(daySpent)}")
                        if (dayTopUp > 0L && daySpent == 0L) add("+${money(dayTopUp)}")
                    }.joinToString(" · ")

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        ) {
                            Text(
                                formatHistoryDayHeader(day, todayDay),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (daySummary.isNotEmpty()) {
                                Text(
                                    daySummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (dayTopUp > 0L && daySpent == 0L) trackerColors.income else cs.onSurfaceVariant,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surfaceContainerLow,
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                items.forEachIndexed { idx, line ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            color = cs.outlineVariant.copy(alpha = 0.3f),
                                            modifier = Modifier.padding(start = 58.dp, end = 14.dp),
                                        )
                                    }
                                    val iconBg = when {
                                        line.isTopUp -> trackerColors.incomeContainer
                                        line.isAdjustment -> cs.secondaryContainer
                                        else -> cs.surfaceContainerHighest
                                    }
                                    val iconTint = when {
                                        line.isTopUp -> trackerColors.onIncomeContainer
                                        line.isAdjustment -> cs.onSecondaryContainer
                                        else -> cs.onSurfaceVariant
                                    }
                                    val iconVector = when {
                                        line.isTopUp -> Icons.Rounded.Add
                                        line.isAdjustment -> Icons.Rounded.Tune
                                        else -> card.kind.icon
                                    }
                                    val timeLabel = remember(line.at) { formatHistoryTime(line.at) }
                                    val subtitle = listOfNotNull(
                                        when {
                                            line.isTopUp -> "Top-up"
                                            line.isAdjustment -> "Balance correction"
                                            isMetro -> "Ride"
                                            else -> "Spend"
                                        },
                                        timeLabel,
                                    ).joinToString(" · ")

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = if (line.move != null) 4.dp else 14.dp, top = 10.dp, bottom = 10.dp),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.size(34.dp).clip(CircleShape).background(iconBg),
                                        ) {
                                            Icon(iconVector, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                line.text,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                        }
                                        Text(
                                            when {
                                                line.amount > 0L -> "+${money(line.amount)}"
                                                line.amount < 0L -> "−${money(-line.amount)}"
                                                else -> money(0L)
                                            },
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (line.amount > 0L) trackerColors.income else cs.onSurface,
                                        )
                                        val move = line.move
                                        if (move != null) {
                                            IconButton(onClick = { onRemoveMove(move) }, modifier = Modifier.size(32.dp)) {
                                                Icon(
                                                    Icons.Rounded.Close,
                                                    contentDescription = "Remove ${line.text.lowercase()}",
                                                    tint = cs.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!showAll && filtered.size > 60) {
                OutlinedButton(
                    onClick = { showAll = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Show all ${filtered.size} entries")
                }
            }
        }
    }
}

private const val GIFT_REVEAL_MS = 30_000L

private fun maskGiftCode(raw: String): String {
    val compact = raw.replace(" ", "").replace("-", "")
    return if (compact.length > 4) "•••• ${compact.takeLast(4)}" else "••••"
}

private fun copySensitive(context: Context, label: String, value: String) {
    val clip = ClipData.newPlainText(label, value)
    clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
}

@Composable
private fun GiftDetailRow(
    label: String,
    value: String,
    masked: Boolean,
    onToggleMask: (() -> Unit)? = null,
    onCopy: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                Text(
                    value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onToggleMask != null) {
                IconButton(onClick = onToggleMask) {
                    Icon(
                        if (masked) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = if (masked) "Show $label" else "Hide $label",
                        tint = cs.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $label", tint = cs.primary)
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
    onArchive: (() -> Unit)?,
    archiveNote: String = "Archiving hides it from the list and reminders while keeping its history and details intact.",
    startAs: CardKind = CardKind.CREDIT,
    prefill: ParsedGiftCard? = null,
) {
    var kind by remember { mutableStateOf(initial?.kind ?: startAs) }
    var name by remember { mutableStateOf(initial?.name ?: prefill?.name.orEmpty()) }
    var balance by remember { mutableStateOf(if (initial == null) formatDraftAmount(prefill?.amountMinor) else "") }
    var low by remember { mutableStateOf(if (initial == null) "100" else initial.lowMinor?.let(MoneyFormat::formatPlainNumber).orEmpty()) }
    var words by remember { mutableStateOf(initial?.words ?: prefill?.words?.takeIf { it.isNotBlank() }) }
    var categoryId by remember { mutableStateOf(initial?.categoryId) }
    val existingGift = remember(initial) { if (initial?.kind == CardKind.GIFT) GiftCardDetails.parse(initial.tip) else GiftCardDetails() }
    var tip by remember { mutableStateOf(if (initial?.kind == CardKind.GIFT) existingGift.note else initial?.tip ?: prefill?.note.orEmpty()) }
    var giftCode by remember { mutableStateOf(if (initial?.kind == CardKind.GIFT) existingGift.codeOrNumber else prefill?.codeOrNumber.orEmpty()) }
    var giftPin by remember { mutableStateOf(if (initial?.kind == CardKind.GIFT) existingGift.pin else prefill?.pin.orEmpty()) }
    var expiry by remember { mutableStateOf(initial?.expiryEpochDay ?: prefill?.expiryEpochDay) }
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
        canSave = usedName.isNotEmpty() && (initial != null || kind == CardKind.GIFT || secrets.ok) && balanceMinor != null && (kind == CardKind.GIFT || low.isBlank() || parseMinor(low) != null) &&
            (kind != CardKind.CREDIT || ((limit.isBlank() || parseMinor(limit) != null) && (fee.isBlank() || parseMinor(fee) != null) && (waivedAt.isBlank() || parseMinor(waivedAt) != null) && dayOk(billDay) && dayOk(dueDay))),
        onSave = {
            val saved = (initial ?: CardEntity(name = "", kind = kind, currency = currency)).copy(
                    name = usedName,
                    kind = kind,
                    lowMinor = if (kind.hasBalance && kind != CardKind.GIFT) parseMinor(low)?.takeIf { it > 0L } else null,
                    words = usedWords.split(',').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", "),
                    categoryId = categoryId,
                    tip = when {
                        kind == CardKind.GIFT -> GiftCardDetails(giftCode, giftPin, tip).formatForStorage()
                        kind.hasBalance -> ""
                        else -> tip.trim()
                    },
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
        deleteNote = archiveNote,
        onDelete = onArchive,
        deleteLabel = "Archive",
        deleteTitle = if (kind == CardKind.GIFT) "Archive this gift card?" else "Archive this card?",
        deleteIcon = Icons.Rounded.Archive,
        deleteDestructive = false,
        secure = true,
    ) {
        if (initial == null && kind != CardKind.GIFT) {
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
        if (kind == CardKind.GIFT) {
            if (initial == null) Field(balance, { balance = it }, "Value / balance ($symbol)", number = true)
            Field(giftCode, { giftCode = it }, "Card number / claim code", capitals = KeyboardCapitalization.Characters, placeholder = "6000 1234 5678 9012 or AQ12-BC34")
            Field(giftPin, { giftPin = it }, "PIN (optional)", capitals = KeyboardCapitalization.Characters, placeholder = "4 or 6 digit PIN, if it has one")
            Field(tip, { tip = it }, "Note (optional)", placeholder = "Online only, from birthday...", singleLine = false)
        } else if (kind.hasBalance) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CouponRow(coupon: CouponEntity, masked: Boolean, now: Long, onOpen: () -> Unit, onUse: (() -> Unit)?) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val expiry = coupon.expiryEpochDay
    val used = coupon.usedEpochDay
    val left = expiry?.minus(now)
    val cashback = coupon.kind == CouponKind.CASHBACK
    val logo = remember(coupon.store, coupon.title) { brandLogoFor(coupon.store, coupon.title) }
    val subtitle = listOfNotNull(
        coupon.store.ifEmpty { null },
        when {
            used != null -> (if (cashback) "got it " else "used ") + dayText(used)
            left == null -> null
            left < 0L -> (if (cashback) "was due " else "expired ") + dayText(expiry)
            left == 0L -> if (cashback) "due today" else "last day today"
            left == 1L -> if (cashback) "due tomorrow" else "ends tomorrow"
            else -> (if (cashback) "due by " else "until ") + dayText(expiry)
        },
    ).joinToString(", ").replaceFirstChar { it.uppercase() }
    val trailing = coupon.valueMinor?.let { MoneyFormat.format(it, coupon.currency, masked = masked) }
    val urgent = onUse != null && left != null && left <= 3L
    CouponTicket(
        title = coupon.title,
        brand = coupon.store,
        logo = logo,
        icon = coupon.kind.icon,
        value = trailing,
        kindLabel = coupon.kind.label,
        subtitle = subtitle,
        subtitleWarn = urgent,
        faded = onUse == null,
        onClick = onOpen,
    ) {
        if (coupon.notes.isNotBlank()) {
            Text(coupon.notes, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (onUse != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (coupon.code.isNotEmpty()) {
                    SmallButton("Copy ${coupon.code.take(16)}") {
                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Coupon", coupon.code))
                    }
                }
                SmallButton(if (cashback) "Got it" else "Used it", filled = coupon.code.isEmpty(), onClick = onUse)
            }
        }
    }
}

@Composable
private fun CouponEditor(
    initial: CouponEntity?,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (CouponEntity) -> Unit,
    onArchive: (() -> Unit)?,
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
        deleteNote = "Archiving hides it from the list and reminders. Restore or permanently delete it from ⋮ → Archived.",
        onDelete = onArchive,
        deleteLabel = "Archive",
        deleteTitle = "Archive this coupon?",
        deleteIcon = Icons.Rounded.Archive,
        deleteDestructive = false,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchivedCardsSheet(
    archivedCards: List<Cards.WithBalance>,
    archivedCoupons: List<CouponEntity>,
    moves: List<CardMoveEntity>,
    transactions: List<TransactionDetailRow>,
    masked: Boolean,
    onDismiss: () -> Unit,
    onRestoreCard: (CardEntity) -> Unit,
    onDeleteCardForever: (CardEntity) -> Unit,
    onRestoreCoupon: (CouponEntity) -> Unit,
    onDeleteCouponForever: (CouponEntity) -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val trackerColors = LocalTrackerColors.current
    val safe = remember(context) { CardSafe(context) }

    var pendingDeleteCard by remember { mutableStateOf<Cards.WithBalance?>(null) }
    var pendingDeleteCoupon by remember { mutableStateOf<CouponEntity?>(null) }

    pendingDeleteCard?.let { held ->
        val card = held.card
        val linkedExpenses = remember(transactions, card.id) { transactions.count { it.cardId == card.id } }
        val linkedMoves = remember(moves, card.id) { moves.count { it.cardId == card.id } }
        val hasLockedDetails = remember(card.id, card.createdAtMillis) { safe.lastFour(card) != null }
        val impacts = buildList {
            if (linkedExpenses > 0) {
                add(
                    if (card.kind == CardKind.CREDIT) "• $linkedExpenses linked ${if (linkedExpenses == 1) "expense" else "expenses"} will move under another account (its balance won't change)."
                    else "• $linkedExpenses linked ${if (linkedExpenses == 1) "expense" else "expenses"} will be unlinked (kept in your ledger).",
                )
            }
            if (linkedMoves > 0) {
                add("• $linkedMoves ${if (linkedMoves == 1) "top-up or balance change" else "top-ups and balance changes"} will be permanently erased.")
            }
            if (hasLockedDetails) {
                add("• Saved locked card number/details will be wiped from this phone.")
            }
            if (card.kind == CardKind.CREDIT && card.accountId != null) {
                add("• The credit card account and its statement tracking will be removed.")
            }
        }
        AlertDialog(
            onDismissRequest = { pendingDeleteCard = null },
            title = { Text("Delete ${card.name} permanently?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This can't be undone.")
                    if (impacts.isNotEmpty()) {
                        Text(impacts.joinToString("\n"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteCard = null
                    onDeleteCardForever(card)
                }) { Text("Delete permanently", color = trackerColors.expense) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteCard = null }) { Text("Cancel") } },
        )
    }

    pendingDeleteCoupon?.let { coupon ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCoupon = null },
            title = { Text("Delete ${coupon.title} permanently?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteCoupon = null
                    onDeleteCouponForever(coupon)
                }) { Text("Delete permanently", color = trackerColors.expense) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteCoupon = null }) { Text("Cancel") } },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        properties = ModalBottomSheetProperties(securePolicy = SecureFlagPolicy.SecureOn),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .sheetScroll()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
        ) {
            Text("Archived", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(
                "Archived cards and coupons stay hidden from totals, pickers, and reminders with all their data kept safe. You can restore them or permanently delete them here.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )

            if (archivedCards.isEmpty() && archivedCoupons.isEmpty()) {
                EmptyNote(
                    Icons.Rounded.Archive,
                    "Nothing archived",
                    "When you archive a card, gift card, or coupon, it moves here instead of getting deleted.",
                )
            } else {
                if (archivedCards.isNotEmpty()) {
                    GroupTitle("Cards")
                    archivedCards.forEach { held ->
                        val card = held.card
                        val logo = remember(card.name, card.words) { brandLogoFor(card.name, card.words) }
                        val meta = when {
                            card.kind == CardKind.CREDIT -> {
                                val owed = CreditCards.standing(card, held.balanceMinor, transactions, todayLocal()).owedMinor
                                val balText = when {
                                    owed > 0L -> "Outstanding ${MoneyFormat.format(owed, card.currency, masked = masked)}"
                                    owed < 0L -> "Paid extra ${MoneyFormat.format(-owed, card.currency, masked = masked)}"
                                    else -> "Nothing owed"
                                }
                                "${card.kind.label} · $balText"
                            }
                            card.kind.hasBalance -> "${card.kind.label} · ${MoneyFormat.format(held.balanceMinor, card.currency, masked = masked)}"
                            else -> card.kind.label
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            ) {
                                if (logo != null) {
                                    BrandLogoImage(logo, 36.dp)
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(36.dp).clip(CircleShape).background(cs.secondaryContainer),
                                    ) {
                                        Icon(card.kind.icon, contentDescription = null, tint = cs.onSecondaryContainer, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(card.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(meta, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onRestoreCard(card) }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = "Restore ${card.name}", tint = cs.primary)
                                }
                                IconButton(onClick = { pendingDeleteCard = held }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${card.name} permanently", tint = trackerColors.expense)
                                }
                            }
                        }
                    }
                }
                if (archivedCoupons.isNotEmpty()) {
                    GroupTitle("Coupons & cashback")
                    archivedCoupons.forEach { coupon ->
                        val logo = remember(coupon.store, coupon.title) { brandLogoFor(coupon.store, coupon.title) }
                        val meta = listOfNotNull(
                            coupon.kind.label,
                            coupon.store.ifBlank { null },
                            coupon.valueMinor?.let { MoneyFormat.format(it, coupon.currency, masked = masked) },
                        ).joinToString(" · ")
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            ) {
                                if (logo != null) {
                                    BrandLogoImage(logo, 36.dp)
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(36.dp).clip(CircleShape).background(cs.secondaryContainer),
                                    ) {
                                        Icon(coupon.kind.icon, contentDescription = null, tint = cs.onSecondaryContainer, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(coupon.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(meta, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onRestoreCoupon(coupon) }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = "Restore ${coupon.title}", tint = cs.primary)
                                }
                                IconButton(onClick = { pendingDeleteCoupon = coupon }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${coupon.title} permanently", tint = trackerColors.expense)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
