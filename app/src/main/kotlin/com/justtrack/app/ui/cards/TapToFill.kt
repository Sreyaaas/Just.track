package com.justtrack.app.ui.cards

import android.app.Activity
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.NfcA
import android.nfc.tech.NfcF
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.util.Log
import com.justtrack.app.domain.CardNumberReader
import com.justtrack.app.domain.CardSecrets
import com.justtrack.app.domain.TappedCard
import java.io.IOException

/** Fills in a new card when it's held to the phone. Shows nothing on a phone without NFC. */
@Composable
internal fun TapToFill(onCard: (TappedCard) -> Unit) {
    val activity = LocalActivity.current ?: return
    val nfc = remember(activity) { runCatching { NfcAdapter.getDefaultAdapter(activity) }.getOrNull() } ?: return
    var on by remember { mutableStateOf(nfc.isOn()) }
    var found by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val filled by rememberUpdatedState(onCard)

    // While this is on screen the phone hands cards to it, instead of opening a payment app.
    LifecycleResumeEffect(nfc) {
        on = nfc.isOn()
        if (on) {
            // The phone's NFC service can stop and restart by itself. Then it just can't be used for a moment.
            runCatching { nfc.enableReaderMode(
                activity,
                { tag ->
                    // Anything the phone's NFC throws is only a card that couldn't be read.
                    val result = runCatching { read(tag) }.getOrDefault(Read.Unknown)
                    activity.runOnUiThread {
                        val card = (result as? Read.Card)?.card
                        found = card != null
                        note = card?.let { it.note + " " + (it.secrets?.let { found -> "Ends in ${found.lastFour}." } ?: if (it === TappedCard.OLD_TRAVEL_CARD) "Its chip doesn't hold the printed number, so type that in." else "Its number didn't come through. Hold the card flat and still and try again, or type it in.") } ?: if (result == Read.Moved) "Hold it there a little longer." else "Couldn't tell what that card is. Fill it in below."
                        if (card != null) filled(card)
                    }
                },
                NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,
                null,
            ) }.onFailure { on = false }
        }
        onPauseOrDispose { if (!activity.isDestroyed) runCatching { nfc.disableReaderMode(activity) } }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(horizontal = 14.dp)) {
            Icon(if (found) Icons.Rounded.CheckCircle else Icons.Rounded.Contactless, contentDescription = null)
            Text(
                if (!on) "Turn on NFC to add a card by tapping it" else note ?: "Hold a card to the back of your phone to fill this in. The number is hidden and locked on this phone.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (!on) TextButton(onClick = { openNfcSettings(activity) }) { Text("Turn on") }
        }
    }
}

/** Says whether NFC is on, and opens the phone's own switch for it. An app can't flip that switch itself. */
@Composable
internal fun NfcSettingRow() {
    val activity = LocalActivity.current ?: return
    val nfc = remember(activity) { runCatching { NfcAdapter.getDefaultAdapter(activity) }.getOrNull() } ?: return
    var on by remember { mutableStateOf(nfc.isOn()) }
    LifecycleResumeEffect(nfc) {
        on = nfc.isOn()
        onPauseOrDispose { }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { openNfcSettings(activity) }.padding(vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("NFC", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(
                if (on) "On. Add a metro or bank card by tapping it on the phone" else "Off. Turn it on in your phone's settings to add cards by tapping them",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Opens your phone's NFC settings", modifier = Modifier.padding(start = 12.dp).size(20.dp))
    }
}

/** False also when the phone's NFC service isn't answering. */
private fun NfcAdapter.isOn(): Boolean = runCatching { isEnabled }.getOrDefault(false)

private fun openNfcSettings(activity: Activity) {
    runCatching { activity.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
        .onFailure { runCatching { activity.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) } }
}

private sealed interface Read {
    class Card(val card: TappedCard) : Read
    data object Unknown : Read
    data object Moved : Read
}

/** Runs away from the main thread. Asks the card what it is, then for its number and expiry. */
private fun read(tag: Tag): Read {
    val chip = IsoDep.get(tag)
    if (chip != null) {
        try {
            chip.use {
                it.connect()
                it.timeout = 1_500
                val uses = TappedCard.usesIn(it.transceive(TappedCard.askForUses)).take(4)
                if (uses.isNotEmpty()) {
                    val more = uses.map { use -> use.copy(label = use.label + " " + TappedCard.labelIn(it.transceive(TappedCard.askForLabel(use.id)))) }
                    val card = TappedCard.of(more) ?: return Read.Unknown
                    // Knowing what it is still helps when its number can't be read.
                    return Read.Card(card.copy(secrets = uses.firstNotNullOfOrNull { use -> numberOf(it, use.id) }))
                }
            }
        } catch (e: IOException) {
            if (!isTravelCard(tag)) return Read.Moved
        } catch (e: SecurityException) {
            return Read.Moved
        }
    }
    return if (isTravelCard(tag)) Read.Card(TappedCard.OLD_TRAVEL_CARD) else Read.Unknown
}

/** Cards lose power for a moment when they move even a little, so this starts again a few times before giving up. */
@android.annotation.SuppressLint("LogTagMismatch") // The tags do match; lint reads them wrong.
private fun numberOf(chip: IsoDep, id: String): CardSecrets? {
    repeat(4) {
        try {
            if (!chip.isConnected) {
                chip.connect()
                chip.timeout = 1_500
            }
            return CardNumberReader.read(id) { question ->
                chip.transceive(question).also { answer ->
                    // What was asked and whether it worked, never what the card said.
                    if (Log.isLoggable("CardTap", Log.DEBUG)) Log.d("CardTap", "ask %02X size %d answer %d ends %02X%02X".format(question[1], question.size, answer.size, answer[answer.size - 2], answer.last()))
                }
            }
        } catch (e: IOException) {
            if (Log.isLoggable("CardTap", Log.DEBUG)) Log.d("CardTap", "lost it, trying again")
            runCatching { chip.close() }
            Thread.sleep(150)
        } catch (e: RuntimeException) {
            return null
        }
    }
    return null
}

/** The chips metros used before RuPay cards: MIFARE Classic, MIFARE DESFire and FeliCa. */
private fun isTravelCard(tag: Tag): Boolean {
    if (MifareClassic::class.java.name in tag.techList || NfcF::class.java.name in tag.techList) return true
    val a = NfcA.get(tag) ?: return false
    return a.sak.toInt() and 0x20 != 0 && a.atqa.contentEquals(byteArrayOf(0x44, 0x03))
}
