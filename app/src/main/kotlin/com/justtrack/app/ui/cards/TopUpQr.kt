package com.justtrack.app.ui.cards

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.UpiLink
import com.justtrack.app.ui.sections.Field

/**
 * Picks a photo of the QR on the card's back and reads it. Gives null when there's no QR in it.
 * The photo stays on the phone; only what the QR says is kept.
 */
@Composable
internal fun rememberQrFromPhoto(onRead: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onRead(readQr(context, uri))
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

private fun readQr(context: Context, uri: Uri): String? = runCatching {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    // Big camera photos are scaled down to about 1600px: plenty for a QR, and quick.
    var sample = 1
    while (maxOf(options.outWidth, options.outHeight) / (sample * 2) >= 1600) sample *= 2
    val bitmap = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return null
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
    val hints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
    )
    val reader = MultiFormatReader().apply { setHints(hints) }
    runCatching { reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))) }
        .recoverCatching { reader.decodeWithState(BinaryBitmap(HybridBinarizer(source.invert()))) }
        .getOrNull()?.text?.trim()?.takeIf { it.isNotEmpty() }
}.getOrNull()

/** A UPI app installed on the phone, with its real launcher icon. */
/** [takesImage]: the app accepts a shared picture (GPay does), which it reads like an uploaded photo of the QR. */
private class UpiApp(val label: String, val pkg: String, val icon: Bitmap?, val takesImage: Boolean)

private fun drawableToBitmap(drawable: Drawable, sizePx: Int = 144): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, sizePx, sizePx)
    drawable.draw(canvas)
    return bitmap
}

private fun shortAppName(pkg: String, fallback: String): String = when (pkg) {
    "com.google.android.apps.nbu.paisa.user" -> "GPay"
    "com.phonepe.app" -> "PhonePe"
    "net.one97.paytm" -> "Paytm"
    "in.org.npci.upiapp" -> "BHIM"
    "in.amazon.mShop.android.shopping" -> "Amazon Pay"
    "com.dreamplug.androidapp" -> "CRED"
    else -> fallback.take(12)
}

