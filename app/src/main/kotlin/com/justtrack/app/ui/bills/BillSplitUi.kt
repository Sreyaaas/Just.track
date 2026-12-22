package com.justtrack.app.ui.bills

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.data.local.PaymentStore
import com.justtrack.app.domain.BillDraft
import com.justtrack.app.domain.BillSplit
import com.justtrack.app.domain.DraftItem
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PayService
import com.justtrack.app.domain.SplitPlan
import com.justtrack.app.domain.UpiLink
import com.justtrack.app.ui.insights.qrBitmap
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import kotlinx.coroutines.launch

private val ME = DraftItem.ME

private fun nameOf(p: String) = if (p == ME) "You" else p

private val avatarColors = listOf(
    Color(0xFF2E7D6B), Color(0xFF8E5BD6), Color(0xFFE6862A), Color(0xFF2E7DD7), Color(0xFFD6457A),
    Color(0xFF00897B), Color(0xFFC0392B), Color(0xFF6D4C41), Color(0xFF3F51B5), Color(0xFF7CB342),
)

private fun colorOf(p: String) = if (p == ME) Color(0xFF1B5E20) else avatarColors[(p.lowercase().hashCode() and 0x7fffffff) % avatarColors.size]

private fun initials(p: String): String {
    if (p == ME) return "Me"
    val parts = p.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return (if (parts.size >= 2) "${parts[0][0]}${parts[1][0]}" else p.trim().take(1)).uppercase()
}

@Composable
private fun Avatar(person: String, size: Int = 40, selected: Boolean = false, done: Boolean = false) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size.dp)
                .clip(CircleShape)
                .background(colorOf(person))
                .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
        ) {
            Text(initials(person), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size / 2.8).sp)
        }
        if (done) Icon(
            Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF2E9E57),
            modifier = Modifier.align(Alignment.BottomEnd).size((size / 2.6).dp).clip(CircleShape).background(Color.White),
        )
    }
}

/** Small overlapping avatars of who has an item: at most four, then "+n". */
@Composable
private fun Stack(people: List<String>) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        people.take(4).forEachIndexed { i, p ->
            Box(Modifier.offset(x = (-8 * i).dp)) { Avatar(p, 22) }
        }
        if (people.size > 4) Text("+${people.size - 4}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.offset(x = (-8 * 4 + 4).dp))
    }
}

