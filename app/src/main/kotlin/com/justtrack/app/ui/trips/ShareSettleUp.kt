package com.justtrack.app.ui.trips

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.justtrack.app.R
import com.justtrack.app.data.local.PaymentStore
import com.justtrack.app.domain.SettleUpMessage
import com.justtrack.app.domain.SimplifiedTransfer
import com.justtrack.app.ui.sections.EditorSheet

/** Only who pays whom, without the rest of the trip: pick a style, change the words if you like, and send it. */
@Composable
internal fun ShareSettleUpSheet(tripName: String, transfers: List<SimplifiedTransfer>, currency: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var style by remember { mutableStateOf(SettleUpMessage.Style.SIMPLE) }
    var pick by remember { mutableIntStateOf(0) }
    var only by remember { mutableStateOf<SimplifiedTransfer?>(null) }
    var typed by remember { mutableStateOf<String?>(null) }
    val message = typed ?: SettleUpMessage.of(
        tripName, only?.let { listOf(it) } ?: transfers, currency, style, pick,
        myName = PaymentStore.selfName(context), payTo = { payIdFor(context, it) },
    )
    EditorSheet("Share settle up", onDismiss) {
        if (transfers.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            FilterChip(selected = only == null, onClick = { only = null; typed = null }, label = { Text("Everyone") })
            transfers.forEach { t -> FilterChip(selected = only == t, onClick = { only = t; typed = null }, label = { Text(pays(t.from, t.to)) }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                SettleUpMessage.Style.entries.forEach { option ->
                    FilterChip(selected = typed == null && option == style, onClick = { style = option; pick = 0; typed = null }, label = { Text(option.label) })
                }
            }
            if (SettleUpMessage.count(style) > 1) FilledTonalIconButton(onClick = { pick++; typed = null }) { Icon(Icons.Rounded.Shuffle, contentDescription = "Another message") }
        }
        OutlinedTextField(
            value = message, onValueChange = { typed = it }, shape = RoundedCornerShape(16.dp), minLines = 4, maxLines = 12,
            textStyle = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Button(enabled = message.isNotBlank(), onClick = { sendText(context, message, whatsApp = true) }, shape = CircleShape, modifier = Modifier.weight(1f).height(48.dp)) {
                Image(painterResource(R.drawable.logo_whatsapp), contentDescription = null, modifier = Modifier.size(24.dp))
                Text("Send on WhatsApp", style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.padding(start = 10.dp))
            }
            FilledTonalIconButton(
                enabled = message.isNotBlank(), modifier = Modifier.size(48.dp),
                onClick = { context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Settle up", message)) },
            ) { Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy") }
            FilledTonalIconButton(enabled = message.isNotBlank(), onClick = { sendText(context, message, whatsApp = false) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Rounded.Share, contentDescription = "Other apps") }
        }
    }
}

private fun sendText(context: Context, message: String, whatsApp: Boolean) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
    if (whatsApp) for (app in listOf("com.whatsapp", "com.whatsapp.w4b")) {
        try {
            context.startActivity(Intent(send).setPackage(app))
            return
        } catch (_: ActivityNotFoundException) {
            // Try WhatsApp Business, then any other app.
        }
    }
    context.startActivity(Intent.createChooser(send, "Share settle up"))
}
