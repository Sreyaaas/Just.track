package com.justtrack.app.ui.investments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.Elderly
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.CurrencyBitcoin
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.data.local.InvestmentEntity
import com.justtrack.app.data.local.InvestmentKind
import com.justtrack.app.data.local.InvestmentMoveEntity
import com.justtrack.app.data.local.IpoStatus
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.sections.AmountDialog
import com.justtrack.app.ui.sections.Choices
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.EmptyNote
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.SectionPage
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.LocalDate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ChevronLeft
import kotlin.math.abs

private val InvestmentKind.icon: ImageVector
    get() = when (this) {
        InvestmentKind.MUTUAL_FUND -> Icons.Rounded.Savings
        InvestmentKind.STOCK -> Icons.Rounded.ShowChart
        InvestmentKind.OTHER -> Icons.AutoMirrored.Rounded.TrendingUp
        InvestmentKind.FIXED_DEPOSIT -> Icons.Rounded.AccountBalance
        InvestmentKind.RECURRING_DEPOSIT -> Icons.Rounded.EventRepeat
        InvestmentKind.PPF -> Icons.Rounded.Shield
        InvestmentKind.EPF -> Icons.Rounded.Work
        InvestmentKind.NPS -> Icons.Rounded.Elderly
        InvestmentKind.GOLD -> Icons.Rounded.Diamond
        InvestmentKind.BONDS -> Icons.Rounded.Description
        InvestmentKind.CRYPTO -> Icons.Rounded.CurrencyBitcoin
    }

/** One colour per kind, for the split bars. */
@Composable
private fun kindShades(): List<Color> = listOf(
    MaterialTheme.colorScheme.primary, LocalTrackerColors.current.transfer, MaterialTheme.colorScheme.tertiary,
    Color(0xFF2E9E57), Color(0xFFE08A00), Color(0xFF8E5BD6), Color(0xFF00897B), Color(0xFFD81B60), Color(0xFFB8860B), Color(0xFF5C6BC0), Color(0xFFF57C00),
)

/** Deposits and the like: what the rate and maturity mean for this kind. */
private val InvestmentKind.isDeposit get() = this == InvestmentKind.FIXED_DEPOSIT || this == InvestmentKind.RECURRING_DEPOSIT

/** More can come out than went in after a gain, and then there's nothing of yours left in it. */
private val InvestmentEntity.putInMinor: Long get() = investedMinor.coerceAtLeast(0L)

private enum class Way { IN, OUT }

