package com.justtrack.app.ui.subscriptions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.CategoryIconCatalog
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.RecurringBillKind
import com.justtrack.app.domain.BillAi
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.components.BrandLogoImage
import com.justtrack.app.ui.components.brandLogoFor
import com.justtrack.app.ui.components.sheetScroll
import com.justtrack.app.ui.sections.AskAi
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The bill's own logo, or its category's icon when it isn't a brand we know. */
@Composable
internal fun BillLogo(bill: RecurringBillEntity, category: CategoryEntity?, size: Dp, modifier: Modifier = Modifier) {
    val logo = remember(bill) { billLogo(bill) }
    if (logo != null) {
        BrandLogoImage(logo, size, modifier)
        return
    }
    val accent = category?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(MaterialTheme.colorScheme.surface).background(accent.copy(alpha = 0.18f))) {
        Icon(CategoryIconCatalog.iconFor(category?.iconKey), contentDescription = null, tint = accent, modifier = Modifier.size(size * 0.5f))
    }
}

/** What it all comes to, and the next 30 days with each bill's logo on the day it's due. */
@Composable
internal fun BillsHead(
    monthlyMinor: Long, yearlyMinor: Long, weekMinor: Long, trialMinor: Long, refundMinor: Long, currency: String, masked: Boolean,
    due: Map<Long, List<RecurringBillEntity>>, categoryById: Map<Long, CategoryEntity>, today: Long, picked: Long?, onPick: (Long?) -> Unit,
) {
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    val cs = MaterialTheme.colorScheme
    Column {
        Column(Modifier.padding(horizontal = 4.dp)) {
            Text("${money(monthlyMinor)} a month", style = MaterialTheme.typography.headlineMedium, maxLines = 1)
            Text(
                listOfNotNull(
                    "${MoneyFormat.formatCompact(yearlyMinor, currency, masked = masked)} a year",
                    if (weekMinor > 0L) "${money(weekMinor)} due in the next week" else null,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
            )
            if (trialMinor > 0L) Text("${money(trialMinor)} more a month if you keep your trials", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            if (refundMinor > 0L) Text("${money(refundMinor)} coming back in refunds", style = MaterialTheme.typography.bodyMedium, color = LocalTrackerColors.current.income)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 14.dp).fillMaxWidth().horizontalScroll(rememberScrollState())) {
            (today..today + 30).forEach { day ->
                val date = LocalDate.ofEpochDay(day)
                val bills = due[day].orEmpty()
                val on = picked == day
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(48.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (on) cs.primaryContainer else if (bills.isNotEmpty()) cs.surfaceContainerHigh else cs.surfaceContainerLow)
                        .clickable(enabled = bills.isNotEmpty()) { onPick(if (on) null else day) }
                        .semantics(mergeDescendants = true) { contentDescription = date.format(DateTimeFormatter.ofPattern("d MMMM")) + if (bills.isEmpty()) ", nothing due" else ", " + bills.joinToString { it.name } }
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        if (day == today) "Today" else if (date.dayOfMonth == 1) date.format(DateTimeFormatter.ofPattern("MMM")) else date.format(DateTimeFormatter.ofPattern("EEE")),
                        style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1,
                    )
                    Text("${date.dayOfMonth}", style = MaterialTheme.typography.titleMedium, color = if (bills.isEmpty()) cs.onSurfaceVariant else cs.onSurface)
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(top = 4.dp).height(28.dp).fillMaxWidth()) {
                        if (bills.isNotEmpty()) BillLogo(bills.first(), bills.first().categoryId?.let { categoryById[it] }, 26.dp)
                        if (bills.size > 1) Box(contentAlignment = Alignment.Center, modifier = Modifier.offset(x = 13.dp, y = 9.dp).size(17.dp).clip(CircleShape).background(cs.primary)) {
                            Text("${bills.size}", style = MaterialTheme.typography.labelSmall, color = cs.onPrimary)
                        }
                    }
                }
            }
        }
    }
}

/** A known service on the add page: its logo fills in the name. */
internal class Service(val name: String, val kind: RecurringBillKind, val categoryHint: List<String>)

private val fun_ = listOf("Entertainment", "Subscription", "Fun")
private val tools = listOf("Subscription", "Software", "Work", "Bills")
private val home = listOf("Bills", "Utilities", "House", "Home")

