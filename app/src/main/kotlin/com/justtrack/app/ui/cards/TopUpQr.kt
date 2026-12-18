package com.justtrack.app.ui.cards

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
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

/** A UPI app on the phone, to open on its own so its scanner reads the QR. */
private class UpiApp(val label: String, val pkg: String)

private fun upiApps(context: Context): List<UpiApp> {
    val pm = context.packageManager
    @Suppress("DEPRECATION")
    val found = pm.queryIntentActivities(Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay")), 0)
    return found.map { it.activityInfo.packageName }.distinct().filter { pm.getLaunchIntentForPackage(it) != null }
        .map { UpiApp(runCatching { pm.getApplicationLabel(pm.getApplicationInfo(it, 0)).toString() }.getOrDefault(it), it) }
        .sortedBy { order.indexOf(it.pkg).let { i -> if (i < 0) 99 else i } }
}

private val order = listOf("com.google.android.apps.nbu.paisa.user", "com.phonepe.app", "net.one97.paytm", "in.org.npci.upiapp", "in.amazon.mShop.android.shopping", "com.dreamplug.androidapp")

/**
 * Puts a clean copy of the card's QR in the gallery (Pictures/just.track), replacing the last one, so a
 * UPI app's "scan from gallery" can read it. That counts as a real scan, which merchant QRs need.
 */
private fun saveQrToGallery(context: Context, card: CardEntity): Boolean = runCatching {
    val content = card.topUpLink?.trim()?.takeIf { it.isNotEmpty() } ?: return false
    val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 900, 900, mapOf(com.google.zxing.EncodeHintType.MARGIN to 4, com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8"))
    val bmp = android.graphics.Bitmap.createBitmap(matrix.width, matrix.height, android.graphics.Bitmap.Config.RGB_565)
    for (y in 0 until matrix.height) for (x in 0 until matrix.width) bmp.setPixel(x, y, if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    val resolver = context.contentResolver
    val name = "${card.name.replace(Regex("[^A-Za-z0-9 ]"), "").trim().ifEmpty { "Card" }} top-up QR.png"
    val images = android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    if (android.os.Build.VERSION.SDK_INT >= 29) {
        runCatching { resolver.delete(images, "${android.provider.MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${android.provider.MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?", arrayOf(name, "Pictures/just.track%")) }
    }
    val values = android.content.ContentValues().apply {
        put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "image/png")
        if (android.os.Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/just.track")
    }
    val uri = resolver.insert(images, values) ?: return false
    resolver.openOutputStream(uri)?.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } ?: return false
    true
}.getOrDefault(false)

/**
 * Top up from the card's QR. UPI apps often refuse a merchant payment (metro, Pine Labs) that another app
 * hands them, but take the same QR when their own scanner reads it. So the QR is put in the gallery and the
 * UPI app opened: tap Scan, pick it from the gallery, type the amount there. Back here it asks how much
 * went through before adding it to the card. The app never moves money.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PayTopUpDialog(card: CardEntity, onDismiss: () -> Unit, onPaid: (Long) -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var opened by remember { mutableStateOf(false) }
    var back by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val apps = remember { upiApps(context) }
    val amount = parseAmount(text)
    // Coming back from the UPI app: ask, since the app can't see the payment.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (opened) back = true }
    fun open(app: UpiApp) {
        val saved = saveQrToGallery(context, card)
        val launch = context.packageManager.getLaunchIntentForPackage(app.pkg)
        if (launch == null) { note = "Couldn't open ${app.label}."; return }
        if (!saved) android.widget.Toast.makeText(context, "Couldn't save the QR to the gallery. Use the photo of the card instead.", android.widget.Toast.LENGTH_LONG).show()
        context.startActivity(launch)
        opened = true
    }
    if (!back) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Top up ${card.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    UpiLink.payeeOf(card.topUpLink.orEmpty())?.let { Text("Pays $it", style = MaterialTheme.typography.bodyMedium) }
                    Text(
                        "The card's QR is saved to your gallery, in just.track. In your UPI app tap Scan, then the gallery icon, pick \"${card.name} top-up QR\", type the amount and pay. Then come back here.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (apps.isEmpty()) Text("No UPI app found on this phone.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        apps.forEach { app -> Button(onClick = { open(app) }) { Text("Open ${app.label}") } }
                    }
                    note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                // The old way, for UPI apps that do take it straight.
                TextButton(onClick = {
                    try {
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, Uri.parse(card.topUpLink.orEmpty().trim())), "Pay with"))
                        opened = true
                    } catch (_: Exception) {
                        note = "No UPI app opened it."
                    }
                }) { Text("Try opening it directly") }
            },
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

private fun parseAmount(text: String): Long? =
    text.trim().replace(",", "").toBigDecimalOrNull()?.movePointRight(2)?.toLong()?.takeIf { it > 0L }
