package com.justtrack.app.ui.bills

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInbox
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.domain.BillDraft
import com.justtrack.app.domain.BillDrafts
import com.justtrack.app.domain.BillScan
import com.justtrack.app.domain.DraftItem
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors

/** Opened from the drawer. */
object BillScanTarget {
    var open by mutableStateOf(false)
}

/** What the bill page needs from the app. */
class BillScanActions(
    val add: (answer: String, guess: (String, String) -> Long?) -> Result<Long>,
    val update: (BillDraft) -> Unit,
    val delete: (Long) -> Unit,
    val approve: (BillDraft) -> Unit,
    val undo: (BillDraft) -> Unit,
    /** Starts a return for an item: name, shop, amount, currency, day bought, account. */
    val returnItem: ((String, String, Long, String, Long, Long?) -> Unit)? = null,
    /** Logs a bill split by who had what: your share, and what the others owe. */
    val approveSplit: ((BillDraft, com.justtrack.app.domain.BillSplit.Result) -> Unit)? = null,
    /** Marks someone on a split as paid back, or undoes it; keeps a logged split's entry in step. */
    val setPaid: ((BillDraft, String, Boolean) -> Unit)? = null,
    /** Everything logged so far, to spot payments that are here already. */
    val logged: suspend () -> List<com.justtrack.app.data.local.TransactionEntity> = { emptyList() },
    /** Saves what was read from any picture, each where it belongs; payments go to the account. */
    val file: ((List<com.justtrack.app.domain.Snap.Found>, Long?, (String) -> Long?) -> Unit)? = null,
)

internal enum class Assistant(val label: String, val pkg: String, val web: String?, val app: com.justtrack.app.domain.AiApp) {
    CHATGPT("ChatGPT", "com.openai.chatgpt", "https://chatgpt.com/?q=", com.justtrack.app.domain.AiApp.CHATGPT),
    CLAUDE("Claude", "com.anthropic.claude", "https://claude.ai/new?q=", com.justtrack.app.domain.AiApp.CLAUDE),
    GEMINI("Gemini", "com.google.android.apps.bard", null, com.justtrack.app.domain.AiApp.GEMINI),
}

private fun copy(context: Context, text: String) =
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Bill prompt", text))

internal fun clipboard(context: Context): String =
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
        ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()

/** Opens [ai] with [prompt] already typed (copied too, for an AI that drops it); its web page when the app isn't here. */
internal fun openAssistant(context: Context, ai: Assistant, prompt: String = BillScan.prompt, what: String = "the bill photo", toast: String? = null, photos: List<Uri> = emptyList()) {
    copy(context, prompt)
    if (photos.isNotEmpty() && sendWithPhotos(context, ai, prompt, photos)) return
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, prompt).setPackage(ai.pkg)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = runCatching { context.startActivity(send) }.isSuccess ||
        (ai.web != null && runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ai.web + Uri.encode(prompt))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess)
    Toast.makeText(
        context,
        if (opened) toast ?: "Prompt's in. Attach $what, send, then copy its answer" else "${ai.label} isn't on this phone. The prompt is copied: paste it in any AI with $what",
        Toast.LENGTH_LONG,
    ).show()
}

/** The category on this phone closest to what the AI called it. */
internal fun matchCategory(name: String, categories: List<CategoryEntity>): CategoryEntity? {
    val n = name.trim().lowercase()
    if (n.isEmpty()) return null
    val synonyms = mapOf(
        "groceries" to listOf("grocer", "kirana", "food"), "food" to listOf("food", "eating", "restaurant", "dining"),
        "household" to listOf("household", "home"), "personal care" to listOf("personal", "care", "self"),
        "health" to listOf("health", "medical", "pharmacy"), "clothes" to listOf("cloth", "fashion", "shopping"),
        "electronics" to listOf("electronic", "gadget", "shopping"), "transport" to listOf("transport", "travel", "commute"),
        "entertainment" to listOf("entertain", "fun", "movies"), "drinks" to listOf("drink", "bar", "alcohol", "food"),
    )
    return categories.firstOrNull { it.name.equals(n, ignoreCase = true) }
        ?: synonyms[n].orEmpty().firstNotNullOfOrNull { word -> categories.firstOrNull { it.name.lowercase().contains(word) } }
        ?: categories.firstOrNull { it.name.lowercase().contains(n) || n.contains(it.name.lowercase()) }
        ?: categories.firstOrNull { it.name.equals("Shopping", true) || it.name.equals("Other", true) || it.name.equals("Misc", true) }
}