private val services: List<Pair<String, List<Service>>> = listOf(
    "To watch" to listOf("Netflix", "Prime Video", "JioHotstar", "Sony LIV", "ZEE5", "Crunchyroll", "Apple TV", "Disney+").map { Service(it, RecurringBillKind.SUBSCRIPTION, fun_) },
    "To listen and play" to listOf("Spotify", "YouTube Premium", "Apple Music", "Audible", "Gaana", "Xbox Game Pass", "PlayStation Plus", "Discord Nitro").map { Service(it, RecurringBillKind.SUBSCRIPTION, fun_) },
    "Apps and AI" to listOf("ChatGPT", "Claude", "Gemini", "Google One", "iCloud+", "Microsoft 365", "Canva", "LinkedIn", "Notion", "Duolingo", "Perplexity", "GitHub").map { Service(it, RecurringBillKind.SUBSCRIPTION, tools) },
    "Deliveries" to listOf("Swiggy One", "Zomato Gold", "Amazon Prime", "Flipkart Black", "Myntra Insider").map { Service(it, RecurringBillKind.SUBSCRIPTION, listOf("Shopping", "Food", "Subscription")) },
)

private class Plain(val name: String, val icon: String, val hint: List<String>, val kind: RecurringBillKind = RecurringBillKind.RECURRING_BILL)

private val plain = listOf(
    Plain("Rent", "apartment", listOf("Rent", "House", "Home")), Plain("Electricity", "bolt", home), Plain("Wi-Fi", "wifi", listOf("Internet") + home), Plain("Water", "water", home),
    Plain("Gas", "bills", home), Plain("Maid", "cleaning", home), Plain("Gym", "gym", listOf("Sports", "Health", "Fitness"), RecurringBillKind.SUBSCRIPTION), Plain("Insurance", "health", listOf("Insurance", "Health", "Bills")),
    Plain("School fees", "school", listOf("Education", "School", "Kids")), Plain("Loan EMI", "bank", listOf("Loan", "EMI", "Bills")),
)