/**
 * Split a scanned bill by who had what. Add everyone, then either go person by person ticking what they had
 * (pass the phone round the table) or item by item. Tip and rounding at the bottom, then each person's share,
 * a message for the group and a QR each to pay you.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SplitBillPage(
    draft: BillDraft,
    friends: List<String>,
    onUpdate: (BillDraft) -> Unit,
    onLog: (BillDraft, BillSplit.Result) -> Unit,
    onBack: () -> Unit,
    paidOnEntry: Set<String>? = null,
    onPaid: (String, Boolean) -> Unit = { p, on ->
        val now = draft.split ?: SplitPlan()
        onUpdate(draft.copy(split = now.copy(settled = if (on) (now.settled + p).distinct() else now.settled - p)))
    },
) {
    val context = LocalContext.current
    val masked = LocalPrivacyBlur.current
    val plan = draft.split ?: SplitPlan()
    // Once logged, who has paid is read from the entry itself, so Settle up and this page always agree.
    val settled: Set<String> = paidOnEntry ?: plan.settled.toSet()
    fun save(p: SplitPlan) = onUpdate(draft.copy(split = p))
    val result = remember(draft) { BillSplit.split(draft, plan) }
    val cur = draft.currency
    fun money(m: Long) = MoneyFormat.format(m, cur, masked = masked)

    var byPerson by rememberSaveable { mutableStateOf(true) }
    var current by rememberSaveable { mutableStateOf(ME) }
    if (current !in plan.people) current = plan.people.first()
    var adding by remember { mutableStateOf(plan.people.size <= 1) }
    var itemSheet by remember { mutableStateOf<DraftItem?>(null) }
    var showShares by rememberSaveable { mutableStateOf(false) }
    val items = draft.items.filter { !it.skipped }

    if (showShares) {
        BackHandler { showShares = false }
        SharesPage(draft, plan, settled, result, onSave = ::save, onPaid = onPaid, onLog = { onLog(draft, result) }, onBack = { showShares = false })
        return
    }
    BackHandler(onBack = onBack)

    fun claimsOf(item: DraftItem) = plan.claims[item.id].orEmpty().filterKeys { it in plan.people }
    fun portions(item: DraftItem) = item.quantity.toInt().coerceAtLeast(1)
    fun setClaim(item: DraftItem, person: String, n: Int) {
        val now = plan.claims[item.id].orEmpty().toMutableMap()
        if (n <= 0) now.remove(person) else now[person] = n
        save(plan.copy(claims = plan.claims + (item.id to now)))
    }
    fun setAll(item: DraftItem, people: List<String>) =
        save(plan.copy(claims = plan.claims + (item.id to people.associateWith { 1 })))

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            Column(Modifier.weight(1f)) {
                Text("Split the bill", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Text("${draft.merchant.ifBlank { "Bill" }} · ${money(draft.totalMinor)} · ${items.size} items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Everyone at the table. Tap someone to tick what they had.
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        ) {
            items(plan.people, key = { it }) { p ->
                val share = result.of(p)?.totalMinor ?: 0L
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(58.dp).clip(RoundedCornerShape(12.dp)).clickable { current = p; byPerson = true }.padding(vertical = 4.dp),
                ) {
                    Avatar(p, 44, selected = byPerson && p == current, done = p in settled)
                    Text(nameOf(p), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (share > 0L) MoneyFormat.formatCompact(share, cur, masked = masked) else "–", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(58.dp).clip(RoundedCornerShape(12.dp)).clickable { adding = true }.padding(vertical = 4.dp)) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp).clip(CircleShape).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = "Add people")
                    }
                    Text("Add", style = MaterialTheme.typography.labelMedium)
                    Text("${plan.people.size} in", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            SegmentedButton(selected = byPerson, onClick = { byPerson = true }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("By person") }
            SegmentedButton(selected = !byPerson, onClick = { byPerson = false }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("By item") }
        }

        if (result.unclaimed.isNotEmpty() && plan.people.size > 1) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "${result.unclaimed.size} ${if (result.unclaimed.size == 1) "item nobody has" else "items nobody has"} picked. Shared by everyone until someone does.",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (byPerson) {
            val mine = result.of(current)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("What did ${if (current == ME) "you" else current} have?", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text("${money(mine?.totalMinor ?: 0L)} with tax and charges", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val i = plan.people.indexOf(current)
                if (i < plan.people.lastIndex) FilledTonalButton(onClick = { current = plan.people[i + 1] }) {
                    Text("Next: ${nameOf(plan.people[i + 1])}", maxLines = 1)
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.padding(start = 4.dp).size(16.dp))
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(items, key = { it.id }) { item ->
                val claims = claimsOf(item)
                val total = portions(item)
                val taken = claims.values.sum()
                val mineN = claims[current] ?: 0
                val picked = byPerson && mineN > 0
                val bg by animateColorAsState(if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, label = "row")
                Surface(
                    color = bg, shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (byPerson) setClaim(item, current, if (mineN > 0) 0 else 1) else itemSheet = item
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                (if (total > 1) "${total}× " else "") + item.name,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(money(item.amountMinor), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val status = when {
                                    claims.isEmpty() -> "  ·  nobody yet"
                                    total > 1 && taken < total -> "  ·  ${total - taken} of $total left"
                                    total > 1 && taken > total -> "  ·  $taken portions"
                                    else -> ""
                                }
                                Text(status, style = MaterialTheme.typography.bodySmall, color = if (claims.isEmpty()) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (claims.isNotEmpty()) Stack(plan.people.filter { it in claims })
                        if (byPerson) {
                            Spacer(Modifier.width(8.dp))
                            if (total > 1 && mineN > 0) {
                                Stepper(mineN, onMinus = { setClaim(item, current, mineN - 1) }, onPlus = { setClaim(item, current, mineN + 1) })
                            } else {
                                Checkbox(checked = mineN > 0, onCheckedChange = { setClaim(item, current, if (it) 1 else 0) })
                            }
                        } else {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Tip, rounding and who paid, then the shares.
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Tip", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(40.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.weight(1f).height(36.dp)) {
                        val tips = listOf(null, 5, 10, 15)
                        tips.forEachIndexed { i, pct ->
                            SegmentedButton(
                                selected = if (pct == null) plan.tipPercent == null && plan.tipMinor == 0L else plan.tipPercent == pct,
                                onClick = { save(plan.copy(tipPercent = pct, tipMinor = 0L)) },
                                shape = SegmentedButtonDefaults.itemShape(i, tips.size),
                                icon = {},
                            ) { Text(if (pct == null) "None" else "$pct%", style = MaterialTheme.typography.labelMedium) }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { save(plan.copy(roundRupees = !plan.roundRupees)) }) {
                    Column(Modifier.weight(1f)) {
                        Text("Round shares to whole rupees", style = MaterialTheme.typography.bodyMedium)
                        Text("You take the few paise of difference", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = plan.roundRupees, onCheckedChange = { save(plan.copy(roundRupees = it)) }, modifier = Modifier.scale(0.8f))
                }
                Button(
                    onClick = { showShares = true },
                    enabled = plan.people.size > 1,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text(if (plan.people.size > 1) "See shares · ${money(result.totalMinor)}" else "Add people to split with", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (adding) AddPeopleSheet(plan.people, friends, onAdd = { names ->
        val clean = names.map { it.trim() }.filter { it.isNotEmpty() && !it.equals("me", true) && !it.equals("you", true) }
        val next = (plan.people + clean).distinctBy { it.lowercase() }
        save(plan.copy(people = next))
    }, onRemove = { p ->
        save(plan.copy(people = plan.people - p, claims = plan.claims.mapValues { it.value - p }, paidBy = if (plan.paidBy == p) ME else plan.paidBy))
    }, onDismiss = { adding = false })

    itemSheet?.let { item ->
        ModalBottomSheet(onDismissRequest = { itemSheet = null }) {
            val claims = claimsOf(item)
            val total = portions(item)
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text((if (total > 1) "${total}× " else "") + item.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Text(
                    if (total > 1) "Tap who had it. Use + for anyone who had more than one." else "Tap everyone who shared it. It's split equally between them.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { setAll(item, plan.people) }, label = { Text("Everyone") }, leadingIcon = { Icon(Icons.Rounded.Groups, null, Modifier.size(18.dp)) })
                    AssistChip(onClick = { save(plan.copy(claims = plan.claims - item.id)) }, label = { Text("Clear") })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    plan.people.forEach { p ->
                        val n = claims[p] ?: 0
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = if (n > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { setClaim(item, p, if (n > 0) 0 else 1) },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)) {
                                Avatar(p, 30)
                                Spacer(Modifier.width(8.dp))
                                Text(nameOf(p) + if (n > 1) " ×$n" else "", style = MaterialTheme.typography.labelLarge)
                                if (total > 1 && n > 0) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Rounded.AddCircleOutline, contentDescription = "One more for ${nameOf(p)}", modifier = Modifier.size(20.dp).clip(CircleShape).clickable { setClaim(item, p, n + 1) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stepper(n: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface)) {
        IconButton(onClick = onMinus, modifier = Modifier.size(34.dp)) { Icon(Icons.Rounded.Remove, contentDescription = "One less", modifier = Modifier.size(18.dp)) }
        Text("$n", fontWeight = FontWeight.Bold)
        IconButton(onClick = onPlus, modifier = Modifier.size(34.dp)) { Icon(Icons.Rounded.Add, contentDescription = "One more", modifier = Modifier.size(18.dp)) }
    }
}

/** Add many at once ("Asha, Ravi, Meera"), or tap the friends you split with most. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddPeopleSheet(people: List<String>, friends: List<String>, onAdd: (List<String>) -> Unit, onRemove: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var more by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Who's at the table?", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                placeholder = { Text("Names, with commas: Asha, Ravi, Meera") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd(text.split(",", "\n")); text = "" }),
                trailingIcon = { if (text.isNotBlank()) IconButton(onClick = { onAdd(text.split(",", "\n")); text = "" }) { Icon(Icons.Rounded.Add, contentDescription = "Add") } },
                modifier = Modifier.fillMaxWidth(),
            )
            val q = text.substringAfterLast(",").trim()
            val left = friends.filter { f -> people.none { it.equals(f, true) } }.filter { q.isEmpty() || it.contains(q, true) }
            if (left.isNotEmpty()) {
                Text("Friends", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (if (more || q.isNotEmpty()) left.take(40) else left.take(8)).forEach { f ->
                        AssistChip(onClick = { onAdd(listOf(f)); if (q.isNotEmpty()) text = text.substringBeforeLast(",", "").let { if (it.isEmpty()) "" else "$it, " } }, label = { Text(f) }, leadingIcon = { Avatar(f, 20) })
                    }
                    if (!more && q.isEmpty() && left.size > 8) AssistChip(onClick = { more = true }, label = { Text("More (${left.size - 8})") })
                }
            }
            Text("At the table · ${people.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                people.forEach { p ->
                    InputChip(
                        selected = true, onClick = { if (p != ME) onRemove(p) },
                        label = { Text(nameOf(p)) }, avatar = { Avatar(p, 22) },
                        trailingIcon = if (p != ME) ({ Icon(Icons.Rounded.Close, contentDescription = "Remove ${nameOf(p)}", modifier = Modifier.size(16.dp)) }) else null,
                    )
                }
            }
            Button(onClick = { if (text.isNotBlank()) onAdd(text.split(",", "\n")); onDismiss() }, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        }
    }
}

/** Everyone's share, a message for the group, a QR each, and logging your part. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SharesPage(draft: BillDraft, plan: SplitPlan, settled: Set<String>, result: BillSplit.Result, onSave: (SplitPlan) -> Unit, onPaid: (String, Boolean) -> Unit, onLog: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val masked = LocalPrivacyBlur.current
    val cur = draft.currency
    fun money(m: Long) = MoneyFormat.format(m, cur, masked = masked)
    var open by remember { mutableStateOf<String?>(null) }
    var qrFrom by remember { mutableStateOf<String?>(null) }
    var payerMenu by remember { mutableStateOf(false) }
    val payer = plan.paidBy.takeIf { it in plan.people } ?: ME
    val owing = result.shares.filter { it.person != payer && it.totalMinor > 0L }
    val paidBack = owing.count { it.person in settled }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Every change says what happened, with Undo, so a wrong tap is one tap to fix.
    fun setPaid(p: String, on: Boolean) {
        onPaid(p, on)
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            val r = snack.showSnackbar(if (on) "${nameOf(p)} marked paid" else "${nameOf(p)} owes again", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) onPaid(p, !on)
        }
    }

    if (qrFrom != null) {
        BackHandler { qrFrom = null }
        QrPager(draft, settled, owing, start = qrFrom!!, onSettle = { p, on -> onPaid(p, on) }, onBack = { qrFrom = null })
        return
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            Text("Shares", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
            IconButton(onClick = {
                val text = BillSplit.message(draft, result, if (payer == ME) (PaymentStore.selfName(context) ?: "me") else payer, cur, ::nameOf) +
                    (if (payer == ME) PaymentStore.handle(context)?.let { "\nUPI: $it" }.orEmpty() else "")
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send the split"))
            }) { Icon(Icons.Rounded.Share, contentDescription = "Send to the group") }
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            item {
                Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(draft.merchant.ifBlank { "Bill" }, style = MaterialTheme.typography.labelLarge)
                        Text(money(result.totalMinor), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            "Bill ${money(result.billMinor)}" + (if (result.tipMinor > 0L) " + tip ${money(result.tipMinor)}" else "") + " · ${plan.people.size} people",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(6.dp))
                        Box {
                            AssistChip(onClick = { payerMenu = true }, label = { Text("Paid by ${nameOf(payer)}") }, leadingIcon = { Avatar(payer, 20) }, trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) })
                            DropdownMenu(expanded = payerMenu, onDismissRequest = { payerMenu = false }) {
                                plan.people.forEach { p -> DropdownMenuItem(text = { Text(nameOf(p)) }, leadingIcon = { Avatar(p, 24) }, enabled = !draft.isLogged, onClick = { onSave(plan.copy(paidBy = p, settled = emptyList())); payerMenu = false }) }
                            }
                        }
                        if (owing.isNotEmpty()) {
                            LinearProgressIndicator(progress = { paidBack / owing.size.toFloat() }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(4.dp)))
                            Text(
                                if (paidBack == owing.size) "Everyone has paid ${if (payer == ME) "you" else payer} back" else "$paidBack of ${owing.size} paid ${if (payer == ME) "you" else payer} back",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            if (draft.isLogged && payer == ME) Text("Kept in step with Settle up", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                        }
                    }
                }
            }
            if (payer == ME && owing.isNotEmpty()) item {
                OutlinedButton(onClick = { qrFrom = owing.firstOrNull { it.person !in settled }?.person ?: owing.first().person }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Show a QR to each person, one by one")
                }
            }
            items(result.shares.sortedByDescending { it.totalMinor }, key = { it.person }) { s ->
                val expanded = open == s.person
                val done = s.person in settled
                val owes = s.person != payer && s.totalMinor > 0L
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().clickable { open = if (expanded) null else s.person }) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(s.person, 40, done = done)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(nameOf(s.person) + if (s.person == payer) " · paid" else "", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    s.lines.joinToString(", ") { l -> if (l.ofPortions > 1 && l.portions < l.ofPortions) "${l.name} ${l.portions}/${l.ofPortions}" else l.name }.ifEmpty { "Nothing" },
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (expanded) 10 else 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(money(s.totalMinor), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                if (owes) PaidPill(done) { setPaid(s.person, !done) }
                            }
                        }
                        AnimatedVisibility(expanded) {
                            Column(Modifier.padding(start = 52.dp, top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                s.lines.forEach { l ->
                                    Row { Text(l.name + if (l.ofPortions > 1) " (${l.portions} of ${l.ofPortions})" else "", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f)); Text(money(l.amountMinor), style = MaterialTheme.typography.bodySmall) }
                                }
                                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                Breakdown("Food", money(s.itemsMinor))
                                Breakdown("Tax and charges", money(s.extrasMinor))
                                if (s.tipMinor != 0L) Breakdown("Tip", money(s.tipMinor))
                                if (s.roundedByMinor != 0L) Breakdown("Rounding", (if (s.roundedByMinor > 0) "+" else "−") + money(kotlin.math.abs(s.roundedByMinor)))
                                if (owes && payer == ME && !done) AssistChip(onClick = { qrFrom = s.person }, label = { Text("Show QR for ${money(s.totalMinor)}") }, leadingIcon = { Icon(Icons.Rounded.QrCode2, null, Modifier.size(16.dp)) }, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.navigationBarsPadding().padding(16.dp)) {
                val mine = result.of(ME)?.totalMinor ?: 0L
                Button(onClick = onLog, enabled = !draft.isLogged && mine > 0L, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(
                        when {
                            draft.isLogged -> "Logged"
                            payer == ME -> "Log it · you paid ${money(result.totalMinor)}, your share ${money(mine)}"
                            else -> "Log your share · ${money(mine)} to ${nameOf(payer)}"
                        },
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 84.dp))
    }
}

/** Paid or not, always in view: tap to mark paid, tap again to undo. */
@Composable
private fun PaidPill(done: Boolean, onClick: () -> Unit) {
    val green = Color(0xFF2E9E57)
    Surface(
        onClick = onClick, shape = RoundedCornerShape(50),
        color = if (done) green.copy(alpha = 0.16f) else Color.Transparent,
        border = if (done) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.padding(top = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
            if (done) Icon(Icons.Rounded.Check, contentDescription = null, tint = green, modifier = Modifier.size(14.dp).padding(end = 2.dp))
            Text(if (done) "Paid" else "Mark paid", style = MaterialTheme.typography.labelMedium, color = if (done) green else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Breakdown(label: String, value: String) = Row {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    Text(value, style = MaterialTheme.typography.bodySmall)
}

/**
 * One big QR per person, to pass the phone round the table: swipe to the next. Each QR asks for exactly that
 * person's share, paid to your UPI ID. No grid of tiny codes.
 */
@Composable
private fun QrPager(draft: BillDraft, settled: Set<String>, owing: List<BillSplit.Share>, start: String, onSettle: (String, Boolean) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val upis = remember { PaymentStore.ways(context).filter { it.service == PayService.UPI && UpiLink.isValidId(it.handle) } }
    var way by remember { mutableStateOf(upis.firstOrNull { it == PaymentStore.main(context) } ?: upis.firstOrNull()) }
    val handle = way?.handle
    val pager = rememberPagerState(initialPage = owing.indexOfFirst { it.person == start }.coerceAtLeast(0)) { owing.size }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
            Text("${pager.currentPage + 1} of ${owing.size}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
        if (handle == null) {
            Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text("Add your UPI ID first", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Text("Settings → Budget & money → How friends pay you. Then each person gets a QR for exactly their share.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return
        }
        com.justtrack.app.ui.insights.PayWayChips(upis, way, { way = it }, Modifier.padding(horizontal = 24.dp))
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            val s = owing[page]
            val done = s.person in settled
            val uri = remember(s.person, s.totalMinor, handle) { UpiLink.payUri(handle, PaymentStore.selfName(context) ?: "just.track", s.totalMinor, "${draft.merchant.ifBlank { "Bill" }} split").takeIf { draft.currency == "INR" } }
            val qr = remember(uri) { uri?.let { qrBitmap(context, it, 720) } }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize().padding(24.dp)) {
                Avatar(s.person, 64, done = done)
                Text(nameOf(s.person), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                Text(MoneyFormat.format(s.totalMinor, draft.currency), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                if (qr != null) Image(qr.asImageBitmap(), contentDescription = "UPI QR for ${nameOf(s.person)}", modifier = Modifier.fillMaxWidth(0.82f).aspectRatio(1f).clip(RoundedCornerShape(20.dp)))
                else Text("QR codes work for rupee bills only.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Scan with any UPI app. The amount is filled in.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        onSettle(s.person, !done)
                        if (!done && page < owing.lastIndex) scope.launch { pager.animateScrollToPage(page + 1) }
                    },
                    colors = if (done) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(),
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(if (done) "Paid ✓  (tap to undo)" else "They've paid · next") }
            }
        }
    }
}
