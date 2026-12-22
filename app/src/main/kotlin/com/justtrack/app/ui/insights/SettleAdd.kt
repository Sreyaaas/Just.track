package com.justtrack.app.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.AccountBalanceRow
import com.justtrack.app.domain.FriendBalance
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.Field
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.OnOff
import com.justtrack.app.ui.components.SpendVia
import com.justtrack.app.ui.components.ViaChip
import com.justtrack.app.ui.sections.bleed
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import com.justtrack.app.ui.trips.Face
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

internal enum class AddKind(val label: String) { I_PAID("I paid"), THEY_PAID("They paid"), PAID_BACK("Paid back") }

/** What was put in: [trip] is set when it settles a trip rather than everyday money. */
internal data class FriendEntry(
    val kind: AddKind, val friend: String, val amountMinor: Long, val note: String,
    val accountId: Long?, val monthly: Boolean, val day: Long?, val trip: String?, val theyPay: Boolean,
    /** The app it was ordered on, like "amazon". */
    val via: String? = null,
)

/** One thing that can be settled with a friend: everyday money, or one trip. */
private data class Due(val trip: String?, val netMinor: Long)

private fun FriendBalance.dues() = listOf(Due(null, everydayMinor)).filter { it.netMinor != 0L } + trips.filter { it.netMinor != 0L }.map { Due(it.tripName, it.netMinor) }

private fun parse(text: String): Long = text.trim().replace(",", "").toBigDecimalOrNull()
    ?.takeIf { it.signum() > 0 && it < BigDecimal(100_000_000) }
    ?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong() ?: 0L