/** Everything that can be added, a tap away: services by logo, house bills, recharges, trials and refunds. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddBillSheet(
    onDismiss: () -> Unit, onService: (Service) -> Unit, onOther: () -> Unit, onRecharge: () -> Unit, onTrial: () -> Unit, onRefund: () -> Unit, onReturn: (() -> Unit)?, onScreenshot: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth().sheetScroll().padding(bottom = 20.dp).navigationBarsPadding()) {
            Text("What do you pay for?", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp))
            Surface(onClick = onScreenshot, shape = RoundedCornerShape(16.dp), color = cs.primaryContainer, contentColor = cs.onPrimaryContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(22.dp))
                    Column(Modifier.padding(start = 12.dp)) {
                        Text("Find them all from a screenshot", style = MaterialTheme.typography.bodyLarge)
                        Text("Google Play, UPI autopay or a bank statement", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Kind("Recharge", Icons.Rounded.PhoneAndroid, Modifier.weight(1f), onRecharge)
                    Kind("Free trial", Icons.Rounded.HourglassTop, Modifier.weight(1f), onTrial)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Kind("Refund I'm waiting for", Icons.Rounded.SettingsBackupRestore, Modifier.weight(1f), onRefund)
                    if (onReturn != null) Kind("Something I'm returning", Icons.Rounded.LocalShipping, Modifier.weight(1f), onReturn)
                    else Kind("Something else", Icons.Rounded.EventRepeat, Modifier.weight(1f), onOther)
                }
            }
            Shelf("Around the house") {
                plain.forEach { p -> Pick(p.name, { TileIcon(CategoryIconCatalog.iconFor(p.icon)) }) { onService(Service(p.name, p.kind, p.hint)) } }
            }
            services.forEach { (title, list) ->
                Shelf(title) {
                    list.forEach { s ->
                        val logo = remember(s.name) { brandLogoFor(s.name) }
                        Pick(s.name, { if (logo != null) BrandLogoImage(logo, 48.dp) else TileIcon(Icons.Rounded.EventRepeat) }) { onService(s) }
                    }
                }
            }
            Kind("Something else", Icons.Rounded.EventRepeat, Modifier.fillMaxWidth().padding(horizontal = 20.dp), onOther)
        }
    }
}

@Composable
private fun Shelf(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp)) { content() }
    }
}

@Composable
private fun Pick(name: String, art: @Composable () -> Unit, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 6.dp)) {
        art()
        Text(name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp))
    }
}

@Composable
private fun TileIcon(icon: ImageVector) {
    val cs = MaterialTheme.colorScheme
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(cs.secondaryContainer)) {
        Icon(icon, contentDescription = null, tint = cs.onSecondaryContainer, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun Kind(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 2, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

/** Bills found by an AI in a screenshot, to look over before they're added. */
@Composable
internal fun FindBillsSheet(bills: List<RecurringBillEntity>, currency: String, onDismiss: () -> Unit, onAdd: (List<BillAi.Found>) -> Unit) {
    var found by remember { mutableStateOf(emptyList<BillAi.Found>()) }
    var off by remember { mutableStateOf(emptySet<Int>()) }
    var note by remember { mutableStateOf<String?>(null) }
    fun have(f: BillAi.Found) = bills.any { it.name.trim().equals(f.name.trim(), ignoreCase = true) }
    EditorSheet(
        if (found.isEmpty()) "Find them from a screenshot" else "Add these?", onDismiss, canSave = off.size < found.size,
        onSave = if (found.isEmpty()) null else ({ onAdd(found.filterIndexed { i, _ -> i !in off }) }),
    ) {
        val quiet = MaterialTheme.colorScheme.onSurfaceVariant
        if (found.isEmpty()) {
            Text("Good places to screenshot: Google Play, then Payments & subscriptions. Google Pay or PhonePe, then Autopay. Or a page of your bank statement.", style = MaterialTheme.typography.bodyMedium, color = quiet)
            Text("Pick an AI, attach it to the question and send. Crop out account numbers first.", style = MaterialTheme.typography.bodySmall, color = quiet)
            AskAi(prompt = { BillAi.findPrompt }, note = note, photos = true) { answer ->
                found = BillAi.read(answer, LocalDate.now().toEpochDay())
                off = found.indices.filter { have(found[it]) }.toSet()
                if (found.isEmpty()) note = "No bills in what you copied. Copy the AI's whole answer and try again."
            }
        } else Column {
            found.forEachIndexed { i, f ->
                val on = i !in off
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { off = if (on) off + i else off - i }.padding(vertical = 8.dp).alpha(if (on) 1f else 0.5f)) {
                    Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(horizontal = 8.dp))
                    brandLogoFor(f.name)?.let { BrandLogoImage(it, 32.dp) }
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(f.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(f.cycle.label, f.nextDay?.let { "next ${dayText(it)}" } ?: "date not shown", if (have(f)) "already here" else null).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = quiet)
                    }
                    Text(MoneyFormat.format(f.amountMinor, currency), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

/** Where an AI thinks you could pay less, after looking up today's plans. */
@Composable
internal fun PayLessSheet(bills: List<RecurringBillEntity>, currency: String, onDismiss: () -> Unit) {
    var ideas by remember { mutableStateOf(emptyList<BillAi.Saving>()) }
    var note by remember { mutableStateOf<String?>(null) }
    val cs = MaterialTheme.colorScheme
    EditorSheet("Could I pay less?", onDismiss) {
        if (ideas.isEmpty()) {
            Text("An AI looks up today's plans for what you have: cheaper ones, yearly ones, and phone plans that already include something you pay for. Only names and prices go along.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            AskAi(prompt = { BillAi.savePrompt(bills) }, enabled = bills.isNotEmpty(), note = note) { answer ->
                ideas = BillAi.readSavings(answer)
                if (ideas.isEmpty()) note = "No ideas in what you copied. Copy the AI's whole answer and try again."
            }
        } else {
            val total = ideas.sumOf { it.monthlyMinor ?: 0L }
            if (total > 0L) Text("Up to ${MoneyFormat.format(total, currency)} a month", style = MaterialTheme.typography.headlineSmall)
            ideas.forEach { idea ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainer).padding(14.dp)) {
                    Row {
                        Text(idea.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        idea.monthlyMinor?.let { Text(MoneyFormat.format(it, currency), style = MaterialTheme.typography.titleMedium, color = LocalTrackerColors.current.income, modifier = Modifier.padding(start = 10.dp)) }
                    }
                    if (idea.how.isNotBlank()) Text(idea.how, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Text("Check the price on the official site before switching. An AI can be out of date.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
    }
}