/**
 * Scan a bill, as its own page: start a scan with an AI app, and every bill read waits here as a draft. Open one
 * to see its items by category, like Home, fix anything, pick the bank, split it, and approve to log it.
 */
@Composable
fun BillScanPage(
    drafts: List<BillDraft>,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    friends: List<String>,
    currentTrip: String?,
    actions: BillScanActions,
    splitPaid: Map<Long, Set<String>> = emptyMap(),
) {
    if (!BillScanTarget.open) return
    var openId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
    var splitId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
    Dialog(
        onDismissRequest = { BillScanTarget.open = false },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
            val open = drafts.firstOrNull { it.id == openId }
            val splitting = drafts.firstOrNull { it.id == splitId }
            if (splitting != null) {
                SplitBillPage(
                    splitting, friends, onUpdate = actions.update, onLog = { d, r -> actions.approveSplit?.invoke(d, r) }, onBack = { splitId = null },
                    paidOnEntry = splitPaid[splitting.id],
                    onPaid = { p, on -> actions.setPaid?.invoke(splitting, p, on) },
                )
            } else if (open == null) {
                BackHandler { BillScanTarget.open = false }
                DraftList(drafts, accounts, categories, actions, onBack = { BillScanTarget.open = false }, onOpen = { openId = it }, onSplit = { splitId = it }, splitPaid = splitPaid)
            } else {
                BackHandler { openId = null }
                Review(open, drafts, accounts, categories, friends, currentTrip, actions, onBack = { openId = null })
            }
        }
    }
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        trailing()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftList(drafts: List<BillDraft>, accounts: List<AccountEntity>, categories: List<CategoryEntity>, actions: BillScanActions, onBack: () -> Unit, onOpen: (Long) -> Unit, onSplit: (Long) -> Unit = {}, splitPaid: Map<Long, Set<String>> = emptyMap()) {
    var splitTab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val masked = LocalPrivacyBlur.current
    var pasted by remember { mutableStateOf("") }
    var photos by remember { mutableStateOf(emptyList<Uri>()) }
    var problem by remember { mutableStateOf<String?>(null) }
    val waiting = drafts.filter { !it.isLogged }
    val logged = drafts.filter { it.isLogged }.sortedByDescending { it.loggedAtMillis ?: 0L }

    fun take(text: String) {
        if (text.isBlank() || text == BillScan.prompt) { problem = "Copy the AI's answer first, then tap Paste."; return }
        actions.add(text) { _, ai -> matchCategory(ai, categories)?.id }
            .onSuccess { id -> problem = null; pasted = ""; if (splitTab) onSplit(id) else onOpen(id) }
            .onFailure { problem = it.message }
    }

    SnapTarget.anything?.let { anything ->
        SnapSheet(anything, accounts, categories, actions.logged, onDismiss = SnapTarget::close) { found, account ->
            actions.file?.invoke(found, account) { matchCategory(it, categories)?.id }
            SnapTarget.close()
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Scan a bill", onBack) {
            Text("BETA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 16.dp))
        }
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.navigationBarsPadding()) {
            item(key = "hero") {
                ScanHero(
                    split = splitTab,
                    onSplit = { splitTab = it; problem = null },
                    photos = photos, onPhotos = { photos = it },
                    onAi = { openAssistant(context, it, photos = photos) },
                    onCopy = { copy(context, BillScan.prompt); Toast.makeText(context, "Prompt copied", Toast.LENGTH_SHORT).show() },
                    onPaste = { take(clipboard(context)) },
                    pasted = pasted, onPasted = { pasted = it }, onRead = { take(pasted) },
                    problem = problem,
                )
            }
            if (splitTab) {
                splitItems(drafts, masked, splitPaid, onSplit)
                return@LazyColumn
            }
            if (actions.file != null) item(key = "more") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Header("Not just bills")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Max)) {
                        SnapCard(Icons.Rounded.History, "Catch up", "Log days of payments from screenshots", Modifier.weight(1f).fillMaxHeight()) { SnapTarget.anything = false }
                        if (com.justtrack.app.ComingLater.SORT_ANYTHING) SnapCard(Icons.Rounded.AllInbox, "Anything", "A bill, an offer, a refund, a message", Modifier.weight(1f).fillMaxHeight()) { SnapTarget.anything = true }
                    }
                }
            }
            if (waiting.isNotEmpty()) {
                item { Header("Waiting for you") }
                items(waiting, key = { it.id }) { DraftCard(it, masked) { onOpen(it.id) } }
            }
            if (logged.isNotEmpty()) {
                item {
                    val month = java.time.LocalDate.now().withDayOfMonth(1).toEpochDay()
                    val sum = logged.filter { it.dateEpochDay >= month && it.currency == logged.first().currency }.sumOf { it.totalMinor }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Box(Modifier.weight(1f)) { Header("Logged") }
                        if (sum > 0L) Text("${MoneyFormat.format(sum, logged.first().currency, masked = masked)} this month", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(logged.take(15), key = { it.id }) { DraftCard(it, masked) { onOpen(it.id) } }
            }
        }
    }
}