/** The + on Settle up: the amount, who, and which way round. It says where that leaves the two of you before you save. */
@Composable
internal fun FriendEntrySheet(
    friends: List<FriendBalance>, currency: String, accounts: List<AccountBalanceRow>, defaultAccountId: Long?,
    startWith: String? = null, startKind: AddKind = AddKind.I_PAID, onDismiss: () -> Unit, onSave: (FriendEntry) -> Unit,
) {
    val masked = LocalPrivacyBlur.current
    val colors = LocalTrackerColors.current
    val cs = MaterialTheme.colorScheme
    fun money(minor: Long) = MoneyFormat.format(kotlin.math.abs(minor), currency, masked = masked)
    // Whoever you've had most to do with lately comes first.
    val everyone = remember(friends) { friends.sortedByDescending { f -> f.everyday?.recentEntries?.maxOfOrNull { it.dateEpochDay } ?: f.trips.maxOfOrNull { t -> t.entries.maxOfOrNull { it.dateEpochDay } ?: 0L } ?: 0L } }
    val owing = remember(friends) { friends.filter { !it.settled }.sortedByDescending { kotlin.math.abs(it.netMinor) } }
    fun biggest(f: FriendBalance?) = f?.dues()?.maxByOrNull { kotlin.math.abs(it.netMinor) }
    val first = friends.firstOrNull { it.name.equals(startWith, ignoreCase = true) } ?: if (startKind == AddKind.PAID_BACK) owing.firstOrNull() else null

    var kind by rememberSaveable { mutableStateOf(startKind) }
    var who by rememberSaveable { mutableStateOf(first?.name.orEmpty()) }
    var naming by rememberSaveable { mutableStateOf(friends.isEmpty()) }
    var trip by rememberSaveable { mutableStateOf(if (startKind == AddKind.PAID_BACK) biggest(first)?.trip else null) }
    var amount by rememberSaveable { mutableStateOf(if (startKind == AddKind.PAID_BACK) biggest(first)?.let { MoneyFormat.formatPlainNumber(kotlin.math.abs(it.netMinor)) }.orEmpty() else "") }
    var note by rememberSaveable { mutableStateOf("") }
    var monthly by rememberSaveable { mutableStateOf(false) }
    // The note picks the app ("amazon charger") until one is tapped.
    var viaTapped by rememberSaveable { mutableStateOf(false) }
    var viaChosen by rememberSaveable { mutableStateOf<String?>(null) }
    var day by rememberSaveable { mutableStateOf<Long?>(null) }
    var payFrom by rememberSaveable { mutableStateOf(defaultAccountId?.takeIf { id -> accounts.any { it.accountId == id } } ?: accounts.firstOrNull()?.accountId) }

    val back = kind == AddKind.PAID_BACK
    val friend = friends.firstOrNull { it.name.equals(who.trim(), ignoreCase = true) }
    val dues = friend?.dues().orEmpty()
    val due = if (back) dues.firstOrNull { it.trip == trip } ?: dues.firstOrNull() else null
    val minor = parse(amount)
    val tooMuch = due != null && minor > kotlin.math.abs(due.netMinor)
    val name = friend?.name ?: who.trim()

    fun settle(f: FriendBalance?) {
        val d = biggest(f)
        who = f?.name.orEmpty(); trip = d?.trip
        amount = d?.let { MoneyFormat.formatPlainNumber(kotlin.math.abs(it.netMinor)) }.orEmpty()
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (startKind != AddKind.PAID_BACK && !naming) runCatching { focus.requestFocus() } }

    EditorSheet(if (back) "Paid back" else "Between friends", onDismiss) {
        Row(Modifier.fillMaxWidth().clip(CircleShape).background(cs.surfaceContainerHigh).padding(3.dp)) {
            AddKind.entries.forEach { k ->
                val on = kind == k
                Surface(
                    selected = on, shape = CircleShape, modifier = Modifier.weight(1f),
                    onClick = {
                        if (k == AddKind.PAID_BACK && !back) settle(friend?.takeIf { !it.settled } ?: owing.firstOrNull()) else if (k != AddKind.PAID_BACK && back) amount = ""
                        if (k == AddKind.PAID_BACK) naming = false
                        kind = k
                    },
                    color = if (on) cs.surface else Color.Transparent, contentColor = if (on) cs.onSurface else cs.onSurfaceVariant,
                ) { Text(k.label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.padding(vertical = 9.dp)) }
            }
        }

        if (back && owing.isEmpty()) {
            Text("Everyone's square. Nothing to settle.", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant)
            return@EditorSheet
        }

        val big = MaterialTheme.typography.displayMedium
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(MoneyFormat.symbolFor(currency), style = MaterialTheme.typography.headlineMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(end = 6.dp))
            BasicTextField(
                value = amount, onValueChange = { typed -> amount = typed.filter { it.isDigit() || it == '.' || it == ',' }.take(12) },
                textStyle = big.copy(color = if (tooMuch) cs.error else cs.onSurface), singleLine = true, cursorBrush = SolidColor(cs.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Min).focusRequester(focus).semantics { contentDescription = "Amount" },
                decorationBox = { field -> Box { if (amount.isEmpty()) Text("0", style = big, color = cs.outlineVariant); field() } },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.bleed(20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            if (!back) Bubble("New", naming, onClick = { naming = !naming; who = "" }) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(46.dp).clip(CircleShape).background(cs.surfaceContainerHighest)) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            (if (back) owing else everyone).forEach { f ->
                Bubble(f.name, !naming && f.name.equals(who.trim(), ignoreCase = true), onClick = { naming = false; if (back) settle(f) else who = f.name }) { Face(f.name.ifBlank { "?" }, 46.dp) }
            }
        }
        if (naming && !back) Field(who, { who = it.take(40) }, "Their name", capitals = KeyboardCapitalization.Words)

        if (back && dues.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.bleed(20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            dues.forEach { d ->
                FilterChip(selected = d == due, onClick = { trip = d.trip; amount = MoneyFormat.formatPlainNumber(kotlin.math.abs(d.netMinor)) }, label = { Text("${d.trip ?: "Everyday"} ${money(d.netMinor)}") })
            }
        }

        // Where this leaves the two of you, so a wrong way round is caught before it's saved.
        if (name.isNotEmpty()) {
            val before = friend?.netMinor ?: 0L
            val after = when (kind) { AddKind.I_PAID -> before + minor; AddKind.THEY_PAID -> before - minor; AddKind.PAID_BACK -> if ((due?.netMinor ?: 0L) > 0L) before - minor else before + minor }
            val said = when {
                back && tooMuch -> "That's more than the ${money(due!!.netMinor)} ${if (due.netMinor > 0L) "$name owes" else "you owe"}"
                minor <= 0L -> if (before > 0L) "$name owes you ${money(before)} now" else if (before < 0L) "You owe $name ${money(before)} now" else "Nothing between you and $name now"
                after > 0L -> "$name will owe you ${money(after)}"
                after < 0L -> "You'll owe $name ${money(after)}"
                else -> "All square with $name after this"
            }
            Text(
                said, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                color = if (tooMuch) cs.error else if (minor <= 0L) cs.onSurfaceVariant else if (after > 0L) colors.income else if (after < 0L) colors.expense else cs.primary,
            )
        }

        if (!back || (due != null && due.trip == null && due.netMinor < 0L)) {
            Field(note, { note = it.take(80) }, "What for (optional)")
            val before = remember(friend) { friend?.everyday?.recentEntries.orEmpty().map { it.description.trim() }.filter { it.length in 2..24 }.distinctBy { it.lowercase() }.take(4) }
            if (!back && note.isEmpty() && before.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.bleed(20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                before.forEach { said -> SuggestionChip(onClick = { note = said }, label = { Text(said) }) }
            }
        }
        val via = if (back || monthly) null else if (viaTapped) viaChosen else SpendVia.guessForFriend(note)?.key
        if (!back && !monthly) Column {
            FieldLabel("Ordered on (optional)")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.bleed(20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                SpendVia.forFriends.forEach { v -> ViaChip(v, selected = via == v.key) { viaChosen = if (via == v.key) null else v.key; viaTapped = true } }
            }
        }
        if (kind == AddKind.I_PAID && accounts.isNotEmpty()) Column {
            FieldLabel("Paid from, not counted as your spend")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.bleed(20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                accounts.forEach { acc -> FilterChip(selected = payFrom == acc.accountId, onClick = { payFrom = acc.accountId }, label = { Text(acc.name) }) }
            }
        }
        if (!back) {
            if (!monthly) DayField("When", day, listOf("Yesterday" to -1L), "Today") { day = it }
            if (day == null) OnOff("Every month on the ${com.justtrack.app.domain.RecurringIous.ordinal(LocalDate.now().dayOfMonth)}", monthly) { monthly = it }
        }
        Button(
            enabled = minor > 0L && !tooMuch && name.isNotEmpty() && (!back || due != null), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp),
            onClick = { onSave(FriendEntry(kind, name, minor, note.trim().ifEmpty { SpendVia.of(via)?.label.orEmpty() }, payFrom, monthly && day == null, day, due?.trip, (due?.netMinor ?: 0L) > 0L, via)) },
        ) {
            Text(
                when {
                    !back -> "Save"
                    due == null || due.netMinor > 0L -> "They paid me"
                    due.trip == null && (friend?.everyday?.heldMinor ?: 0L) > 0L -> "I gave it back"
                    else -> "I paid them"
                },
            )
        }
    }
}

@Composable
private fun Bubble(name: String, on: Boolean, onClick: () -> Unit, face: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(72.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).semantics { selected = on }.padding(vertical = 4.dp),
    ) {
        Box(Modifier.border(2.dp, if (on) cs.primary else Color.Transparent, CircleShape).padding(4.dp)) { face() }
        Text(name, style = MaterialTheme.typography.labelMedium, color = if (on) cs.primary else cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
    }
}
