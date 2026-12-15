package com.justtrack.app.ui.bills

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.domain.BillScan
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors

/** Opened from the drawer. */
object BillScanTarget {
    var open by mutableStateOf(false)
}

/** The AI apps a bill can go to: the app if it's installed, else its website with the prompt filled in. */
private enum class Assistant(val label: String, val pkg: String, val web: String?) {
    CHATGPT("ChatGPT", "com.openai.chatgpt", "https://chatgpt.com/?q="),
    CLAUDE("Claude", "com.anthropic.claude", "https://claude.ai/new?q="),
    GEMINI("Gemini", "com.google.android.apps.bard", null),
}

private fun copy(context: Context, text: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Bill prompt", text))
}

/** The prompt goes in as shared text; the clipboard has it too, for apps that open without it. */
private fun openAssistant(context: Context, ai: Assistant) {
    copy(context, BillScan.prompt)
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, BillScan.prompt).setPackage(ai.pkg)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = runCatching { context.startActivity(send) }.isSuccess ||
        (ai.web != null && runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ai.web + Uri.encode(BillScan.prompt))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess)
    Toast.makeText(
        context,
        if (opened) "Prompt's in. Attach the bill photo there and send, then copy its answer" else "${ai.label} isn't on this phone. The prompt is copied: paste it in any AI with the photo",
        Toast.LENGTH_LONG,
    ).show()
}

/** The category on this phone closest to what the AI called it. */
private fun match(name: String, categories: List<CategoryEntity>): CategoryEntity? {
    val n = name.trim().lowercase()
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BillScanHost(
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    onSave: (merchant: String, parts: List<Pair<BillScan.Part, Long?>>, currency: String, accountId: Long?, day: Long, raw: String) -> Unit,
) {
    if (!BillScanTarget.open) return
    val context = LocalContext.current
    val masked = LocalPrivacyBlur.current
    val colors = LocalTrackerColors.current
    var answer by remember { mutableStateOf("") }
    var bill by remember { mutableStateOf<BillScan.Bill?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var accountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
    var day by remember { mutableLongStateOf(today()) }
    val chosen = remember { mutableStateMapOf<String, Long?>() }
    fun close() { BillScanTarget.open = false }
    fun money(minor: Long) = MoneyFormat.format(minor, bill?.currency ?: "INR", masked = masked)

    fun readAnswer(text: String) {
        answer = text
        when (val result = BillScan.read(text, today())) {
            is BillScan.Result.Problem -> { problem = result.why; bill = null }
            is BillScan.Result.Read -> {
                problem = null; bill = result.bill
                result.bill.dateEpochDay?.let { day = it }
                chosen.clear()
            }
        }
    }

    ModalBottomSheet(onDismissRequest = ::close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text("Scan a bill", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                Text("BETA", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
            }

            val current = bill
            if (current == null) {
                Step("1", "Open an AI with the prompt ready", "Attach the bill photo there and send. It reads every item and answers in a format this app checks.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Assistant.entries.forEach { ai -> OutlinedButton(onClick = { openAssistant(context, ai) }) { Text(ai.label) } }
                    TextButton(onClick = { copy(context, BillScan.prompt); Toast.makeText(context, "Prompt copied", Toast.LENGTH_SHORT).show() }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy prompt")
                    }
                }
                Step("2", "Copy its whole answer and come back", "Then paste it here. Nothing is saved until you check it.")
                Button(
                    onClick = {
                        val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                        val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (text == BillScan.prompt || text.isBlank()) problem = "Copy the AI's answer first, then tap Paste." else readAnswer(text)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Paste the answer")
                }
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    label = { Text("Or paste it here") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (answer.isNotBlank()) TextButton(onClick = { readAnswer(answer) }) { Text("Read it") }
                problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            } else {
                val parts = remember(current) { BillScan.byCategory(current) }
                Column {
                    Text(current.merchant.ifBlank { "Bill" }, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(
                        listOfNotNull("${current.items.size} items", current.paymentMethod.takeIf { it.isNotBlank() && !it.equals("unknown", true) }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Every item, so nothing is taken on trust.
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(14.dp),
                ) {
                    current.items.forEach { item ->
                        Row {
                            Text(
                                (if (item.quantity != 1.0) "${item.quantity.toString().removeSuffix(".0")} × " else "") + item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Text(money(item.amountMinor), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    if (current.taxMinor != 0L) Line("Tax", money(current.taxMinor))
                    if (current.otherChargesMinor != 0L) Line("Charges", money(current.otherChargesMinor))
                    if (current.discountMinor != 0L) Line("Discount", "−" + money(current.discountMinor))
                    Row {
                        Text("Total on the bill", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        Text(money(current.totalMinor), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    Text(
                        if (current.adds) "✓ Items, tax and charges add up to the total"
                        else "Items come to ${money(current.workedOutMinor)}, ${money(kotlin.math.abs(current.gapMinor))} ${if (current.gapMinor > 0) "short of" else "over"} the total. " +
                            "The total is what's saved; check the photo for a missed line.",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (current.adds) colors.income else MaterialTheme.colorScheme.error,
                    )
                    if (current.notes.isNotBlank()) Text("AI's note: ${current.notes}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Text("Saved as", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                parts.forEach { part ->
                    val picked = chosen[part.category] ?: match(part.category, categories)?.id
                    var menu by remember(part.category) { mutableStateOf(false) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            TextButton(onClick = { menu = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                                Text(categories.firstOrNull { it.id == picked }?.name ?: "Pick a category ▾", style = MaterialTheme.typography.titleSmall)
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                categories.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { chosen[part.category] = c.id; menu = false }) }
                            }
                            Text(BillScan.note(current.merchant, part, 90), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                        }
                        Text(money(part.amountMinor), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    }
                }

                DayField("Date", day.takeIf { it != today() }, quick = listOf("Yesterday" to -1L), none = "Today") { picked -> day = (picked ?: today()).coerceAtMost(today()) }
                if (accounts.size > 1) {
                    Text("Paid from", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        accounts.forEach { acc -> FilterChip(selected = acc.id == accountId, onClick = { accountId = acc.id }, label = { Text(acc.name) }) }
                    }
                }
                Button(
                    onClick = {
                        onSave(current.merchant, parts.map { it to (chosen[it.category] ?: match(it.category, categories)?.id) }, current.currency, accountId, day, answer)
                        close()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Save ${parts.size} ${if (parts.size == 1) "entry" else "entries"} · ${money(current.totalMinor)}") }
                TextButton(onClick = { bill = null; answer = "" }, modifier = Modifier.fillMaxWidth()) { Text("Start over") }
            }
        }
    }
}

@Composable
private fun Step(number: String, title: String, text: String) {
    Row {
        Text(number, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(24.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Line(label: String, value: String) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