/** The bills being split, and scanned ones that could be. */
private fun androidx.compose.foundation.lazy.LazyListScope.splitItems(drafts: List<BillDraft>, masked: Boolean, splitPaid: Map<Long, Set<String>>, onSplit: (Long) -> Unit) {
    val splits = drafts.filter { it.split != null }
    val others = drafts.filter { it.split == null && !it.isLogged }
    if (splits.isNotEmpty()) {
        item { Header("Splits") }
        items(splits, key = { it.id }) { d ->
            val plan = d.split ?: return@items
            val r = remember(d) { com.justtrack.app.domain.BillSplit.split(d, plan) }
            val owing = r.shares.count { it.person != plan.paidBy && it.totalMinor > 0L }
            val settled = splitPaid[d.id] ?: plan.settled.toSet()
            val paid = r.shares.count { it.person != plan.paidBy && it.totalMinor > 0L && it.person in settled }
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().clickable { onSplit(d.id) }) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.merchant.ifBlank { "Bill" }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${plan.people.size} people · ${dayText(d.dateEpochDay)}" + if (d.isLogged) " · logged" else "",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(MoneyFormat.format(r.totalMinor, d.currency, masked = masked), style = MaterialTheme.typography.titleSmall)
                    }
                    if (owing > 0) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LinearProgressIndicator(
                                progress = { paid / owing.toFloat() },
                                color = if (paid == owing) Color(0xFF2E9E57) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (paid == owing) "All paid" else "$paid of $owing paid",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (paid == owing) Color(0xFF2E9E57) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
    if (others.isNotEmpty()) {
        item { Header("Scanned bills you can split") }
        items(others, key = { it.id }) { d -> DraftCard(d, masked) { onSplit(d.id) } }
    }
}

@Composable
private fun Header(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))

@Composable
private fun DraftCard(draft: BillDraft, masked: Boolean, onClick: () -> Unit) {
    val colors = LocalTrackerColors.current
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            val brand = remember(draft.merchant) { com.justtrack.app.ui.components.brandLogoFor(draft.merchant) }
            if (brand != null) com.justtrack.app.ui.components.BrandLogoImage(brand, 40.dp)
            else Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.secondaryContainer)) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(draft.merchant.ifBlank { "Bill" }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val flags = buildList {
                    add(dayText(draft.dateEpochDay))
                    add("${draft.items.size} items")
                    if (!draft.isLogged && draft.uncategorised > 0) add("${draft.uncategorised} need a category")
                    if (!draft.isLogged && !draft.adds) add("doesn't add up")
                }
                Text(
                    flags.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (!draft.isLogged && (draft.uncategorised > 0 || !draft.adds)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(MoneyFormat.format(draft.totalMinor, draft.currency, masked = masked), style = MaterialTheme.typography.bodyLarge)
                if (draft.isLogged) Text("Logged", style = MaterialTheme.typography.labelSmall, color = colors.income)
            }
        }
    }
}