@Composable
fun InvestmentsScreen(
    investments: List<InvestmentEntity>,
    moves: List<InvestmentMoveEntity>,
    accounts: List<AccountBalanceRow>,
    currency: String,
    onBack: () -> Unit,
    /** The investment, and the account a new one was paid from. */
    onSave: (InvestmentEntity, Long?) -> Unit,
    /** The investment, how much (below zero to take out), the account and the day. */
    onMove: (InvestmentEntity, Long, Long?, Long) -> Unit,
    onUndoMove: (InvestmentMoveEntity) -> Unit,
    onDelete: (Long) -> Unit,
    /** An IPO's result: how much was allotted (0 for none) and what it's worth. */
    onSettleIpo: (InvestmentEntity, Long, Long?) -> Unit = { _, _, _ -> },
    onReopenIpo: (InvestmentEntity) -> Unit = {},
    /** Money taken out of an app like Kite or Groww into a bank account: the app's name, how much, which account. */
    onWithdraw: (String, Long, Long?) -> Unit = { _, _, _ -> },
) {
    val masked = LocalPrivacyBlur.current
    var openId by remember { mutableStateOf<Long?>(null) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<InvestmentEntity?>(null) }
    var moving by remember { mutableStateOf<Pair<Long, Way>?>(null) }
    var allotting by remember { mutableStateOf<InvestmentEntity?>(null) }
    var showPastIpos by remember { mutableStateOf(false) }
    var withdrawing by remember { mutableStateOf(false) }
    // A credit card is money you owe, so it can't be where an investment comes from.
    val banks = accounts.filter { it.cardId == null }

    val mine = investments.filter { it.currency == currency }
    val ids = mine.map { it.id }.toSet()
    // Ones from before the app asked about accounts have no moves, so their own date says when.
    val moved = moves.map { it.investmentId }.toSet()
    val byId = mine.associateBy { it.id }
    // An IPO is only invested once it's allotted, and then only what was allotted.
    val ipoIds = mine.filter { it.ipoStatus != null }.map { it.id }.toSet()
    val putIns = moves.filter { it.investmentId in ids && it.investmentId !in ipoIds && it.amountMinor > 0L }.map { PutIn(it.dateEpochDay, byId.getValue(it.investmentId), it.amountMinor) } +
        mine.filter { it.id !in moved && it.id !in ipoIds && it.putInMinor > 0L }.map { PutIn(it.dateEpochDay, it, it.putInMinor) } +
        mine.filter { it.ipoStatus == IpoStatus.ALLOTTED && it.putInMinor > 0L }.map { PutIn(it.dateEpochDay, it, it.putInMinor) }
    val waiting = mine.filter { it.ipoStatus == IpoStatus.APPLIED }.sortedBy { it.ipoListingEpochDay ?: Long.MAX_VALUE }
    val pastIpos = mine.filter { it.ipoStatus == IpoStatus.ALLOTTED || it.ipoStatus == IpoStatus.NOT_ALLOTTED }.sortedByDescending { it.ipoListingEpochDay ?: it.dateEpochDay }
    fun accountOf(item: InvestmentEntity) = moves.filter { it.investmentId == item.id && it.amountMinor > 0L }.minByOrNull { it.id }
        ?.let { m -> accounts.firstOrNull { it.accountId == m.accountId }?.name }

    SectionPage("Investments", onBack, "Add", { adding = true }) {
        if (investments.isEmpty()) {
            item { EmptyNote(Icons.Rounded.Savings, "Nothing invested yet", "Add a fund or a stock and pick the account you paid from. It leaves that account but isn't counted as spending.") }
        } else {
            if (waiting.isNotEmpty()) {
                item { IpoBlockedBanner(waiting, masked) }
                waiting.forEach { ipo ->
                    item(key = "ipo-${ipo.id}") {
                        IpoCard(ipo, accountOf(ipo), masked, onOpen = { openId = ipo.id }, onGotIt = { allotting = ipo }, onNotAllotted = { onSettleIpo(ipo, 0L, null) })
                    }
                }
            }
            item {
                QuickWithdraw(banks, currency, onWithdraw = onWithdraw, onPickOne = { withdrawing = true })
            }
            item { MonthView(putIns, currency, masked, onOpen = { openId = it }) }
            val outs = moves.filter { it.investmentId in ids && it.investmentId !in ipoIds && it.amountMinor < 0L }
            if (outs.isNotEmpty()) item { Withdrawals(outs, byId, accounts, currency, masked, onOpen = { openId = it }) }
            if (pastIpos.isNotEmpty()) {
                item {
                    TextButton(onClick = { showPastIpos = !showPastIpos }) { Text(if (showPastIpos) "Hide past IPOs" else "Past IPOs · ${pastIpos.size}") }
                }
                if (showPastIpos) pastIpos.forEach { ipo ->
                    item(key = "past-${ipo.id}") { PastIpoRow(ipo, masked, onOpen = { openId = ipo.id }) }
                }
            }
        }
    }

    if (adding) Editor(
        null, banks, currency, { adding = false }, { item, from -> onSave(item, from); adding = false }, null,
        lastPlatform = { kind -> investments.filter { it.kind == kind && it.platform != null && it.investedMinor > 0L }.maxByOrNull { it.id }?.platform },
    )
    editing?.let { item ->
        Editor(item, banks, item.currency, { editing = null }, { changed, _ -> onSave(changed, null); editing = null }, { onDelete(item.id); editing = null; openId = null })
    }
    if (editing == null) {
        investments.firstOrNull { it.id == openId }?.let { item ->
            Details(
                item, moves.filter { it.investmentId == item.id }, accounts,
                onDismiss = { openId = null },
                onEdit = { editing = item },
                onMove = { moving = item.id to it },
                onUndoMove = onUndoMove,
                onReopenIpo = { onReopenIpo(item) },
            )
        }
    }
    if (withdrawing) {
        val options = mine.filter { it.ipoStatus != IpoStatus.APPLIED && it.ipoStatus != IpoStatus.NOT_ALLOTTED && it.currentValueMinor > 0L }.sortedByDescending { it.currentValueMinor }
        AlertDialog(
            onDismissRequest = { withdrawing = false },
            title = { Text("Withdraw from which?") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.height(360.dp)) {
                    items(options, key = { it.id }) { item ->
                        Surface(
                            onClick = { withdrawing = false; moving = item.id to Way.OUT },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                InvestmentIcon(item, MaterialTheme.colorScheme.primary, 20.dp)
                                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                    Text(item.name.ifBlank { item.kind.label }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.kind.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(MoneyFormat.format(item.currentValueMinor, item.currency, masked = masked), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { withdrawing = false }) { Text("Cancel") } },
        )
    }
    allotting?.let { ipo ->
        AllotDialog(ipo, onDismiss = { allotting = null }) { allotted, worth ->
            onSettleIpo(ipo, allotted, worth)
            allotting = null
        }
    }
    moving?.let { (id, way) ->
        investments.firstOrNull { it.id == id }?.let { item ->
            MoveDialog(item, way, banks, { moving = null }) { amount, account, day -> onMove(item, if (way == Way.IN) amount else -amount, account, day); moving = null }
        }
    }
}

@Composable
private fun Total(items: List<InvestmentEntity>, thisMonth: Long, currency: String, masked: Boolean) {
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    val worth = items.sumOf { it.putInMinor }
    val shades = kindShades()
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text("Put in so far", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(money(worth), style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1)
            val kinds = InvestmentKind.entries.map { kind -> kind to items.filter { it.kind == kind }.sumOf { it.putInMinor } }.filter { it.second > 0L }
            if (kinds.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 16.dp).fillMaxWidth().height(10.dp).clip(CircleShape)) {
                    kinds.forEach { (kind, value) -> Box(Modifier.weight(value.toFloat()).height(10.dp).background(shades[kind.ordinal])) }
                }
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    kinds.forEach { (kind, value) -> Share(kind.label, money(value), shades[kind.ordinal]) }
                }
            }
            if (thisMonth > 0L) Text("${money(thisMonth)} put in this month · ${items.size} investments", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

private class PutIn(val epochDay: Long, val item: InvestmentEntity, val amountMinor: Long) {
    val month: LocalDate get() = LocalDate.ofEpochDay(epochDay).withDayOfMonth(1)
}

/** Only the month picked with the arrows: how much went in, split by kind, and into what. */
@Composable
private fun MonthView(putIns: List<PutIn>, currency: String, masked: Boolean, onOpen: (Long) -> Unit) {
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    val now = LocalDate.now().withDayOfMonth(1)
    val first = remember(putIns) { putIns.minOfOrNull { it.month } ?: now }
    var month by remember { mutableStateOf(now) }
    val fmt = remember { java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy") }
    val rows = putIns.filter { it.month == month }
    val total = rows.sumOf { it.amountMinor }
    val before = putIns.filter { it.month == month.minusMonths(1) }.sumOf { it.amountMinor }
    val shades = kindShades()
    val kinds = InvestmentKind.entries.map { kind -> kind to rows.filter { it.item.kind == kind }.sumOf { it.amountMinor } }.filter { it.second > 0L }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { month = month.minusMonths(1) }, enabled = month > first) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month") }
                Text(month.format(fmt), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                IconButton(onClick = { month = month.plusMonths(1) }, enabled = month < now) { Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month") }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                Text("Put in", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(money(total), style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                Text(
                    when {
                        total == 0L -> "Nothing put in this month"
                        before == 0L -> "Nothing the month before"
                        total == before -> "Same as last month"
                        total >= before -> "${money(total - before)} more than last month"
                        else -> "${money(before - total)} less than last month"
                    },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (kinds.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 16.dp).fillMaxWidth().height(10.dp).clip(CircleShape)) {
                        kinds.forEach { (kind, value) -> Box(Modifier.weight(value.toFloat()).height(10.dp).background(shades[kind.ordinal])) }
                    }
                    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        kinds.forEach { (kind, value) -> Share(kind.label, money(value), shades[kind.ordinal]) }
                    }
                }
            }
        }
    }
    if (rows.isNotEmpty()) Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.groupBy { it.item.id }.values.sortedByDescending { list -> list.sumOf { it.amountMinor } }.forEach { list ->
            val item = list.first().item
            Surface(onClick = { onOpen(item.id) }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    InvestmentIcon(item, shades[item.kind.ordinal])
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(item.name.ifBlank { item.kind.label }, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(item.kind.label, item.platform?.let { "on $it" }).joinToString(" ") + (if (item.sipAmountMinor != null) " · SIP" else "") + if (list.size > 1) " · ${list.size} times" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(money(list.sumOf { it.amountMinor }), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

/** Where investments live; withdrawals come out of one of these. */
internal enum class Platform(val label: String, val tile: Color, val letter: String?, val pkg: String? = null, val logoRes: Int? = null) {
    KITE("Kite", Color(0xFFF6461A), null, "com.zerodha.kite3"),
    COIN("Coin", Color(0xFF387ED1), null, "com.zerodha.coin"),
    GROWW("Groww", Color(0xFF00D09C), "G", "com.nextbillion.groww", com.justtrack.app.R.drawable.logo_groww),
    UPSTOX("Upstox", Color(0xFF5A298B), "U", "in.upstox.app", com.justtrack.app.R.drawable.logo_upstox),
    ANGEL("Angel One", Color(0xFF1E4CC6), "A", "com.msf.angelmobile", com.justtrack.app.R.drawable.logo_angelone),
    OTHER("Other", Color(0xFF6B7280), "•"),
    ;

    companion object {
        fun of(name: String) = entries.firstOrNull { it != OTHER && name.trim().equals(it.label, ignoreCase = true) }
    }
}

/** Real installed app icon when present; otherwise the brand's bundled logo or fallback mark. */
@Composable
internal fun PlatformBadge(platform: Platform, size: androidx.compose.ui.unit.Dp = 28.dp) {
    if (com.justtrack.app.ui.components.InstalledAppIcon(platform.pkg, size)) return
    val logo = platform.logoRes
    if (logo != null) {
        Box(
            modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(Color.White),
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(logo),
                contentDescription = platform.label,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        return
    }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(platform.tile)) {
        if (platform.letter == null) {
            Icon(androidx.compose.ui.res.painterResource(com.justtrack.app.R.drawable.logo_zerodha), contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.55f))
        } else {
            Text(platform.letter, color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black))
        }
    }
}

/** The apps as chips with their logos. Tapping the picked one again un-picks it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlatformChips(picked: Platform?, onPick: (Platform?) -> Unit, allowed: List<Platform> = Platform.entries) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        allowed.forEach { p ->
            val on = p == picked
            Surface(
                onClick = { onPick(if (on) null else p) },
                shape = CircleShape,
                color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                border = if (on) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)) {
                    PlatformBadge(p, 22.dp)
                    Text(p.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

/** Kite is for shares and Coin for mutual funds, so each only shows where it fits. */
private fun platformsFor(type: AddType): List<Platform> = when (type) {
    AddType.MUTUAL_FUND -> Platform.entries - Platform.KITE
    AddType.STOCK, AddType.IPO -> Platform.entries - Platform.COIN
    AddType.OTHER, AddType.GOLD, AddType.BONDS -> Platform.entries
    AddType.FD, AddType.RD, AddType.PPF, AddType.EPF, AddType.NPS, AddType.CRYPTO -> emptyList()
}

/** The app's logo when it's in one, else the kind's icon. */
@Composable
private fun InvestmentIcon(item: InvestmentEntity, tint: Color, size: androidx.compose.ui.unit.Dp = 24.dp) {
    val p = Platform.of(item.platform ?: "")
    if (p != null) PlatformBadge(p, size + 4.dp) else Icon(item.kind.icon, contentDescription = null, tint = tint, modifier = Modifier.size(size))
}

/**
 * One line to note money taken out: pick the app, type how much, pick the account, done. It isn't tied to a
 * month or a fund, since a withdrawal rarely is.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickWithdraw(banks: List<AccountBalanceRow>, currency: String, onWithdraw: (String, Long, Long?) -> Unit, onPickOne: () -> Unit) {
    val mine = banks.filter { it.currency.equals(currency, ignoreCase = true) }
    var open by remember { mutableStateOf(false) }
    var platform by remember { mutableStateOf(Platform.KITE) }
    var text by remember { mutableStateOf("") }
    var account by remember(mine) { mutableStateOf(mine.firstOrNull()) }
    var accountMenu by remember { mutableStateOf(false) }
    val amount = parseMinor(text)?.takeIf { it > 0L }
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.animateContentSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text("Withdrew to bank", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f).padding(start = 10.dp))
                if (!open) Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) { listOf(Platform.KITE, Platform.COIN, Platform.GROWW).forEach { PlatformBadge(it, 22.dp) } }
                Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = if (open) "Close" else "Open", modifier = Modifier.padding(start = 8.dp))
            }
            if (open) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PlatformChips(platform, { platform = it ?: platform })
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = text,
                        onValueChange = { v -> text = v.filter { it.isDigit() || it == '.' || it == ',' } },
                        placeholder = { Text("Amount") },
                        prefix = { Text(MoneyFormat.symbolFor(currency).trim() + " ") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Box {
                        Surface(onClick = { accountMenu = true }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 16.dp)) {
                                Text("to " + (account?.name ?: "elsewhere"), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 96.dp))
                                Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                        androidx.compose.material3.DropdownMenu(expanded = accountMenu, onDismissRequest = { accountMenu = false }) {
                            mine.forEach { a -> androidx.compose.material3.DropdownMenuItem(text = { Text(a.name) }, onClick = { account = a; accountMenu = false }) }
                        }
                    }
                    androidx.compose.material3.FilledIconButton(
                        enabled = amount != null,
                        onClick = { onWithdraw(platform.label, amount!!, account?.accountId); text = ""; open = false },
                    ) { Icon(Icons.Rounded.Check, contentDescription = "Save withdrawal") }
                }
                Text(
                    "Lands in the account, not counted as income.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onPickOne, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("Took it out of one fund? Pick it") }
            }
        }
    }
}

/** Every withdrawal so far, newest first: not tied to a month of putting in. */
@Composable
private fun Withdrawals(outs: List<InvestmentMoveEntity>, byId: Map<Long, InvestmentEntity>, accounts: List<AccountBalanceRow>, currency: String, masked: Boolean, onOpen: (Long) -> Unit) {
    var all by remember { mutableStateOf(false) }
    val sorted = outs.sortedWith(compareByDescending<InvestmentMoveEntity> { it.dateEpochDay }.thenByDescending { it.id })
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Withdrawn · ${MoneyFormat.format(-outs.sumOf { it.amountMinor }, currency, masked = masked)} in all", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
        (if (all) sorted else sorted.take(3)).forEach { move ->
            val item = byId[move.investmentId] ?: return@forEach
            val to = accounts.firstOrNull { it.accountId == move.accountId }?.name
            Surface(onClick = { onOpen(item.id) }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Platform.of(item.platform ?: item.name)?.let { PlatformBadge(it, 28.dp); Spacer(Modifier.size(10.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(item.name.ifBlank { item.kind.label }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(dayText(move.dateEpochDay), to?.let { "to $it" }).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(MoneyFormat.format(-move.amountMinor, currency, masked = masked), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = LocalTrackerColors.current.income)
                }
            }
        }
        if (sorted.size > 3) TextButton(onClick = { all = !all }) { Text(if (all) "Show fewer" else "Show all ${sorted.size}") }
    }
}

@Composable
private fun Share(label: String, amount: String, shade: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(shade))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(start = 8.dp))
        Text(amount, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
    }
}

private fun percent(change: Long, of: Long) = "%.1f%%".format(abs(change) * 100.0 / of)

/** "₹3,200 up (6.4%) on ₹50,000 put in". */
@Composable
private fun Gain(worth: Long, putIn: Long, currency: String, masked: Boolean) {
    val colors = LocalTrackerColors.current
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    val up = worth - putIn
    val share = if (putIn > 0L) " (${percent(up, putIn)})" else ""
    Text(
        when {
            up > 0L -> "${money(up)} up$share on ${money(putIn)} put in"
            up < 0L -> "${money(-up)} down$share on ${money(putIn)} put in"
            else -> "${money(putIn)} put in"
        },
        style = MaterialTheme.typography.bodyMedium,
        color = when { up > 0L -> colors.income; up < 0L -> colors.expense; else -> MaterialTheme.colorScheme.onSurfaceVariant },
    )
}

@Composable
private fun InvestmentCard(item: InvestmentEntity, onOpen: () -> Unit, onAddMoney: () -> Unit) {
    val masked = LocalPrivacyBlur.current
    val colors = LocalTrackerColors.current
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(item.kind.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(item.name.ifBlank { item.kind.label }, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.kind.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(MoneyFormat.format(item.putInMinor, item.currency, masked = masked), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
            Box(Modifier.padding(start = 20.dp)) { SmallButton("Add money", filled = false, onClick = onAddMoney) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Details(
    item: InvestmentEntity,
    moves: List<InvestmentMoveEntity>,
    accounts: List<AccountBalanceRow>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onMove: (Way) -> Unit,
    onUndoMove: (InvestmentMoveEntity) -> Unit,
    onReopenIpo: () -> Unit = {},
) {
    val masked = LocalPrivacyBlur.current
    fun money(minor: Long) = MoneyFormat.format(minor, item.currency, masked = masked)
    fun nameOf(move: InvestmentMoveEntity) = accounts.firstOrNull { it.accountId == move.accountId }?.name
    var removing by remember { mutableStateOf<InvestmentMoveEntity?>(null) }
    removing?.let { move ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove this entry?") },
            text = { Text(nameOf(move)?.let { "$it and the investment go back to what they were before it." } ?: "The investment goes back to what it was before it.") },
            confirmButton = { TextButton(onClick = { onUndoMove(move); removing = null }) { Text("Remove", color = LocalTrackerColors.current.expense) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
    EditorSheet(item.name.ifBlank { item.kind.label }, onDismiss) {
        Column {
            Text(money(item.putInMinor), style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold))
            Text(
                when (item.ipoStatus) {
                    IpoStatus.APPLIED -> "Blocked for the IPO" + (item.ipoListingEpochDay?.let { " · result by ${dayText(it)}" } ?: "")
                    IpoStatus.ALLOTTED -> "Allotted in the IPO" + (item.ipoAppliedMinor?.takeIf { it > item.investedMinor }?.let { " · ${money(it - item.investedMinor)} came back" } ?: "")
                    IpoStatus.NOT_ALLOTTED -> "Not allotted · ${money(item.ipoAppliedMinor ?: 0L)} came back"
                    null -> "Put in so far"
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (item.ipoStatus == IpoStatus.ALLOTTED && item.currentValueMinor != item.investedMinor) Gain(item.currentValueMinor, item.putInMinor, item.currency, masked)
            Platform.of(item.platform ?: "")?.let { p ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    PlatformBadge(p, 20.dp)
                    Text("On ${p.label}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
                }
            }
            item.sipAmountMinor?.let { Text((if (item.kind == InvestmentKind.RECURRING_DEPOSIT) "Instalment" else "SIP") + " · ${money(it)} on the ${ordinal(item.sipDay ?: 1)} of every month", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp)) }
            if (item.ratePercent != null || item.maturityEpochDay != null) {
                val atEnd = item.ratePercent?.let { r -> item.maturityEpochDay?.let { m -> maturityAmount(item.kind, item.investedMinor, item.sipAmountMinor, r, item.dateEpochDay, m) } }
                Text(
                    listOfNotNull(
                        item.ratePercent?.let { "${trimRate(it)}% a year" },
                        item.maturityEpochDay?.let { (if (item.kind.isDeposit) "matures " else "lock-in till ") + dayText(it) },
                        atEnd?.let { "${money(it)} then" },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp),
                )
                if (item.kind.isDeposit && item.currentValueMinor > item.putInMinor) Text("Worth ${money(item.currentValueMinor)} today, with ${money(item.currentValueMinor - item.putInMinor)} interest so far", style = MaterialTheme.typography.bodySmall, color = LocalTrackerColors.current.income)
            }
            if (item.notes.isNotBlank()) Text(item.notes, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (item.ipoStatus == null || item.ipoStatus == IpoStatus.ALLOTTED) {
                SmallButton("Add money") { onMove(Way.IN) }
                SmallButton("Take out") { onMove(Way.OUT) }
            }
            if (item.ipoStatus == IpoStatus.ALLOTTED || item.ipoStatus == IpoStatus.NOT_ALLOTTED) SmallButton("Change result", filled = false, onClick = onReopenIpo)
            SmallButton("Edit", filled = false, onClick = onEdit)
        }
        Column {
            moves.forEach { move ->
                val account = nameOf(move)
                HistoryRow(
                    title = when {
                        move.amountMinor > 0L -> account?.let { "From $it" } ?: "Put in"
                        else -> account?.let { "To $it" } ?: "Taken out"
                    },
                    day = dayText(move.dateEpochDay),
                    amount = (if (move.amountMinor > 0L) "" else "−") + money(abs(move.amountMinor)),
                    onRemove = { removing = move },
                )
            }
            val before = item.investedMinor - moves.sumOf { it.amountMinor }
            if (before > 0L) HistoryRow("Put in", dayText(item.dateEpochDay), money(before), null)
        }
    }
}

@Composable
private fun HistoryRow(title: String, day: String, amount: String, onRemove: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = if (onRemove == null) 8.dp else 0.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(amount, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
        if (onRemove != null) IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, contentDescription = "Remove $amount, $day", modifier = Modifier.size(18.dp)) }
    }
}

/** An account, or that no account here was used. Nothing is picked to begin with, so the money can't come out of the wrong one. */
private data class Source(val accountId: Long?, val label: String)

@Composable
private fun SourcePicker(title: String, none: String, banks: List<AccountBalanceRow>, currency: String, picked: Source?, onPick: (Source) -> Unit) {
    val masked = LocalPrivacyBlur.current
    val options = banks.filter { it.currency.equals(currency, ignoreCase = true) }.map { Source(it.accountId, it.name) } + Source(null, none)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FieldLabel(title)
        Choices(options, picked, { it.label }, onPick = onPick)
        banks.firstOrNull { picked?.accountId != null && it.accountId == picked.accountId }?.let {
            Text("${MoneyFormat.format(it.currentBalanceMinor, it.currency, masked = masked)} in ${it.name} now", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MoveDialog(item: InvestmentEntity, way: Way, banks: List<AccountBalanceRow>, onDismiss: () -> Unit, onDone: (Long, Long?, Long) -> Unit) {
    var text by remember { mutableStateOf("") }
    var source by remember { mutableStateOf<Source?>(null) }
    var day by remember { mutableStateOf(today()) }
    val amount = parseMinor(text)?.takeIf { it > 0L }
    val tooMuch = way == Way.OUT && amount != null && amount > item.currentValueMinor
    val name = item.name.ifBlank { item.kind.label }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (way == Way.IN) "Add to $name" else "Take out of $name") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Field(text, { text = it }, "Amount (${MoneyFormat.symbolFor(item.currency).trim()})", number = true, hint = if (tooMuch) "That's more than it's worth" else null)
                SourcePicker(if (way == Way.IN) "From which account?" else "To which account?", if (way == Way.IN) "Already paid" else "Somewhere else", banks, item.currency, source) { source = it }
                DayField("When", day.takeIf { it != today() }, none = "Today") { day = it ?: today() }
            }
        },
        confirmButton = {
            Button(enabled = amount != null && !tooMuch && source != null, onClick = { onDone(amount!!, source!!.accountId, day) }) { Text(if (way == Way.IN) "Add" else "Take out") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** What's being added: a kind of investment, or an IPO application. */
private enum class AddType(val label: String, val about: String, val icon: ImageVector) {
    MUTUAL_FUND("Mutual fund", "SIP, index, ELSS", Icons.Rounded.Savings),
    STOCK("Stock", "Shares you bought", Icons.Rounded.ShowChart),
    IPO("IPO", "Applied, money blocked", Icons.Rounded.RocketLaunch),
    FD("Fixed deposit", "Bank FD, interest added", Icons.Rounded.AccountBalance),
    RD("Recurring deposit", "Same amount every month", Icons.Rounded.EventRepeat),
    PPF("PPF", "15 years, tax free", Icons.Rounded.Shield),
    EPF("EPF / VPF", "From your salary", Icons.Rounded.Work),
    NPS("NPS", "Pension", Icons.Rounded.Elderly),
    GOLD("Gold", "SGB, digital, coins", Icons.Rounded.Diamond),
    BONDS("Bonds", "Government or company", Icons.Rounded.Description),
    CRYPTO("Crypto", "Bitcoin and the rest", Icons.Rounded.CurrencyBitcoin),
    OTHER("Other", "Anything else", Icons.AutoMirrored.Rounded.TrendingUp),
    ;

    val kind: InvestmentKind get() = when (this) {
        MUTUAL_FUND -> InvestmentKind.MUTUAL_FUND
        STOCK, IPO -> InvestmentKind.STOCK
        FD -> InvestmentKind.FIXED_DEPOSIT
        RD -> InvestmentKind.RECURRING_DEPOSIT
        PPF -> InvestmentKind.PPF
        EPF -> InvestmentKind.EPF
        NPS -> InvestmentKind.NPS
        GOLD -> InvestmentKind.GOLD
        BONDS -> InvestmentKind.BONDS
        CRYPTO -> InvestmentKind.CRYPTO
        OTHER -> InvestmentKind.OTHER
    }

    /** The rate people usually get, filled in to start with. */
    val usualRate: String get() = when (this) { FD -> "7"; RD -> "6.8"; PPF -> "7.1"; EPF -> "8.25"; else -> "" }
}

/** A big tile for each type: icon, name and a line on what it's for. */
@Composable
private fun TypeTile(type: AddType, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, if (selected) primary else MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(38.dp).clip(CircleShape).background(if (selected) primary else MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Icon(type.icon, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.padding(start = 10.dp)) {
                Text(type.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                Text(type.about, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The amount, big, with the currency in front. */
@Composable
private fun BigAmount(text: String, onChange: (String) -> Unit, label: String, symbol: String) {
    androidx.compose.material3.OutlinedTextField(
        value = text,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }) },
        label = { Text(label) },
        prefix = { Text("$symbol ", style = MaterialTheme.typography.headlineSmall) },
        textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Editor(
    initial: InvestmentEntity?,
    banks: List<AccountBalanceRow>,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (InvestmentEntity, Long?) -> Unit,
    onDelete: (() -> Unit)?,
    /** The app the last one of each type went into, to start with the same. */
    lastPlatform: (InvestmentKind) -> String? = { null },
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var platform by remember { mutableStateOf(Platform.of((if (initial != null) initial.platform else lastPlatform(InvestmentKind.MUTUAL_FUND)) ?: "")) }
    var type by remember {
        mutableStateOf(
            when {
                initial?.ipoStatus != null -> AddType.IPO
                initial?.kind == InvestmentKind.STOCK -> AddType.STOCK
                initial != null -> AddType.entries.firstOrNull { it != AddType.IPO && it.kind == initial.kind } ?: AddType.OTHER
                else -> AddType.MUTUAL_FUND
            },
        )
    }
    var text by remember { mutableStateOf("") }
    var worth by remember { mutableStateOf(initial?.takeIf { it.ipoStatus != IpoStatus.APPLIED }?.currentValueMinor?.let { if (it % 100 == 0L) "${it / 100}" else "${it / 100.0}" }.orEmpty()) }
    var source by remember { mutableStateOf<Source?>(null) }
    var day by remember { mutableStateOf(today()) }
    var listing by remember { mutableStateOf(initial?.ipoListingEpochDay ?: (today() + 6)) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var sip by remember { mutableStateOf(initial?.sipAmountMinor != null) }
    var sipText by remember { mutableStateOf(initial?.sipAmountMinor?.let { if (it % 100 == 0L) "${it / 100}" else "${it / 100.0}" }.orEmpty()) }
    var sipSource by remember { mutableStateOf<Source?>(initial?.sipAmountMinor?.let { Source(initial.sipAccountId, "") }) }
    val amount = parseMinor(text)?.takeIf { it > 0L }
    val symbol = MoneyFormat.symbolFor(currency).trim()
    val ipo = type == AddType.IPO
    val sipOn = sip && !ipo
    val sipAmount = if (initial == null) amount else parseMinor(sipText)?.takeIf { it > 0L }
    val sipDayOfMonth = java.time.LocalDate.ofEpochDay(if (initial == null) day else initial.sipLastEpochDay ?: today()).dayOfMonth.coerceAtMost(28)
    val types = AddType.entries
    var rateText by remember { mutableStateOf(initial?.ratePercent?.let { if (it % 1.0 == 0.0) "${it.toInt()}" else "$it" }.orEmpty()) }
    var maturity by remember { mutableStateOf(initial?.maturityEpochDay) }
    val rate = rateText.replace(",", ".").toDoubleOrNull()?.takeIf { it in 0.0..40.0 }
    val deposit = type.kind.isDeposit
    val rd = type == AddType.RD
    val startDay = initial?.dateEpochDay ?: day
    // A recurring deposit is a monthly instalment, so it works like a SIP that ends on maturity.
    val sipNow = sipOn || (rd && initial == null)
    EditorSheet(
        when {
            initial != null -> "Edit"
            ipo -> "Apply for an IPO"
            else -> "Add an investment"
        },
        onDismiss,
        canSave = if (initial != null) !sipOn || (sipAmount != null && sipSource != null)
        else amount != null && source != null && (worth.isBlank() || parseMinor(worth) != null) && (!ipo || name.isNotBlank()),
        onSave = {
            val named = name.trim().ifEmpty { type.label }
            if (initial != null) {
                onSave(
                    initial.copy(
                        name = named,
                        kind = if (initial.ipoStatus != null) initial.kind else type.kind,
                        platform = platform?.label,
                        notes = notes.trim(),
                        currentValueMinor = parseMinor(worth)?.takeIf { initial.ipoStatus != IpoStatus.APPLIED } ?: initial.currentValueMinor,
                        ipoListingEpochDay = if (initial.ipoStatus != null) listing else initial.ipoListingEpochDay,
                        sipAmountMinor = if (sipOn) sipAmount else null,
                        sipDay = if (sipOn) initial.sipDay ?: sipDayOfMonth else null,
                        sipAccountId = if (sipOn) sipSource?.accountId else null,
                        // Starting one now: the next instalment is next month's, not the ones already gone by.
                        sipLastEpochDay = if (sipOn) initial.sipLastEpochDay ?: today() else null,
                        ratePercent = rate ?: initial.ratePercent.takeIf { rateText.isNotBlank() },
                        maturityEpochDay = maturity,
                    ),
                    null,
                )
            } else {
                onSave(
                    InvestmentEntity(
                        name = named, kind = type.kind, investedMinor = amount!!, platform = platform?.label,
                        currentValueMinor = if (ipo) amount else parseMinor(worth) ?: amount,
                        currency = currency, dateEpochDay = day, notes = notes.trim(),
                        ipoStatus = if (ipo) IpoStatus.APPLIED else null,
                        ipoListingEpochDay = if (ipo) listing else null,
                        ipoAppliedMinor = if (ipo) amount else null,
                        sipAmountMinor = if (sipNow) amount else null,
                        sipDay = if (sipNow) sipDayOfMonth else null,
                        sipAccountId = if (sipNow) source?.accountId else null,
                        sipLastEpochDay = if (sipNow) day else null,
                        ratePercent = rate,
                        maturityEpochDay = maturity,
                    ),
                    source?.accountId,
                )
            }
        },
        deleteNote = "Money it took from your accounts goes back to them, as if you never added it.",
        onDelete = onDelete,
    ) {
        if (initial == null) {
            // Two to a row, so each has room for its name and what it's for.
            fun pick(t: AddType) {
                type = t
                if (rateText.isBlank() || AddType.entries.any { it.usualRate == rateText }) rateText = t.usualRate
                if (t == AddType.PPF && maturity == null) maturity = com.justtrack.app.domain.Deposits.plusMonths(day, 15 * 12)
                val fits = platformsFor(t)
                platform = Platform.of(lastPlatform(t.kind) ?: "")?.takeIf { it in fits }
                    ?: platform?.takeIf { it in fits && it != Platform.OTHER }
                    ?: when (platform) { Platform.KITE -> Platform.COIN; Platform.COIN -> Platform.KITE; else -> null }?.takeIf { it in fits }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                types.take(4).chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { t ->
                            TypeTile(t, t == type, Modifier.weight(1f)) { pick(t) }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                // The rest, smaller: deposits, retirement, gold and the like.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    types.drop(4).forEach { t ->
                        androidx.compose.material3.FilterChip(
                            selected = t == type, onClick = { pick(t) },
                            label = { Text(t.label) },
                            leadingIcon = { Icon(t.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
            }
        }
        if (platformsFor(type).isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FieldLabel(if (ipo) "Applied through" else "Bought on")
            PlatformChips(platform, { platform = it }, platformsFor(type))
        }
        Field(
            name, { name = it }, if (ipo) "Company" else "Name",
            placeholder = when (type) {
                AddType.MUTUAL_FUND -> "Nifty 50 index"
                AddType.STOCK -> "Tata Motors"
                AddType.IPO -> "Which company's IPO"
                AddType.FD -> "SBI FD"
                AddType.RD -> "Post office RD"
                AddType.PPF -> "PPF account"
                AddType.EPF -> "EPF"
                AddType.NPS -> "NPS Tier 1"
                AddType.GOLD -> "SGB 2024 Series III"
                AddType.BONDS -> "RBI Floating Rate Bond"
                AddType.CRYPTO -> "Bitcoin"
                AddType.OTHER -> "What it is"
            },
        )
        if (initial == null) {
            BigAmount(text, { text = it }, when { ipo -> "Amount applied for (blocked)"; rd -> "Every month"; type == AddType.FD -> "Amount deposited"; else -> "Amount put in" }, symbol)
            SourcePicker(if (ipo) "Blocked in which account?" else "From which account?", "Already paid", banks, currency, source) { source = it }
            Text(
                if (ipo) "It's held in that account until the result: what isn't allotted comes back by itself."
                else "It comes off that account and isn't counted as an expense.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DayField(if (ipo) "Applied on" else "When", day.takeIf { it != today() }, none = "Today") { day = it ?: today() }
            if (!ipo && !deposit) SipSwitch(sip, { sip = it }, if (sip && amount != null) "${MoneyFormat.format(amount, currency)} goes in on the ${ordinal(sipDayOfMonth)} of every month, from that account" else "Put the same amount in every month, by itself")
            if (!ipo && !deposit) Field(worth, { worth = it }, "Worth now (optional)", number = true, placeholder = "Same as put in")
        } else if (initial.ipoStatus != IpoStatus.APPLIED && !deposit) {
            Field(worth, { worth = it }, "Worth now ($symbol)", number = true, hint = "Update it when the value changes")
        }
        if (deposit || type == AddType.PPF || type == AddType.EPF) {
            DepositTerms(
                type = type, rateText = rateText, onRate = { rateText = it }, rate = rate,
                start = startDay, maturity = maturity, onMaturity = { maturity = it },
                amount = if (initial == null) amount else (if (rd) initial.sipAmountMinor else initial.investedMinor),
                currency = currency,
            )
        }
        if (initial != null && initial.ipoStatus == null && !deposit) {
            SipSwitch(sip, { sip = it }, if (sip) "Goes in on the ${ordinal(initial.sipDay ?: sipDayOfMonth)} of every month" else "Put the same amount in every month, by itself")
            if (sip) {
                BigAmount(sipText, { sipText = it }, "Every month", symbol)
                SourcePicker("From which account?", "Pay it some other way", banks, currency, sipSource?.let { s -> banks.firstOrNull { it.accountId == s.accountId }?.let { Source(it.accountId, it.name) } ?: Source(null, "Pay it some other way") }) { sipSource = it }
            }
        }
        if (ipo || initial?.ipoStatus != null) {
            DayField("Result or listing day", listing, quick = listOf("In 3 days" to 3L, "In 6 days" to 6L), none = "Not sure") { listing = it ?: (today() + 6) }
        }
        Field(notes, { notes = it }, "Note (optional)", singleLine = false)
    }
}

private fun ordinal(n: Int) = "$n" + when { n in 11..13 -> "th"; n % 10 == 1 -> "st"; n % 10 == 2 -> "nd"; n % 10 == 3 -> "rd"; else -> "th" }

@Composable
private fun SipSwitch(on: Boolean, onChange: (Boolean) -> Unit, about: String) {
    Surface(
        onClick = { onChange(!on) },
        shape = RoundedCornerShape(16.dp),
        color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Icon(Icons.Rounded.EventRepeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Monthly SIP", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.Switch(checked = on, onCheckedChange = onChange)
        }
    }
}

/** How much is held for IPOs right now, across accounts. */
@Composable
private fun IpoBlockedBanner(waiting: List<InvestmentEntity>, masked: Boolean) {
    val total = waiting.sumOf { it.ipoAppliedMinor ?: it.investedMinor }
    val currency = waiting.first().currency
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Column(Modifier.padding(start = 12.dp)) {
                Text("${MoneyFormat.format(total, currency, masked = masked)} blocked", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(
                    "In ${waiting.size} IPO${if (waiting.size == 1) "" else "s"}. Not spent, not invested yet: it's yours until the result.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
    }
}

/** An IPO waiting for its result; on the day, it asks how it went. */
@Composable
private fun IpoCard(ipo: InvestmentEntity, account: String?, masked: Boolean, onOpen: () -> Unit, onGotIt: () -> Unit, onNotAllotted: () -> Unit) {
    val listing = ipo.ipoListingEpochDay
    val daysLeft = listing?.let { it - today() }
    val due = daysLeft != null && daysLeft <= 0
    val applied = ipo.ipoAppliedMinor ?: ipo.investedMinor
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val app = Platform.of(ipo.platform ?: "")
                if (app != null) PlatformBadge(app, 40.dp) else Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer)) {
                    Icon(Icons.Rounded.RocketLaunch, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(ipo.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(
                            account?.let { "Blocked in $it" },
                            when {
                                daysLeft == null -> null
                                daysLeft > 1 -> "result in $daysLeft days"
                                daysLeft == 1L -> "result tomorrow"
                                daysLeft == 0L -> "result today"
                                else -> "result was ${dayText(listing)}"
                            },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(MoneyFormat.format(applied, ipo.currency, masked = masked), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            if (due) {
                Text("Did you get it?", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = if (due) 0.dp else 10.dp)) {
                SmallButton(if (due) "Got it" else "Got the result: allotted", filled = due, onClick = onGotIt)
                SmallButton("Not allotted", filled = false, onClick = onNotAllotted)
            }
        }
    }
}

@Composable
private fun PastIpoRow(ipo: InvestmentEntity, masked: Boolean, onOpen: () -> Unit) {
    val colors = LocalTrackerColors.current
    val got = ipo.ipoStatus == IpoStatus.ALLOTTED
    Surface(onClick = onOpen, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(ipo.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (got) "Allotted ${MoneyFormat.format(ipo.investedMinor, ipo.currency, masked = masked)}" else "Not allotted, all came back",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (got) colors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(if (got) "🎉" else "↩︎", style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** How much was allotted (all of it to start with) and, if known, what it's worth on listing. */
@Composable
private fun AllotDialog(ipo: InvestmentEntity, onDismiss: () -> Unit, onDone: (Long, Long?) -> Unit) {
    val applied = ipo.ipoAppliedMinor ?: ipo.investedMinor
    fun plain(minor: Long) = if (minor % 100 == 0L) "${minor / 100}" else "${minor / 100.0}"
    var allottedText by remember { mutableStateOf(plain(applied)) }
    var worthText by remember { mutableStateOf("") }
    val allotted = parseMinor(allottedText)?.takeIf { it in 1..applied }
    val back = allotted?.let { applied - it } ?: 0L
    val symbol = MoneyFormat.symbolFor(ipo.currency).trim()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${ipo.name}: allotted 🎉") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Field(
                    allottedText, { allottedText = it }, "Allotted ($symbol)", number = true,
                    hint = when {
                        allotted == null -> "Between 1 and ${MoneyFormat.format(applied, ipo.currency)}"
                        back > 0L -> "${MoneyFormat.format(back, ipo.currency)} comes back to the account"
                        else -> "All of it"
                    },
                )
                Field(worthText, { worthText = it }, "Worth on listing ($symbol, optional)", number = true, hint = "Add it now or later")
            }
        },
        confirmButton = { Button(enabled = allotted != null, onClick = { onDone(allotted!!, parseMinor(worthText)?.takeIf { it > 0L }) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
/** On Home: an IPO's result is out. "Got it" opens Investments to say how much; "Not allotted" unblocks it all. */
@Composable
fun IpoResultCards(due: List<InvestmentEntity>, onGotIt: () -> Unit, onNotAllotted: (InvestmentEntity) -> Unit) {
    val masked = LocalPrivacyBlur.current
    due.forEach { ipo ->
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.RocketLaunch, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("${ipo.name} IPO: result's out", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onTertiaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${MoneyFormat.format(ipo.ipoAppliedMinor ?: ipo.investedMinor, ipo.currency, masked = masked)} blocked. Did you get it?",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                    SmallButton("Got it", onClick = onGotIt)
                    SmallButton("Not allotted", filled = false) { onNotAllotted(ipo) }
                }
            }
        }
    }
}


private fun trimRate(r: Double) = if (r % 1.0 == 0.0) "${r.toInt()}" else "$r"

/** What a deposit pays out on maturity: a fixed deposit grows; a recurring one adds an instalment a month. */
private fun maturityAmount(kind: InvestmentKind, invested: Long, instalment: Long?, rate: Double, start: Long, maturity: Long): Long? = when (kind) {
    InvestmentKind.FIXED_DEPOSIT -> com.justtrack.app.domain.Deposits.fdMaturity(invested, rate, start, maturity)
    InvestmentKind.RECURRING_DEPOSIT -> instalment?.let { com.justtrack.app.domain.Deposits.rdMaturity(it, rate, com.justtrack.app.domain.Deposits.monthsBetween(start, maturity)) }
    else -> null
}

/** The rate and how long: for a deposit, with the amount at maturity worked out as you type. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DepositTerms(
    type: AddType,
    rateText: String,
    onRate: (String) -> Unit,
    rate: Double?,
    start: Long,
    maturity: Long?,
    onMaturity: (Long?) -> Unit,
    amount: Long?,
    currency: String,
) {
    val deposit = type.kind.isDeposit
    Field(
        rateText, onRate, "Interest rate (% a year)", number = true,
        hint = when (type) {
            AddType.PPF -> "Set by the government each quarter, 7.1% for now"
            AddType.EPF -> "Set each year, 8.25% for now"
            else -> null
        },
    )
    if (type != AddType.EPF) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FieldLabel(if (deposit) "For how long" else "Lock-in ends")
            if (deposit) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(6 to "6 months", 12 to "1 year", 24 to "2 years", 36 to "3 years", 60 to "5 years").forEach { (m, label) ->
                    val day = com.justtrack.app.domain.Deposits.plusMonths(start, m)
                    androidx.compose.material3.FilterChip(selected = maturity == day, onClick = { onMaturity(day) }, label = { Text(label) })
                }
            }
            DayField(if (deposit) "Matures on" else "Ends on", maturity, none = "Pick a day") { onMaturity(it) }
        }
    }
    if (deposit && rate != null && maturity != null && amount != null && maturity > start) {
        val kind = type.kind
        val months = com.justtrack.app.domain.Deposits.monthsBetween(start, maturity)
        val atEnd = maturityAmount(kind, amount, amount, rate, start, maturity) ?: return
        val putIn = if (kind == InvestmentKind.RECURRING_DEPOSIT) amount * months else amount
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text("${MoneyFormat.format(atEnd, currency)} on ${dayText(maturity)}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(
                    (if (kind == InvestmentKind.RECURRING_DEPOSIT) "$months instalments, ${MoneyFormat.format(putIn, currency)} in all, " else "") +
                        "${MoneyFormat.format(atEnd - putIn, currency)} interest. Its worth grows here by itself as the days go.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}
