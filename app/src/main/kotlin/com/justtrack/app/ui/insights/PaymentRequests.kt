package com.justtrack.app.ui.insights

import com.justtrack.app.ui.components.ModalBottomSheet
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import com.justtrack.app.ui.sections.dayText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Surface
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.justtrack.app.ui.components.sheetScroll
import com.justtrack.app.data.local.PaymentStore
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PayLink
import com.justtrack.app.domain.PayMessages
import com.justtrack.app.domain.PayService
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.domain.UpiLink
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import com.justtrack.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.random.Random

/**
 * The payment button inside a settle dialog, shown only when payment requests are turned on.
 * When a friend owes you it shows a QR code and a link they can pay with; when you owe them it
 * opens their UPI ID or payment link. Recording the payment stays a manual step in the dialog.
 */
@Composable
fun PaymentRequestAction(
    friend: String,
    amountMinor: Long,
    currency: String,
    friendOwesYou: Boolean,
    note: String,
    modifier: Modifier = Modifier,
    label: String = if (friendOwesYou) "Ask $friend to pay" else "Pay $friend",
    /** What makes up the amount, so you can ask for only some of it. */
    parts: List<OwedPart> = emptyList(),
) {
    val context = LocalContext.current
    if (!PaymentStore.enabled(context)) return
    var started by remember { mutableStateOf(false) }

    FilledTonalButton(
        onClick = { started = true },
        colors = if (friendOwesYou) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
        enabled = amountMinor > 0L,
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = modifier.fillMaxWidth().semantics { contentDescription = if (friendOwesYou) "Ask $friend to pay" else "Pay $friend" },
    ) {
        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
    if (started) PaymentFlow(friend, amountMinor, currency, friendOwesYou, note, parts = parts, onDone = { started = false })
}

/** Asks [friend] to pay, or opens your payment app to pay them. */
@Composable
fun PaymentFlow(
    friend: String,
    amountMinor: Long,
    currency: String,
    friendOwesYou: Boolean,
    note: String,
    parts: List<OwedPart> = emptyList(),
    /** Starts with just this payment ticked. */
    only: Long? = null,
    onDone: () -> Unit,
    /** Asks a client, so the message is polite instead of funny. */
    forWork: Boolean = false,
) {
    val context = LocalContext.current

    fun pay(payTo: String) {
        val uri = friendPayUri(payTo, friend, amountMinor, currency, note)
        if (uri == null) {
            Toast.makeText(context, "UPI works only for rupee amounts", Toast.LENGTH_SHORT).show()
        } else {
            openPayment(context, uri)
        }
        onDone()
    }

    if (friendOwesYou) {
        PaymentRequestSheet(
            friend = friend,
            initialAmountMinor = amountMinor,
            currency = currency,
            initialNote = note,
            tones = if (forWork) PayMessages.forClients else PayMessages.forFriends,
            parts = parts,
            only = only,
            onDismiss = onDone,
        )
        return
    }
    val saved = remember { PaymentStore.friendPayTo(context, friend) }
    if (saved != null) {
        LaunchedEffect(Unit) { pay(saved) }
    } else {
        FriendPayToDialog(
            friend = friend,
            currency = currency,
            initial = "",
            onDismiss = onDone,
            onConfirm = { value ->
                PaymentStore.setFriendPayTo(context, friend, value)
                pay(value)
            },
        )
    }
}

/** A friend's UPI ID becomes a UPI link; a pasted https link is opened as it is. */
private fun friendPayUri(payTo: String, friend: String, amountMinor: Long, currency: String, note: String): String? {
    val value = payTo.trim()
    return when {
        UpiLink.isValidId(value) ->
            if (currency.equals("INR", ignoreCase = true)) UpiLink.payUri(value, friend, amountMinor, note) else null
        value.startsWith("https://") -> value
        else -> null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentRequestSheet(
    friend: String,
    initialAmountMinor: Long,
    currency: String,
    initialNote: String,
    tones: List<PayMessages.Tone>,
    parts: List<OwedPart>,
    only: Long?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    // Only the ways that work in this currency. The main one, unless you pick another for this time.
    fun usable() = PaymentStore.ways(context).filter { PayLink.supports(it.service, currency) }
    var ways by remember { mutableStateOf(usable()) }
    var way by remember { mutableStateOf(ways.firstOrNull { it == PaymentStore.main(context) } ?: ways.firstOrNull()) }
    var managing by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf(if (only != null) setOf(only) else parts.map { it.id }.toSet()) }
    // Never more than they owe in all, as part of it may have been paid back another way.
    fun amountOf(ids: Set<Long>) = if (ids.size == parts.size) initialAmountMinor else parts.filter { it.id in ids }.sumOf { it.leftMinor }.coerceAtMost(initialAmountMinor)
    fun noteOf(ids: Set<Long>) = if (ids.size == parts.size) initialNote else parts.filter { it.id in ids }.said()
    // Rupees with their commas; the reader below takes them out again.
    fun written(minor: Long) = if (currency.equals("INR", ignoreCase = true)) MoneyFormat.format(minor, currency, masked = false).removePrefix("₹").trim() else MoneyFormat.formatPlainNumber(minor)
    var amountText by remember { mutableStateOf(written(amountOf(chosen))) }
    var inPerson by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(noteOf(chosen)) }
    var tone by remember { mutableStateOf(tones.first()) }
    var pick by remember { mutableIntStateOf(Random.nextInt(100)) }
    // Your own words, once you change the suggested ones.
    var typed by remember { mutableStateOf<String?>(null) }
    val amountMinor = parseMinor(amountText)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    if (managing) AlertDialog(
        onDismissRequest = { managing = false },
        title = { Text("How friends pay you") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PayWaysList(currency) {
                    val before = way
                    ways = usable()
                    way = ways.firstOrNull { w -> before != null && w.same(before) } ?: ways.firstOrNull { it == PaymentStore.main(context) } ?: ways.firstOrNull()
                    typed = null
                }
            }
        },
        confirmButton = { TextButton(onClick = { managing = false }) { Text("Done") } },
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        val cs = MaterialTheme.colorScheme
        val s = way?.service
        val h = way?.handle
        val setUp = s != null && h != null
        val uri = if (setUp && amountMinor != null && amountMinor > 0L) PayLink.requestUri(s!!, h!!, amountMinor, currency, note, PaymentStore.selfName(context).orEmpty()) else null
        val qr = remember(uri) { uri?.let { qrBitmap(context, it, 720) } }
        val payTo = if (!setUp) "" else if (s == PayService.UPI) PayLink.cleanHandle(s, h!!) else s!!.label
        val full = amountOf(chosen)
        // Listed on the picture only while they add up to what's being asked.
        val ticked = parts.filter { it.id in chosen }
        val items = if (ticked.sumOf { it.leftMinor } == amountMinor) ticked.map { it.what.ifEmpty { "Payment" } to MoneyFormat.format(it.leftMinor, currency, masked = false) } else emptyList()
        fun card() = if (qr == null || amountMinor == null) null else requestCard(context, qr, MoneyFormat.format(amountMinor, currency, masked = false), note, payTo, items)
        fun copy() {
            val copied = if (s == PayService.UPI) PayLink.cleanHandle(s, h.orEmpty()) else uri.orEmpty()
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Payment", copied))
            Toast.makeText(context, if (s == PayService.UPI) "UPI ID copied" else "Link copied", Toast.LENGTH_SHORT).show()
        }
        val payLine = if (s == PayService.UPI) "Scan the QR or pay to $payTo" else uri.orEmpty()
        val message = typed ?: PayMessages.message(tone, pick, friend, MoneyFormat.format(amountMinor ?: 0L, currency, masked = false), note, payLine)

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).sheetScroll().padding(horizontal = 20.dp).padding(bottom = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                com.justtrack.app.ui.trips.Face(friend.ifBlank { "?" }, 44.dp)
                Text("Ask $friend", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp))
            }
            if (!setUp) {
                Text("Where should the money come? You only set this once.", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth())
                PayWayForm(currency, null) { added ->
                    PaymentStore.saveWay(context, null, added)
                    ways = usable()
                    way = ways.firstOrNull { it.same(added) }
                }
                return@Column
            }

            // The amount is the field: tap it to ask for less.
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                val bad = amountMinor == null || amountMinor <= 0L
                val big = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.SemiBold, color = if (bad) cs.error else cs.onSurface)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(MoneyFormat.symbolFor(currency), style = big)
                    BasicTextField(
                        value = amountText, onValueChange = { t -> if (t.length <= 12) amountText = t.filter { it.isDigit() || it == '.' || it == ',' } },
                        textStyle = big, singleLine = true, cursorBrush = SolidColor(cs.primary),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(IntrinsicSize.Min).widthIn(min = 28.dp).semantics { contentDescription = "Amount" },
                    )
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp).size(18.dp))
                }
                if (amountMinor != null && amountMinor != full && full > 0L) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (amountMinor < full) "${MoneyFormat.format(full - amountMinor, currency, masked = false)} stays for later" else "That's more than the ${MoneyFormat.format(full, currency, masked = false)} owed",
                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                    )
                    TextButton(onClick = { amountText = written(full) }) { Text("Ask for all") }
                }
            }
            if (parts.size > 1) Parts(parts, chosen, currency) { ids ->
                chosen = ids
                amountText = written(amountOf(ids))
                note = noteOf(ids)
                typed = null
            }

            Row(Modifier.fillMaxWidth().clip(CircleShape).background(cs.surfaceContainerHighest).padding(4.dp)) {
                listOf(false to "Send a message", true to "Show my QR").forEach { (way, label) ->
                    val on = inPerson == way
                    Surface(
                        selected = on, onClick = { inPerson = way }, shape = CircleShape, modifier = Modifier.weight(1f),
                        color = if (on) cs.inverseSurface else Color.Transparent, contentColor = if (on) cs.inverseOnSurface else cs.onSurfaceVariant,
                    ) { Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp)) }
                }
            }

            if (inPerson) {
                Surface(shape = RoundedCornerShape(28.dp), color = Color.White, contentColor = Color(0xFF12211C)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                        if (qr != null) Image(qr.asImageBitmap(), contentDescription = "Payment QR code", filterQuality = FilterQuality.Medium, modifier = Modifier.size(248.dp))
                        Text(if (s == PayService.UPI) "Scan with any UPI app" else "Scan with a phone camera", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                // Exactly what lands in their chat: the picture and the words, which you can tap and change.
                val picture by produceState<Bitmap?>(null, qr, note, amountMinor, items) { value = withContext(Dispatchers.Default) { card() } }
                Surface(shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 6.dp), color = cs.primaryContainer, contentColor = cs.onPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp)) {
                        Box(Modifier.width(124.dp).heightIn(min = 150.dp)) {
                            picture?.let { Image(it.asImageBitmap(), contentDescription = "The picture they get", filterQuality = FilterQuality.Medium, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))) }
                        }
                        BasicTextField(
                            value = message, onValueChange = { typed = it }, cursorBrush = SolidColor(cs.primary),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onPrimaryContainer),
                            modifier = Modifier.weight(1f).padding(start = 12.dp, top = 2.dp).semantics { contentDescription = "Message" },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                        tones.forEach { option ->
                            FilterChip(selected = typed == null && option == tone, onClick = { tone = option; pick = Random.nextInt(100); typed = null }, label = { Text(option.label) })
                        }
                    }
                    if (PayMessages.count(tone) > 1) FilledTonalIconButton(onClick = { pick++; typed = null }) { Icon(Icons.Rounded.Shuffle, contentDescription = "Another message") }
                }
            }
            PayWayChips(ways, way, { way = it; typed = null })
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Paid to $payTo" + way?.bank?.let { ", into $it" }.orEmpty() + if (s!!.takesAmount) "" else ". ${s.label} links can't carry an amount, so the message says how much.",
                    style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { managing = true }) { Text("Change") }
            }
        }

        // Always in reach, however long the rest gets.
        if (setUp) Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding(),
        ) {
            fun send(whatsApp: Boolean) { card()?.let { shareRequest(context, friend, message, it, whatsApp) } }
            Button(enabled = qr != null, onClick = { send(whatsApp = true) }, shape = CircleShape, modifier = Modifier.weight(1f).height(48.dp)) {
                Image(painterResource(R.drawable.logo_whatsapp), contentDescription = null, modifier = Modifier.size(24.dp))
                Text("Send on WhatsApp", style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.padding(start = 10.dp))
            }
            FilledTonalIconButton(enabled = uri != null, onClick = { copy() }, modifier = Modifier.size(48.dp)) { Icon(Icons.Rounded.ContentCopy, contentDescription = if (s == PayService.UPI) "Copy ID" else "Copy link") }
            FilledTonalIconButton(enabled = qr != null, onClick = { send(whatsApp = false) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Rounded.Share, contentDescription = "Other apps") }
        }
    }
}