/** The bill, laid out like Home: a block per category with its total and items, all of it editable. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Review(
    draft: BillDraft,
    all: List<BillDraft>,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    friends: List<String>,
    currentTrip: String?,
    actions: BillScanActions,
    onBack: () -> Unit,
) {
    val masked = LocalPrivacyBlur.current
    val colors = LocalTrackerColors.current
    val locked = draft.isLogged
    var editing by remember { mutableStateOf<DraftItem?>(null) }
    var adding by remember { mutableStateOf(false) }
    var editingMoney by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var discarding by remember { mutableStateOf(false) }
    var newFriend by remember { mutableStateOf("") }
    var moving by remember { mutableStateOf<List<DraftItem>?>(null) }
    var search by remember { mutableStateOf("") }
    var undoing by remember { mutableStateOf(false) }
    val spread = remember(draft) { BillDrafts.spread(draft) }
    val logsAs = remember(draft, spread) { draft.items.zip(spread).associate { (item, amount) -> item.id to amount } }
    fun money(minor: Long) = MoneyFormat.format(minor, draft.currency, masked = masked)
    fun update(change: (BillDraft) -> BillDraft) { if (!locked) actions.update(change(draft)) }
    val twin = remember(draft, all) { BillDrafts.alreadyLogged(draft, all) }
    val entries = remember(draft) { BillDrafts.entries(draft) }
    val byCategory = draft.items.groupBy { it.categoryId }
        .entries.sortedWith(compareBy<Map.Entry<Long?, List<DraftItem>>> { it.key != null }.thenByDescending { e -> e.value.sumOf { it.amountMinor } })

    moving?.let { group ->
        CategoryPicker("Move ${group.size} ${if (group.size == 1) "item" else "items"} to", categories, onDismiss = { moving = null }) { id ->
            val ids = group.map { it.id }.toSet()
            update { d -> d.copy(items = d.items.map { if (it.id in ids) it.copy(categoryId = id) else it }) }
            moving = null
        }
    }
    if (undoing) {
        AlertDialog(
            onDismissRequest = { undoing = false },
            title = { Text("Undo this bill?") },
            text = { Text("Its ${draft.loggedIds.size} ${if (draft.loggedIds.size == 1) "entry comes" else "entries come"} back out of your spending and Settle up. The bill waits here to be fixed and approved again.") },
            confirmButton = { TextButton(onClick = { actions.undo(draft); undoing = false }) { Text("Undo") } },
            dismissButton = { TextButton(onClick = { undoing = false }) { Text("Keep") } },
        )
    }
    editing?.let { item ->
        ItemEditor(item, categories, friends = draft.splitWith + friends.filter { f -> draft.splitWith.none { it.equals(f, true) } },
            onReturn = actions.returnItem?.let { start -> {
                start(item.name, draft.merchant, logsAs[item.id] ?: item.amountMinor, draft.currency, draft.dateEpochDay, draft.accountId); editing = null
            } }, onDismiss = { editing = null }, onDelete = {
            update { d -> d.copy(items = d.items.filterNot { it.id == item.id }) }; editing = null
        }) { changed -> update { d -> d.copy(items = d.items.map { if (it.id == changed.id) changed else it }) }; editing = null }
    }
    if (adding) {
        val fresh = DraftItem(id = (draft.items.maxOfOrNull { it.id } ?: 0L) + 1L, name = "", amountMinor = 0L)
        ItemEditor(fresh, categories, friends = draft.splitWith + friends, isNew = true, onDismiss = { adding = false }, onDelete = { adding = false }) { added ->
            update { d -> d.copy(items = d.items + added) }; adding = false
        }
    }
    if (editingMoney) MoneyEditor(draft, onDismiss = { editingMoney = false }) { changed -> update { changed }; editingMoney = false }
    if (renaming) {
        var name by remember { mutableStateOf(draft.merchant) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Shop") },
            text = { OutlinedTextField(name, { name = it.take(60) }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)) },
            confirmButton = { TextButton(onClick = { update { it.copy(merchant = name.trim()) }; renaming = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
    if (discarding) {
        AlertDialog(
            onDismissRequest = { discarding = false },
            title = { Text(if (locked) "Remove from this list?" else "Discard this scan?") },
            text = { Text(if (locked) "The entries it logged stay as they are." else "Nothing was logged from it.") },
            confirmButton = { TextButton(onClick = { actions.delete(draft.id); discarding = false; onBack() }) { Text(if (locked) "Remove" else "Discard") } },
            dismissButton = { TextButton(onClick = { discarding = false }) { Text("Keep") } },
        )
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(draft.merchant.ifBlank { "Bill" }, onBack) {
            if (!locked) TextButton(onClick = { renaming = true }) { Text("Rename") }
            IconButton(onClick = { discarding = true }) { Icon(Icons.Rounded.Delete, contentDescription = "Discard") }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            // The total, big, and whether it adds up.
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable(enabled = !locked) { editingMoney = true }.padding(18.dp),
                ) {
                    Text(listOfNotNull(dayText(draft.dateEpochDay), draft.paymentMethod.takeIf { it.isNotBlank() && !it.equals("unknown", true) }).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(draft.totalMinor), style = MaterialTheme.typography.headlineLarge)
                    Text(
                        listOfNotNull(
                            "Items ${money(draft.itemsMinor)}",
                            draft.taxMinor.takeIf { it != 0L }?.let { "tax ${money(it)}" },
                            draft.otherChargesMinor.takeIf { it != 0L }?.let { "charges ${money(it)}" },
                            draft.discountMinor.takeIf { it != 0L }?.let { "discount −${money(it)}" },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (draft.adds) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline, contentDescription = null,
                            tint = if (draft.adds) colors.income else MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (draft.adds) "Adds up to the bill's total"
                            else "${money(kotlin.math.abs(draft.gapMinor))} ${if (draft.gapMinor > 0) "missing from" else "more than"} the total",
                            style = MaterialTheme.typography.labelLarge, color = if (draft.adds) colors.income else MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        if (!draft.adds && !locked) TextButton(onClick = { update { it.copy(totalMinor = it.workedOutMinor) } }) { Text("Use items' total") }
                    }
                    if (!locked) Text("Tap to change the total, tax, charges or discount", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            twin?.let {
                item {
                    Banner("Looks like this bill is already logged (${it.merchant}, ${dayText(it.dateEpochDay)}). Approving logs it again.", MaterialTheme.colorScheme.errorContainer)
                }
            }
            if (draft.notes.isNotBlank()) item { Banner("AI's note: ${draft.notes}", MaterialTheme.colorScheme.secondaryContainer) }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Log as", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp))
                    FilterChip(selected = draft.perItem, enabled = !locked, onClick = { update { it.copy(perItem = true) } }, label = { Text("Each item") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = !draft.perItem, enabled = !locked, onClick = { update { it.copy(perItem = false) } }, label = { Text("By category") })
                    Spacer(Modifier.weight(1f))
                    Text("${entries.size} ${if (entries.size == 1) "entry" else "entries"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (draft.items.size > 8) {
                item {
                    com.justtrack.app.ui.components.SlimSearch(search, { search = it }, "Find an item")
                }
            }

            // A block per category, like Home.
            byCategory.forEach { (categoryId, allItems) ->
                val items = if (search.isBlank()) allItems else allItems.filter { it.name.contains(search.trim(), ignoreCase = true) }
                if (items.isEmpty()) return@forEach
                item(key = "cat-$categoryId") {
                    val category = categories.firstOrNull { it.id == categoryId }
                    val tint = category?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.error
                    val logged = entries.firstOrNull { it.categoryId == categoryId }?.amountMinor
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp)) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(34.dp).clip(CircleShape).background(tint.copy(alpha = 0.18f))) {
                                Icon(if (category != null) CategoryIconCatalog.iconFor(category.iconKey) else Icons.Rounded.HelpOutline, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Text(category?.name ?: "Needs a category", style = MaterialTheme.typography.titleSmall,
                                    color = if (category == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                                Text("${items.size} ${if (items.size == 1) "item" else "items"}" + (logged?.let { " · logs as ${money(it)}" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(money(items.filterNot { it.skipped }.sumOf { it.amountMinor }), style = MaterialTheme.typography.titleMedium)
                            if (!locked) TextButton(onClick = { moving = items }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text(if (category == null) "Pick" else "Move", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        items.forEach { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable(enabled = !locked) { editing = item }.padding(horizontal = 14.dp, vertical = 9.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        (if (item.quantity != 1.0) "${item.quantity.toString().removeSuffix(".0")} × " else "") + item.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = if (item.skipped) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                                        ),
                                        color = if (item.skipped) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    )
                                    val tags = listOfNotNull(
                                        "left out".takeIf { item.skipped },
                                        when (item.forWhom) { null -> null; DraftItem.ME -> "just you"; else -> "for ${item.forWhom}" },
                                        if (item.amountMinor < 0L) "taken off the items" else logsAs[item.id]?.takeIf { !item.skipped && draft.perItem && it != item.amountMinor }?.let { "logs as ${money(it)}" },
                                    )
                                    if (tags.isNotEmpty()) Text(tags.joinToString(" · "), style = MaterialTheme.typography.labelSmall,
                                        color = if (item.forWhom != null && item.forWhom != DraftItem.ME) colors.income else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(money(item.amountMinor), style = MaterialTheme.typography.bodyMedium,
                                    color = if (item.skipped) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
            if (!locked) {
                item {
                    OutlinedButton(onClick = { adding = true }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add a missed item")
                    }
                }
            }

            // Details.
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp),
                ) {
                    if (!locked) DayField("Date", draft.dateEpochDay.takeIf { it != today() }, quick = listOf("Yesterday" to -1L), none = "Today") { picked ->
                        update { it.copy(dateEpochDay = (picked ?: today()).coerceAtMost(today())) }
                    }
                    Text("Paid from", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        accounts.forEach { acc ->
                            FilterChip(selected = acc.id == draft.accountId, enabled = !locked, onClick = { update { it.copy(accountId = acc.id) } }, label = { Text(acc.name) })
                        }
                    }
                    Text(if (draft.splitWith.isEmpty()) "Split with friends" else "Split equally with you + ${draft.splitWith.size}",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        (draft.splitWith + friends.filter { f -> draft.splitWith.none { it.equals(f, true) } }).take(16).forEach { name ->
                            val on = draft.splitWith.any { it.equals(name, true) }
                            FilterChip(selected = on, enabled = !locked, onClick = {
                                update { d -> d.copy(splitWith = if (on) d.splitWith.filterNot { it.equals(name, true) } else d.splitWith + name) }
                            }, label = { Text(name) })
                        }
                    }
                    if (!locked) Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(newFriend, { newFriend = it.take(40) }, placeholder = { Text("Someone else") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.weight(1f))
                        IconButton(enabled = newFriend.isNotBlank(), onClick = {
                            val n = newFriend.trim(); newFriend = ""
                            update { d -> if (d.splitWith.any { it.equals(n, true) }) d else d.copy(splitWith = d.splitWith + n) }
                        }) { Icon(Icons.Rounded.Add, contentDescription = "Add") }
                    }
                    if (draft.splitWith.isNotEmpty()) {
                        val owed = entries.flatMap { it.shares.entries }.groupBy({ it.key }, { it.value }).mapValues { it.value.sum() }
                        Text(owed.entries.joinToString(" · ") { "${it.key} owes ${money(it.value)}" } + " · goes to Settle up",
                            style = MaterialTheme.typography.bodySmall, color = colors.income)
                    }
                    if (currentTrip != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Part of the trip “$currentTrip”", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Switch(checked = draft.tripTag == currentTrip, enabled = !locked, onCheckedChange = { on -> update { it.copy(tripTag = if (on) currentTrip else null) } })
                        }
                    }
                }
            }
        }

        // Approve.
        Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.navigationBarsPadding().padding(16.dp)) {
                if (locked) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("✓ Logged as ${draft.loggedIds.size} ${if (draft.loggedIds.size == 1) "entry" else "entries"}",
                            style = MaterialTheme.typography.titleSmall, color = colors.income, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { undoing = true }) { Text("Undo") }
                    }
                    Text("Deleting them from Home brings the bill back here too.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    if (draft.uncategorised > 0) Text("${draft.uncategorised} ${if (draft.uncategorised == 1) "item has" else "items have"} no category: tap to pick, or they log uncategorised.",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp))
                    Button(
                        enabled = entries.isNotEmpty() && draft.totalMinor > 0L,
                        onClick = { actions.approve(draft) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                    ) {
                        Text("Approve · log ${entries.size} ${if (entries.size == 1) "entry" else "entries"} · ${money(entries.sumOf { it.amountMinor })}",
                            style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun Banner(text: String, color: Color) {
    Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(color).padding(12.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemEditor(item: DraftItem, categories: List<CategoryEntity>, friends: List<String> = emptyList(), isNew: Boolean = false, onReturn: (() -> Unit)? = null, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (DraftItem) -> Unit) {
    var forWhom by remember { mutableStateOf(item.forWhom) }
    var skipped by remember { mutableStateOf(item.skipped) }
    var name by remember { mutableStateOf(item.name) }
    var qty by remember { mutableStateOf(item.quantity.toString().removeSuffix(".0")) }
    var amount by remember { mutableStateOf(if (item.amountMinor != 0L) MoneyFormat.formatPlainNumber(item.amountMinor) else "") }
    var categoryId by remember { mutableStateOf(item.categoryId) }
    val minor = parseMinor(amount.removePrefix("-"))?.let { if (amount.startsWith("-")) -it else it }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add an item" else "Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(460.dp)) {
                OutlinedTextField(name, { name = it.take(80) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(qty, { qty = it.take(6) }, label = { Text("Qty") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(0.35f))
                    OutlinedTextField(amount, { amount = it.take(12) }, label = { Text("Amount") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(0.65f))
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Who's it for", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = forWhom == null, onClick = { forWhom = null }, label = { Text("Like the bill") })
                        FilterChip(selected = forWhom == DraftItem.ME, onClick = { forWhom = DraftItem.ME }, label = { Text("Just me") })
                        friends.distinctBy { it.lowercase() }.take(10).forEach { f ->
                            FilterChip(selected = forWhom.equals(f, true), onClick = { forWhom = f }, label = { Text(f) })
                        }
                    }
                    if (forWhom != null && forWhom != DraftItem.ME) Text("$forWhom owes you all of it, in Settle up", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    if (onReturn != null && !isNew) OutlinedButton(onClick = onReturn, modifier = Modifier.fillMaxWidth()) { Text("Returning this? Track the return") }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Leave it out (returned, not bought)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = skipped, onCheckedChange = { skipped = it })
                    }
                    Text("Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        categories.forEach { c ->
                            FilterChip(
                                selected = c.id == categoryId,
                                onClick = { categoryId = c.id },
                                label = { Text(c.name) },
                                leadingIcon = { Icon(CategoryIconCatalog.iconFor(c.iconKey), contentDescription = null, tint = Color(c.colorHex), modifier = Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && minor != null, onClick = {
                onSave(item.copy(name = name.trim(), quantity = qty.toDoubleOrNull()?.takeIf { it > 0 } ?: 1.0, amountMinor = minor ?: 0L, categoryId = categoryId, forWhom = forWhom, skipped = skipped))
            }) { Text(if (isNew) "Add" else "Save") }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = onDelete) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun MoneyEditor(draft: BillDraft, onDismiss: () -> Unit, onSave: (BillDraft) -> Unit) {
    fun plain(minor: Long) = if (minor == 0L) "" else MoneyFormat.formatPlainNumber(minor)
    var total by remember { mutableStateOf(plain(draft.totalMinor)) }
    var tax by remember { mutableStateOf(plain(draft.taxMinor)) }
    var charges by remember { mutableStateOf(plain(draft.otherChargesMinor)) }
    var discount by remember { mutableStateOf(plain(draft.discountMinor)) }
    @Composable
    fun field(label: String, value: String, set: (String) -> Unit) = OutlinedTextField(value, { set(it.take(12)) }, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("The bill's numbers") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                field("Total paid", total) { total = it }
                field("Tax (GST etc.)", tax) { tax = it }
                field("Service, delivery, tip", charges) { charges = it }
                field("Discount", discount) { discount = it }
            }
        },
        confirmButton = {
            TextButton(enabled = (parseMinor(total) ?: 0L) > 0L, onClick = {
                onSave(draft.copy(totalMinor = parseMinor(total) ?: draft.totalMinor, taxMinor = parseMinor(tax) ?: 0L,
                    otherChargesMinor = parseMinor(charges) ?: 0L, discountMinor = parseMinor(discount) ?: 0L))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryPicker(title: String, categories: List<CategoryEntity>, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.height(320.dp).verticalScroll(rememberScrollState()),
            ) {
                categories.forEach { c ->
                    FilterChip(
                        selected = false, onClick = { onPick(c.id) }, label = { Text(c.name) },
                        leadingIcon = { Icon(CategoryIconCatalog.iconFor(c.iconKey), contentDescription = null, tint = Color(c.colorHex), modifier = Modifier.size(16.dp)) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}


/** The top: a bill being read, whether to log or split it, then an AI to send it to and Paste for the answer. */
@Composable
private fun ScanHero(
    split: Boolean,
    onSplit: (Boolean) -> Unit,
    photos: List<Uri>,
    onPhotos: (List<Uri>) -> Unit,
    onAi: (Assistant) -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    pasted: String,
    onPasted: (String) -> Unit,
    onRead: () -> Unit,
    problem: String?,
) {
    var help by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ScanningBill(split)
        com.justtrack.app.ui.sections.Choices(listOf(false, true), split, { if (it) "Split with friends" else "Log it" }) { onSplit(it) }
        Text(
            if (split) "Tick who had what. Tax and tip are shared fairly, and each friend gets a QR for their part." else "Every item lands in its category. Nothing is logged until you say so.",
            style = MaterialTheme.typography.bodyLarge,
        )
        com.justtrack.app.ui.sections.PhotosRow(photos, "Add the bill's photo", onPhotos)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Assistant.entries.forEach { ai ->
                Surface(onClick = { onAi(ai) }, shape = RoundedCornerShape(18.dp), color = cs.surfaceContainer, modifier = Modifier.weight(1f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 14.dp)) {
                        com.justtrack.app.ui.chats.AiAppLogo(ai.app, 38.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(ai.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Text(if (photos.isEmpty()) "Add a photo, or attach it over there. Then send, copy the answer, come back and paste." else "Tap one and send. Copy its answer, come back and paste.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        Button(onClick = onPaste, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (split) "Paste and split" else "Paste the answer", style = MaterialTheme.typography.titleSmall)
        }
        problem?.let {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = cs.error, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(it, color = cs.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (!help && pasted.isBlank()) TextButton(onClick = { help = true }, contentPadding = PaddingValues(0.dp)) { Text("Another AI, or paste isn't working?") }
        else Column {
            TextButton(onClick = onCopy, contentPadding = PaddingValues(0.dp)) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy the prompt for another AI")
            }
            OutlinedTextField(value = pasted, onValueChange = onPasted, label = { Text("Or put its answer here") }, minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth())
            if (pasted.isNotBlank()) TextButton(onClick = onRead) { Text("Read it") }
        }
    }
}
