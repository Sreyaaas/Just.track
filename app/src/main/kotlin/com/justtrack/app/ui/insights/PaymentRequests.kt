package com.justtrack.app.ui.insights

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.core.content.res.ResourcesCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.justtrack.app.R
import com.justtrack.app.data.local.PaymentStore
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.PayLink
import com.justtrack.app.domain.PayMessages
import com.justtrack.app.domain.PayService
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.domain.UpiLink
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
) {
    val context = LocalContext.current
    if (!PaymentStore.enabled(context)) return
    var started by remember { mutableStateOf(false) }

    FilledTonalButton(
        onClick = { started = true },
        enabled = amountMinor > 0L,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(
            label,
            maxLines = 1,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
    if (started) PaymentFlow(friend, amountMinor, currency, friendOwesYou, note, onDone = { started = false })
}

/** Asks [friend] to pay, or opens your payment app to pay them. */
@Composable
fun PaymentFlow(
    friend: String,
    amountMinor: Long,
    currency: String,
    friendOwesYou: Boolean,
    note: String,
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
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var service by remember { mutableStateOf(PaymentStore.service(context)) }
    var handle by remember { mutableStateOf(PaymentStore.handle(context)) }
    var editingMethod by remember {
        mutableStateOf(service == null || handle == null || !PayLink.supports(service!!, currency))
    }
    var amountText by remember { mutableStateOf(MoneyFormat.formatPlainNumber(initialAmountMinor)) }
    var note by remember { mutableStateOf(initialNote) }
    var tone by remember { mutableStateOf(tones.first()) }
    var pick by remember { mutableIntStateOf(if (tones.first() == PayMessages.Tone.FUNNY) Random.nextInt(100) else 0) }
    // Your own words, once you change the suggested ones.
    var typed by remember { mutableStateOf<String?>(null) }
    val amountMinor = parseMinor(amountText)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                "Ask $friend to pay",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.fillMaxWidth(),
            )

            val s = service
            val h = handle
            if (editingMethod || s == null || h == null) {
                Text(
                    "How should people pay you? This goes into the QR code and link.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
                PayMethodEditor(
                    currency = currency,
                    initialService = s,
                    initialHandle = h.orEmpty(),
                    onSave = { newService, newHandle ->
                        PaymentStore.setMethod(context, newService, newHandle)
                        service = newService
                        handle = PayLink.cleanHandle(newService, newHandle)
                        editingMethod = false
                    },
                )
                return@Column
            }

            val uri = if (amountMinor != null && amountMinor > 0L) {
                PayLink.requestUri(s, h, amountMinor, currency, note, PaymentStore.selfName(context).orEmpty())
            } else {
                null
            }
            val qr = remember(uri) { uri?.let { qrBitmap(it, 720) } }

            if (qr != null) {
                Image(
                    bitmap = qr.asImageBitmap(),
                    contentDescription = "Payment QR code",
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .size(200.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(8.dp),
                )
            }
            Text(
                if (s == PayService.UPI) "Scan with GPay, PhonePe, Paytm or any UPI app" else "Scan with a phone camera",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${s.label} · ${PayLink.cleanHandle(s, h)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false),
                )
                TextButton(onClick = { editingMethod = true }) { Text("Change") }
            }
            if (!s.takesAmount) {
                Text(
                    "${s.label} links can't carry an amount, so the message says how much.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount (${MoneyFormat.symbolFor(currency)})") },
                isError = amountMinor == null || amountMinor <= 0L,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 50) note = it },
                label = { Text("Note") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            val payLine = if (s == PayService.UPI) "Scan the QR or pay to ${PayLink.cleanHandle(s, h)}" else uri.orEmpty()
            val generated = PayMessages.message(
                tone, pick, friend, MoneyFormat.format(amountMinor ?: 0L, currency, masked = false), note, payLine,
            )
            val message = typed ?: generated
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                tones.forEach { option ->
                    FilterChip(
                        selected = typed == null && option == tone,
                        onClick = { tone = option; pick = 0; typed = null },
                        label = { Text(option.label) },
                    )
                }
                Spacer(Modifier.weight(1f))
                if (PayMessages.count(tone) > 1) {
                    IconButton(onClick = { pick++; typed = null }) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = "Another message")
                    }
                }
            }
            OutlinedTextField(
                value = message,
                onValueChange = { typed = it },
                label = { Text("Message") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            fun send(whatsApp: Boolean) {
                if (uri == null || qr == null || amountMinor == null) return
                val card = requestCard(context, qr, MoneyFormat.format(amountMinor, currency, masked = false), note, if (s == PayService.UPI) PayLink.cleanHandle(s, h) else s.label)
                shareRequest(context, friend, message, card, whatsApp)
            }
            Button(enabled = uri != null && qr != null, onClick = { send(whatsApp = true) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Send on WhatsApp", modifier = Modifier.padding(start = 8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    enabled = uri != null,
                    onClick = {
                        val copied = if (s == PayService.UPI) PayLink.cleanHandle(s, h) else uri.orEmpty()
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Payment", copied))
                        Toast.makeText(context, if (s == PayService.UPI) "UPI ID copied" else "Link copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(if (s == PayService.UPI) "Copy ID" else "Copy link", modifier = Modifier.padding(start = 6.dp))
                }
                OutlinedButton(enabled = uri != null && qr != null, onClick = { send(whatsApp = false) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Other apps", maxLines = 1, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

/** "Dinner", or "Dinner and 2 more": what [friend] still owes for, newest first. */
internal fun owedFor(entries: List<TransactionDetailRow>, friend: String): String {
    val names = entries.filter { tx ->
        TripSettlementEngine.remainingMemberShares(
            tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, tx.tripPaidBy, tx.tripSettledShares,
        ).keys.any { it.equals(friend, ignoreCase = true) }
    }.sortedByDescending { it.dateEpochDay }.map { it.description.ifBlank { it.categoryName.orEmpty() }.trim() }.filter { it.isNotEmpty() }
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

private fun qrBitmap(content: String, sizePx: Int): Bitmap? = runCatching {
    val hints = mapOf(
        EncodeHintType.MARGIN to 1,
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.CHARACTER_SET to "UTF-8",
    )
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val pixels = IntArray(matrix.width * matrix.height) { i ->
        if (matrix.get(i % matrix.width, i / matrix.width)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}.getOrNull()

/** The QR with the amount and what it's for, so the picture makes sense on its own in a chat. */
private fun requestCard(context: Context, qr: Bitmap, amount: String, note: String, payTo: String): Bitmap {
    val width = 900
    val hasNote = note.isNotBlank()
    val qrTop = if (hasNote) 270f else 210f
    val card = Bitmap.createBitmap(width, (qrTop + 720 + 130).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(card)
    canvas.drawColor(android.graphics.Color.WHITE)
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    val face = runCatching { ResourcesCompat.getFont(context, R.font.google_sans) }.getOrNull() ?: Typeface.DEFAULT
    fun line(text: String, y: Float, size: Float, color: Int, bold: Boolean = false) {
        paint.textSize = size
        paint.color = color
        paint.typeface = if (bold) Typeface.create(face, Typeface.BOLD) else face
        val room = width - 80f
        val fitted = if (paint.measureText(text) <= room) text else TextUtils.ellipsize(text, paint, room, TextUtils.TruncateAt.END).toString()
        canvas.drawText(fitted, width / 2f, y, paint)
    }
    val ink = 0xFF14231C.toInt()
    val soft = 0xFF5B6B63.toInt()
    line(amount, 150f, 96f, ink, bold = true)
    if (hasNote) line(note.trim(), 220f, 44f, soft)
    canvas.drawBitmap(qr, null, RectF(90f, qrTop, 810f, qrTop + 720f), Paint().apply { isFilterBitmap = false })
    line(payTo, qrTop + 720f + 70f, 40f, ink)
    return card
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
