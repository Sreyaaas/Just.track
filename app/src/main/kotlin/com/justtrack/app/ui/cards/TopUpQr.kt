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

/**
 * Top up from the card's QR: pick an amount, the UPI app opens with it filled in, and back here
 * it asks if it went through before adding it to the card. The app never moves money itself.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PayTopUpDialog(card: CardEntity, onDismiss: () -> Unit, onPaid: (Long) -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf<Long?>(null) }
    var back by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val amount = parseAmount(text)
    // Coming back from the UPI app: ask, since the app can't see the payment.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (sent != null) back = true }
    val paying = sent
    if (paying != null && back) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Did it go through?") },
            text = { Text("Add ${MoneyFormat.format(paying, card.currency)} to ${card.name}?") },
            confirmButton = { Button(onClick = { onPaid(paying) }) { Text("Yes, add it") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("No") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Top up ${card.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                UpiLink.payeeOf(card.topUpLink.orEmpty())?.let {
                    Text("Pays $it, from the QR on your card", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TOP_UPS.forEach { minor ->
                        FilterChip(
                            selected = amount == minor,
                            onClick = { text = MoneyFormat.formatPlainNumber(minor) },
                            label = { Text(MoneyFormat.format(minor, card.currency)) },
                        )
                    }
                }
                Field(text, { text = it; failed = false }, "Amount", number = true)
                Text("If the payment doesn't go through, open your UPI app, tap Scan, and pick the photo of the card's QR from your gallery.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (failed) Text("No UPI app opened it. Is a UPI app installed?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                enabled = amount != null,
                onClick = {
                    val link = amount?.let { UpiLink.withAmount(card.topUpLink.orEmpty(), it, "${card.name} top-up") } ?: return@Button
                    try {
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, Uri.parse(link)), "Pay with"))
                        sent = amount
                    } catch (_: ActivityNotFoundException) {
                        failed = true
                    }
                },
            ) { Text("Pay with UPI") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun parseAmount(text: String): Long? =
    text.trim().replace(",", "").toBigDecimalOrNull()?.movePointRight(2)?.toLong()?.takeIf { it > 0L }
