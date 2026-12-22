package com.justtrack.app.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.FriendBalance
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.TripSummary
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors
import com.justtrack.app.ui.trips.Face

/** Which friends the page shows. */
internal enum class SettleView(val label: String) { ALL("Everyone"), OWE_YOU("Owe you"), YOU_OWE("You owe"), TRIPS("By trip"), SETTLED("Settled") }

/** Where you stand with everyone, plainly, and the two sides of it when there are two. */
@Composable
internal fun SettleTotal(friends: List<FriendBalance>, currency: String) {
    val masked = LocalPrivacyBlur.current
    val colors = LocalTrackerColors.current
    val cs = MaterialTheme.colorScheme
    val toYou = friends.filter { it.netMinor > 0L }
    val byYou = friends.filter { it.netMinor < 0L }
    val inMinor = toYou.sumOf { it.netMinor }
    val outMinor = -byYou.sumOf { it.netMinor }
    fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)
    fun many(n: Int) = if (n == 1) "1 friend" else "$n friends"
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(top = 8.dp)) {
        if (inMinor == 0L && outMinor == 0L) {
            Text("All settled", style = MaterialTheme.typography.headlineLarge)
            Text("Nobody owes anybody", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            return@Column
        }
        val net = inMinor - outMinor
        Text(if (net > 0L) "You get back" else if (net < 0L) "You pay" else "It evens out", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
        Text(money(kotlin.math.abs(net)), style = MaterialTheme.typography.headlineLarge, maxLines = 1)
        if (inMinor > 0L && outMinor > 0L) {
            val part = (inMinor.toFloat() / (inMinor + outMinor)).coerceIn(0.04f, 0.96f)
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 10.dp).fillMaxWidth().height(6.dp).clearAndSetSemantics {}) {
                Box(Modifier.weight(part).fillMaxHeight().clip(CircleShape).background(colors.income))
                Box(Modifier.weight(1f - part).fillMaxHeight().clip(CircleShape).background(colors.expense))
            }
            Row(Modifier.padding(top = 6.dp)) {
                Text("${money(inMinor)} from ${many(toYou.size)}", style = MaterialTheme.typography.bodySmall, color = colors.income, modifier = Modifier.weight(1f))
                Text("${money(outMinor)} to ${many(byYou.size)}", style = MaterialTheme.typography.bodySmall, color = colors.expense)
            }
        } else Text(if (inMinor > 0L) "From ${many(toYou.size)}" else "To ${many(byYou.size)}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
    }
}

@Composable
internal fun SettleHeading(text: String, sum: String = "") {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 4.dp)) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (sum.isNotEmpty()) Text(sum, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One friend: what's between you in all, what it's for, and the one button you'd want. */
@Composable
internal fun FriendRow(friend: FriendBalance, currency: String, what: String, note: String, late: Boolean, action: String?, actionLabel: String, onAction: () -> Unit, onOpen: () -> Unit) {
    val masked = LocalPrivacyBlur.current
    val colors = LocalTrackerColors.current
    val cs = MaterialTheme.colorScheme
    val net = friend.netMinor
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "See everything with ${friend.name}", onClick = onOpen).padding(horizontal = 4.dp, vertical = 10.dp),
    ) {
        Face(friend.name.ifBlank { "?" }, 42.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(friend.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (what.isNotEmpty()) Text(what, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall, color = if (late) colors.expense else cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!friend.settled) Text(
            if (net == 0L) "Evens out" else MoneyFormat.format(kotlin.math.abs(net), currency, masked = masked),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal),
            color = if (net > 0L) colors.income else if (net < 0L) colors.expense else cs.onSurfaceVariant, maxLines = 1,
        )
        if (action != null) FilledTonalButton(
            onClick = onAction, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(0.dp),
            modifier = Modifier.padding(start = 10.dp).width(58.dp).height(36.dp).semantics { contentDescription = actionLabel },
        ) { Text(action, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
    }
}

/** A trip with money still between people, and who. Tap to open it. */
@Composable
internal fun TripOwedRows(trip: TripSummary, currency: String, onOpen: () -> Unit) {
    val masked = LocalPrivacyBlur.current
    val colors = LocalTrackerColors.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Open the trip", onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 4.dp)) {
            Text(trip.tripName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("Open trip", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        trip.memberBalances.filter { it.netOwedToYouMinor != 0L }.forEach { m ->
            val owes = m.netOwedToYouMinor > 0L
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                Face(m.memberName, 36.dp)
                Text(m.memberName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                Text(
                    (if (owes) "owes you " else "you owe ") + MoneyFormat.format(kotlin.math.abs(m.netOwedToYouMinor), currency, masked = masked),
                    style = MaterialTheme.typography.bodyMedium, color = if (owes) colors.income else colors.expense,
                )
            }
        }
    }
}
