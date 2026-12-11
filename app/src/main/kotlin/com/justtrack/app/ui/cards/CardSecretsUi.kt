package com.justtrack.app.ui.cards

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.domain.CardSecrets
import com.justtrack.app.lock.CardSafe
import com.justtrack.app.lock.findFragmentActivity
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.theme.LocalTrackerColors
import kotlinx.coroutines.delay

private const val SHOWN_FOR = 30_000L

/** The number, expiry and CVV as they're typed. Kept in memory only, and gone if the app is closed before saving. */
@Stable
internal class SecretsDraft(from: CardSecrets? = null) {
    var number by mutableStateOf(from?.number.orEmpty())
    var expiry by mutableStateOf(from?.expiry.orEmpty())
    var cvv by mutableStateOf(from?.cvv.orEmpty())

    val isEmpty get() = number.isBlank() && expiry.isBlank() && cvv.isBlank()
    /** Metro cards have numbers of their own kind, which don't follow the bank cards' rule. */
    var anyNumber by mutableStateOf(false)
    val numberOk get() = CardSecrets.digits(number).let { if (anyNumber) CardSecrets.isPrintedNumber(it) else CardSecrets.isNumber(it) }
    val expiryOk get() = expiry.isBlank() || CardSecrets.expiryOf(expiry.trim()) != null
    val cvvOk get() = cvv.isBlank() || cvv.length in 3..4
    val ok get() = isEmpty || (numberOk && expiryOk && cvvOk)

    fun fill(found: CardSecrets) {
        number = found.number
        if (found.expiry.isNotEmpty()) expiry = found.expiry
    }

    fun toSecrets(): CardSecrets? =
        if (isEmpty || !ok) null else CardSecrets(CardSecrets.digits(number), CardSecrets.expiryOf(expiry.trim()).orEmpty(), cvv)
}

/** Needs a screen lock on the phone. Without one there are no fields, only the reason. */
@Composable
internal fun SecretsFields(draft: SecretsDraft) {
    val context = LocalContext.current
    val canLock = remember { CardSafe(context).canLock() }
    var shown by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(if (draft.anyNumber) "Number on the card (optional)" else "Card details (optional)")
        if (!canLock) {
            Text("To keep a card's number here, set a screen lock on your phone first.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return
        }
        Secret(
            draft.number, { text -> draft.number = CardSecrets.digits(text).take(20) }, "Card number", shown, Modifier.fillMaxWidth(),
            problem = if (draft.number.length >= 12 && !draft.numberOk || draft.number.isEmpty() && !draft.isEmpty) "Check the number" else null,
            onShow = { shown = !shown },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Secret(draft.expiry, { text -> draft.expiry = text.filter { it in '0'..'9' || it == '/' }.take(7) }, "Expiry (MM/YY)", shown = true, Modifier.weight(1f), problem = if (draft.expiry.length >= 4 && !draft.expiryOk) "Like 08/29" else null, slash = true)
            Secret(draft.cvv, { text -> draft.cvv = CardSecrets.digits(text).take(4) }, "CVV", shown, Modifier.weight(1f))
        }
        Text(
            "Locked on this phone and opened with your fingerprint or phone lock. Not in backups. Tapping can't read the CVV, so type it only if you want it here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Secret(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    shown: Boolean,
    modifier: Modifier,
    problem: String? = null,
    slash: Boolean = false,
    onShow: (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = problem != null,
        supportingText = problem?.let { { Text(it) } },
        singleLine = true,
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        // A password keyboard doesn't learn or suggest what's typed.
        keyboardOptions = KeyboardOptions(keyboardType = if (slash) KeyboardType.Phone else KeyboardType.NumberPassword, autoCorrectEnabled = false),
        trailingIcon = onShow?.let {
            {
                IconButton(onClick = it) {
                    Icon(if (shown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = if (shown) "Hide what's typed" else "Show what's typed")
                }
            }
        },
        modifier = modifier,
    )
}

/** A saved card's number, hidden until the eye is tapped and the phone's owner says who they are. */
@Composable
internal fun SecretsPanel(card: CardEntity) {
    val context = LocalContext.current
    val safe = remember { CardSafe(context) }
    var lastFour by remember(card.createdAtMillis) { mutableStateOf(safe.lastFour(card)) }
    var open by remember(card.createdAtMillis) { mutableStateOf<CardSecrets?>(null) }
    var editing by remember { mutableStateOf<SecretsDraft?>(null) }
    var message by remember { mutableStateOf("") }

    // It hides itself after a while, and whenever the app goes out of sight.
    LaunchedEffect(open) {
        if (open != null) {
            delay(SHOWN_FOR)
            open = null
        }
    }
    LifecycleResumeEffect(card.createdAtMillis) { onPauseOrDispose { open = null } }

    editing?.let { draft ->
        EditorSheet(
            "Card details", { editing = null },
            secure = true,
            canSave = !draft.isEmpty && draft.ok,
            onSave = {
                if (safe.put(card, draft.toSecrets()!!)) {
                    lastFour = safe.lastFour(card)
                    message = ""
                } else {
                    message = "Your phone couldn't lock this away, so it wasn't saved."
                }
                open = null
                editing = null
            },
        ) {
            TapToFill { found -> found.secrets?.let(draft::fill) }
            SecretsFields(draft)
        }
    }

    val ends = lastFour
    if (ends == null) {
        SmallButton("Add card number") { editing = SecretsDraft().apply { anyNumber = card.kind == CardKind.METRO } }
    } else {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp)) {
                val secrets = open
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        secrets?.grouped ?: "•••• •••• •••• $ends",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    if (secrets != null) {
                        IconButton(onClick = { copy(context, secrets.number) }) { Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy card number") }
                    }
                    IconButton(onClick = {
                        if (secrets != null) {
                            open = null
                        } else {
                            message = ""
                            context.findFragmentActivity()?.let { activity -> safe.open(activity, card, { message = it }) { open = it } }
                        }
                    }) {
                        Icon(if (secrets != null) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = if (secrets != null) "Hide card details" else "Show card details")
                    }
                }
                if (secrets != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                        if (secrets.expiry.isNotEmpty()) Detail("Expires", secrets.expiry)
                        if (secrets.cvv.isNotEmpty()) Detail("CVV", secrets.cvv)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SmallButton("Change", filled = false) { editing = SecretsDraft(secrets).apply { anyNumber = card.kind == CardKind.METRO } }
                        SmallButton("Remove", filled = false) {
                            safe.remove(card)
                            lastFour = null
                            open = null
                        }
                    }
                }
            }
        }
    }
    if (message.isNotEmpty()) {
        Column {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = LocalTrackerColors.current.expense)
            if (message == CardSafe.GONE && lastFour != null) {
                SmallButton("Remove", filled = false) { safe.remove(card); lastFour = null; message = "" }
            }
        }
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace))
    }
}

/** Marked as private, so the phone doesn't show it in the copy preview or let keyboards offer it. */
private fun copy(context: Context, number: String) {
    val clip = ClipData.newPlainText("Card number", number)
    clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
}