private fun upiApps(context: Context): List<UpiApp> {
    val pm = context.packageManager
    @Suppress("DEPRECATION")
    val found = pm.queryIntentActivities(Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay")), 0)
    @Suppress("DEPRECATION")
    val sharers = pm.queryIntentActivities(Intent(Intent.ACTION_SEND).setType("image/png"), 0)
        .map { it.activityInfo.packageName }.toSet()
    return found.map { it.activityInfo.packageName }.distinct().filter { pm.getLaunchIntentForPackage(it) != null }
        .map { pkg ->
            val rawLabel = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
            val icon = runCatching { drawableToBitmap(pm.getApplicationIcon(pkg)) }.getOrNull()
            UpiApp(shortAppName(pkg, rawLabel), pkg, icon, takesImage = pkg in sharers)
        }
        .sortedBy { order.indexOf(it.pkg).let { i -> if (i < 0) 99 else i } }
}

private val order = listOf(
    "com.google.android.apps.nbu.paisa.user",
    "com.phonepe.app",
    "net.one97.paytm",
    "in.org.npci.upiapp",
    "in.amazon.mShop.android.shopping",
    "com.dreamplug.androidapp",
)

private fun qrBitmap(content: String, size: Int = 900): Bitmap? = runCatching {
    val hints = buildMap {
        put(EncodeHintType.MARGIN, 4)
        // Avoid adding a UTF-8 ECI header for pure ASCII UPI strings so the QR matches printed merchant QRs.
        if (content.any { it.code > 127 }) put(EncodeHintType.CHARACTER_SET, "UTF-8")
    }
    val matrix = QRCodeWriter().encode(
        content,
        BarcodeFormat.QR_CODE,
        size,
        size,
        hints,
    )
    Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.RGB_565).also { bmp ->
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                bmp.setPixel(x, y, if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
    }
}.getOrNull()

private fun upiIdOf(qr: String): String? {
    val raw = qr.trim()
    if (!raw.lowercase().startsWith("upi://pay?")) return null
    val parsed = runCatching { Uri.parse(raw).getQueryParameter("pa")?.trim() }.getOrNull()
    if (!parsed.isNullOrEmpty()) return parsed
    return raw.substringAfter('?').split('&')
        .firstOrNull { it.substringBefore('=').equals("pa", ignoreCase = true) }
        ?.substringAfter('=', "")
        ?.let { Uri.decode(it).trim() }
        ?.takeIf { it.isNotEmpty() }
}

/**
 * Puts a clean copy of the card's QR in the gallery (Pictures/just.track), replacing the last one, so a
 * UPI app's "scan from gallery" can read it. That counts as a real scan, which merchant QRs need.
 */
/**
 * The card's QR text with [amountMinor] added, everything else left exactly as printed (merchant QRs are
 * checked byte for byte). Null amount keeps the QR untouched, so the payer types the amount in the UPI app.
 */
internal fun qrWithAmount(raw: String, amountMinor: Long?): String {
    if (amountMinor == null || amountMinor <= 0L || !raw.lowercase().startsWith("upi://pay?")) return raw
    val kept = raw.substringAfter('?').split('&').filter { it.isNotEmpty() && it.substringBefore('=').lowercase() != "am" }
    return raw.substringBefore('?') + "?" + (kept + "am=${UpiLink.amountText(amountMinor)}").joinToString("&")
}

private fun saveQrToGallery(context: Context, card: CardEntity, amountMinor: Long? = null): Uri? = runCatching {
    val content = card.topUpLink?.trim()?.takeIf { it.isNotEmpty() }?.let { qrWithAmount(it, amountMinor) } ?: return null
    val bmp = qrBitmap(content, 900) ?: return null
    val resolver = context.contentResolver
    val name = "${card.name.replace(Regex("[^A-Za-z0-9 ]"), "").trim().ifEmpty { "Card" }} top-up QR.png"
    val images = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    if (Build.VERSION.SDK_INT >= 29) {
        runCatching { resolver.delete(images, "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?", arrayOf(name, "Pictures/just.track%")) }
    }
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/just.track")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
    }
    val uri = resolver.insert(images, values) ?: return null
    val wrote = resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } == true
    if (!wrote) {
        runCatching { resolver.delete(uri, null, null) }
        return null
    }
    if (Build.VERSION.SDK_INT >= 29) {
        runCatching {
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        }
    }
    uri
}.getOrNull()