/** Which payments to ask for, side by side. At least one stays ticked. */
@Composable
private fun Parts(parts: List<OwedPart>, chosen: Set<Long>, currency: String, onChange: (Set<Long>) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        parts.forEach { part ->
            val on = part.id in chosen
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (on) cs.secondaryContainer else cs.surfaceContainerHighest)
                    .toggleable(on, enabled = !on || chosen.size > 1, role = Role.Checkbox) { onChange(if (on) chosen - part.id else chosen + part.id) }
                    .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
            ) {
                Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, contentDescription = null, tint = if (on) cs.primary else cs.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Column(Modifier.padding(start = 10.dp).widthIn(max = 180.dp)) {
                    Text(part.what.ifEmpty { "Payment" }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${MoneyFormat.format(part.leftMinor, currency, masked = false)}, ${dayText(part.epochDay)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

/** One payment a friend still owes something for. */
class OwedPart(val id: Long, val what: String, val epochDay: Long, val leftMinor: Long)

/** Everything [friend] still owes for, newest first. */
internal fun owedParts(entries: List<TransactionDetailRow>, friend: String, currency: String): List<OwedPart> = entries.mapNotNull { tx ->
    val left = TripSettlementEngine.remainingMemberShares(
        tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, tx.tripPaidBy, tx.tripSettledShares,
    ).entries.firstOrNull { it.key.equals(friend, ignoreCase = true) }?.value ?: 0L
    if (left <= 0L || !tx.currency.equals(currency, ignoreCase = true)) null
    else OwedPart(tx.id, tx.description.ifBlank { tx.categoryName.orEmpty() }.trim(), tx.dateEpochDay, left)
}.sortedByDescending { it.epochDay }

/** "Dinner", or "Dinner and 2 more". */
internal fun List<OwedPart>.said(): String {
    val names = map { it.what }.filter { it.isNotEmpty() }
    val first = names.firstOrNull()?.take(30) ?: return ""
    return if (names.size == 1) first else "$first and ${names.size - 1} more"
}

/** Pick a service and enter your handle for it. Also used from Settings. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PayMethodEditor(
    currency: String,
    initialService: PayService?,
    initialHandle: String,
    onSave: (PayService, String) -> Unit,
) {
    val choices = PayService.entries.filter { PayLink.supports(it, currency) }
    var service by remember {
        mutableStateOf(initialService?.takeIf { it in choices } ?: PayLink.defaultServiceFor(currency).takeIf { it in choices } ?: choices.first())
    }
    var text by remember { mutableStateOf(if (initialService == service) initialHandle else "") }
    val valid = PayLink.isValid(service, text)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            choices.forEach { option ->
                FilterChip(
                    selected = option == service,
                    onClick = {
                        if (option != service) {
                            service = option
                            text = if (option == initialService) initialHandle else ""
                        }
                    },
                    label = { Text(option.label) },
                )
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.trim() },
            label = { Text(if (service == PayService.UPI) "Your UPI ID" else if (service == PayService.LINK) "Payment link" else "Username") },
            placeholder = { Text(service.hint) },
            isError = text.isNotEmpty() && !valid,
            keyboardOptions = KeyboardOptions(keyboardType = if (service == PayService.LINK) KeyboardType.Uri else KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(enabled = valid, onClick = { onSave(service, text) }, modifier = Modifier.fillMaxWidth()) {
            Text("Save")
        }
    }
}

@Composable
private fun FriendPayToDialog(
    friend: String,
    currency: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val rupees = currency.equals("INR", ignoreCase = true)
    val valid = (rupees && UpiLink.isValidId(text)) || Regex("""^https://\S+\.\S+$""").matches(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("How does $friend get paid?") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.trim() },
                label = { Text(if (rupees) "UPI ID or payment link" else "Payment link") },
                placeholder = { Text(if (rupees) "name@okaxis" else "https://paypal.me/name") },
                isError = text.isNotEmpty() && !valid,
                supportingText = { Text("Saved on this phone for next time") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                singleLine = true,
            )
        },
        confirmButton = {
            Button(enabled = valid, onClick = { onConfirm(text) }) { Text("Open") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun parseMinor(text: String): Long? =
    text.trim().replace(",", "").toBigDecimalOrNull()
        ?.multiply(BigDecimal(100))
        ?.setScale(0, RoundingMode.HALF_UP)
        ?.toLong()

private fun openPayment(context: Context, uri: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
    try {
        context.startActivity(if (uri.startsWith("upi:")) Intent.createChooser(intent, "Pay with") else intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No app on this phone can open it", Toast.LENGTH_SHORT).show()
    }
}

private fun shareRequest(context: Context, friend: String, message: String, card: Bitmap, whatsApp: Boolean) {
    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    val file = File(dir, "payment-request.png")
    file.outputStream().use { card.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val imageUri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, imageUri)
        putExtra(Intent.EXTRA_TEXT, message)
        clipData = ClipData.newRawUri(null, imageUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    if (whatsApp) {
        for (app in WHATSAPP) {
            try {
                context.startActivity(Intent(send).setPackage(app))
                return
            } catch (_: ActivityNotFoundException) {
                // Try WhatsApp Business, then any other app.
            }
        }
        Toast.makeText(context, "WhatsApp isn't on this phone", Toast.LENGTH_SHORT).show()
    }
    context.startActivity(Intent.createChooser(send, "Send to $friend"))
}

private val WHATSAPP = listOf("com.whatsapp", "com.whatsapp.w4b")