/**
 * Top up from the card's QR. UPI apps often refuse a merchant payment (metro, Pine Labs) that another app
 * hands them, or cap gallery-picked QRs, while accepting the same QR from a live camera scan or manual
 * UPI ID payment. Back here it asks how much went through before adding it to the card. The app never moves money.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PayTopUpDialog(card: CardEntity, onDismiss: () -> Unit, onPaid: (Long) -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val rawLink = card.topUpLink.orEmpty().trim()
    val upiId = remember(rawLink) { upiIdOf(rawLink) }
    val payee = remember(rawLink) { UpiLink.payeeOf(rawLink) }
    val previewQr = remember(rawLink) { if (rawLink.isNotEmpty()) qrBitmap(rawLink, 720) else null }
    var text by remember { mutableStateOf("") }
    var pick by remember { mutableStateOf<Long?>(null) }
    var opened by remember { mutableStateOf(false) }
    var back by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val apps = remember { upiApps(context) }
    val amount = parseAmount(text)
    // Coming back from the UPI app after gallery scan: ask, since the app can't see the payment.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (opened) back = true }
    // Merchant QRs (metro, Pine Labs) are refused when another app hands over the upi:// link, but the
    // same QR read from a picture pays fine. So apps that take a shared picture get the QR as a picture;
    // the rest open, and the QR waits in the gallery for their Scan → Gallery.
    fun open(app: UpiApp) {
        val saved = saveQrToGallery(context, card, pick)
        pick?.let { text = MoneyFormat.formatPlainNumber(it) }
        if (saved != null && app.takesImage) {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, saved)
                setPackage(app.pkg)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (runCatching { context.startActivity(share) }.isSuccess) { opened = true; return }
        }
        val launch = context.packageManager.getLaunchIntentForPackage(app.pkg)
        if (launch == null) { note = "Couldn't open ${app.label}."; return }
        if (saved == null) Toast.makeText(context, "Couldn't save the QR to the gallery. Use Show QR or the photo of the card instead.", Toast.LENGTH_LONG).show()
        else Toast.makeText(context, "In ${app.label}: Scan → Gallery → the QR in just.track", Toast.LENGTH_LONG).show()
        context.startActivity(launch)
        opened = true
    }
    fun copyUpiId() {
        val id = upiId ?: return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("UPI ID", id))
        Toast.makeText(context, "UPI ID copied — some metro cards need the QR scan to credit your card.", Toast.LENGTH_LONG).show()
    }
    if (!back) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Top up ${card.name}")
                        Surface(shape = CircleShape, color = cs.primaryContainer) {
                            Text(
                                "BETA",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = cs.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (payee != null) {
                        Text(
                            "Pays $payee",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    if (showQr && previewQr != null) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surfaceContainerLow,
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(14.dp),
                            ) {
                                Image(
                                    bitmap = previewQr.asImageBitmap(),
                                    contentDescription = "${card.name} top-up QR code",
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier
                                        .size(196.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White)
                                        .padding(10.dp),
                                )
                                Text(
                                    "Or scan it from another phone's screen.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        Text(
                            "Tap an app: it gets the card's QR as a picture, the same as uploading a photo of it. Apps that can't take a picture open on their own; pick Scan → Gallery → just.track there.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Amount",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = pick == null, onClick = { pick = null }, label = { Text("Any amount") })
                            TOP_UPS.forEach { minor ->
                                FilterChip(
                                    selected = pick == minor,
                                    onClick = { pick = minor },
                                    label = { Text(MoneyFormat.format(minor, card.currency)) },
                                )
                            }
                        }
                        if (pick != null) {
                            Text(
                                "Filled in for you. If the UPI app calls the QR invalid, use Any amount.",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }

                    if (apps.isEmpty()) {
                        Text("No UPI app found on this phone.", style = MaterialTheme.typography.bodySmall, color = cs.error)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Open in",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.onSurfaceVariant,
                            )
                            apps.chunked(3).forEach { row ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    row.forEach { app ->
                                        UpiAppTile(
                                            app = app,
                                            onClick = { open(app) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }

                    if (previewQr != null || upiId != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (previewQr != null) {
                                OutlinedButton(
                                    onClick = { showQr = !showQr },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (showQr) "Hide QR" else "Show QR", maxLines = 1)
                                }
                            }
                            if (upiId != null) {
                                OutlinedButton(
                                    onClick = { copyUpiId() },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy ID", maxLines = 1)
                                }
                            }
                        }
                    }

                    note?.let {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = cs.errorContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onErrorContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { back = true }) { Text("I've paid") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("How much did you top up?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TOP_UPS.forEach { minor ->
                        FilterChip(
                            selected = amount == minor,
                            onClick = { text = MoneyFormat.formatPlainNumber(minor) },
                            label = { Text(MoneyFormat.format(minor, card.currency)) },
                        )
                    }
                }
                Field(text, { text = it }, "Amount", number = true)
            }
        },
        confirmButton = { Button(enabled = amount != null, onClick = { amount?.let(onPaid) }) { Text("Add to ${card.name}") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("It didn't go through") } },
    )
}

@Composable
private fun UpiAppTile(
    app: UpiApp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
        ) {
            if (app.icon != null) {
                Image(
                    bitmap = remember(app.pkg) { app.icon.asImageBitmap() },
                    contentDescription = app.label,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(cs.primaryContainer),
                ) {
                    Icon(
                        Icons.Rounded.AccountBalanceWallet,
                        contentDescription = app.label,
                        tint = cs.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(
                app.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun parseAmount(text: String): Long? =
    text.trim().replace(",", "").toBigDecimalOrNull()?.movePointRight(2)?.toLong()?.takeIf { it > 0L }
